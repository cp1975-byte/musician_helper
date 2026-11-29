package com.cp1975.acordes.importer

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONTokener
import kotlin.coroutines.resume

/**
 * Descarrega o HTML de uma página com um browser invisível (WebView), como se fosse aberta no ecrã.
 * Assim os sites que bloqueiam pedidos "de robô" ou que montam a página com JavaScript também funcionam.
 */
object PageFetcher {
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"

    /**
     * Na Europa o Google mostra primeiro um ecrã de cookies ("Antes de continuar").
     * Estes cookies dizem que a escolha já foi feita, para a página de resultados aparecer logo.
     */
    suspend fun acceptGoogleConsent() = withContext(Dispatchers.Main) {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        for (domain in listOf("https://www.google.com", "https://www.google.pt")) {
            cm.setCookie(domain, "CONSENT=YES+cb.20210328-17-p0.pt+FX+000; Domain=.google.com; Path=/; Max-Age=31536000")
            cm.setCookie(domain, "SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg; Domain=.google.com; Path=/; Max-Age=31536000")
        }
        cm.flush()
    }

    /**
     * Prepara um WebView para se comportar como o Chrome normal: cookies de terceiros (avisos de cookies),
     * sem a marca "wv" de browser embutido e com tudo o que as páginas modernas precisam.
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun configure(wv: WebView, userAgent: String? = null) {
        val s = wv.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        @Suppress("DEPRECATION")
        s.databaseEnabled = true
        s.loadsImagesAutomatically = true
        s.mediaPlaybackRequiresUserGesture = true
        s.javaScriptCanOpenWindowsAutomatically = false
        s.setSupportMultipleWindows(false)
        s.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.userAgentString = userAgent ?: s.userAgentString.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+ "), "")
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        wv.webChromeClient = android.webkit.WebChromeClient()
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun fetch(context: Context, url: String, settleMs: Long = 900, timeoutMs: Long = 25_000): String? =
        withContext(Dispatchers.Main) {
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine { cont ->
                    val handler = Handler(Looper.getMainLooper())
                    val wv = WebView(context.applicationContext)
                    var done = false
                    fun finish(html: String?) {
                        if (done) return
                        done = true
                        handler.removeCallbacksAndMessages(null)
                        runCatching { wv.stopLoading() }
                        runCatching { wv.destroy() }
                        if (cont.isActive) cont.resume(html)
                    }
                    val grab = Runnable {
                        wv.evaluateJavascript("(function(){return document.documentElement.outerHTML;})()") { raw ->
                            finish(runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull())
                        }
                    }
                    configure(wv, DESKTOP_UA)
                    wv.settings.loadsImagesAutomatically = false // mais rápido: não precisamos das imagens
                    // Não espera que a página carregue tudo (os anúncios podem nunca acabar):
                    // assim que o texto estiver pronto, espera um pouco e lê.
                    var readySince = 0L
                    val poll = object : Runnable {
                        override fun run() {
                            if (done) return
                            wv.evaluateJavascript(
                                "(function(){return document.readyState+'|'+(document.body?document.body.innerText.length:0);})()",
                            ) { raw ->
                                val v = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull().orEmpty()
                                val state = v.substringBefore('|')
                                val len = v.substringAfter('|', "0").toIntOrNull() ?: 0
                                if ((state == "interactive" || state == "complete") && len > 300) {
                                    if (readySince == 0L) readySince = System.currentTimeMillis()
                                    if (System.currentTimeMillis() - readySince >= settleMs) {
                                        handler.post(grab)
                                        return@evaluateJavascript
                                    }
                                }
                                handler.postDelayed(this, 500)
                            }
                        }
                    }
                    val pageHost = runCatching { android.net.Uri.parse(url).host }.getOrNull()?.lowercase()
                        ?.removePrefix("www.")?.removePrefix("m.").orEmpty()
                    // Domínio principal, ex.: "tabs.ultimate-guitar.com" -> "ultimate-guitar.com".
                    val baseDomain = pageHost.split('.').let { p ->
                        if (p.size >= 3 && p[p.size - 2].length <= 3) p.takeLast(3).joinToString(".") else p.takeLast(2).joinToString(".")
                    }
                    wv.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: android.webkit.WebResourceRequest?,
                        ): android.webkit.WebResourceResponse? {
                            val host = request?.url?.host?.lowercase() ?: return null
                            if (request.isForMainFrame) return null
                            // Só o próprio site (e as verificações anti-robô); anúncios e afins ficam de fora.
                            if (baseDomain.isNotEmpty() && (host == baseDomain || host.endsWith(".$baseDomain"))) return null
                            if ("cloudflare" in host || "challenges" in host || "hcaptcha" in host || "recaptcha" in host) return null
                            return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                            // Endereços "abrir na app" (intent://, market://...) são ignorados.
                            val scheme = request?.url?.scheme?.lowercase()
                            return scheme != "http" && scheme != "https"
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            handler.removeCallbacks(grab)
                            handler.postDelayed(grab, settleMs)
                        }
                    }
                    handler.postDelayed(poll, 1000)
                    cont.invokeOnCancellation { handler.post { finish(null) } }
                    wv.loadUrl(url)
                }
            }
        }
}

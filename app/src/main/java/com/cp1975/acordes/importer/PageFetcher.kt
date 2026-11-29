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
                    wv.settings.javaScriptEnabled = true
                    wv.settings.domStorageEnabled = true
                    wv.settings.userAgentString = DESKTOP_UA
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            // Espera um pouco: algumas páginas ainda acabam de se montar depois do "fim".
                            handler.removeCallbacks(grab)
                            handler.postDelayed(grab, settleMs)
                        }
                    }
                    cont.invokeOnCancellation { handler.post { finish(null) } }
                    wv.loadUrl(url)
                }
            }
        }
}

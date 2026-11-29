package com.cp1975.acordes.importer

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

/**
 * Descarregar páginas depressa: primeiro um pedido simples (só o HTML, sem anúncios nem scripts),
 * e só se o site o recusar é que se usa o browser invisível.
 */
object Fetch {
    // Como um computador: em telemóveis alguns sites (ex.: Cifra Club) tentam mandar para a app deles.
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"

    sealed class Http {
        data class Ok(val body: String) : Http()
        object NotFound : Http()
        data class Failed(val reason: String) : Http()
    }

    private fun googleCookies(url: String): String? =
        if ("google." in url) "CONSENT=YES+cb.20210328-17-p0.pt+FX+000; SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg" else null

    suspend fun http(url: String, timeoutMs: Int = 15000): Http = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        fun secs() = "%.1fs".format((System.currentTimeMillis() - started) / 1000.0)
        try {
            var current = url
            repeat(5) {
                val c = (URL(current).openConnection() as HttpURLConnection).apply {
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", UA)
                    setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    setRequestProperty("Accept-Language", "pt-PT,pt;q=0.9,en;q=0.8")
                    googleCookies(current)?.let { setRequestProperty("Cookie", it) }
                }
                try {
                    val code = c.responseCode
                    if (code in 300..399) {
                        val loc = c.getHeaderField("Location") ?: return@withContext Http.Failed("HTTP $code sem destino, ${secs()}")
                        current = URL(URL(current), loc).toString()
                        return@repeat
                    }
                    if (code == 404 || code == 410) return@withContext Http.NotFound
                    if (code != 200) return@withContext Http.Failed("HTTP $code, ${secs()}")
                    val charset = c.contentType?.substringAfter("charset=", "")?.substringBefore(';')?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { runCatching { Charset.forName(it) }.getOrNull() } ?: Charsets.UTF_8
                    val body = c.inputStream.use { String(it.readBytes(), charset) }
                    // Páginas de verificação anti-robô contam como falha (tenta-se então o browser).
                    if (body.contains("cf-chl", true) || body.contains("Just a moment...") || body.contains("challenge-platform")) {
                        return@withContext Http.Failed("verificação anti-robô, ${secs()}")
                    }
                    return@withContext Http.Ok(body)
                } finally {
                    c.disconnect()
                }
            }
            Http.Failed("demasiados redirecionamentos, ${secs()}")
        } catch (e: Exception) {
            Http.Failed("${e.javaClass.simpleName}${e.message?.let { ": " + it.take(80) } ?: ""}, ${secs()}")
        }
    }

    /** Resumo da página para os detalhes técnicos; nunca falha. */
    private suspend fun details(html: String, url: String, full: Boolean): String =
        if (!full) {
            "${html.length / 1024} KB"
        } else {
            withContext(Dispatchers.Default) {
                runCatching { Importer.diagnose(html, url) }.getOrElse { "${html.length / 1024} KB" }
            }
        }

    /**
     * Descarrega e interpreta. Se o pedido simples falhar, ou se a página vier sem o que se procura
     * (por ser montada com JavaScript), tenta com o browser invisível.
     * Devolve null se a página não existe (404) ou se nada funcionou.
     */
    suspend fun <T : Any> parse(
        context: Context,
        url: String,
        browserSettleMs: Long = 1200,
        useBrowser: Boolean = true,
        log: MutableList<String>? = null,
        diagnose: Boolean = false,
        parse: (String) -> T?,
    ): T? {
        when (val r = http(url)) {
            is Http.Ok -> {
                val res = withContext(Dispatchers.Default) { runCatching { parse(r.body) } }
                res.exceptionOrNull()?.let { log?.add("Erro ao ler: ${it.javaClass.simpleName}: ${it.message?.take(120)}") }
                val v = res.getOrNull()
                if (v != null) return v
                log?.add("Pedido direto: OK, mas sem o esperado — " + details(r.body, url, diagnose))
            }
            Http.NotFound -> {
                log?.add("Pedido direto: página não existe (404)")
                return null
            }
            is Http.Failed -> log?.add("Pedido direto: ${r.reason}")
        }
        if (!useBrowser) return null
        val started = System.currentTimeMillis()
        val html = PageFetcher.fetch(context, url, settleMs = browserSettleMs, timeoutMs = 40_000)
        if (html == null) {
            log?.add("Browser: sem resposta ao fim de ${(System.currentTimeMillis() - started) / 1000}s")
            return null
        }
        val res = withContext(Dispatchers.Default) { runCatching { parse(html) } }
        res.exceptionOrNull()?.let { log?.add("Erro ao ler: ${it.javaClass.simpleName}: ${it.message?.take(120)}") }
        val v = res.getOrNull()
        if (v == null) log?.add("Browser: OK, mas sem o esperado — " + details(html, url, diagnose))
        return v
    }
}

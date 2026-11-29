package com.cp1975.acordes.importer

import java.net.URI
import java.net.URLEncoder

/** Constrói o endereço de pesquisa de um site para um termo (ex.: "Wonderwall Oasis"). */
object SiteSearch {
    fun url(siteUrl: String, searchUrl: String?, query: String): String {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val template = searchUrl?.trim().orEmpty()
        if (template.contains("%s")) return template.replace("%s", q)
        val host = runCatching { URI(siteUrl.trim()).host }.getOrNull()?.removePrefix("www.")
        val google = if (host.isNullOrBlank()) query.trim() else "${query.trim()} site:$host"
        return "https://www.google.com/search?q=" + URLEncoder.encode(google, "UTF-8")
    }
}

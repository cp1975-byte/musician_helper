package com.cp1975.acordes.importer

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** Um resultado de pesquisa: uma versão de uma música numa fonte. */
data class SearchResult(
    val title: String,
    val artist: String,
    val url: String,
    val source: String,
    /** Ex.: "Chords", "Tabs", "Ukulele Chords". */
    val type: String? = null,
    val version: Int? = null,
    /** Avaliação de 0 a 5 (só em fontes que a têm, ex.: Ultimate Guitar). */
    val rating: Double? = null,
    val votes: Int? = null,
    val key: String? = null,
)

/** Leitura das páginas de resultados das fontes de pesquisa. */
object SearchParsers {

    fun ultimateGuitarUrl(query: String): String =
        "https://www.ultimate-guitar.com/search.php?search_type=title&value=" + URLEncoder.encode(query.trim(), "UTF-8")

    fun duckDuckGoUrl(query: String, host: String?): String {
        val q = if (host.isNullOrBlank()) query.trim() else "${query.trim()} site:$host"
        return "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(q, "UTF-8")
    }

    private val TEXT_TYPES = setOf("chords", "tabs", "ukulele chords", "bass tabs", "ukulele", "tab")

    /** Página de pesquisa do Ultimate Guitar: os resultados vêm em JSON em div.js-store. */
    fun parseUltimateGuitar(html: String): List<SearchResult> {
        val doc = Jsoup.parse(html)
        val data = doc.selectFirst("div.js-store")?.attr("data-content")
        if (data.isNullOrBlank()) return emptyList()
        val root = runCatching { JSONObject(data) }.getOrNull() ?: return emptyList()
        val pageData = root.optJSONObject("store")?.optJSONObject("page")?.optJSONObject("data") ?: return emptyList()
        val arr: JSONArray = pageData.optJSONArray("results") ?: return emptyList()
        val out = mutableListOf<SearchResult>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("tab_url")
            val type = o.optString("type")
            if (url.isBlank() || type.lowercase() !in TEXT_TYPES) continue // "Pro", "Official", vídeos...
            out.add(
                SearchResult(
                    title = o.optString("song_name"),
                    artist = o.optString("artist_name"),
                    url = url,
                    source = "Ultimate Guitar",
                    type = type,
                    version = o.optInt("version", 0).takeIf { it > 0 },
                    rating = o.optDouble("rating", Double.NaN).takeIf { !it.isNaN() },
                    votes = o.optInt("votes", 0),
                    key = o.optString("tonality_name").takeIf { it.isNotBlank() },
                ),
            )
        }
        // Acordes primeiro; dentro de cada tipo, as mais bem avaliadas (com mais votos) primeiro.
        return out.sortedWith(
            compareBy<SearchResult> { if (it.type.equals("Chords", true)) 0 else 1 }
                .thenByDescending { (it.rating ?: 0.0) * kotlin.math.ln(1.0 + (it.votes ?: 0)) },
        )
    }

    /** Resultados do DuckDuckGo (versão HTML), limitados a páginas de músicas do site [host]. */
    fun parseDuckDuckGo(html: String, host: String?, source: String): List<SearchResult> {
        val doc = Jsoup.parse(html)
        val out = LinkedHashMap<String, SearchResult>()
        for (a in doc.select("a.result__a")) {
            val href = a.attr("href")
            val url = decodeDdg(href) ?: continue
            val uri = runCatching { URI(url) }.getOrNull() ?: continue
            val h = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: continue
            if (host != null && !h.endsWith(host.removePrefix("www."))) continue
            val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
            if (segments.size < 2) continue // página de artista ou inicial
            val (title, artist) = splitTitle(a.text(), segments)
            val clean = url.substringBefore('#')
            if (clean !in out) out[clean] = SearchResult(title, artist, clean, source)
        }
        return out.values.toList()
    }

    private fun decodeDdg(href: String): String? {
        val h = if (href.startsWith("//")) "https:$href" else href
        if (h.contains("uddg=")) {
            val enc = h.substringAfter("uddg=").substringBefore('&')
            return runCatching { URLDecoder.decode(enc, "UTF-8") }.getOrNull()
        }
        return h.takeIf { it.startsWith("http") }
    }

    private val SITE_WORDS = Regex("(cifra club|cifraclub|cifras|chords|acordes|tabs?|letra|ultimate guitar|cifra)", RegexOption.IGNORE_CASE)

    /** "Wonderwall - Oasis - Cifra Club" -> ("Wonderwall", "Oasis"). */
    fun splitTitle(text: String, segments: List<String> = emptyList()): Pair<String, String> {
        val parts = text.split(Regex("\\s+[-–|]\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        val useful = parts.filterNot { p -> SITE_WORDS.matches(p) || p.equals("Cifra Club", true) }
        var title = useful.getOrNull(0) ?: text.trim()
        var artist = useful.getOrNull(1) ?: ""
        title = title.replace(Regex("^(cifra|acordes|chords|letra)( de| da| do| for)?\\s+", RegexOption.IGNORE_CASE), "").trim()
        if (artist.isBlank() && segments.size >= 2) {
            artist = segments[0].replace('-', ' ').replaceFirstChar { it.uppercase() }
        }
        return title to artist
    }

    /** "★★★★½" para mostrar a avaliação. */
    fun stars(rating: Double): String {
        val r = (rating * 2).let { kotlin.math.round(it) } / 2.0
        val full = r.toInt().coerceIn(0, 5)
        val half = (r - full) >= 0.5 && full < 5
        return "★".repeat(full) + (if (half) "½" else "") + "☆".repeat((5 - full - if (half) 1 else 0).coerceAtLeast(0))
    }
}

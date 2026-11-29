package com.cp1975.acordes.importer

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.Normalizer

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

    // ---------- página do artista (sem motor de pesquisa) ----------

    private val MARKS = Regex("\\p{Mn}+")

    fun normalize(text: String): String = MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

    /** "Rui Veloso" -> "rui-veloso" (como nos endereços do Cifra Club e do Cifras.com.br). */
    fun slugify(text: String): String = normalize(text).replace(Regex("[^a-z0-9]+"), "-").trim('-')

    fun words(query: String): List<String> = normalize(query).split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }

    /** Possíveis artistas a partir do termo: "rui veloso beira" -> rui-veloso-beira, rui-veloso, rui, veloso-beira, beira. */
    fun artistCandidates(query: String): List<String> {
        val w = words(query).take(6)
        val out = LinkedHashSet<String>()
        for (n in w.size downTo 1) out.add(w.take(n).joinToString("-"))
        for (n in w.size - 1 downTo 1) out.add(w.takeLast(n).joinToString("-"))
        return out.toList().take(5)
    }

    private val NOT_SONGS = setOf(
        "albuns", "albums", "album", "letras", "letra", "fotos", "videos", "video", "discografia", "biografia",
        "noticias", "playlists", "playlist", "seguidores", "artistas", "estilos", "generos", "mais-acessadas",
    )

    /**
     * Página de um artista (ex.: cifraclub.com.br/rui-veloso/): devolve as músicas que lá aparecem.
     * Considera música um link do mesmo site com o artista no caminho e mais um segmento depois.
     */
    fun parseArtistPage(html: String, pageUrl: String, slug: String, source: String): List<SearchResult> {
        val doc = Jsoup.parse(html, pageUrl)
        val host = runCatching { URI(pageUrl).host }.getOrNull()?.lowercase()?.removePrefix("www.") ?: return emptyList()
        val artistName = doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() && it.length < 60 }
            ?: slug.split('-').joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
        val out = LinkedHashMap<String, SearchResult>()
        for (a in doc.select("a[href]")) {
            val url = a.absUrl("href").substringBefore('#').substringBefore('?')
            val uri = runCatching { URI(url) }.getOrNull() ?: continue
            val h = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: continue
            if (h != host) continue
            val seg = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
            val i = seg.indexOf(slug)
            if (i < 0 || i == seg.lastIndex) continue
            val song = seg[i + 1]
            if (song in NOT_SONGS || seg.size > i + 2 || song.endsWith(".html")) continue
            val title = a.text().trim()
            if (title.isBlank() || title.length > 80 || normalize(title) == normalize(artistName)) continue
            val key = url.trimEnd('/')
            if (key !in out) out[key] = SearchResult(title, artistName, url, source)
        }
        return out.values.toList()
    }

    /** Fica só com os resultados cujo título tem todas as [words] (sem ligar a acentos). */
    fun filterByWords(results: List<SearchResult>, words: List<String>): List<SearchResult> {
        if (words.isEmpty()) return results
        return results.filter { r ->
            val t = normalize(r.title)
            words.all { t.contains(it) }
        }
    }

    // ---------- Ultimate Guitar: links visíveis (quando não há dados em JSON) ----------

    fun parseUltimateGuitarLinks(html: String): List<SearchResult> {
        val doc = Jsoup.parse(html, "https://www.ultimate-guitar.com/")
        val out = LinkedHashMap<String, SearchResult>()
        for (a in doc.select("a[href*=/tab/]")) {
            val url = a.absUrl("href").substringBefore('?')
            if (!url.contains("ultimate-guitar.com/tab/")) continue
            val seg = runCatching { URI(url).path }.getOrNull().orEmpty().split('/').filter { it.isNotBlank() }
            // /tab/{artista}/{musica}-chords-123456
            if (seg.size < 3) continue
            val last = seg.last()
            val type = when {
                "-ukulele-" in last -> "Ukulele Chords"
                "-chords-" in last -> "Chords"
                "-tabs-" in last -> "Tabs"
                "-bass-" in last -> "Bass Tabs"
                else -> continue // pro, power tab, vídeo...
            }
            val title = a.text().trim().ifBlank { last.substringBefore("-$type".lowercase()).replace('-', ' ') }
            val artist = seg[1].replace('-', ' ').split(' ').joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
            if (url !in out) out[url] = SearchResult(title, artist, url, "Ultimate Guitar", type = type)
        }
        return out.values.sortedBy { if (it.type == "Chords") 0 else 1 }
    }

    // ---------- Google ----------

    fun googleUrl(query: String, host: String?): String {
        val q = if (host.isNullOrBlank()) query.trim() else "${query.trim()} site:$host"
        return "https://www.google.com/search?num=20&hl=pt-PT&q=" + URLEncoder.encode(q, "UTF-8")
    }

    /** Resultados do Google: links que têm um título (h3); aceita também o formato "/url?q=...". */
    fun parseGoogle(html: String, host: String?, source: String): List<SearchResult> {
        val doc = Jsoup.parse(html, "https://www.google.com/")
        val out = LinkedHashMap<String, SearchResult>()
        for (h3 in doc.select("a h3, h3 a")) {
            val a = if (h3.tagName() == "a") h3 else h3.closest("a") ?: continue
            var url = a.absUrl("href")
            if (url.contains("/url?")) {
                val q = url.substringAfter("q=", "").substringBefore('&')
                url = runCatching { URLDecoder.decode(q, "UTF-8") }.getOrNull() ?: continue
            }
            url = url.substringBefore('#')
            val uri = runCatching { URI(url) }.getOrNull() ?: continue
            val h = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: continue
            if (h.endsWith("google.com")) continue
            if (host != null && !h.endsWith(host.removePrefix("www."))) continue
            val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
            if (segments.size < 2) continue
            val (title, artist) = splitTitle(h3.text(), segments)
            if (url !in out) out[url] = SearchResult(title, artist, url, source)
        }
        return out.values.toList()
    }

    // ---------- Bing (alternativa ao DuckDuckGo) ----------

    fun bingUrl(query: String, host: String?): String {
        val q = if (host.isNullOrBlank()) query.trim() else "${query.trim()} site:$host"
        return "https://www.bing.com/search?q=" + URLEncoder.encode(q, "UTF-8")
    }

    fun parseBing(html: String, host: String?, source: String): List<SearchResult> {
        val doc = Jsoup.parse(html)
        val out = LinkedHashMap<String, SearchResult>()
        for (a in doc.select("li.b_algo h2 a, li.b_algo a.tilk")) {
            val url = a.attr("href").substringBefore('#')
            val uri = runCatching { URI(url) }.getOrNull() ?: continue
            val h = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: continue
            if (host != null && !h.endsWith(host.removePrefix("www."))) continue
            val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
            if (segments.size < 2) continue
            val (title, artist) = splitTitle(a.text(), segments)
            if (url !in out) out[url] = SearchResult(title, artist, url, source)
        }
        return out.values.toList()
    }

    /** "★★★★½" para mostrar a avaliação. */
    fun stars(rating: Double): String {
        val r = (rating * 2).let { kotlin.math.round(it) } / 2.0
        val full = r.toInt().coerceIn(0, 5)
        val half = (r - full) >= 0.5 && full < 5
        return "★".repeat(full) + (if (half) "½" else "") + "☆".repeat((5 - full - if (half) 1 else 0).coerceAtLeast(0))
    }
}

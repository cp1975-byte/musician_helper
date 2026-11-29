package com.cp1975.acordes.importer

import com.cp1975.acordes.music.Chords
import com.cp1975.acordes.music.SongFormat
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

data class ImportedSong(
    val title: String,
    val artist: String,
    val key: String?,
    val content: String,
    val sourceUrl: String,
)

/**
 * Converte o HTML de uma página de cifra numa música.
 * Tem leitores próprios para Cifra Club, Ultimate Guitar e Cifras.com.br; para os outros sites
 * usa o seletor CSS configurado no site ou procura automaticamente o bloco com mais acordes.
 */
object Importer {

    fun import(html: String, url: String, selector: String? = null): ImportedSong? {
        val doc = Jsoup.parse(html, url)
        val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase().orEmpty()

        val specific = runCatching {
            when {
                "cifraclub" in host -> cifraClub(doc, url)
                "ultimate-guitar" in host -> ultimateGuitar(doc, url)
                "cifras.com.br" in host -> cifrasComBr(doc, url)
                else -> null
            }
        }.getOrNull()
        if (specific != null) return specific

        if (!selector.isNullOrBlank()) {
            bySelector(doc, url, selector)?.let { return it }
        }
        return generic(doc, url)
    }

    // ---------- sites conhecidos ----------

    private fun cifraClub(doc: Document, url: String): ImportedSong? {
        // Vários sítios possíveis para a cifra; fica o que tiver mais linhas de acordes.
        val candidates = (
            doc.select("div.cifra_cnt pre, .cifra-mono pre, .cifra pre, pre") +
                doc.select("div.cifra_cnt, .cifra-mono, #cifra_cnt")
            ).distinct()
        val pre = candidates.maxByOrNull { chordLineCount(blockText(it)) }
            ?.takeIf { chordLineCount(blockText(it)) > 0 }
            ?: return generic(doc, url)
        val content = clean(blockText(pre))
        if (!hasChords(content)) return generic(doc, url)
        val meta = metaTitle(doc)
        return ImportedSong(
            title = doc.selectFirst("h1.t1")?.text()?.takeIf { it.isNotBlank() } ?: meta.first,
            artist = doc.selectFirst("h2.t3")?.text()?.takeIf { it.isNotBlank() } ?: meta.second,
            key = doc.selectFirst("#cifra_tom a")?.text()?.takeIf { Chords.isChord(it.trim()) }
                ?: Chords.detectKey(content),
            content = content,
            sourceUrl = url,
        )
    }

    private fun ultimateGuitar(doc: Document, url: String): ImportedSong? {
        val data = doc.selectFirst("div.js-store")?.attr("data-content")
        if (!data.isNullOrBlank()) {
            val page = JSONObject(data).optJSONObject("store")
                ?.optJSONObject("page")?.optJSONObject("data")
            val tabView = page?.optJSONObject("tab_view")
            val raw = tabView?.optJSONObject("wiki_tab")?.optString("content").orEmpty()
            if (raw.isNotBlank()) {
                val content = clean(
                    raw.replace("\r\n", "\n")
                        .replace(Regex("\\[/?tab\\]"), "")
                        .replace(Regex("\\[ch\\](.*?)\\[/ch\\]"), "$1"),
                )
                val tab = page?.optJSONObject("tab")
                val meta = metaTitle(doc)
                val key = tab?.optString("tonality_name")?.takeIf { it.isNotBlank() }
                    ?: tabView?.optJSONObject("meta")?.optString("tonality")?.takeIf { it.isNotBlank() }
                return ImportedSong(
                    title = tab?.optString("song_name")?.takeIf { it.isNotBlank() } ?: meta.first,
                    artist = tab?.optString("artist_name")?.takeIf { it.isNotBlank() } ?: meta.second,
                    key = key ?: Chords.detectKey(content),
                    content = content,
                    sourceUrl = url,
                )
            }
        }
        return generic(doc, url)
    }

    private fun cifrasComBr(doc: Document, url: String): ImportedSong? {
        val song = generic(doc, url) ?: return null
        val h1 = doc.selectFirst("h1")?.text()?.takeIf { it.isNotBlank() }
        val h2 = doc.selectFirst("h2")?.text()?.takeIf { it.isNotBlank() && it.length < 80 }
        return song.copy(title = h1 ?: song.title, artist = h2 ?: song.artist)
    }

    // ---------- genérico ----------

    private fun bySelector(doc: Document, url: String, selector: String): ImportedSong? {
        val els = runCatching { doc.select(selector) }.getOrNull() ?: return null
        if (els.isEmpty()) return null
        val content = clean(els.joinToString("\n\n") { blockText(it) })
        if (!hasChords(content)) return null
        return fromContent(doc, url, content)
    }

    private fun generic(doc: Document, url: String): ImportedSong? {
        val block = bestBlock(doc)
        if (block != null) {
            val content = clean(blockText(block))
            if (hasChords(content)) return fromContent(doc, url, content)
        }
        // Último recurso: o texto da página inteira, do primeiro ao último acorde.
        val body = doc.body() ?: return null
        val lines = clean(blockText(body)).lines()
        val chordIdx = lines.indices.filter { Chords.isChordLine(lines[it]) }
        if (chordIdx.size < 4) return null
        val content = clean(lines.subList(chordIdx.first(), (chordIdx.last() + 2).coerceAtMost(lines.size)).joinToString("\n"))
        return fromContent(doc, url, content)
    }

    /** Resumo do que veio na página, para perceber porque é que a cifra não foi encontrada. */
    fun diagnose(html: String, url: String): String = runCatching { diagnoseUnsafe(html, url) }
        .getOrElse { "${html.length / 1024} KB · (${it.javaClass.simpleName}: ${it.message?.take(120)})" }

    private fun diagnoseUnsafe(html: String, url: String): String {
        val doc = Jsoup.parse(html, url)
        val pres = doc.select("pre")
        val best = pres.maxOfOrNull { chordLineCount(blockText(it)) } ?: 0
        val bodyChords = doc.body()?.let { chordLineCount(blockText(it)) } ?: 0
        val title = doc.title().take(60)
        return "${html.length / 1024} KB · pre: ${pres.size} (acordes: $best) · página: $bodyChords linhas de acordes" +
            (if (doc.selectFirst("div.cifra_cnt") != null) " · cifra_cnt" else "") +
            (if (doc.selectFirst("div.js-store") != null) " · js-store" else "") +
            " · \"$title\""
    }

    private fun fromContent(doc: Document, url: String, content: String): ImportedSong {
        val meta = metaTitle(doc)
        val h1 = doc.selectFirst("h1")?.text()?.takeIf { it.isNotBlank() && it.length < 120 }
        return ImportedSong(
            title = h1 ?: meta.first,
            artist = meta.second,
            key = Chords.detectKey(content),
            content = content,
            sourceUrl = url,
        )
    }

    /** O bloco <pre>/<code>/<textarea> com mais linhas de acordes. */
    private fun bestBlock(doc: Document): Element? =
        doc.select("pre, code, textarea")
            .map { it to chordLineCount(blockText(it)) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first

    // ---------- utilitários ----------

    /**
     * Texto de um elemento respeitando espaços e quebras de linha (para manter o alinhamento).
     * Sem recursão (pilha explícita): páginas enormes não esgotam a memória da pilha.
     */
    fun blockText(el: Element): String {
        val sb = StringBuilder()
        // Cada entrada: nó + se é a "saída" de um elemento de bloco.
        val stack = ArrayDeque<Pair<Node, Boolean>>()
        stack.addLast(el to false)
        while (stack.isNotEmpty()) {
            val (node, exiting) = stack.removeLast()
            if (exiting) {
                if (sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                continue
            }
            when (node) {
                is TextNode -> sb.append(node.wholeText)
                is Element -> {
                    val tag = node.normalName()
                    if (tag == "script" || tag == "style" || tag == "noscript" || tag == "svg") continue
                    if (tag == "br") {
                        sb.append('\n')
                        continue
                    }
                    val block = tag in BLOCK_TAGS
                    if (block) {
                        if (sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                        stack.addLast(node to true)
                    }
                    val kids = node.childNodes()
                    for (i in kids.indices.reversed()) stack.addLast(kids[i] to false)
                }
            }
        }
        return sb.toString()
    }

    private val BLOCK_TAGS = setOf("p", "div", "li", "h1", "h2", "h3", "h4", "tr", "section", "article")

    fun clean(text: String): String {
        val unified = SongFormat.inlineTextToChordsOver(text.replace('\u00A0', ' ').replace("\t", "    "))
        val lines = unified.lines().map { it.trimEnd() }
        val out = mutableListOf<String>()
        for (l in lines) {
            if (l.isEmpty() && (out.isEmpty() || out.last().isEmpty())) continue
            out.add(l)
        }
        while (out.isNotEmpty() && out.last().isEmpty()) out.removeAt(out.lastIndex)
        return out.joinToString("\n")
    }

    private fun chordLineCount(text: String) =
        text.replace('\u00A0', ' ').lines().count { Chords.isChordLine(it) || SongFormat.hasInlineChords(it) }

    private fun hasChords(text: String) = chordLineCount(text) > 0

    /** Título e artista a partir de og:title / <title>, ex.: "Wonderwall - Oasis - Cifra Club". */
    private fun metaTitle(doc: Document): Pair<String, String> {
        val raw = doc.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() }
            ?: doc.title()
        val parts = raw.split(Regex("\\s+[-–|]\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        val title = parts.getOrNull(0)?.removeSuffix(" Chords")?.removeSuffix(" (Chords)") ?: ""
        val artist = parts.getOrNull(1)?.takeUnless { it.contains("cifra", true) || it.contains("chords", true) } ?: ""
        return title to artist
    }
}

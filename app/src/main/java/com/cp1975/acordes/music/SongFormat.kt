package com.cp1975.acordes.music

/**
 * Leitura e escrita de ficheiros de músicas:
 *  - ChordPro (.cho, .chopro, .pro): diretivas {title: ...} e acordes entre [ ] no meio da letra;
 *  - OnSong (.onsong) e texto simples: cabeçalho "Título / Artista / Key: G / Capo: 2 ..." seguido da cifra.
 * Internamente a app guarda sempre "acordes por cima da letra".
 */
object SongFormat {

    data class Parsed(
        val title: String?,
        val artist: String?,
        val key: String?,
        val capo: Int?,
        val tempo: Int?,
        val time: String?,
        val body: String,
    )

    private val DIRECTIVE = Regex("^\\s*\\{\\s*([A-Za-z_-]+)\\s*(?::\\s*(.*?))?\\s*\\}\\s*$")
    private val INLINE = Regex("\\[([^\\]]+)\\]")
    private val META = Regex(
        "^(title|artist|author|key|capo|tempo|bpm|time|time signature|copyright|ccli|duration|keywords|album|year)\\s*:\\s*(.*)$",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: String, fileName: String? = null): Parsed {
        val lines = text.replace("﻿", "").replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val fallbackTitle = fileName?.substringBeforeLast('.')?.trim()?.takeIf { it.isNotEmpty() }
        val parsed = if (lines.any { DIRECTIVE.matches(it) }) parseChordPro(lines) else parsePlain(lines)
        return parsed.copy(title = parsed.title?.takeIf { it.isNotBlank() } ?: fallbackTitle)
    }

    private fun parseChordPro(lines: List<String>): Parsed {
        var title: String? = null
        var artist: String? = null
        var key: String? = null
        var capo: Int? = null
        var tempo: Int? = null
        var time: String? = null
        val out = mutableListOf<String>()
        var inTab = false
        for (line in lines) {
            val m = DIRECTIVE.matchEntire(line)
            if (m == null) {
                out.add(if (inTab) line else inlineToChordsOver(line))
                continue
            }
            val name = m.groupValues[1].lowercase()
            val value = m.groupValues[2].trim().ifEmpty { null }
            when (name) {
                "title", "t" -> title = value
                "subtitle", "st", "artist" -> if (artist == null) artist = value
                "key" -> key = value
                "capo" -> capo = value?.toIntOrNull()
                "tempo" -> tempo = value?.toIntOrNull()
                "time" -> time = value
                "comment", "c", "ci", "comment_italic", "cb", "comment_box", "highlight" ->
                    if (value != null) out.add(value)
                "start_of_chorus", "soc" -> out.add(value?.let { "$it:" } ?: "Chorus:")
                "start_of_verse", "sov" -> out.add(value?.let { "$it:" } ?: "Verse:")
                "start_of_bridge", "sob" -> out.add(value?.let { "$it:" } ?: "Bridge:")
                "start_of_tab", "sot" -> {
                    inTab = true
                    value?.let { out.add("$it:") }
                }
                "end_of_tab", "eot" -> inTab = false
                else -> Unit // end_of_chorus, new_song, etc.
            }
        }
        return Parsed(title, artist, key, capo, tempo, time, tidy(out))
    }

    private fun parsePlain(lines: List<String>): Parsed {
        var title: String? = null
        var artist: String? = null
        var key: String? = null
        var capo: Int? = null
        var tempo: Int? = null
        var time: String? = null
        var start = 0

        val firstBlank = lines.indexOfFirst { it.isBlank() }
        val headerEnd = if (firstBlank == -1) lines.size else firstBlank
        val header = lines.subList(0, headerEnd)
        val looksLikeHeader = headerEnd in 1..10 &&
            header.none { !META.matches(it.trim()) && (Chords.isChordLine(it) || hasInlineChords(it)) }
        if (looksLikeHeader) {
            for (l in header) {
                val m = META.matchEntire(l.trim())
                if (m != null) {
                    val v = m.groupValues[2].trim()
                    when (m.groupValues[1].lowercase()) {
                        "title" -> title = v
                        "artist", "author" -> artist = v
                        "key" -> key = v
                        "capo" -> capo = v.toIntOrNull()
                        "tempo", "bpm" -> tempo = v.filter { it.isDigit() }.toIntOrNull()
                        "time", "time signature" -> time = v
                    }
                } else if (title == null) {
                    title = l.trim()
                } else if (artist == null) {
                    artist = l.trim()
                }
            }
            start = headerEnd
        }
        val body = lines.drop(start).map { inlineToChordsOver(it) }
        return Parsed(title, artist, key, capo, tempo, time, tidy(body))
    }

    fun hasInlineChords(line: String): Boolean =
        INLINE.findAll(line).any { Chords.isChord(it.groupValues[1].trim()) }

    /** "[G]Olá [D/F#]mundo" -> duas linhas: acordes alinhados por cima da letra. */
    fun inlineToChordsOver(line: String): String {
        if (!hasInlineChords(line)) return line
        // Linha só com acordes: mantém o espaçamento original.
        if (INLINE.replace(line, "").isBlank()) {
            return INLINE.replace(line) { m -> m.groupValues[1].trim() }.trimEnd()
        }
        val lyric = StringBuilder()
        val chords = StringBuilder()
        var last = 0
        for (m in INLINE.findAll(line)) {
            lyric.append(line, last, m.range.first)
            last = m.range.last + 1
            val inner = m.groupValues[1].trim()
            if (!Chords.isChord(inner)) {
                lyric.append(m.value)
                continue
            }
            if (chords.isNotEmpty() && lyric.length < chords.length + 1) {
                repeat(chords.length + 1 - lyric.length) { lyric.append(' ') }
            }
            while (chords.length < lyric.length) chords.append(' ')
            chords.append(inner)
        }
        lyric.append(line.substring(last))
        val l = lyric.toString().trimEnd()
        val c = chords.toString().trimEnd()
        return if (l.isBlank()) c else "$c\n$l"
    }

    /** Converte uma cifra inteira com acordes entre [ ] para acordes por cima da letra. */
    fun inlineTextToChordsOver(text: String): String = text.split('\n').joinToString("\n") { inlineToChordsOver(it) }

    private fun tidy(lines: List<String>): String {
        val out = mutableListOf<String>()
        for (raw in lines.joinToString("\n").split('\n')) {
            val l = raw.trimEnd()
            if (l.isEmpty() && (out.isEmpty() || out.last().isEmpty())) continue
            out.add(l)
        }
        while (out.isNotEmpty() && out.last().isEmpty()) out.removeAt(out.lastIndex)
        return out.joinToString("\n")
    }

    // ---------- exportar ----------

    fun toChordPro(
        title: String,
        artist: String?,
        key: String?,
        capo: Int,
        tempo: Int?,
        time: String?,
        content: String,
    ): String {
        val sb = StringBuilder()
        sb.append("{title: ").append(title).append("}\n")
        if (!artist.isNullOrBlank()) sb.append("{artist: ").append(artist).append("}\n")
        if (!key.isNullOrBlank()) sb.append("{key: ").append(key).append("}\n")
        if (capo > 0) sb.append("{capo: ").append(capo).append("}\n")
        if (tempo != null && tempo > 0) sb.append("{tempo: ").append(tempo).append("}\n")
        if (!time.isNullOrBlank()) sb.append("{time: ").append(time).append("}\n")
        sb.append('\n')
        val lines = content.split('\n')
        var i = 0
        val out = mutableListOf<String>()
        while (i < lines.size) {
            val line = lines[i]
            val next = lines.getOrNull(i + 1)
            if (Chords.isChordLine(line)) {
                if (next != null && next.isNotBlank() && !Chords.isChordLine(next) && !isLabel(next)) {
                    out.add(mergeChords(line, next))
                    i += 2
                    continue
                }
                out.add(chordsOnly(line))
            } else {
                out.add(line)
            }
            i++
        }
        sb.append(out.joinToString("\n"))
        return sb.toString().trimEnd() + "\n"
    }

    private fun isLabel(line: String): Boolean {
        val t = line.trim()
        return (t.endsWith(":") && t.length < 30) || (t.startsWith("[") && t.endsWith("]"))
    }

    private val TOKEN = Regex("\\S+")

    private fun chordsOnly(line: String): String =
        TOKEN.replace(line) { m -> if (Chords.isChord(m.value)) "[${m.value}]" else m.value }

    private fun mergeChords(chordLine: String, lyric: String): String {
        val sb = StringBuilder(lyric)
        val tokens = TOKEN.findAll(chordLine).toList().reversed()
        for (t in tokens) {
            val pos = t.range.first
            while (sb.length < pos) sb.append(' ')
            val text = if (Chords.isChord(t.value)) "[${t.value}]" else t.value
            sb.insert(pos, text)
        }
        return sb.toString().trimEnd()
    }
}

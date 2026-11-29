package com.cp1975.acordes.music

/**
 * Reconhecimento e transposição de acordes em texto "acordes por cima da letra"
 * (estilo Cifra Club / Ultimate Guitar) e também acordes entre [ ] no meio da letra.
 */
object Chords {
    private val SHARPS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val FLATS = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
    private val BASE = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)

    // Tonalidades que se escrevem normalmente com bemóis.
    private val FLAT_MAJOR = setOf(5, 10, 3, 8, 1, 6) // F Bb Eb Ab Db Gb
    private val FLAT_MINOR = setOf(2, 7, 0, 5, 10, 3) // Dm Gm Cm Fm Bbm Ebm

    private const val NOTE = "[A-G](?:#|b)?"
    private const val SUFFIX =
        "(?:maj|min|dim|aug|sus|add|m|M|º|°|ø|\\+|-|\\d+|\\(|\\)|#|b|,|/(?=\\d))*"
    private val CHORD = Regex("^($NOTE)($SUFFIX)(?:/($NOTE))?$")

    private val IGNORABLE = Regex(
        "^(\\|+|\\|:|:\\||x\\d+|\\d+x|\\(?x?\\d+x?\\)|-+|/|%|\\.+|N\\.?C\\.?|\\*+|~+|>|<)$",
        RegexOption.IGNORE_CASE,
    )
    // Palavras separadas por espaços, incluindo os "invisíveis" (non-breaking space) que alguns sites usam.
    private val TOKEN = Regex("[^\\s\\u00A0\\u2007\\u202F]+")
    private val BRACKET = Regex("\\[([^\\]\\s]+)\\]")

    data class Chord(val root: String, val suffix: String, val bass: String?)

    fun parse(token: String): Chord? {
        val m = CHORD.matchEntire(token) ?: return null
        val bass = m.groupValues[3].ifEmpty { null }
        return Chord(m.groupValues[1], m.groupValues[2], bass)
    }

    fun isChord(token: String): Boolean = parse(token) != null

    fun noteIndex(note: String): Int? {
        val base = BASE[note.firstOrNull() ?: return null] ?: return null
        var idx = base
        for (c in note.drop(1)) {
            when (c) {
                '#' -> idx++
                'b' -> idx--
                else -> return null
            }
        }
        return ((idx % 12) + 12) % 12
    }

    private fun noteName(index: Int, flats: Boolean): String =
        (if (flats) FLATS else SHARPS)[((index % 12) + 12) % 12]

    private fun transposeNote(note: String, semitones: Int, flats: Boolean): String {
        val idx = noteIndex(note) ?: return note
        return noteName(idx + semitones, flats)
    }

    fun transposeChord(token: String, semitones: Int, flats: Boolean): String {
        val c = parse(token) ?: return token
        val root = transposeNote(c.root, semitones, flats)
        val bass = c.bass?.let { "/" + transposeNote(it, semitones, flats) } ?: ""
        return root + c.suffix + bass
    }

    /** Separa "(Am" ou "E)" em prefixo/acorde/sufixo, para lidar com acordes entre parênteses. */
    private fun splitWrapped(token: String): Triple<String, String, String> {
        val prefix = token.takeWhile { it == '(' || it == '[' }
        var core = token.drop(prefix.length)
        var suffix = ""
        while (core.isNotEmpty() && !isChord(core) && (core.last() == ')' || core.last() == ']' || core.last() == ',')) {
            suffix = core.last() + suffix
            core = core.dropLast(1)
        }
        return Triple(prefix, core, suffix)
    }

    private fun tokenIsChord(token: String): Boolean {
        if (isChord(token)) return true
        val (_, core, _) = splitWrapped(token)
        return core.isNotEmpty() && isChord(core)
    }

    fun isChordLine(line: String): Boolean {
        val tokens = TOKEN.findAll(line).map { it.value }.toList()
        if (tokens.isEmpty()) return false
        var chords = 0
        var meaningful = 0
        tokens.forEachIndexed { i, t ->
            when {
                IGNORABLE.matches(t) -> Unit
                i == 0 && t.endsWith(":") && tokens.size > 1 -> Unit // "Intro:", "Refrão:"
                tokenIsChord(t) -> { chords++; meaningful++ }
                else -> meaningful++
            }
        }
        return chords > 0 && chords * 4 >= meaningful * 3
    }

    private fun transposeToken(token: String, semitones: Int, flats: Boolean): String {
        if (isChord(token)) return transposeChord(token, semitones, flats)
        val (prefix, core, suffix) = splitWrapped(token)
        return if (core.isNotEmpty() && isChord(core)) prefix + transposeChord(core, semitones, flats) + suffix else token
    }

    /** Transpõe uma linha de acordes mantendo cada acorde na coluna original (alinhado com a letra). */
    fun transposeChordLine(line: String, semitones: Int, flats: Boolean): String =
        mapChordLine(line) { transposeToken(it, semitones, flats) }

    /** Aplica [f] a cada palavra da linha, mantendo cada uma na coluna original (alinhada com a letra). */
    private fun mapChordLine(line: String, f: (String) -> String): String {
        val sb = StringBuilder()
        for (m in TOKEN.findAll(line)) {
            val col = m.range.first
            if (sb.length < col) {
                repeat(col - sb.length) { sb.append(' ') }
            } else if (sb.isNotEmpty()) {
                sb.append(' ')
            }
            sb.append(f(m.value))
        }
        return sb.toString()
    }

    // ---------- notação (só para mostrar) ----------

    enum class Notation { STANDARD, LATIN, GERMAN }

    private val LATIN = mapOf('C' to "Do", 'D' to "Re", 'E' to "Mi", 'F' to "Fa", 'G' to "Sol", 'A' to "La", 'B' to "Si")

    private fun noteIn(note: String, notation: Notation): String = when (notation) {
        Notation.STANDARD -> note
        Notation.LATIN -> (LATIN[note.first()] ?: note.take(1)) + note.drop(1)
        Notation.GERMAN -> when (note) {
            "B" -> "H"
            "Bb" -> "B"
            else -> note
        }
    }

    /** Nome do acorde na notação escolhida, ex.: "F#m7/C#" -> "Fa#m7/Do#". */
    fun displayChord(chord: String, notation: Notation): String {
        if (notation == Notation.STANDARD) return chord
        val c = parse(chord) ?: return chord
        return noteIn(c.root, notation) + c.suffix + (c.bass?.let { "/" + noteIn(it, notation) } ?: "")
    }

    private fun displayToken(token: String, notation: Notation): String {
        if (isChord(token)) return displayChord(token, notation)
        val (prefix, core, suffix) = splitWrapped(token)
        return if (core.isNotEmpty() && isChord(core)) prefix + displayChord(core, notation) + suffix else token
    }

    /** Converte uma linha para mostrar; [isChordLine] deve ser calculado antes (na notação padrão). */
    fun displayLine(line: String, chordLine: Boolean, notation: Notation): String {
        if (notation == Notation.STANDARD) return line
        return if (chordLine) {
            mapChordLine(line) { displayToken(it, notation) }
        } else {
            BRACKET.replace(line) { m ->
                val inner = m.groupValues[1]
                if (isChord(inner)) "[" + displayChord(inner, notation) + "]" else m.value
            }
        }
    }

    /** Linha só com letra (sem acordes): para cantores ou para projetar. */
    fun lyricsOnly(text: String): String {
        val out = mutableListOf<String>()
        for (line in text.lines()) {
            if (isChordLine(line)) continue
            val l = BRACKET.replace(line) { m -> if (isChord(m.groupValues[1])) "" else m.value }
            if (l.isBlank() && (out.isEmpty() || out.last().isBlank())) continue
            out.add(l.trimEnd())
        }
        return out.joinToString("\n").trim('\n')
    }

    fun transposeText(text: String, semitones: Int, flats: Boolean): String {
        if (semitones % 12 == 0) return text
        return text.lines().joinToString("\n") { line ->
            if (isChordLine(line)) {
                transposeChordLine(line, semitones, flats)
            } else {
                BRACKET.replace(line) { m ->
                    val inner = m.groupValues[1]
                    if (isChord(inner)) "[" + transposeChord(inner, semitones, flats) + "]" else m.value
                }
            }
        }
    }

    /** Acordes diferentes usados no texto, pela ordem em que aparecem. */
    fun chordsIn(text: String): List<String> {
        val out = LinkedHashSet<String>()
        for (line in text.lines()) {
            if (isChordLine(line)) {
                for (t in TOKEN.findAll(line)) {
                    val (_, core, _) = splitWrapped(t.value)
                    if (isChord(t.value)) out.add(t.value) else if (core.isNotEmpty() && isChord(core)) out.add(core)
                }
            } else {
                for (m in BRACKET.findAll(line)) if (isChord(m.groupValues[1])) out.add(m.groupValues[1])
            }
        }
        return out.toList()
    }

    /** Primeiro acorde da música, reduzido a tom (ex.: "Am", "G"). */
    fun detectKey(text: String): String? {
        for (line in text.lines()) {
            if (!isChordLine(line)) continue
            for (t in TOKEN.findAll(line)) {
                val (_, core, _) = splitWrapped(t.value)
                val c = parse(core) ?: parse(t.value) ?: continue
                val minor = c.suffix.startsWith("m") && !c.suffix.startsWith("maj")
                return c.root + if (minor) "m" else ""
            }
        }
        return null
    }

    private fun keyParts(key: String?): Pair<Int, Boolean>? {
        val c = parse(key?.trim() ?: return null) ?: return null
        val idx = noteIndex(c.root) ?: return null
        val minor = c.suffix.startsWith("m") && !c.suffix.startsWith("maj")
        return idx to minor
    }

    /** Decide se a música transposta deve usar bemóis (Bb) ou sustenidos (A#). */
    fun shouldUseFlats(key: String?, semitones: Int): Boolean {
        val (idx, minor) = keyParts(key) ?: return false
        val target = ((idx + semitones) % 12 + 12) % 12
        return if (minor) target in FLAT_MINOR else target in FLAT_MAJOR
    }

    /** Índice (0 = C ... 11 = B) da tónica de um tom como "F#m". */
    fun rootIndex(key: String?): Int? {
        val c = parse(key?.trim() ?: return null) ?: return null
        return noteIndex(c.root)
    }

    fun transposeKey(key: String?, semitones: Int): String? {
        if (key.isNullOrBlank()) return null
        if (!isChord(key.trim())) return key
        return transposeChord(key.trim(), semitones, shouldUseFlats(key, semitones))
    }
}

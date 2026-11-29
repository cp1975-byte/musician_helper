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
    private val TOKEN = Regex("\\S+")
    private val BRACKET = Regex("\\[([^\\]\\s]+)]")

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
    fun transposeChordLine(line: String, semitones: Int, flats: Boolean): String {
        val sb = StringBuilder()
        for (m in TOKEN.findAll(line)) {
            val col = m.range.first
            if (sb.length < col) {
                repeat(col - sb.length) { sb.append(' ') }
            } else if (sb.isNotEmpty()) {
                sb.append(' ')
            }
            sb.append(transposeToken(m.value, semitones, flats))
        }
        return sb.toString()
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

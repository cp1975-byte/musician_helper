package com.cp1975.acordes.music

/**
 * Gera diagramas de acordes para guitarra (afinação padrão) a partir do nome do acorde.
 * Não usa uma tabela fixa: procura no braço a posição mais confortável que tenha todas as notas
 * do acorde, com o baixo certo. Assim funciona para qualquer acorde (C7M, Am7(9), D/F#, G4...).
 */
object ChordShapes {
    enum class Instrument(val tuning: IntArray, val reentrant: Boolean) {
        GUITAR(intArrayOf(40, 45, 50, 55, 59, 64), false), // E A D G B E
        UKULELE(intArrayOf(67, 60, 64, 69), true), // G C E A (G agudo)
    }

    /** frets[i]: -1 = não tocar, 0 = solta, n = casa. i = 0 é a 6.ª corda (Mi grave). */
    data class Shape(val frets: List<Int>, val baseFret: Int)

    private val cache = HashMap<String, Shape?>()

    data class Tones(val required: Set<Int>, val optional: Set<Int>)

    fun tones(suffix: String): Tones {
        var s = suffix.replace("º", "dim").replace("°", "dim").replace("ø", "m7b5")
            .replace("(", "|").replace(")", "|").replace(",", "|").replace("/", "|").replace(" ", "")
        val maj7 = Regex("maj7|maj9|maj|7M|M7|7\\+").containsMatchIn(s)
        if (maj7) s = s.replace(Regex("maj7|maj9|maj|7M|M7|7\\+"), "Δ")
        val nums = Regex("[#b]?\\d+").findAll(s).map { it.value }.toList()
        fun has(n: String) = nums.contains(n)

        val power = s == "5"
        val minor = (s.startsWith("m") && !s.startsWith("maj")) || s.startsWith("min")
        val dim = "dim" in s
        val aug = "aug" in s || (s.contains("+") && !maj7) || has("#5")
        val sus2 = "sus2" in s
        val sus4 = !sus2 && ("sus" in s || has("4"))

        val req = mutableSetOf(0)
        val opt = mutableSetOf<Int>()
        if (power) return Tones(setOf(0, 7), emptySet())

        val third = when {
            sus2 -> 2
            sus4 -> 5
            minor || dim -> 3
            else -> 4
        }
        req.add(third)

        val fifth = when {
            dim || has("b5") || "5-" in s || "m7b5" in s -> 6
            aug || "5+" in s -> 8
            else -> 7
        }
        if (fifth == 7) opt.add(7) else req.add(7.let { fifth })

        val ext9 = has("9") || "add9" in s || has("b9") || has("#9")
        when {
            maj7 -> req.add(11)
            dim && has("7") -> req.add(9)
            has("7") || (!("add" in s) && (has("9") || has("11") || has("13"))) -> req.add(10)
        }
        if (has("6")) req.add(9)
        if (ext9 || "Δ" in s && suffix.contains("9")) {
            req.add(
                when {
                    has("b9") -> 1
                    has("#9") -> 3
                    else -> 2
                },
            )
        }
        if (has("11")) opt.add(5)
        if (has("#11")) req.add(6)
        if (has("13")) req.add(9)
        return Tones(req, opt)
    }

    fun shape(chord: String, instrument: Instrument = Instrument.GUITAR): Shape? =
        cache.getOrPut("${instrument.name}|$chord") { compute(chord, instrument) }

    private fun compute(chord: String, instrument: Instrument): Shape? {
        val TUNING = instrument.tuning
        val STRINGS = TUNING.size
        val c = Chords.parse(chord) ?: return null
        val root = Chords.noteIndex(c.root) ?: return null
        val bass = c.bass?.let { Chords.noteIndex(it) } ?: root
        val t = tones(c.suffix)
        // No ukulele (G agudo) não há "baixo": basta ter as notas do acorde.
        val required = t.required.map { (it + root) % 12 }.toSet() + if (instrument.reentrant) emptySet() else setOf(bass)
        val allowed = required + t.optional.map { (it + root) % 12 }

        var best: Shape? = null
        var bestScore = Double.NEGATIVE_INFINITY
        val frets = IntArray(STRINGS)

        for (lo in 1..10) {
            val hi = lo + 3
            val openOk = lo <= 3
            val options = Array(STRINGS) { s ->
                val list = mutableListOf(-1)
                if (openOk && TUNING[s] % 12 in allowed) list.add(0)
                for (f in lo..hi) if ((TUNING[s] + f) % 12 in allowed) list.add(f)
                list
            }
            fun rec(s: Int) {
                if (s == STRINGS) {
                    val score = score(frets, required, bass, t.optional.map { (it + root) % 12 }.toSet(), lo, instrument)
                    if (score > bestScore) {
                        bestScore = score
                        val fretted = frets.filter { it > 0 }
                        val max = fretted.maxOrNull() ?: 0
                        val base = if (max <= 4) 1 else fretted.min()
                        best = Shape(frets.toList(), base)
                    }
                    return
                }
                for (f in options[s]) {
                    frets[s] = f
                    rec(s + 1)
                }
            }
            rec(0)
        }
        return if (bestScore == Double.NEGATIVE_INFINITY) null else best
    }

    private fun score(
        frets: IntArray,
        required: Set<Int>,
        bass: Int,
        optional: Set<Int>,
        lo: Int,
        instrument: Instrument,
    ): Double {
        val TUNING = instrument.tuning
        val STRINGS = TUNING.size
        val played = frets.indices.filter { frets[it] >= 0 }
        if (played.size < if (instrument.reentrant) STRINGS else 3) return Double.NEGATIVE_INFINITY
        val lowest = played.first()
        val highest = played.last()
        if (!instrument.reentrant && (TUNING[lowest] + frets[lowest]) % 12 != bass) return Double.NEGATIVE_INFINITY
        val pcs = played.map { (TUNING[it] + frets[it]) % 12 }.toSet()
        if (!pcs.containsAll(required)) return Double.NEGATIVE_INFINITY

        val innerMutes = (lowest..highest).count { frets[it] < 0 }
        if (innerMutes > 1) return Double.NEGATIVE_INFINITY

        val fretted = played.filter { frets[it] > 0 }
        val minF = fretted.minOfOrNull { frets[it] } ?: 0
        val maxF = fretted.maxOfOrNull { frets[it] } ?: 0
        if (maxF - minF > 3) return Double.NEGATIVE_INFINITY
        val opensUsed = played.any { frets[it] == 0 }
        // Cordas soltas só com acordes nas primeiras casas (senão a mão não chega).
        if (opensUsed && maxF > 4) return Double.NEGATIVE_INFINITY
        val atMin = fretted.filter { frets[it] == minF }
        // Pestana: só vale se não houver cordas soltas ou abafadas entre a primeira e a última corda tocada.
        val barre = atMin.size >= 2 && (atMin.first()..highest).none { frets[it] <= 0 }
        val fingers = if (barre) fretted.count { frets[it] > minF } + 1 else fretted.size
        if (fingers > 4) return Double.NEGATIVE_INFINITY

        val opens = played.count { frets[it] == 0 }
        var score = played.size * 1.5
        // Cordas agudas abafadas soam mal num acorde rasgueado.
        score -= (STRINGS - 1 - highest) * 1.5
        score -= innerMutes * 3.0
        score += opens * 0.3
        score -= fingers * 0.6
        score -= (maxF - minF) * 1.0
        // Cordas soltas no meio de uma forma esticada (casa 4+) são pouco naturais.
        if (maxF >= 4) {
            val firstFretted = fretted.firstOrNull() ?: lowest
            score -= (firstFretted..highest).count { frets[it] == 0 } * 1.0
        }
        score -= (if (fretted.isEmpty()) 0 else minF - 1) * 0.6
        if (optional.isNotEmpty() && pcs.containsAll(optional)) score += 1.0
        // Prefere ter a fundamental também na voz mais aguda ou repetida.
        score += played.count { (TUNING[it] + frets[it]) % 12 == bass } * 0.3
        if (barre && atMin.size >= 4) score -= 0.5
        if (!barre && fretted.size >= 4) score -= 1.0
        if (lo > 1 && fretted.none { frets[it] == lo }) score -= 0.5
        return score
    }

    /** Ex.: "x32010" para C. */
    fun Shape.notation(): String = frets.joinToString("") { if (it < 0) "x" else if (it > 9) "($it)" else it.toString() }
}

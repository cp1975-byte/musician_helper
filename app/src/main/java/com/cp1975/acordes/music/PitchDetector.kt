package com.cp1975.acordes.music

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Deteção de altura (algoritmo YIN simplificado) para o afinador. */
object PitchDetector {

    data class Reading(val frequency: Double, val note: String, val octave: Int, val cents: Int)

    private val NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    /** Devolve a frequência fundamental em Hz, ou null se o som for fraco ou sem altura definida. */
    fun detect(samples: FloatArray, sampleRate: Int, minHz: Double = 60.0, maxHz: Double = 1200.0): Double? {
        val n = samples.size
        var rms = 0.0
        for (v in samples) rms += v * v
        rms = sqrt(rms / n)
        if (rms < 0.01) return null

        val maxTau = minOf(n / 2, (sampleRate / minHz).toInt())
        val minTau = (sampleRate / maxHz).toInt().coerceAtLeast(2)
        if (maxTau <= minTau + 2) return null
        val d = DoubleArray(maxTau + 1)
        val w = n - maxTau
        for (tau in 1..maxTau) {
            var sum = 0.0
            for (i in 0 until w) {
                val diff = samples[i] - samples[i + tau]
                sum += diff * diff
            }
            d[tau] = sum
        }
        // Diferença normalizada cumulativa.
        val cmnd = DoubleArray(maxTau + 1)
        cmnd[0] = 1.0
        var running = 0.0
        for (tau in 1..maxTau) {
            running += d[tau]
            cmnd[tau] = if (running == 0.0) 1.0 else d[tau] * tau / running
        }
        var tau = -1
        for (t in minTau..maxTau) {
            if (cmnd[t] < 0.15) {
                var tt = t
                while (tt + 1 <= maxTau && cmnd[tt + 1] < cmnd[tt]) tt++
                tau = tt
                break
            }
        }
        if (tau == -1) return null
        // Interpolação parabólica para mais precisão.
        val better = if (tau in 1 until maxTau) {
            val s0 = cmnd[tau - 1]
            val s1 = cmnd[tau]
            val s2 = cmnd[tau + 1]
            val denom = 2 * (2 * s1 - s2 - s0)
            if (abs(denom) > 1e-12) tau + (s2 - s0) / denom else tau.toDouble()
        } else {
            tau.toDouble()
        }
        return sampleRate / better
    }

    fun reading(frequency: Double, a4: Double = 440.0): Reading {
        val midiExact = 69 + 12 * log2(frequency / a4)
        val midi = midiExact.roundToInt()
        val cents = ((midiExact - midi) * 100).roundToInt()
        return Reading(frequency, NAMES[((midi % 12) + 12) % 12], midi / 12 - 1, cents)
    }
}

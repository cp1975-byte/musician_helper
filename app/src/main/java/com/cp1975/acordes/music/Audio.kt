package com.cp1975.acordes.music

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val RATE = 44100

private fun newTrack(mode: Int, bytes: Int): AudioTrack =
    AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setSampleRate(RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setTransferMode(mode)
        .setBufferSizeInBytes(bytes)
        .build()

/** Metrónomo com som gerado na hora (o tempo vem das amostras de áudio, por isso não "derrapa"). */
class Metronome {
    private var job: Job? = null
    private val _beat = MutableStateFlow(-1)

    /** Tempo atual dentro do compasso (0 = primeiro), ou -1 quando parado. */
    val beat: StateFlow<Int> = _beat

    val running: Boolean get() = job?.isActive == true

    fun start(scope: CoroutineScope, bpm: Int, beatsPerBar: Int) {
        stop()
        val safeBpm = bpm.coerceIn(30, 300)
        val bar = beatsPerBar.coerceIn(1, 16)
        job = scope.launch(Dispatchers.Default) { play(safeBpm, bar) }
    }

    fun stop() {
        job?.cancel()
        job = null
        _beat.value = -1
    }

    private suspend fun CoroutineScope.play(bpm: Int, beatsPerBar: Int) {
        val samplesPerBeat = (RATE * 60.0 / bpm).roundToInt()
        val accent = beatBuffer(samplesPerBeat, 1760.0)
        val normal = beatBuffer(samplesPerBeat, 1100.0)
        val minBuf = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = newTrack(AudioTrack.MODE_STREAM, max(minBuf, RATE / 10 * 2))
        try {
            track.play()
            var n = 0
            while (isActive) {
                val pos = n % beatsPerBar
                _beat.value = pos
                val buf = if (pos == 0 && beatsPerBar > 1) accent else normal
                var off = 0
                while (off < buf.size && isActive) {
                    val w = track.write(buf, off, minOf(2048, buf.size - off))
                    if (w <= 0) break
                    off += w
                }
                n++
            }
        } finally {
            runCatching { track.pause(); track.flush() }
            track.release()
            _beat.value = -1
        }
    }

    private fun beatBuffer(length: Int, freq: Double): ShortArray {
        val buf = ShortArray(length)
        val clickLen = minOf(length, (RATE * 0.03).toInt())
        for (i in 0 until clickLen) {
            val t = i.toDouble() / RATE
            val env = exp(-t * 120.0)
            buf[i] = (sin(2 * PI * freq * t) * env * 0.8 * Short.MAX_VALUE).toInt().toShort()
        }
        return buf
    }
}

object Pitch {
    /** Frequência da nota (0 = C ... 11 = B) na oitava 4. */
    fun frequency(noteIndex: Int): Double = 440.0 * 2.0.pow((60 + noteIndex - 69) / 12.0)

    /** Toca a nota durante [ms] milissegundos (para dar o tom ao cantor). */
    fun play(scope: CoroutineScope, noteIndex: Int, ms: Int = 1600) {
        scope.launch(Dispatchers.Default) {
            val f = frequency(((noteIndex % 12) + 12) % 12)
            val n = RATE * ms / 1000
            val data = ShortArray(n)
            val fade = RATE / 20
            for (i in 0 until n) {
                val t = i.toDouble() / RATE
                val env = minOf(1.0, i / fade.toDouble(), (n - i) / fade.toDouble())
                // Fundamental + oitava suave, soa menos "apito".
                val v = sin(2 * PI * f * t) * 0.7 + sin(4 * PI * f * t) * 0.15
                data[i] = (v * env * 0.7 * Short.MAX_VALUE).toInt().toShort()
            }
            val track = newTrack(AudioTrack.MODE_STATIC, n * 2)
            try {
                track.write(data, 0, n)
                track.play()
                delay(ms.toLong() + 100)
            } finally {
                runCatching { track.stop() }
                track.release()
            }
        }
    }
}

package com.cp1975.acordes.music

import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Envia mensagens MIDI para um aparelho ligado por USB (ex.: pedaleira BOSS GT-1000 com cabo OTG).
 * Cada música pode ter Program Change + Bank Select, enviados quando a música abre.
 */
object MidiOut {
    private val lock = Mutex()
    private var device: MidiDevice? = null
    private var port: MidiInputPort? = null
    private var openName: String? = null

    fun available(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_MIDI)

    private fun manager(context: Context): MidiManager? =
        if (available(context)) context.getSystemService(Context.MIDI_SERVICE) as? MidiManager else null

    @Suppress("DEPRECATION")
    fun outputs(context: Context): List<MidiDeviceInfo> {
        val m = manager(context) ?: return emptyList()
        val all = if (Build.VERSION.SDK_INT >= 33) {
            m.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
        } else {
            m.devices.toList()
        }
        return all.filter { it.inputPortCount > 0 }
    }

    fun name(info: MidiDeviceInfo): String {
        val p = info.properties
        return p.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?: listOfNotNull(p.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER), p.getString(MidiDeviceInfo.PROPERTY_PRODUCT))
                .joinToString(" ").ifBlank { "MIDI ${info.id}" }
    }

    private suspend fun ensurePort(context: Context, wanted: String?): MidiInputPort? {
        val current = port
        if (current != null && (wanted == null || wanted == openName)) return current
        close()
        val m = manager(context) ?: return null
        val list = outputs(context)
        val info = list.firstOrNull { name(it) == wanted } ?: list.firstOrNull() ?: return null
        val dev = withTimeoutOrNull(4000) {
            suspendCancellableCoroutine<MidiDevice?> { cont ->
                m.openDevice(info, { d -> if (cont.isActive) cont.resume(d) }, Handler(Looper.getMainLooper()))
            }
        } ?: return null
        val p = dev.openInputPort(0)
        if (p == null) {
            runCatching { dev.close() }
            return null
        }
        device = dev
        port = p
        openName = name(info)
        return p
    }

    /** Envia Bank Select (se houver) + Program Change. [program] de 1 a 128, [channel] de 1 a 16. */
    suspend fun sendPatch(
        context: Context,
        deviceName: String?,
        channel: Int,
        program: Int,
        bankMsb: Int?,
        bankLsb: Int?,
    ): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val p = ensurePort(context, deviceName) ?: return@runCatching false
                val ch = (channel - 1).coerceIn(0, 15)
                val bytes = mutableListOf<Byte>()
                if (bankMsb != null) bytes += listOf((0xB0 or ch).toByte(), 0.toByte(), bankMsb.coerceIn(0, 127).toByte())
                if (bankLsb != null) bytes += listOf((0xB0 or ch).toByte(), 32.toByte(), bankLsb.coerceIn(0, 127).toByte())
                bytes += listOf((0xC0 or ch).toByte(), (program - 1).coerceIn(0, 127).toByte())
                val arr = bytes.toByteArray()
                p.send(arr, 0, arr.size)
                true
            }.getOrElse {
                close()
                false
            }
        }
    }

    fun close() {
        runCatching { port?.close() }
        runCatching { device?.close() }
        port = null
        device = null
        openName = null
    }
}

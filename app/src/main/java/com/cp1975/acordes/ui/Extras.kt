package com.cp1975.acordes.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.cp1975.acordes.R
import com.cp1975.acordes.music.ChordShapes
import com.cp1975.acordes.music.PitchDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Fila de diagramas dos acordes da música. */
@Composable
fun ChordStrip(
    chords: List<String>,
    modifier: Modifier = Modifier,
    instrument: ChordShapes.Instrument = ChordShapes.Instrument.GUITAR,
    leftHanded: Boolean = false,
    notation: com.cp1975.acordes.music.Chords.Notation = com.cp1975.acordes.music.Chords.Notation.STANDARD,
) {
    if (chords.isEmpty()) return
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)) {
        chords.forEach {
            ChordDiagram(
                it,
                Modifier.padding(horizontal = 6.dp),
                instrument = instrument,
                leftHanded = leftHanded,
                label = com.cp1975.acordes.music.Chords.displayChord(it, notation),
            )
        }
    }
}

@Composable
fun ChordDiagram(
    chord: String,
    modifier: Modifier = Modifier,
    instrument: ChordShapes.Instrument = ChordShapes.Instrument.GUITAR,
    leftHanded: Boolean = false,
    label: String = chord,
) {
    val shape = remember(chord, instrument) { ChordShapes.shape(chord, instrument) }
    val line = MaterialTheme.colorScheme.onSurface
    val dot = MaterialTheme.colorScheme.primary
    Column(modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = dot, maxLines = 1)
        if (shape == null) {
            Text("?", modifier = Modifier.height(78.dp))
        } else Box {
            Canvas(Modifier.size(60.dp, 78.dp)) {
                val top = 12.dp.toPx()
                val left = 6.dp.toPx()
                val gridW = size.width - 2 * left
                val gridH = size.height - top - 4.dp.toPx()
                val n = shape.frets.size
                val dx = gridW / (n - 1)
                val dy = gridH / 4
                val stroke = 1.2.dp.toPx()
                for (i in 0 until n) drawLine(line, Offset(left + i * dx, top), Offset(left + i * dx, top + gridH), stroke)
                for (j in 0..4) {
                    val w = if (j == 0 && shape.baseFret == 1) 4.dp.toPx() else stroke
                    drawLine(line, Offset(left, top + j * dy), Offset(left + gridW, top + j * dy), w)
                }
                val r = dx * 0.36f
                shape.frets.forEachIndexed { s, f ->
                    // Canhotos: o diagrama aparece ao espelho.
                    val col = if (leftHanded) n - 1 - s else s
                    val x = left + col * dx
                    when {
                        f < 0 -> {
                            val y = top - 6.dp.toPx()
                            val k = 3.dp.toPx()
                            drawLine(line, Offset(x - k, y - k), Offset(x + k, y + k), stroke)
                            drawLine(line, Offset(x - k, y + k), Offset(x + k, y - k), stroke)
                        }
                        f == 0 -> drawCircle(line, 3.2.dp.toPx(), Offset(x, top - 6.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                        else -> {
                            val row = f - shape.baseFret
                            if (row in 0..3) drawCircle(dot, r, Offset(x, top + (row + 0.5f) * dy))
                        }
                    }
                }
            }
            if (shape.baseFret > 1) {
                Text(
                    "${shape.baseFret}",
                    fontSize = 9.sp,
                    color = line,
                    modifier = Modifier.offset(x = (-4).dp, y = 12.dp),
                )
            }
        }
    }
}

/** Afinador cromático pelo microfone. */
@SuppressLint("MissingPermission")
@Composable
fun TunerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.RECORD_AUDIO) }

    var reading by remember { mutableStateOf<PitchDetector.Reading?>(null) }

    LaunchedEffect(granted) {
        if (!granted) return@LaunchedEffect
        withContext(Dispatchers.Default) {
            val rate = 44100
            val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val size = 4096
            val rec = runCatching {
                AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, size * 2))
            }.getOrNull() ?: return@withContext
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                return@withContext
            }
            val shorts = ShortArray(size)
            val floats = FloatArray(size)
            val recent = ArrayDeque<Double>()
            try {
                rec.startRecording()
                while (isActive) {
                    var read = 0
                    while (read < size && isActive) {
                        val n = rec.read(shorts, read, size - read)
                        if (n <= 0) break
                        read += n
                    }
                    if (read < size) continue
                    for (i in 0 until size) floats[i] = shorts[i] / 32768f
                    val f = PitchDetector.detect(floats, rate)
                    if (f == null) {
                        recent.clear()
                        continue
                    }
                    recent.addLast(f)
                    if (recent.size > 3) recent.removeFirst()
                    val median = recent.sorted()[recent.size / 2]
                    val r = PitchDetector.reading(median)
                    withContext(Dispatchers.Main) { reading = r }
                }
            } finally {
                runCatching { rec.stop() }
                rec.release()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tuner)) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!granted) {
                    Text(stringResource(R.string.tuner_permission), textAlign = TextAlign.Center)
                } else {
                    TunerReadout(reading)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun TunerReadout(reading: PitchDetector.Reading?) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val r = reading
                val inTune = r != null && abs(r.cents) <= 5
                val color = when {
                    r == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    inTune -> Color(0xFF2E7D32)
                    else -> MaterialTheme.colorScheme.error
                }
                Text(
                    r?.let { "${it.note}${it.octave}" } ?: "—",
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                )
                Text(
                    r?.let { "%.1f Hz · %+d cents".format(it.frequency, it.cents) } ?: stringResource(R.string.tuner_play_note),
                    style = MaterialTheme.typography.bodyMedium,
                )
                // Agulha: -50 a +50 cents.
                Box(
                    Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.Center)
                            .size(2.dp, 24.dp)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant),
                    )
                    if (r != null) {
                        val frac = (r.cents.coerceIn(-50, 50) + 50) / 100f
                        Canvas(Modifier.matchParentSizeCompat()) {
                            val x = size.width * frac
                            drawCircle(color, size.height / 2.4f, Offset(x, size.height / 2))
                        }
                    }
                }
                Text(
                    stringResource(R.string.tuner_standard),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.fillMaxWidth().height(24.dp))

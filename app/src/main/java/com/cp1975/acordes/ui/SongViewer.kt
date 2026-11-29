package com.cp1975.acordes.ui

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import com.cp1975.acordes.music.MidiOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AvTimer
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cp1975.acordes.R
import com.cp1975.acordes.data.Song
import com.cp1975.acordes.music.Chords
import com.cp1975.acordes.music.Metronome
import com.cp1975.acordes.music.Pitch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

const val DEFAULT_SCROLL_SECONDS = 180
const val PREFS = "acordes"
const val PREF_STAGE = "stage"
const val PREF_ZONES = "zones"
const val PREF_DIAGRAMS = "diagrams"
const val PREF_MIDI = "midi"
const val PREF_MIDI_DEVICE = "midiDevice"
const val PREF_MIDI_CHANNEL = "midiChannel"

fun beatsPerBar(timeSig: String?): Int =
    timeSig?.substringBefore('/')?.trim()?.toIntOrNull()?.coerceIn(1, 16) ?: 4

fun formatDuration(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

fun parseDuration(text: String): Int? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val parts = t.split(':')
    val secs = when (parts.size) {
        1 -> parts[0].toIntOrNull()
        2 -> {
            val m = parts[0].toIntOrNull()
            val s = parts[1].toIntOrNull()
            if (m != null && s != null) m * 60 + s else null
        }
        else -> null
    }
    return secs?.coerceIn(10, 3600)
}

/** Cores de alto contraste para palcos escuros. */
@Composable
fun StageTheme(enabled: Boolean, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFFFC107),
            onPrimary = Color.Black,
            background = Color.Black,
            onBackground = Color(0xFFF0F0F0),
            surface = Color.Black,
            onSurface = Color(0xFFF0F0F0),
            onSurfaceVariant = Color(0xFFBDBDBD),
            surfaceVariant = Color(0xFF1E1E1E),
            secondaryContainer = Color(0xFF3A2F00),
            onSecondaryContainer = Color(0xFFFFE08A),
        ),
        typography = MaterialTheme.typography,
        content = content,
    )
}

/**
 * Mostra a cifra para tocar: transposição, capo, autoscroll, metrónomo, nota de referência,
 * modo palco, zonas de toque e pedais Bluetooth (teclas Page Down/Up, Espaço, Enter, setas).
 */
@Composable
fun SongViewer(
    song: Song,
    modifier: Modifier = Modifier,
    onPrev: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var fontSize by remember { mutableFloatStateOf(prefs.getFloat("fontSize", 16f)) }
    var stage by remember { mutableStateOf(prefs.getBoolean(PREF_STAGE, false)) }
    val zones = remember { prefs.getBoolean(PREF_ZONES, true) }
    var showSettings by remember { mutableStateOf(false) }
    var showTuner by remember { mutableStateOf(false) }
    var diagrams by remember { mutableStateOf(prefs.getBoolean(PREF_DIAGRAMS, false)) }

    // Ecrã sempre ligado enquanto uma cifra está aberta.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val metronome = remember { Metronome() }
    val beat by metronome.beat.collectAsState()
    DisposableEffect(Unit) { onDispose { metronome.stop() } }
    val bar = beatsPerBar(song.timeSig)
    // Ao mudar de música (setlist) com o metrónomo ligado, segue o tempo da nova música.
    LaunchedEffect(song.id, song.tempo, song.timeSig) {
        if (metronome.running) metronome.start(scope, song.tempo ?: 100, bar)
    }

    val baseKey = song.songKey?.takeIf { it.isNotBlank() } ?: Chords.detectKey(song.content)
    val soundingKey = Chords.transposeKey(baseKey, song.transpose)
    val shapeShift = song.transpose - song.capo
    val shapesKey = if (song.capo > 0) Chords.transposeKey(baseKey, shapeShift) else null
    val flats = Chords.shouldUseFlats(baseKey, shapeShift)
    val text = remember(song.content, shapeShift, flats) { Chords.transposeText(song.content, shapeShift, flats) }

    // MIDI: muda o patch do aparelho (ex.: GT-1000) quando a música abre.
    LaunchedEffect(song.id, song.midiProgram, song.midiBankMsb, song.midiBankLsb) {
        val program = song.midiProgram ?: return@LaunchedEffect
        if (!prefs.getBoolean(PREF_MIDI, false)) return@LaunchedEffect
        val ok = MidiOut.sendPatch(
            context,
            prefs.getString(PREF_MIDI_DEVICE, null),
            prefs.getInt(PREF_MIDI_CHANNEL, 1),
            program,
            song.midiBankMsb,
            song.midiBankLsb,
        )
        if (!ok) Toast.makeText(context, context.getString(R.string.midi_failed), Toast.LENGTH_SHORT).show()
    }

    // Faixa de acompanhamento.
    val player = remember(song.audioUri) { mutableStateOf<MediaPlayer?>(null) }
    var trackPlaying by remember(song.audioUri) { mutableStateOf(false) }
    var trackSeconds by remember(song.audioUri) { mutableStateOf<Int?>(null) }
    DisposableEffect(song.audioUri) {
        onDispose {
            player.value?.let { runCatching { it.stop() }; it.release() }
            player.value = null
        }
    }

    val vScroll = remember(song.id) { ScrollState(0) }
    val hScroll = remember(song.id) { ScrollState(0) }
    var autoscroll by remember(song.id) { mutableStateOf(false) }
    var viewportPx by remember { mutableIntStateOf(0) }
    val scrollSeconds by rememberUpdatedState(song.scrollSeconds ?: trackSeconds ?: DEFAULT_SCROLL_SECONDS)

    fun toggleTrack() {
        val uri = song.audioUri ?: return
        val current = player.value
        if (trackPlaying && current != null) {
            current.pause()
            trackPlaying = false
            autoscroll = false
            return
        }
        val mp = current ?: runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(context, Uri.parse(uri))
                prepare()
            }
        }.getOrNull()
        if (mp == null) {
            Toast.makeText(context, context.getString(R.string.track_failed), Toast.LENGTH_SHORT).show()
            return
        }
        player.value = mp
        trackSeconds = (mp.duration / 1000).takeIf { it > 10 }
        mp.setOnCompletionListener { trackPlaying = false }
        mp.start()
        trackPlaying = true
        autoscroll = true
    }

    LaunchedEffect(autoscroll, song.id) {
        if (!autoscroll) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val dt = (now - last) / 1_000_000_000f
            last = now
            val max = vScroll.maxValue
            if (max <= 0 || vScroll.value >= max) {
                autoscroll = false
                break
            }
            vScroll.scrollBy(max / scrollSeconds.toFloat() * dt)
        }
    }

    fun page() = (viewportPx * 0.85f).roundToInt().coerceAtLeast(100)
    fun forward() {
        if (vScroll.value >= vScroll.maxValue - 2 && onNext != null) {
            onNext()
        } else {
            scope.launch { vScroll.animateScrollTo((vScroll.value + page()).coerceAtMost(vScroll.maxValue)) }
        }
    }
    fun back() {
        if (vScroll.value <= 0 && onPrev != null) {
            onPrev()
        } else {
            scope.launch { vScroll.animateScrollTo((vScroll.value - page()).coerceAtLeast(0)) }
        }
    }

    fun setTranspose(value: Int) {
        var t = ((value % 12) + 12) % 12
        if (t > 6) t -= 12
        scope.launch { db.songs().setTranspose(song.id, t) }
    }
    fun setFont(value: Float) {
        fontSize = value.coerceIn(10f, 40f)
        prefs.edit().putFloat("fontSize", fontSize).apply()
    }
    fun setScrollSeconds(value: Int) {
        scope.launch { db.songs().update(song.copy(scrollSeconds = value.coerceIn(10, 3600))) }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(song.id, showSettings) {
        if (!showSettings) {
            delay(150)
            runCatching { focus.requestFocus() }
        }
    }

    StageTheme(stage) {
        val chordColor = MaterialTheme.colorScheme.primary
        val annotated = remember(text, chordColor) {
            buildAnnotatedString {
                text.lines().forEachIndexed { i, line ->
                    if (i > 0) append('\n')
                    if (Chords.isChordLine(line)) {
                        withStyle(SpanStyle(color = chordColor, fontWeight = FontWeight.Bold)) { append(line) }
                    } else {
                        append(line)
                    }
                }
            }
        }
        Surface(
            modifier = modifier
                .fillMaxSize()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.PageDown, Key.DirectionDown, Key.DirectionRight, Key.Spacebar, Key.Enter,
                        Key.NumPadEnter, Key.MediaNext,
                        -> { forward(); true }
                        Key.PageUp, Key.DirectionUp, Key.DirectionLeft, Key.MediaPrevious,
                        -> { back(); true }
                        else -> false
                    }
                }
                .focusRequester(focus)
                .focusable(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(song.title, style = MaterialTheme.typography.titleLarge)
                    val info = listOfNotNull(
                        song.artist.ifBlank { null },
                        if (song.capo > 0 && shapesKey != null) stringResource(R.string.capo_label, song.capo, shapesKey) else null,
                        song.tempo?.let { "$it BPM" },
                        song.timeSig,
                    )
                    if (info.isNotEmpty()) {
                        Text(
                            info.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { setTranspose(song.transpose - 1) }) {
                        Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.transpose_down))
                    }
                    val shift = if (song.transpose == 0) "" else " (${if (song.transpose > 0) "+" else ""}${song.transpose})"
                    Text(
                        stringResource(R.string.key_label, soundingKey ?: "—") + shift,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.clickable { setTranspose(0) }.padding(8.dp),
                    )
                    IconButton(onClick = { setTranspose(song.transpose + 1) }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.transpose_up))
                    }
                    Spacer(Modifier.width(8.dp))

                    IconToggleButton(checked = autoscroll, onCheckedChange = { autoscroll = it }) {
                        Icon(
                            if (autoscroll) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(if (autoscroll) R.string.stop_autoscroll else R.string.start_autoscroll),
                        )
                    }
                    if (autoscroll) {
                        IconButton(onClick = { setScrollSeconds((scrollSeconds * 1.15f).roundToInt()) }) {
                            Icon(Icons.Filled.FastRewind, contentDescription = stringResource(R.string.scroll_slower))
                        }
                        Text(formatDuration(scrollSeconds), style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { setScrollSeconds((scrollSeconds * 0.87f).roundToInt()) }) {
                            Icon(Icons.Filled.FastForward, contentDescription = stringResource(R.string.scroll_faster))
                        }
                    }

                    IconToggleButton(
                        checked = beat >= 0,
                        onCheckedChange = { on ->
                            when {
                                !on -> metronome.stop()
                                song.tempo == null -> showSettings = true
                                else -> metronome.start(scope, song.tempo, bar)
                            }
                        },
                    ) {
                        Icon(Icons.Filled.AvTimer, contentDescription = stringResource(R.string.metronome))
                    }
                    if (beat >= 0) BeatDots(beat, bar)

                    val root = Chords.rootIndex(soundingKey)
                    IconButton(onClick = { if (root != null) Pitch.play(scope, root) }, enabled = root != null) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = stringResource(R.string.play_pitch))
                    }
                    IconToggleButton(
                        checked = stage,
                        onCheckedChange = {
                            stage = it
                            prefs.edit().putBoolean(PREF_STAGE, it).apply()
                        },
                    ) {
                        Icon(Icons.Filled.Brightness4, contentDescription = stringResource(R.string.stage_mode))
                    }
                    if (song.audioUri != null) {
                        IconToggleButton(checked = trackPlaying, onCheckedChange = { toggleTrack() }) {
                            Icon(
                                if (trackPlaying) Icons.Filled.Stop else Icons.Filled.Audiotrack,
                                contentDescription = stringResource(R.string.backing_track),
                            )
                        }
                    }
                    IconToggleButton(
                        checked = diagrams,
                        onCheckedChange = {
                            diagrams = it
                            prefs.edit().putBoolean(PREF_DIAGRAMS, it).apply()
                        },
                    ) {
                        Icon(Icons.Filled.GridOn, contentDescription = stringResource(R.string.chord_diagrams))
                    }
                    IconButton(onClick = { showTuner = true }) {
                        Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.tuner))
                    }
                    TextButton(onClick = { setFont(fontSize - 2f) }) { Text("A−", fontSize = 14.sp) }
                    TextButton(onClick = { setFont(fontSize + 2f) }) { Text("A+", fontSize = 18.sp) }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.song_settings))
                    }
                }
                if (diagrams) {
                    val chordList = remember(text) { Chords.chordsIn(text) }
                    ChordStrip(chordList)
                }
                HorizontalDivider()
                key(song.id) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onSizeChanged { viewportPx = it.height }
                            .pointerInput(zones, song.id) {
                                if (zones) {
                                    detectTapGestures(onTap = { o ->
                                        val h = size.height
                                        when {
                                            o.y < h * 0.3f -> back()
                                            o.y > h * 0.7f -> forward()
                                        }
                                    })
                                }
                            },
                    ) {
                        Column(Modifier.fillMaxSize().verticalScroll(vScroll).padding(16.dp)) {
                            val notes = song.notes
                            if (!notes.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                ) {
                                    Text(notes, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(10.dp))
                                }
                            }
                            Box(Modifier.horizontalScroll(hScroll)) {
                                Text(
                                    annotated,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = fontSize.sp,
                                    lineHeight = (fontSize * 1.35f).sp,
                                    softWrap = false,
                                )
                            }
                            // Espaço no fim para a última linha poder subir até ao meio do ecrã.
                            Spacer(Modifier.size(1.dp, with(LocalDensity.current) { (viewportPx / 2).toDp() }))
                        }
                    }
                }
            }
        }
    }

    if (showTuner) TunerDialog(onDismiss = { showTuner = false })

    if (showSettings) {
        SongSettingsDialog(
            song = song,
            onDismiss = { showSettings = false },
            onSave = { updated ->
                showSettings = false
                scope.launch { db.songs().update(updated.copy(updatedAt = System.currentTimeMillis())) }
            },
        )
    }
}

@Composable
private fun BeatDots(beat: Int, bar: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 4.dp)) {
        for (i in 0 until bar.coerceAtMost(12)) {
            val on = i == beat
            Box(
                Modifier
                    .padding(2.dp)
                    .size(if (i == 0) 10.dp else 8.dp)
                    .background(
                        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        CircleShape,
                    ),
            )
        }
    }
}

private val TIME_SIGNATURES = listOf("2/4", "3/4", "4/4", "6/8", "12/8")

@Composable
fun SongSettingsDialog(song: Song, onDismiss: () -> Unit, onSave: (Song) -> Unit) {
    var capo by rememberSaveable { mutableStateOf(song.capo) }
    var tempo by rememberSaveable { mutableStateOf(song.tempo?.toString().orEmpty()) }
    var timeSig by rememberSaveable { mutableStateOf(song.timeSig.orEmpty()) }
    var duration by rememberSaveable { mutableStateOf(song.scrollSeconds?.let { formatDuration(it) }.orEmpty()) }
    var program by rememberSaveable { mutableStateOf(song.midiProgram?.toString().orEmpty()) }
    var msb by rememberSaveable { mutableStateOf(song.midiBankMsb?.toString().orEmpty()) }
    var lsb by rememberSaveable { mutableStateOf(song.midiBankLsb?.toString().orEmpty()) }
    var audioUri by rememberSaveable { mutableStateOf(song.audioUri) }
    val context = LocalContext.current
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            audioUri = uri.toString()
        }
    }
    val taps = remember { mutableStateListOf<Long>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.song_settings)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.capo), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { capo = (capo - 1).coerceAtLeast(0) }) { Icon(Icons.Filled.Remove, contentDescription = null) }
                    Text(capo.toString(), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { capo = (capo + 1).coerceAtMost(11) }) { Icon(Icons.Filled.Add, contentDescription = null) }
                }

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedTextField(
                        value = tempo,
                        onValueChange = { v -> tempo = v.filter { it.isDigit() }.take(3) },
                        label = { Text(stringResource(R.string.tempo_bpm)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            val now = System.nanoTime()
                            if (taps.isNotEmpty() && now - taps.last() > 2_000_000_000L) taps.clear()
                            taps.add(now)
                            if (taps.size > 6) taps.removeAt(0)
                            if (taps.size >= 2) {
                                val avg = (taps.last() - taps.first()) / (taps.size - 1).toDouble()
                                tempo = (60_000_000_000.0 / avg).roundToInt().coerceIn(30, 300).toString()
                            }
                        },
                        modifier = Modifier.padding(start = 8.dp),
                    ) { Text(stringResource(R.string.tap_tempo)) }
                }

                Text(
                    stringResource(R.string.time_signature),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TIME_SIGNATURES.forEach { ts ->
                        FilterChip(
                            selected = timeSig == ts,
                            onClick = { timeSig = if (timeSig == ts) "" else ts },
                            label = { Text(ts) },
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = duration,
                    onValueChange = { v -> duration = v.filter { it.isDigit() || it == ':' }.take(5) },
                    label = { Text(stringResource(R.string.scroll_duration)) },
                    placeholder = { Text(formatDuration(DEFAULT_SCROLL_SECONDS)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )

                Text(
                    stringResource(R.string.backing_track),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 16.dp),
                )
                val trackName = remember(audioUri) { audioUri?.let { displayName(context, Uri.parse(it)) ?: it } }
                Text(
                    trackName ?: stringResource(R.string.no_track),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                )
                Row {
                    TextButton(onClick = { pickAudio.launch(arrayOf("audio/*")) }) { Text(stringResource(R.string.choose)) }
                    if (audioUri != null) {
                        TextButton(onClick = { audioUri = null }) { Text(stringResource(R.string.remove)) }
                    }
                }

                Text(
                    stringResource(R.string.midi_patch),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Row {
                    NumberField(program, { program = it }, stringResource(R.string.midi_program), Modifier.weight(1f))
                    NumberField(msb, { msb = it }, stringResource(R.string.midi_bank_msb), Modifier.weight(1f).padding(start = 6.dp))
                    NumberField(lsb, { lsb = it }, stringResource(R.string.midi_bank_lsb), Modifier.weight(1f).padding(start = 6.dp))
                }
                Text(
                    stringResource(R.string.midi_patch_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    song.copy(
                        capo = capo,
                        tempo = tempo.toIntOrNull()?.coerceIn(30, 300),
                        timeSig = timeSig.ifBlank { null },
                        scrollSeconds = parseDuration(duration),
                        midiProgram = program.toIntOrNull()?.coerceIn(1, 128),
                        midiBankMsb = msb.toIntOrNull()?.coerceIn(0, 127),
                        midiBankLsb = lsb.toIntOrNull()?.coerceIn(0, 127),
                        audioUri = audioUri,
                    ),
                )
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(3)) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

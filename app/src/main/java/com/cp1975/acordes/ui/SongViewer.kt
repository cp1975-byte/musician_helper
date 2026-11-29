package com.cp1975.acordes.ui

import android.content.Context
import android.app.Activity
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
const val PREF_LYRICS_ONLY = "lyricsOnly"
const val PREF_FIT_WIDTH = "fitWidth"
const val PREF_NOTATION = "notation"
const val PREF_INSTRUMENT = "instrument"
const val PREF_LEFT_HANDED = "leftHanded"
const val PREF_SCROLL_DELAY = "scrollDelay"
const val PREF_THEME = "theme"

fun notationPref(prefs: android.content.SharedPreferences): Chords.Notation =
    runCatching { Chords.Notation.valueOf(prefs.getString(PREF_NOTATION, null) ?: "STANDARD") }.getOrDefault(Chords.Notation.STANDARD)

fun instrumentPref(prefs: android.content.SharedPreferences): com.cp1975.acordes.music.ChordShapes.Instrument =
    runCatching {
        com.cp1975.acordes.music.ChordShapes.Instrument.valueOf(prefs.getString(PREF_INSTRUMENT, null) ?: "GUITAR")
    }.getOrDefault(com.cp1975.acordes.music.ChordShapes.Instrument.GUITAR)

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

/** O que aparece no centro da barra de comando; toca-se para mudar (como no SongbookPro). */
private enum class InfoMode { KEY, CLOCK, POSITION }

/**
 * Ecrã da música, inspirado no OnSong e no SongbookPro:
 *  - barra de comando no topo (voltar, título, info que alterna tom/hora/posição, Ações rápidas);
 *  - Live Bar no canto inferior direito (autoscroll, metrónomo, faixa);
 *  - toque no meio mostra/esconde a barra (ecrã inteiro); em cima/em baixo muda de página;
 *  - deslizar para os lados muda de música na setlist; pedais Bluetooth (Page Down/Up, setas, Espaço).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongViewer(
    song: Song,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    chromeVisible: Boolean,
    /** Ícone à esquerda da barra (por omissão "voltar"; no ecrã principal é o menu ☰). */
    navigationIcon: (@Composable () -> Unit)? = null,
    onChromeChange: (Boolean) -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    onPrev: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    position: Pair<Int, Int>? = null,
    onEdit: (() -> Unit)? = null,
) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var fontSize by remember { mutableFloatStateOf(prefs.getFloat("fontSize", 16f)) }
    var stage by remember { mutableStateOf(prefs.getBoolean(PREF_STAGE, false)) }
    var diagrams by remember { mutableStateOf(prefs.getBoolean(PREF_DIAGRAMS, false)) }
    var lyricsOnly by remember { mutableStateOf(prefs.getBoolean(PREF_LYRICS_ONLY, false)) }
    var fitWidth by remember { mutableStateOf(prefs.getBoolean(PREF_FIT_WIDTH, true)) }
    val zones = remember { prefs.getBoolean(PREF_ZONES, true) }
    val notation = remember { notationPref(prefs) }
    val instrument = remember { instrumentPref(prefs) }
    val leftHanded = remember { prefs.getBoolean(PREF_LEFT_HANDED, false) }
    val scrollDelay = remember { prefs.getInt(PREF_SCROLL_DELAY, 0) }
    var showSettings by remember { mutableStateOf(false) }
    var showTuner by remember { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }
    var infoMode by rememberSaveable { mutableStateOf(InfoMode.KEY) }

    // Ecrã sempre ligado enquanto uma cifra está aberta.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    // Ecrã inteiro: esconde também as barras do sistema.
    val window = (context as? Activity)?.window
    LaunchedEffect(chromeVisible, window) {
        val w = window ?: return@LaunchedEffect
        val c = WindowCompat.getInsetsController(w, view)
        if (chromeVisible) {
            c.show(WindowInsetsCompat.Type.systemBars())
        } else {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(window) {
        onDispose { window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars()) } }
    }

    val metronome = remember { Metronome() }
    val beat by metronome.beat.collectAsState()
    DisposableEffect(Unit) { onDispose { metronome.stop() } }
    val bar = beatsPerBar(song.timeSig)
    LaunchedEffect(song.id, song.tempo, song.timeSig) {
        if (metronome.running) metronome.start(scope, song.tempo ?: 100, bar)
    }

    val baseKey = song.songKey?.takeIf { it.isNotBlank() } ?: Chords.detectKey(song.content)
    val soundingKey = Chords.transposeKey(baseKey, song.transpose)
    val shapeShift = song.transpose - song.capo
    val shapesKey = if (song.capo > 0) Chords.transposeKey(baseKey, shapeShift) else null
    val flats = Chords.shouldUseFlats(baseKey, shapeShift)
    val text = remember(song.content, shapeShift, flats) { Chords.transposeText(song.content, shapeShift, flats) }
    fun keyName(k: String?) = k?.let { Chords.displayChord(it, notation) }

    // MIDI: muda o patch do aparelho quando a música abre.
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
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    val scrollSeconds by rememberUpdatedState(song.scrollSeconds ?: trackSeconds ?: DEFAULT_SCROLL_SECONDS)

    LaunchedEffect(autoscroll, song.id) {
        if (!autoscroll) return@LaunchedEffect
        // Atraso antes de começar (definido nas Definições).
        if (scrollDelay > 0 && vScroll.value == 0) delay(scrollDelay * 1000L)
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

    fun toggleMetronome() {
        when {
            metronome.running -> metronome.stop()
            song.tempo == null -> showSettings = true
            else -> metronome.start(scope, song.tempo, bar)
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
    fun setCapo(value: Int) {
        scope.launch { db.songs().update(song.copy(capo = value.coerceIn(0, 11))) }
    }
    fun setFont(value: Float) {
        fontSize = value.coerceIn(10f, 40f)
        prefs.edit().putFloat("fontSize", fontSize).apply()
    }
    fun setScrollSeconds(value: Int) {
        scope.launch { db.songs().update(song.copy(scrollSeconds = value.coerceIn(10, 3600))) }
    }
    fun savePref(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()

    val focus = remember { FocusRequester() }
    LaunchedEffect(song.id, showSettings, showActions) {
        if (!showSettings && !showActions) {
            delay(150)
            runCatching { focus.requestFocus() }
        }
    }

    // Texto a mostrar (com notação escolhida e, se pedido, só a letra).
    val lines = remember(text, lyricsOnly) {
        val src = if (lyricsOnly) Chords.lyricsOnly(text) else text
        src.lines().map { it to (!lyricsOnly && Chords.isChordLine(it)) }
    }
    val maxChars = remember(lines, notation) { lines.maxOfOrNull { (l, c) -> Chords.displayLine(l, c, notation).length } ?: 0 }

    // Ajustar à largura: reduz a letra só o necessário para nenhuma linha sair do ecrã.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val charPxAt100 = remember(density) {
        measurer.measure("0000000000", TextStyle(fontFamily = FontFamily.Monospace, fontSize = 100.sp)).size.width / 10f
    }
    val contentPadPx = with(density) { 32.dp.toPx() }
    val effectiveFont = if (fitWidth && maxChars > 0 && viewportWidthPx > 0 && charPxAt100 > 0f) {
        val fit = (viewportWidthPx - contentPadPx) / maxChars * 100f / charPxAt100
        minOf(fontSize, fit).coerceAtLeast(8f)
    } else {
        fontSize
    }

    StageTheme(stage) {
        val chordColor = MaterialTheme.colorScheme.primary
        val annotated = remember(lines, chordColor, notation) {
            buildAnnotatedString {
                lines.forEachIndexed { i, (line, isChord) ->
                    if (i > 0) append('\n')
                    val shown = Chords.displayLine(line, isChord, notation)
                    if (isChord) {
                        withStyle(SpanStyle(color = chordColor, fontWeight = FontWeight.Bold)) { append(shown) }
                    } else {
                        append(shown)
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
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    if (chromeVisible) {
                        CommandBar(
                            title = song.title,
                            subtitle = song.artist,
                            info = when (infoMode) {
                                InfoMode.KEY -> {
                                    val k = keyName(soundingKey) ?: "—"
                                    if (song.capo > 0) "$k · Capo ${song.capo}" else k
                                }
                                InfoMode.CLOCK -> rememberClock()
                                InfoMode.POSITION -> position?.let { "${it.first + 1}/${it.second}" } ?: ""
                            },
                            onInfoClick = {
                                infoMode = when (infoMode) {
                                    InfoMode.KEY -> InfoMode.CLOCK
                                    InfoMode.CLOCK -> if (position != null) InfoMode.POSITION else InfoMode.KEY
                                    InfoMode.POSITION -> InfoMode.KEY
                                }
                            },
                            onBack = onBack,
                            navigationIcon = navigationIcon,
                            actions = actions,
                            onQuickActions = { showActions = true },
                        )
                    }
                    if (position != null && position.second > 0) {
                        // Linha fina de progresso na setlist (como no OnSong).
                        LinearProgressIndicator(
                            progress = { (position.first + 1f) / position.second },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                        )
                    }
                    if (diagrams && !lyricsOnly) {
                        val chordList = remember(text) { Chords.chordsIn(text) }
                        ChordStrip(chordList, instrument = instrument, leftHanded = leftHanded, notation = notation)
                    }
                    if (chromeVisible) HorizontalDivider()
                    key(song.id) {
                        var dragX by remember { mutableFloatStateOf(0f) }
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .onSizeChanged {
                                    viewportPx = it.height
                                    viewportWidthPx = it.width
                                }
                                .pointerInput(zones, song.id, chromeVisible) {
                                    detectTapGestures(onTap = { o ->
                                        val h = size.height
                                        when {
                                            zones && o.y < h * 0.3f -> back()
                                            zones && o.y > h * 0.7f -> forward()
                                            else -> onChromeChange(!chromeVisible)
                                        }
                                    })
                                }
                                .then(
                                    if (fitWidth && (onPrev != null || onNext != null)) {
                                        Modifier.pointerInput(song.id) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { dragX = 0f },
                                                onHorizontalDrag = { _, dx -> dragX += dx },
                                                onDragEnd = {
                                                    val limit = size.width * 0.18f
                                                    if (dragX < -limit) onNext?.invoke()
                                                    if (dragX > limit) onPrev?.invoke()
                                                },
                                            )
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Column(Modifier.fillMaxSize().verticalScroll(vScroll).padding(16.dp)) {
                                if (!chromeVisible) {
                                    Text(song.title, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(8.dp))
                                }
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
                                Box(if (fitWidth) Modifier else Modifier.horizontalScroll(hScroll)) {
                                    Text(
                                        annotated,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = effectiveFont.sp,
                                        lineHeight = (effectiveFont * 1.35f).sp,
                                        softWrap = false,
                                    )
                                }
                                Spacer(Modifier.size(1.dp, with(density) { (viewportPx / 2).toDp() }))
                            }
                        }
                    }
                }

                // Live Bar: botões grandes para usar a tocar.
                LiveBar(
                    autoscroll = autoscroll,
                    onAutoscroll = { autoscroll = !autoscroll },
                    metronomeOn = beat >= 0,
                    beat = beat,
                    bar = bar,
                    onMetronome = { toggleMetronome() },
                    hasTrack = song.audioUri != null,
                    trackPlaying = trackPlaying,
                    onTrack = { toggleTrack() },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                )
            }
        }

        if (showActions) {
            QuickActionsSheet(
                onDismiss = { showActions = false },
                keyLabel = (keyName(soundingKey) ?: "—") +
                    if (song.transpose == 0) "" else " (${if (song.transpose > 0) "+" else ""}${song.transpose})",
                onTranspose = { setTranspose(song.transpose + it) },
                onResetKey = { setTranspose(0) },
                capo = song.capo,
                capoShapes = keyName(shapesKey),
                onCapo = { setCapo(song.capo + it) },
                fontSize = fontSize.roundToInt(),
                onFont = { setFont(fontSize + it) },
                scrollLabel = formatDuration(scrollSeconds),
                onScroll = { faster -> setScrollSeconds((scrollSeconds * if (faster) 0.87f else 1.15f).roundToInt()) },
                lyricsOnly = lyricsOnly,
                onLyricsOnly = { lyricsOnly = it; savePref(PREF_LYRICS_ONLY, it) },
                fitWidth = fitWidth,
                onFitWidth = { fitWidth = it; savePref(PREF_FIT_WIDTH, it) },
                diagrams = diagrams,
                onDiagrams = { diagrams = it; savePref(PREF_DIAGRAMS, it) },
                stage = stage,
                onStage = { stage = it; savePref(PREF_STAGE, it) },
                canPitch = Chords.rootIndex(soundingKey) != null,
                onPitch = { Chords.rootIndex(soundingKey)?.let { Pitch.play(scope, it) } },
                onTuner = { showActions = false; showTuner = true },
                onSongSettings = { showActions = false; showSettings = true },
                onEdit = onEdit?.let { e -> { showActions = false; e() } },
                onShare = { showActions = false; shareSong(context, song) },
                onPrint = { showActions = false; printSongs(context, song.title, listOf(song), notation) },
            )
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
private fun rememberClock(): String {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }
    return remember(now / 60_000) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
}

@Composable
private fun CommandBar(
    title: String,
    subtitle: String,
    info: String,
    onInfoClick: () -> Unit,
    onBack: () -> Unit,
    navigationIcon: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    onQuickActions: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navigationIcon != null) navigationIcon() else BackButton(onBack)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (info.isNotBlank()) {
            Surface(
                onClick = onInfoClick,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                Text(
                    info,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    maxLines = 1,
                )
            }
        }
        actions()
        IconButton(onClick = onQuickActions) {
            Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.quick_actions))
        }
    }
}

@Composable
private fun LiveBar(
    autoscroll: Boolean,
    onAutoscroll: () -> Unit,
    metronomeOn: Boolean,
    beat: Int,
    bar: Int,
    onMetronome: () -> Unit,
    hasTrack: Boolean,
    trackPlaying: Boolean,
    onTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.End) {
        if (hasTrack) {
            LiveButton(
                icon = if (trackPlaying) Icons.Filled.Stop else Icons.Filled.Audiotrack,
                label = stringResource(R.string.backing_track),
                active = trackPlaying,
                onClick = onTrack,
            )
        }
        Box(contentAlignment = Alignment.Center) {
            val flash = metronomeOn && beat == 0
            LiveButton(
                icon = Icons.Filled.AvTimer,
                label = stringResource(R.string.metronome),
                active = metronomeOn,
                highlight = flash,
                onClick = onMetronome,
            )
            if (metronomeOn) {
                Text(
                    "${beat + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                )
            }
        }
        LiveButton(
            icon = if (autoscroll) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            label = stringResource(if (autoscroll) R.string.stop_autoscroll else R.string.start_autoscroll),
            active = autoscroll,
            onClick = onAutoscroll,
            large = true,
        )
    }
}

@Composable
private fun LiveButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    highlight: Boolean = false,
    large: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val container = when {
        highlight -> scheme.tertiary
        active -> scheme.primary
        else -> scheme.surfaceVariant.copy(alpha = 0.92f)
    }
    val content = if (active || highlight) scheme.onPrimary else scheme.onSurfaceVariant
    FloatingActionButton(
        onClick = onClick,
        containerColor = container,
        contentColor = content,
        modifier = Modifier.size(if (large) 64.dp else 52.dp),
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(if (large) 32.dp else 26.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickActionsSheet(
    onDismiss: () -> Unit,
    keyLabel: String,
    onTranspose: (Int) -> Unit,
    onResetKey: () -> Unit,
    capo: Int,
    capoShapes: String?,
    onCapo: (Int) -> Unit,
    fontSize: Int,
    onFont: (Float) -> Unit,
    scrollLabel: String,
    onScroll: (faster: Boolean) -> Unit,
    lyricsOnly: Boolean,
    onLyricsOnly: (Boolean) -> Unit,
    fitWidth: Boolean,
    onFitWidth: (Boolean) -> Unit,
    diagrams: Boolean,
    onDiagrams: (Boolean) -> Unit,
    stage: Boolean,
    onStage: (Boolean) -> Unit,
    canPitch: Boolean,
    onPitch: () -> Unit,
    onTuner: () -> Unit,
    onSongSettings: () -> Unit,
    onEdit: (() -> Unit)?,
    onShare: () -> Unit,
    onPrint: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.quick_actions), style = MaterialTheme.typography.titleMedium)

            StepperRow(stringResource(R.string.key), keyLabel, { onTranspose(-1) }, { onTranspose(1) }, onLabelClick = onResetKey)
            StepperRow(
                stringResource(R.string.capo),
                if (capo == 0) "0" else if (capoShapes != null) "$capo ($capoShapes)" else "$capo",
                { onCapo(-1) },
                { onCapo(1) },
            )
            StepperRow(stringResource(R.string.font_size), "$fontSize", { onFont(-2f) }, { onFont(2f) })
            StepperRow(stringResource(R.string.autoscroll), scrollLabel, { onScroll(false) }, { onScroll(true) })

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = lyricsOnly, onClick = { onLyricsOnly(!lyricsOnly) }, label = { Text(stringResource(R.string.lyrics_only)) })
                FilterChip(selected = fitWidth, onClick = { onFitWidth(!fitWidth) }, label = { Text(stringResource(R.string.fit_width)) })
                FilterChip(selected = diagrams, onClick = { onDiagrams(!diagrams) }, label = { Text(stringResource(R.string.chord_diagrams)) })
                FilterChip(selected = stage, onClick = { onStage(!stage) }, label = { Text(stringResource(R.string.stage_mode)) })
            }
            HorizontalDivider()
            ActionRow(Icons.Filled.GraphicEq, stringResource(R.string.play_pitch), enabled = canPitch, onClick = onPitch)
            ActionRow(Icons.Filled.Mic, stringResource(R.string.tuner), onClick = onTuner)
            ActionRow(Icons.Filled.Tune, stringResource(R.string.song_settings), onClick = onSongSettings)
            if (onEdit != null) ActionRow(Icons.Filled.Edit, stringResource(R.string.edit_song), onClick = onEdit)
            ActionRow(Icons.Filled.Share, stringResource(R.string.share_chordpro), onClick = onShare)
            ActionRow(Icons.Filled.Print, stringResource(R.string.print_pdf), onClick = onPrint)
        }
    }
}

@Composable
private fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, onLabelClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onMinus) { Icon(Icons.Filled.Remove, contentDescription = null) }
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .then(if (onLabelClick != null) Modifier.clickable(onClick = onLabelClick) else Modifier)
                .padding(horizontal = 4.dp),
        )
        IconButton(onClick = onPlus) { Icon(Icons.Filled.Add, contentDescription = null) }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(label) },
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
    )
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

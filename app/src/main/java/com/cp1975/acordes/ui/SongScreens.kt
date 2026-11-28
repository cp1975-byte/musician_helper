package com.cp1975.acordes.ui

import androidx.compose.ui.res.stringResource
import com.cp1975.acordes.R
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cp1975.acordes.data.SetlistWithCount
import com.cp1975.acordes.data.Song
import com.cp1975.acordes.music.Chords
import kotlinx.coroutines.launch

/** Mostra a cifra com transposição e tamanho de letra. Usado na música e no modo setlist. */
@Composable
fun SongViewer(song: Song, modifier: Modifier = Modifier) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("acordes", Context.MODE_PRIVATE) }
    var fontSize by remember { mutableFloatStateOf(prefs.getFloat("fontSize", 16f)) }

    // Ecrã sempre ligado enquanto uma cifra está aberta.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val transpose = song.transpose
    val baseKey = song.songKey?.takeIf { it.isNotBlank() } ?: Chords.detectKey(song.content)
    val flats = Chords.shouldUseFlats(baseKey, transpose)
    val text = remember(song.content, transpose, flats) { Chords.transposeText(song.content, transpose, flats) }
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

    fun setTranspose(value: Int) {
        var t = ((value % 12) + 12) % 12
        if (t > 6) t -= 12
        scope.launch { db.songs().setTranspose(song.id, t) }
    }

    fun setFont(value: Float) {
        fontSize = value.coerceIn(10f, 36f)
        prefs.edit().putFloat("fontSize", fontSize).apply()
    }

    Column(modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(song.title, style = MaterialTheme.typography.titleLarge)
            if (song.artist.isNotBlank()) {
                Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { setTranspose(transpose - 1) }) {
                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.transpose_down))
            }
            val keyNow = Chords.transposeKey(baseKey, transpose) ?: "—"
            val shift = if (transpose == 0) "" else " (${if (transpose > 0) "+" else ""}$transpose)"
            Text(
                stringResource(R.string.key_label, keyNow) + shift,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.clickable { setTranspose(0) }.padding(8.dp),
            )
            IconButton(onClick = { setTranspose(transpose + 1) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.transpose_up))
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { setFont(fontSize - 2f) }) { Text("A−", fontSize = 14.sp) }
            TextButton(onClick = { setFont(fontSize + 2f) }) { Text("A+", fontSize = 18.sp) }
        }
        HorizontalDivider()
        key(song.id) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                Text(
                    annotated,
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.35f).sp,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongScreen(id: Long, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val song by remember(id) { db.songs().observe(id) }.collectAsState(initial = null)
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var addToSetlist by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = { addToSetlist = true }) {
                        Icon(Icons.Filled.LibraryAdd, contentDescription = stringResource(R.string.add_to_setlist))
                    }
                    IconButton(onClick = { onEdit(id) }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit)) }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        val url = song?.sourceUrl
                        if (!url.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.open_original)) },
                                leadingIcon = { Icon(Icons.Filled.OpenInBrowser, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_song)) },
                            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                },
            )
        },
    ) { p ->
        val s = song
        if (s != null) SongViewer(s, Modifier.padding(p))
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_song_q),
            text = stringResource(R.string.delete_song_text),
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                val s = song
                scope.launch {
                    if (s != null) db.songs().delete(s)
                    onBack()
                }
            },
        )
    }
    if (addToSetlist) {
        AddToSetlistDialog(songId = id, onDismiss = { addToSetlist = false })
    }
}

@Composable
fun AddToSetlistDialog(songId: Long, onDismiss: () -> Unit) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val setlists by remember { db.setlists().observeSetlists() }.collectAsState(initial = emptyList())
    val bands by remember { db.setlists().observeBands() }.collectAsState(initial = emptyList())
    val bandNames = bands.associate { it.id to it.name }
    val sorted = setlists.sortedWith(compareBy<SetlistWithCount>({ bandNames[it.setlist.bandId] ?: "￿" }, { it.setlist.name.lowercase() }))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_to_setlist_title)) },
        text = {
            if (sorted.isEmpty()) {
                Text(stringResource(R.string.no_setlists_yet))
            } else {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(sorted, key = { it.setlist.id }) { item ->
                        val band = bandNames[item.setlist.bandId]
                        ListItem(
                            headlineContent = { Text(item.setlist.name) },
                            supportingContent = { Text(band ?: stringResource(R.string.no_band)) },
                            modifier = Modifier.clickable {
                                scope.launch {
                                    db.setlists().addSongs(item.setlist.id, listOf(songId))
                                    Toast.makeText(context, context.getString(R.string.added_to, item.setlist.name), Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSongScreen(id: Long, onBack: () -> Unit, onSaved: (Long, Boolean) -> Unit) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var artist by rememberSaveable { mutableStateOf("") }
    var songKey by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var original by remember { mutableStateOf<Song?>(null) }

    LaunchedEffect(id) {
        if (id != 0L) {
            val s = db.songs().get(id)
            original = s
            if (!loaded && s != null) {
                title = s.title
                artist = s.artist
                songKey = s.songKey.orEmpty()
                content = s.content
                loaded = true
            }
        }
    }

    fun save() {
        scope.launch {
            val key = songKey.trim().ifBlank { null }
            val o = original
            if (id == 0L || o == null) {
                val newId = db.songs().insert(
                    Song(title = title.trim(), artist = artist.trim(), songKey = key, content = content),
                )
                onSaved(newId, true)
            } else {
                db.songs().update(
                    o.copy(
                        title = title.trim(),
                        artist = artist.trim(),
                        songKey = key,
                        content = content,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                onSaved(id, false)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id == 0L) stringResource(R.string.new_song) else stringResource(R.string.edit_song)) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    TextButton(onClick = { save() }, enabled = loaded && title.isNotBlank()) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { p ->
        Column(
            Modifier
                .padding(p)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.title)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text(stringResource(R.string.artist)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            OutlinedTextField(
                value = songKey,
                onValueChange = { songKey = it },
                label = { Text(stringResource(R.string.original_key)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text(stringResource(R.string.chord_sheet)) },
                supportingText = { Text(stringResource(R.string.chord_sheet_help)) },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                minLines = 15,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

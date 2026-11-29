package com.cp1975.acordes.ui

import androidx.compose.ui.res.stringResource
import com.cp1975.acordes.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.RadioButton
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TravelExplore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cp1975.acordes.data.Song

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsScreen(
    onOpen: (Long) -> Unit,
    onNew: () -> Unit,
    onImport: () -> Unit,
    onSettings: () -> Unit,
    onSearchOnline: () -> Unit,
) {
    val db = rememberDb()
    val songs by remember { db.songs().observeAll() }.collectAsState(initial = null)
    var query by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE) }
    var sort by remember { mutableStateOf(runCatching { SongSort.valueOf(prefs.getString("sort", null) ?: "TITLE") }.getOrDefault(SongSort.TITLE)) }
    var sortMenu by remember { mutableStateOf(false) }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    val allTags = remember(songs) { songs.orEmpty().flatMap { tagsOf(it) }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() } }
    val filtered = remember(songs, query, sort, tag) {
        val base = songs.orEmpty().filter { s -> tag == null || tagsOf(s).any { it.equals(tag, true) } }
        val sorted = when (sort) {
            SongSort.TITLE -> base.sortedBy { it.title.normalized() }
            SongSort.ARTIST -> base.sortedWith(compareBy<Song>({ it.artist.normalized().ifBlank { "\uFFFF" } }, { it.title.normalized() }))
            SongSort.RECENT -> base.sortedByDescending { it.updatedAt }
        }
        filterSongs(sorted, query)
    }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val importFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val n = importSongFiles(context, db, uris)
            snackbar.showSnackbar(context.resources.getQuantityString(R.plurals.files_imported, n, n))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_songs)) },
                actions = {
                    IconButton(onClick = onSearchOnline) {
                        Icon(Icons.Filled.TravelExplore, contentDescription = stringResource(R.string.search_online))
                    }
                    IconButton(onClick = { importFiles.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Filled.Description, contentDescription = stringResource(R.string.import_files))
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.sort))
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            listOf(
                                SongSort.TITLE to R.string.sort_title,
                                SongSort.ARTIST to R.string.sort_artist,
                                SongSort.RECENT to R.string.sort_recent,
                            ).forEach { (mode, label) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(label)) },
                                    leadingIcon = { RadioButton(selected = sort == mode, onClick = null) },
                                    onClick = {
                                        sort = mode
                                        sortMenu = false
                                        prefs.edit().putString("sort", mode.name).apply()
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onNew) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_song)) }
        },
    ) { p ->
        Column(Modifier.padding(p).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(stringResource(R.string.search_songs_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear)) } }
                } else {
                    null
                },
                singleLine = true,
            )
            if (allTags.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(selected = tag == null, onClick = { tag = null }, label = { Text(stringResource(R.string.all_songs)) })
                    allTags.forEach { t ->
                        FilterChip(selected = tag.equals(t, true), onClick = { tag = if (tag.equals(t, true)) null else t }, label = { Text(t) })
                    }
                }
            }
            val list = songs
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(stringResource(R.string.songs_empty))
                filtered.isEmpty() -> EmptyState(stringResource(R.string.no_songs_found))
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(filtered, key = { it.id }) { song -> SongRow(song) { onOpen(song.id) } }
                }
            }
        }
    }
}

@Composable
fun SongRow(song: Song, onClick: () -> Unit) {
    val key = song.songKey
    val sub = listOfNotNull(song.artist.ifBlank { null }, tagsOf(song).takeIf { it.isNotEmpty() }?.joinToString(", ") { "#$it" })
    ListItem(
        headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (sub.isNotEmpty()) {
            { Text(sub.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        } else {
            null
        },
        trailingContent = if (!key.isNullOrBlank()) {
            { Text(key, color = MaterialTheme.colorScheme.primary) }
        } else {
            null
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
    HorizontalDivider()
}

fun filterSongs(songs: List<Song>, query: String): List<Song> {
    val q = query.trim().normalized()
    if (q.isEmpty()) return songs
    val inMeta = songs.filter { it.title.normalized().contains(q) || it.artist.normalized().contains(q) }
    val inLyrics = songs.filter { it !in inMeta && it.content.normalized().contains(q) }
    return inMeta + inLyrics
}

enum class SongSort { TITLE, ARTIST, RECENT }

fun tagsOf(song: Song): List<String> =
    song.tags.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

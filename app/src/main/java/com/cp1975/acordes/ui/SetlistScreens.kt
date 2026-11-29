package com.cp1975.acordes.ui

import androidx.compose.ui.res.stringResource
import com.cp1975.acordes.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cp1975.acordes.data.Band
import com.cp1975.acordes.data.Setlist
import com.cp1975.acordes.data.SetlistEntry
import com.cp1975.acordes.data.SetlistWithCount
import com.cp1975.acordes.data.Site
import com.cp1975.acordes.data.Song
import kotlinx.coroutines.launch

private data class SetlistEdit(val setlist: Setlist?, val bandId: Long?)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetlistsScreen(onOpen: (Long) -> Unit) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val bands by remember { db.setlists().observeBands() }.collectAsState(initial = emptyList())
    val setlists by remember { db.setlists().observeSetlists() }.collectAsState(initial = emptyList())
    val collapsed = remember { mutableStateMapOf<Long, Boolean>() }

    var fabMenu by remember { mutableStateOf(false) }
    var newBand by remember { mutableStateOf(false) }
    var renameBand by remember { mutableStateOf<Band?>(null) }
    var deleteBand by remember { mutableStateOf<Band?>(null) }
    var editSetlist by remember { mutableStateOf<SetlistEdit?>(null) }
    var deleteSetlist by remember { mutableStateOf<Setlist?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_setlists)) }) },
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { fabMenu = true }) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.create)) }
                DropdownMenu(expanded = fabMenu, onDismissRequest = { fabMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.new_band_folder)) },
                        leadingIcon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null) },
                        onClick = { fabMenu = false; newBand = true },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.new_setlist)) },
                        leadingIcon = { Icon(Icons.Filled.PlaylistAdd, contentDescription = null) },
                        onClick = { fabMenu = false; editSetlist = SetlistEdit(null, null) },
                    )
                }
            }
        },
    ) { p ->
        if (bands.isEmpty() && setlists.isEmpty()) {
            EmptyState(
                stringResource(R.string.setlists_empty),
                Modifier.padding(p),
            )
        } else {
            LazyColumn(Modifier.padding(p).fillMaxSize()) {
                bands.forEach { band ->
                    val inBand = setlists.filter { it.setlist.bandId == band.id }
                    val open = collapsed[band.id] != true
                    item(key = "band-${band.id}") {
                        BandHeader(
                            band = band,
                            count = inBand.size,
                            open = open,
                            onToggle = { collapsed[band.id] = open },
                            onNewSetlist = { editSetlist = SetlistEdit(null, band.id) },
                            onRename = { renameBand = band },
                            onDelete = { deleteBand = band },
                        )
                    }
                    if (open) {
                        items(inBand, key = { "sl-${it.setlist.id}" }) { item ->
                            SetlistRow(
                                item = item,
                                indent = true,
                                onClick = { onOpen(item.setlist.id) },
                                onEdit = { editSetlist = SetlistEdit(item.setlist, item.setlist.bandId) },
                                onDelete = { deleteSetlist = item.setlist },
                            )
                        }
                    }
                }
                val loose = setlists.filter { it.setlist.bandId == null }
                if (loose.isNotEmpty()) {
                    item(key = "loose") {
                        Text(
                            stringResource(R.string.no_band),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                        )
                    }
                    items(loose, key = { "sl-${it.setlist.id}" }) { item ->
                        SetlistRow(
                            item = item,
                            indent = false,
                            onClick = { onOpen(item.setlist.id) },
                            onEdit = { editSetlist = SetlistEdit(item.setlist, null) },
                            onDelete = { deleteSetlist = item.setlist },
                        )
                    }
                }
            }
        }
    }

    if (newBand) {
        NameDialog(title = stringResource(R.string.new_band), onDismiss = { newBand = false }) { name ->
            newBand = false
            scope.launch { db.setlists().insertBand(Band(name = name)) }
        }
    }
    renameBand?.let { band ->
        NameDialog(title = stringResource(R.string.rename), initial = band.name, onDismiss = { renameBand = null }) { name ->
            renameBand = null
            scope.launch { db.setlists().updateBand(band.copy(name = name)) }
        }
    }
    deleteBand?.let { band ->
        ConfirmDialog(
            title = stringResource(R.string.delete_named_q, band.name),
            text = stringResource(R.string.delete_band_text),
            onDismiss = { deleteBand = null },
            onConfirm = {
                deleteBand = null
                scope.launch { db.setlists().deleteBand(band) }
            },
        )
    }
    editSetlist?.let { edit ->
        SetlistDialog(
            edit = edit,
            bands = bands,
            onDismiss = { editSetlist = null },
            onSave = { name, bandId ->
                editSetlist = null
                scope.launch {
                    val existing = edit.setlist
                    if (existing == null) {
                        db.setlists().insertSetlist(Setlist(name = name, bandId = bandId))
                    } else {
                        db.setlists().updateSetlist(existing.copy(name = name, bandId = bandId))
                    }
                }
            },
        )
    }
    deleteSetlist?.let { s ->
        ConfirmDialog(
            title = stringResource(R.string.delete_named_q, s.name),
            text = stringResource(R.string.delete_setlist_text),
            onDismiss = { deleteSetlist = null },
            onConfirm = {
                deleteSetlist = null
                scope.launch { db.setlists().deleteSetlist(s) }
            },
        )
    }
}

@Composable
private fun BandHeader(
    band: Band,
    count: Int,
    open: Boolean,
    onToggle: () -> Unit,
    onNewSetlist: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        leadingContent = {
            Icon(
                if (open) Icons.Filled.FolderOpen else Icons.Filled.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        headlineContent = { Text(band.name, fontWeight = FontWeight.SemiBold) },
        supportingContent = { Text(quantity(R.plurals.setlists_count, count)) },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.band_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.new_setlist_here)) }, onClick = { menu = false; onNewSetlist() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete_band)) }, onClick = { menu = false; onDelete() })
                }
            }
        },
        modifier = Modifier.clickable(onClick = onToggle),
    )
    HorizontalDivider()
}

@Composable
private fun SetlistRow(
    item: SetlistWithCount,
    indent: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        leadingContent = { Icon(Icons.Filled.LibraryMusic, contentDescription = null) },
        headlineContent = { Text(item.setlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(quantity(R.plurals.songs_count, item.songCount)) },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.setlist_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.edit_move_band)) }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete_setlist)) }, onClick = { menu = false; onDelete() })
                }
            }
        },
        modifier = Modifier.clickable(onClick = onClick).padding(start = if (indent) 24.dp else 0.dp),
    )
}

@Composable
private fun SetlistDialog(
    edit: SetlistEdit,
    bands: List<Band>,
    onDismiss: () -> Unit,
    onSave: (String, Long?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(edit.setlist?.name.orEmpty()) }
    var bandId by remember { mutableStateOf(edit.bandId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (edit.setlist == null) stringResource(R.string.new_setlist) else stringResource(R.string.edit_setlist)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.setlist_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.band), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    val options = listOf<Pair<Long?, String>>(null to stringResource(R.string.no_band)) + bands.map { it.id to it.name }
                    options.forEach { (id, label) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { bandId = id },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = bandId == id, onClick = { bandId = id })
                            Text(label)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), bandId) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetlistScreen(
    id: Long,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit,
    onSearchOnline: (siteId: Long, query: String) -> Unit,
) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val setlist by remember(id) { db.setlists().observeSetlist(id) }.collectAsState(initial = null)
    val entries by remember(id) { db.setlists().observeEntries(id) }.collectAsState(initial = null)
    val allSongs by remember { db.songs().observeAll() }.collectAsState(initial = emptyList())
    var adding by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    var searchOnline by remember { mutableStateOf<String?>(null) }
    val sites by remember { db.sites().observeAll() }.collectAsState(initial = emptyList())
    val context = LocalContext.current
    val keyLabel = stringResource(R.string.key_label, "%s")

    fun move(from: Int, to: Int) {
        val ids = entries.orEmpty().map { it.entryId }.toMutableList()
        if (to !in ids.indices) return
        val moved = ids.removeAt(from)
        ids.add(to, moved)
        scope.launch { db.setlists().reorder(ids) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(setlist?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(
                        onClick = { shareSetlist(context, setlist?.name.orEmpty(), entries.orEmpty(), keyLabel) },
                        enabled = !entries.isNullOrEmpty(),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share_setlist))
                    }
                    IconButton(onClick = { onPlay(0) }, enabled = !entries.isNullOrEmpty()) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.play_setlist))
                    }
                },
            )
        },
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { addMenu = true }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_songs))
                }
                DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.add_from_library)) },
                        leadingIcon = { Icon(Icons.Filled.LibraryMusic, contentDescription = null) },
                        onClick = { addMenu = false; adding = true },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.search_online)) },
                        leadingIcon = { Icon(Icons.Filled.TravelExplore, contentDescription = null) },
                        onClick = { addMenu = false; searchOnline = "" },
                    )
                }
            }
        },
    ) { p ->
        val list = entries
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState(stringResource(R.string.setlist_empty), Modifier.padding(p))
            else -> LazyColumn(Modifier.padding(p).fillMaxSize()) {
                itemsIndexed(list, key = { _, e -> e.entryId }) { i, e ->
                    ListItem(
                        leadingContent = {
                            Text("${i + 1}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(28.dp))
                        },
                        headlineContent = { Text(e.song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            val key = com.cp1975.acordes.music.Chords.transposeKey(
                                e.song.songKey ?: com.cp1975.acordes.music.Chords.detectKey(e.song.content),
                                e.song.transpose,
                            )
                            Text(listOfNotNull(e.song.artist.ifBlank { null }, key?.let { stringResource(R.string.key_label, it) }).joinToString(" · "))
                        },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { move(i, i - 1) }, enabled = i > 0) {
                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.move_up))
                                }
                                IconButton(onClick = { move(i, i + 1) }, enabled = i < list.lastIndex) {
                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.move_down))
                                }
                                IconButton(onClick = { scope.launch { db.setlists().deleteEntry(e.entryId) } }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_from_setlist))
                                }
                            }
                        },
                        modifier = Modifier.clickable { onPlay(i) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (adding) {
        AddSongsDialog(
            songs = allSongs,
            onDismiss = { adding = false },
            onAdd = { ids ->
                adding = false
                scope.launch { db.setlists().addSongs(id, ids) }
            },
            onSearchOnline = { q ->
                adding = false
                searchOnline = q
            },
        )
    }
    searchOnline?.let { initial ->
        OnlineSearchDialog(
            initialQuery = initial,
            sites = sites,
            onDismiss = { searchOnline = null },
            onSearch = { siteId, q ->
                searchOnline = null
                onSearchOnline(siteId, q)
            },
        )
    }
}

@Composable
private fun AddSongsDialog(
    songs: List<Song>,
    onDismiss: () -> Unit,
    onAdd: (List<Long>) -> Unit,
    onSearchOnline: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val selected = remember { mutableStateListOf<Long>() }
    val filtered = remember(songs, query) { filterSongs(songs, query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_songs)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(stringResource(R.string.search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (songs.isEmpty()) {
                    Text(stringResource(R.string.library_empty), modifier = Modifier.padding(top = 16.dp))
                }
                TextButton(onClick = { onSearchOnline(query.trim()) }) {
                    Icon(Icons.Filled.TravelExplore, contentDescription = null)
                    Text(
                        if (query.isBlank()) stringResource(R.string.search_online)
                        else stringResource(R.string.search_online_for, query.trim()),
                        modifier = Modifier.padding(start = 6.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LazyColumn(Modifier.heightIn(max = 380.dp).padding(top = 8.dp)) {
                    items(filtered, key = { it.id }) { song ->
                        val checked = song.id in selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { if (checked) selected.remove(song.id) else selected.add(song.id) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (it) selected.add(song.id) else selected.remove(song.id) },
                            )
                            Column {
                                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (song.artist.isNotBlank()) {
                                    Text(
                                        song.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(selected.toList()) }, enabled = selected.isNotEmpty()) {
                Text(if (selected.isEmpty()) stringResource(R.string.add) else stringResource(R.string.add_n, selected.size))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Modo palco: percorre as músicas da setlist com Anterior / Seguinte. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetlistPlayScreen(setlistId: Long, startIndex: Int, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val db = rememberDb()
    val setlist by remember(setlistId) { db.setlists().observeSetlist(setlistId) }.collectAsState(initial = null)
    val entries by remember(setlistId) { db.setlists().observeEntries(setlistId) }.collectAsState(initial = emptyList())
    var index by rememberSaveable { mutableIntStateOf(startIndex) }
    val safeIndex = index.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
    val entry = entries.getOrNull(safeIndex)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "${setlist?.name.orEmpty()}  ${if (entries.isEmpty()) "" else "${safeIndex + 1}/${entries.size}"}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    if (entry != null) {
                        IconButton(onClick = { onEdit(entry.song.id) }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit)) }
                    }
                },
            )
        },
        bottomBar = {
            BottomAppBar {
                FilledTonalButton(onClick = { index = safeIndex - 1 }, enabled = safeIndex > 0, modifier = Modifier.padding(start = 8.dp)) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = null)
                    Text(stringResource(R.string.previous))
                }
                Spacer(Modifier.weight(1f))
                val next = entries.getOrNull(safeIndex + 1)
                FilledTonalButton(onClick = { index = safeIndex + 1 }, enabled = next != null, modifier = Modifier.padding(end = 8.dp)) {
                    Text(next?.song?.title ?: stringResource(R.string.end), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
                    Icon(Icons.Filled.ChevronRight, contentDescription = null)
                }
            }
        },
    ) { p ->
        if (entry != null) {
            SongViewer(
                entry.song,
                Modifier.padding(p),
                onPrev = if (safeIndex > 0) ({ index = safeIndex - 1 }) else null,
                onNext = if (safeIndex < entries.lastIndex) ({ index = safeIndex + 1 }) else null,
            )
        }
    }
}


/** Partilha a setlist como texto simples: "1. Título — Artista (Tom: G)". */
fun shareSetlist(context: android.content.Context, name: String, entries: List<SetlistEntry>, keyLabel: String) {
    val lines = entries.mapIndexed { i, e ->
        val key = com.cp1975.acordes.music.Chords.transposeKey(
            e.song.songKey ?: com.cp1975.acordes.music.Chords.detectKey(e.song.content),
            e.song.transpose,
        )
        buildString {
            append(i + 1).append(". ").append(e.song.title)
            if (e.song.artist.isNotBlank()) append(" — ").append(e.song.artist)
            if (key != null) append(" (").append(keyLabel.replace("%s", key)).append(")")
        }
    }
    val text = (listOf(name, "") + lines).joinToString("\n")
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_SUBJECT, name)
        putExtra(android.content.Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(android.content.Intent.createChooser(send, name)) }
}

private const val PREF_LAST_SITE = "lastSearchSite"

/** Escolher o site e o termo para procurar uma música online e juntá-la a esta setlist. */
@Composable
private fun OnlineSearchDialog(
    initialQuery: String,
    sites: List<Site>,
    onDismiss: () -> Unit,
    onSearch: (siteId: Long, query: String) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE) }
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var siteId by rememberSaveable { mutableStateOf(prefs.getLong(PREF_LAST_SITE, -1L)) }
    val selected = sites.firstOrNull { it.id == siteId } ?: sites.firstOrNull()

    fun go() {
        val s = selected ?: return
        if (query.isBlank()) return
        prefs.edit().putLong(PREF_LAST_SITE, s.id).apply()
        onSearch(s.id, query.trim())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_online)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.search_online_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { go() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.site),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
                if (sites.isEmpty()) {
                    Text(stringResource(R.string.no_sites))
                }
                Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                    sites.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().clickable { siteId = s.id },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected?.id == s.id, onClick = { siteId = s.id })
                            Text(s.name)
                        }
                    }
                }
                Text(
                    stringResource(R.string.search_online_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { go() }, enabled = selected != null && query.isNotBlank()) {
                Text(stringResource(R.string.search))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

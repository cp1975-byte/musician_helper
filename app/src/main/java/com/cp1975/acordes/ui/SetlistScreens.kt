package com.cp1975.acordes.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cp1975.acordes.data.Band
import com.cp1975.acordes.data.Setlist
import com.cp1975.acordes.data.SetlistWithCount
import com.cp1975.acordes.data.Song
import kotlinx.coroutines.launch

private data class SetlistEdit(val setlist: Setlist?, val bandId: Long?)

private fun plural(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"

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
        topBar = { TopAppBar(title = { Text("Setlists") }) },
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { fabMenu = true }) { Icon(Icons.Filled.Add, contentDescription = "Criar") }
                DropdownMenu(expanded = fabMenu, onDismissRequest = { fabMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Nova banda (pasta)") },
                        leadingIcon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null) },
                        onClick = { fabMenu = false; newBand = true },
                    )
                    DropdownMenuItem(
                        text = { Text("Nova setlist") },
                        leadingIcon = { Icon(Icons.Filled.PlaylistAdd, contentDescription = null) },
                        onClick = { fabMenu = false; editSetlist = SetlistEdit(null, null) },
                    )
                }
            }
        },
    ) { p ->
        if (bands.isEmpty() && setlists.isEmpty()) {
            EmptyState(
                "Cria uma banda (pasta) e depois as setlists dentro dela.\n\nCarrega em + para começar.",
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
                            "Sem banda",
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
        NameDialog(title = "Nova banda", onDismiss = { newBand = false }) { name ->
            newBand = false
            scope.launch { db.setlists().insertBand(Band(name = name)) }
        }
    }
    renameBand?.let { band ->
        NameDialog(title = "Mudar nome", initial = band.name, onDismiss = { renameBand = null }) { name ->
            renameBand = null
            scope.launch { db.setlists().updateBand(band.copy(name = name)) }
        }
    }
    deleteBand?.let { band ->
        ConfirmDialog(
            title = "Apagar ${band.name}?",
            text = "As setlists desta banda não são apagadas: passam para \"Sem banda\".",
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
            title = "Apagar ${s.name}?",
            text = "As músicas continuam na biblioteca.",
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
        supportingContent = { Text(plural(count, "setlist", "setlists")) },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Opções da banda") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Nova setlist aqui") }, onClick = { menu = false; onNewSetlist() })
                    DropdownMenuItem(text = { Text("Mudar nome") }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text("Apagar banda") }, onClick = { menu = false; onDelete() })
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
        supportingContent = { Text(plural(item.songCount, "música", "músicas")) },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Opções da setlist") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Editar / mudar de banda") }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Apagar setlist") }, onClick = { menu = false; onDelete() })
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
        title = { Text(if (edit.setlist == null) "Nova setlist" else "Editar setlist") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome (ex.: Concerto 12 Dez)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Banda", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    val options = listOf<Pair<Long?, String>>(null to "Sem banda") + bands.map { it.id to it.name }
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
            TextButton(onClick = { onSave(name.trim(), bandId) }, enabled = name.isNotBlank()) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetlistScreen(id: Long, onBack: () -> Unit, onPlay: (Int) -> Unit) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val setlist by remember(id) { db.setlists().observeSetlist(id) }.collectAsState(initial = null)
    val entries by remember(id) { db.setlists().observeEntries(id) }.collectAsState(initial = null)
    val allSongs by remember { db.songs().observeAll() }.collectAsState(initial = emptyList())
    var adding by remember { mutableStateOf(false) }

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
                    IconButton(onClick = { onPlay(0) }, enabled = !entries.isNullOrEmpty()) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Tocar setlist")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Adicionar músicas") }
        },
    ) { p ->
        val list = entries
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState("Setlist vazia.\n\nCarrega em + para adicionar músicas.", Modifier.padding(p))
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
                            Text(listOfNotNull(e.song.artist.ifBlank { null }, key?.let { "Tom: $it" }).joinToString(" · "))
                        },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { move(i, i - 1) }, enabled = i > 0) {
                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Subir")
                                }
                                IconButton(onClick = { move(i, i + 1) }, enabled = i < list.lastIndex) {
                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Descer")
                                }
                                IconButton(onClick = { scope.launch { db.setlists().deleteEntry(e.entryId) } }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Tirar da setlist")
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
        )
    }
}

@Composable
private fun AddSongsDialog(songs: List<Song>, onDismiss: () -> Unit, onAdd: (List<Long>) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val selected = remember { mutableStateListOf<Long>() }
    val filtered = remember(songs, query) { filterSongs(songs, query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar músicas") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Pesquisar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (songs.isEmpty()) {
                    Text("A biblioteca está vazia.", modifier = Modifier.padding(top = 16.dp))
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
                Text(if (selected.isEmpty()) "Adicionar" else "Adicionar (${selected.size})")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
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
                        IconButton(onClick = { onEdit(entry.song.id) }) { Icon(Icons.Filled.Edit, contentDescription = "Editar") }
                    }
                },
            )
        },
        bottomBar = {
            BottomAppBar {
                FilledTonalButton(onClick = { index = safeIndex - 1 }, enabled = safeIndex > 0, modifier = Modifier.padding(start = 8.dp)) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = null)
                    Text("Anterior")
                }
                Spacer(Modifier.weight(1f))
                val next = entries.getOrNull(safeIndex + 1)
                FilledTonalButton(onClick = { index = safeIndex + 1 }, enabled = next != null, modifier = Modifier.padding(end = 8.dp)) {
                    Text(next?.song?.title ?: "Fim", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
                    Icon(Icons.Filled.ChevronRight, contentDescription = null)
                }
            }
        },
    ) { p ->
        if (entry != null) SongViewer(entry.song, Modifier.padding(p))
    }
}


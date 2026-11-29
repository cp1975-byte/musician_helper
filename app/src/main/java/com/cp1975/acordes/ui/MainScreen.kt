package com.cp1975.acordes.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cp1975.acordes.R
import com.cp1975.acordes.data.SetlistEntry
import com.cp1975.acordes.data.Song
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * O que está a tocar no ecrã principal: uma música solta ou uma setlist (com a posição).
 * Fica guardado, para a app abrir onde ficou.
 */
object PlayerState {
    var songId by mutableStateOf<Long?>(null)
    var setlistId by mutableStateOf<Long?>(null)
    var index by mutableIntStateOf(0)

    private const val K_SONG = "player.song"
    private const val K_SET = "player.set"
    private const val K_INDEX = "player.index"

    fun load(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        songId = p.getLong(K_SONG, -1L).takeIf { it > 0 }
        setlistId = p.getLong(K_SET, -1L).takeIf { it > 0 }
        index = p.getInt(K_INDEX, 0)
    }

    private fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(K_SONG, songId ?: -1L)
            .putLong(K_SET, setlistId ?: -1L)
            .putInt(K_INDEX, index)
            .apply()
    }

    fun openSong(context: Context, id: Long) {
        songId = id
        setlistId = null
        index = 0
        save(context)
    }

    fun openSet(context: Context, id: Long, at: Int) {
        setlistId = id
        index = at
        save(context)
    }

    fun setIndex(context: Context, at: Int) {
        index = at
        save(context)
    }

    fun clear(context: Context) {
        songId = null
        setlistId = null
        index = 0
        save(context)
    }
}

private enum class DrawerMode { SONGS, SETS }

/**
 * Ecrã principal, como no SongbookPro e no OnSong: a música ocupa o ecrã todo e tudo o resto
 * (biblioteca, setlists, pesquisa, definições) está no menu lateral ☰.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onEditSong: (Long) -> Unit,
    onNewSong: () -> Unit,
    onSearchOnline: (setlistId: Long?) -> Unit,
    onManageSetlist: (Long) -> Unit,
    onManageSetlists: () -> Unit,
    onSites: () -> Unit,
    onSettings: () -> Unit,
) {
    val db = rememberDb()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    var chrome by rememberSaveable { mutableStateOf(true) }

    val setId = PlayerState.setlistId
    val songId = PlayerState.songId
    val entries by remember(setId) {
        if (setId == null) flowOf(emptyList<SetlistEntry>()) else db.setlists().observeEntries(setId)
    }.collectAsState(initial = emptyList())
    val setlist by remember(setId) {
        if (setId == null) flowOf(null) else db.setlists().observeSetlist(setId)
    }.collectAsState(initial = null)
    val single by remember(songId) {
        if (songId == null) flowOf(null) else db.songs().observe(songId)
    }.collectAsState(initial = null)

    val importFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val n = importSongFiles(context, db, uris)
            snackbar.showSnackbar(context.resources.getQuantityString(R.plurals.files_imported, n, n))
        }
    }

    fun closeDrawer() = scope.launch { drawer.close() }
    BackHandler(enabled = drawer.isOpen) { closeDrawer() }

    val menuIcon: @Composable () -> Unit = {
        IconButton(onClick = { scope.launch { drawer.open() } }) {
            Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.open_menu))
        }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        // Só se abre pelo botão ☰, para o deslizar lateral servir para mudar de música.
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            ModalDrawerSheet(Modifier.widthIn(max = 360.dp)) {
                DrawerContent(
                    currentSongId = if (setId != null) entries.getOrNull(PlayerState.index)?.song?.id else songId,
                    currentSetId = setId,
                    onOpenSong = { id ->
                        PlayerState.openSong(context, id)
                        closeDrawer()
                    },
                    onOpenSet = { id, at ->
                        PlayerState.openSet(context, id, at)
                        chrome = true
                        closeDrawer()
                    },
                    onNewSong = { closeDrawer(); onNewSong() },
                    onSearchOnline = { forSet -> closeDrawer(); onSearchOnline(forSet) },
                    onImportFiles = { importFiles.launch(arrayOf("*/*")) },
                    onManageSetlist = { closeDrawer(); onManageSetlist(it) },
                    onManageSetlists = { closeDrawer(); onManageSetlists() },
                    onSites = { closeDrawer(); onSites() },
                    onSettings = { closeDrawer(); onSettings() },
                )
            }
        },
    ) {
        Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { p ->
            val safe = PlayerState.index.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
            val entry = entries.getOrNull(safe)
            when {
                setId != null && entry != null -> SongViewer(
                    entry.song,
                    Modifier.padding(p),
                    onBack = {},
                    navigationIcon = menuIcon,
                    chromeVisible = chrome,
                    onChromeChange = { chrome = it },
                    onPrev = if (safe > 0) ({ PlayerState.setIndex(context, safe - 1) }) else null,
                    onNext = if (safe < entries.lastIndex) ({ PlayerState.setIndex(context, safe + 1) }) else null,
                    position = safe to entries.size,
                    onEdit = { onEditSong(entry.song.id) },
                    actions = {
                        setlist?.let { sl ->
                            TextButton(onClick = { onManageSetlist(sl.id) }) {
                                Text(sl.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 110.dp))
                            }
                        }
                    },
                )
                setId == null && single != null -> {
                    val s = single!!
                    SongViewer(
                        s,
                        Modifier.padding(p),
                        onBack = {},
                        navigationIcon = menuIcon,
                        chromeVisible = chrome,
                        onChromeChange = { chrome = it },
                        onEdit = { onEditSong(s.id) },
                        actions = { SongMenuActions(s, onEdit = onEditSong, onDeleted = { PlayerState.clear(context) }) },
                    )
                }
                else -> Welcome(
                    modifier = Modifier.padding(p),
                    menuIcon = menuIcon,
                    onOpenLibrary = { scope.launch { drawer.open() } },
                    onSearchOnline = { onSearchOnline(null) },
                    onNewSong = onNewSong,
                    onImportFiles = { importFiles.launch(arrayOf("*/*")) },
                )
            }
        }
    }
}

@Composable
private fun Welcome(
    modifier: Modifier,
    menuIcon: @Composable () -> Unit,
    onOpenLibrary: () -> Unit,
    onSearchOnline: () -> Unit,
    onNewSong: () -> Unit,
    onImportFiles: () -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            menuIcon()
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.welcome_text),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 16.dp),
            )
            Button(onClick = onSearchOnline, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.TravelExplore, contentDescription = null)
                Text(stringResource(R.string.search_online), modifier = Modifier.padding(start = 8.dp))
            }
            FilledTonalButton(onClick = onOpenLibrary, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Icon(Icons.Filled.LibraryMusic, contentDescription = null)
                Text(stringResource(R.string.open_library), modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = onNewSong, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.new_song), modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = onImportFiles, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Icon(Icons.Filled.Description, contentDescription = null)
                Text(stringResource(R.string.import_files), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrawerContent(
    currentSongId: Long?,
    currentSetId: Long?,
    onOpenSong: (Long) -> Unit,
    onOpenSet: (Long, Int) -> Unit,
    onNewSong: () -> Unit,
    onSearchOnline: (setlistId: Long?) -> Unit,
    onImportFiles: () -> Unit,
    onManageSetlist: (Long) -> Unit,
    onManageSetlists: () -> Unit,
    onSites: () -> Unit,
    onSettings: () -> Unit,
) {
    val db = rememberDb()
    var mode by rememberSaveable { mutableStateOf(if (currentSetId != null) DrawerMode.SETS else DrawerMode.SONGS) }
    var browseSet by rememberSaveable { mutableStateOf(currentSetId) }

    Column(Modifier.fillMaxHeight()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings)) }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            SegmentedButton(
                selected = mode == DrawerMode.SONGS,
                onClick = { mode = DrawerMode.SONGS },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                icon = {},
            ) { Text(stringResource(R.string.tab_songs)) }
            SegmentedButton(
                selected = mode == DrawerMode.SETS,
                onClick = { mode = DrawerMode.SETS },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                icon = {},
            ) { Text(stringResource(R.string.tab_setlists)) }
        }

        Box(Modifier.weight(1f)) {
            if (mode == DrawerMode.SONGS) {
                SongsPanel(currentSongId, onOpenSong)
            } else {
                val open = browseSet
                if (open == null) {
                    SetsPanel(currentSetId, onPick = { browseSet = it })
                } else {
                    SetSongsPanel(
                        setlistId = open,
                        currentSetId = currentSetId,
                        currentSongId = currentSongId,
                        onBack = { browseSet = null },
                        onPlay = { at -> onOpenSet(open, at) },
                        onEdit = { onManageSetlist(open) },
                        onSearchOnline = { onSearchOnline(open) },
                    )
                }
            }
        }

        HorizontalDivider()
        if (mode == DrawerMode.SONGS) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(onClick = { onSearchOnline(null) }) {
                    Icon(Icons.Filled.TravelExplore, contentDescription = null)
                    Text(stringResource(R.string.search_online), modifier = Modifier.padding(start = 6.dp))
                }
                TextButton(onClick = onNewSong) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(stringResource(R.string.new_song), modifier = Modifier.padding(start = 6.dp))
                }
                TextButton(onClick = onImportFiles) {
                    Icon(Icons.Filled.Description, contentDescription = null)
                    Text(stringResource(R.string.import_files), modifier = Modifier.padding(start = 6.dp))
                }
            }
        } else {
            NavigationDrawerItem(
                label = { Text(stringResource(R.string.manage_setlists)) },
                icon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                selected = false,
                onClick = onManageSetlists,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        NavigationDrawerItem(
            label = { Text(stringResource(R.string.tab_sites)) },
            icon = { Icon(Icons.Filled.Public, contentDescription = null) },
            selected = false,
            onClick = onSites,
            modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun SongsPanel(currentSongId: Long?, onOpenSong: (Long) -> Unit) {
    val db = rememberDb()
    val songs by remember { db.songs().observeAll() }.collectAsState(initial = null)
    var query by rememberSaveable { mutableStateOf("") }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    val allTags = remember(songs) { songs.orEmpty().flatMap { tagsOf(it) }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() } }
    val filtered = remember(songs, query, tag) {
        filterSongs(songs.orEmpty().filter { s -> tag == null || tagsOf(s).any { it.equals(tag, true) } }, query)
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_songs_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                { IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear)) } }
            } else {
                null
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
            else -> LazyColumn(Modifier.fillMaxSize().padding(top = 4.dp)) {
                items(filtered, key = { it.id }) { s ->
                    DrawerSongRow(s, selected = s.id == currentSongId, number = null) { onOpenSong(s.id) }
                }
            }
        }
    }
}

@Composable
private fun DrawerSongRow(song: Song, selected: Boolean, number: Int?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .background(if (selected) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number != null) {
            Text("$number", style = MaterialTheme.typography.titleSmall, color = scheme.primary, modifier = Modifier.width(30.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            if (song.artist.isNotBlank()) {
                Text(song.artist, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val key = com.cp1975.acordes.music.Chords.transposeKey(song.songKey, song.transpose)
        if (!key.isNullOrBlank()) Text(key, style = MaterialTheme.typography.labelLarge, color = scheme.primary)
    }
}

@Composable
private fun SetsPanel(currentSetId: Long?, onPick: (Long) -> Unit) {
    val db = rememberDb()
    val bands by remember { db.setlists().observeBands() }.collectAsState(initial = emptyList())
    val setlists by remember { db.setlists().observeSetlists() }.collectAsState(initial = emptyList())
    val collapsed = remember { mutableStateMapOf<Long, Boolean>() }
    if (bands.isEmpty() && setlists.isEmpty()) {
        EmptyState(stringResource(R.string.setlists_empty_drawer))
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        bands.forEach { band ->
            val inBand = setlists.filter { it.setlist.bandId == band.id }
            val open = collapsed[band.id] != true
            item(key = "b${band.id}") {
                Row(
                    Modifier.fillMaxWidth().clickable { collapsed[band.id] = open }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(band.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 12.dp).weight(1f))
                    Text("${inBand.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (open) {
                items(inBand, key = { "s${it.setlist.id}" }) { sl ->
                    SetRow(sl.setlist.name, sl.songCount, sl.setlist.id == currentSetId, indent = true) { onPick(sl.setlist.id) }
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
                    modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
                )
            }
            items(loose, key = { "s${it.setlist.id}" }) { sl ->
                SetRow(sl.setlist.name, sl.songCount, sl.setlist.id == currentSetId, indent = false) { onPick(sl.setlist.id) }
            }
        }
    }
}

@Composable
private fun SetRow(name: String, count: Int, selected: Boolean, indent: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = if (indent) 24.dp else 8.dp, end = 8.dp, top = 1.dp, bottom = 1.dp)
            .background(if (selected) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.LibraryMusic, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(name, modifier = Modifier.padding(start = 12.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(quantity(R.plurals.songs_count, count), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun SetSongsPanel(
    setlistId: Long,
    currentSetId: Long?,
    currentSongId: Long?,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit,
    onEdit: () -> Unit,
    onSearchOnline: () -> Unit,
) {
    val db = rememberDb()
    val setlist by remember(setlistId) { db.setlists().observeSetlist(setlistId) }.collectAsState(initial = null)
    val entries by remember(setlistId) { db.setlists().observeEntries(setlistId) }.collectAsState(initial = emptyList<SetlistEntry>())
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(setlist?.name.orEmpty(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val known = entries.mapNotNull { it.song.scrollSeconds }
                val total = if (known.isEmpty()) "" else " · " + (if (known.size < entries.size) "≈ " else "") + formatDuration(known.sum())
                Text(
                    quantity(R.plurals.songs_count, entries.size) + total,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_setlist)) }
            IconButton(onClick = { onPlay(0) }, enabled = entries.isNotEmpty()) {
                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.play_setlist))
            }
        }
        if (entries.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.setlist_empty_drawer), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = onSearchOnline) {
                    Icon(Icons.Filled.TravelExplore, contentDescription = null)
                    Text(stringResource(R.string.search_online), modifier = Modifier.padding(start = 8.dp))
                }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.add_from_library)) }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(entries, key = { _, e -> e.entryId }) { i, e ->
                    DrawerSongRow(
                        e.song,
                        selected = currentSetId == setlistId && e.song.id == currentSongId,
                        number = i + 1,
                    ) { onPlay(i) }
                }
                item {
                    TextButton(onClick = onSearchOnline, modifier = Modifier.padding(start = 12.dp)) {
                        Icon(Icons.Filled.TravelExplore, contentDescription = null)
                        Text(stringResource(R.string.search_online), modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
    }
}

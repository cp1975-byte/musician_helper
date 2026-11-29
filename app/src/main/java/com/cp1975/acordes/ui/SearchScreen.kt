package com.cp1975.acordes.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cp1975.acordes.R
import com.cp1975.acordes.data.AppDatabase
import com.cp1975.acordes.data.Site
import com.cp1975.acordes.data.Song
import com.cp1975.acordes.importer.ImportedSong
import com.cp1975.acordes.importer.Importer
import com.cp1975.acordes.importer.PageFetcher
import com.cp1975.acordes.importer.SearchParsers
import com.cp1975.acordes.importer.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI

private const val PREF_SEARCH_SITE = "lastSearchSite"

private fun hostOf(url: String): String? =
    runCatching { URI(url.trim()).host }.getOrNull()?.lowercase()?.removePrefix("www.")

private fun isUltimateGuitar(site: Site) = hostOf(site.url)?.contains("ultimate-guitar") == true

/** Pesquisa numa fonte e devolve as versões encontradas (null = não foi possível contactar a fonte). */
private suspend fun searchSite(context: Context, site: Site, query: String): List<SearchResult>? {
    if (isUltimateGuitar(site)) return searchUltimateGuitar(context, query)
    val host = hostOf(site.url)
    var reached = false

    // 1) Página do artista no próprio site (ex.: cifraclub.com.br/rui-veloso/), filtrada pelo resto do termo.
    val root = site.url.trim().trimEnd('/')
    val queryWords = SearchParsers.words(query)
    var artistSongs: List<SearchResult> = emptyList()
    for (slug in SearchParsers.artistCandidates(query).take(4)) {
        val pageUrl = "$root/$slug"
        val html = PageFetcher.fetch(context, pageUrl, settleMs = 700, timeoutMs = 15_000) ?: continue
        reached = true
        val songs = withContext(Dispatchers.Default) { SearchParsers.parseArtistPage(html, pageUrl, slug, site.name) }
        if (songs.size < 3) continue
        val slugWords = slug.split('-')
        val rest = queryWords.filterNot { it in slugWords }
        val matched = SearchParsers.filterByWords(songs, rest)
        if (matched.isNotEmpty()) return matched
        if (artistSongs.isEmpty()) artistSongs = songs
    }

    // 2) Motores de pesquisa, só dentro do site: Google primeiro, depois DuckDuckGo e Bing.
    PageFetcher.acceptGoogleConsent()
    PageFetcher.fetch(context, SearchParsers.googleUrl(query, host), settleMs = 1200)?.let { html ->
        reached = true
        val r = withContext(Dispatchers.Default) { SearchParsers.parseGoogle(html, host, site.name) }
        if (r.isNotEmpty()) return r
    }
    PageFetcher.fetch(context, SearchParsers.duckDuckGoUrl(query, host))?.let { html ->
        reached = true
        val r = withContext(Dispatchers.Default) { SearchParsers.parseDuckDuckGo(html, host, site.name) }
        if (r.isNotEmpty()) return r
    }
    PageFetcher.fetch(context, SearchParsers.bingUrl(query, host), settleMs = 1200)?.let { html ->
        reached = true
        val r = withContext(Dispatchers.Default) { SearchParsers.parseBing(html, host, site.name) }
        if (r.isNotEmpty()) return r
    }

    // 3) Pelo menos as músicas do artista, se o encontrámos.
    if (artistSongs.isNotEmpty()) return artistSongs
    return if (reached) emptyList() else null
}

private suspend fun searchUltimateGuitar(context: Context, query: String): List<SearchResult>? {
    val url = SearchParsers.ultimateGuitarUrl(query)
    var reached = false
    // A página pode montar a lista com JavaScript ou mostrar uma verificação: tenta com esperas maiores.
    for (wait in listOf(2500L, 6000L)) {
        val html = PageFetcher.fetch(context, url, settleMs = wait, timeoutMs = 30_000) ?: continue
        reached = true
        val r = withContext(Dispatchers.Default) {
            SearchParsers.parseUltimateGuitar(html).ifEmpty { SearchParsers.parseUltimateGuitarLinks(html) }
        }
        if (r.isNotEmpty()) return r
    }
    // Alternativa: Google (e depois DuckDuckGo) dentro do Ultimate Guitar.
    PageFetcher.acceptGoogleConsent()
    PageFetcher.fetch(context, SearchParsers.googleUrl("$query chords", "ultimate-guitar.com"), settleMs = 1200)?.let { html ->
        reached = true
        val r = withContext(Dispatchers.Default) {
            SearchParsers.parseGoogle(html, "ultimate-guitar.com", "Ultimate Guitar").filter { "/tab/" in it.url }
        }
        if (r.isNotEmpty()) return r
    }
    PageFetcher.fetch(context, SearchParsers.duckDuckGoUrl("$query chords", "ultimate-guitar.com"))?.let { html ->
        reached = true
        val r = withContext(Dispatchers.Default) {
            SearchParsers.parseDuckDuckGo(html, "ultimate-guitar.com", "Ultimate Guitar").filter { "/tab/" in it.url }
        }
        if (r.isNotEmpty()) return r
    }
    return if (reached) emptyList() else null
}

private suspend fun loadVersion(context: Context, result: SearchResult, site: Site?): ImportedSong? {
    val html = PageFetcher.fetch(context, result.url) ?: return null
    return withContext(Dispatchers.Default) {
        runCatching { Importer.import(html, result.url, site?.selector) }.getOrNull()
    }?.let { s ->
        // A pesquisa sabe melhor o título/artista/tom do que a página (às vezes vem com ruído).
        s.copy(
            title = result.title.ifBlank { s.title },
            artist = result.artist.ifBlank { s.artist },
            key = s.key ?: result.key,
        )
    }
}

private suspend fun saveImported(db: AppDatabase, song: ImportedSong, setlistId: Long?, untitled: String): Long {
    val existing = db.songs().findBySource(song.sourceUrl)
    val id = if (existing != null) {
        db.songs().update(existing.copy(content = song.content, updatedAt = System.currentTimeMillis()))
        existing.id
    } else {
        db.songs().insert(
            Song(
                title = song.title.ifBlank { untitled },
                artist = song.artist,
                songKey = song.key,
                content = song.content,
                sourceUrl = song.sourceUrl,
            ),
        )
    }
    if (setlistId != null && db.setlists().countEntries(setlistId, id) == 0) {
        db.setlists().addSongs(setlistId, listOf(id))
    }
    return id
}

/**
 * Procurar músicas online sem sair da app: escolhe-se a fonte, escreve-se o nome e aparece a lista
 * das versões (com estrelas quando a fonte as tem). Toca-se numa para ver e guardar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    setlistId: Long?,
    initialQuery: String?,
    onBack: () -> Unit,
    onOpenSong: (Long) -> Unit,
    onOpenInBrowser: (siteId: Long, query: String) -> Unit,
) {
    val db = rememberDb()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val snackbar = remember { SnackbarHostState() }
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val sites by remember { db.sites().observeAll() }.collectAsState(initial = emptyList())
    val targetSetlist by remember(setlistId) {
        if (setlistId == null) kotlinx.coroutines.flow.flowOf(null) else db.setlists().observeSetlist(setlistId)
    }.collectAsState(initial = null)

    var query by rememberSaveable { mutableStateOf(initialQuery.orEmpty()) }
    var siteId by rememberSaveable { mutableStateOf(prefs.getLong(PREF_SEARCH_SITE, -1L)) }
    val site = sites.firstOrNull { it.id == siteId } ?: sites.firstOrNull()
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SearchResult>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<ImportedSong?>(null) }

    fun search() {
        val s = site ?: return
        if (query.isBlank() || searching) return
        keyboard?.hide()
        prefs.edit().putLong(PREF_SEARCH_SITE, s.id).apply()
        searching = true
        failed = false
        results = null
        scope.launch {
            val r = searchSite(context, s, query.trim())
            results = r
            failed = r == null
            searching = false
        }
    }

    fun open(r: SearchResult) {
        if (opening != null) return
        opening = r.url
        scope.launch {
            val song = loadVersion(context, r, site)
            opening = null
            if (song == null) {
                snackbar.showSnackbar(context.getString(R.string.import_failed), duration = SnackbarDuration.Long)
            } else {
                preview = song
            }
        }
    }

    // Se veio com um termo (ex.: da setlist), pesquisa logo.
    LaunchedEffect(site?.id) {
        if (!initialQuery.isNullOrBlank() && results == null && site != null) search()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.search_online))
                        targetSetlist?.let {
                            Text(
                                stringResource(R.string.adding_to, it.name),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = { BackButton(onBack) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { p ->
        Column(Modifier.padding(p).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_online_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { search() }, enabled = query.isNotBlank() && site != null) {
                        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sites.forEach { s ->
                    FilterChip(
                        selected = site?.id == s.id,
                        onClick = {
                            if (site?.id != s.id) {
                                siteId = s.id
                                results = null
                            }
                        },
                        label = { Text(s.name) },
                    )
                }
            }
            if (searching || opening != null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            val list = results
            when {
                list == null && !searching && failed.not() && sites.isEmpty() -> EmptyState(stringResource(R.string.no_sites))
                searching && list == null -> EmptyState(stringResource(R.string.searching))
                failed || list?.isEmpty() == true -> NoResults(
                    text = stringResource(if (failed) R.string.search_failed else R.string.search_no_results),
                    siteName = site?.name.orEmpty(),
                    onOpenInBrowser = { site?.let { onOpenInBrowser(it.id, query.trim()) } },
                )
                list == null -> EmptyState(stringResource(R.string.search_intro))
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.url }) { r -> ResultRow(r, loading = opening == r.url) { open(r) } }
                }
            }
        }
    }

    preview?.let { song ->
        PreviewDialog(
            song = song,
            setlistName = targetSetlist?.name,
            onDismiss = { preview = null },
            onSave = {
                preview = null
                scope.launch {
                    val id = saveImported(db, song, targetSetlist?.id, context.getString(R.string.untitled))
                    val msg = targetSetlist?.let { context.getString(R.string.imported_to_setlist, song.title, it.name) }
                        ?: context.getString(R.string.imported, song.title)
                    val res = snackbar.showSnackbar(msg, actionLabel = context.getString(R.string.open), duration = SnackbarDuration.Long)
                    if (res == SnackbarResult.ActionPerformed) onOpenSong(id)
                }
            },
        )
    }
}

private val STAR_COLOR = Color(0xFFF5A623)

@Composable
private fun ResultRow(r: SearchResult, loading: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (r.rating != null && r.rating > 0) {
                    Text(
                        "  " + SearchParsers.stars(r.rating),
                        color = STAR_COLOR,
                        fontSize = 14.sp,
                        maxLines = 1,
                    )
                    r.votes?.takeIf { it > 0 }?.let {
                        Text(" ($it)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        supportingContent = {
            val details = listOfNotNull(
                r.artist.ifBlank { null },
                r.type?.let { t -> if (r.version != null && r.version > 1) "$t v${r.version}" else t },
                r.key?.let { stringResource(R.string.key_label, it) },
            )
            Text(details.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = if (loading) {
            { CircularProgressIndicator(Modifier.padding(4.dp), strokeWidth = 2.dp) }
        } else {
            null
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
    HorizontalDivider()
}

@Composable
private fun PreviewDialog(song: ImportedSong, setlistName: String?, onDismiss: () -> Unit, onSave: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Text(song.title, style = MaterialTheme.typography.titleLarge)
                val sub = listOfNotNull(song.artist.ifBlank { null }, song.key?.let { stringResource(R.string.key_label, it) })
                if (sub.isNotEmpty()) {
                    Text(sub.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                    Text(song.content, fontFamily = FontFamily.Monospace, fontSize = 13.sp, softWrap = false)
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    Button(onClick = onSave, modifier = Modifier.padding(start = 8.dp)) {
                        Text(
                            if (setlistName != null) stringResource(R.string.save_to_setlist, setlistName)
                            else stringResource(R.string.save_to_library),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoResults(text: String, siteName: String, onOpenInBrowser: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Button(onClick = onOpenInBrowser, modifier = Modifier.padding(top = 16.dp)) {
            Text(stringResource(R.string.search_in_site, siteName))
        }
    }
}

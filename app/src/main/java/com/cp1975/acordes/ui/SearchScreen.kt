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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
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
import com.cp1975.acordes.importer.Fetch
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
private suspend fun searchSite(
    context: Context,
    site: Site,
    query: String,
    log: MutableList<String>? = null,
): List<SearchResult>? {
    if (isUltimateGuitar(site)) return searchUltimateGuitar(context, query, log)
    val host = hostOf(site.url)

    // 1) Página do artista no próprio site (ex.: cifraclub.com.br/rui-veloso/), filtrada pelo resto do termo.
    val root = site.url.trim().trimEnd('/')
    val queryWords = SearchParsers.words(query)
    var artistSongs: List<SearchResult> = emptyList()
    for (slug in SearchParsers.artistCandidates(query).take(4)) {
        val pageUrl = "$root/$slug"
        // Só pedido simples aqui (rápido); uma página que não existe responde logo 404.
        val songs = Fetch.parse(context, pageUrl, useBrowser = false) { html ->
            SearchParsers.parseArtistPage(html, pageUrl, slug, site.name).takeIf { it.size >= 3 }
        }
        log?.add("Artista \"$slug\": ${songs?.size ?: 0} músicas")
        if (songs == null) continue
        val slugWords = slug.split('-')
        val rest = queryWords.filterNot { it in slugWords }
        val matched = SearchParsers.filterByWords(songs, rest)
        if (matched.isNotEmpty()) return matched
        if (artistSongs.isEmpty()) artistSongs = songs
    }

    // 2) Motores de pesquisa, só dentro do site: Google, DuckDuckGo, Bing.
    PageFetcher.acceptGoogleConsent()
    Fetch.parse(context, SearchParsers.googleUrl(query, host), log = log) { html ->
        SearchParsers.parseGoogle(html, host, site.name).ifEmpty { null }
    }?.let { return it }
    log?.add("Google: 0 resultados")
    Fetch.parse(context, SearchParsers.duckDuckGoUrl(query, host), log = log) { html ->
        SearchParsers.parseDuckDuckGo(html, host, site.name).ifEmpty { null }
    }?.let { return it }
    log?.add("DuckDuckGo: 0 resultados")
    Fetch.parse(context, SearchParsers.bingUrl(query, host), log = log) { html ->
        SearchParsers.parseBing(html, host, site.name).ifEmpty { null }
    }?.let { return it }
    log?.add("Bing: 0 resultados")

    // 3) Pelo menos as músicas do artista, se o encontrámos.
    return artistSongs
}

private suspend fun searchUltimateGuitar(context: Context, query: String, log: MutableList<String>?): List<SearchResult>? {
    val words = SearchParsers.words(query)
    // A pesquisa do Ultimate Guitar procura sobretudo no título: tenta também só as últimas palavras
    // (o nome da música) e depois fica com os resultados que têm todas as palavras no título ou no artista.
    val variants = LinkedHashSet<String>().apply {
        add(query.trim())
        add(words.joinToString(" "))
        if (words.size > 1) add(words.last())
        if (words.size > 2) add(words.takeLast(2).joinToString(" "))
        if (words.size > 1) add(words.first())
    }.filter { it.isNotBlank() }.take(4)
    var any: List<SearchResult>? = null
    for (v in variants) {
        val r = Fetch.parse(context, SearchParsers.ultimateGuitarUrl(v), browserSettleMs = 3000, log = log) { html ->
            SearchParsers.parseUltimateGuitar(html).ifEmpty { SearchParsers.parseUltimateGuitarLinks(html) }.ifEmpty { null }
        }
        log?.add("Ultimate Guitar \"$v\": ${r?.size ?: 0} resultados")
        if (r == null) continue
        val matching = r.filter { res ->
            val t = SearchParsers.normalize(res.title + " " + res.artist)
            words.all { t.contains(it) }
        }
        if (matching.isNotEmpty()) return matching
        if (any == null) any = r
    }
    PageFetcher.acceptGoogleConsent()
    Fetch.parse(context, SearchParsers.googleUrl("$query chords", "ultimate-guitar.com"), log = log) { html ->
        SearchParsers.parseGoogle(html, "ultimate-guitar.com", "Ultimate Guitar").filter { "/tab/" in it.url }.ifEmpty { null }
    }?.let { return it }
    log?.add("Google: 0 resultados")
    return any ?: emptyList()
}

/** Versões já descarregadas (para abrir logo e não descarregar duas vezes). */
private object VersionCache {
    private val map = object : LinkedHashMap<String, ImportedSong>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImportedSong>?) = size > 40
    }

    @Synchronized fun get(url: String): ImportedSong? = map[url]

    @Synchronized fun put(url: String, song: ImportedSong) {
        map[url] = song
    }
}

private suspend fun loadVersion(
    context: Context,
    result: SearchResult,
    site: Site?,
    log: MutableList<String>? = null,
): ImportedSong? {
    VersionCache.get(result.url)?.let { return it }
    val song = Fetch.parse(context, result.url, browserSettleMs = 1500, log = log, diagnose = true) { html ->
        Importer.import(html, result.url, site?.selector)
    }?.let { s ->
        // A pesquisa sabe melhor o título/artista/tom do que a página (às vezes vem com ruído).
        s.copy(
            title = result.title.ifBlank { s.title },
            artist = result.artist.ifBlank { s.artist },
            key = s.key ?: result.key,
        )
    } ?: run {
        // Cifra Club: tenta também a versão para imprimir (página mais simples).
        if ("cifraclub" !in result.url) return null
        val print = result.url.trimEnd('/') + "/imprimir.html"
        log?.add("A tentar a versão para imprimir…")
        Fetch.parse(context, print, browserSettleMs = 1500, log = log, diagnose = true) { html ->
            Importer.import(html, result.url, site?.selector)
        }?.let { s -> s.copy(title = result.title.ifBlank { s.title }, artist = result.artist.ifBlank { s.artist }) }
    } ?: return null
    VersionCache.put(result.url, song)
    return song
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
    onOpenUrl: (siteId: Long, url: String) -> Unit,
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
    var searchLog by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf<String?>(null) }
    var previewOf by remember { mutableStateOf<SearchResult?>(null) }
    var preview by remember { mutableStateOf<ImportedSong?>(null) }
    var previewFailed by remember { mutableStateOf(false) }
    var previewLog by remember { mutableStateOf("") }

    fun search() {
        val s = site ?: return
        if (query.isBlank() || searching) return
        keyboard?.hide()
        prefs.edit().putLong(PREF_SEARCH_SITE, s.id).apply()
        searching = true
        failed = false
        results = null
        scope.launch {
            val log = mutableListOf<String>()
            // Nunca deixar um erro de pesquisa fechar a app.
            val r = try {
                searchSite(context, s, query.trim(), log)?.distinctBy { it.url }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                log.add("Erro: ${e.javaClass.simpleName}: ${e.message}")
                null
            }
            searchLog = log.joinToString("\n")
            results = r
            failed = r == null
            searching = false
            // Vai buscando as primeiras versões em segundo plano, para abrirem logo.
            r?.take(3)?.forEach { runCatching { loadVersion(context, it, s) } }
        }
    }

    fun open(r: SearchResult) {
        previewOf = r
        preview = null
        previewFailed = false
        opening = r.url
        scope.launch {
            val log = mutableListOf<String>()
            val song = try {
                loadVersion(context, r, site, log)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                log.add("Erro: ${e.javaClass.simpleName}: ${e.message}")
                null
            }
            if (previewOf?.url != r.url) return@launch
            opening = null
            previewLog = (listOf(r.url) + log).joinToString("\n")
            if (song == null) previewFailed = true else preview = song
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
                    details = searchLog,
                    onOpenInBrowser = { site?.let { onOpenInBrowser(it.id, query.trim()) } },
                )
                list == null -> EmptyState(stringResource(R.string.search_intro))
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(list) { r -> ResultRow(r, loading = opening == r.url) { open(r) } }
                }
            }
        }
    }

    previewOf?.let { r ->
        PreviewDialog(
            result = r,
            song = preview,
            failed = previewFailed,
            details = previewLog,
            setlistName = targetSetlist?.name,
            onDismiss = { previewOf = null; preview = null; opening = null },
            onOpenSite = {
                val siteNow = site
                previewOf = null
                if (siteNow != null) onOpenUrl(siteNow.id, r.url)
            },
            onSave = { song ->
                previewOf = null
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

/** Pré-visualização da versão, já formatada como vai ficar (acordes a cor, tom ajustável). */
@Composable
private fun PreviewDialog(
    result: SearchResult,
    song: ImportedSong?,
    failed: Boolean,
    details: String,
    setlistName: String?,
    onDismiss: () -> Unit,
    onOpenSite: () -> Unit,
    onSave: (ImportedSong) -> Unit,
) {
    var shift by remember(result.url) { mutableStateOf(0) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(10.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(song?.title ?: result.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val sub = listOfNotNull(
                            (song?.artist ?: result.artist).ifBlank { null },
                            result.type?.let { t -> if (result.version != null && result.version > 1) "$t v${result.version}" else t },
                            result.source,
                        )
                        Text(sub.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (result.rating != null && result.rating > 0) {
                            Text(SearchParsers.stars(result.rating) + (result.votes?.let { "  ($it)" } ?: ""), color = STAR_COLOR)
                        }
                    }
                }
                if (song != null) {
                    val base = song.key ?: com.cp1975.acordes.music.Chords.detectKey(song.content)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { shift-- }) { Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.transpose_down)) }
                        Text(stringResource(R.string.key_label, com.cp1975.acordes.music.Chords.transposeKey(base, shift) ?: "—") + if (shift != 0) " (${if (shift > 0) "+" else ""}$shift)" else "")
                        IconButton(onClick = { shift++ }) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.transpose_up)) }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        song != null -> {
                            val chordColor = MaterialTheme.colorScheme.primary
                            val base = song.key ?: com.cp1975.acordes.music.Chords.detectKey(song.content)
                            val text = remember(song.content, shift) {
                                com.cp1975.acordes.music.Chords.transposeText(
                                    song.content,
                                    shift,
                                    com.cp1975.acordes.music.Chords.shouldUseFlats(base, shift),
                                )
                            }
                            val annotated = remember(text, chordColor) {
                                androidx.compose.ui.text.buildAnnotatedString {
                                    text.lines().forEachIndexed { i, line ->
                                        if (i > 0) append('\n')
                                        if (com.cp1975.acordes.music.Chords.isChordLine(line)) {
                                            pushStyle(androidx.compose.ui.text.SpanStyle(color = chordColor, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                                            append(line)
                                            pop()
                                        } else {
                                            append(line)
                                        }
                                    }
                                }
                            }
                            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                                Text(annotated, fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 19.sp, softWrap = false)
                            }
                        }
                        failed -> Column(
                            Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                stringResource(R.string.version_failed),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(onClick = onOpenSite, modifier = Modifier.padding(top = 12.dp)) {
                                Text(stringResource(R.string.open_on_site))
                            }
                            if (details.isNotBlank()) {
                                androidx.compose.foundation.text.selection.SelectionContainer {
                                    Text(
                                        stringResource(R.string.technical_details) + "\n" + details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 24.dp),
                                    )
                                }
                            }
                        }
                        else -> Column(
                            Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator()
                            Text(stringResource(R.string.loading_version), modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    Button(
                        onClick = {
                            val s = song ?: return@Button
                            val base = s.key ?: com.cp1975.acordes.music.Chords.detectKey(s.content)
                            // Guarda já no tom escolhido na pré-visualização.
                            onSave(
                                if (shift == 0) s else s.copy(
                                    content = com.cp1975.acordes.music.Chords.transposeText(
                                        s.content,
                                        shift,
                                        com.cp1975.acordes.music.Chords.shouldUseFlats(base, shift),
                                    ),
                                    key = com.cp1975.acordes.music.Chords.transposeKey(base, shift),
                                ),
                            )
                        },
                        enabled = song != null,
                        modifier = Modifier.padding(start = 8.dp),
                    ) {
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
private fun NoResults(text: String, siteName: String, details: String, onOpenInBrowser: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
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
        if (details.isNotBlank()) {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    stringResource(R.string.technical_details) + "\n" + details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }
    }
}

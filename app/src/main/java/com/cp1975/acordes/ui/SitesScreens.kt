package com.cp1975.acordes.ui

import androidx.compose.ui.res.stringResource
import com.cp1975.acordes.R
import android.annotation.SuppressLint
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cp1975.acordes.data.Site
import com.cp1975.acordes.data.Song
import com.cp1975.acordes.importer.Importer
import com.cp1975.acordes.importer.SiteSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONTokener

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SitesScreen(onOpen: (Long) -> Unit, onBack: (() -> Unit)? = null) {
    val db = rememberDb()
    val scope = rememberCoroutineScope()
    val sites by remember { db.sites().observeAll() }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Site?>(null) }
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_sites)) },
                navigationIcon = { onBack?.let { BackButton(it) } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_site)) }
        },
    ) { p ->
        LazyColumn(Modifier.padding(p).fillMaxSize()) {
            item {
                Text(
                    stringResource(R.string.sites_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            items(sites, key = { it.id }) { site ->
                ListItem(
                    leadingContent = { Icon(Icons.Filled.Public, contentDescription = null) },
                    headlineContent = { Text(site.name) },
                    supportingContent = { Text(site.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingContent = {
                        IconButton(onClick = { editing = site }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_site)) }
                    },
                    modifier = Modifier.clickable { onOpen(site.id) },
                )
                HorizontalDivider()
            }
        }
    }

    if (adding) {
        SiteDialog(
            site = null,
            onDismiss = { adding = false },
            onSave = { s -> adding = false; scope.launch { db.sites().insert(s) } },
            onDelete = null,
        )
    }
    editing?.let { site ->
        SiteDialog(
            site = site,
            onDismiss = { editing = null },
            onSave = { s -> editing = null; scope.launch { db.sites().update(s) } },
            onDelete = { editing = null; scope.launch { db.sites().delete(site) } },
        )
    }
}

@Composable
private fun SiteDialog(site: Site?, onDismiss: () -> Unit, onSave: (Site) -> Unit, onDelete: (() -> Unit)?) {
    var name by rememberSaveable { mutableStateOf(site?.name.orEmpty()) }
    var url by rememberSaveable { mutableStateOf(site?.url ?: "https://") }
    var selector by rememberSaveable { mutableStateOf(site?.selector.orEmpty()) }
    var searchUrl by rememberSaveable { mutableStateOf(site?.searchUrl.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (site == null) stringResource(R.string.new_site) else stringResource(R.string.edit_site)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.address)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                OutlinedTextField(
                    value = selector,
                    onValueChange = { selector = it },
                    label = { Text(stringResource(R.string.css_selector)) },
                    supportingText = { Text(stringResource(R.string.css_selector_help)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                OutlinedTextField(
                    value = searchUrl,
                    onValueChange = { searchUrl = it },
                    label = { Text(stringResource(R.string.search_url)) },
                    supportingText = { Text(stringResource(R.string.search_url_help)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                if (onDelete != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.delete_site), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && url.trim().length > 8,
                onClick = {
                    val u = url.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
                    val s = (site ?: Site(name = "", url = ""))
                        .copy(
                            name = name.trim(),
                            url = u,
                            selector = selector.trim().ifBlank { null },
                            searchUrl = searchUrl.trim().takeIf { it.contains("%s") },
                        )
                    onSave(s)
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Mantém o WebView vivo quando se abre uma música importada e se volta atrás. */
class WebViewHolder : ViewModel() {
    var webView: WebView? = null
    override fun onCleared() {
        webView?.destroy()
        webView = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    siteId: Long,
    onBack: () -> Unit,
    onOpenSong: (Long) -> Unit,
    setlistId: Long? = null,
    query: String? = null,
    startUrl: String? = null,
) {
    val db = rememberDb()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val site by remember(siteId) { db.sites().observe(siteId) }.collectAsState(initial = null)
    val holder: WebViewHolder = viewModel()

    var currentUrl by remember { mutableStateOf("") }
    var canGoBack by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var importing by remember { mutableStateOf(false) }

    val webView = remember {
        holder.webView ?: WebView(MutableContextWrapper(context)).apply {
            com.cp1975.acordes.importer.PageFetcher.configure(this)
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            holder.webView = this
        }
    }
    // O WebView sobrevive a rotações; aponta sempre para a Activity atual.
    (webView.context as? MutableContextWrapper)?.baseContext = context
    // Atualizado a cada composição para apontar para o estado atual deste ecrã.
    webView.webChromeClient = object : android.webkit.WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            progress = newProgress
            loading = newProgress < 100
        }
    }
    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
            // Fica no site: endereços "abrir na app" (intent://, market://, cifraclub://...) são ignorados.
            val scheme = request?.url?.scheme?.lowercase()
            return scheme != "http" && scheme != "https"
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            loading = true
            if (url != null) currentUrl = url
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            loading = false
            if (url != null) currentUrl = url
            canGoBack = view?.canGoBack() == true
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            if (url != null) currentUrl = url
            canGoBack = view?.canGoBack() == true
        }
    }

    val targetSetlist by remember(setlistId) {
        if (setlistId == null) kotlinx.coroutines.flow.flowOf(null) else db.setlists().observeSetlist(setlistId)
    }.collectAsState(initial = null)

    LaunchedEffect(site?.url) {
        val s = site
        if (s != null && webView.url == null) {
            webView.loadUrl(
                when {
                    !startUrl.isNullOrBlank() -> startUrl
                    query.isNullOrBlank() -> s.url
                    else -> SiteSearch.url(s.url, s.searchUrl, query)
                },
            )
        }
        webView.url?.let { currentUrl = it }
        canGoBack = webView.canGoBack()
    }

    BackHandler(enabled = canGoBack) { webView.goBack() }

    fun doImport() {
        if (importing) return
        importing = true
        val pageUrl = webView.url ?: currentUrl
        val selector = site?.selector
        webView.evaluateJavascript("(function(){return document.documentElement.outerHTML;})()") { raw ->
            scope.launch {
                val html = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull()
                val result = if (html.isNullOrBlank()) {
                    null
                } else {
                    withContext(Dispatchers.Default) { runCatching { Importer.import(html, pageUrl, selector) }.getOrNull() }
                }
                if (result == null) {
                    importing = false
                    snackbar.showSnackbar(
                        context.getString(R.string.import_failed),
                        duration = SnackbarDuration.Long,
                    )
                    return@launch
                }
                val existing = db.songs().findBySource(result.sourceUrl)
                val songId = if (existing != null) {
                    db.songs().update(
                        existing.copy(
                            content = result.content,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                    existing.id
                } else {
                    db.songs().insert(
                        Song(
                            title = result.title.ifBlank { context.getString(R.string.untitled) },
                            artist = result.artist,
                            songKey = result.key,
                            content = result.content,
                            sourceUrl = result.sourceUrl,
                        ),
                    )
                }
                val sl = targetSetlist
                val addedTo = if (sl != null) {
                    if (db.setlists().countEntries(sl.id, songId) == 0) db.setlists().addSongs(sl.id, listOf(songId))
                    sl.name
                } else {
                    null
                }
                importing = false
                val msg = if (addedTo != null) {
                    context.getString(R.string.imported_to_setlist, result.title, addedTo)
                } else {
                    context.getString(if (existing != null) R.string.updated else R.string.imported, result.title)
                }
                val r = snackbar.showSnackbar(msg, actionLabel = context.getString(R.string.open), duration = SnackbarDuration.Long)
                if (r == SnackbarResult.ActionPerformed) onOpenSong(songId)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        val sl = targetSetlist
                        Text(
                            if (sl != null) "${site?.name.orEmpty()} → ${sl.name}" else site?.name.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            currentUrl,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = { webView.reload() }) { Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.reload)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { doImport() },
                icon = {
                    if (importing) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Download, contentDescription = null)
                    }
                },
                text = { Text(stringResource(R.string.import_action)) },
            )
        },
    ) { p ->
        Box(Modifier.padding(p).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            AndroidView(
                factory = {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (loading) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        }
    }
}

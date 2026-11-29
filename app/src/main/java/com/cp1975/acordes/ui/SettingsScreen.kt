package com.cp1975.acordes.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cp1975.acordes.R
import com.cp1975.acordes.data.AppDatabase
import com.cp1975.acordes.data.Backup
import com.cp1975.acordes.data.Song
import com.cp1975.acordes.music.Chords
import com.cp1975.acordes.music.SongFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun displayName(context: Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

private fun readText(context: Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = input.readBytes()
            if (bytes.size > 2_000_000) null else String(bytes, Charsets.UTF_8)
        }
    }.getOrNull()

/** Importa ficheiros ChordPro (.cho/.chopro/.pro), OnSong (.onsong) ou texto. Devolve quantas músicas entraram. */
suspend fun importSongFiles(context: Context, db: AppDatabase, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
    var count = 0
    for (uri in uris) {
        val text = readText(context, uri) ?: continue
        if (text.contains('\u0000')) continue // binário (PDF, imagem...)
        val p = SongFormat.parse(text, displayName(context, uri))
        if (p.body.isBlank()) continue
        db.songs().insert(
            Song(
                title = p.title ?: context.getString(R.string.untitled),
                artist = p.artist.orEmpty(),
                songKey = p.key ?: Chords.detectKey(p.body),
                content = p.body,
                capo = p.capo ?: 0,
                tempo = p.tempo,
                timeSig = p.time,
            ),
        )
        count++
    }
    count
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val db = rememberDb()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var zones by remember { mutableStateOf(prefs.getBoolean(PREF_ZONES, true)) }
    var stage by remember { mutableStateOf(prefs.getBoolean(PREF_STAGE, false)) }

    val importFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val n = importSongFiles(context, db, uris)
            snackbar.showSnackbar(context.resources.getQuantityString(R.plurals.files_imported, n, n))
        }
    }
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val json = Backup.export(db)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        ?: error("no stream")
                }
            }.isSuccess
            snackbar.showSnackbar(context.getString(if (ok) R.string.backup_saved else R.string.backup_failed))
        }
    }
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val json = withContext(Dispatchers.IO) { readText(context, uri) } ?: error("unreadable")
                Backup.restore(db, json)
            }.getOrNull()
            snackbar.showSnackbar(
                if (result == null) {
                    context.getString(R.string.backup_failed)
                } else {
                    context.getString(R.string.backup_restored, result.songs, result.setlists)
                },
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.settings)) }, navigationIcon = { BackButton(onBack) })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { p ->
        Column(Modifier.padding(p).fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(R.string.library_section))
            ListItem(
                leadingContent = { Icon(Icons.Filled.Description, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.import_files)) },
                supportingContent = { Text(stringResource(R.string.import_files_help)) },
                modifier = Modifier.clickable { importFiles.launch(arrayOf("*/*")) },
            )
            ListItem(
                leadingContent = { Icon(Icons.Filled.Backup, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.backup_export)) },
                supportingContent = { Text(stringResource(R.string.backup_export_help)) },
                modifier = Modifier.clickable {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                    exportBackup.launch("musician-helper-$date.json")
                },
            )
            ListItem(
                leadingContent = { Icon(Icons.Filled.Restore, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.backup_restore)) },
                supportingContent = { Text(stringResource(R.string.backup_restore_help)) },
                modifier = Modifier.clickable { restoreBackup.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )
            HorizontalDivider()

            SectionTitle(stringResource(R.string.performance_section))
            ListItem(
                headlineContent = { Text(stringResource(R.string.tap_zones)) },
                supportingContent = { Text(stringResource(R.string.tap_zones_help)) },
                trailingContent = {
                    Switch(checked = zones, onCheckedChange = {
                        zones = it
                        prefs.edit().putBoolean(PREF_ZONES, it).apply()
                    })
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.stage_mode)) },
                supportingContent = { Text(stringResource(R.string.stage_mode_help)) },
                trailingContent = {
                    Switch(checked = stage, onCheckedChange = {
                        stage = it
                        prefs.edit().putBoolean(PREF_STAGE, it).apply()
                    })
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.pedals)) },
                supportingContent = { Text(stringResource(R.string.pedals_help)) },
            )
            HorizontalDivider()

            SectionTitle(stringResource(R.string.language_section))
            ListItem(supportingContent = { Text(stringResource(R.string.language_help)) }, headlineContent = {})
            HorizontalDivider()

            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
            }
            Text(
                stringResource(R.string.app_name) + " · " + stringResource(R.string.version, version),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

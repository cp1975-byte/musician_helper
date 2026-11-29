package com.cp1975.acordes.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

private const val MAIN = "main"

/**
 * Navegação: a app abre no ecrã principal (a música em ecrã inteiro, com menu lateral);
 * os outros ecrãs (editar, pesquisar, gerir setlists, sites, definições) abrem por cima.
 */
@Composable
fun AppNav() {
    val nav = rememberNavController()
    val context = LocalContext.current

    fun backToMain() {
        if (!nav.popBackStack(MAIN, inclusive = false)) nav.navigate(MAIN)
    }
    fun openSong(id: Long) {
        PlayerState.openSong(context, id)
        backToMain()
    }

    CrashReportDialog()
    NavHost(nav, startDestination = MAIN) {
        composable(MAIN) {
            MainScreen(
                onEditSong = { nav.navigate("edit/$it") },
                onNewSong = { nav.navigate("edit/0") },
                onSearchOnline = { set -> nav.navigate(if (set == null) "search" else "search?setlist=$set") },
                onManageSetlist = { nav.navigate("setlist/$it") },
                onManageSetlists = { nav.navigate("setlists") },
                onSites = { nav.navigate("sites") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("song/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            val id = it.arguments?.getLong("id") ?: 0L
            SongScreen(id = id, onBack = { nav.popBackStack() }, onEdit = { songId -> nav.navigate("edit/$songId") })
        }
        composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            val id = it.arguments?.getLong("id") ?: 0L
            EditSongScreen(
                id = id,
                onBack = { nav.popBackStack() },
                onSaved = { savedId, isNew -> if (isNew) openSong(savedId) else nav.popBackStack() },
            )
        }
        composable(
            "search?setlist={setlist}&q={q}",
            arguments = listOf(
                navArgument("setlist") { type = NavType.LongType; defaultValue = -1L },
                navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) {
            SearchScreen(
                setlistId = it.arguments?.getLong("setlist")?.takeIf { s -> s > 0 },
                initialQuery = it.arguments?.getString("q"),
                onBack = { nav.popBackStack() },
                onOpenSong = { songId -> openSong(songId) },
                onOpenInBrowser = { siteId, q ->
                    val set = it.arguments?.getLong("setlist")?.takeIf { s -> s > 0 } ?: -1L
                    nav.navigate("browser/$siteId?setlist=$set&q=${Uri.encode(q)}")
                },
                onOpenUrl = { siteId, url ->
                    val set = it.arguments?.getLong("setlist")?.takeIf { s -> s > 0 } ?: -1L
                    nav.navigate("browser/$siteId?setlist=$set&url=${Uri.encode(url)}")
                },
            )
        }
        composable("settings") {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
        composable("setlists") {
            SetlistsScreen(onOpen = { nav.navigate("setlist/$it") }, onBack = { nav.popBackStack() })
        }
        composable("setlist/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            val id = it.arguments?.getLong("id") ?: 0L
            SetlistScreen(
                id = id,
                onBack = { nav.popBackStack() },
                onPlay = { index ->
                    PlayerState.openSet(context, id, index)
                    backToMain()
                },
                onSearchOnline = { q -> nav.navigate("search?setlist=$id&q=${Uri.encode(q)}") },
            )
        }
        composable("sites") {
            SitesScreen(onOpen = { nav.navigate("browser/$it") }, onBack = { nav.popBackStack() })
        }
        composable(
            "browser/{id}?setlist={setlist}&q={q}&url={url}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType },
                navArgument("setlist") { type = NavType.LongType; defaultValue = -1L },
                navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("url") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) {
            BrowserScreen(
                siteId = it.arguments?.getLong("id") ?: 0L,
                onBack = { nav.popBackStack() },
                onOpenSong = { songId -> openSong(songId) },
                setlistId = it.arguments?.getLong("setlist")?.takeIf { s -> s > 0 },
                query = it.arguments?.getString("q"),
                startUrl = it.arguments?.getString("url"),
            )
        }
    }
}

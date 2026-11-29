package com.cp1975.acordes.ui

import androidx.compose.ui.res.stringResource
import com.cp1975.acordes.R
import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

private const val SONGS = "songs"
private const val SETLISTS = "setlists"
private const val SITES = "sites"

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val TABS = listOf(
    Tab(SONGS, R.string.tab_songs, Icons.Filled.MusicNote),
    Tab(SETLISTS, R.string.tab_setlists, Icons.Filled.LibraryMusic),
    Tab(SITES, R.string.tab_sites, Icons.Filled.Public),
)

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    fun goTab(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        bottomBar = {
            if (TABS.any { it.route == route }) {
                NavigationBar {
                    TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { goTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = SONGS, modifier = Modifier.padding(padding)) {
            composable(SONGS) {
                SongsScreen(
                    onOpen = { nav.navigate("song/$it") },
                    onNew = { nav.navigate("edit/0") },
                    onImport = { goTab(SITES) },
                    onSettings = { nav.navigate("settings") },
                    onSearchOnline = { nav.navigate("search") },
                )
            }
            composable("song/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                val id = it.arguments?.getLong("id") ?: 0L
                SongScreen(
                    id = id,
                    onBack = { nav.popBackStack() },
                    onEdit = { songId -> nav.navigate("edit/$songId") },
                )
            }
            composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                val id = it.arguments?.getLong("id") ?: 0L
                EditSongScreen(
                    id = id,
                    onBack = { nav.popBackStack() },
                    onSaved = { savedId, isNew ->
                        if (isNew) {
                            nav.navigate("song/$savedId") { popUpTo("edit/{id}") { inclusive = true } }
                        } else {
                            nav.popBackStack()
                        }
                    },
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
                    onOpenSong = { songId -> nav.navigate("song/$songId") },
                )
            }
            composable("settings") {
                SettingsScreen(onBack = { nav.popBackStack() })
            }
            composable(SETLISTS) {
                SetlistsScreen(onOpen = { nav.navigate("setlist/$it") })
            }
            composable("setlist/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                val id = it.arguments?.getLong("id") ?: 0L
                SetlistScreen(
                    id = id,
                    onBack = { nav.popBackStack() },
                    onPlay = { index -> nav.navigate("play/$id/$index") },
                    onSearchOnline = { q -> nav.navigate("search?setlist=$id&q=${Uri.encode(q)}") },
                )
            }
            composable(
                "play/{id}/{index}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("index") { type = NavType.IntType },
                ),
            ) {
                SetlistPlayScreen(
                    setlistId = it.arguments?.getLong("id") ?: 0L,
                    startIndex = it.arguments?.getInt("index") ?: 0,
                    onBack = { nav.popBackStack() },
                    onEdit = { songId -> nav.navigate("edit/$songId") },
                )
            }
            composable(SITES) {
                SitesScreen(onOpen = { nav.navigate("browser/$it") })
            }
            composable(
                "browser/{id}?setlist={setlist}&q={q}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("setlist") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) {
                BrowserScreen(
                    siteId = it.arguments?.getLong("id") ?: 0L,
                    onBack = { nav.popBackStack() },
                    onOpenSong = { songId -> nav.navigate("song/$songId") },
                    setlistId = it.arguments?.getLong("setlist")?.takeIf { s -> s > 0 },
                    query = it.arguments?.getString("q"),
                )
            }
        }
    }
}

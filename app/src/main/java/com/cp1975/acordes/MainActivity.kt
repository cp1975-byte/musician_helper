package com.cp1975.acordes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.cp1975.acordes.ui.AppNav
import com.cp1975.acordes.ui.theme.AcordesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = getSharedPreferences(com.cp1975.acordes.ui.PREFS, MODE_PRIVATE).getString(com.cp1975.acordes.ui.PREF_THEME, null)
        com.cp1975.acordes.ui.theme.ThemeState.mode.value =
            runCatching { com.cp1975.acordes.ui.theme.ThemeMode.valueOf(saved ?: "SYSTEM") }
                .getOrDefault(com.cp1975.acordes.ui.theme.ThemeMode.SYSTEM)
        com.cp1975.acordes.ui.PlayerState.load(this)
        setContent {
            AcordesTheme {
                AppNav()
            }
        }
    }
}

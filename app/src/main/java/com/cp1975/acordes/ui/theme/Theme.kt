package com.cp1975.acordes.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Light = lightColorScheme(primary = Color(0xFF2E6B57), secondary = Color(0xFF4F6358))
private val Dark = darkColorScheme(primary = Color(0xFF8CD5B8), secondary = Color(0xFFB4CCBF))

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Tema escolhido nas Definições; muda logo em toda a app. */
object ThemeState {
    val mode = mutableStateOf(ThemeMode.SYSTEM)
}

@Composable
fun AcordesTheme(content: @Composable () -> Unit) {
    val dark = when (ThemeState.mode.value) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

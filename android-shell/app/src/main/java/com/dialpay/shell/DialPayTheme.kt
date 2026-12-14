package com.dialpay.shell

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color

enum class AppThemeMode {
    System,
    Light,
    Dark,
}

private val DialPayColorScheme = darkColorScheme(
    primary = Color(0xFF2CEAA3),
    onPrimary = Color(0xFF05271C),
    secondary = Color(0xFF67B8FF),
    onSecondary = Color(0xFF0A2033),
    background = Color(0xFF090B10),
    onBackground = Color(0xFFEAF0FF),
    surface = Color(0xFF131722),
    onSurface = Color(0xFFEAF0FF),
    error = Color(0xFFFF7A7A)
)

private val DialPayLightColorScheme = lightColorScheme(
    primary = Color(0xFF006B4B),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF005E8E),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF10131A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10131A),
    error = Color(0xFFB3261E)
)

@Composable
fun DialPayTheme(
    mode: AppThemeMode = AppThemeMode.System,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        AppThemeMode.System -> isSystemInDarkTheme()
        AppThemeMode.Light -> false
        AppThemeMode.Dark -> true
    }

    MaterialTheme(
        colorScheme = if (dark) DialPayColorScheme else DialPayLightColorScheme,
        content = content
    )
}


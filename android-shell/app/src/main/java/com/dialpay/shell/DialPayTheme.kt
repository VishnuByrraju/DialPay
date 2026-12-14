package com.dialpay.shell

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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

@Composable
fun DialPayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DialPayColorScheme,
        content = content
    )
}


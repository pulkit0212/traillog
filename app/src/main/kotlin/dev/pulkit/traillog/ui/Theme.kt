package dev.pulkit.traillog.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF2F6B3C),
    secondaryContainer = Color(0xFFFFE3B3),
    onSecondaryContainer = Color(0xFF3B2A00),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF95D6A0),
    secondaryContainer = Color(0xFF584400),
    onSecondaryContainer = Color(0xFFFFE3B3),
)

@Composable
fun TrailLogTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

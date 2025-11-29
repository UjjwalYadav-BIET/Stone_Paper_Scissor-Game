package com.example.sps_game.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = PrimaryLight,
    secondary = Secondary,
    background = BackgroundLight,
    surface = BackgroundLight,
)

private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    secondary = Secondary,
    background = BackgroundDark,
    surface = BackgroundDark,
)

@Composable
fun SPSGameTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MaterialTheme.typography, // default Material3 typography
        content = content
    )
}

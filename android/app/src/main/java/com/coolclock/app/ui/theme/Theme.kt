package com.coolclock.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CC6FE),
    secondary = Color(0xFFFFB74D),
    tertiary = Color(0xFF81C784)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF005FA3),
    secondary = Color(0xFFE65100),
    tertiary = Color(0xFF2E7D32)
)

@Composable
fun CoolClockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}

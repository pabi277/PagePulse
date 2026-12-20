package com.pabi277.pagepulse.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Base palette — replaced by the frozen design tokens at phase 0-D's
// decide-once record (AppFlow law 9), not with random picks.
// Palette hexes are named design tokens, not arithmetic (detekt MagicNumber).
@Suppress("MagicNumber")
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6BCB),
    secondary = Color(0xFF5B6B7C),
    background = Color(0xFFFDFCFB),
    surface = Color(0xFFFDFCFB)
)

@Suppress("MagicNumber")
private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CCBFF),
    secondary = Color(0xFFBFC7D4),
    background = Color(0xFF111418),
    surface = Color(0xFF111418)
)

@Composable
fun PagePulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    // Dynamic color (Material You) on Android 12+; static tokens elsewhere.
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

@file:Suppress("MatchingDeclarationName") // Theme.kt holds SemanticColors + PagePulseTheme

package com.pabi277.pagepulse.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.pabi277.pagepulse.data.ThemeMode

/** Semantic accent tokens shared across app chips, console, and report viewer. */
@Suppress("MagicNumber")
object SemanticColors {
    val Ok = Color(0xFF22C55E)
    val Warn = Color(0xFFF5A524)
    val Info = Color(0xFF3B82F6)
    val Error = Color(0xFFE5484D)
    val Brand = Color(0xFF00A99D)
    val OnOk = Color(0xFF052E16)
}

// Static brand palette (seed #00A99D — "pulse teal"): dynamic color off so
// the brand seed survives.
@Suppress("MagicNumber")
private val LightColors = lightColorScheme(
    primary = Color(0xFF00A99D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF7FF0E6),
    onPrimaryContainer = Color(0xFF00201D),
    secondary = Color(0xFF64748B),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F9FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF64748B),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
    outline = Color(0xFFCBD5E1),
)

@Suppress("MagicNumber")
private val DarkColors = darkColorScheme(
    primary = Color(0xFF00D3C3),
    onPrimary = Color(0xFF003833),
    primaryContainer = Color(0xFF00514A),
    onPrimaryContainer = Color(0xFF7FF0E6),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF1E293B),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF111A2A),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = Color(0xFFFF6369),
    onError = Color(0xFF380A0C),
    outline = Color(0xFF475569),
)

@Composable
fun PagePulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}

/**
 * Resolve the active dark-theme flag for [mode].
 *
 * [systemDark] carries the night-mode bit observed in
 * `Activity.onConfigurationChanged` — needed because the manifest swallows
 * `uiMode` changes (no Activity recreation), so [isSystemInDarkTheme] alone
 * would not be re-evaluated on a system theme flip. Null → read the live
 * configuration (initial composition / after recreation).
 */
@Composable
fun isDarkFor(mode: ThemeMode, systemDark: Boolean? = null): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark ?: isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

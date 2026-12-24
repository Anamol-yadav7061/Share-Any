package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
}

@Immutable
data class ShareAnyExtendedColors(
    val isDark: Boolean,
    val mainBg: Color,
    val sidebarBg: Color,
    val secondaryBg: Color,
    val cardBg: Color,
    val elevatedBg: Color,
    val hoverBg: Color,
    val border: Color,
    val borderStrong: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val progressFill: Color,
    val statusActive: Color,
    val statusSuccess: Color,
    val statusError: Color,
    val statusWarning: Color,
    val heroStart: Color,
    val heroEnd: Color,
)

private val DarkExtendedColors = ShareAnyExtendedColors(
    isDark = true,
    mainBg = DarkMainBg,
    sidebarBg = DarkSidebarBg,
    secondaryBg = DarkSecondaryBg,
    cardBg = DarkCardBg,
    elevatedBg = DarkElevatedBg,
    hoverBg = DarkHoverBg,
    border = DarkBorder,
    borderStrong = DarkBorderStrong,
    primaryText = DarkPrimaryText,
    secondaryText = DarkSecondaryText,
    mutedText = DarkMutedText,
    accent = DarkAccent,
    onAccent = DarkOnAccent,
    accentContainer = DarkAccentContainer,
    progressFill = DarkProgressFill,
    statusActive = DarkStatusActive,
    statusSuccess = DarkStatusSuccess,
    statusError = DarkStatusError,
    statusWarning = DarkStatusWarning,
    heroStart = DarkHeroStart,
    heroEnd = DarkHeroEnd,
)

private val LightExtendedColors = ShareAnyExtendedColors(
    isDark = false,
    mainBg = LightMainBg,
    sidebarBg = LightSidebarBg,
    secondaryBg = LightSecondaryBg,
    cardBg = LightCardBg,
    elevatedBg = LightElevatedBg,
    hoverBg = LightHoverBg,
    border = LightBorder,
    borderStrong = LightBorderStrong,
    primaryText = LightPrimaryText,
    secondaryText = LightSecondaryText,
    mutedText = LightMutedText,
    accent = LightAccent,
    onAccent = LightOnAccent,
    accentContainer = LightAccentContainer,
    progressFill = LightProgressFill,
    statusActive = LightStatusActive,
    statusSuccess = LightStatusSuccess,
    statusError = LightStatusError,
    statusWarning = LightStatusWarning,
    heroStart = LightHeroStart,
    heroEnd = LightHeroEnd,
)

val LocalShareAnyColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    primaryContainer = DarkAccentContainer,
    onPrimaryContainer = DarkPrimaryText,
    secondary = DarkSecondaryText,
    onSecondary = DarkMainBg,
    secondaryContainer = DarkElevatedBg,
    onSecondaryContainer = DarkPrimaryText,
    tertiary = DarkProgressFill,
    onTertiary = DarkMainBg,
    background = DarkMainBg,
    onBackground = DarkPrimaryText,
    surface = DarkMainBg,
    onSurface = DarkPrimaryText,
    surfaceVariant = DarkSecondaryBg,
    onSurfaceVariant = DarkSecondaryText,
    surfaceContainerLowest = DarkMainBg,
    surfaceContainerLow = DarkSidebarBg,
    surfaceContainer = DarkCardBg,
    surfaceContainerHigh = DarkElevatedBg,
    surfaceContainerHighest = DarkBorder,
    outline = DarkBorderStrong,
    outlineVariant = DarkBorder,
    error = DarkStatusError,
    onError = DarkMainBg,
)

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = LightAccent,
    secondary = LightSecondaryText,
    onSecondary = LightCardBg,
    secondaryContainer = LightElevatedBg,
    onSecondaryContainer = LightPrimaryText,
    tertiary = LightProgressFill,
    onTertiary = LightCardBg,
    background = LightMainBg,
    onBackground = LightPrimaryText,
    surface = LightMainBg,
    onSurface = LightPrimaryText,
    surfaceVariant = LightSecondaryBg,
    onSurfaceVariant = LightSecondaryText,
    surfaceContainerLowest = LightCardBg,
    surfaceContainerLow = LightSidebarBg,
    surfaceContainer = LightCardBg,
    surfaceContainerHigh = LightElevatedBg,
    surfaceContainerHighest = LightBorder,
    outline = LightBorderStrong,
    outlineVariant = LightBorder,
    error = LightStatusError,
    onError = LightCardBg,
)

val ShareAnyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun ShareAnyTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extendedColors = if (useDark) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !useDark
                isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalShareAnyColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ShareAnyTypography,
            shapes = ShareAnyShapes,
            content = content,
        )
    }
}

object ShareAnyTokens {
    val colors: ShareAnyExtendedColors
        @Composable get() = LocalShareAnyColors.current
}

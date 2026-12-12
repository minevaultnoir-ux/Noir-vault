package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private tailrec fun Context.findThemeActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findThemeActivity()
    else -> null
}

private fun buildDarkScheme(accent: AccentColorPreference) = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = ObsidianBlack,
    primaryContainer = accent.darkContainer,
    onPrimaryContainer = accent.darkPrimary,
    secondary = SentinelSapphire,
    onSecondary = ObsidianBlack,
    secondaryContainer = Color(0xFF15233A),
    onSecondaryContainer = SentinelSapphire,
    tertiary = SentinelEmerald,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = PlatinumText,
    surface = CharcoalSurface,
    onSurface = PlatinumText,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = PewterSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = ElevatedGraphite,
    outline = HairlineBorder,
    outlineVariant = Color(0xFF1C2029),
    error = SentinelCrimson,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = SentinelCrimson
)

private fun buildLightScheme(accent: AccentColorPreference) = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.lightPrimary.copy(alpha = 0.14f),
    onPrimaryContainer = accent.lightPrimary,
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0EAFF),
    onSecondaryContainer = Color(0xFF1D4ED8),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = AlabasterBackground,
    onBackground = OnyxText,
    surface = CrispWhiteSurface,
    onSurface = OnyxText,
    surfaceVariant = SoftSlateCard,
    onSurfaceVariant = CharcoalSubtext,
    surfaceContainerLowest = CrispWhiteSurface,
    surfaceContainerLow = AlabasterBackground,
    surfaceContainer = SoftSlateCard,
    surfaceContainerHigh = Color(0xFFE2E6EE),
    outline = LightBorder,
    outlineVariant = Color(0xFFE5E8EF),
    error = CrimsonVelvetDark,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = CrimsonVelvetDark
)

val NoirShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NoirVaultTheme(
    themeMode: ThemeModePreference = ThemeModePreference.DARK,
    accentPreference: AccentColorPreference = AccentColorPreference.GOLD,
    fontScalePreference: FontScalePreference = FontScalePreference.STANDARD,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeModePreference.DARK -> true
        ThemeModePreference.LIGHT -> false
        ThemeModePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) buildDarkScheme(accentPreference) else buildLightScheme(accentPreference)
    val typography = buildNoirTypography(fontScalePreference.multiplier)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findThemeActivity()?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = NoirShapes,
        content = content
    )
}

package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class FolioThemeMode(val displayName: String, val isDark: Boolean, val previewBg: Color, val previewAccent: Color) {
    MIDNIGHT_NEON("Midnight Neon", true, MidnightNeonBackground, MidnightNeonPrimary),
    PREMIUM_ORANGE_LIGHT("Premium Orange", false, OrangeLightBackground, FolioOrangePrimary),
    SOFT_VANILLA_CREAM("Soft Vanilla", false, VanillaSurface, FolioTerracotta),
    EYE_RELAX_SAGE("Eye-Care Sage", false, EyeSageBackground, EyeSagePrimary),
    EYE_RELAX_AMBER("Warm Amber", false, EyeAmberBackground, EyeAmberPrimary),
    EYE_RELAX_TWILIGHT("Twilight Relax", true, EyeTwilightBackground, EyeTwilightPrimary),
    DARK_GREY("Dark Grey", true, DarkGreyBackground, FolioEmberOrange),
    PURE_DARK("Pure Dark", true, PureDarkBackground, FolioAmberOrange),
    MINIMAL_WHITE("Minimal White", false, MinimalWhiteBackground, FolioOrangePrimary)
}

private val MidnightNeonScheme = darkColorScheme(
    primary = MidnightNeonPrimary,
    onPrimary = Color(0xFF04222B),
    primaryContainer = MidnightNeonPrimaryContainer,
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = MidnightNeonSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2B1B5E),
    onSecondaryContainer = Color(0xFFE9D5FF),
    tertiary = NeonHotMagenta,
    onTertiary = Color.White,
    background = MidnightNeonBackground,
    onBackground = MidnightNeonOnBackground,
    surface = MidnightNeonSurface,
    onSurface = MidnightNeonOnBackground,
    surfaceVariant = MidnightNeonSurfaceVariant,
    onSurfaceVariant = MidnightNeonOnSurfaceVariant,
    outline = MidnightNeonOutline
)

private val PremiumOrangeLightScheme = lightColorScheme(
    primary = FolioOrangePrimary,
    onPrimary = Color.White,
    primaryContainer = FolioOrangeLight,
    onPrimaryContainer = FolioOrangeDark,
    secondary = FolioOrangeDark,
    onSecondary = Color.White,
    secondaryContainer = OrangeLightSurfaceVariant,
    onSecondaryContainer = OrangeLightOnBackground,
    background = OrangeLightBackground,
    onBackground = OrangeLightOnBackground,
    surface = OrangeLightSurface,
    onSurface = OrangeLightOnBackground,
    surfaceVariant = OrangeLightSurfaceVariant,
    onSurfaceVariant = OrangeLightOnSurfaceVariant,
    outline = OrangeLightOutline
)

private val SoftVanillaCreamScheme = lightColorScheme(
    primary = FolioTerracotta,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF5E3D3),
    onPrimaryContainer = Color(0xFF7C2D12),
    secondary = Color(0xFF78350F),
    onSecondary = Color.White,
    secondaryContainer = VanillaSurfaceVariant,
    onSecondaryContainer = VanillaOnBackground,
    background = VanillaBackground,
    onBackground = VanillaOnBackground,
    surface = VanillaSurface,
    onSurface = VanillaOnBackground,
    surfaceVariant = VanillaSurfaceVariant,
    onSurfaceVariant = VanillaOnSurfaceVariant,
    outline = VanillaOutline
)

private val EyeRelaxSageScheme = lightColorScheme(
    primary = EyeSagePrimary,
    onPrimary = Color.White,
    primaryContainer = EyeSagePrimaryContainer,
    onPrimaryContainer = EyeSageOnBackground,
    secondary = Color(0xFF1F5130),
    onSecondary = Color.White,
    secondaryContainer = EyeSageSurfaceVariant,
    onSecondaryContainer = EyeSageOnBackground,
    background = EyeSageBackground,
    onBackground = EyeSageOnBackground,
    surface = EyeSageSurface,
    onSurface = EyeSageOnBackground,
    surfaceVariant = EyeSageSurfaceVariant,
    onSurfaceVariant = EyeSageOnSurfaceVariant,
    outline = EyeSageOutline
)

private val EyeRelaxAmberScheme = lightColorScheme(
    primary = EyeAmberPrimary,
    onPrimary = Color.White,
    primaryContainer = EyeAmberPrimaryContainer,
    onPrimaryContainer = Color(0xFF5C2806),
    secondary = Color(0xFF92400E),
    onSecondary = Color.White,
    secondaryContainer = EyeAmberSurfaceVariant,
    onSecondaryContainer = EyeAmberOnBackground,
    background = EyeAmberBackground,
    onBackground = EyeAmberOnBackground,
    surface = EyeAmberSurface,
    onSurface = EyeAmberOnBackground,
    surfaceVariant = EyeAmberSurfaceVariant,
    onSurfaceVariant = EyeAmberOnSurfaceVariant,
    outline = EyeAmberOutline
)

private val EyeRelaxTwilightScheme = darkColorScheme(
    primary = EyeTwilightPrimary,
    onPrimary = Color(0xFF0A2422),
    primaryContainer = EyeTwilightPrimaryContainer,
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF1F1606),
    secondaryContainer = EyeTwilightSurfaceVariant,
    onSecondaryContainer = EyeTwilightOnBackground,
    background = EyeTwilightBackground,
    onBackground = EyeTwilightOnBackground,
    surface = EyeTwilightSurface,
    onSurface = EyeTwilightOnBackground,
    surfaceVariant = EyeTwilightSurfaceVariant,
    onSurfaceVariant = EyeTwilightOnSurfaceVariant,
    outline = EyeTwilightOutline
)

private val DarkGreyScheme = darkColorScheme(
    primary = FolioEmberOrange,
    onPrimary = Color(0xFF18181B),
    primaryContainer = Color(0xFF431407),
    onPrimaryContainer = Color(0xFFFFEDD5),
    secondary = FolioAmberOrange,
    onSecondary = Color(0xFF18181B),
    secondaryContainer = DarkGreySurfaceVariant,
    onSecondaryContainer = DarkGreyOnBackground,
    background = DarkGreyBackground,
    onBackground = DarkGreyOnBackground,
    surface = DarkGreySurface,
    onSurface = DarkGreyOnBackground,
    surfaceVariant = DarkGreySurfaceVariant,
    onSurfaceVariant = DarkGreyOnSurfaceVariant,
    outline = DarkGreyOutline
)

private val PureDarkScheme = darkColorScheme(
    primary = FolioAmberOrange,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF3B1306),
    onPrimaryContainer = Color(0xFFFFEDD5),
    secondary = FolioEmberOrange,
    onSecondary = Color.Black,
    secondaryContainer = PureDarkSurfaceVariant,
    onSecondaryContainer = PureDarkOnBackground,
    background = PureDarkBackground,
    onBackground = PureDarkOnBackground,
    surface = PureDarkSurface,
    onSurface = PureDarkOnBackground,
    surfaceVariant = PureDarkSurfaceVariant,
    onSurfaceVariant = PureDarkOnSurfaceVariant,
    outline = PureDarkOutline
)

private val MinimalWhiteScheme = lightColorScheme(
    primary = FolioOrangePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFF7ED),
    onPrimaryContainer = FolioOrangeDark,
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = MinimalWhiteSurfaceVariant,
    onSecondaryContainer = MinimalWhiteOnBackground,
    background = MinimalWhiteBackground,
    onBackground = MinimalWhiteOnBackground,
    surface = MinimalWhiteSurface,
    onSurface = MinimalWhiteOnBackground,
    surfaceVariant = MinimalWhiteSurfaceVariant,
    onSurfaceVariant = MinimalWhiteOnSurfaceVariant,
    outline = MinimalWhiteOutline
)

fun getColorSchemeForMode(mode: FolioThemeMode): ColorScheme {
    return when (mode) {
        FolioThemeMode.MIDNIGHT_NEON -> MidnightNeonScheme
        FolioThemeMode.PREMIUM_ORANGE_LIGHT -> PremiumOrangeLightScheme
        FolioThemeMode.SOFT_VANILLA_CREAM -> SoftVanillaCreamScheme
        FolioThemeMode.EYE_RELAX_SAGE -> EyeRelaxSageScheme
        FolioThemeMode.EYE_RELAX_AMBER -> EyeRelaxAmberScheme
        FolioThemeMode.EYE_RELAX_TWILIGHT -> EyeRelaxTwilightScheme
        FolioThemeMode.DARK_GREY -> DarkGreyScheme
        FolioThemeMode.PURE_DARK -> PureDarkScheme
        FolioThemeMode.MINIMAL_WHITE -> MinimalWhiteScheme
    }
}

@Composable
fun FolioTheme(
    themeMode: FolioThemeMode = FolioThemeMode.MIDNIGHT_NEON,
    followSystemDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = if (followSystemDark) {
        if (systemDark) FolioThemeMode.MIDNIGHT_NEON else FolioThemeMode.PREMIUM_ORANGE_LIGHT
    } else {
        themeMode
    }
    val colorScheme = getColorSchemeForMode(effectiveMode)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !effectiveMode.isDark
                controller.isAppearanceLightNavigationBars = !effectiveMode.isDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

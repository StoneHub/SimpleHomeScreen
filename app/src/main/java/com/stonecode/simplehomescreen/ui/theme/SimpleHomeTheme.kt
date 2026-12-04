package com.stonecode.simplehomescreen.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val BrandNavy = Color(0xFF0A132D)
private val BrandMint = Color(0xFF34F2B0)
private val BrandMintDeep = Color(0xFF006C4A)
private val BrandSurfaceLight = Color(0xFFF5F6F8)
private val BrandSurfaceDark = Color(0xFF0D1426)

private val FallbackDarkScheme = darkColorScheme(
    primary = BrandMint,
    onPrimary = BrandNavy,
    primaryContainer = Color(0xFF0F3D31),
    onPrimaryContainer = Color(0xFFA7F9D7),
    secondary = Color(0xFFB4C5E4),
    onSecondary = BrandNavy,
    background = BrandSurfaceDark,
    onBackground = Color(0xFFF1F5F9),
    surface = BrandSurfaceDark,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1A233A),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF475569),
)

private val FallbackLightScheme = lightColorScheme(
    primary = BrandMintDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC3FBE4),
    onPrimaryContainer = Color(0xFF002114),
    secondary = Color(0xFF3A4B6C),
    onSecondary = Color.White,
    background = BrandSurfaceLight,
    onBackground = Color(0xFF0F172A),
    surface = BrandSurfaceLight,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    outline = Color(0xFF94A3B8),
)

/**
 * Tokens tuned for crisp legibility on top of the polarized acrylic wallpaper backdrop.
 */
@Immutable
data class AcrylicOverlayTokens(
    val onBackdrop: Color,
    val onBackdropMuted: Color,
    val labelShadow: Color,
    val pillBackground: Color,
    val pillSelectedBackground: Color,
    val pillBorder: Color,
    val pillSelectedBorder: Color,
    val cardBackground: Color,
    val cardBorder: Color,
    val indicatorActive: Color,
    val indicatorInactive: Color,
    val dragHandle: Color,
)

private val DarkAcrylicTokens = AcrylicOverlayTokens(
    onBackdrop = Color(0xFFF8FAFC),
    onBackdropMuted = Color(0xCCEEF2F8),
    labelShadow = Color(0x99050914),
    pillBackground = Color(0x470B1224),
    pillSelectedBackground = Color(0x3DFFFFFF),
    pillBorder = Color(0x2BFFFFFF),
    pillSelectedBorder = Color(0x66FFFFFF),
    cardBackground = Color(0x780B1224),
    cardBorder = Color(0x33FFFFFF),
    indicatorActive = BrandMint,
    indicatorInactive = Color(0x66FFFFFF),
    dragHandle = Color(0x7AFFFFFF),
)

private val LightAcrylicTokens = AcrylicOverlayTokens(
    onBackdrop = Color(0xFF0F172A),
    onBackdropMuted = Color(0xCC1E293B),
    labelShadow = Color(0x66FFFFFF),
    pillBackground = Color(0x66FFFFFF),
    pillSelectedBackground = Color(0xCCFFFFFF),
    pillBorder = Color(0x4D0F172A),
    pillSelectedBorder = Color(0x800F172A),
    cardBackground = Color(0xB8FFFFFF),
    cardBorder = Color(0x3D0F172A),
    indicatorActive = BrandMintDeep,
    indicatorInactive = Color(0x520F172A),
    dragHandle = Color(0x660F172A),
)

val LocalAcrylicTokens = staticCompositionLocalOf { DarkAcrylicTokens }

@Composable
fun SimpleHomeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor -> if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> FallbackDarkScheme
        else -> FallbackLightScheme
    }
    val acrylicTokens = if (darkTheme) DarkAcrylicTokens else LightAcrylicTokens

    CompositionLocalProvider(LocalAcrylicTokens provides acrylicTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}

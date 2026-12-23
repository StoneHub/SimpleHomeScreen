package com.stonecode.simplehomescreen.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
    MaterialTheme(colorScheme = colorScheme, content = content)
}

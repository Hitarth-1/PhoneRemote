package com.example.phoneremote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object NothingColors {
    val Black = Color(0xFF000000)
    val Surface = Color(0xFF0D0D0D)
    val SurfaceRaised = Color(0xFF171717)
    val SurfaceMuted = Color(0xFF1F1F21)
    val Border = Color(0xFF2A2A2D)
    val BorderStrong = Color(0xFF48484A)
    val White = Color(0xFFFFFFFF)
    val OffWhite = Color(0xFFE5E5E7)
    val Secondary = Color(0xFF8E8E93)
    val Dim = Color(0xFF56565A)
    val DotGrid = Color(0xFF232325)
}

private val MonochromeScheme = darkColorScheme(
    primary = NothingColors.White,
    onPrimary = NothingColors.Black,
    primaryContainer = NothingColors.SurfaceRaised,
    onPrimaryContainer = NothingColors.White,
    secondary = NothingColors.OffWhite,
    onSecondary = NothingColors.Black,
    secondaryContainer = NothingColors.SurfaceRaised,
    onSecondaryContainer = NothingColors.White,
    tertiary = NothingColors.Secondary,
    onTertiary = NothingColors.Black,
    background = NothingColors.Black,
    onBackground = NothingColors.White,
    surface = NothingColors.Surface,
    onSurface = NothingColors.White,
    surfaceVariant = NothingColors.SurfaceRaised,
    onSurfaceVariant = NothingColors.Secondary,
    outline = NothingColors.Border,
    outlineVariant = NothingColors.Border,
    error = NothingColors.White,
    onError = NothingColors.Black
)

private val NothingTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 1.8.sp,
        color = NothingColors.White
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.2.sp,
        color = NothingColors.White
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        color = NothingColors.Secondary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = NothingColors.OffWhite
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        color = NothingColors.Secondary
    )
)

@Composable
fun NothingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonochromeScheme,
        typography = NothingTypography,
        content = content
    )
}

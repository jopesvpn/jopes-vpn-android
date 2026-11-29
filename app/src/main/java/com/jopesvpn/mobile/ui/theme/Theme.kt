package com.jopesvpn.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object JopesColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF111113)
    val SurfaceRaised = Color(0xFF1A1A1F)
    val Glass = Color(0xFF18181B).copy(alpha = 0.78f)
    val GlassFallback = Color(0xFF18181B).copy(alpha = 0.92f)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8E8E93)
    val Outline = Color(0xFF26262B)
    val Error = Color(0xFFFF5A5F)
    val Success = Color(0xFF34C759)
    val Warning = Color(0xFFFFB800)
    val AccentStart = Color(0xFFFF6B00)
    val AccentEnd = Color(0xFFFFB800)
    val AccentDeepStart = Color(0xFFE85D00)
    val AccentDeepEnd = Color(0xFFFF9E00)
    val AccentGradient = Brush.linearGradient(listOf(AccentStart, AccentEnd))
    val AccentDeepGradient = Brush.linearGradient(listOf(AccentDeepStart, AccentDeepEnd))
    val ButtonGradient = Brush.linearGradient(listOf(AccentStart, AccentDeepEnd))
    val AccentInk = Color(0xFF1A0700)
    val AccentGlow = Color(0xFFFF8A1F)
    val BackgroundGlow = Color(0xFF2A1406)
}

private val JopesDarkColors = darkColorScheme(
    primary = JopesColors.AccentStart,
    onPrimary = JopesColors.AccentInk,
    primaryContainer = Color(0xFF2A1608),
    onPrimaryContainer = Color(0xFFFFD9C2),
    secondary = JopesColors.AccentEnd,
    onSecondary = JopesColors.AccentInk,
    background = JopesColors.Background,
    onBackground = JopesColors.TextPrimary,
    surface = JopesColors.Surface,
    onSurface = JopesColors.TextPrimary,
    surfaceVariant = JopesColors.SurfaceRaised,
    onSurfaceVariant = JopesColors.TextSecondary,
    outline = JopesColors.Outline,
    outlineVariant = JopesColors.Outline,
    error = JopesColors.Error,
    onError = Color(0xFF2A0606),
)

private val JopesTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 56.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontSize = 44.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-1).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)

val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun JopesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JopesDarkColors,
        typography = JopesTypography,
        content = content,
    )
}

package com.jopesvpn.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jopesvpn.network.ThemeMode

data class JopesPalette(
    val isLight: Boolean,
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val brand: Color,
    val brandPressed: Color,
    val brandInk: Color,
    val brandTint: Color,
    val brandBorder: Color,
    val good: Color,
    val goodTint: Color,
    val warning: Color,
    val warningTint: Color,
    val danger: Color,
    val dangerTint: Color,
    val scrim: Color,
)

private val DarkPalette = JopesPalette(
    isLight = false,
    background = Color(0xFF090A0D),
    surface1 = Color(0xFF14161D),
    surface2 = Color(0xFF1D202A),
    surfaceElevated = Color(0xFF242836),
    border = Color(0xFF232734),
    textPrimary = Color(0xFFF5F7FA),
    textSecondary = Color(0xFF9CA3AF),
    textTertiary = Color(0xFF6B7280),
    brand = Color(0xFFFF6B1A),
    brandPressed = Color(0xFFE0560A),
    brandInk = Color(0xFFFFFFFF),
    brandTint = Color(0x24FF6B1A),
    brandBorder = Color(0x73FF6B1A),
    good = Color(0xFF10B981),
    goodTint = Color(0x2410B981),
    warning = Color(0xFFF59E0B),
    warningTint = Color(0x24F59E0B),
    danger = Color(0xFFEF4444),
    dangerTint = Color(0x24EF4444),
    scrim = Color(0x99000000),
)

private val AmoledPalette = DarkPalette.copy(
    background = Color(0xFF000000),
    surface1 = Color(0xFF0E1015),
    surface2 = Color(0xFF171A22),
    border = Color(0xFF1C202B),
)

private val LightPalette = JopesPalette(
    isLight = true,
    background = Color(0xFFF5F6F8),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEEF0F4),
    surfaceElevated = Color(0xFFFFFFFF),
    border = Color(0xFFE5E7EB),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF4B5563),
    textTertiary = Color(0xFF9CA3AF),
    brand = Color(0xFFE85D0A),
    brandPressed = Color(0xFFC94A00),
    brandInk = Color(0xFFFFFFFF),
    brandTint = Color(0x24FF6B1A),
    brandBorder = Color(0x73FF6B1A),
    good = Color(0xFF059669),
    goodTint = Color(0x2410B981),
    warning = Color(0xFFD97706),
    warningTint = Color(0x24F59E0B),
    danger = Color(0xFFDC2626),
    dangerTint = Color(0x24EF4444),
    scrim = Color(0x66000000),
)

val LocalJopesPalette = staticCompositionLocalOf { DarkPalette }

object JopesColors {
    val palette: JopesPalette
        @Composable get() = LocalJopesPalette.current
    val Background: Color @Composable get() = palette.background
    val Surface: Color @Composable get() = palette.surface1
    val SurfaceRaised: Color @Composable get() = palette.surface2
    val SurfaceElevated: Color @Composable get() = palette.surfaceElevated
    val Outline: Color @Composable get() = palette.border
    val TextPrimary: Color @Composable get() = palette.textPrimary
    val TextSecondary: Color @Composable get() = palette.textSecondary
    val TextTertiary: Color @Composable get() = palette.textTertiary
    val AccentStart: Color @Composable get() = palette.brand
    val AccentPressed: Color @Composable get() = palette.brandPressed
    val AccentInk: Color @Composable get() = palette.brandInk
    val AccentTint: Color @Composable get() = palette.brandTint
    val AccentBorder: Color @Composable get() = palette.brandBorder
    val Success: Color @Composable get() = palette.good
    val SuccessTint: Color @Composable get() = palette.goodTint
    val Warning: Color @Composable get() = palette.warning
    val WarningTint: Color @Composable get() = palette.warningTint
    val Error: Color @Composable get() = palette.danger
    val ErrorTint: Color @Composable get() = palette.dangerTint
    val Scrim: Color @Composable get() = palette.scrim
    val ButtonGradient: Brush
        @Composable get() = Brush.linearGradient(listOf(palette.brandPressed, palette.brandPressed))
    val AccentGradient: Brush
        @Composable get() = Brush.linearGradient(listOf(palette.brand, palette.brand))
    val AccentDeepGradient: Brush
        @Composable get() = Brush.linearGradient(listOf(palette.brandPressed, palette.brandPressed))
}

private val JopesTypography = Typography(
    displayLarge = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
    displayMedium = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
    headlineLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun JopesTheme(themeMode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val palette = when (themeMode) {
        ThemeMode.DARK -> DarkPalette
        ThemeMode.AMOLED -> AmoledPalette
        ThemeMode.LIGHT -> LightPalette
        ThemeMode.SYSTEM -> if (dark) DarkPalette else LightPalette
    }
    val scheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.brand,
            onPrimary = palette.brandInk,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface1,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White,
        )
    } else {
        darkColorScheme(
            primary = palette.brand,
            onPrimary = palette.brandInk,
            primaryContainer = palette.surface2,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.brand,
            onSecondary = palette.brandInk,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface1,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            outlineVariant = palette.border,
            error = palette.danger,
            onError = Color.White,
        )
    }
    CompositionLocalProvider(LocalJopesPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = JopesTypography,
            content = content,
        )
    }
}

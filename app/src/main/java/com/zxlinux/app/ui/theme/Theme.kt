package com.zxlinux.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

object ZXColors {
    val Background = Color(0xFF090914)
    val BackgroundDeep = Color(0xFF05050B)
    val Surface = Color(0xFF111226)
    val SurfaceVariant = Color(0xFF181936)
    val SurfaceElevated = Color(0xFF1F2044)
    val CardBorder = Color(0xFF2B2C58)
    val CardBorderGlow = Color(0xFF6D28D9)

    val Primary = Color(0xFF7C3AED)
    val PrimaryBright = Color(0xFF9333EA)
    val PrimaryLight = Color(0xFFA855F7)
    val AccentIndigo = Color(0xFF4F46E5)

    val Green = Color(0xFF10B981)
    val GreenBg = Color(0xFF0A2E24)
    val GreenBorder = Color(0xFF059669)

    val Blue = Color(0xFF38BDF8)
    val RoyalBlue = Color(0xFF3B82F6)
    val Orange = Color(0xFFF97316)
    val UbuntuOrange = Color(0xFFE95420)
    val Amber = Color(0xFFF59E0B)
    val Yellow = Color(0xFFFACC15)
    val Red = Color(0xFFEF4444)
    val RedBg = Color(0xFF2D0F18)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val Divider = Color(0xFF1E1F3F)
}

private val ZXDarkColorScheme = darkColorScheme(
    primary = ZXColors.Primary,
    onPrimary = Color.White,
    secondary = ZXColors.PrimaryLight,
    onSecondary = Color.White,
    tertiary = ZXColors.Blue,
    background = ZXColors.Background,
    onBackground = ZXColors.TextPrimary,
    surface = ZXColors.Surface,
    onSurface = ZXColors.TextPrimary,
    surfaceVariant = ZXColors.SurfaceVariant,
    onSurfaceVariant = ZXColors.TextSecondary,
    error = ZXColors.Red,
    onError = Color.White,
    outline = ZXColors.CardBorder
)

val ZXTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        color = ZXColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 23.sp,
        color = ZXColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = ZXColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = ZXColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = ZXColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = ZXColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        color = ZXColors.TextSecondary
    )
)

/**
 * Clamps Android system fontScale to [0.88f..1.08f] so large accessibility fonts or OEM display
 * scaling (e.g. ColorOS/MIUI/OneUI) never clip bottom tabs or overflow compact dashboard cards.
 */
@Composable
fun ZXLinuxTheme(content: @Composable () -> Unit) {
    val systemDensity = LocalDensity.current
    val safeDensity = Density(
        density = systemDensity.density,
        fontScale = systemDensity.fontScale.coerceIn(0.88f, 1.08f)
    )
    CompositionLocalProvider(LocalDensity provides safeDensity) {
        MaterialTheme(
            colorScheme = ZXDarkColorScheme,
            typography = ZXTypography,
            content = content
        )
    }
}

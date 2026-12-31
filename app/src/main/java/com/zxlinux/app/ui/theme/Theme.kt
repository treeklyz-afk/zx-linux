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

/**
 * Pure OLED Dark + Fiery Ubuntu Orange & Crimson Red Theme (v3.0.0)
 * Battery-friendly AMOLED blacks with high-contrast flame accents.
 */
object ZXColors {
    val Background = Color(0xFF050507)
    val BackgroundDeep = Color(0xFF020204)
    val Surface = Color(0xFF101016)
    val SurfaceVariant = Color(0xFF171720)
    val SurfaceElevated = Color(0xFF20202C)
    val CardBorder = Color(0xFF272736)
    val CardBorderGlow = Color(0xFFEA580C)

    // Primary flame orange + crimson red pair
    val Primary = Color(0xFFF97316)
    val PrimaryBright = Color(0xFFEF4444)
    val PrimaryLight = Color(0xFFFB923C)
    val AccentIndigo = Color(0xFFDC2626)

    val Green = Color(0xFF10B981)
    val GreenBg = Color(0xFF07211B)
    val GreenBorder = Color(0xFF059669)

    val Blue = Color(0xFF38BDF8)
    val RoyalBlue = Color(0xFF60A5FA)
    val Orange = Color(0xFFF97316)
    val UbuntuOrange = Color(0xFFE95420)
    val Amber = Color(0xFFF59E0B)
    val Yellow = Color(0xFFFACC15)
    val Red = Color(0xFFEF4444)
    val RedBg = Color(0xFF260D12)

    val TextPrimary = Color(0xFFFAFAFA)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
    val Divider = Color(0xFF1F1F29)
}

private val ZXDarkColorScheme = darkColorScheme(
    primary = ZXColors.Primary,
    onPrimary = Color.White,
    secondary = ZXColors.PrimaryLight,
    onSecondary = Color.White,
    tertiary = ZXColors.Red,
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

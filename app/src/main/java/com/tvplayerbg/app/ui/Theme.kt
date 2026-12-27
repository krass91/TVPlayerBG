package com.tvplayerbg.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tvplayerbg.app.R

object Palette {
    val Bg = Color(0xFF050508)
    val BgSoft = Color(0xFF09090D)
    val Surface = Color(0xFF101014)
    val SurfaceHigh = Color(0xFF17171E)
    val SurfaceGlass = Color(0xE614141A)
    val Stroke = Color(0xFF2C2C36)
    val StrokeSoft = Color(0xFF1D1D26)
    val TextPrimary = Color(0xFFF6F6F8)
    val TextSecondary = Color(0xFFA8A8B5)
    val TextTertiary = Color(0xFF6E6E7D)
    val Cyan = Color(0xFF31E8FF)
    val Blue = Color(0xFF2C63FF)
    val Violet = Color(0xFF8B3DFF)
    val Pink = Color(0xFFFF4FCF)
    val Live = Color(0xFFFF4D5E)
    val Green = Color(0xFF43E08B)
    val Amber = Color(0xFFFFC24B)
}

// DM Sans ships as a variable font; pin the wght axis per weight so Cyrillic
// headings and buttons render with the intended bold/semibold contrast on API 26+.
private fun dmWeight(weight: Int) = FontVariation.Settings(FontVariation.weight(weight))

val DMSans = FontFamily(
    Font(R.font.dm_sans_variable, FontWeight.Normal, variationSettings = dmWeight(400)),
    Font(R.font.dm_sans_variable, FontWeight.Medium, variationSettings = dmWeight(500)),
    Font(R.font.dm_sans_variable, FontWeight.SemiBold, variationSettings = dmWeight(600)),
    Font(R.font.dm_sans_variable, FontWeight.Bold, variationSettings = dmWeight(700)),
    Font(R.font.dm_sans_variable, FontWeight.ExtraBold, variationSettings = dmWeight(800)),
)

val Montserrat = FontFamily(
    Font(R.font.montserrat_bold, FontWeight.Bold),
    Font(R.font.montserrat_bold, FontWeight.ExtraBold),
)

private val scheme = darkColorScheme(
    primary = Palette.Cyan,
    onPrimary = Color(0xFF001318),
    secondary = Palette.Violet,
    background = Palette.Bg,
    surface = Palette.Surface,
    surfaceVariant = Palette.SurfaceHigh,
    onBackground = Palette.TextPrimary,
    onSurface = Palette.TextPrimary,
    onSurfaceVariant = Palette.TextSecondary,
    outline = Palette.Stroke,
    error = Color(0xFFFF6B78)
)

val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 54.sp, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Bold, fontSize = 38.sp, lineHeight = 44.sp, letterSpacing = (-0.3).sp),
    displaySmall = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.2).sp),
    headlineLarge = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.3.sp)
)

@Composable
fun TVPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}

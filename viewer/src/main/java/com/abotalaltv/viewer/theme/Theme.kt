package com.abotalaltv.viewer.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abotalaltv.viewer.R

val DeepNavyVoid = Color(0xFF050B18)
val DeepNavySurface = Color(0xFF0A1633)
val DeepNavyCard = Color(0xFF0E2252)
val DeepNavyElevated = Color(0xFF153172)

val RoyalBlueDeep = Color(0xFF062B87)
val RoyalBlue = Color(0xFF0B46C4)
val RoyalBlueBright = Color(0xFF1560EB)
val RoyalBlueGlow = Color(0xFF60A5FA)

val CinemaRed = Color(0xFFDC1F2C)
val CinemaRedDeep = Color(0xFFB3121E)
val CinemaRedSoft = Color(0xFFEF4444)

val RoyalGold = Color(0xFFD4AF37)
val RoyalGoldBright = Color(0xFFF5C451)
val RoyalGoldMuted = Color(0xFF8C7228)

val EmeraldSuccess = Color(0xFF10B981)
val AmberWarning = Color(0xFFF59E0B)

val CrispWhite = Color(0xFFF8FAFC)
val SoftSilver = Color(0xFFCBD5E1)
val MutedSlate = Color(0xFF7D8FA9)
val SubtleBorder = Color(0xFF1E3B7A)

val CairoFontFamily = FontFamily(
    Font(R.font.cairo_extralight, FontWeight.ExtraLight),
    Font(R.font.cairo_light, FontWeight.Light),
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_medium, FontWeight.Medium),
    Font(R.font.cairo_semibold, FontWeight.SemiBold),
    Font(R.font.cairo_bold, FontWeight.Bold),
    Font(R.font.cairo_extrabold, FontWeight.ExtraBold),
    Font(R.font.cairo_black, FontWeight.Black)
)

val ViewerTypography = Typography(
    displayLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Black, fontSize = 32.sp, lineHeight = 40.sp),
    displayMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, lineHeight = 32.sp),
    headlineLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 30.sp),
    headlineMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 23.sp),
    titleMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    titleSmall = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Light, fontSize = 11.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp)
)

val ViewerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun parseColorSafe(hex: String, fallback: Color): Color {
    return runCatching {
        val clean = hex.trim()
        if (clean.isBlank()) return fallback
        Color(android.graphics.Color.parseColor(clean))
    }.getOrDefault(fallback)
}

@Composable
fun AbotalalViewerTheme(
    primaryHex: String = "#1E56D9",
    secondaryHex: String = "#D4AF37",
    accentRedHex: String = "#DC1F2C",
    bgHex: String = "#050B18",
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = parseColorSafe(primaryHex, RoyalBlueBright),
        onPrimary = CrispWhite,
        primaryContainer = RoyalBlue,
        onPrimaryContainer = CrispWhite,
        secondary = parseColorSafe(secondaryHex, RoyalGold),
        onSecondary = DeepNavyVoid,
        tertiary = parseColorSafe(accentRedHex, CinemaRed),
        onTertiary = CrispWhite,
        background = parseColorSafe(bgHex, DeepNavyVoid),
        onBackground = CrispWhite,
        surface = DeepNavySurface,
        onSurface = CrispWhite,
        surfaceVariant = DeepNavyCard,
        onSurfaceVariant = SoftSilver,
        outline = SubtleBorder,
        error = CinemaRedSoft,
        onError = CrispWhite
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ViewerTypography,
            shapes = ViewerShapes,
            content = content
        )
    }
}

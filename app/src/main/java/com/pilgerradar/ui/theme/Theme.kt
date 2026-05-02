package com.pilgerradar.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import com.pilgerradar.R

// ─── PilgerColors (alle 11 Farbtöne aus dem MD-Konzept) ──────────────────
object PilgerColors {
    val Gold       = Color(0xFFC8952A)
    val GoldLight  = Color(0xFFE8B84B)
    val GoldPale   = Color(0xFFF5E6C0)
    val Dark       = Color(0xFF1A1208)
    val Brown      = Color(0xFF3D2B0F)
    val Stone      = Color(0xFF8B7355)
    val Parchment  = Color(0xFFF7F0E0)
    val Shell      = Color(0xFFFFF8EE)
    val Green      = Color(0xFF2D5016)
    val GreenLight = Color(0xFF4A7C28)
    val Red        = Color(0xFF8B1A1A)
}

// Backwards-Kompatibilität (alte Imports)
val GoldColor         = PilgerColors.Gold
val GoldLight         = PilgerColors.GoldLight
val GoldPale          = PilgerColors.GoldPale
val PilgrimGreen      = PilgerColors.Green
val PilgrimGreenLight = PilgerColors.GreenLight
val PilgrimBrown      = PilgerColors.Brown
val PilgrimStone      = PilgerColors.Stone

// ─── Google Fonts via Downloadable Fonts API ──────────────────────────────
private val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private val cinzelFamily = FontFamily(
    Font(googleFont = GoogleFont("Cinzel"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Cinzel"), fontProvider = googleFontProvider, weight = FontWeight.Bold),
    Font(googleFont = GoogleFont("Cinzel"), fontProvider = googleFontProvider, weight = FontWeight.Black)
)

private val baskervilleFamily = FontFamily(
    Font(googleFont = GoogleFont("Libre Baskerville"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Libre Baskerville"), fontProvider = googleFontProvider, weight = FontWeight.Normal, style = FontStyle.Italic),
    Font(googleFont = GoogleFont("Libre Baskerville"), fontProvider = googleFontProvider, weight = FontWeight.Bold)
)

private val sourceCodeFamily = FontFamily(
    Font(googleFont = GoogleFont("Source Code Pro"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Source Code Pro"), fontProvider = googleFontProvider, weight = FontWeight.SemiBold)
)

object PilgerFonts {
    val Heading = cinzelFamily
    val Body = baskervilleFamily
    val Mono = sourceCodeFamily
}

private val pilgerTypography = Typography(
    displayLarge   = TextStyle(fontFamily = cinzelFamily, fontWeight = FontWeight.Black, fontSize = 48.sp),
    displayMedium  = TextStyle(fontFamily = cinzelFamily, fontWeight = FontWeight.Bold,  fontSize = 36.sp),
    headlineLarge  = TextStyle(fontFamily = cinzelFamily, fontWeight = FontWeight.Bold,  fontSize = 28.sp),
    headlineMedium = TextStyle(fontFamily = cinzelFamily, fontWeight = FontWeight.Bold,  fontSize = 22.sp),
    titleLarge     = TextStyle(fontFamily = cinzelFamily, fontWeight = FontWeight.Bold,  fontSize = 18.sp),
    titleMedium    = TextStyle(fontFamily = cinzelFamily, fontWeight = FontWeight.Bold,  fontSize = 15.sp),
    bodyLarge      = TextStyle(fontFamily = baskervilleFamily, fontSize = 16.sp),
    bodyMedium     = TextStyle(fontFamily = baskervilleFamily, fontSize = 14.sp),
    labelLarge     = TextStyle(fontFamily = sourceCodeFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 1.5.sp),
    labelMedium    = TextStyle(fontFamily = sourceCodeFamily, fontSize = 11.sp, letterSpacing = 1.2.sp),
)

private val DarkColorScheme = darkColorScheme(
    primary          = PilgerColors.GoldLight,
    onPrimary        = PilgerColors.Dark,
    primaryContainer = PilgerColors.Brown,
    secondary        = PilgerColors.GreenLight,
    tertiary         = PilgerColors.Stone,
    background       = PilgerColors.Dark,
    surface          = Color(0xFF241A0A),
    surfaceVariant   = Color(0xFF302010),
    onBackground     = PilgerColors.GoldPale,
    onSurface        = PilgerColors.GoldPale,
    onSurfaceVariant = PilgerColors.Stone,
    error            = PilgerColors.Red,
)

private val LightColorScheme = lightColorScheme(
    primary          = PilgerColors.Gold,
    onPrimary        = Color.White,
    primaryContainer = PilgerColors.GoldPale,
    secondary        = PilgerColors.Green,
    tertiary         = PilgerColors.Stone,
    background       = PilgerColors.Parchment,
    surface          = PilgerColors.Shell,
    surfaceVariant   = Color(0xFFEEE0C8),
    onBackground     = PilgerColors.Brown,
    onSurface        = PilgerColors.Brown,
    onSurfaceVariant = PilgerColors.Stone,
    error            = PilgerColors.Red,
)

@Composable
fun PilgerRadarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = pilgerTypography,
        content = content
    )
}

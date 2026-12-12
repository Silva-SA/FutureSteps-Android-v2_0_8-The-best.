package com.silvaai.futuresteps.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.R

/** Global app settings exposed through composition (lang/theme/font engine). */
data class FsEnv(
    val lang: String = "en",
    val theme: FsColors = ThemeDark,
    val engine: String = "chrome" // chrome | metal | contrast | bronze | tajawal
)

val LocalFsEnv = staticCompositionLocalOf { FsEnv() }
val LocalCardPalette = compositionLocalOf { CardPalette(Color.Unspecified, Color.Unspecified, Color.Unspecified) }

/** Text colors used over a painted card (auto-contrast engine). */
data class CardPalette(val text: Color, val dim: Color, val ring: Color)

// ---------------------------------------------------------------------------
// Font families (bundled TTFs)
// ---------------------------------------------------------------------------
val TajawalFamily = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_medium, FontWeight.Medium),
    Font(R.font.tajawal_bold, FontWeight.Bold),
    Font(R.font.tajawal_extrabold, FontWeight.ExtraBold),
    Font(R.font.tajawal_black, FontWeight.Black)
)

val OutfitFamily = FontFamily(
    Font(R.font.outfit_400, FontWeight.Normal),
    Font(R.font.outfit_500, FontWeight.Medium),
    Font(R.font.outfit_700, FontWeight.Bold),
    Font(R.font.outfit_800, FontWeight.ExtraBold),
    Font(R.font.outfit_900, FontWeight.Black)
)

val OrbitronFamily = FontFamily(
    Font(R.font.orbitron_500, FontWeight.Medium),
    Font(R.font.orbitron_700, FontWeight.Bold),
    Font(R.font.orbitron_900, FontWeight.Black)
)

val PlayfairItalicFamily = FontFamily(
    Font(R.font.playfairdisplay_italic_700, FontWeight.Bold, style = androidx.compose.ui.text.font.FontStyle.Italic),
    Font(R.font.playfairdisplay_italic_900, FontWeight.Black, style = androidx.compose.ui.text.font.FontStyle.Italic)
)

/** Base body family: Tajawal for Arabic + for the Tajawal luxury engine, Outfit otherwise. */
fun baseFamily(env: FsEnv): FontFamily =
    if (env.lang == "ar" || env.engine == "tajawal") TajawalFamily else OutfitFamily

/** Digits / timer font (Orbitron, tabular). */
val digitsStyle = TextStyle(
    fontFamily = OrbitronFamily,
    fontFeatureSettings = "tnum",
    letterSpacing = 1.sp
)

fun titleShadow(isDark: Boolean) =
    if (isDark) Shadow(Color(0x33000000), offset = androidx.compose.ui.geometry.Offset(0f, 1f), blurRadius = 2f)
    else Shadow(Color(0x22000000), offset = androidx.compose.ui.geometry.Offset(0f, 1f), blurRadius = 2f)

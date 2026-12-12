package com.silvaai.futuresteps.ui.whiteboard

import androidx.compose.ui.graphics.Color
import com.silvaai.futuresteps.ui.paint.colorToHsv
import com.silvaai.futuresteps.ui.paint.hsvToColor
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Board colours (v2.0.3).
 *
 * Every colour the whiteboard stores — strokes, text, shapes, the paper — is a
 * 0xAARRGGBB Long: the SAME byte order `Color(Long)` and `android.graphics.Paint.color`
 * read. The v2.0.2 panels packed their own value as red | green<<8 | blue<<16,
 * i.e. with the red and blue channels exchanged, so whatever the user picked in
 * the spectrum came out with red and blue swapped. All packing goes through the
 * functions below now, and the unit tests round-trip them.
 */

/** Packs 0..255 channels into the board's 0xAARRGGBB Long. */
internal fun wbArgb(red: Int, green: Int, blue: Int, alpha: Int = 255): Long =
    ((alpha.coerceIn(0, 255) shl 24) or (red.coerceIn(0, 255) shl 16) or
        (green.coerceIn(0, 255) shl 8) or blue.coerceIn(0, 255)).toLong() and 0xFFFFFFFFL

/** 0..1 sRGB channels → board colour. */
fun wbColor(red: Float, green: Float, blue: Float): Long =
    wbArgb(
        (red * 255f).roundToInt(), (green * 255f).roundToInt(), (blue * 255f).roundToInt()
    )

/** (hue 0..360, saturation, brightness) → board colour. */
fun wbFromHsv(h: Float, s: Float, v: Float): Long {
    val c = hsvToColor(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
    return wbColor(c.red, c.green, c.blue)
}

/** board colour → (hue, saturation, brightness). */
fun wbHsv(argb: Long): Triple<Float, Float, Float> = colorToHsv(Color(argb))

/** board colour → "#RRGGBB" (physical channel order, read left-to-right in every language). */
fun wbHex(argb: Long): String = String.format(Locale.US, "#%06X", (argb and 0xFFFFFFL).toInt())

// ---------------------------------------------------------------------------
// PHYSICAL panel geometry
//
// The colour panel draws and reads PHYSICAL coordinates: x = 0 is the LEFT edge
// and y = 0 the TOP edge on every device and in every language. Nothing goes
// through start/end alignment or relative offsets, so an RTL language (Arabic)
// can never mirror the panel — the bug that made the card picker "mark blue
// when green was picked".
// ---------------------------------------------------------------------------

/** fraction along the hue strip (0 = left edge) → hue in degrees. */
fun hueFromFraction(fx: Float): Float = (fx.coerceIn(0f, 1f) * 360f).coerceAtMost(359.99f)

/** hue in degrees → fraction along the hue strip. */
fun fractionFromHue(h: Float): Float = h.coerceIn(0f, 359.99f) / 360f

/**
 * (x, y) fractions of the spectrum square → (saturation, brightness):
 * saturation grows from the left edge, brightness fades towards the bottom.
 */
fun svFromFraction(fx: Float, fy: Float): Pair<Float, Float> =
    fx.coerceIn(0f, 1f) to (1f - fy.coerceIn(0f, 1f))

/** (saturation, brightness) → (x, y) fractions of the spectrum square. */
fun fractionFromSv(s: Float, v: Float): Pair<Float, Float> =
    s.coerceIn(0f, 1f) to (1f - v.coerceIn(0f, 1f))

/** relative luminance of a board colour (0 = black, 1 = white). */
fun wbLuminance(argb: Long): Float {
    val c = Color(argb)
    return 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
}

// ---------------------------------------------------------------------------
// Presets
// ---------------------------------------------------------------------------

/** Ten inks for the pen / the text / the shapes, always one tap away. */
val WbInkPresets: List<Long> = listOf(
    0xFF111827L,   // ink black
    0xFFFFFFFFL,   // white
    0xFFEF4444L,   // red
    0xFFF97316L,   // orange
    0xFFFACC15L,   // yellow
    0xFF22C55EL,   // green
    0xFF2563EBL,   // blue
    0xFF7C3AEDL,   // violet
    0xFFEC4899L,   // pink
    0xFF92400EL    // brown
)

/** handy paper presets: white → cream → pastels → grey → dark. */
val WbPagePresets: List<Long> = listOf(
    0xFFFFFFFFL, 0xFFFDF6E3L, 0xFFEFF6FFL, 0xFFECFDF5L, 0xFFFEF9C3L,
    0xFFFDF2F8L, 0xFFE5E7EBL, 0xFF1E293BL, 0xFF111111L
)

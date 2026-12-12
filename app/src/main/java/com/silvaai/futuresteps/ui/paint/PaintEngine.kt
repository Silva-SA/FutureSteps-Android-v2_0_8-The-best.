package com.silvaai.futuresteps.ui.paint

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.silvaai.futuresteps.ui.theme.CardPalette
import com.silvaai.futuresteps.ui.theme.c
import kotlin.math.hypot

/**
 * 2D colour-spectrum + opacity engine for every card — ported from the
 * original PaintSpec { mode, colors[], angle, radial, opacity }.
 */
data class PaintSpec(
    val mode: String = "default",          // default | solid | gradient
    val colors: List<String> = emptyList(),
    val angle: Int = 135,                  // 0 | 45 | 90 | 135
    val radial: String = "none",           // none | out | in
    val opacity: Float = 1f
) {
    val isDefault: Boolean get() = mode == "default"
    val isEmpty: Boolean get() = colors.filter { it.isNotBlank() }.isEmpty()
}

val DefaultPaint = PaintSpec()

/** The 8 factory presets shown in the picker. */
val PaintPresets = listOf(
    PaintSpec("gradient", listOf("#6D28D9", "#2563EB", "#38BDF8"), 135, "none", 0.95f),
    PaintSpec("gradient", listOf("#EA580C", "#F59E0B"), 90, "none", 0.95f),
    PaintSpec("gradient", listOf("#DB2777", "#8B5CF6"), 45, "none", 0.92f),
    PaintSpec("gradient", listOf("#0D9488", "#34D399"), 45, "none", 0.95f),
    PaintSpec("gradient", listOf("#B45309", "#78350F"), 135, "none", 0.95f),
    PaintSpec("solid", listOf("#0F172A"), 0, "none", 0.90f),
    PaintSpec("solid", listOf("#F8FAFC"), 0, "none", 0.92f),
    PaintSpec("gradient", listOf("#FDE68A", "#B45309", "#FDE68A"), 90, "out", 0.80f)
)

fun parseHex(hex: String): Color = try { c(hex) } catch (e: Exception) { Color(0xFF6366F1) }

/** CSS-style linear direction for the 4 supported angles. */
internal fun lineEnds(angle: Int, size: Size): Pair<Offset, Offset> = when (angle) {
    0 -> Offset(size.width / 2f, size.height) to Offset(size.width / 2f, 0f)          // to top
    45 -> Offset(0f, size.height) to Offset(size.width, 0f)                            // to top-right
    90 -> Offset(0f, size.height / 2f) to Offset(size.width, size.height / 2f)         // to right
    else -> Offset(0f, 0f) to Offset(size.width, size.height)                          // 135: to bottom-right
}

/**
 * v2.0.8: how many degrees the UP arrow on a direction button must be
 * turned (clockwise) to show where the gradient flows. The angles are
 * CSS-like — 0 = to top, 45 = to top-right, 90 = to right, 135 = to
 * bottom-right — which is exactly "clockwise from up", so the turn IS the
 * angle. (The buttons used to add 90°: every arrow pointed one quarter
 * off — the "to top" button showed a right arrow and so on.)
 */
fun gradientArrowRotation(angle: Int): Float = angle.toFloat()

/** Draws the paint as the card background. No-op when the paint is default/empty. */
fun DrawScope.drawPaint(paint: PaintSpec) {
    if (paint.isDefault) return
    val cols = paint.colors.filter { it.isNotBlank() }.map { parseHex(it) }
    if (cols.isEmpty()) return
    val alpha = paint.opacity.coerceIn(0.05f, 1f)
    if (paint.mode == "solid" || cols.size == 1) {
        drawRect(cols[0].copy(alpha = alpha))
        return
    }
    if (paint.radial != "none") {
        // radial: "out" = center → outside, "in" = outside → center
        val ordered = if (paint.radial == "out") cols else cols.reversed()
        val center = Offset(size.width / 2f, size.height * 0.42f)
        val radius = hypot(size.width / 2f, size.height * 0.58f)
        val stops = ordered.mapIndexed { i, col ->
            val frac = if (ordered.size == 1) 0f else i.toFloat() / (ordered.size - 1).coerceAtLeast(1)
            (frac to col.copy(alpha = alpha))
        }
        drawRect(Brush.radialGradient(colorStops = stops.toTypedArray(), center = center, radius = radius))
    } else {
        val (start, end) = lineEnds(paint.angle, size)
        val stops = cols.mapIndexed { i, col ->
            val frac = if (cols.size == 1) 0f else i.toFloat() / (cols.size - 1).coerceAtLeast(1)
            (frac to col.copy(alpha = alpha))
        }
        drawRect(Brush.linearGradient(colorStops = stops.toTypedArray(), start = start, end = end))
    }
}

/** Representative single color of a paint (for dots, charts, legends). */
fun paintPrimary(paint: PaintSpec): Color =
    paint.colors.filter { it.isNotBlank() }.firstOrNull()?.let { parseHex(it) } ?: Color(0xFF6366F1)

// ---------------------------------------------------------------------------
// Auto text-contrast engine (ported from the luminance mixer of the original)
// ---------------------------------------------------------------------------

private fun relLuminance(color: Color): Float {
    fun ch(v: Float): Float {
        val x = v / 255f
        return if (x <= 0.03928f) x / 12.92f else Math.pow(((x + 0.055) / 1.055).toDouble(), 2.4).toFloat()
    }
    return 0.2126f * ch(color.red * 255f) + 0.7152f * ch(color.green * 255f) + 0.0722f * ch(color.blue * 255f)
}

private fun mix(a: Color, b: Color, t: Float): Color = Color(
    red = (a.red * t + b.red * (1 - t)).coerceIn(0f, 1f),
    green = (a.green * t + b.green * (1 - t)).coerceIn(0f, 1f),
    blue = (a.blue * t + b.blue * (1 - t)).coerceIn(0f, 1f),
    alpha = 1f
)

/**
 * Picks dark-on-light or light-on-dark text for a painted card, exactly like
 * the original: mix each stop with the theme background at the paint opacity,
 * average the luminance, threshold 0.42.
 */
fun paintPalette(paint: PaintSpec, themeBg: Color): CardPalette? {
    if (paint.isDefault) return null
    val cols = paint.colors.filter { it.isNotBlank() }.map { parseHex(it) }
    if (cols.isEmpty()) return null
    val n = paint.opacity.coerceIn(0.05f, 1f)
    val mixed = cols.map { mix(it, themeBg, n) }
    val avg = mixed.map { relLuminance(it) }.average().toFloat()
    return if (avg > 0.42f) {
        CardPalette(
            text = c("#14161B"),
            dim = Color(0xA814161B),
            ring = c("#1D4ED8")
        )
    } else {
        CardPalette(
            text = c("#F6F8FC"),
            dim = Color(0xADF6F8FC),
            ring = c("#38BDF8")
        )
    }
}

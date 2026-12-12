package com.silvaai.futuresteps

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.LayoutDirection
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.whiteboard.WB_GRID
import com.silvaai.futuresteps.ui.whiteboard.WbExport
import com.silvaai.futuresteps.ui.whiteboard.WbItem
import com.silvaai.futuresteps.ui.whiteboard.WbRender
import com.silvaai.futuresteps.ui.whiteboard.WhiteboardScreen
import com.silvaai.futuresteps.ui.whiteboard.newWbId
import com.silvaai.futuresteps.ui.whiteboard.textBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The fix round on top of v2.0.8 — the two regressions the user hit on a
 * real device, plus the invariants that keep them fixed:
 *
 *  1. THE COMMITTED TEXT MUST PAINT. The previous round rendered text with a
 *     StaticLayout whose width was Int.MAX_VALUE and ALIGN_NORMAL: an RTL
 *     (Arabic) paragraph is start-aligned, so every line was pushed to
 *     x ≈ 2·10⁹ — two billion pixels off the page. The wording measured
 *     fine (selectable, editable) yet never showed, on the board AND in the
 *     exports. The renderer now paints one drawText per source line at the
 *     item's own x, and these tests pin Arabic wordings — the case the old
 *     suites (Latin-only) missed.
 *  2. Z-ORDER IS THE LIST ORDER. A text is NOT forced above shapes / ink:
 *     whatever was added later covers the earlier item, both ways.
 *  3. THE EXPORT GRID IS UNIFORM. It is drawn inside the same transform as
 *     the content, over the FULL board rect: the cells keep the board scale
 *     (never stretched by the downscale), the phase follows the board origin
 *     (the same grid the screen shows) and every edge of the page stays
 *     inside a cell — no bare strip, no cut-off run of lines.
 *  4. THE TEXT BOUNDS END WHERE THE GLYPHS END — no phantom line below the
 *     wording inflating selection frames and export pages.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WbTextZOrderGridTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val AR = Strings.forLang("ar")
    private val INK = 0xFF111827L
    private val GREEN = 0xFF22C55EL

    private fun setContent(content: @Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(
                LocalT provides AR,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) { content() }
        }
        rule.waitForIdle()
    }

    private fun shot(): Bitmap {
        rule.waitForIdle()
        return runCatching { rule.onRoot().captureToImage().asAndroidBitmap() }.getOrElse {
            val view = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(
                view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888
            )
            rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
            bmp
        }
    }

    private fun count(bmp: Bitmap, r: Rect, pred: (Long) -> Boolean): Int {
        var n = 0
        val x0 = r.left.roundToInt().coerceIn(0, bmp.width - 1)
        val x1 = r.right.roundToInt().coerceIn(0, bmp.width - 1)
        val y0 = r.top.roundToInt().coerceIn(0, bmp.height - 1)
        val y1 = r.bottom.roundToInt().coerceIn(0, bmp.height - 1)
        for (y in y0..y1) for (x in x0..x1) {
            if (pred(bmp.getPixel(x, y).toLong() and 0xFFFFFFFFL)) n++
        }
        return n
    }

    private fun isDark(c: Long): Boolean =
        (c shr 16 and 255L) < 0x50L && (c shr 8 and 255L) < 0x50L && (c and 255L) < 0x50L

    private fun isGridLine(c: Long): Boolean {
        val r = c shr 16 and 255L; val g = c shr 8 and 255L; val b = c and 255L
        // the grid line is a faint, neutral darkening of the paper — no ink
        return r in 150L..252L && g in 150L..252L && b in 150L..252L &&
            abs(r - g) < 12L && abs(g - b) < 12L
    }

    /** the centre positions of vertical grid lines crossing one scan row. */
    private fun vLinePositions(bmp: Bitmap, row: Int): List<Float> {
        val xs = mutableListOf<Float>()
        var runStart = -1
        for (x in 0 until bmp.width) {
            val hit = isGridLine(bmp.getPixel(x, row).toLong() and 0xFFFFFFFFL)
            if (hit && runStart < 0) runStart = x
            if (!hit && runStart >= 0) { xs += (runStart + x - 1) / 2f; runStart = -1 }
        }
        if (runStart >= 0) xs += (runStart + bmp.width - 1) / 2f
        return xs
    }

    /** the centre positions of horizontal grid lines crossing one scan column. */
    private fun hLinePositions(bmp: Bitmap, col: Int): List<Float> {
        val ys = mutableListOf<Float>()
        var runStart = -1
        for (y in 0 until bmp.height) {
            val hit = isGridLine(bmp.getPixel(col, y).toLong() and 0xFFFFFFFFL)
            if (hit && runStart < 0) runStart = y
            if (!hit && runStart >= 0) { ys += (runStart + y - 1) / 2f; runStart = -1 }
        }
        if (runStart >= 0) ys += (runStart + bmp.height - 1) / 2f
        return ys
    }

    // ==================================================================
    // 1. the committed text PAINTS — the user's exact bug
    // ==================================================================

    @Test
    fun `arabic committed text paints on a plain canvas`() {
        val t = WbItem.Text(newWbId(), 60f, 220f, "مرحبا بالعالم", INK, 48f)
        val b = textBounds(t)
        val bmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFFFFFFF.toInt())
        WbRender.draw(Canvas(bmp), listOf(t))
        val inside = Rect(b.x, b.y, b.x + b.w, b.y + b.h)
        val n = count(bmp, inside, ::isDark)
        assertTrue("the Arabic wording paints inside its own bounds ($n px)", n > 40)
    }

    @Test
    fun `every line of a multiline arabic text paints at its own baseline`() {
        val t = WbItem.Text(newWbId(), 40f, 100f, "السطر الأول\nالسطر الثاني", INK, 40f)
        val b = textBounds(t)
        val bmp = Bitmap.createBitmap(400, 240, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFFFFFFF.toInt())
        WbRender.draw(Canvas(bmp), listOf(t))
        val half = (b.y + b.h / 2f)
        val top = count(bmp, Rect(b.x, b.y, b.x + b.w, half), ::isDark)
        val bottom = count(bmp, Rect(b.x, half, b.x + b.w, b.y + b.h), ::isDark)
        assertTrue("line 1 paints ($top px)", top > 20)
        assertTrue("line 2 paints below it ($bottom px)", bottom > 20)
    }

    @Test
    fun `the text bounds end where the glyphs end`() {
        // the box bottom lands at the last line's descent (baseline + ~0.25
        // × size) — the old layout math extended it a whole phantom line
        // below the wording, inflating frames and export pages
        val t = WbItem.Text(newWbId(), 60f, 120f, "hello world", INK, 48f)
        val b = textBounds(t)
        assertTrue(
            "the box bottom is the baseline + descent (${b.y + b.h} vs baseline ${t.y})",
            b.y + b.h < t.y + t.size * 0.5f
        )
        // and one line height BELOW the box there is no painted ink
        val bmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFFFFFFF.toInt())
        WbRender.draw(Canvas(bmp), listOf(t))
        val below = Rect(b.x, b.y + b.h + 2f, b.x + b.w, (b.y + b.h + t.size).coerceAtMost(399f))
        assertEquals("no ink a line below the wording's box", 0, count(bmp, below, ::isDark))
    }

    @Test
    fun `arabic text committed on the board stays visible`() {
        // the REAL flow: the text tool drops the live box, Arabic is typed,
        // a tap outside commits — the wording must still paint (the Static
        // Layout experiment painted RTL lines two billion px away)
        setContent { WhiteboardScreen(storagePath = "", onAction = {}) }
        rule.onNodeWithTag("wbToolText").performClick()
        rule.onNodeWithTag("wbLiveText").assertIsDisplayed()
        rule.onNodeWithTag("wbLiveText").performTextInput("مرحبا بالعالم")
        rule.onRoot().performTouchInput { click(Offset(60f, 700f)) }
        rule.onNodeWithTag("wbLiveText").assertDoesNotExist()
        val img = shot()
        // dark ink on the PAPER (below the top bar, above the bottom bar):
        // the committed wording is on the page
        val n = count(img, Rect(0f, 150f, img.width.toFloat(), (img.height - 250f).coerceAtMost(img.height.toFloat())), ::isDark)
        assertTrue("the committed Arabic wording is visible on the board ($n px)", n > 30)
    }

    @Test
    fun `committed text paints in the export too`() {
        val items = listOf(
            WbItem.Stroke(newWbId(), listOf(10f to 10f, 120f to 120f), INK, 6f),
            WbItem.Text(newWbId(), 100f, 500f, "نص عربي مثبت", INK, 60f)
        )
        val bytes = WbExport.toPngAll(items)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull("the PNG decodes back", decoded)
        // the text's own bounds, mapped into the page (margin 40 around the
        // content bounds)
        val cb = WbExport.contentBounds(items)!!
        val tb = textBounds(items[1] as WbItem.Text)
        val left = (tb.x - cb.x + WbExport.EXPORT_MARGIN_PX)
        val top = (tb.y - cb.y + WbExport.EXPORT_MARGIN_PX)
        val n = count(decoded, Rect(left, top, left + tb.w, top + tb.h), ::isDark)
        assertTrue("the wording is IN the exported page ($n px)", n > 40)
    }

    // ==================================================================
    // 2. z-order = the list order (never a text-forced layer)
    // ==================================================================

    private fun drawn(items: List<WbItem>): Bitmap {
        val bmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFFFFFFF.toInt())
        WbRender.draw(Canvas(bmp), items)
        return bmp
    }

    @Test
    fun `a shape added after the text covers it`() {
        val t = WbItem.Text(newWbId(), 60f, 220f, "مرحبا", INK, 48f)
        val r = WbItem.Shape(newWbId(), "rect", 40f, 160f, 300f, 120f, INK, 6f, fill = GREEN)
        val bmp = drawn(listOf(t, r))
        val tb = textBounds(t)
        assertEquals(
            "the wording is UNDER the later shape's fill",
            0, count(bmp, Rect(tb.x, tb.y, tb.x + tb.w, tb.y + tb.h), ::isDark)
        )
    }

    @Test
    fun `a text added after the shape sits on top of it`() {
        val r = WbItem.Shape(newWbId(), "rect", 40f, 160f, 300f, 120f, INK, 6f, fill = GREEN)
        val t = WbItem.Text(newWbId(), 60f, 220f, "مرحبا", INK, 48f)
        val bmp = drawn(listOf(r, t))
        val tb = textBounds(t)
        assertTrue(
            "the wording is OVER the earlier shape's fill",
            count(bmp, Rect(tb.x, tb.y, tb.x + tb.w, tb.y + tb.h), ::isDark) > 30
        )
    }

    @Test
    fun `freehand ink added after the text runs over it`() {
        val t = WbItem.Text(newWbId(), 80f, 150f, "مرحبا", INK, 48f)
        val tb = textBounds(t)
        // a horizontal blue stroke straight through the wording's middle
        val ink = WbItem.Stroke(newWbId(), listOf(60f to 130f, 300f to 130f), 0xFF2563EBL, 14f)
        val bmp = drawn(listOf(t, ink))
        // across the glyph row the later ink covers the wording: blue runs,
        // and no dark glyph pixels survive inside the stroke's own band
        var blueOnRow = 0
        for (x in tb.x.roundToInt()..(tb.x + tb.w).roundToInt()) {
            val p = bmp.getPixel(x.coerceIn(0, bmp.width - 1), 130).toLong() and 0xFFFFFFFFL
            val r = p shr 16 and 255L; val g = p shr 8 and 255L; val b = p and 255L
            if (b > 150L && r < 120L && g in 60L..150L) blueOnRow++
        }
        assertTrue("the later ink runs over the wording ($blueOnRow px)", blueOnRow > 50)
        assertEquals(
            "the wording is UNDER the later ink inside its band",
            0, count(bmp, Rect(tb.x, 126f, tb.x + tb.w, 134f), ::isDark)
        )
    }

    // ==================================================================
    // 3. the export grid: uniform, board-phased, fully covering
    // ==================================================================

    @Test
    fun `grid covers every edge of the export at the board scale`() {
        val items = listOf(
            WbItem.Stroke(newWbId(), listOf(10f to 10f, 200f to 200f), 0xFF2563EBL, 6f)
        )
        val bytes = WbExport.toPngAll(items, bg = 0xFFFFFFFF, grid = true)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val cb = WbExport.contentBounds(items)!!
        val x0 = cb.x - WbExport.EXPORT_MARGIN_PX
        val y0 = cb.y - WbExport.EXPORT_MARGIN_PX
        // expected phase: the board origin mapped into the page, mod the cell
        val phaseX = (((-x0) % WB_GRID) + WB_GRID) % WB_GRID
        val phaseY = (((-y0) % WB_GRID) + WB_GRID) % WB_GRID

        // scan mid-cell, clear of the horizontal / vertical lines themselves
        val row = (phaseY + WB_GRID / 2f).roundToInt().coerceIn(1, decoded.height - 2)
        val col = (phaseX + WB_GRID / 2f).roundToInt().coerceIn(1, decoded.width - 2)
        val xs = vLinePositions(decoded, row)
        val ys = hLinePositions(decoded, col)

        assertTrue("vertical lines exist ($xs)", xs.size >= 4)
        assertTrue("horizontal lines exist ($ys)", ys.size >= 4)
        assertTrue("the first vertical line sits within one cell of the left edge (${xs.first()})", xs.first() < WB_GRID)
        assertTrue(
            "the last vertical line sits within one cell of the right edge (${xs.last()} of ${decoded.width})",
            xs.last() > decoded.width - WB_GRID - 2f
        )
        assertTrue("the first horizontal line sits within one cell of the top edge (${ys.first()})", ys.first() < WB_GRID)
        assertTrue(
            "the last horizontal line sits within one cell of the bottom edge (${ys.last()} of ${decoded.height})",
            ys.last() > decoded.height - WB_GRID - 2f
        )
        for (i in 1 until xs.size) {
            assertEquals("uniform cell spacing ($xs)", WB_GRID, xs[i] - xs[i - 1], 2f)
        }
        // the phase follows the board origin — the same grid the screen shows
        assertEquals("the vertical phase follows the board origin", phaseX, xs.first(), 3f)
        assertEquals("the horizontal phase follows the board origin", phaseY, ys.first(), 3f)
    }

    @Test
    fun `grid scale follows the content downscale`() {
        // a huge drawing: the page is capped at 4096 — the grid must shrink
        // WITH the content (the old code drew the cells at the OUTPUT scale,
        // stretching the grid relative to the drawing)
        val items = listOf(
            WbItem.Stroke(newWbId(), listOf(-4000f to -3000f, 5000f to 4000f), 0xFF111827L, 30f)
        )
        val bytes = WbExport.toPngAll(items, bg = 0xFFFFFFFF, grid = true)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals("the page is capped", 4096, decoded.width)
        val cb = WbExport.contentBounds(items)!!
        val over = maxOf(
            (cb.w + WbExport.EXPORT_MARGIN_PX * 2f) / WbExport.EXPORT_MAX_PX,
            (cb.h + WbExport.EXPORT_MARGIN_PX * 2f) / WbExport.EXPORT_MAX_PX,
            1f
        )
        val expectedCell = WB_GRID / over
        // scan near the top edge, clear of the corner-to-corner ink
        val xs = vLinePositions(decoded, 40)
        assertTrue("many cells across the capped page (${xs.size})", xs.size > 150)
        val gaps = xs.zipWithNext { a, b -> b - a }
        val avg = gaps.sum() / gaps.size
        assertEquals("the cell shrinks with the content ($avg vs $expectedCell)", expectedCell, avg, 3f)
        assertTrue(
            "the grid reaches the right edge (${xs.last()} of ${decoded.width})",
            xs.last() > decoded.width - expectedCell * 1.5f
        )
    }

    @Test
    fun `an all-negative drawing measures its true bounds`() {
        // everything left of / above the origin: the union must still end at
        // the items' own right / bottom edge (Float.MIN_VALUE is the smallest
        // POSITIVE float — the old seed made the union stop at ≈ 0)
        val items = listOf(
            WbItem.Stroke(newWbId(), listOf(-500f to -400f, -100f to -300f), INK, 6f)
        )
        val b = WbExport.contentBounds(items)!!
        assertEquals(-506f, b.x, 0.01f)
        assertEquals(-406f, b.y, 0.01f)
        assertEquals("the right edge is the ink's own", -94f, b.x + b.w, 0.01f)
        assertEquals("the bottom edge is the ink's own", -294f, b.y + b.h, 0.01f)
    }
}

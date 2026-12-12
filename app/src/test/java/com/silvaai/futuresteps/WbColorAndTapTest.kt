package com.silvaai.futuresteps

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import com.silvaai.futuresteps.ui.paint.hsvToColor
import com.silvaai.futuresteps.ui.whiteboard.DragState
import com.silvaai.futuresteps.ui.whiteboard.SEL_GAP_PX
import com.silvaai.futuresteps.ui.whiteboard.SEL_HANDLE_PX
import com.silvaai.futuresteps.ui.whiteboard.WB_HANDLES
import com.silvaai.futuresteps.ui.whiteboard.WbExport
import com.silvaai.futuresteps.ui.whiteboard.WbInkPresets
import com.silvaai.futuresteps.ui.whiteboard.WbItem
import com.silvaai.futuresteps.ui.whiteboard.WbPagePresets
import com.silvaai.futuresteps.ui.whiteboard.WbRender
import com.silvaai.futuresteps.ui.whiteboard.WbShapeKinds
import com.silvaai.futuresteps.ui.whiteboard.WbStyle
import com.silvaai.futuresteps.ui.whiteboard.applyTextLook
import com.silvaai.futuresteps.ui.whiteboard.fractionFromHue
import com.silvaai.futuresteps.ui.whiteboard.fractionFromSv
import com.silvaai.futuresteps.ui.whiteboard.hitTest
import com.silvaai.futuresteps.ui.whiteboard.hitResizeHandle
import com.silvaai.futuresteps.ui.whiteboard.hitWholeItem
import com.silvaai.futuresteps.ui.whiteboard.hueFromFraction
import com.silvaai.futuresteps.ui.whiteboard.itemBounds
import com.silvaai.futuresteps.ui.whiteboard.moveItem
import com.silvaai.futuresteps.ui.whiteboard.newWbId
import com.silvaai.futuresteps.ui.whiteboard.resizeHandleCenter
import com.silvaai.futuresteps.ui.whiteboard.hitResizeHandle
import com.silvaai.futuresteps.ui.whiteboard.svFromFraction
import com.silvaai.futuresteps.ui.whiteboard.wbArgb
import com.silvaai.futuresteps.ui.whiteboard.wbFromHsv
import com.silvaai.futuresteps.ui.whiteboard.wbHex
import com.silvaai.futuresteps.ui.whiteboard.wbHsv
import com.silvaai.futuresteps.ui.whiteboard.wbLuminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v2.0.3 verification suite — the user's report ("I pick green, it marks blue;
 * the predefined colours do not show their true colour") traced to two bugs:
 *
 *  1. colours packed with the red / blue channels exchanged,
 *  2. indicators placed with layout-direction-aware offsets (mirrored in Arabic).
 *
 * These tests run the REAL production functions, and — in NATIVE graphics mode,
 * which paints real pixels — they read the actual pixels of the board and of a
 * PNG export to prove a green pen draws GREEN and a filled circle is FILLED.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WbColorAndTapTest {

    private val GREEN = 0xFF22C55EL
    private val BLUE = 0xFF2563EBL
    private val INK = 0xFF111111L

    private fun r(argb: Long) = ((argb shr 16) and 0xFF).toInt()
    private fun g(argb: Long) = ((argb shr 8) and 0xFF).toInt()
    private fun b(argb: Long) = (argb and 0xFF).toInt()

    // -----------------------------------------------------------------
    // 1. colours — physical channel order
    // -----------------------------------------------------------------

    @Test
    fun `board colours are packed as 0xAARRGGBB`() {
        assertEquals(0xFF00FF00L, wbArgb(0, 255, 0))      // pure green stays green
        assertEquals(0xFFFF0000L, wbArgb(255, 0, 0))      // pure red stays red
        assertEquals(0xFF0000FFL, wbArgb(0, 0, 255))      // pure blue stays blue
        assertEquals("cyan = green + blue, never red", 0xFF00FFFFL, wbArgb(0, 255, 255))
        assertEquals(0x80FF0000L, wbArgb(255, 0, 0, 128)) // alpha leads
    }

    @Test
    fun `hsv to board colour keeps green green and blue blue`() {
        assertEquals(0xFF00FF00L, wbFromHsv(120f, 1f, 1f))
        assertEquals(0xFFFF0000L, wbFromHsv(0f, 1f, 1f))
        assertEquals(0xFF0000FFL, wbFromHsv(240f, 1f, 1f))

        // a mixed preset survives a full HSV round trip (each channel ±1)
        val (h, s, v) = wbHsv(BLUE)
        val back = wbFromHsv(h, s, v)
        assertEquals(r(BLUE).toFloat(), r(back).toFloat(), 1f)
        assertEquals(g(BLUE).toFloat(), g(back).toFloat(), 1f)
        assertEquals(b(BLUE).toFloat(), b(back).toFloat(), 1f)

        val (h2, s2, v2) = wbHsv(GREEN)
        assertEquals("green hue", 120f, h2, 30f)
        assertTrue("#22C55E is a slightly soft green, but clearly saturated", s2 in 0.8f..0.86f)
        assertEquals("its brightest channel is 197/255", 197f / 255f, v2, 0.01f)
    }

    @Test
    fun `card picker helper keeps green green and blue blue`() {
        val green = hsvToColor(120f, 1f, 1f)
        assertTrue("green has no red", green.red < 0.01f)
        assertTrue("green is green", green.green > 0.99f)
        assertTrue("green has no blue", green.blue < 0.01f)
        val blue = hsvToColor(240f, 1f, 1f)
        assertTrue(blue.red < 0.01f && blue.green < 0.01f && blue.blue > 0.99f)
    }

    @Test
    fun `hex shows the real channels left to right`() {
        assertEquals("#22C55E", wbHex(GREEN))
        assertEquals("#2563EB", wbHex(BLUE))
        assertEquals("#FFFFFF", wbHex(0xFFFFFFFFL))
    }

    // -----------------------------------------------------------------
    // 2. the panel geometry is PHYSICAL (x = 0 is the left edge, always)
    // -----------------------------------------------------------------

    @Test
    fun `hue strip places green on the left third and blue on the right third`() {
        assertEquals(0f, hueFromFraction(0f), 0.01f)                 // red — left edge
        assertEquals(120f, hueFromFraction(1f / 3f), 0.01f)          // green — 33 %
        assertEquals(240f, hueFromFraction(2f / 3f), 0.01f)          // blue — 67 %
        assertEquals(359.99f, hueFromFraction(1f), 0.01f)            // right edge stops before red again
        // and the indicator goes back to the same physical spot
        assertEquals(1f / 3f, fractionFromHue(120f), 0.0001f)
        assertEquals(2f / 3f, fractionFromHue(240f), 0.0001f)
        assertEquals(0f, fractionFromHue(0f), 0.0001f)
    }

    @Test
    fun `spectrum square reads white top-left, pure hue top-right, black bottom-left`() {
        assertEquals(0f to 1f, svFromFraction(0f, 0f))     // no saturation, full brightness
        assertEquals(1f to 1f, svFromFraction(1f, 0f))     // fully saturated at the right edge
        assertEquals(0f to 0f, svFromFraction(0f, 1f))     // black at the bottom
        assertEquals(1f to 0f, fractionFromSv(1f, 1f))     // the pure hue sits at the top-right corner
        assertEquals(0f to 1f, fractionFromSv(0f, 0f))     // black sits at the bottom-left corner
        assertEquals(0f to 0f, fractionFromSv(0f, 1f))     // white sits at the top-left corner
    }

    @Test
    fun `presets hold their true colours`() {
        assertEquals(10, WbInkPresets.size)
        assertEquals(GREEN, WbInkPresets[5])
        assertEquals(BLUE, WbInkPresets[6])
        val (hg, _, _) = wbHsv(WbInkPresets[5])
        val (hb, _, _) = wbHsv(WbInkPresets[6])
        val (hr, _, _) = wbHsv(WbInkPresets[2])
        assertTrue("preset 5 is a green (hue ≈ 142°)", hg in 130f..155f)
        assertTrue("preset 6 is a blue (hue ≈ 221°)", hb in 205f..235f)
        assertTrue("preset 2 is a red", hr < 10f || hr > 350f)
        assertTrue("every ink is opaque", WbInkPresets.all { (it shr 24) == 0xFFL })
        assertEquals("paper starts white", 0xFFFFFFFFL, WbPagePresets.first())
        assertTrue("every paper is opaque", WbPagePresets.all { (it shr 24) == 0xFFL })
        assertTrue("white is lighter than ink", wbLuminance(0xFFFFFFFFL) > wbLuminance(INK))
    }

    // -----------------------------------------------------------------
    // 3. real pixels: green ink is GREEN, closed shapes FILL
    // -----------------------------------------------------------------

    @Test
    fun `a green pen stroke is painted green`() {
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFFFFFFF.toInt())
        val stroke = WbItem.Stroke(newWbId(), listOf(20f to 100f, 180f to 100f), GREEN, 8f)
        WbRender.draw(Canvas(bmp), listOf(stroke))
        assertEquals(GREEN.toInt(), bmp.getPixel(100, 100))
        assertEquals("the paper around the stroke is untouched", 0xFFFFFFFF.toInt(), bmp.getPixel(100, 130))
    }

    @Test
    fun `fill paints the interior of every closed shape with the true colour`() {
        // every point below is INSIDE a closed region and clear of every stroked line
        val interiors = mapOf(
            "rect" to (0.5f to 0.5f), "circle" to (0.5f to 0.5f), "triangle" to (0.5f to 0.6f),
            "parallelogram" to (0.5f to 0.5f), "car" to (0.5f to 0.6f), "house" to (0.5f to 0.7f),
            "laptop" to (0.5f to 0.36f), "bulb" to (0.5f to 0.36f), "chip" to (0.5f to 0.5f),
            "terminal" to (0.5f to 0.85f), "ai" to (0.5f to 0.4f),
            "neural" to (0.115f to 0.5f),      // inside the first-layer node, beside the links
            "wifi" to (0.5f to 0.82f),
            "cloud" to (0.5f to 0.6f),
            // "network" has no pixel-wide clean spot at this size (its four diagonal
            // links run through the hub): its fill is covered by the contact-sheet test
            "person" to (0.5f to 0.22f), "arrow" to (0.9f to 0.5f)
        )
        interiors.forEach { (kind, pt) ->
            val bmp = filled(kind, GREEN)
            val px = bmp.getPixel((40f + 120f * pt.first).toInt(), (40f + 120f * pt.second).toInt())
            assertEquals("$kind interior must take the fill", GREEN.toInt(), px)
        }
    }

    @Test
    fun `open shapes take no fill and outline-only shapes stay hollow`() {
        // pure lines: a fill colour must not paint anything between them
        listOf("line" to (0.5f to 0.2f), "code" to (0.5f to 0.5f), "braces" to (0.5f to 0.5f)).forEach { (kind, pt) ->
            val bmp = filled(kind, GREEN)
            val px = bmp.getPixel((40f + 120f * pt.first).toInt(), (40f + 120f * pt.second).toInt())
            assertEquals("$kind has no interior to fill", 0xFFFFFFFF.toInt(), px)
        }
        // fill = 0 → the default: a circle is a ring, its centre keeps the paper
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFFFFFFF.toInt())
        WbRender.draw(
            Canvas(bmp),
            listOf(WbItem.Shape(newWbId(), "circle", 40f, 40f, 120f, 120f, INK, 4f))
        )
        assertEquals(0xFFFFFFFF.toInt(), bmp.getPixel(100, 100))
    }

    @Test
    fun `the outline sits on top of the fill`() {
        val bmp = filled("circle", GREEN)
        // the leftmost point of the ring: the 4px stroke is centred on the edge
        assertEquals(INK.toInt(), bmp.getPixel(40, 100))
    }

    @Test
    fun `png export keeps the fill and the true colour`() {
        val shape = WbItem.Shape(newWbId(), "circle", 40f, 40f, 120f, 120f, INK, 4f, fill = GREEN)
        val bytes = WbExport.toPng(listOf(shape), 200, 200, 0xFFFFFFFFL, false)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertTrue("the PNG decodes back", decoded != null && decoded.width == 200 && decoded.height == 200)
        assertEquals(GREEN.toInt(), decoded.getPixel(100, 100))
        assertEquals(INK.toInt(), decoded.getPixel(40, 100))
        assertEquals(0xFFFFFFFF.toInt(), decoded.getPixel(5, 5))
    }

    private fun filled(kind: String, fill: Long): Bitmap {
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFFFFFFF.toInt())
        WbRender.draw(
            Canvas(bmp),
            listOf(WbItem.Shape(newWbId(), kind, 40f, 40f, 120f, 120f, INK, 4f, fill = fill))
        )
        return bmp
    }

    /**
     * Every shape of the catalogue points the right way. Each expectation is a
     * point of the shape box (fractions) that must hold OUTLINE ink, FILL, or
     * bare paper — the roof apex on TOP of the house, the arrow tip at the right
     * end, the Wi-Fi arcs ABOVE the dot … (a shape drawn upside-down fails).
     */
    @Test
    fun `every catalogue shape is oriented the right way`() {
        data class Case(val kind: String, val ink: List<Pair<Float, Float>>, val fill: List<Pair<Float, Float>>, val paper: List<Pair<Float, Float>>)

        val cases = listOf(
            Case("rect", ink = listOf(0f to 0f, 1f to 1f), fill = listOf(0.5f to 0.5f), paper = emptyList()),
            Case("circle", ink = listOf(0.5f to 0f, 0.5f to 1f), fill = listOf(0.5f to 0.5f), paper = emptyList()),
            Case("triangle", ink = listOf(0.5f to 0f, 0f to 1f, 1f to 1f), fill = listOf(0.5f to 0.6f), paper = listOf(0.1f to 0.3f)),
            Case("parallelogram", ink = listOf(0.25f to 0f, 0.75f to 1f, 0f to 1f), fill = listOf(0.5f to 0.5f), paper = listOf(0.05f to 0.05f)),
            Case("line", ink = listOf(0f to 0.5f, 1f to 0.5f), fill = emptyList(), paper = listOf(0.5f to 0.2f, 0.5f to 0.8f)),
            Case("arrow", ink = listOf(0f to 0.5f, 1f to 0.5f, 0.78f to 0.25f), fill = listOf(0.9f to 0.5f), paper = listOf(0.5f to 0.15f, 0.5f to 0.85f)),
            Case("car", ink = listOf(0.05f to 0.7f, 0.6f to 0.3f, 0.8f to 0.3f, 0.97f to 0.45f), fill = listOf(0.5f to 0.6f), paper = listOf(0.5f to 0.1f, 0.5f to 0.9f)),
            Case("person", ink = listOf(0.5f to 0.6f, 0.28f to 1f, 0.72f to 1f), fill = listOf(0.5f to 0.22f), paper = listOf(0.5f to 0.95f, 0.15f to 0.05f)),
            Case("house", ink = listOf(0.5f to 0f, 0f to 0.5f, 1f to 0.5f, 0.12f to 1f, 0.88f to 1f), fill = listOf(0.5f to 0.25f, 0.5f to 0.7f), paper = listOf(0.05f to 0.9f)),
            Case("laptop", ink = listOf(0.5f to 0f, 0.5f to 0.72f, 0f to 1f, 1f to 1f), fill = listOf(0.5f to 0.36f, 0.5f to 0.9f), paper = listOf(0.08f to 0.4f)),
            Case("bulb", ink = listOf(0.5f to 0.88f, 0.4f to 0.75f, 0.5f to 0.04f), fill = listOf(0.5f to 0.36f), paper = listOf(0.2f to 0.9f)),
            Case("chip", ink = listOf(0.3f to 0f, 0.3f to 1f, 0.705f to 0f, 0.5f to 0.22f), fill = listOf(0.5f to 0.5f), paper = listOf(0.5f to 0.1f, 0.05f to 0.5f)),
            Case("code", ink = listOf(0.12f to 0.5f, 0.38f to 0.2f, 0.88f to 0.5f, 0.62f to 0.8f), fill = emptyList(), paper = listOf(0.5f to 0.5f)),
            Case("braces", ink = listOf(0.08f to 0.5f, 0.42f to 0f, 0.92f to 0.5f, 0.58f to 1f), fill = emptyList(), paper = listOf(0.5f to 0.5f)),
            Case("terminal", ink = listOf(0f to 0.5f, 1f to 0.5f, 0.2f to 0.39f, 0.48f to 0.64f), fill = listOf(0.5f to 0.85f, 0.8f to 0.3f), paper = emptyList()),
            Case("ai", ink = listOf(0.5f to 0f, 0.5f to 0.8f, 0.9f to 0.4f), fill = listOf(0.5f to 0.4f, 0.86f to 0.86f, 0.12f to 0.86f), paper = listOf(0.15f to 0.15f)),
            Case("wifi", ink = listOf(0.5f to 0.62f, 0.5f to 0.46f, 0.5f to 0.3f), fill = listOf(0.5f to 0.82f), paper = listOf(0.6f to 0.82f, 0.5f to 0.7f, 0.5f to 0.1f)),
            Case("cloud", ink = listOf(0.5f to 0.78f, 0.5f to 0.2f), fill = listOf(0.5f to 0.6f), paper = listOf(0.5f to 0.95f))
        )

        cases.forEach { c ->
            val bmp = filled(c.kind, GREEN)
            c.ink.forEach { assertTrue("${c.kind}: outline expected at $it", inkNear(bmp, it)) }
            c.fill.forEach { assertEquals("${c.kind}: fill expected at $it", GREEN.toInt(), sample(bmp, it)) }
            c.paper.forEach { assertEquals("${c.kind}: bare paper expected at $it", 0xFFFFFFFF.toInt(), sample(bmp, it)) }
        }
    }

    /** the pixel holding the point (fractions of the 40..160 box) */
    private fun sample(bmp: Bitmap, pt: Pair<Float, Float>): Int =
        bmp.getPixel((40f + 120f * pt.first).toInt(), (40f + 120f * pt.second).toInt())

    /** true when a fully dark (outline) pixel lies within 3 px of the point */
    private fun inkNear(bmp: Bitmap, pt: Pair<Float, Float>): Boolean {
        val cx = (40f + 120f * pt.first).toInt()
        val cy = (40f + 120f * pt.second).toInt()
        for (y in cy - 3..cy + 3) for (x in cx - 3..cx + 3) {
            if (x < 0 || y < 0 || x >= bmp.width || y >= bmp.height) continue
            val p = bmp.getPixel(x, y)
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            if (r <= 0x40 && g <= 0x40 && b <= 0x40) return true
        }
        return false
    }

    @Test
    fun `a long straight stroke can be grabbed in its middle and a dot on its own`() {
        val ink = WbItem.Stroke(newWbId(), listOf(0f to 0f, 600f to 0f), INK, 6f)
        assertEquals("middle of the segment", ink.id, hitTest(listOf(ink), 300f, 2f)?.id)
        assertEquals("near an end", ink.id, hitTest(listOf(ink), 598f, 4f)?.id)
        assertNull("well below the line", hitTest(listOf(ink), 300f, 60f))
        val dot = WbItem.Stroke(newWbId(), listOf(50f to 50f), INK, 6f)
        assertEquals("a tap-dot is grabbable", dot.id, hitTest(listOf(dot), 55f, 48f)?.id)
    }

    @Test
    fun `the whole catalogue renders with outline and fill into one image`() {
        // a contact sheet of every catalogue shape (v2.0.4: 23), drawn with the
        // production renderer — saved next to the test report (build/wb-preview)
        val cols = 5
        val cellW = 130
        val cellH = 120
        val rows = (WbShapeKinds.size + cols - 1) / cols
        val bmp = Bitmap.createBitmap(cellW * cols, cellH * rows, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFFFFFFF.toInt())
        val items = WbShapeKinds.mapIndexed { i, kind ->
            WbItem.Shape(
                newWbId(), kind.id,
                x = (i % cols) * cellW + 15f, y = (i / cols) * cellH + 8f, w = 100f, h = 84f,
                color = BLUE, width = 3f, fill = GREEN
            )
        }
        WbRender.draw(Canvas(bmp), items)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK.toInt(); textSize = 13f }
        WbShapeKinds.forEachIndexed { i, kind ->
            Canvas(bmp).drawText(kind.id, (i % cols) * cellW + 8f, (i / cols) * cellH + cellH - 6f, label)
        }
        // every tile must hold both the fill and the outline colour somewhere
        items.forEachIndexed { i, shape ->
            var fillPx = 0
            var inkPx = 0
            val x0 = (i % cols) * cellW
            val y0 = (i / cols) * cellH
            for (y in y0 until y0 + cellH) for (x in x0 until x0 + cellW) {
                val p = bmp.getPixel(x, y)
                if (p == GREEN.toInt()) fillPx++
                if (p == BLUE.toInt()) inkPx++
            }
            // v2.0.4: "waves" joins the OPEN shapes (curves, no enclosed area)
            if (shape.kind !in listOf("line", "code", "braces", "waves")) {
                assertTrue("${shape.kind} shows its fill", fillPx > 20)
            }
            assertTrue("${shape.kind} shows its outline", inkPx > 40)
        }
        val out = java.io.File("build/wb-preview/catalogue.png")
        out.parentFile?.mkdirs()
        java.io.FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 1000)
    }

    // -----------------------------------------------------------------
    // 4. tap-to-grab: whole items are grabbed, freehand ink never blocks them
    // -----------------------------------------------------------------

    @Test
    fun `tap grab ignores freehand ink laid over a text`() {
        // v2.0.8: the box is the REAL measured wording ("ab" at 40 px ≈ 40..45
        // wide on Robolectric's default font) — the hit test uses it directly
        val text = WbItem.Text(newWbId(), 100f, 200f, "ab", INK, 40f)
        val tb = itemBounds(text)
        val ink = WbItem.Stroke(newWbId(), listOf(100f to 180f, 400f to 180f), INK, 6f)
        val items = listOf(text, ink)                                    // the ink lies ON TOP
        assertEquals("the text is grabbed through the ink", text.id, hitWholeItem(items, 105f, 190f)?.id)
        assertNull("ink alone is not grabbable", hitWholeItem(items, 300f, 180f))
        assertEquals("the select tool still finds the ink", ink.id, hitTest(items, 300f, 180f)?.id)
        assertNull("empty paper", hitWholeItem(items, 300f, 300f))
    }

    @Test
    fun `the eight resize handles are hit exactly where they are drawn at every zoom`() {
        val shape = WbItem.Shape(newWbId(), "rect", 100f, 100f, 150f, 100f, INK, 4f)
        val b = itemBounds(shape)
        listOf(1f, 2f, 4f).forEach { scale ->
            WB_HANDLES.forEach { hd ->
                val c = resizeHandleCenter(b, hd.id)
                assertEquals("scale $scale handle ${hd.id}: sits on its box fraction",
                    b.x + hd.fx * b.w, c.x, 0.001f)
                assertEquals(b.y + hd.fy * b.h, c.y, 0.001f)
                assertEquals("scale $scale handle ${hd.id}: its centre is a hit",
                    hd.id, hitResizeHandle(b, c, scale, 8f))
                assertEquals(
                    "scale $scale handle ${hd.id}: just inside the touch disc",
                    hd.id, hitResizeHandle(b, Offset(c.x - (SEL_HANDLE_PX + 4f) / scale, c.y), scale, 8f)
                )
            }
            // ...and nothing answers past the touch disc
            val se = resizeHandleCenter(b, "se")
            assertNull(
                "scale $scale: past the disc",
                hitResizeHandle(b, Offset(se.x + (SEL_HANDLE_PX + 8f + 4f) / scale, se.y), scale, 8f)
            )
        }
    }

    // -----------------------------------------------------------------
    // 5. edits keep what must not change
    // -----------------------------------------------------------------

    @Test
    fun `editing a text look never moves it`() {
        val text = WbItem.Text(newWbId(), 130f, 240f, "old", INK, 40f)
        val edited = applyTextLook(text, "new wording", GREEN, 64f, true, true, true)
        assertEquals(130f, edited.x, 0.001f)
        assertEquals(240f, edited.y, 0.001f)
        assertEquals("new wording", edited.text)
        assertEquals(GREEN, edited.color)
        assertEquals(64f, edited.size, 0.001f)
        assertTrue(edited.bold && edited.italic && edited.underline)
    }

    @Test
    fun `stroke move shifts every point and resize scales the ink around its box`() {
        val stroke = WbItem.Stroke(newWbId(), listOf(10f to 10f, 50f to 30f, 90f to 10f), INK, 6f)
        val b = itemBounds(stroke)
        val moved = moveItem(stroke, DragState(stroke.id, "move", Offset(0f, 0f), b), Offset(5f, -3f)) as WbItem.Stroke
        assertEquals(listOf(15f to 7f, 55f to 27f, 95f to 7f), moved.points)
        assertEquals(6f, moved.width, 0.001f)

        assertEquals("box width = extent + one stroke width", 92f, b.w, 0.001f)
        // +40 px on the east handle → the box grows by 40 → factor (92 + 40) / 92
        val resized = moveItem(stroke, DragState(stroke.id, "resize:e", Offset(0f, 0f), b), Offset(40f, 0f)) as WbItem.Stroke
        val f = (b.w + 40f) / b.w
        assertEquals((b.x + (10f - b.x) * f), resized.points[0].first, 0.01f)
        assertEquals((b.x + (90f - b.x) * f), resized.points[2].first, 0.01f)
        assertEquals(6f * f, resized.width, 0.01f)
    }

    @Test
    fun `the style draft is isolated and Save copies every value including the fill`() {
        val style = WbStyle()
        val draft = style.duplicate()
        draft.shapeFill = GREEN
        draft.shapeColor = BLUE
        draft.textBold = true
        draft.textUnderline = true
        draft.penWidth = 20f
        assertFalse("the draft never leaks into the live style", style.textBold)
        assertEquals(0L, style.shapeFill)
        assertEquals(0xFF2563EBL, style.shapeColor)

        style.copyFrom(draft)
        assertEquals(GREEN, style.shapeFill)
        assertEquals(BLUE, style.shapeColor)
        assertTrue(style.textBold && style.textUnderline)
        assertEquals(20f, style.penWidth, 0.001f)
    }
}

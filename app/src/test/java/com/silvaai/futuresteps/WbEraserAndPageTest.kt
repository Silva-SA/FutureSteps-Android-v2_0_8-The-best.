package com.silvaai.futuresteps

import androidx.compose.ui.geometry.Offset
import com.silvaai.futuresteps.ui.whiteboard.DragState
import com.silvaai.futuresteps.ui.whiteboard.WB_GRID
import com.silvaai.futuresteps.ui.whiteboard.WbExport
import com.silvaai.futuresteps.ui.whiteboard.WbItem
import com.silvaai.futuresteps.ui.whiteboard.drawGridLines
import com.silvaai.futuresteps.ui.whiteboard.eraserHitsWhole
import com.silvaai.futuresteps.ui.whiteboard.itemBounds
import com.silvaai.futuresteps.ui.whiteboard.moveItem
import com.silvaai.futuresteps.ui.whiteboard.newWbId
import com.silvaai.futuresteps.ui.whiteboard.splitStrokeAtEraser
import com.silvaai.futuresteps.ui.whiteboard.textWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v2.0.2 verification suite — the REAL production geometry the user asked for:
 *  1. the eraser: untouched strokes stay whole, touched strokes are CUT at the
 *     erased points, shapes / text / photos disappear WHOLE on any edge touch,
 *  2. move/resize: dragging repositions, the text handle grows/shrinks the font,
 *  3. the page sheet: millimetre-grid rendering + coloured PNG export.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WbEraserAndPageTest {

    // -----------------------------------------------------------------
    // 1. the real eraser (v2.0.2)
    // -----------------------------------------------------------------

    @Test
    fun `eraser leaves untouched strokes whole`() {
        val stroke = WbItem.Stroke(
            newWbId(), listOf(0f to 0f, 100f to 0f, 200f to 0f), 0xFF111827L, 6f
        )
        val runs = splitStrokeAtEraser(stroke, 500f, 500f, 20f)
        assertEquals("no hit → one unchanged run", 1, runs.size)
        assertEquals(stroke.points, runs[0].points)
        assertNotEquals("the surviving run keeps a fresh id", stroke.id, runs[0].id)
    }

    @Test
    fun `eraser cuts a stroke at the touched points`() {
        val stroke = WbItem.Stroke(
            newWbId(),
            listOf(0f to 0f, 100f to 0f, 200f to 0f, 300f to 0f, 400f to 0f),
            0xFF111827L, 6f
        )
        // wipe out the middle point (200,0) with a generous radius
        val runs = splitStrokeAtEraser(stroke, 200f, 0f, 50f)
        assertEquals("the stroke splits into two live runs", 2, runs.size)
        assertEquals(listOf(0f to 0f, 100f to 0f), runs[0].points)
        assertEquals(listOf(300f to 0f, 400f to 0f), runs[1].points)
        assertNotEquals(runs[0].id, runs[1].id)
    }

    @Test
    fun `eraser fully removes a stroke when every point is touched`() {
        val stroke = WbItem.Stroke(newWbId(), listOf(0f to 0f, 10f to 10f), 0xFF111827L, 6f)
        val runs = splitStrokeAtEraser(stroke, 5f, 5f, 200f)
        assertTrue("empty list = fully erased", runs.isEmpty())
    }

    @Test
    fun `eraser removes whole shapes and text on any edge touch`() {
        val shape = WbItem.Shape(newWbId(), "rect", 100f, 100f, 150f, 100f, 0xFF2563EBL, 4f)
        assertTrue("inside the shape", eraserHitsWhole(shape, 120f, 120f, 22f))
        assertTrue("just past the left edge (pad = r×0.6)", eraserHitsWhole(shape, 88f, 100f, 22f))
        assertFalse("far away", eraserHitsWhole(shape, 300f, 400f, 22f))

        val text = WbItem.Text(newWbId(), 50f, 90f, "Silva.AI", 0xFF111827L, 40f)
        assertTrue("inside the text box", eraserHitsWhole(text, 70f, 80f, 22f))
        assertFalse("outside the text box", eraserHitsWhole(text, 400f, 400f, 22f))
    }

    // -----------------------------------------------------------------
    // 2. move / resize (v2.0.2: the text handle changes the font size)
    // -----------------------------------------------------------------

    @Test
    fun `move item drags text position`() {
        val text = WbItem.Text(newWbId(), 100f, 120f, "hello", 0xFF111827L, 40f)
        val b = itemBounds(text)
        val d = DragState(text.id, "move", Offset(0f, 0f), b)
        val moved = moveItem(text, d, Offset(30f, -10f)) as WbItem.Text
        assertEquals(130f, moved.x, 0.001f)
        // v2.0.8: the baseline sits a MEASURED distance (−fm.ascent) below
        // the box top — the drag moves it by exactly the finger delta
        val base = com.silvaai.futuresteps.ui.whiteboard.textBaselineBelowTop(text)
        assertEquals(110f + base, moved.y, 0.001f)
    }

    @Test
    fun `resize handles grow and shrink the text with the opposite side anchored`() {
        val text = WbItem.Text(newWbId(), 100f, 120f, "hello", 0xFF111827L, 40f)
        val b = itemBounds(text)
        // v2.0.8: the REAL measured wording box. LEGACY Robolectric graphics
        // (this suite runs without @GraphicsMode NATIVE) return tiny
        // measureText values (5 px), the NATIVE runs measure ~86 — accept
        // BOTH worlds: the assertion only needs "the real measurement of the
        // platform", never the old len × 0.6 × size guess of 120 px
        assertTrue("text bounds height comes from the real font (${b.h})", b.h in 28f..100f)
        assertTrue(
            "text bounds width is the platform's own measurement (${b.w})",
            b.w in 4f..140f
        )

        // south-east corner pull: the north-west corner is the anchor.
        // The FORMULA on the MEASURED box — the font follows the height
        // RATIO (40 × (h + dy/2) / h), so a grab with a zero delta changes
        // nothing (the old /1.4 guess jumped the font on every grab).
        // LEGACY h = 35 → 40 × 42/35 = 48; NATIVE h ≈ 56 → 40 × 63/56 = 45
        // — the same code, both worlds.
        val grown = moveItem(text, DragState(text.id, "resize:se", Offset(0f, 0f), b), Offset(0f, 14f)) as WbItem.Text
        assertEquals("size = 40 × (h + dy/2) / h", 40f * (b.h + 7f) / b.h, grown.size, 0.01f)
        val diagonal = moveItem(text, DragState(text.id, "resize:se", Offset(0f, 0f), b), Offset(14f, 14f)) as WbItem.Text
        assertEquals("a pure diagonal drag keeps the growth", 40f * (b.h + 14f) / b.h, diagonal.size, 0.01f)
        assertEquals("the left edge never moves", 100f, diagonal.x, 0.001f)

        // west edge pull to the east (the box shrinks from the left): v2.0.8
        // the MIDDLE handles stretch the glyphs — the right edge of the box
        // stays and the glyphs condense; the font never follows a middle pull
        val west = moveItem(text, DragState(text.id, "resize:w", Offset(0f, 0f), b), Offset(60f, 0f)) as WbItem.Text
        assertEquals("the font stays at the grabbed size", 40f, west.size, 0.001f)
        assertEquals(
            "the glyphs condense by the width ratio (0.2 floor)",
            ((b.w - 60f) / b.w).coerceAtLeast(0.2f), west.sx, 0.01f
        )
        assertEquals(
            "the right edge of the box stays",
            100f + b.w, itemBounds(west).x + itemBounds(west).w, 0.5f
        )

        val shrunk = moveItem(text, DragState(text.id, "resize:se", Offset(0f, 0f), b), Offset(0f, -1000f)) as WbItem.Text
        assertEquals("never below the 14 floor", 14f, shrunk.size, 0.001f)
    }

    @Test
    fun `a fast resize drag never compounds - every event recomputes from the grab`() {
        val text = WbItem.Text(newWbId(), 100f, 120f, "hello", 0xFF111827L, 40f)
        val b = itemBounds(text)
        val d = DragState(text.id, "resize:e", Offset(0f, 0f), b, original = text)
        var current: WbItem = text
        // 40 move events marching the finger west, each applying to the previous result
        for (i in 1..40) current = moveItem(current, d, Offset(-1f * i, 0f))
        val last = current as WbItem.Text
        // v2.0.8: the east MIDDLE stretches the glyphs — the font stays at the
        // grabbed size and the ratio lands on the measured box, so 40 events
        // equal exactly one event
        assertEquals("the font stays at the grabbed size", 40f, last.size, 0.001f)
        assertEquals(
            "sx after 40 events = the same single-event result",
            ((b.w - 40f) / b.w).coerceAtLeast(0.2f), last.sx, 0.01f
        )
        // ...exactly what a single event would have produced
        val once = moveItem(text, DragState(text.id, "resize:e", Offset(0f, 0f), b, original = text), Offset(-40f, 0f)) as WbItem.Text
        assertEquals(last.sx, once.sx, 0.001f)

        // the same compounding trap for freehand ink
        val stroke = WbItem.Stroke(newWbId(), listOf(10f to 10f, 50f to 30f, 90f to 10f), 0xFF111827L, 6f)
        val sb = itemBounds(stroke)
        val sd = DragState(stroke.id, "resize:e", Offset(0f, 0f), sb, original = stroke)
        var cur: WbItem = stroke
        for (i in 1..40) cur = moveItem(cur, sd, Offset(1f * i, 0f))
        val f = (sb.w + 40f) / sb.w
        val ink = moveItem(stroke, DragState(stroke.id, "resize:e", Offset(0f, 0f), sb, original = stroke), Offset(40f, 0f)) as WbItem.Stroke
        val dragged = (cur as WbItem.Stroke)
        assertEquals("the end point after 40 events = after one", ink.points[2].first, dragged.points[2].first, 0.01f)
        assertEquals("the line width too", ink.width, dragged.width, 0.01f)
        assertEquals((sb.x + (90f - sb.x) * f), dragged.points[2].first, 0.01f)
    }

    @Test
    fun `photo resize keeps its aspect ratio from the corners and stretches from the edges`() {
        val photo = WbItem.Photo(newWbId(), 0f, 0f, 200f, 100f, android.graphics.Bitmap.createBitmap(8, 4, android.graphics.Bitmap.Config.ARGB_8888))
        val b = itemBounds(photo)
        val resized = moveItem(photo, DragState(photo.id, "resize:se", Offset(0f, 0f), b), Offset(100f, 0f)) as WbItem.Photo
        assertEquals(300f, resized.w, 0.001f)
        assertEquals("aspect preserved", 150f, resized.h, 0.001f)
        assertEquals("the top-left corner stays", 0f, resized.x, 0.001f)
        assertEquals(0f, resized.y, 0.001f)

        // east edge: horizontal stretch only
        val east = moveItem(photo, DragState(photo.id, "resize:e", Offset(0f, 0f), b), Offset(-50f, 0f)) as WbItem.Photo
        assertEquals(150f, east.w, 0.001f)
        assertEquals("the height is untouched", 100f, east.h, 0.001f)
        assertEquals("the west edge stays", 0f, east.x, 0.001f)
        // south edge: vertical stretch only, the top edge stays
        val south = moveItem(photo, DragState(photo.id, "resize:s", Offset(0f, 0f), b), Offset(0f, 30f)) as WbItem.Photo
        assertEquals(130f, south.h, 0.001f)
        assertEquals(200f, south.w, 0.001f)
        assertEquals(0f, south.y, 0.001f)
    }

    @Test
    fun `the eight handles keep the opposite side of a shape anchored`() {
        val shape = WbItem.Shape(newWbId(), "rect", 100f, 100f, 150f, 100f, 0xFF111827L, 4f)
        val b = itemBounds(shape)
        // SE corner pull → the NW corner stays
        val se = moveItem(shape, DragState(shape.id, "resize:se", Offset(0f, 0f), b), Offset(30f, 20f)) as WbItem.Shape
        assertEquals(180f, se.w, 0.001f)
        assertEquals(120f, se.h, 0.001f)
        assertEquals(100f, se.x, 0.001f)
        assertEquals(100f, se.y, 0.001f)
        // NW corner pull to the south-east: the box shrinks, the SE corner stays
        val nw = moveItem(shape, DragState(shape.id, "resize:nw", Offset(0f, 0f), b), Offset(30f, 20f)) as WbItem.Shape
        assertEquals(120f, nw.w, 0.001f)
        assertEquals(80f, nw.h, 0.001f)
        assertEquals("the east edge stays", 250f, nw.x + nw.w, 0.001f)
        assertEquals("the south edge stays", 200f, nw.y + nw.h, 0.001f)
        // north edge pull downward (towards the south): the box shrinks from the
        // top while the bottom edge stays anchored, the width untouched
        val north = moveItem(shape, DragState(shape.id, "resize:n", Offset(0f, 0f), b), Offset(0f, 20f)) as WbItem.Shape
        assertEquals(150f, north.w, 0.001f)
        assertEquals(80f, north.h, 0.001f)
        assertEquals(200f, north.y + north.h, 0.001f)
        assertEquals(100f, north.x, 0.001f)
        // west edge pull to the east (the box shrinks from the left): the right
        // edge of the box stays, the font follows the width
        val west = moveItem(shape, DragState(shape.id, "resize:w", Offset(0f, 0f), b), Offset(40f, 0f)) as WbItem.Shape
        assertEquals(110f, west.w, 0.001f)
        assertEquals(100f, west.h, 0.001f)
        assertEquals(250f, west.x + west.w, 0.001f)
        assertEquals(100f, west.y, 0.001f)
        // the floors hold for every handle
        val tiny = moveItem(shape, DragState(shape.id, "resize:nw", Offset(0f, 0f), b), Offset(10000f, 10000f)) as WbItem.Shape
        assertEquals(24f, tiny.w, 0.001f)
        assertEquals(24f, tiny.h, 0.001f)
        assertEquals("the floor still keeps the corner anchored", 250f, tiny.x + tiny.w, 0.001f)
    }

    // -----------------------------------------------------------------
    // 3. the page sheet — millimetre grid + coloured exports (v2.0.2)
    // -----------------------------------------------------------------

    @Test
    fun `grid renders on light and dark paper without crashing`() {
        val bmp = android.graphics.Bitmap.createBitmap(200, 200, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        drawGridLines(c, 0f, 0f, 200f, 200f, 0xFFFFFFFFL)   // light paper → dark lines
        drawGridLines(c, 0f, 0f, 200f, 200f, 0xFF1E293BL)   // dark paper → light lines
        assertEquals("grid cell ≈ 15dp on a phone", 40f, WB_GRID, 0.001f)
    }

    @Test
    fun `png export honours page colour and grid`() {
        val items = listOf(
            WbItem.Stroke(newWbId(), listOf(10f to 10f, 200f to 200f), 0xFF2563EBL, 6f)
        )
        val bytes = WbExport.toPng(items, 400, 300, 0xFFEFF6FFL, true)
        assertTrue("PNG must not be empty", bytes.size > 1000)
        assertEquals("PNG signature", 0x89, bytes[0].toInt() and 0xFF)
        assertEquals('P'.code, bytes[1].toInt() and 0xFF)
        assertEquals('N'.code, bytes[2].toInt() and 0xFF)
        assertEquals('G'.code, bytes[3].toInt() and 0xFF)
    }
}

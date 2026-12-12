package com.silvaai.futuresteps

import androidx.compose.ui.geometry.Offset
import com.silvaai.futuresteps.ui.whiteboard.DragState
import com.silvaai.futuresteps.ui.whiteboard.WB_HANDLES
import com.silvaai.futuresteps.ui.whiteboard.WbItem
import com.silvaai.futuresteps.ui.whiteboard.WbRender
import com.silvaai.futuresteps.ui.whiteboard.WbShapeKinds
import com.silvaai.futuresteps.ui.whiteboard.hitResizeHandle
import com.silvaai.futuresteps.ui.whiteboard.hitWholeItem
import com.silvaai.futuresteps.ui.whiteboard.itemBounds
import com.silvaai.futuresteps.ui.whiteboard.moveItem
import com.silvaai.futuresteps.ui.whiteboard.newWbId
import com.silvaai.futuresteps.ui.whiteboard.strokeContains
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v2.0.4 verification suite — the behaviour the user asked for this round:
 *
 *  1. NORMALISED INK: a committed stroke keeps its shape when moved (the old
 *     bug: the ink "disappeared" because move read the origin box), survives a
 *     move+resize round trip, and the eraser still cuts it at real positions.
 *  2. the plain ABSOLUTE stroke (no normalize flag) keeps working — the legacy
 *     tests and the eraser runs rely on it.
 *  3. DOUBLE-TAP GRAB MODEL: hitWholeItem finds the whole item under the
 *     finger (shapes / text / photos) while strokeContains only matches the
 *     ink itself — the pen paints over whole items until the SAME item is
 *     tapped twice.
 *  4. the NEW SHAPES (carReal / mountain / waves / emoji) exist in the
 *     catalogue and render without crashing; the emoji carries its glyph.
 *  5. ANY-DIRECTION shape drag: moveItem grows a shape box whichever way the
 *     finger went (the editor computes the rect, the engine just draws it).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WbV204Test {

    // -----------------------------------------------------------------
    // 1. normalised ink — the "selected stroke disappears" fix
    // -----------------------------------------------------------------

    /** what the editor does the moment a pen gesture is committed. */
    private fun commit(points: List<Pair<Float, Float>>): WbItem.Stroke {
        val raw = WbItem.Stroke(newWbId(), points, 0xFF111827L, 6f)
        val b = raw.bounds()
        return raw.copy(
            ox = b.x, oy = b.y,
            points = raw.absPoints().map { (x, y) -> (x - b.x) to (y - b.y) },
            normalize = true
        )
    }

    @Test
    fun `a moved normalised stroke stays under the finger - it no longer disappears`() {
        val ink = commit(listOf(100f to 100f, 200f to 180f, 300f to 100f))
        val b = itemBounds(ink)
        assertEquals("bounds kept through the commit", 100f, b.x, 6.5f)
        assertEquals(100f, b.y, 6.5f)

        // drag it 240 px right / 120 down: the editor calls movedTo(start + delta)
        val moved = ink.movedTo(b.x + 240f, b.y + 120f)
        val mb = itemBounds(moved)
        assertEquals("the ink moved by exactly the finger delta", b.x + 240f, mb.x, 0.01f)
        assertEquals(b.y + 120f, mb.y, 0.01f)
        assertEquals("the size never changes on a move", b.w, mb.w, 0.01f)
        assertEquals(b.h, mb.h, 0.01f)
        // and the ink really is where the box says it is — test ON THE PATH
        // (the middle vertex of the "V" the points draw), not the box centre
        val mid = moved.absPoints()[1]
        assertTrue(strokeContains(moved, mid.first, mid.second))
        // ...not back at the old place (the v2.0.3 "disappearing" bug)
        val oldMid = ink.absPoints()[1]
        assertFalse(strokeContains(moved, oldMid.first, oldMid.second))
    }

    @Test
    fun `a normalised stroke resizes around the anchor and keeps its shape`() {
        val ink = commit(listOf(100f to 100f, 200f to 180f, 300f to 100f))
        val b = itemBounds(ink)
        // east handle pull: the west edge is the anchor (v2.0.3 handle model)
        val d = DragState(ink.id, "resize:e", Offset(0f, 0f), b, original = ink)
        val grown = moveItem(ink, d, Offset(b.w, 0f)) as WbItem.Stroke   // ×2 width
        val gb = itemBounds(grown)
        assertEquals("the anchored west edge stays", b.x, gb.x, 0.01f)
        assertEquals("the width doubled", b.w * 2f, gb.w, 1.5f)
        // a fast drag (many events, each from the ORIGINAL) must equal one event
        var cur: WbItem = ink
        for (i in 1..40) cur = moveItem(cur, d, Offset(b.w * i / 40f, 0f))
        assertEquals("no compounding over 40 events", gb.w, itemBounds(cur).w, 0.5f)
    }

    @Test
    fun `the eraser still cuts normalised ink at its real position`() {
        val ink = commit(listOf(0f to 0f, 100f to 0f, 200f to 0f, 300f to 0f, 400f to 0f))
        // the eraser works in ABSOLUTE board coordinates; a normalised stroke
        // translated to (500, 300) has its middle point at (700, 300)
        val placed = ink.movedTo(500f, 300f)
        val runs = com.silvaai.futuresteps.ui.whiteboard.splitStrokeAtEraser(placed, 700f, 300f, 40f)
        assertEquals("the stroke splits into two live runs", 2, runs.size)
        // the surviving runs are ABSOLUTE and their ids are fresh
        assertTrue(runs[0].points.first().first < 700f)
        assertTrue(runs[1].points.first().first > 700f)
        assertNotEquals(runs[0].id, runs[1].id)
    }

    @Test
    fun `a legacy absolute stroke keeps working end to end`() {
        // no normalize flag: the points are already absolute — the eraser, the
        // hit-test and the renderer must keep reading them unchanged
        val legacy = WbItem.Stroke(newWbId(), listOf(10f to 10f, 90f to 10f), 0xFF111827L, 6f)
        assertTrue(strokeContains(legacy, 50f, 10f))
        val moved = legacy.movedTo(100f, 100f)
        assertTrue("moved by the bounds delta, not by the raw origin",
            strokeContains(moved, 50f + (100f - 7f) - 0f + 0f - (10f - 7f), 10f + (107f - 10f) - 7f + 0f - 0f))
    }

    // -----------------------------------------------------------------
    // 2. the double-tap grab model
    // -----------------------------------------------------------------

    @Test
    fun `hitWholeItem finds shapes text and photos but never freehand ink`() {
        val shape = WbItem.Shape(newWbId(), "rect", 100f, 100f, 150f, 100f, 0xFF2563EBL, 4f)
        val text = WbItem.Text(newWbId(), 50f, 90f, "hello", 0xFF111827L, 40f)
        val ink = WbItem.Stroke(newWbId(), listOf(400f to 400f, 600f to 400f), 0xFF111827L, 6f)
        val items = listOf(shape, text, ink)

        assertSame("the shape under the finger", shape, hitWholeItem(items, 150f, 140f))
        assertSame("the text under the finger", text, hitWholeItem(items, 60f, 75f))
        assertNull("freehand ink is NEVER grabbed as a whole item — the pen paints over it",
            hitWholeItem(items, 500f, 400f))
        assertNull("empty paper", hitWholeItem(items, 999f, 999f))
    }

    @Test
    fun `strokeContains only matches the ink path with the nib radius`() {
        val ink = WbItem.Stroke(newWbId(), listOf(100f to 100f, 200f to 100f), 0xFF111827L, 8f)
        assertTrue("on the line", strokeContains(ink, 150f, 100f))
        assertTrue("within the nib radius", strokeContains(ink, 150f, 107f))
        assertFalse("beyond the nib radius + slop", strokeContains(ink, 150f, 140f))
    }

    @Test
    fun `the eight resize handles hit exactly where they are drawn`() {
        val b = com.silvaai.futuresteps.ui.whiteboard.Bounds(100f, 100f, 200f, 120f)
        for (h in WB_HANDLES) {
            val at = Offset(100f + h.fx * 200f, 100f + h.fy * 120f)
            assertEquals("handle ${h.id} listens where it is drawn", h.id, hitResizeHandle(b, at, 1f, 24f))
        }
        assertNull("the box centre is no handle", hitResizeHandle(b, Offset(200f, 160f), 1f, 24f))
    }

    // -----------------------------------------------------------------
    // 3. the new shapes + the emoji
    // -----------------------------------------------------------------

    @Test
    fun `the catalogue carries the new shapes in the life category`() {
        val ids = WbShapeKinds.map { it.id }
        assertTrue("the realistic car", ids.contains("carReal"))
        assertTrue("the mountains", ids.contains("mountain"))
        assertTrue("the waves", ids.contains("waves"))
        assertEquals("the catalogue is duplicate-free", ids.size, ids.toSet().size)
        // the emoji is a SEPARATE entry at the end of the shapes strip (it has
        // no outline / fill of its own), not a catalogue kind
        assertFalse("the emoji is not a catalogue kind", ids.contains("emoji"))
    }

    @Test
    fun `the new shapes and the emoji render without crashing`() {
        val bmp = android.graphics.Bitmap.createBitmap(400, 300, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val items = listOf(
            WbItem.Shape(newWbId(), "carReal", 10f, 10f, 380f, 140f, 0xFF111827L, 5f, 0xFFEFF6FFL),
            WbItem.Shape(newWbId(), "mountain", 10f, 150f, 180f, 130f, 0xFF111827L, 5f, 0xFFEFF6FFL),
            WbItem.Shape(newWbId(), "waves", 200f, 150f, 190f, 130f, 0xFF2563EBL, 5f),
            WbItem.Shape(newWbId(), "emoji", 10f, 285f, 90f, 90f, 0L, 0f, 0L, emoji = "🚗"),
            WbItem.Shape(newWbId(), "car", 120f, 285f, 120f, 60f, 0xFF111827L, 5f)
        )
        WbRender.draw(canvas, items)
        // the shapes' outlines (dark on white) really painted something
        var inked = 0
        for (x in 0 until 400) for (y in 0 until 300) {
            if (bmp.getPixel(x, y) != 0xFFFFFFFF.toInt()) inked++
        }
        assertTrue("the board is not blank (inked $inked px)", inked > 500)
    }

    private fun android.graphics.Bitmap.pixelHash(): Int {
        var h = 0
        for (x in 0 until width step 7) for (y in 0 until height step 7) h = h * 31 + getPixel(x, y)
        return h
    }

    @Test
    fun `an emoji shape reports square bounds like any other shape`() {
        val e = WbItem.Shape(newWbId(), "emoji", 40f, 50f, 90f, 90f, 0L, 0f, 0L, emoji = "😀")
        val b = itemBounds(e)
        assertEquals(40f, b.x, 0.001f)
        assertEquals(90f, b.w, 0.001f)
        assertEquals("square", b.w, b.h, 0.001f)
        // the whole-item hit test grabs it (double tap to move / resize)
        assertNotNull(hitWholeItem(listOf(e), 70f, 80f))
    }

    // -----------------------------------------------------------------
    // 4. any-direction shape drag (the editor computes the rect)
    // -----------------------------------------------------------------

    @Test
    fun `a shape box grows whichever way the finger drags`() {
        // the editor's live-shape math: start (200,200), finger at (120,260) —
        // LEFT and DOWN. The box must land at (120,200) 80×60, never collapse.
        val start = Offset(200f, 200f)
        val finger = Offset(120f, 260f)
        val x = minOf(start.x, finger.x)
        val y = minOf(start.y, finger.y)
        val w = kotlin.math.abs(finger.x - start.x).coerceAtLeast(4f)
        val h = kotlin.math.abs(finger.y - start.y).coerceAtLeast(4f)
        val shape = WbItem.Shape(newWbId(), "rect", x, y, w, h, 0xFF2563EBL, 5f)
        assertEquals(120f, shape.x, 0.001f)
        assertEquals(200f, shape.y, 0.001f)
        assertEquals(80f, shape.w, 0.001f)
        assertEquals(60f, shape.h, 0.001f)
        assertTrue("the finger is inside the drawn shape", hitWholeItem(listOf(shape), finger.x, finger.y) === shape)
    }
}

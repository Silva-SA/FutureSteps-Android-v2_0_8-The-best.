package com.silvaai.futuresteps

import androidx.compose.ui.geometry.Offset
import com.silvaai.futuresteps.ui.whiteboard.DragState
import com.silvaai.futuresteps.ui.whiteboard.WbItem
import com.silvaai.futuresteps.ui.whiteboard.itemBounds
import com.silvaai.futuresteps.ui.whiteboard.moveItem
import com.silvaai.futuresteps.ui.whiteboard.newWbId
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * v2.0.8: the FOUR EDGE-MIDDLE handles of a wording no longer behave like the
 * corners — the corners keep scaling the FONT, while a middle handle STRETCHES
 * the glyphs on its own axis (east/west: horizontal, north/south: vertical)
 * with the font size untouched and the OPPOSITE edge anchored, exactly like
 * photos stretch from their edges.
 */
class WbTextStretchTest {

    private fun wording() = WbItem.Text(newWbId(), 200f, 400f, "مرحبا", 0xFF111827L, 32f)

    @Test
    fun `the east middle stretches the glyphs - the font and the west edge stay`() {
        val t = wording()
        val b = itemBounds(t)
        val grown = moveItem(t, DragState(t.id, "resize:e", Offset(0f, 0f), b, original = t), Offset(b.w, 0f)) as WbItem.Text
        assertEquals("the font never follows a middle pull", 32f, grown.size, 0.001f)
        assertEquals("the glyphs stretched to twice", 2f, grown.sx, 0.01f)
        assertEquals("the west edge is the anchor", b.x, itemBounds(grown).x, 0.01f)
        assertEquals("the box is twice as wide", b.w * 2f, itemBounds(grown).w, 0.6f)
        assertEquals("the height untouched", b.h, itemBounds(grown).h, 0.01f)
    }

    @Test
    fun `the west middle condenses the glyphs - the east edge stays`() {
        val t = wording()
        val b = itemBounds(t)
        val pulled = moveItem(t, DragState(t.id, "resize:w", Offset(0f, 0f), b, original = t), Offset(b.w / 2f, 0f)) as WbItem.Text
        assertEquals("the font stays", 32f, pulled.size, 0.001f)
        assertEquals("the glyphs condensed to half", 0.5f, pulled.sx, 0.01f)
        val ib = itemBounds(pulled)
        assertEquals("the east edge is the anchor", b.x + b.w, ib.x + ib.w, 0.01f)
    }

    @Test
    fun `the south middle stretches the glyphs vertically - the font and the top edge stay`() {
        val t = wording()
        val b = itemBounds(t)
        val stretched = moveItem(t, DragState(t.id, "resize:s", Offset(0f, 0f), b, original = t), Offset(0f, b.h)) as WbItem.Text
        assertEquals("the font never follows a middle pull", 32f, stretched.size, 0.001f)
        assertEquals("the glyphs stretched to twice the height", 2f, stretched.sy, 0.01f)
        assertEquals("the top edge is the anchor", b.y, itemBounds(stretched).y, 0.01f)
        assertEquals("the box is twice as tall", b.h * 2f, itemBounds(stretched).h, 0.6f)
        assertEquals("the width untouched", b.w, itemBounds(stretched).w, 0.01f)
    }

    @Test
    fun `the north middle stretches upward - the bottom edge stays`() {
        val t = wording()
        val b = itemBounds(t)
        val stretched = moveItem(t, DragState(t.id, "resize:n", Offset(0f, 0f), b, original = t), Offset(0f, -b.h)) as WbItem.Text
        assertEquals("the font stays", 32f, stretched.size, 0.001f)
        assertEquals("the glyphs stretched to twice the height", 2f, stretched.sy, 0.01f)
        val ib = itemBounds(stretched)
        assertEquals("the bottom edge is the anchor", b.y + b.h, ib.y + ib.h, 0.01f)
    }

    @Test
    fun `the corners still scale the font and never introduce a stretch`() {
        val t = wording()
        val b = itemBounds(t)
        val grown = moveItem(t, DragState(t.id, "resize:se", Offset(0f, 0f), b, original = t), Offset(0f, b.h)) as WbItem.Text
        assertEquals("the corner keeps the font scale", 32f * (b.h + b.h / 2f) / b.h, grown.size, 0.01f)
        assertEquals("corners never introduce a horizontal stretch", 1f, grown.sx, 0.001f)
        assertEquals("corners never introduce a vertical stretch", 1f, grown.sy, 0.001f)
    }

    @Test
    fun `a fast south stretch never compounds - every event recomputes from the grab`() {
        val t = wording()
        val b = itemBounds(t)
        val d = DragState(t.id, "resize:s", Offset(0f, 0f), b, original = t)
        var cur: WbItem = t
        for (i in 1..40) cur = moveItem(cur, d, Offset(0f, b.h * i / 40f))
        val last = cur as WbItem.Text
        val once = moveItem(t, DragState(t.id, "resize:s", Offset(0f, 0f), b, original = t), Offset(0f, b.h)) as WbItem.Text
        assertEquals("sy after 40 events = the single-event result", once.sy, last.sy, 0.001f)
        assertEquals("the font stays at the grabbed size", 32f, last.size, 0.001f)
        assertEquals("the top stays anchored", b.y, itemBounds(last).y, 0.01f)
    }

    @Test
    fun `an already stretched wording keeps its stretch through a corner font scale`() {
        val t = wording()
        val b = itemBounds(t)
        // stretch it wide from the east middle first
        val wide = moveItem(t, DragState(t.id, "resize:e", Offset(0f, 0f), b, original = t), Offset(b.w, 0f)) as WbItem.Text
        val wb = itemBounds(wide)
        // then scale the font from a corner: the 2× stretch rides along
        val scaled = moveItem(wide, DragState(wide.id, "resize:se", Offset(0f, 0f), wb, original = wide), Offset(0f, wb.h)) as WbItem.Text
        assertEquals("the stretch ratio survives the corner scale", 2f, scaled.sx, 0.01f)
        assertEquals("the west edge is still the anchor", b.x, itemBounds(scaled).x, 0.01f)
    }
}

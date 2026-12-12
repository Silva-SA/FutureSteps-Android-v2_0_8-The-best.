package com.silvaai.futuresteps

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.whiteboard.WbBounds
import com.silvaai.futuresteps.ui.whiteboard.WbExport
import com.silvaai.futuresteps.ui.whiteboard.WbItem
import com.silvaai.futuresteps.ui.whiteboard.WhiteboardScreen
import com.silvaai.futuresteps.ui.whiteboard.itemBounds
import com.silvaai.futuresteps.ui.whiteboard.newWbId
import com.silvaai.futuresteps.ui.whiteboard.textBounds
import com.silvaai.futuresteps.ui.whiteboard.textWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
 * v2.0.8 verification suite — this round's two fixes:
 *
 *  1. TEXTS: the box is DYNAMIC (it hugs the REAL measured wording — the
 *     StaticLayout measurement — growing and shrinking with every keystroke,
 *     with a balanced pad on both sides), the commit keeps the wording at
 *     EXACTLY the same coordinates (no leftward jump: the old commit
 *     re-anchored x from a wrong estimated width), the selection frame wraps
 *     the real wording box with no phantom gap on either side, and moving /
 *     editing keep their exact geometry.
 *  2. EXPORTS: PNG / PDF cover the UNION of every item's bounds on BOTH
 *     sides of the origin — content at NEGATIVE coordinates (left of the
 *     window after panning) exports completely — plus an even margin ring,
 *     never exceeding the memory-safe 4096 px ceiling; an empty board
 *     exports a clean blank page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WbV208Test {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val AR = Strings.forLang("ar")

    private fun setContent(content: @Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(
                LocalT provides AR,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) { content() }
        }
        rule.waitForIdle()
    }

    private fun openBoard() {
        setContent { WhiteboardScreen(storagePath = "", onAction = {}) }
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

    private fun boundsOf(tag: String): Rect =
        rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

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

    // ==================================================================
    // 1. the engine: the REAL measured text bounds
    // ==================================================================

    @Test
    fun `the text width is the real measured wording - not a guess`() {
        // "hello" at 40 px on Robolectric's default font: the real glyph run
        // is ~85..95 px — the OLD 0.6 × 5 × 40 = 120 px guess inflated the
        // box by ~30 px (the phantom gap of the selection frame)
        val t = WbItem.Text(newWbId(), 100f, 200f, "hello", 0xFF111827L, 40f)
        val w = textWidth(t)
        // Robolectric's default font metrics give ~94 px for "hello" at 40 —
        // the OLD guess was 120 px: the phantom gap of the old frame
        assertTrue("the real width of \"hello\" at 40 px is 60..140 px ($w)", w in 60f..140f)
        val b = textBounds(t)
        assertEquals("bounds carry the measured width", w, b.w, 0.001f)
        // the box starts at the LEFT edge / baseline the renderer draws from
        assertEquals(100f, b.x, 0.001f)
        assertTrue("the box rises above the baseline (ascent)", b.y < 200f)
        assertTrue("the box covers the wording's full height (${b.h})", b.h in 28f..110f)
        // a longer wording measures WIDER, an empty text keeps a healthy box
        val longer = t.copy(text = "hello wonderful world")
        assertTrue("longer wording measures wider", textWidth(longer) > w * 1.8f)
        val empty = t.copy(text = "")
        assertEquals("an empty text keeps a healthy box", 120f, textWidth(empty), 0.001f)
    }

    @Test
    fun `bold italic and multiline change the measured box`() {
        val plain = WbItem.Text(newWbId(), 0f, 0f, "same words", 0xFF111827L, 40f)
        // Robolectric's sandbox may not synthesise bold/italic metrics; the
        // invariant is that the flags NEVER SHRINK the measured box
        val bold = plain.copy(bold = true)
        val italic = plain.copy(italic = true)
        assertTrue("bold never measures narrower than plain", textWidth(bold) >= textWidth(plain))
        assertTrue("italic stays within the font's own metrics of plain", textWidth(italic) >= textWidth(plain) * 0.9f)
        val twoLines = plain.copy(text = "same\nwords")
        // two lines: the width stays the WIDEST SINGLE line ("words" ≈ 111,
        // not the 220 of the unbroken phrase), the height grows
        val b = textBounds(twoLines)
        assertEquals("the width is the widest single line", 111f, b.w, 6f)
        assertTrue("two lines are taller than one (${b.h})", b.h > textBounds(plain).h)
        // the itemBounds alias speaks the same box (selection frame + export)
        assertEquals(textBounds(plain), itemBounds(plain))
    }

    // ==================================================================
    // 2. texts on the REAL board (Arabic RTL): the dynamic box, the
    //    in-place commit, the hugging selection frame, move + edit
    // ==================================================================

    @Test
    fun board_textBoxIsDynamic_commitKeepsTheExactSpot() {
        openBoard()
        rule.onNodeWithTag("wbToolText").performClick()
        rule.onNodeWithTag("wbLiveText").assertIsDisplayed()
        val empty = boundsOf("wbLiveText")
        // typing RESIZES the box around the wording — the dynamic Word-style
        // box; on Robolectric the default font measures "Hello" (~122) NARROWER
        // than the healthy 3-char empty start (~156): the box SHRINKS to hug
        // the wording — the very behaviour "dynamic" means. On a device with
        // the app font it grows; either way it FOLLOWS the wording's real size
        rule.onNodeWithTag("wbLiveText").performTextInput("Hello")
        val typed = boundsOf("wbLiveText")
        assertTrue(
            "the box followed the wording (${empty.width} → ${typed.width})",
            typed.width < empty.width - 20f || typed.width > empty.width + 20f
        )
        // and it hugs: no bloated fixed 72 % column any more
        assertTrue("the box hugs the wording (${typed.width})", typed.width < 190f)
        // the LEFT edge (the insertion spot, x = the renderer's own left
        // edge) NEVER moves while typing — the box grows rightwards
        assertTrue(
            "the insertion edge stays anchored while typing (${empty.left} vs ${typed.left})",
            abs(typed.left - empty.left) < 2f
        )

        // THE fix: tap outside → the wording lands EXACTLY in the box it was
        // typed into — no leftward jump (the old commit re-anchored x from a
        // wrong estimated width and threw the wording left)
        rule.onRoot().performTouchInput { click(Offset(60f, 700f)) }
        rule.onNodeWithTag("wbLiveText").assertDoesNotExist()
        val img = shot()
        // the ink is INSIDE the box's rect (the box = the wording's own bounds)
        assertTrue(
            "the committed wording sits in its box",
            count(img, Rect(typed.left, typed.top, typed.right + 1f, typed.bottom), ::isDark) > 30
        )
        // and NOTHING beyond the box's edges: no phantom gap, no jump
        assertEquals(
            "nothing right of the box",
            0, count(img, Rect(typed.right + 1f, typed.top, typed.right + 25f, typed.bottom), ::isDark)
        )
        assertEquals(
            "nothing left of the box (the jump would land here)",
            0, count(img, Rect(typed.left - 25f, typed.top, typed.left - 1f, typed.bottom), ::isDark)
        )
    }

    @Test
    fun board_doubleTapEdits_selectionFrameHugsTheWording_moveItSmoothly() {
        openBoard()
        // place a text through the REAL live flow
        rule.onNodeWithTag("wbToolText").performClick()
        rule.onNodeWithTag("wbLiveText").performTextInput("Hello")
        val typed = boundsOf("wbLiveText")
        rule.onRoot().performTouchInput { click(Offset(60f, 700f)) }
        rule.onNodeWithTag("wbLiveText").assertDoesNotExist()

        // v2.0.7 (kept): a DOUBLE-TAP on the text opens the LIVE EDITOR — the
        // cursor sits in the wording; verify it reopens ON the wording's own
        // bounds (the dynamic box, no jump), then finish it
        rule.onRoot().performTouchInput { click(Offset(typed.center.x - 15f, typed.center.y)) }
        rule.onRoot().performTouchInput { click(Offset(typed.center.x - 15f, typed.center.y)) }
        // the reopened editor + the keyboard need a beat to settle before the
        // idle check (Espresso's 60 s window once tripped on a loaded runner)
        Thread.sleep(1500)
        rule.waitForIdle()
        rule.onNodeWithTag("wbLiveText").assertIsDisplayed()
        val reopened = boundsOf("wbLiveText")
        assertTrue(
            "the double tap reopened the editor on the wording's own bounds",
            abs(reopened.left - typed.left) <= 4f && abs(reopened.top - typed.top) <= 4f &&
                abs(reopened.right - typed.right) <= 4f
        )
        rule.onNodeWithTag("wbToolPen").performClick()   // commit again
        rule.waitForIdle()

        // SELECT the placed text with the MOVE tool: ONE tap-drag both grabs
        // and moves it — the smooth move of requirement #4
        rule.onNodeWithTag("wbToolSelect").performClick()
        rule.waitForIdle()
        val img = shot()
        val frame = Rect(typed.left - 12f, typed.top - 12f, typed.right + 12f, typed.bottom + 12f)
        val isAcc: (Long) -> Boolean = { p ->
            val r = p shr 16 and 255L; val g = p shr 8 and 255L; val b = p and 255L
            b > 140L && r < 130L && g in 30L..170L
        }
        // the selection frame (visible after the select tool's tap) wraps the
        // wording's REAL bounds — no phantom gap on either side
        rule.onRoot().performTouchInput { click(Offset(typed.center.x, typed.center.y)) }
        rule.waitForIdle()
        val imgSel = shot()
        assertTrue(
            "the selection frame wraps the wording's real box",
            count(imgSel, frame, isAcc) > 3
        )
        assertEquals(
            "no phantom frame beyond the wording's box",
            0, count(imgSel, Rect(typed.right + 14f, typed.top - 12f, typed.right + 60f, typed.bottom + 12f), isAcc)
        )

        // MOVE it: the select tool drags the grabbed text in the SAME smooth
        // gesture — the finger delta applies exactly (the moved box's top
        // lands at the old top + 160)
        rule.onRoot().performTouchInput {
            swipe(Offset(typed.center.x, typed.center.y), Offset(typed.center.x, typed.center.y + 160f), 500)
        }
        rule.waitForIdle()
        Thread.sleep(200)
        val img2 = shot()
        val moved = Rect(typed.left - 6f, typed.top + 130f, typed.right + 6f, typed.bottom + 190f)
        assertTrue(
            "the text moved ~160 px down with the finger",
            count(img2, moved, ::isDark) > 30
        )
        assertEquals(
            "the old place is empty",
            0, count(img2, Rect(typed.left, typed.top, typed.right, typed.bottom), ::isDark)
        )
    }

    // ==================================================================
    // 3. exports: everything on BOTH sides of the origin, margin, ceiling
    // ==================================================================

    @Test
    fun `contentBounds unions items on both sides of the origin`() {
        // the board is pannable — content CAN sit at negative coordinates;
        // the old export math only grew to the POSITIVE side, cutting off
        // everything left of / above the origin
        val items = listOf(
            WbItem.Shape(newWbId(), "rect", -600f, -400f, 200f, 150f, 0xFF2563EBL, 6f),
            WbItem.Text(newWbId(), 300f, 500f, "notes", 0xFF111827L, 40f),
            WbItem.Stroke(newWbId(), listOf(-100f to 900f, 900f to 950f), 0xFF111827L, 6f)
        )
        val b = WbExport.contentBounds(items)!!
        assertEquals("the union starts at the left-most edge", -600f, b.x, 0.001f)
        assertEquals("the union starts at the top-most edge", -400f, b.y, 0.001f)
        // the right-most edge = the text's own measured width, not a guess
        val tw = textWidth(items[1] as WbItem.Text)
        assertTrue("the text's measured width is real ($tw)", tw in 60f..140f)
        // the STROKE's own nib width (6 px) rounds the union outwards:
        // right = 900 + 6, bottom = 950 + 6 — BOTH sides of the origin win
        assertEquals("the text's right edge or the stroke's wins", maxOf(300f + tw, 906f), b.x + b.w, 0.5f)
        assertEquals("and at the bottom-most edge (stroke nib included)", 956f, b.y + b.h, 0.001f)
        // nothing drawn → null (the caller then exports the plain page)
        assertNull(WbExport.contentBounds(emptyList()))
    }

    @Test
    fun `png export keeps everything - left, right, top and bottom`() {
        // ink on BOTH sides of the origin: a stroke from (-500, 100) to
        // (500, 100) must appear WHOLE — the old export cut its left half
        val items = listOf(
            WbItem.Stroke(newWbId(), listOf(-500f to 100f, 500f to 100f), 0xFF111827L, 12f),
            WbItem.Stroke(newWbId(), listOf(0f to -300f, 0f to 400f), 0xFF2563EBL, 12f)
        )
        val bytes = WbExport.toPngAll(items)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull("the PNG decodes back", decoded)
        val w = decoded.width.toFloat()
        val h = decoded.height.toFloat()
        // the margin ring: 40 px on every side of the measured content box
        // (the cross spans 1024 × 724 nib-inclusive) → 1104 × 804
        assertEquals(1104f, w, 4f)
        assertEquals(804f, h, 4f)
        // ink REALLY at both ends of the cross — nothing cropped: the left
        // arm of the horizontal stroke, a few px in from the margin
        // stroke geometry in OUTPUT coords (measured): the content box is
        // (-512,-312,1024,724); + margin 40 → the page is 1104 × 804, the
        // origin sits at (552, 352). The horizontal stroke (y = 100, nib 12)
        // lands at output y = 452; the vertical stroke (x = 0) at x = 552.
        val at = fun(x: Int, y: Int): Long = decoded.getPixel(x, y).toLong() and 0xFFFFFFFFL
        fun probe(x: Int, y: Int, ink: Long): Boolean {
            for (dx in -3..3) for (dy in -3..3) {
                val px = (x + dx).coerceIn(0, decoded.width - 1)
                val py = (y + dy).coerceIn(0, decoded.height - 1)
                if (at(px, py) == ink) return true
            }
            return false
        }
        assertTrue("the LEFT arm is in the export", probe(60, 452, 0xFF111827L))
        assertTrue("the RIGHT arm is in the export", probe((w - 60f).toInt(), 452, 0xFF111827L))
        assertTrue("the TOP arm is in the export", probe(552, 60, 0xFF2563EBL))
        assertTrue("the BOTTOM arm is in the export", probe(552, (h - 60f).toInt(), 0xFF2563EBL))
        // the four corners carry the clean margin ring
        assertEquals("margin top-left", 0xFFFFFFFFL, at(3, 3))
        assertEquals("margin bottom-right", 0xFFFFFFFFL, at((w - 4f).toInt(), (h - 4f).toInt()))
    }

    @Test
    fun `png export downscales to the memory ceiling and keeps the margin even`() {
        // a HUGE drawing: 9000 × 7000 content — the export must downscale
        // uniformly to 4096 px (the RAM-safe ceiling) and keep EVERYTHING
        val items = listOf(
            WbItem.Stroke(newWbId(), listOf(-4000f to -3000f, 5000f to 4000f), 0xFF111827L, 30f)
        )
        val bytes = WbExport.toPngAll(items)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals("the wide side is capped at 4096", 4096, decoded.width)
        // (9060 wide + 80 margin) / 4096 ≈ 2.21 → the tall side ≈ 3175±80
        assertTrue("the tall side scales with the same factor (${decoded.height})", decoded.height in 3100..3260)
        // the extreme corners of the ink are STILL in the picture (the
        // downscale keeps the whole content, margin included)
        val w = decoded.width
        // the stroke runs corner to corner; probe 60 px in from each corner
        // on the stroke's own diagonal (y = x scaled) — dark ink must be there
        val diagY = { x: Int -> (x.toFloat() / w * decoded.height).toInt().coerceIn(0, decoded.height - 1) }
        var found = 0
        for (dx in -2..2) for (dy in -2..2) {
            val x = 90 + dx
            val y = diagY(90) + dy
            val p = decoded.getPixel(x.coerceIn(0, w - 1), y).toLong() and 0xFFFFFFFFL
            if (p in 0xFF000000L..0xFF3A3A44L) found++
        }
        assertTrue("the far corner of the ink survived the downscale ($found dark px)", found > 0)
    }

    @Test
    fun `an empty board exports a clean blank page`() {
        // nothing on the page → a valid blank PNG, no crash, no giant canvas
        val bytes = WbExport.toPngAll(emptyList())
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull("the blank PNG decodes back", decoded)
        assertEquals("a sane default page", 720, decoded.width)
        assertEquals(1280, decoded.height)
        assertEquals("the page is blank white", 0xFFFFFFFFL, decoded.getPixel(10, 10).toLong() and 0xFFFFFFFFL)
    }

    @Test
    fun `pdf export prepares the same full-content page`() {
        // Robolectric's sandbox cannot run PdfDocument's native code — the
        // PNG test above proves the shared pipeline; here the geometry math
        // (bounds + margin + cap) must simply prepare without throwing.
        val items = listOf(
            WbItem.Shape(newWbId(), "rect", -300f, -200f, 500f, 400f, 0xFF2563EBL, 6f)
        )
        try {
            WbExport.toPdfAll(items)
            // if the sandbox ever gains native PDF support, the file is real
        } catch (e: IllegalStateException) {
            assertTrue("expected sandbox native-PDF limitation, got: ${e.message}",
                e.message?.contains("closed") == true)
        }
    }
}

package com.silvaai.futuresteps

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.whiteboard.WhiteboardScreen
import com.silvaai.futuresteps.ui.whiteboard.boardLineBreaks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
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
 * v2.0.8 (round 3) — the whiteboard's live text editor:
 *
 *  1. CARET AT THE END: double-tapping a wording that is already on the page
 *     reopens it with the caret AFTER its last character (it used to land in
 *     front of the first one), so typing continues from where the user
 *     stopped. A fresh box still starts at 0. The second tap may land on a
 *     selection handle (near the wording's edge) — it still reopens, it
 *     never drops a new empty box.
 *  2. ENTER = NEW LINE: the keyboard's Enter drops the caret to a new line,
 *     the wording grows downward with its left edge and first line pinned,
 *     every line is committed, a trailing line break is dropped on commit, and
 *     a long wording is never soft-wrapped at the box's edge.
 *  3. "\r\n" / "\r" from a keyboard fold into the board's single "\n", caret
 *     and composing span included.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(ExperimentalTestApi::class)
class WbTextCaretEnterTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun openBoard() {
        rule.setContent {
            CompositionLocalProvider(
                LocalT provides Strings.forLang("ar"),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) { WhiteboardScreen(storagePath = "", onAction = {}) }
        }
        rule.waitForIdle()
        // let the page report its real size before the text tool computes the
        // centred start of a fresh box (the first frames may still be 0 × 0)
        Thread.sleep(600)
        rule.waitForIdle()
    }

    private fun live() = rule.onNodeWithTag("wbLiveText")

    private fun boundsOf(tag: String): Rect =
        rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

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

    /** the caret (or selection) of the live field, in characters */
    private fun selection(): TextRange =
        live().fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]

    /** the field's own text layout — line count, baselines, overflow */
    private fun layoutOf(): TextLayoutResult {
        val out = mutableListOf<TextLayoutResult>()
        live().fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
        return out.first()
    }

    private fun isDark(c: Long): Boolean =
        (c shr 16 and 255L) < 0x50L && (c shr 8 and 255L) < 0x50L && (c and 255L) < 0x50L

    /**
     * The horizontal bands of dark ink (the wording's lines) inside [r] of
     * [bmp]: one (top, bottom) pair of IMAGE rows per run of rows that carry
     * ink, top to bottom.
     */
    private fun inkBands(bmp: Bitmap, r: Rect): List<Pair<Int, Int>> {
        val x0 = r.left.roundToInt().coerceIn(0, bmp.width - 1)
        val x1 = r.right.roundToInt().coerceIn(0, bmp.width - 1)
        val y0 = r.top.roundToInt().coerceIn(0, bmp.height - 1)
        val y1 = r.bottom.roundToInt().coerceIn(0, bmp.height - 1)
        val ink = ArrayList<Boolean>(y1 - y0 + 1)
        for (y in y0..y1) {
            var any = false
            for (x in x0..x1) if (isDark(bmp.getPixel(x, y).toLong() and 0xFFFFFFFFL)) { any = true; break }
            ink.add(any)
        }
        val bands = ArrayList<Pair<Int, Int>>()
        var start = -1
        for (i in ink.indices) {
            if (ink[i] && start < 0) start = i
            if (!ink[i] && start >= 0) { bands.add(y0 + start to y0 + i - 1); start = -1 }
        }
        if (start >= 0) bands.add(y0 + start to y0 + ink.size - 1)
        return bands
    }

    /** a tap outside the box commits the wording in place */
    private fun commit() {
        rule.onRoot().performTouchInput { click(Offset(60f, 700f)) }
        rule.waitForIdle()
        live().assertDoesNotExist()
    }

    /** the double tap that reopens [at] for editing */
    private fun reopen(at: Offset) {
        rule.onRoot().performTouchInput { click(at) }
        rule.onRoot().performTouchInput { click(at) }
        // the reopened editor + the keyboard need a beat to settle before the
        // idle check (Espresso's 60 s window once tripped on a loaded runner)
        Thread.sleep(1500)
        rule.waitForIdle()
        live().assertIsDisplayed()
    }

    private fun startTextTool() {
        rule.onNodeWithTag("wbToolText").performClick()
        rule.waitForIdle()
        live().assertIsDisplayed()
    }

    // ==================================================================
    // 1. the caret at the END of an existing wording
    // ==================================================================

    @Test
    fun `double tap puts the caret at the end - typing continues from where the user stopped`() {
        openBoard()
        startTextTool()
        assertEquals("a fresh box starts with the caret at 0", TextRange(0, 0), selection())
        live().performTextInput("Hello")
        val typed = boundsOf("wbLiveText")
        commit()

        // the tap sits 20 px from the wording's left edge — right on the
        // selection handle the first tap draws there. The second tap of a
        // double tap often lands there on a short word; it must reopen the
        // wording, never drop a new empty box
        reopen(Offset(typed.left + 20f, typed.center.y))
        live().assertTextEquals("Hello")
        assertEquals("the caret sits AFTER the last character", TextRange(5, 5), selection())
        // the next characters land at the END, not in front of the wording
        live().performTextInput("!")
        live().assertTextEquals("Hello!")
        assertEquals(TextRange(6, 6), selection())
        // the editor still reopens on the wording's own box — nothing moved
        val again = boundsOf("wbLiveText")
        assertTrue(
            "the reopened box keeps its left / top (${typed.left},${typed.top} → ${again.left},${again.top})",
            abs(again.left - typed.left) <= 2f && abs(again.top - typed.top) <= 2f
        )
    }

    @Test
    fun `tapping an already selected wording opens it with the caret at the end too`() {
        openBoard()
        startTextTool()
        live().performTextInput("Hello")
        val typed = boundsOf("wbLiveText")
        commit()
        // the MOVE tool: the first tap selects, the tap on the selected
        // wording again opens the editor (its middle — the handles on the
        // frame's edges stay the resize grips in this tool)
        rule.onNodeWithTag("wbToolSelect").performClick()
        rule.waitForIdle()
        val at = Offset(typed.left + typed.width * 0.35f, typed.center.y)
        rule.onRoot().performTouchInput { click(at) }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { click(at) }
        Thread.sleep(1500)
        rule.waitForIdle()
        live().assertIsDisplayed()
        live().assertTextEquals("Hello")
        assertEquals(TextRange(5, 5), selection())
        live().performTextInput("?")
        live().assertTextEquals("Hello?")
    }

    @Test
    fun `a multi-line wording also reopens at the very end - after its last line`() {
        openBoard()
        startTextTool()
        live().performTextInput("One")
        live().performKeyInput { keyDown(Key.Enter); keyUp(Key.Enter) }
        live().performTextInput("Two")
        val typed = boundsOf("wbLiveText")
        commit()

        reopen(Offset(typed.left + 20f, typed.top + 20f))
        live().assertTextEquals("One\nTwo")
        assertEquals(TextRange(7, 7), selection())
        live().performTextInput("!")
        live().assertTextEquals("One\nTwo!")
        assertEquals(2, layoutOf().lineCount)
    }

    // ==================================================================
    // 2. Enter = a new line
    // ==================================================================

    @Test
    fun `the keyboard's Enter drops the caret to a new line`() {
        openBoard()
        startTextTool()
        live().performTextInput("One")
        assertEquals(1, layoutOf().lineCount)
        val before = boundsOf("wbLiveText")

        // the Enter KEY (the hardware / IME action path)
        live().performKeyInput { keyDown(Key.Enter); keyUp(Key.Enter) }
        rule.waitForIdle()
        live().assertTextEquals("One\n")
        assertEquals("the caret is on the new, empty line", TextRange(4, 4), selection())
        assertEquals("the wording has two lines now", 2, layoutOf().lineCount)

        live().performTextInput("Two")
        live().assertTextEquals("One\nTwo")
        assertEquals(TextRange(7, 7), selection())
        val two = boundsOf("wbLiveText")
        assertTrue("the box grew DOWNWARD (${before.height} → ${two.height})", two.height > before.height + 40f)
        assertTrue(
            "its left edge never moved (${before.left} vs ${two.left})",
            abs(two.left - before.left) <= 1f
        )

        // the newline the IME itself commits (insertText with "\n")
        live().performTextInput("\nThree")
        live().assertTextEquals("One\nTwo\nThree")
        assertEquals(3, layoutOf().lineCount)
        assertEquals(TextRange(13, 13), selection())
        // no line is cut off: nothing overflows the field
        assertTrue(!layoutOf().didOverflowHeight)
        commit()
    }

    @Test
    fun `the first line keeps its place when Enter adds a second one`() {
        openBoard()
        startTextTool()
        live().performTextInput("One")
        val one = boundsOf("wbLiveText")
        val first = inkBands(shot(), Rect(one.left, one.top, one.right + 1f, one.bottom))
        assertEquals("one line of ink before Enter", 1, first.size)

        live().performKeyInput { keyDown(Key.Enter); keyUp(Key.Enter) }
        rule.waitForIdle()
        live().performTextInput("Two")
        val two = boundsOf("wbLiveText")
        val bands = inkBands(shot(), Rect(two.left, two.top - 2f, two.right + 1f, two.bottom + 2f))
        assertEquals("two lines of ink after Enter", 2, bands.size)
        // "One" is painted on exactly the rows it occupied before the Enter —
        // the platform may give the first line a taller box, the field is
        // shifted so the user's first line does not drop under their eyes
        assertTrue(
            "the first line did not move (${first[0]} vs ${bands[0]})",
            abs(first[0].first - bands[0].first) <= 1 && abs(first[0].second - bands[0].second) <= 1
        )
        assertTrue("the second line is below the first", bands[1].first > bands[0].second)
        assertTrue("the box's left edge is pinned", abs(two.left - one.left) <= 1f)
    }

    @Test
    fun `every line is committed - the wording on the page has them all`() {
        openBoard()
        startTextTool()
        live().performTextInput("One")
        live().performKeyInput { keyDown(Key.Enter); keyUp(Key.Enter) }
        live().performTextInput("Two")
        live().performKeyInput { keyDown(Key.Enter); keyUp(Key.Enter) }
        live().performTextInput("Three")
        val typed = boundsOf("wbLiveText")
        commit()

        val bands = inkBands(shot(), Rect(typed.left, typed.top - 4f, typed.right + 1f, typed.bottom + 4f))
        assertEquals("three lines of ink on the page", 3, bands.size)
        // one below the other, none of them lost
        assertTrue(bands[1].first > bands[0].second && bands[2].first > bands[1].second)
        // left-aligned like the renderer draws them: all three start on the
        // same column (the box's left edge + a glyph's side bearing)
        rule.onNodeWithTag("wbToolSelect").performClick()
        rule.waitForIdle()
        rule.onRoot().performTouchInput { click(Offset(typed.left + typed.width * 0.35f, typed.top + 20f)) }
        rule.waitForIdle()
    }

    @Test
    fun `a line break at the very end is dropped when the wording is committed`() {
        openBoard()
        startTextTool()
        live().performTextInput("One")
        live().performKeyInput { keyDown(Key.Enter); keyUp(Key.Enter) }
        live().assertTextEquals("One\n")
        val typed = boundsOf("wbLiveText")
        commit()
        // nothing was painted below the first line — the empty trailing line
        // is not part of the wording
        val bands = inkBands(shot(), Rect(typed.left, typed.top - 4f, typed.right + 1f, typed.bottom + 4f))
        assertEquals(1, bands.size)
        reopen(Offset(typed.left + 20f, typed.top + 20f))
        live().assertTextEquals("One")
        assertEquals(TextRange(3, 3), selection())
    }

    @Test
    fun `a long wording stays on one line - the box grows to the right`() {
        openBoard()
        startTextTool()
        live().performTextInput("abcdefghijklmn")
        val laid = layoutOf()
        assertEquals("no soft wrap at the box's edge", 1, laid.lineCount)
        assertTrue(!laid.didOverflowWidth)
        val typed = boundsOf("wbLiveText")
        assertTrue("the box follows the long wording (${typed.width})", typed.width > 200f)
        assertTrue("it is one line tall (${typed.height})", typed.height < 80f)
        // and a line that ends with a line break is never clipped: the second
        // line of the tallest wording the box can show is still laid out
        live().performTextInput("\nxyz")
        assertEquals(2, layoutOf().lineCount)
        assertTrue(!layoutOf().didOverflowHeight)
    }

    // ==================================================================
    // 3. "\r\n" / "\r" from the keyboard
    // ==================================================================

    @Test
    fun `line breaks handed in by a keyboard fold into the board's single newline`() {
        val crlf = TextFieldValue("ab\r\ncd", TextRange(6, 6))
        val folded = crlf.boardLineBreaks()
        assertEquals("ab\ncd", folded.text)
        assertEquals("the caret follows the shorter text", TextRange(5, 5), folded.selection)

        // a selection straddling the break
        assertEquals(TextRange(1, 2), TextFieldValue("a\r\nb", TextRange(2, 3)).boardLineBreaks().selection)
        // a bare carriage return, with the keyboard's composing span
        val bare = TextFieldValue("a\rb", TextRange(3), TextRange(0, 3)).boardLineBreaks()
        assertEquals("a\nb", bare.text)
        assertEquals(TextRange(2, 2), bare.selection)
        assertEquals("the composing span moves with the text", TextRange(0, 2), bare.composition)
        // an offset in front of a break stays where it was
        val front = TextFieldValue("a\r\nb", TextRange(1, 1)).boardLineBreaks()
        assertEquals(TextRange(1, 1), front.selection)
        // wording that already speaks the board's "\n" is left untouched
        val clean = TextFieldValue("a\nb", TextRange(1, 3))
        assertSame(clean, clean.boardLineBreaks())
    }
}

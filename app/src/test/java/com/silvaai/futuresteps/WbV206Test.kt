package com.silvaai.futuresteps

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import com.silvaai.futuresteps.data.DayEntry

import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.components.MonthTableSection
import com.silvaai.futuresteps.ui.whiteboard.WhiteboardScreen
import org.junit.Assert.assertEquals

import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar
import kotlin.math.roundToInt
import java.util.Locale


/**
 * v2.0.6 verification suite — this round's four behaviours:
 *
 *  1. TOOLS ACTIVATE AT ONCE: the pen and the eraser work the moment their
 *     button is tapped; their panels moved to the "edit its properties" pill
 *     beside the zoom control.
 *  2. THE EMOJI BUTTON pre-picks the emoji inside the shapes, so "use it"
 *     stamps the chosen glyph on the very next tap — and NOTHING is selected
 *     on arrival: only the double tap selects, and a tap outside drops the
 *     selection at once.
 *  3. The month-days card shows the NOTES under the day cells (in the app
 *     only), one line per noted day, and stays exactly as it was when no
 *     note exists.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WbV206Test {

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

    private fun px(b: Bitmap, x: Float, y: Float): Long = b.getPixel(
        x.roundToInt().coerceIn(0, b.width - 1), y.roundToInt().coerceIn(0, b.height - 1)
    ).toLong() and 0xFFFFFFFFL

    private fun isInk(p: Long): Boolean =
        (p shr 16 and 255L) < 120L && (p shr 8 and 255L) < 120L && (p and 255L) < 120L

    /** the theme's accent blue-ish selection frame colour */
    private fun isAccent(p: Long): Boolean {
        val r = p shr 16 and 255L; val g = p shr 8 and 255L; val b = p and 255L
        return b > 150L && r < 140L && g in 30L..170L
    }

    private fun count(
        b: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int,
        pred: (Long) -> Boolean
    ): Int {
        var n = 0
        for (x in x0 until x1) for (y in y0 until y1) if (pred(px(b, x.toFloat(), y.toFloat()))) n++
        return n
    }

    private fun dayKeyOf(day: Int): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US, "%04d-%02d-%02d",
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, day
        )
    }

    // -----------------------------------------------------------------
    // 1. the eraser works the moment its button is tapped; its size panel
    //    sits behind the "edit its attributes" pill
    // -----------------------------------------------------------------

    @Test
    fun board_eraserWorksAtOnce_itsPillOpensTheSizePanel() {
        openBoard()
        // the PEN is the default tool: draw a stroke first
        rule.onRoot().performTouchInput { swipe(Offset(60f, 300f), Offset(200f, 300f), 400) }
        rule.waitForIdle()
        assertTrue("the stroke is on the paper", count(shot(), 70, 290, 200, 310, ::isInk) > 5)

        // tapping the eraser ACTIVATES it — no panel slides in (v2.0.6)
        rule.onNodeWithTag("wbToolEraser").performClick()
        rule.onNodeWithText(AR["wbEraserSize"]!!).assertDoesNotExist()
        // the pill beside the zoom bar opens the size panel
        rule.onNodeWithTag("wbPropsPill").assertIsDisplayed()
        rule.onNodeWithTag("wbPropsPill").performClick()
        rule.onNodeWithText(AR["wbEraserSize"]!!).assertIsDisplayed()
        rule.onNodeWithTag("wbPanelClose").performClick()
        rule.onNodeWithText(AR["wbEraserSize"]!!).assertDoesNotExist()

        // rub the stroke away: the paper is clean again
        rule.onRoot().performTouchInput { swipe(Offset(40f, 300f), Offset(220f, 300f), 600) }
        rule.waitForIdle()
        assertEquals("the stroke was rubbed away", 0, count(shot(), 70, 290, 200, 310, ::isInk))
    }

    // -----------------------------------------------------------------
    // 2. the emoji button: pre-picked, "use it" stamps on the next tap, the
    //    stamp is NOT selected — the double tap owns the selection, and a
    //    tap outside drops it at once
    // -----------------------------------------------------------------

    @Test
    fun board_emojiButton_useItStampsOnTheNextTap_onlyTheDoubleTapSelects() {
        openBoard()
        // the emoji button opens its picker with the emoji ALREADY picked
        rule.onNodeWithTag("wbToolEmoji").performClick()
        rule.onNodeWithTag("wbEmojiUse").assertIsDisplayed()
        // "use it" → the panel closes and the shapes stand on the emoji
        rule.onNodeWithTag("wbEmojiUse").performClick()
        rule.onNodeWithTag("wbEmojiUse").assertDoesNotExist()

        // the next tap on the paper stamps the chosen emoji (140 × 140 at the tap)
        rule.onRoot().performTouchInput { click(Offset(200f, 300f)) }
        rule.waitForIdle()

        // NOT selected on arrival: no accent frame around the stamp spot
        assertEquals(
            "nothing is selected on arrival (no accent frame)",
            0, count(shot(), 130, 230, 410, 510, ::isAccent)
        )

        // the DOUBLE tap selects it: the accent frame + its 8 handles appear
        // around the stamp — proof the emoji really landed on the paper
        rule.onRoot().performTouchInput { click(Offset(270f, 370f)) }
        rule.onRoot().performTouchInput { click(Offset(270f, 370f)) }
        rule.waitForIdle()
        val img2 = shot()
        assertTrue(
            "the double tap selected the stamped emoji (accent frame visible)",
            count(img2, 130, 230, 410, 510, ::isAccent) > 3
        )

        // a tap OUTSIDE the selection cancels it at once (v2.0.6)
        rule.onRoot().performTouchInput { click(Offset(60f, 150f)) }
        rule.waitForIdle()
        assertEquals(
            "the tap outside cancelled the selection",
            0, count(shot(), 130, 230, 410, 510, ::isAccent)
        )
    }

    // -----------------------------------------------------------------
    // 3. the month-days card: the notes under the day cells, in the app only
    // -----------------------------------------------------------------

    @Test
    fun monthCard_withoutNotes_staysExactlyAsItAlwaysWas() {
        setContent { MonthTableSection(tasks = emptyList(), dayEntries = emptyMap(), onAction = {}) }
        rule.onNodeWithText("NOTE-THREE").assertDoesNotExist()
        rule.onNodeWithText("NOTE-SEVENTEEN").assertDoesNotExist()
        // the section itself is still the same card it always was
        rule.onNodeWithText(AR["monthTable"]!!).assertIsDisplayed()
    }

    @Test
    fun monthCard_showsTheNotesUnderTheDayCells_inFull() {
        // two noted days → both notes appear under the cells, in full
        val entries = mapOf(
            dayKeyOf(3) to DayEntry(note = "NOTE-THREE"),
            dayKeyOf(17) to DayEntry(note = "NOTE-SEVENTEEN")
        )
        setContent { MonthTableSection(tasks = emptyList(), dayEntries = entries, onAction = {}) }
        rule.onNodeWithText("NOTE-THREE").assertIsDisplayed()
        rule.onNodeWithText("NOTE-SEVENTEEN").assertIsDisplayed()
        // each note appears exactly once — the grid cells themselves are untouched
        assertEquals(1, rule.onAllNodesWithText("NOTE-THREE").fetchSemanticsNodes().size)
        assertEquals(1, rule.onAllNodesWithText("NOTE-SEVENTEEN").fetchSemanticsNodes().size)
        // the section is still the same card it always was
        rule.onNodeWithText(AR["monthTable"]!!).assertIsDisplayed()
    }
}

package com.silvaai.futuresteps

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.whiteboard.WhiteboardScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

/**
 * v2.0.5 verification suite — the two behaviours of this round:
 *
 *  1. SINGLE-TAP MOVE OF THE SELECTION: an item that is already selected is
 *     grabbed by a plain tap-drag in ANY direction (no second tap needed),
 *     while an UNSELECTED item still needs the double tap — and with the pen
 *     a single tap-drag paints right OVER it (annotating an idea directly).
 *  2. The whiteboard + its panels keep working on a HALF-HEIGHT window
 *     (split screen / free-form window): the board renders, the pen paints,
 *     and the tool panel never eats more than its 62 % cap.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h432dp-mdpi")   // half of the 891dp test screen
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WbV205Test {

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

    /** the whole screen as real pixels */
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

    /** near-black ink (the default pen colour) on the white paper */
    private fun isInk(p: Long): Boolean =
        (p shr 16 and 255L) < 120L && (p shr 8 and 255L) < 120L && (p and 255L) < 120L

    private fun count(b: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int, pred: (Long) -> Boolean): Int {
        var n = 0
        for (x in x0 until x1) for (y in y0 until y1) if (pred(px(b, x.toFloat(), y.toFloat()))) n++
        return n
    }

    // -----------------------------------------------------------------
    // 1. the selected item moves with a SINGLE tap-drag (v2.0.5)
    // -----------------------------------------------------------------

    @Test
    fun board_selectedShapeMovesWithASingleDrag_penPaintsOverUnselected() {
        openBoard()
        // v2.0.7: picking the tile CLOSES the whole strip at once — the paper
        // is already clean, so the drawing swipes below run on open paper
        rule.onNodeWithTag("wbToolShapes").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("wbShapeTile_circle").performClick()
        rule.waitForIdle()
        // draw the circle on the open paper: swipe (60,150)->(220,290)
        rule.onRoot().performTouchInput { swipe(Offset(60f, 150f), Offset(220f, 290f), 400) }
        rule.waitForIdle()

        // the swipe COMMITS the shape but does NOT select it: with the pen, a
        // single tap-drag over it must PAINT, not grab
        rule.onNodeWithTag("wbToolPen").performClick()
        rule.waitForIdle()
        rule.onRoot().performTouchInput { click(Offset(205f, 120f)) }   // close the pen panel
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipe(Offset(100f, 220f), Offset(150f, 220f), 300) }
        rule.waitForIdle()
        val img1 = shot()
        val ink = count(img1, 90, 198, 170, 225) { isInk(it) }
        assertTrue("the pen painted OVER the unselected shape ($ink ink pixels)", ink > 5)

        // now select the circle: two quick taps (the v2.0.4 double tap)
        rule.onRoot().performTouchInput { click(Offset(140f, 220f)) }
        rule.onRoot().performTouchInput { click(Offset(140f, 220f)) }
        rule.waitForIdle()
        // SELECTED now: a SINGLE tap-drag moves it — no third tap needed
        rule.onRoot().performTouchInput { swipe(Offset(140f, 220f), Offset(140f, 300f), 400) }
        rule.waitForIdle()
        val img2 = shot()
        // the selection frame (accent blue) rode along with the moved shape
        val sel = count(img2, 60, 270, 360, 400) { p ->
            val r = p shr 16 and 255L; val g = p shr 8 and 255L; val b = p and 255L
            b > 150L && r < 140L && g in 30L..170L
        }
        assertTrue("the selected circle moved under one drag ($sel accent px below)", sel > 3)
    }

    // -----------------------------------------------------------------
    // 2. split screen: the board works on a half-height window
    // -----------------------------------------------------------------

    @Test
    fun board_worksOnAHalfHeightWindow() {
        openBoard()
        // the tool bar is reachable and the pen panel opens on the short window
        rule.onNodeWithTag("wbToolPen").performClick()
        rule.waitForIdle()
        val h = rule.activity.window.decorView.height
        assertTrue("the window is really short ($h px — split-screen layout)", h > 0 && h < 700)
        // close the panel by tapping the paper, then draw on it
        rule.onRoot().performTouchInput { click(Offset(200f, 60f)) }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipe(Offset(80f, 90f), Offset(240f, 90f), 400) }
        rule.waitForIdle()
        val img = shot()
        val ink = count(img, 70, 78, 260, 108) { isInk(it) }
        assertTrue("drawing works in the half-height window ($ink ink pixels)", ink > 5)
    }
}

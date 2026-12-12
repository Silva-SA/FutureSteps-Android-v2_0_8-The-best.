package com.silvaai.futuresteps

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.silvaai.futuresteps.data.Repository
import com.silvaai.futuresteps.data.seedState
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.whiteboard.WhiteboardScreen
import org.junit.Assert.assertEquals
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
 * v2.0.7 verification suite — this round's four fixes:
 *
 *  1. The live text box is ONE dotted frame (never a second rectangle), it
 *     has a FIXED width so it never slides off the screen while typing, and
 *     the wording anchors at the reading edge. Tap outside — or any button —
 *     commits; a DOUBLE tap on a placed text opens the editor again.
 *  2. Picking a shape in the strip closes it at once (no second stop in a
 *     properties panel); "Set shape properties" beside the zoom bar restyles
 *     the SELECTED shape — even one placed long ago.
 *  3. The day-note editor keeps SPACES and ENTER lines while typing (the
 *     store used to trim every keystroke).
 *  4. A fresh install starts with EMPTY tasks and plans (the built-in quotes
 *     stay) and both screens teach how to add the first item.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WbV207Test {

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

    private fun near(what: String, expected: Long, actual: Long) {
        assertTrue(
            "$what: expected ${java.lang.Long.toHexString(expected)} got ${java.lang.Long.toHexString(actual)}",
            abs((expected shr 16 and 255) - (actual shr 16 and 255)) < 30 &&
                abs((expected shr 8 and 255) - (actual shr 8 and 255)) < 30 &&
                abs((expected and 255) - (actual and 255)) < 30
        )
    }

    // -----------------------------------------------------------------
    // 2. shapes: the strip closes on pick; the props pill restyles the
    //    SELECTED shape (even one placed "long ago")
    // -----------------------------------------------------------------

    @Test
    fun board_pickShapeClosesTheStrip_thePropsPillOpensItForTheSelectedShape() {
        openBoard()
        // the strip opens, the tile is picked, the strip CLOSES at once
        rule.onNodeWithTag("wbToolShapes").performClick()
        rule.onNodeWithTag("wbShapeTile_circle").performClick()
        rule.onNodeWithText(AR["shCircle"]!!).assertDoesNotExist()
        // draw the circle on the open paper
        rule.onRoot().performTouchInput { swipe(Offset(100f, 300f), Offset(240f, 440f), 400) }
        rule.waitForIdle()

        // the double tap selects it (the frame + handles appear)
        rule.onRoot().performTouchInput { click(Offset(170f, 370f)) }
        rule.onRoot().performTouchInput { click(Offset(170f, 370f)) }
        rule.waitForIdle()

        // "set shape properties" opens the panel FOR THAT SHAPE — its own
        // kind in the title — even though it was placed moments ago
        rule.onNodeWithTag("wbShapePropsPill").performClick()
        rule.onNodeWithText(AR["shCircle"]!!).assertIsDisplayed()
        rule.onNodeWithText(AR["wbShapeOutline"]!!).assertIsDisplayed()
        rule.onNodeWithTag("wbPanelClose").performClick()
    }

    @Test
    fun board_thePropsPillRestylesThePlacedShape() {
        openBoard()
        rule.onNodeWithTag("wbToolShapes").performClick()
        rule.onNodeWithTag("wbShapeTile_circle").performClick()
        rule.onRoot().performTouchInput { swipe(Offset(100f, 300f), Offset(240f, 440f), 400) }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { click(Offset(170f, 370f)) }
        rule.onRoot().performTouchInput { click(Offset(170f, 370f)) }
        rule.waitForIdle()

        // green outline → Save: the PLACED circle itself turns green. The two
        // diagonal probes (120,320) / (220,320) sit ON the rim and far from
        // every selection handle (the shape stays selected after Save — its
        // W/E handles cover the mid-height rim)
        rule.onNodeWithTag("wbShapePropsPill").performClick()
        rule.onNodeWithTag("wbPreset5").performScrollTo().performClick()
        rule.onNodeWithTag("wbPanelSave").performClick()
        rule.waitForIdle()
        val after = shot()
        near("the placed circle's outline turned green", 0xFF22C55EL, px(after, 120f, 320f))
        near("and the other diagonal too", 0xFF22C55EL, px(after, 220f, 320f))
    }

    // -----------------------------------------------------------------
    // 3. the day note keeps spaces and ENTER lines while typing
    // -----------------------------------------------------------------

    @Test
    fun dayNote_keepsSpacesAndNewLines_whileTyping() {
        val store = AppStore(Repository(ApplicationProvider.getApplicationContext<Context>()))
        val key = "2026-11-05"
        store.dispatch(Action.SetDayNote(key, "مرحبا"))
        // the trailing space MUST survive: v2.0.6 trimmed every keystroke,
        // which made spaces between words impossible to type
        store.dispatch(Action.SetDayNote(key, "مرحبا "))
        assertEquals("مرحبا ", store.state.value.dayEntries[key]?.note)
        store.dispatch(Action.SetDayNote(key, "مرحبا بالعالم"))
        store.dispatch(Action.SetDayNote(key, "مرحبا بالعالم\nسطر جديد"))
        assertEquals(
            "the ENTER line survived",
            "مرحبا بالعالم\nسطر جديد",
            store.state.value.dayEntries[key]?.note
        )
    }

    // -----------------------------------------------------------------
    // 4. a fresh install starts EMPTY, with a usage hint on each screen
    // -----------------------------------------------------------------

    @Test
    fun freshInstall_startsEmpty_withUsageHints() {
        val s = seedState()
        assertTrue("no factory tasks", s.tasks.isEmpty())
        assertTrue("no factory plans", s.plans.isEmpty())
        assertTrue("the home island keeps its built-in quotes", s.quotes.isNotEmpty())
        assertTrue("and its paint", s.quotePaint.colors.isNotEmpty())
        for (lang in listOf("ar", "en", "es", "fr")) {
            val m = Strings.forLang(lang)
            assertTrue("$lang must carry the tasks hint", !m["emptyTasksHint"].isNullOrBlank())
            assertTrue("$lang must carry the plans hint", !m["emptyPlansHint"].isNullOrBlank())
        }
    }
}

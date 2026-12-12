package com.silvaai.futuresteps

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.paint.PaintPicker
import com.silvaai.futuresteps.ui.paint.PaintSpec
import com.silvaai.futuresteps.ui.paint.gradientArrowRotation
import com.silvaai.futuresteps.ui.paint.lineEnds
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.ThemeLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * v2.0.8 — the colour palette shared by the task cards, the achievement-path
 * charts and the judgment island:
 *
 *  1. The arrow on a direction button points WHERE the gradient flows (it used
 *     to be a quarter turn off on every button).
 *  2. "Add a colour" selects the circle just added — the next pick colours the
 *     NEW stop, never the first one (a colour that was already set).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PaintPickerV208Test {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(paint: () -> PaintSpec, onChange: (PaintSpec) -> Unit = {}) {
        rule.setContent {
            CompositionLocalProvider(
                LocalT provides Strings.forLang("ar"),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalFsEnv provides FsEnv(lang = "ar", theme = ThemeLight)
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF808080))
                        .padding(16.dp)
                ) { PaintPicker(paint = paint(), onChange = onChange) }
            }
        }
        rule.waitForIdle()
    }

    private fun boundsOf(tag: String): Rect =
        rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** the screen as pixels (the window itself, when the pixel copy is unavailable) */
    private fun shot(): Bitmap {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(
            view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888
        )
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        return bmp
    }

    private fun red(c: Int) = (c shr 16) and 255
    private fun green(c: Int) = (c shr 8) and 255
    private fun blue(c: Int) = c and 255

    private fun channelDiff(a: Int, b: Int): Int =
        maxOf(abs(red(a) - red(b)), abs(green(a) - green(b)), abs(blue(a) - blue(b)))

    /**
     * The arrow's ink split by its own axis: the mass on the side the head is
     * claimed to be ([dir], a unit vector on screen) versus the mass on the
     * other side. The button's background is a vertical gradient, so every row
     * is compared with its own clear pixels left and right of the icon.
     */
    private fun arrowMasses(bmp: Bitmap, c: Offset, r: Int, dir: Offset): Pair<Double, Double> {
        val x0 = (c.x - r).roundToInt()
        val x1 = (c.x + r).roundToInt()
        val y0 = (c.y - r).roundToInt()
        val y1 = (c.y + r).roundToInt()
        var head = 0.0
        var tail = 0.0
        for (y in y0..y1) {
            val refL = bmp.getPixel(x0 - 12, y)
            val refR = bmp.getPixel(x1 + 12, y)
            for (x in x0..x1) {
                val p = bmp.getPixel(x, y)
                val w = maxOf(channelDiff(p, refL), channelDiff(p, refR)).toDouble()
                if (w < 24.0) continue
                val d = (x - c.x) * dir.x + (y - c.y) * dir.y
                if (d > 1f) head += w else if (d < -1f) tail += w
            }
        }
        return head to tail
    }

    /** an arrow's head (chevron + joint) outweighs its tail roughly 4 : 1; a wrong direction is ~1 : 1 */
    private fun assertPointing(ang: Int, masses: Pair<Double, Double>) {
        val (head, tail) = masses
        assertTrue("angle $ang: no arrow ink found", head + tail > 0.0)
        assertTrue(
            "angle $ang: the arrow does not point the way the paint flows (head-side ink $head vs tail-side ink $tail)",
            head > 2.0 * tail
        )
    }

    // ==================================================================
    // 1. the direction arrows
    // ==================================================================

    @Test
    fun `the arrow turns by the gradient's own angle - clockwise from up`() {
        assertEquals(0f, gradientArrowRotation(0))
        assertEquals(45f, gradientArrowRotation(45))
        assertEquals(90f, gradientArrowRotation(90))
        assertEquals(135f, gradientArrowRotation(135))

        // the paint's flow and the arrow agree on every axis for every angle:
        // "up" turned clockwise by the rotation is (sin, -cos) on screen
        val size = Size(379f, 40f)
        for (ang in listOf(0, 45, 90, 135)) {
            val (start, end) = lineEnds(ang, size)
            val flow = Offset(end.x - start.x, end.y - start.y)
            val rad = Math.toRadians(gradientArrowRotation(ang).toDouble())
            val arrow = Offset(sin(rad).toFloat(), -cos(rad).toFloat())
            assertTrue(
                "angle $ang: the arrow must point along the flow ($flow vs $arrow)",
                flow.x * arrow.x + flow.y * arrow.y > 0f
            )
            if (abs(flow.x) > 1f) assertEquals("angle $ang: horizontal sign", sign(flow.x), sign(arrow.x))
            if (abs(flow.y) > 1f) assertEquals("angle $ang: vertical sign", sign(flow.y), sign(arrow.y))
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxxhdpi")
    fun `every direction button shows its arrow pointing where the paint flows`() {
        // a radial paint: no direction button is the selected one, all four
        // show their plain arrow (a dense screen: the 13 dp icon is 52 px)
        show({ PaintSpec("gradient", listOf("#FF0000", "#0000FF"), 0, "out", 1f) })
        val bmp = shot()
        // up | up-right | right | down-right — the directions the paint engine draws
        for (ang in listOf(0, 45, 90, 135)) {
            val rad = Math.toRadians(gradientArrowRotation(ang).toDouble())
            val dir = Offset(sin(rad).toFloat(), -cos(rad).toFloat())
            assertPointing(ang, arrowMasses(bmp, boundsOf("paintAngle$ang").center, 22, dir))
        }
    }

    @Test
    fun `the preview bar flows the way the arrows point - the first colour sits where the arrow starts`() {
        val paint = mutableStateOf(PaintSpec("gradient", listOf("#FF0000", "#0000FF"), 0, "none", 1f))
        show({ paint.value }) { paint.value = it }
        for (ang in listOf(0, 45, 90, 135)) {
            rule.runOnUiThread { paint.value = paint.value.copy(angle = ang) }
            val bmp = shot()
            val b = boundsOf("paintPreview")
            val (start, end) = lineEnds(ang, Size(b.width, b.height))
            // a little inward from both ends of the gradient's own axis
            fun at(f: Float) = Offset(
                b.left + start.x + (end.x - start.x) * f,
                b.top + start.y + (end.y - start.y) * f
            ).let { bmp.getPixel(it.x.roundToInt(), it.y.roundToInt()) }
            val first = at(0.12f)
            val last = at(0.88f)
            assertTrue(
                "angle $ang: the FIRST colour must sit at the arrow's start (rgb ${red(first)},${green(first)},${blue(first)})",
                red(first) > 200 && blue(first) < 80
            )
            assertTrue(
                "angle $ang: the LAST colour must sit at the arrow's head (rgb ${red(last)},${green(last)},${blue(last)})",
                blue(last) > 200 && red(last) < 80
            )
        }
    }

    // ==================================================================
    // 2. "add a colour" selects the new circle
    // ==================================================================

    /** picks a colour in the 2D spectrum: bright and saturated, never a factory colour */
    private fun pickInSpectrum() {
        rule.onNodeWithTag("paintSpectrum").performTouchInput {
            click(Offset(width * 0.9f, height * 0.1f))
        }
        rule.waitForIdle()
    }

    @Test
    fun `adding a colour selects the NEW circle - the next pick colours it, not the first`() {
        val paint = mutableStateOf(PaintSpec("gradient", listOf("#FF0000", "#00FF00"), 0, "none", 1f))
        show({ paint.value }) { paint.value = it }

        rule.onNodeWithTag("paintAddColor").performClick()
        rule.waitForIdle()
        assertEquals(listOf("#FF0000", "#00FF00", "#38BDF8"), paint.value.colors)

        // the ring of the new circle is the thick accent one, the first circle's is plain
        val bmp = shot()
        val ring = { tag: String ->
            val b = boundsOf(tag)
            bmp.getPixel(b.center.x.roundToInt(), b.top.roundToInt())
        }
        val newRing = ring("paintStop2")
        val firstRing = ring("paintStop0")
        assertTrue(
            "the NEW circle wears the selected ring (rgb ${red(newRing)},${green(newRing)},${blue(newRing)})",
            blue(newRing) > 200 && red(newRing) < 60
        )
        assertTrue(
            "the first circle is not selected any more (rgb ${red(firstRing)},${green(firstRing)},${blue(firstRing)})",
            red(firstRing) > 180
        )

        pickInSpectrum()
        val cols = paint.value.colors
        assertEquals("the first colour was left alone", "#FF0000", cols[0])
        assertEquals("the second colour was left alone", "#00FF00", cols[1])
        assertTrue("the NEW circle took the picked colour (${cols[2]})", cols[2] != "#38BDF8")
    }

    @Test
    fun `without adding anything the FIRST circle is the one a pick colours - and after removing one too`() {
        val paint = mutableStateOf(PaintSpec("gradient", listOf("#FF0000", "#00FF00"), 0, "none", 1f))
        show({ paint.value }) { paint.value = it }

        pickInSpectrum()
        assertTrue("the first circle took the pick", paint.value.colors[0] != "#FF0000")
        assertEquals("the second was left alone", "#00FF00", paint.value.colors[1])

        rule.onNodeWithTag("paintAddColor").performClick()
        rule.waitForIdle()
        assertEquals(3, paint.value.colors.size)
        rule.onNodeWithTag("paintRemoveColor").performClick()
        rule.waitForIdle()
        assertEquals("the added circle is gone again", 2, paint.value.colors.size)

        // back to the two factory colours: the next pick lands on the FIRST circle
        rule.runOnUiThread { paint.value = paint.value.copy(colors = listOf("#FF0000", "#00FF00")) }
        rule.waitForIdle()
        pickInSpectrum()
        assertTrue("after a removal the pick goes to the FIRST circle again", paint.value.colors[0] != "#FF0000")
        assertEquals("#00FF00", paint.value.colors[1])
    }
}

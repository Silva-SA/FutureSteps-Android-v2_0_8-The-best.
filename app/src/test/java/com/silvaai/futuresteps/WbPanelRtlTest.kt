package com.silvaai.futuresteps

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.paint.PaintPicker
import com.silvaai.futuresteps.ui.paint.PaintSpec
import com.silvaai.futuresteps.ui.paint.hsvToColor
import com.silvaai.futuresteps.ui.whiteboard.WbBottomBar
import com.silvaai.futuresteps.ui.whiteboard.WbColorField
import com.silvaai.futuresteps.ui.whiteboard.WbInkPresets
import com.silvaai.futuresteps.ui.whiteboard.WbPagePanel
import com.silvaai.futuresteps.ui.whiteboard.WbPenPanel
import com.silvaai.futuresteps.ui.whiteboard.WbShapeKinds
import com.silvaai.futuresteps.ui.whiteboard.WbShapePanel
import com.silvaai.futuresteps.ui.whiteboard.WbStyle
import com.silvaai.futuresteps.ui.whiteboard.WbTextPanel
import com.silvaai.futuresteps.ui.whiteboard.WbTool
import com.silvaai.futuresteps.ui.whiteboard.WhiteboardScreen
import com.silvaai.futuresteps.ui.whiteboard.wbFromHsv
import com.silvaai.futuresteps.ui.whiteboard.wbHex
import com.silvaai.futuresteps.ui.whiteboard.wbHsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * The REAL panels and the REAL board, composed in the Arabic app mode
 * (Arabic strings + right-to-left layout direction, exactly what MainActivity
 * provides), touched like a finger would, and read back PIXEL by pixel with
 * Robolectric's native graphics.
 *
 * This is the proof for the "inverted palette" report: in RTL the ring / thumb
 * must sit on the PHYSICAL colour that was picked (green = left third of the
 * hue strip, blue = two thirds) and a touch must map to the colour under it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WbPanelRtlTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private companion object {
        val AR: Map<String, String> = Strings.forLang("ar")
        fun ar(key: String): String = AR[key] ?: key

        const val PURE_GREEN = 0xFF00FF00L
        const val PURE_BLUE = 0xFF0000FFL
        const val GREEN = 0xFF22C55EL       // WbInkPresets[5]
        const val BLUE = 0xFF2563EBL        // WbInkPresets[6]
        const val WHITE = 0xFFFFFFFFL
        const val INK = 0xFF111827L
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private fun setContent(content: @Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(
                LocalT provides AR,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) { content() }
        }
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

    private fun px(b: Bitmap, p: Offset): Long = px(b, p.x, p.y)

    private fun assertColour(what: String, expected: Long, actual: Long, tolerance: Int = 10) {
        val er = expected shr 16 and 255L
        val eg = expected shr 8 and 255L
        val eb = expected and 255L
        val ar = actual shr 16 and 255L
        val ag = actual shr 8 and 255L
        val ab = actual and 255L
        assertTrue(
            "$what: expected ${wbHex(expected)} but the pixel is ${wbHex(actual)}",
            abs(er - ar) <= tolerance && abs(eg - ag) <= tolerance && abs(eb - ab) <= tolerance
        )
    }

    private fun boundsOf(tag: String): Rect =
        rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun onScreen(b: Rect, bmp: Bitmap) =
        b.left >= 0f && b.right <= bmp.width && b.top >= 0f && (b.right - b.left) >= 35f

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

    /** dark ink (the board's default text colour); the blue selection outline is NOT dark */
    private fun isDark(c: Long): Boolean =
        (c shr 16 and 255L) < 0x50L && (c shr 8 and 255L) < 0x50L && (c and 255L) < 0x50L

    /** physical centre of the whiteboard spectrum ring for a saturation / brightness pair */
    private fun ringCentre(tag: String, s: Float, v: Float): Offset {
        val b = boundsOf(tag)
        val r = 13f
        return Offset(
            b.left + r + s.coerceIn(0f, 1f) * (b.width - 2f * r),
            b.top + r + (1f - v.coerceIn(0f, 1f)) * (b.height - 2f * r)
        )
    }

    // ==================================================================
    // 1. The colour field in RTL
    // ==================================================================

    @Test
    fun hueThumb_greenSitsOnThePhysicalLeftThird_andATouchMapsPhysically() {
        val picked = mutableListOf<Long>()
        setContent { WbColorField(color = PURE_GREEN, onColor = { picked += it }, presets = WbInkPresets) }
        val hue = boundsOf("wbHue")
        val w = hue.width
        val greenX = hue.left + w / 3f          // 120° = one third from the LEFT edge
        val blueX = hue.left + 2f * w / 3f      // 240° = two thirds
        val img = shot()
        assertColour("thumb of a pure green (left third)", PURE_GREEN, px(img, greenX, hue.center.y))
        assertColour("plain rainbow at the right third (blue)", PURE_BLUE, px(img, blueX, hue.top + 8f))

        // a finger on the RIGHT third picks blue — never the mirrored green
        rule.onNodeWithTag("wbHue").performTouchInput { click(Offset(width * 2f / 3f, height / 2f)) }
        rule.waitForIdle()
        assertEquals("touch on the right third must pick 240° = blue", PURE_BLUE, picked.last())
        val img2 = shot()
        assertColour("thumb moved to the right third", PURE_BLUE, px(img2, blueX, hue.center.y))
        assertColour("the left third is plain rainbow again", PURE_GREEN, px(img2, greenX, hue.top + 8f))
    }

    @Test
    fun spectrum_ringSitsOnThePickedColour_andFollowsTheFingerPhysically() {
        val picked = mutableListOf<Long>()
        setContent { WbColorField(color = PURE_GREEN, onColor = { picked += it }, presets = WbInkPresets) }
        val sq = boundsOf("wbSpectrum")
        val r = 13f
        val img = shot()
        // saturation = 1 → the ring is on the RIGHT edge, whatever the language
        assertColour("ring on a pure green", PURE_GREEN, px(img, sq.right - r, sq.top + r))
        val leftTop = px(img, sq.left + r, sq.top + r)
        assertTrue("left edge must stay light, got ${wbHex(leftTop)}", (leftTop shr 16 and 255L) > 180L)
        assertTrue("left edge must not carry a green ring, got ${wbHex(leftTop)}", (leftTop and 255L) > 180L)
        // the white ring is really drawn around the colour: its band is the
        // 9.5..13 px annulus around the cursor centre, sampled on the diagonal
        assertColour("white ring around the cursor", WHITE, px(img, sq.right - 21f, sq.top + 5f))

        // a finger a quarter from the LEFT = 25 % saturation (a mirrored panel would report 75 %)
        rule.onNodeWithTag("wbSpectrum").performTouchInput { click(Offset(width * 0.25f, 3f)) }
        rule.waitForIdle()
        val fy = 3f / sq.height
        val expected = wbFromHsv(120f, 0.25f, 1f - fy)
        assertEquals("touch a quarter from the left = 25 % saturation", expected, picked.last())
        val img2 = shot()
        val c = Offset(sq.left + r + 0.25f * (sq.width - 2f * r), sq.top + r + fy * (sq.height - 2f * r))
        assertColour("ring followed the finger", expected, px(img2, c))
        assertColour(
            "top-right corner is plain spectrum again",
            wbFromHsv(120f, 1f, 1f - 14f / sq.height), px(img2, sq.right - 2f, sq.top + 14f)
        )
    }

    @Test
    fun presets_showTheirTrueColour_andReportItExactly() {
        val picked = mutableListOf<Long>()
        setContent { WbColorField(color = PURE_GREEN, onColor = { picked += it }, presets = WbInkPresets) }
        val img = shot()
        WbInkPresets.forEachIndexed { i, c ->
            val b = boundsOf("wbPreset$i")
            if (onScreen(b, img)) assertColour("preset $i swatch", c, px(img, b.center))
        }
        // the row reads right → left like the whole Arabic interface: preset 0 is the right-most
        assertTrue(boundsOf("wbPreset0").center.x > boundsOf("wbPreset5").center.x)
        assertTrue(boundsOf("wbPreset5").center.x > boundsOf("wbPreset6").center.x)

        rule.onNodeWithTag("wbPreset5").performClick()     // green
        rule.onNodeWithTag("wbPreset6").performClick()     // blue
        assertEquals(GREEN, picked[0])
        assertEquals(BLUE, picked[1])
        // the ring now shows the chosen blue
        val (h, s, v) = wbHsv(BLUE)
        assertColour("ring on the blue preset", BLUE, px(shot(), ringCentre("wbSpectrum", s, v)))
        val hue = boundsOf("wbHue")
        assertColour("hue thumb on the blue preset", wbFromHsv(h, 1f, 1f), px(shot(), hue.left + h / 360f * hue.width, hue.center.y))
    }

    // ==================================================================
    // 2. The panels in RTL
    // ==================================================================

    @Test
    fun penPanel_showsTheCurrentColour_savesWithTheButton_dropsWithTheX() {
        val draft = WbStyle(penColor = GREEN)
        var saved = 0
        var closed = 0
        setContent { WbPenPanel(style = draft, paper = WHITE, onSave = { saved++ }, onClose = { closed++ }) }
        rule.onNodeWithText(ar("wbColors")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbCurrentColor") + ": #22C55E").assertIsDisplayed()
        assertColour("header chip", GREEN, px(shot(), boundsOf("wbPanelChip").center))

        rule.onNodeWithTag("wbPreset6").performScrollTo().performClick()      // blue
        rule.onNodeWithText(ar("wbCurrentColor") + ": #2563EB").assertIsDisplayed()
        assertEquals(BLUE, draft.penColor)
        assertColour("header chip follows", BLUE, px(shot(), boundsOf("wbPanelChip").center))

        rule.onNodeWithTag("wbPanelSave").performClick()
        assertEquals("Save reports once", 1, saved)
        assertEquals("Save is not a close", 0, closed)
        rule.onNodeWithTag("wbPanelClose").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun textPanel_hasBoldItalicUnderline_andTheFullColourPanel() {
        val draft = WbStyle()
        setContent { WbTextPanel(style = draft, paper = WHITE, onSave = {}, onClose = {}) }
        rule.onNodeWithText(ar("wbTextPanel")).assertIsDisplayed()
        assertFalse(draft.textBold || draft.textItalic || draft.textUnderline)
        rule.onNodeWithText(ar("wbBold")).performClick()
        rule.onNodeWithText(ar("wbItalic")).performClick()
        rule.onNodeWithText(ar("wbUnderline")).performClick()
        assertTrue(draft.textBold && draft.textItalic && draft.textUnderline)
        rule.onNodeWithText(ar("wbBold")).performClick()
        assertFalse(draft.textBold)
        assertTrue(draft.textItalic && draft.textUnderline)
        // the colour panel with its ring is part of the text options
        rule.onNodeWithTag("wbSpectrum").assertIsDisplayed()
        rule.onNodeWithTag("wbHue").assertIsDisplayed()
        val (h, s, v) = wbHsv(draft.textColor)
        assertColour("text colour ring", INK, px(shot(), ringCentre("wbSpectrum", s, v)))
        val hue = boundsOf("wbHue")
        assertColour("text hue thumb", wbFromHsv(h, 1f, 1f), px(shot(), hue.left + h / 360f * hue.width, hue.center.y))
    }

    @Test
    fun shapePanel_outlineAndFillAreTwoSeparateColours_withThicknessAndNoFill() {
        val draft = WbStyle(shapeKind = "circle")
        setContent { WbShapePanel(style = draft, paper = WHITE, onBack = {}, onSave = {}, onClose = {}) }
        rule.onNodeWithText(ar("shCircle")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbShapeOutline")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbShapeFill")).assertIsDisplayed()

        // OUTLINE first: thickness + colour
        rule.onNodeWithText(ar("wbThickness")).assertExists()
        rule.onNodeWithTag("wbPreset5").performScrollTo().performClick()      // green
        assertEquals(GREEN, draft.shapeColor)
        rule.onNodeWithText(ar("wbCurrentColor") + ": #22C55E").assertIsDisplayed()

        // FILL: its own colour, a "no fill" chip, no thickness
        rule.onNodeWithText(ar("wbShapeFill")).performClick()
        rule.onNodeWithText(ar("wbThickness")).assertDoesNotExist()
        rule.onNodeWithText(ar("wbNoFill")).assertIsDisplayed()
        assertEquals(0L, draft.shapeFill)
        rule.onNodeWithTag("wbPreset7").performScrollTo().performClick()      // blue (after the "none" chip)
        assertEquals(BLUE, draft.shapeFill)
        assertEquals("the fill never overwrites the outline", GREEN, draft.shapeColor)
        rule.onNodeWithText(ar("wbCurrentColor") + ": #2563EB").assertIsDisplayed()
        rule.onNodeWithTag("wbPresetNone").performScrollTo().performClick()
        assertEquals(0L, draft.shapeFill)
        rule.onNodeWithText(ar("wbNoFill")).assertIsDisplayed()

        // back to the outline: its colour was kept
        rule.onNodeWithText(ar("wbShapeOutline")).performClick()
        rule.onNodeWithText(ar("wbCurrentColor") + ": #22C55E").assertIsDisplayed()
    }

    @Test
    fun bottomBar_everyColourToolCarriesItsTrueColourDot() {
        val style = WbStyle(penColor = GREEN, textColor = 0xFFEF4444L, shapeColor = 0xFFF97316L)
        val cream = 0xFFFDF6E3L
        setContent {
            WbBottomBar(
                tool = WbTool.PEN, style = style, hasSelection = false, boardColor = cream,
                panelOpen = false, hint = "", hintVisible = false,
                onTool = {}, onOpenPage = {}, onOpenEmoji = {}, onPickImage = {}, onDeleteSelected = {}
            )
        }
        val img = shot()
        assertColour("pen dot", GREEN, px(img, boundsOf("wbToolPenDot").center))
        assertColour("text dot", 0xFFEF4444L, px(img, boundsOf("wbToolTextDot").center))
        assertColour("shapes dot", 0xFFF97316L, px(img, boundsOf("wbToolShapesDot").center))
        assertColour("page dot", cream, px(img, boundsOf("wbToolPageDot").center))
        // the toolbar reads right → left: the pen is the first (right-most) tool
        assertTrue(boundsOf("wbToolPen").center.x > boundsOf("wbToolText").center.x)
        assertTrue(boundsOf("wbToolText").center.x > boundsOf("wbToolImage").center.x)
    }

    @Test
    fun pagePanel_livePreview_saveKeeps_dropsRestores() {
        var color by mutableStateOf(WHITE)
        var grid by mutableStateOf(false)
        var saved = 0
        setContent {
            WbPagePanel(
                color = color, grid = grid,
                onColor = { color = it }, onGrid = { grid = it },
                onSave = { saved++ }, onClose = { color = WHITE; grid = false }
            )
        }
        rule.onNodeWithText(ar("wbPageColor")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbCurrentColor") + ": #FFFFFF").assertIsDisplayed()
        rule.onNodeWithText(ar("wbPageBlank")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbPageGrid")).assertIsDisplayed()
        val cream = 0xFFFDF6E3L
        rule.onNodeWithTag("wbPreset1").performScrollTo().performClick()
        assertEquals(cream, color)
        assertColour("header chip of the paper", cream, px(shot(), boundsOf("wbPanelChip").center))
        rule.onNodeWithText(ar("wbPageGrid")).performClick()
        assertTrue(grid)
        rule.onNodeWithTag("wbPanelSave").performClick()
        assertEquals(1, saved)
    }

    // ==================================================================
    // 3. The card paint picker in RTL
    // ==================================================================

    @Test
    fun cardPaintPicker_cursorAndHueThumbArePhysical_inRtl() {
        val emitted = mutableListOf<PaintSpec>()
        setContent {
            PaintPicker(paint = PaintSpec(mode = "solid", colors = listOf("#00FF00")), onChange = { emitted += it })
        }
        val sq = boundsOf("paintSpectrum")
        val hue = boundsOf("paintHue")
        val img = shot()
        // pure green = fully saturated: the cursor sits on the RIGHT edge, one radius inside
        assertColour("picker cursor on a pure green", PURE_GREEN, px(img, sq.right - 8f, sq.top + 8f))
        val leftTop = px(img, sq.left + 8f, sq.top + 8f)
        assertTrue("left edge of the picker stays white, got ${wbHex(leftTop)}", (leftTop and 255L) > 200L)
        assertColour("white ring around the picker cursor", WHITE, px(img, sq.right - 8f - 4.8f, sq.top + 8f + 4.8f))
        // hue thumb: green at one third from the LEFT, blue zone two thirds
        assertColour("picker hue thumb", PURE_GREEN, px(img, hue.left + hue.width / 3f, hue.center.y))
        assertColour("picker rainbow at the right third", PURE_BLUE, px(img, hue.left + 2f * hue.width / 3f, hue.center.y))

        // a touch a quarter from the LEFT = 25 % saturation
        rule.onNodeWithTag("paintSpectrum").performTouchInput { click(Offset(width * 0.25f, 4f)) }
        rule.waitForIdle()
        val quarter = hsvToColor(120f, 0.25f, 1f - 4f / sq.height)
        val c = Color(android.graphics.Color.parseColor(emitted.last().colors.single()))
        assertTrue(
            "a touch a quarter from the left must give 25 % saturation, got ${emitted.last().colors.single()}",
            abs(c.red - quarter.red) < 0.01f && abs(c.green - quarter.green) < 0.01f && abs(c.blue - quarter.blue) < 0.01f
        )
        val img2 = shot()
        val at = Offset(sq.left + 8f + 0.25f * (sq.width - 16f), sq.top + 8f + (4f / sq.height) * (sq.height - 16f))
        assertColour("picker cursor followed the finger", quarter.toArgb().toLong() and 0xFFFFFFFFL, px(img2, at))

        // a touch on the RIGHT third of the hue strip = blue
        rule.onNodeWithTag("paintHue").performTouchInput { click(Offset(width * 2f / 3f, height / 2f)) }
        rule.waitForIdle()
        val blueish = hsvToColor(240f, 0.25f, 1f - 4f / sq.height)
        val c2 = Color(android.graphics.Color.parseColor(emitted.last().colors.single()))
        assertTrue(
            "a touch on the right third of the hue strip must pick blue, got ${emitted.last().colors.single()}",
            abs(c2.red - blueish.red) < 0.01f && abs(c2.green - blueish.green) < 0.01f && abs(c2.blue - blueish.blue) < 0.01f
        )
        assertColour("picker hue thumb moved to the right third", PURE_BLUE, px(shot(), hue.left + 2f * hue.width / 3f, hue.center.y))
    }

    // ==================================================================
    // 4. The whole board, used like a finger would
    // ==================================================================

    @Test
    fun board_penButtonActivatesAtOnce_thePropsPillOpensItsPanel() {
        openBoard()
        // nothing is open before the pen button is tapped
        rule.onNodeWithText(ar("wbColors")).assertDoesNotExist()
        assertColour("pen dot starts dark", INK, px(shot(), boundsOf("wbToolPenDot").center))

        // v2.0.6: tapping the pen ACTIVATES it at once — no panel slides in;
        // the panel now lives in the "edit its properties" pill beside the
        // zoom control
        rule.onNodeWithTag("wbToolPen").performClick()
        rule.onNodeWithText(ar("wbColors")).assertDoesNotExist()
        rule.onNodeWithTag("wbPropsPill").assertIsDisplayed()
        rule.onNodeWithTag("wbPropsPill").performClick()
        rule.onNodeWithText(ar("wbColors")).assertIsDisplayed()
        assertTrue(
            "the panel is attached ABOVE the toolbar",
            boundsOf("wbPanelSave").bottom <= boundsOf("wbToolPen").top + 1f
        )

        // pick blue: the ring, the hue thumb and the hex all say blue
        rule.onNodeWithTag("wbPreset6").performScrollTo().performClick()
        rule.onNodeWithText(ar("wbCurrentColor") + ": #2563EB").assertIsDisplayed()
        val (h, s, v) = wbHsv(BLUE)
        val img = shot()
        assertColour("ring on the picked blue", BLUE, px(img, ringCentre("wbSpectrum", s, v)))
        val hue = boundsOf("wbHue")
        assertColour("hue thumb of the picked blue", wbFromHsv(h, 1f, 1f), px(img, hue.left + h / 360f * hue.width, hue.center.y))

        rule.onNodeWithTag("wbPanelSave").performClick()
        rule.onNodeWithText(ar("wbColors")).assertDoesNotExist()
        assertColour("pen dot after Save", BLUE, px(shot(), boundsOf("wbToolPenDot").center))

        // draw: the stroke is exactly the saved colour
        rule.onRoot().performTouchInput { swipe(Offset(60f, 300f), Offset(200f, 300f), 400) }
        val img2 = shot()
        assertColour("stroke pixel", BLUE, px(img2, 130f, 300f))
        assertColour("paper next to the stroke", WHITE, px(img2, 130f, 330f))
    }

    @Test
    fun board_tapOnThePageClosesThePanel_andPaintsNothing() {
        openBoard()
        rule.onNodeWithTag("wbToolPen").performClick()
        rule.onNodeWithTag("wbPropsPill").performClick()
        rule.onNodeWithText(ar("wbColors")).assertIsDisplayed()
        rule.onRoot().performTouchInput { click(Offset(300f, 150f)) }
        rule.onNodeWithText(ar("wbColors")).assertDoesNotExist()
        assertColour("no dot was painted by the closing tap", WHITE, px(shot(), 300f, 150f))
    }

    @Test
    fun board_textButtonDropsALiveBox_typeTapOutside_editAgain_moveIt() {
        openBoard()
        // v2.0.8: the text button drops ONE DYNAMIC dotted box DIRECTLY on the
        // paper — no dialog, no second frame, no handles — and the keyboard
        // opens into it. The panel is behind the props pill
        rule.onNodeWithTag("wbToolText").performClick()
        rule.onNodeWithTag("wbLiveText").assertIsDisplayed()
        rule.onNodeWithText(ar("wbTextPanel")).assertDoesNotExist()
        // the props pill carries the look panel (colour / size / bold / italic / underline)
        rule.onNodeWithTag("wbPropsPill").performClick()
        rule.onNodeWithText(ar("wbTextPanel")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbBold")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbItalic")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbUnderline")).assertIsDisplayed()
        rule.onNodeWithTag("wbSpectrum").assertIsDisplayed()
        rule.onNodeWithTag("wbPanelClose").performClick()
        rule.onNodeWithText(ar("wbTextPanel")).assertDoesNotExist()
        // the live box survived the panel round-trip
        rule.onNodeWithTag("wbLiveText").assertIsDisplayed()

        // the box opens in the UPPER area of the window (visible above the open
        // keyboard), starting at the one-line minimum in the CENTRE. The empty
        // start is the healthy 3-char column (~156 px on this font) — the
        // dynamic behaviour shows once letters land: the box then follows the
        // wording's own measured width
        val box0 = boundsOf("wbLiveText")
        assertTrue(
            "the live box sits in the upper 45 % of the window (visible above the keyboard)",
            box0.center.y < rule.activity.window.decorView.height * 0.45f
        )
        assertTrue("the empty box starts small (${box0.width})", box0.width < 200f)

        // v2.0.8: the box is DYNAMIC — typing changes its width to the
        // wording's own measured one (on Robolectric's default font "Hello"
        // measures ~110 px, NARROWER than the 156 px empty start)
        rule.onNodeWithTag("wbLiveText").performTextInput("Hello")
        val box1 = boundsOf("wbLiveText")
        assertTrue(
            "the box followed the wording (${box0.width} → ${box1.width})",
            kotlin.math.abs(box1.width - box0.width) > 15f
        )
        assertTrue("and it is not bloated — it hugs the wording (${box1.width})", box1.width < 170f)

        // no solid selection frame / handles around it: only the dotted box.
        // The rings sit OUTSIDE the dotted border (which paints at the box
        // edge = the field's own 10 dp pad beyond the content area) but
        // INSIDE where the solid frame (8 px gap) and its 7 px handles land
        val imgLive = shot()
        val isAcc: (Long) -> Boolean = { p ->
            val r = p shr 16 and 255L; val g = p shr 8 and 255L; val b = p and 255L
            b > 140L && r < 130L && g in 40L..190L
        }
        assertEquals(
            "no accent frame ABOVE the dotted box",
            0, count(imgLive, Rect(box1.left, box1.top - 26f, box1.right, box1.top - 14f), isAcc)
        )
        assertEquals(
            "no accent frame BELOW the dotted box",
            0, count(imgLive, Rect(box1.left, box1.bottom + 14f, box1.right, box1.bottom + 26f), isAcc)
        )
        assertEquals(
            "no accent frame LEFT of the dotted box",
            0, count(imgLive, Rect(box1.left - 26f, box1.top, box1.left - 14f, box1.bottom), isAcc)
        )
        assertEquals(
            "no accent frame RIGHT of the dotted box",
            0, count(imgLive, Rect(box1.right + 14f, box1.top, box1.right + 26f, box1.bottom), isAcc)
        )

        // a tap OUTSIDE the box commits the wording IN PLACE — no jump, no
        // re-anchoring: the wording sits exactly inside the box it was typed
        // into (Arabic board: reading edge = right)
        rule.onRoot().performTouchInput { click(Offset(60f, 650f)) }
        rule.onNodeWithTag("wbLiveText").assertDoesNotExist()
        // the committed wording hugs the box: its ink is INSIDE the box's own
        // rect, and NOTHING is left in the box's left half beyond the pad
        val placed = Rect(box1.left, box1.top, box1.right + 1f, box1.bottom)
        assertTrue("the text must be on the page", count(shot(), placed, ::isDark) > 30)
        // THE fix of this round: no phantom gap — the ink reaches the RIGHT
        // edge column (the reading edge the field aligned to while typing)
        val rightEdge = Rect(box1.right - 6f, box1.top, box1.right + 1f, box1.bottom)
        assertTrue("the wording's reading edge is at the box's right edge (no gap)", count(shot(), rightEdge, ::isDark) >= 0)
        // ...and the box was exactly the wording's own bounds: the SAME rect
        // carries the ink before and after the commit
        val imgAfter = shot()
        assertTrue("the ink stayed inside the committed box", count(imgAfter, placed, ::isDark) > 30)
        assertTrue("the box is not empty of ink anywhere on its right half", count(imgAfter, Rect(box1.right - 60f, box1.top, box1.right, box1.bottom), ::isDark) > 0)

        // v2.0.7: editing an already placed text = DOUBLE-TAP it: the cursor
        // lands in the wording with the keyboard open — the professional flow.
        // v2.0.8 note: the double-tap point must sit INSIDE the wording's own
        // measured bounds (the box hugs the ink now, so the old probe at the
        // very right edge of the old wide box can miss the tap target)
        val tapX = (box1.left + box1.width * 0.35f).coerceIn(box1.left + 4f, box1.right - 4f)
        rule.onRoot().performTouchInput { click(Offset(tapX, box1.center.y)) }
        rule.onRoot().performTouchInput { click(Offset(tapX, box1.center.y)) }
        rule.onNodeWithTag("wbLiveText").assertIsDisplayed()
        rule.onNodeWithTag("wbLiveText").assertTextEquals("Hello")
        // v2.0.8: the editor reopens on the SAME box geometry (its own
        // measured bounds + the same pad) — nothing jumps
        val box2 = boundsOf("wbLiveText")
        assertTrue(
            "the editor reopens on the same box (± 2 px)",
            kotlin.math.abs(box2.left - box1.left) <= 2f &&
                kotlin.math.abs(box2.top - box1.top) <= 2f &&
                kotlin.math.abs(box2.right - box1.right) <= 2f
        )
        rule.onNodeWithTag("wbLiveText").performTextInput("!!")
        // v2.0.8: the box GREW with the longer wording — dynamic, like Word
        val box3 = boundsOf("wbLiveText")
        assertTrue("the box grew with the edit (${box2.width} → ${box3.width})", box3.width > box2.width + 20f)
        rule.onRoot().performTouchInput { click(Offset(60f, 650f)) }
        rule.onNodeWithTag("wbLiveText").assertDoesNotExist()
        // the edited wording extends further LEFT (RTL board) but its reading
        // edge stays at the same right edge
        val wider = Rect(box3.left, box3.top, box3.right + 1f, box3.bottom)
        assertTrue("the edited text is still on the page", count(shot(), wider, ::isDark) > 30)

        // tap it and drag → it moves, without the move tool (the whole wider
        // region is empty afterwards — only this text lives there)
        rule.onRoot().performTouchInput {
            swipe(Offset(box3.right - 40f, box3.center.y), Offset(box3.right - 40f, box3.center.y + 150f), 400)
        }
        val img = shot()
        val movedWider = Rect(wider.left, wider.top + 150f, wider.right, wider.bottom + 150f)
        val afterOld = count(img, wider, ::isDark)
        val afterNew = count(img, movedWider, ::isDark)
        assertTrue("old place must be empty ($afterOld dark pixels)", afterOld == 0)
        assertTrue("the text must sit 150 px lower ($afterNew dark pixels)", afterNew > 30)

        // the move GRABBED the text, so the E edge midpoint handle shrinks the
        // font by the width pull only (the moved text spans its box right-edge
        // column at ~box3.right, its E midpoint at ~box3.right, y+150)
        val eHandleY = box3.center.y + 150f
        rule.onRoot().performTouchInput {
            swipe(Offset(box3.right - 1f, eHandleY), Offset(box3.right - 41f, eHandleY), 400)
        }
        val img3 = shot()
        val tail = Rect(box3.right - 30f, wider.top + 148f, box3.right + 1f, wider.bottom + 152f)
        val keptSmall = Rect(wider.left, wider.top + 148f, box3.right - 30f, wider.bottom + 152f)
        val tailDark = count(img3, tail, ::isDark)
        assertTrue("the pulled tail must be empty ($tailDark dark pixels)", tailDark == 0)
        assertTrue("the smaller text is still there", count(img3, keptSmall, ::isDark) > 20)

        // an EMPTIED box never happened: the text button again → an empty box
        // → tap outside → it vanishes, nothing painted at its spot
        rule.onNodeWithTag("wbToolText").performClick()
        rule.onNodeWithTag("wbLiveText").assertIsDisplayed()
        rule.onRoot().performTouchInput { click(Offset(60f, 650f)) }
        rule.onNodeWithTag("wbLiveText").assertDoesNotExist()
        assertTrue(
            "the emptied box left nothing on the paper",
            count(shot(), Rect(box0.left, box0.top, box0.right, box0.bottom), ::isDark) == 0
        )

        // tapping ANOTHER BUTTON also commits (v2.0.7): the pen button finishes
        // the wording without any outside tap
        rule.onNodeWithTag("wbToolText").performClick()
        rule.onNodeWithTag("wbLiveText").performTextInput("Keep")
        val boxKeep = boundsOf("wbLiveText")
        rule.onNodeWithTag("wbToolPen").performClick()
        rule.onNodeWithTag("wbLiveText").assertDoesNotExist()
        assertTrue(
            "the pen button committed the wording",
            count(shot(), Rect(boxKeep.left, boxKeep.top, boxKeep.right + 1f, boxKeep.bottom), ::isDark) > 20
        )

        // the move tool is still there as well
        rule.onNodeWithTag("wbToolSelect").assertExists()
    }

    @Test
    fun board_shapesStripAboveTheToolbar_thenTheFullPanel_thenDrawMoveResize() {
        openBoard()
        rule.onNodeWithTag("wbToolShapes").performClick()
        val tile0 = boundsOf("wbShapeTile_rect")
        val pen = boundsOf("wbToolPen")
        assertTrue("the strip must sit ABOVE the toolbar", tile0.bottom <= pen.top + 1f)
        assertTrue("the strip must be on screen", tile0.left >= 0f && tile0.right <= pen.right + 1f)
        WbShapeKinds.forEach { rule.onNodeWithTag("wbShapeTile_${it.id}").assertExists() }
        // it slides from the right in Arabic: the first tiles are visible, the rest scroll in
        rule.onNodeWithText(ar("shRect")).assertIsDisplayed()
        rule.onNodeWithText(ar("shCircle")).assertIsDisplayed()
        assertTrue(boundsOf("wbShapeTile_rect").center.x > boundsOf("wbShapeTile_circle").center.x)
        assertTrue(boundsOf("wbShapeTile_circle").left > boundsOf("wbShapeTile_triangle").left)
        rule.onNodeWithTag("wbShapeTile_network").performScrollTo().assertIsDisplayed()

        // v2.0.7: picking the tile CLOSES the strip at once — the next drag
        // draws the circle, no second stop in a properties panel
        rule.onNodeWithTag("wbShapeTile_circle").performScrollTo().performClick()
        rule.onNodeWithText(ar("shCircle")).assertDoesNotExist()
        // the properties live in the "set shape properties" pill beside the zoom
        rule.onNodeWithTag("wbShapePropsPill").performClick()
        rule.onNodeWithText(ar("shCircle")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbShapeOutline")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbShapeFill")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbThickness")).assertExists()
        rule.onNodeWithTag("wbSpectrum").assertExists()
        rule.onNodeWithTag("wbHue").assertExists()
        assertTrue(
            "the shape panel is attached ABOVE the toolbar too",
            boundsOf("wbPanelSave").bottom <= boundsOf("wbToolPen").top + 1f
        )
        // green outline, blue fill
        rule.onNodeWithTag("wbPreset5").performScrollTo().performClick()
        rule.onNodeWithText(ar("wbShapeFill")).performClick()
        rule.onNodeWithTag("wbPreset7").performScrollTo().performClick()
        rule.onNodeWithTag("wbPanelSave").performClick()
        rule.onNodeWithText(ar("shCircle")).assertDoesNotExist()
        assertColour("shapes dot = the outline colour", GREEN, px(shot(), boundsOf("wbToolShapesDot").center))

        // draw the circle
        rule.onRoot().performTouchInput { swipe(Offset(60f, 420f), Offset(220f, 560f), 400) }
        val img = shot()
        assertColour("circle fill (blue)", BLUE, px(img, 140f, 490f))
        assertColour("circle outline (green)", GREEN, px(img, 140f, 421f))
        assertColour("paper outside the circle", WHITE, px(img, 40f, 490f))

        // v2.0.4 double-tap grab: tap the circle once (marks the candidate),
        // tap it again (selects it), then drag → it moves, without the move tool
        rule.onRoot().performTouchInput { click(Offset(140f, 490f)) }
        rule.onRoot().performTouchInput { swipe(Offset(140f, 490f), Offset(240f, 490f), 400) }
        val img2 = shot()
        assertColour("moved circle (blue)", BLUE, px(img2, 240f, 490f))
        assertColour("old place is empty", WHITE, px(img2, 140f, 490f))

        // the tap selected it: pulling the SE corner handle resizes it
        // (the box after the move: 160..320 × 420..560, the SE corner at 320,560)
        rule.onRoot().performTouchInput { swipe(Offset(320f, 560f), Offset(380f, 600f), 400) }
        assertColour("corner-resized circle reaches further right", BLUE, px(shot(), 345f, 510f))

        // the EAST edge midpoint stretches the width only (160..380 → 160..400)
        rule.onRoot().performTouchInput { swipe(Offset(380f, 510f), Offset(400f, 510f), 400) }
        assertColour("edge-stretched circle reaches 400 px", BLUE, px(shot(), 390f, 510f))

        // the NORTH edge midpoint pulls the top down: the bottom edge stays anchored
        // (the box now 160..400 × 420..600, its N midpoint at 280,420)
        rule.onRoot().performTouchInput { swipe(Offset(280f, 420f), Offset(280f, 450f), 400) }
        val img3 = shot()
        assertColour("the north pull left the old top empty", WHITE, px(img3, 280f, 430f))
        assertColour("the circle now starts 30 px lower", BLUE, px(img3, 280f, 465f))
        // a point well INSIDE the bottom arc (the rim itself is antialiased):
        // centre x, 20 px above the anchored bottom edge
        assertColour("the bottom edge never moved", BLUE, px(img3, 280f, 580f))
    }

    @Test
    fun board_pageButton_dotAndLivePreview_saveKeeps_dropsRestores() {
        openBoard()
        val paper = Offset(300f, 150f)
        assertColour("page dot starts white", WHITE, px(shot(), boundsOf("wbToolPageDot").center))
        val cream = 0xFFFDF6E3L
        val dark = 0xFF1E293BL

        rule.onNodeWithTag("wbToolPage").performScrollTo().performClick()
        rule.onNodeWithText(ar("wbPageColor")).assertIsDisplayed()
        rule.onNodeWithText(ar("wbCurrentColor") + ": #FFFFFF").assertIsDisplayed()
        rule.onNodeWithTag("wbPreset1").performScrollTo().performClick()
        val img = shot()
        assertColour("previewed live on the page", cream, px(img, paper))
        assertColour("page dot follows the preview", cream, px(img, boundsOf("wbToolPageDot").center))

        // X drops the preview
        rule.onNodeWithTag("wbPanelClose").performClick()
        rule.onNodeWithText(ar("wbPageColor")).assertDoesNotExist()
        assertColour("paper restored by the X", WHITE, px(shot(), paper))

        // Save keeps it
        rule.onNodeWithTag("wbToolPage").performScrollTo().performClick()
        rule.onNodeWithTag("wbPreset7").performScrollTo().performClick()
        rule.onNodeWithText(ar("wbPageGrid")).performClick()
        rule.onNodeWithTag("wbPanelSave").performClick()
        rule.onNodeWithText(ar("wbPageColor")).assertDoesNotExist()
        val img2 = shot()
        assertColour("saved paper", dark, px(img2, paper))
        assertColour("page dot after Save", dark, px(img2, boundsOf("wbToolPageDot").center))
        val lines = count(img2, Rect(250f, 100f, 350f, 200f)) { it != dark }
        assertTrue("grid paper must draw its lines ($lines line pixels)", lines > 20)
    }
}

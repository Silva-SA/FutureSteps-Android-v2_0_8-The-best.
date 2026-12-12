package com.silvaai.futuresteps.ui.whiteboard

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeLabel
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.paint.hsvToColor
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Tool panels (v2.0.4) — attached sheets that slide in directly ABOVE the
// bottom bar, one per tool:
//
//   PEN          colour + thickness (opens when the pen button is tapped)
//   TEXT         bold / italic / underline + size + colour
//   SHAPES       the horizontally scrolling strip with the whole catalogue
//   SHAPE_STYLE  full colour panel of the chosen shape: outline / fill, thickness
//   EMOJI        the system-emoji picker: type / paste ANY emoji the keyboard
//                supports, with quick picks — it stamps on the page as a shape
//   ERASER       the eraser SIZE: slider + presets + a live ghost circle that
//                follows the finger over the strip (v2.0.4)
//   PAGE         paper colour + blank / grid style
//
// v2.0.4: every panel follows the app's APPEARANCE ENGINE — the theme's
// surface / line / text / accent colours and the app's font family — so the
// board's chrome reads as part of the app the user themed.
//
// COLOURS are stored as 0xAARRGGBB everywhere (see WbColor.kt) and the colour
// field below draws + reads PHYSICAL coordinates only — x = 0 is the LEFT edge
// in every language — so an RTL language can never mirror it.
// ---------------------------------------------------------------------------

/** The panel currently attached above the bottom bar (null = none). */
internal enum class WbPanel { PEN, TEXT, SHAPES, SHAPE_STYLE, EMOJI, ERASER, PAGE }

/** Which colour of a shape the style panel edits. */
internal enum class WbShapeTarget { OUTLINE, FILL }

/** the colour the fill editor starts from when the shape has no fill yet */
internal val WB_FILL_SEED: Long = 0xFF94A3B8L

// ---------------------------------------------------------------------------
// Theme-aware chrome (v2.0.4): the panel / bar sheets are painted from the
// ACTIVE appearance engine — surface gradients, hairlines and text colours —
// instead of the fixed light chrome of v2.0.3.
// ---------------------------------------------------------------------------

/** chrome look of the panels + the bar, derived from the active theme. */
@Composable
internal fun wbChromeBrush(): Brush {
    val th = LocalFsEnv.current.theme
    return Brush.verticalGradient(listOf(th.surface2, th.surface))
}

@Composable
internal fun wbChromeLine(): Color = LocalFsEnv.current.theme.line

@Composable
internal fun wbSheetText(): Color = LocalFsEnv.current.theme.text

@Composable
internal fun wbSheetDim(): Color = LocalFsEnv.current.theme.textDim

internal val WbChromeShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

@Composable
private fun wbAccentBrush(): Brush {
    val th = LocalFsEnv.current.theme
    return Brush.verticalGradient(listOf(th.accentHi, th.accent))
}

@Composable
private fun wbNeutralBrush(): Brush {
    val th = LocalFsEnv.current.theme
    return if (th.isDark) Brush.verticalGradient(listOf(Color(0x29FFFFFF), Color(0x0DFFFFFF)))
    else Brush.verticalGradient(listOf(Color(0x14000000), Color(0x0D000000)))
}

@Composable
private fun wbSliderColors() = SliderDefaults.colors(
    thumbColor = LocalFsEnv.current.theme.accent,
    activeTrackColor = LocalFsEnv.current.theme.accent,
    inactiveTrackColor = if (LocalFsEnv.current.theme.isDark) Color(0x33FFFFFF) else Color(0x22000000)
)

// ---------------------------------------------------------------------------
// Panel frame: pinned header (colour chip, title, hex, X) + scrollable body +
// pinned save button. It never covers more than 62 % of the screen height, so
// the page stays visible above it.
// ---------------------------------------------------------------------------

@Composable
internal fun WbToolPanelFrame(
    title: String,
    icon: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    chip: Color? = null,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onSave: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val env = LocalFsEnv.current
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.62f).dp
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = maxH)
            .clip(WbChromeShape)
            .background(wbChromeBrush())
            .border(1.dp, wbChromeLine(), WbChromeShape)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leading != null) leading()
            if (chip != null) WbColorChip(chip, Modifier.size(22.dp).testTag("wbPanelChip"))
            FsIcon(icon, size = 15.dp, tint = env.theme.accent)
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 14.sp),
                    color = wbSheetText(),
                    maxLines = 1
                )
                if (subtitle != null) WbCaption(subtitle)
            }
            ChromeButton(onClick = onClose, variant = ChromeVariant.IconSmall, modifier = Modifier.testTag("wbPanelClose")) {
                FsIcon("x", size = 14.dp)
            }
        }
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
        if (onSave != null) {
            ChromeButton(
                onClick = onSave,
                capsule = true,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp).testTag("wbPanelSave")
            ) {
                FsIcon("check", size = 16.dp, tint = Color.White)
                ChromeLabel(t("save"), capsule = true)
            }
        }
    }
}

@Composable
internal fun WbCaption(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val env = LocalFsEnv.current
    Text(
        text,
        modifier,
        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.5.sp),
        color = if (color == Color.Unspecified) wbSheetDim() else color
    )
}

@Composable
private fun WbLabel(text: String, modifier: Modifier = Modifier) {
    val env = LocalFsEnv.current
    Text(
        text,
        modifier,
        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp),
        color = wbSheetText(),
        maxLines = 1
    )
}

/** a round colour swatch (null = the "no fill" disc: white with a red slash). */
@Composable
internal fun WbColorChip(color: Color?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .border(1.5.dp, Color(0x33000000), CircleShape)
            .drawBehind {
                if (color != null) {
                    drawCircle(color)
                } else {
                    drawCircle(Color.White)
                    drawLine(
                        Color(0xFFEF4444),
                        Offset(size.width * 0.22f, size.height * 0.78f),
                        Offset(size.width * 0.78f, size.height * 0.22f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
    )
}

// ---------------------------------------------------------------------------
// Colour field: spectrum square + hue strip + presets, with a ring that always
// shows WHERE the current colour sits and WHICH colour it is.
// ---------------------------------------------------------------------------

/**
 * @param color        the current colour (0xAARRGGBB)
 * @param presets      quick colours, drawn in their true colour
 * @param noneSelected true while "no fill" is active (shape fill only)
 * @param noneSeed     the colour the field falls back to while "no fill" is active
 */
@Composable
internal fun WbColorField(
    color: Long,
    onColor: (Long) -> Unit,
    presets: List<Long>,
    modifier: Modifier = Modifier,
    spectrumHeight: Dp = 118.dp,
    noneSelected: Boolean = false,
    onNone: (() -> Unit)? = null,
    noneSeed: Long = color
) {
    // seeded ONCE from the colour the panel opened with; the hue / saturation /
    // brightness state then owns the values and a preset re-seeds them
    // explicitly — so the ring never jumps back mid-drag
    val seed = remember { wbHsv(color) }
    var hue by remember { mutableFloatStateOf(seed.first) }
    var sat by remember { mutableFloatStateOf(seed.second) }
    var bri by remember { mutableFloatStateOf(seed.third) }

    fun commit(h: Float, s: Float, v: Float) {
        hue = h
        sat = s
        bri = v
        onColor(wbFromHsv(h, s, v))
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WbSpectrumSquare(hue, sat, bri, spectrumHeight) { s, v -> commit(hue, s, v) }
        WbHueStrip(hue, sat, bri) { h ->
            // a grey or very dark colour shows almost no hue: lifting the hue
            // alone would leave the colour looking unchanged, so bring the
            // saturation and the brightness up until the chosen hue shows
            commit(h, if (sat < 0.15f) 1f else sat, if (bri < 0.35f) 1f else bri)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onNone != null) {
                WbPresetRing(selected = noneSelected, swatch = null, tag = "wbPresetNone") {
                    val (h, s, v) = wbHsv(noneSeed)
                    hue = h
                    sat = s
                    bri = v
                    onNone()
                }
            }
            presets.forEachIndexed { i, p ->
                WbPresetRing(
                    selected = !noneSelected && p == color,
                    swatch = Color(p),
                    tag = if (onNone != null) "wbPreset${i + 1}" else "wbPreset$i"
                ) {
                    // a preset also re-seeds the field, so a later spectrum
                    // drag starts from THIS colour
                    val (h, s, v) = wbHsv(p)
                    hue = h
                    sat = s
                    bri = v
                    onColor(p)
                }
            }
        }
    }
}

/** One preset: 28dp swatch inside a ring that marks the selected preset. */
@Composable
private fun WbPresetRing(selected: Boolean, swatch: Color?, tag: String, onClick: () -> Unit) {
    val accent = LocalFsEnv.current.theme.accent
    val ringColor = if (LocalFsEnv.current.theme.isDark) Color(0x33FFFFFF) else Color(0x22000000)
    Box(
        Modifier
            .size(36.dp)
            .testTag(tag)
            .clip(CircleShape)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) accent else ringColor,
                shape = CircleShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (swatch != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, Color(0x1F000000), CircleShape)
            )
        } else {
            WbColorChip(null, Modifier.fillMaxSize())
        }
    }
}

/** Follows the finger from the very first touch: reports PHYSICAL x / y fractions of its box. */
private fun Modifier.wbFollowFinger(onFraction: (fx: Float, fy: Float) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            // pointer positions are PHYSICAL pixels of this box: x = 0 is its left edge
            val w = size.width.toFloat().coerceAtLeast(1f)
            val h = size.height.toFloat().coerceAtLeast(1f)
            onFraction(down.position.x / w, down.position.y / h)
            while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.firstOrNull { it.pressed } ?: break
                onFraction(pressed.position.x / w, pressed.position.y / h)
                pressed.consume()
            }
        }
    }

/** saturation × brightness square. White sits on the LEFT edge, black at the bottom — in every language. */
@Composable
private fun WbSpectrumSquare(hue: Float, sat: Float, bri: Float, height: Dp, onPick: (Float, Float) -> Unit) {
    val current = Color(wbFromHsv(hue, sat, bri))
    val border = if (LocalFsEnv.current.theme.isDark) Color(0x33FFFFFF) else Color(0x33000000)
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .testTag("wbSpectrum")
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .wbFollowFinger { fx, fy ->
                val (s, v) = svFromFraction(fx, fy)
                onPick(s, v)
            }
            .drawBehind {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.White, hsvToColor(hue, 1f, 1f)), startX = 0f, endX = size.width
                    )
                )
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = size.height))
            }
    ) {
        // the current-colour ring: dark halo + white ring + the colour itself,
        // kept inside the square so it is never cut by the rounded corners
        Canvas(Modifier.matchParentSize()) {
            val r = 13.dp.toPx()
            val (fx, fy) = fractionFromSv(sat, bri)
            val c = Offset(
                r + fx * (size.width - 2f * r).coerceAtLeast(0f),
                r + fy * (size.height - 2f * r).coerceAtLeast(0f)
            )
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = r + 2.dp.toPx(), center = c)
            drawCircle(Color.White, radius = r, center = c)
            drawCircle(current, radius = r - 3.5.dp.toPx(), center = c)
        }
    }
}

/** hue strip 0..360°, red on the LEFT edge, with a thumb filled with the exact hue. */
@Composable
private fun WbHueStrip(hue: Float, sat: Float, bri: Float, onChange: (Float) -> Unit) {
    val border = if (LocalFsEnv.current.theme.isDark) Color(0x33FFFFFF) else Color(0x33000000)
    Box(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .testTag("wbHue")
            .wbFollowFinger { fx, _ -> onChange(hueFromFraction(fx)) }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(24.dp)
                .align(Alignment.Center)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, border, RoundedCornerShape(12.dp))
                .drawBehind {
                    drawRect(
                        Brush.horizontalGradient(
                            (0..360 step 30).map { hsvToColor(it.toFloat(), 1f, 1f) },
                            startX = 0f, endX = size.width
                        )
                    )
                }
        )
        Canvas(Modifier.matchParentSize()) {
            val r = 12.dp.toPx()
            // exactly over the rainbow colour of this hue — red = LEFT edge in
            // every language, blue two thirds to the right
            val cx = fractionFromHue(hue) * size.width
            val c = Offset(cx, size.height / 2f)
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = r + 2.dp.toPx(), center = c)
            drawCircle(Color.White, radius = r, center = c)
            drawCircle(hsvToColor(hue, 1f, 1f), radius = r - 3.5.dp.toPx(), center = c)
        }
    }
}

// ---------------------------------------------------------------------------
// Thickness row: label + value, slider, and the line EXACTLY as it lands on
// the page (value × density pixels) over a swatch of the paper colour.
// ---------------------------------------------------------------------------

@Composable
internal fun WbThicknessRow(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Long,
    paper: Long,
    onValue: (Float) -> Unit
) {
    val env = LocalFsEnv.current
    val density = LocalDensity.current.density
    val px = (value * density).coerceAtLeast(1f)
    // a white / light ink would vanish on light paper: underline it faintly
    val lightInk = wbLuminance(color) > 0.8f && wbLuminance(paper) > 0.5f
    val border = if (env.theme.isDark) Color(0x2EFFFFFF) else Color(0x1F000000)
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WbLabel(t("wbThickness"))
            Text(
                value.roundToInt().toString(),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 12.sp),
                color = env.theme.accent
            )
        }
        Slider(value = value, onValueChange = onValue, valueRange = range, colors = wbSliderColors())
        Box(
            Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(paper))
                .border(1.dp, border, RoundedCornerShape(9.dp))
                .drawBehind {
                    val y = size.height / 2f
                    val x0 = 14.dp.toPx()
                    val x1 = size.width - 14.dp.toPx()
                    if (lightInk) {
                        drawLine(Color(0x4D000000), Offset(x0, y), Offset(x1, y), strokeWidth = px + 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                    drawLine(Color(color), Offset(x0, y), Offset(x1, y), strokeWidth = px, cap = StrokeCap.Round)
                }
        )
    }
}

// ---------------------------------------------------------------------------
// Text style row: bold / italic / underline chips + size slider + a preview in
// the REAL size and the REAL system face the board paints with.
// ---------------------------------------------------------------------------

@Composable
internal fun WbTextStyleRow(style: WbStyle, paper: Long) {
    val env = LocalFsEnv.current
    // board text sizes are RAW pixels: divide by the user's font-scale so the
    // preview on screen is exactly the size that will land on the page
    val fontScale = LocalDensity.current.fontScale
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WbStyleChip(t("wbBold"), style.textBold) { style.textBold = it }
            WbStyleChip(t("wbItalic"), style.textItalic, italic = true) { style.textItalic = it }
            WbStyleChip(t("wbUnderline"), style.textUnderline, underline = true) { style.textUnderline = it }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WbLabel(t("wbTextSize"))
            Text(
                style.textSize.roundToInt().toString(),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 12.sp),
                color = env.theme.accent
            )
        }
        Slider(
            value = style.textSize,
            onValueChange = { style.textSize = it },
            valueRange = 18f..120f,
            colors = wbSliderColors()
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(paper))
                .border(1.dp, if (env.theme.isDark) Color(0x2EFFFFFF) else Color(0x1F000000), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Text(
                "Aa أبجد 123",
                color = Color(style.textColor),
                style = TextStyle(
                    // the SAME system face the board paints with (Typeface.DEFAULT)
                    fontFamily = FontFamily.Default,
                    fontWeight = if (style.textBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (style.textItalic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (style.textUnderline) TextDecoration.Underline else null,
                    fontSize = (style.textSize / fontScale).sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun RowScope.WbStyleChip(
    label: String,
    on: Boolean,
    italic: Boolean = false,
    underline: Boolean = false,
    onClick: (Boolean) -> Unit
) {
    val env = LocalFsEnv.current
    val shape = RoundedCornerShape(11.dp)
    Box(
        Modifier
            .weight(1f)
            .height(38.dp)
            .clip(shape)
            .background(if (on) env.theme.accent else if (env.theme.isDark) Color(0x29FFFFFF) else Color(0x14000000))
            .border(1.dp, if (on) Color(0x66FFFFFF) else wbChromeLine(), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick(!on) },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = TextStyle(
                fontFamily = baseFamily(env),
                fontWeight = if (on) FontWeight.Black else FontWeight.Bold,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (underline) TextDecoration.Underline else null,
                fontSize = 12.sp
            ),
            color = if (on) Color.White else wbSheetText(),
            maxLines = 1
        )
    }
}

// ---------------------------------------------------------------------------
// Shape previews — drawn by the engine itself, so they always match the page
// ---------------------------------------------------------------------------

/** vector preview of one catalogue shape (the tiles of the strip) */
@Composable
internal fun WbShapeIcon(kind: String, tint: Color, modifier: Modifier = Modifier, strokeDp: Float = 1.8f, emoji: String = "") {
    val density = LocalDensity.current.density
    val paint = remember(tint, strokeDp, density) {
        wbStrokePaint(tint.toArgb().toLong() and 0xFFFFFFFFL, strokeDp * density)
    }
    Canvas(modifier) {
        val inset = strokeDp * density / 2f + 0.5f
        WbRender.drawShapePreview(
            drawContext.canvas.nativeCanvas, kind,
            RectF(inset, inset, size.width - inset, size.height - inset), paint, null, emoji
        )
    }
}

/** the shape with its real outline width, outline colour and fill (panel header) */
@Composable
internal fun WbShapeLivePreview(
    kind: String,
    color: Long,
    width: Float,
    fill: Long,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val stroke = remember(color, width, density) { wbStrokePaint(color, width * density) }
    val fillPaint = remember(fill) { if (fill != 0L) wbFillPaint(fill) else null }
    Canvas(modifier) {
        val inset = width * density / 2f + 1f
        WbRender.drawShapePreview(
            drawContext.canvas.nativeCanvas, kind,
            RectF(inset, inset, size.width - inset, size.height - inset), stroke, fillPaint
        )
    }
}

// ---------------------------------------------------------------------------
// The panels
// ---------------------------------------------------------------------------

/** PEN: colour (with the ring) + thickness, saved by an explicit button. */
@Composable
internal fun WbPenPanel(style: WbStyle, paper: Long, onSave: () -> Unit, onClose: () -> Unit) {
    WbToolPanelFrame(
        title = t("wbColors"),
        icon = "pencil",
        onClose = onClose,
        onSave = onSave,
        chip = Color(style.penColor),
        subtitle = t("wbCurrentColor") + ": " + wbHex(style.penColor)
    ) {
        WbColorField(color = style.penColor, onColor = { style.penColor = it }, presets = WbInkPresets)
        WbThicknessRow(
            value = style.penWidth, range = 2f..40f,
            color = style.penColor, paper = paper, onValue = { style.penWidth = it }
        )
    }
}

/** TEXT: bold / italic / underline + size + colour, saved by an explicit button. */
@Composable
internal fun WbTextPanel(style: WbStyle, paper: Long, onSave: () -> Unit, onClose: () -> Unit) {
    WbToolPanelFrame(
        title = t("wbTextPanel"),
        icon = "type",
        onClose = onClose,
        onSave = onSave,
        chip = Color(style.textColor),
        subtitle = t("wbCurrentColor") + ": " + wbHex(style.textColor)
    ) {
        WbTextStyleRow(style, paper)
        WbColorField(
            color = style.textColor, onColor = { style.textColor = it },
            presets = WbInkPresets, spectrumHeight = 104.dp
        )
        WbCaption(t("wbHintText"))
    }
}

/** SHAPES: the sliding secondary strip with every shape of the catalogue. */
@Composable
internal fun WbShapeStrip(
    selected: String,
    onPick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val env = LocalFsEnv.current
    // one chrome sheet like the other panels: the X stays pinned at the outer
    // end, only the tiles scroll (in RTL the strip starts from the right)
    Row(
        modifier
            .fillMaxWidth()
            .clip(WbChromeShape)
            .background(wbChromeBrush())
            .border(1.dp, wbChromeLine(), WbChromeShape)
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChromeButton(onClick = onClose, variant = ChromeVariant.IconSmall) {
            FsIcon("x", size = 14.dp)
        }
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        WbShapeKinds.forEach { kind ->
            val on = kind.id == selected
            val shape = RoundedCornerShape(13.dp)
            Column(
                Modifier
                    .width(76.dp)
                    .testTag("wbShapeTile_${kind.id}")
                    .clip(shape)
                    .background(if (on) wbAccentBrush() else wbNeutralBrush())
                    .border(1.dp, if (on) Color(0x66FFFFFF) else wbChromeLine(), shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onPick(kind.id) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                WbShapeIcon(kind.id, if (on) Color.White else wbSheetText(), Modifier.size(30.dp))
                Text(
                    t(kind.labelKey),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 9.sp),
                    color = if (on) Color.White else wbSheetDim(),
                    maxLines = 1
                )
            }
        }
        // v2.0.4: the system-emoji entry — opens the emoji picker panel
        val emojiOn = selected == "emoji"
        val eshape = RoundedCornerShape(13.dp)
        Column(
            Modifier
                .width(76.dp)
                .testTag("wbShapeTile_emoji")
                .clip(eshape)
                .background(if (emojiOn) wbAccentBrush() else wbNeutralBrush())
                .border(1.dp, if (emojiOn) Color(0x66FFFFFF) else wbChromeLine(), eshape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onPick("emoji") }
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                "😀",
                fontSize = 24.sp,
                maxLines = 1
            )
            Text(
                t("shEmoji"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 9.sp),
                color = if (emojiOn) Color.White else wbSheetDim(),
                maxLines = 1
            )
        }
        }
    }
}

/**
 * SHAPE_STYLE: shown right after a shape was picked in the strip. Live preview,
 * then whether the colour is for the OUTLINE or the FILL of the shape, the
 * outline thickness, and the full colour panel with its ring and presets.
 */
@Composable
internal fun WbShapePanel(
    style: WbStyle,
    paper: Long,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var target by remember { mutableStateOf(WbShapeTarget.OUTLINE) }
    val kindLabel = WbShapeKinds.firstOrNull { it.id == style.shapeKind }?.labelKey ?: "shRect"
    val hasFill = style.shapeFill != 0L
    val chipColor = when {
        target == WbShapeTarget.OUTLINE -> Color(style.shapeColor)
        hasFill -> Color(style.shapeFill)
        else -> null
    }
    val subtitle = when {
        target == WbShapeTarget.OUTLINE -> t("wbCurrentColor") + ": " + wbHex(style.shapeColor)
        hasFill -> t("wbCurrentColor") + ": " + wbHex(style.shapeFill)
        else -> t("wbNoFill")
    }
    WbToolPanelFrame(
        title = t(kindLabel),
        icon = "layout-grid",
        onClose = onClose,
        onSave = onSave,
        chip = chipColor,
        subtitle = subtitle,
        leading = {
            // back to the shapes strip (the arrow follows the reading direction)
            ChromeButton(onClick = onBack, variant = ChromeVariant.IconSmall) {
                FsIcon(if (rtl) "arrow-right" else "arrow-left", size = 14.dp)
            }
        }
    ) {
        // live preview: exactly what will land on the page
        Box(
            Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(paper))
                .border(1.dp, wbChromeLine(), RoundedCornerShape(14.dp))
                .padding(8.dp)
        ) {
            WbShapeLivePreview(
                style.shapeKind, style.shapeColor, style.shapeWidth, style.shapeFill,
                Modifier.fillMaxSize()
            )
        }
        // which colour of the shape is being edited
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WbTargetChip(t("wbShapeOutline"), target == WbShapeTarget.OUTLINE, Color(style.shapeColor)) {
                target = WbShapeTarget.OUTLINE
            }
            WbTargetChip(t("wbShapeFill"), target == WbShapeTarget.FILL, if (hasFill) Color(style.shapeFill) else null) {
                target = WbShapeTarget.FILL
            }
        }
        key(target) {
            if (target == WbShapeTarget.OUTLINE) {
                WbThicknessRow(
                    value = style.shapeWidth, range = 2f..30f,
                    color = style.shapeColor, paper = paper, onValue = { style.shapeWidth = it }
                )
                WbColorField(
                    color = style.shapeColor, onColor = { style.shapeColor = it },
                    presets = WbInkPresets, spectrumHeight = 104.dp
                )
            } else {
                WbColorField(
                    color = if (hasFill) style.shapeFill else WB_FILL_SEED,
                    onColor = { style.shapeFill = it },
                    presets = WbInkPresets,
                    spectrumHeight = 104.dp,
                    noneSelected = !hasFill,
                    onNone = { style.shapeFill = 0L },
                    noneSeed = WB_FILL_SEED
                )
            }
        }
    }
}

@Composable
private fun RowScope.WbTargetChip(label: String, selected: Boolean, dot: Color?, onClick: () -> Unit) {
    val env = LocalFsEnv.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .weight(1f)
            .height(40.dp)
            .clip(shape)
            .background(if (selected) env.theme.accent else if (env.theme.isDark) Color(0x29FFFFFF) else Color(0x14000000))
            .border(1.dp, if (selected) Color(0x66FFFFFF) else wbChromeLine(), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WbColorChip(dot, Modifier.size(18.dp))
        Text(
            label,
            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp),
            color = if (selected) Color.White else wbSheetText(),
            maxLines = 1
        )
    }
}

// ---------------------------------------------------------------------------
// EMOJI picker (v2.0.4) — the board accepts EVERY emoji the system keyboard
// carries: type or paste it into the field (the system keyboard's own emoji
// key), or tap one of the quick picks. The picked emoji stamps on the page as
// a shape: tap to place at the default size, drag for a bigger / smaller one.
// ---------------------------------------------------------------------------

private val WbEmojiQuickPicks = listOf(
    "😀", "😁", "😂", "🥹", "😍", "🤔", "😎", "🥳", "😴", "🤩",
    "👍", "👏", "🙏", "💪", "✌️", "👋", "🤝", "❤️", "🔥", "⭐",
    "🌱", "🌸", "🌳", "☀️", "🌙", "⚡", "🌧️", "🌈", "❄️", "🌊",
    "🍎", "🍕", "☕", "⚽", "🎯", "🏆", "🚗", "✈️", "🏠", "💡",
    "📚", "✏️", "📌", "🔒", "🔑", "⏰", "📅", "💰", "📈", "🎵"
)

@Composable
internal fun WbEmojiPanel(
    picked: String,
    onPick: (String) -> Unit,
    onClose: () -> Unit
) {
    val env = LocalFsEnv.current
    var draft by remember { mutableStateOf(picked) }
    WbToolPanelFrame(
        title = t("shEmoji"),
        icon = "sparkles",
        onClose = onClose,
        subtitle = t("wbEmojiHint")
    ) {
        // the picked emoji, drawn exactly like the board draws it
        Box(
            Modifier
                .fillMaxWidth()
                .height(84.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(draft.ifEmpty { "😀" }, fontSize = 52.sp, maxLines = 1)
        }
        // free entry: ANY emoji the system keyboard supports (its own emoji
        // key, paste, multi-codepoint ZWJ sequences, flags …)
        WbStyledEmojiField(
            value = draft,
            onValueChange = { draft = it.takeLast(12) }
        )
        // quick picks, in the theme's sheet colours
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(10),
            modifier = Modifier.fillMaxWidth().height(168.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(WbEmojiQuickPicks.size) { i ->
                val e = WbEmojiQuickPicks[i]
                val on = e == draft
                Box(
                    Modifier
                        .testTag("wbEmoji_$i")
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (on) env.theme.accent.copy(alpha = 0.28f) else Color.Transparent)
                        .border(1.dp, if (on) env.theme.accent else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { draft = e }
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(e, fontSize = 20.sp, maxLines = 1)
                }
            }
        }
        ChromeButton(
            onClick = { onPick(draft.ifEmpty { "😀" }) },
            capsule = true,
            modifier = Modifier.fillMaxWidth().testTag("wbEmojiUse")
        ) {
            FsIcon("check", size = 16.dp, tint = Color.White)
            ChromeLabel(t("wbEmojiUse"), capsule = true)
        }
    }
}

/** one-line field for the emoji: the system keyboard supplies the rest. */
@Composable
private fun WbStyledEmojiField(value: String, onValueChange: (String) -> Unit) {
    val env = LocalFsEnv.current
    val shape = RoundedCornerShape(12.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (env.theme.isDark) Color(0x52000000) else Color(0x14000000), shape)
            .border(1.dp, env.theme.accent.copy(alpha = 0.6f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        textStyle = TextStyle(
            fontFamily = baseFamily(env),
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = wbSheetText()
        ),
        singleLine = true,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(env.theme.accent),
        decorationBox = { inner ->
            if (value.isEmpty()) {
                Text(
                    t("wbEmojiPlaceholder"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    color = wbSheetDim(),
                    maxLines = 1
                )
            }
            inner()
        }
    )
}

// ---------------------------------------------------------------------------
// ERASER panel (v2.0.4) — the SIZE of the eraser: a slider from a tiny 6 px
// dot to a huge 300 px blob, four preset chips, and a live preview circle that
// GROWS / SHRINKS under the finger while the strip is touched (the same circle
// that follows the eraser on the page while rubbing).
// ---------------------------------------------------------------------------

@Composable
internal fun WbEraserPanel(
    radius: Float,
    onRadius: (Float) -> Unit,
    onClose: () -> Unit
) {
    val env = LocalFsEnv.current
    val density = LocalDensity.current.density
    WbToolPanelFrame(
        title = t("wbEraser"),
        icon = "droplets",
        onClose = onClose,
        subtitle = t("wbEraserSizeHint")
    ) {
        // the live circle: the EXACT disc the eraser cuts with, in the real
        // on-screen scale (radius × density), centred in its box
        Box(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x0F000000))
                .border(1.dp, wbChromeLine(), RoundedCornerShape(14.dp))
                .drawBehind {
                    val r = (radius * density).coerceAtMost(size.minDimension / 2f)
                    drawCircle(
                        Color(0xFFEF4444).copy(alpha = 0.18f),
                        radius = r,
                        center = Offset(size.width / 2f, size.height / 2f)
                    )
                    drawCircle(
                        Color(0xFFEF4444).copy(alpha = 0.85f),
                        radius = r,
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())
                    )
                },
            contentAlignment = Alignment.Center
        ) {}
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WbLabel(t("wbEraserSize"))
            Text(
                radius.roundToInt().toString(),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 12.sp),
                color = env.theme.accent
            )
        }
        Slider(
            value = radius,
            onValueChange = onRadius,
            valueRange = 6f..300f,
            colors = wbSliderColors()
        )
        // size presets: from a pin-point to a page-wiper
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WbEraserPreset("6", radius, 6f, onRadius)
            WbEraserPreset("24", radius, 24f, onRadius)
            WbEraserPreset("60", radius, 60f, onRadius)
            WbEraserPreset("140", radius, 140f, onRadius)
            WbEraserPreset("300", radius, 300f, onRadius)
        }
    }
}

@Composable
private fun RowScope.WbEraserPreset(label: String, current: Float, value: Float, onPick: (Float) -> Unit) {
    val env = LocalFsEnv.current
    val on = (current - value).let { kotlin.math.abs(it) < 1f }
    val shape = RoundedCornerShape(11.dp)
    Box(
        Modifier
            .weight(1f)
            .height(38.dp)
            .clip(shape)
            .background(if (on) env.theme.accent else if (env.theme.isDark) Color(0x29FFFFFF) else Color(0x14000000))
            .border(1.dp, if (on) Color(0x66FFFFFF) else wbChromeLine(), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onPick(value) },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp),
            color = if (on) Color.White else wbSheetText(),
            maxLines = 1
        )
    }
}

/** PAGE: paper colour (live preview on the page behind) + blank / grid style. */
@Composable
internal fun WbPagePanel(
    color: Long,
    grid: Boolean,
    onColor: (Long) -> Unit,
    onGrid: (Boolean) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit
) {
    WbToolPanelFrame(
        title = t("wbPageColor"),
        icon = "whiteboard",
        onClose = onClose,
        onSave = onSave,
        chip = Color(color),
        subtitle = t("wbCurrentColor") + ": " + wbHex(color)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WbPageStyleChip(!grid, t("wbPageBlank"), color, false) { onGrid(false) }
            WbPageStyleChip(grid, t("wbPageGrid"), color, true) { onGrid(true) }
        }
        WbColorField(color = color, onColor = onColor, presets = WbPagePresets, spectrumHeight = 104.dp)
        WbCaption(t("wbPagePreviewHint"))
    }
}

/** one page-style chip with a LIVE mini preview of the paper (grid lines included). */
@Composable
private fun RowScope.WbPageStyleChip(selected: Boolean, label: String, paper: Long, grid: Boolean, onClick: () -> Unit) {
    val env = LocalFsEnv.current
    val accent = env.theme.accent
    val shape = RoundedCornerShape(14.dp)
    val mini = RoundedCornerShape(6.dp)
    val line = if (wbLuminance(paper) > 0.55f) Color(0x22000000) else Color(0x33FFFFFF)
    Row(
        Modifier
            .weight(1f)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else if (env.theme.isDark) Color(0x29FFFFFF) else Color(0x0F000000))
            .border(1.dp, if (selected) accent else wbChromeLine(), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(width = 46.dp, height = 32.dp)
                .clip(mini)
                .background(Color(paper))
                .border(1.dp, Color(0x33000000), mini)
                .drawBehind {
                    if (grid) {
                        val step = 9.dp.toPx()
                        var x = step
                        while (x < size.width) {
                            drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f)
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(line, Offset(0f, y), Offset(size.width, y), 1f)
                            y += step
                        }
                    }
                }
        )
        Text(
            label,
            Modifier.weight(1f),
            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
            color = if (selected) accent else wbSheetText(),
            maxLines = 1
        )
    }
}

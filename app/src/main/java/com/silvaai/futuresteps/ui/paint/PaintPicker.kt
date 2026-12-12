package com.silvaai.futuresteps.ui.paint

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeLabel
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.components.SegButton
import com.silvaai.futuresteps.ui.components.SegLabel
import com.silvaai.futuresteps.ui.components.SegRow
import com.silvaai.futuresteps.ui.components.cardDim
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.theme.digitsStyle
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// HSV helpers
// ---------------------------------------------------------------------------

fun hsvToColor(h: Float, s: Float, v: Float): Color {
    val c = v * s
    val hp = (h % 360f) / 60f
    val x = c * (1 - Math.abs(hp % 2 - 1).toFloat())
    val m = v - c
    val (r, g, b) = when (hp.toInt()) {
        0 -> listOf(c, x, 0f)
        1 -> listOf(x, c, 0f)
        2 -> listOf(0f, c, x)
        3 -> listOf(0f, x, c)
        4 -> listOf(x, 0f, c)
        else -> listOf(c, 0f, x)
    }
    return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f))
}

fun colorToHsv(color: Color): Triple<Float, Float, Float> {
    val r = color.red; val g = color.green; val b = color.blue
    val max = maxOf(r, g, b); val min = minOf(r, g, b)
    val d = max - min
    val h = when {
        d == 0f -> 0f
        max == r -> 60f * (((g - b) / d) % 6f)
        max == g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }.let { if (it < 0) it + 360f else it }
    val s = if (max == 0f) 0f else d / max
    return Triple(h, s, max)
}

/**
 * The 2D colour-spectrum + opacity engine (Nt component) — presets, stops,
 * spectrum canvas, hue slider, opacity slider, angle + radial controls.
 */
@Composable
fun PaintPicker(
    paint: PaintSpec,
    onChange: (PaintSpec) -> Unit,
    /** true = pick ONE plain colour only (no modes / gradients / opacity / presets), e.g. a chart colour. */
    solidOnly: Boolean = false
) {
    val env = LocalFsEnv.current
    val theme = env.theme
    // v2.0.8: the circle to edit is kept ACROSS changes of the list's length.
    // "Add a colour" asks for the NEW circle (the last one); the selection used
    // to snap back to the first circle the moment the list grew, so the next
    // colour pick overwrote a colour that was already set
    var wantedStop by remember { mutableIntStateOf(0) }
    var selectedStop by remember(paint.colors.size) {
        mutableIntStateOf(wantedStop.coerceIn(0, (paint.colors.size - 1).coerceAtLeast(0)))
    }
    SideEffect { wantedStop = 0 }
    val currentHex = paint.colors.getOrNull(selectedStop) ?: paint.colors.firstOrNull() ?: "#38BDF8"
    val current = parseHex(currentHex)
    val hsv0 = colorToHsv(current)
    var hue by remember { mutableFloatStateOf(hsv0.first) }
    var sat by remember { mutableFloatStateOf(hsv0.second) }
    var bri by remember { mutableFloatStateOf(hsv0.third) }
    var emitted by remember { mutableStateOf("") }

    // Re-sync the HSV handles only when the colour changed from OUTSIDE (preset / other stop),
    // never for our own edits — so hue is not lost while dragging through greys.
    LaunchedEffect(currentHex) {
        if (!currentHex.equals(emitted, ignoreCase = true)) {
            val t = colorToHsv(parseHex(currentHex))
            hue = t.first
            sat = t.second
            bri = t.third
            emitted = currentHex
        }
    }

    fun commitColor(h: Float, s: Float, v: Float) {
        val col = hsvToColor(h, s, v)
        val hex = String.format(
            java.util.Locale.US, "#%02X%02X%02X",
            (col.red * 255).roundToInt(),
            (col.green * 255).roundToInt(),
            (col.blue * 255).roundToInt()
        )
        emitted = hex
        val cols = paint.colors.toMutableList()
        if (cols.isEmpty()) cols.add(hex) else cols[selectedStop.coerceIn(0, cols.size - 1)] = hex
        onChange(paint.copy(mode = if (paint.isDefault) "solid" else paint.mode, colors = cols))
    }
    // gesture blocks (pointerInput(Unit)) must always call the LATEST commit, not the first one
    val commit = rememberUpdatedState { h: Float, s: Float, v: Float -> commitColor(h, s, v) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        // preview bar
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .testTag("paintPreview")
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(12.dp))
                .drawBehind {
                    drawPaint(paint)
                    if (paint.isDefault) drawRect(theme.surface2)
                }
        )

        // mode segmented
        if (!solidOnly) SegRow(height = 30.dp) {
            SegButton(paint.isDefault, { onChange(paint.copy(mode = "default")) }) { SegLabel(t("default"), paint.isDefault, fontSize = 12) }
            SegButton(paint.mode == "solid", { onChange(paint.copy(mode = "solid", colors = paint.colors.ifEmpty { listOf("#38BDF8") })) }) {
                SegLabel(t("solid"), paint.mode == "solid", fontSize = 12)
            }
            SegButton(paint.mode == "gradient", {
                onChange(
                    paint.copy(
                        mode = "gradient",
                        colors = when {
                            paint.colors.size >= 2 -> paint.colors
                            paint.colors.size == 1 -> listOf(paint.colors[0], "#38BDF8")
                            else -> listOf("#6D28D9", "#38BDF8")
                        }
                    )
                )
            }) { SegLabel(t("gradient"), paint.mode == "gradient", fontSize = 12) }
        }

        if (!paint.isDefault) {
            // color stops
            if (!solidOnly) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                paint.colors.forEachIndexed { i, hex ->
                    val selected = i == selectedStop
                    Box(
                        Modifier
                            .size(30.dp)
                            .testTag("paintStop$i")
                            .clip(CircleShape)
                            .background(parseHex(hex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) theme.accent else Color(0x59FFFFFF),
                                shape = CircleShape
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { selectedStop = i }
                    )
                }
                if (paint.colors.size > 1) {
                    ChromeButton(
                        onClick = {
                            val cols = paint.colors.toMutableList()
                            cols.removeAt(selectedStop.coerceIn(0, cols.size - 1))
                            onChange(paint.copy(colors = cols))
                            selectedStop = 0
                        },
                        variant = ChromeVariant.IconSmall, ghost = true,
                        modifier = Modifier.testTag("paintRemoveColor")
                    ) {
                        com.silvaai.futuresteps.ui.FsIcon("x", size = 14.dp, tint = Color(0xFFE8E8F0))
                    }
                }
                ChromeButton(
                    onClick = {
                        val cols = paint.colors.toMutableList()
                        cols.add("#38BDF8")
                        onChange(paint.copy(colors = cols, mode = if (paint.isDefault) "gradient" else paint.mode))
                        // v2.0.8: the circle just added is the one the user
                        // gets to colour — never the first one
                        wantedStop = cols.size - 1
                        selectedStop = cols.size - 1
                    },
                    variant = ChromeVariant.Small,
                    modifier = Modifier.testTag("paintAddColor")
                ) { ChromeLabel(t("addColor"), variant = ChromeVariant.Small) }
            }

            // spectrum 2D canvas
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .testTag("paintSpectrum")
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(12.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { p ->
                            sat = (p.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            bri = 1f - (p.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            commit.value(hue, sat, bri)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            sat = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            bri = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            commit.value(hue, sat, bri)
                        }
                    }
                    .drawBehind {
                        val base = hsvToColor(hue, 1f, 1f)
                        drawRect(base)
                        // explicit PHYSICAL endpoints (white on the LEFT edge, black
                        // at the BOTTOM) — the same edges the tap mapping counts from
                        drawRect(Brush.horizontalGradient(listOf(Color.White, Color.Transparent), startX = 0f, endX = size.width))
                        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = size.height))
                    }
            ) {
                // spectrum cursor (v2.0.3) — drawn in PHYSICAL coordinates inside
                // the canvas: x = 0 is the LEFT edge in every language. The old
                // cursor used a layout-direction-aware offset, so in Arabic it was
                // mirrored and sat on the opposite colour than the one picked.
                Canvas(Modifier.matchParentSize()) {
                    val r = 8.dp.toPx()
                    // kept one radius INSIDE the square, so a fully saturated
                    // colour (the usual case) does not hide it under the corner
                    val center = Offset(
                        r + sat.coerceIn(0f, 1f) * (size.width - 2f * r).coerceAtLeast(0f),
                        r + (1f - bri.coerceIn(0f, 1f)) * (size.height - 2f * r).coerceAtLeast(0f)
                    )
                    drawCircle(Color.Black.copy(alpha = 0.30f), radius = r + 1.5.dp.toPx(), center = center)
                    drawCircle(Color.White, radius = r, center = center)
                    drawCircle(hsvToColor(hue, sat, bri), radius = r - 2.5.dp.toPx(), center = center)
                }
            }

            // hue slider
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .testTag("paintHue")
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(999.dp))
                        .drawBehind {
                            val rainbow = listOf(
                                Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                            )
                            // red on the LEFT edge — the edge the thumb counts from
                            drawRect(Brush.horizontalGradient(rainbow, startX = 0f, endX = size.width))
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = (change.position.x / size.width.coerceAtLeast(1) * 360f).coerceIn(0f, 360f)
                                commit.value(hue, sat, bri)
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { p ->
                                hue = (p.x / size.width.coerceAtLeast(1) * 360f).coerceIn(0f, 360f)
                                commit.value(hue, sat, bri)
                            }
                        }
                )
                // hue thumb (v2.0.3) — PHYSICAL position on top of the strip:
                // fraction × width from the left edge, filled with the exact hue
                Canvas(Modifier.matchParentSize()) {
                    val center = Offset((hue / 360f).coerceIn(0f, 1f) * size.width, size.height / 2f)
                    drawCircle(Color.Black.copy(alpha = 0.30f), radius = 11.5.dp.toPx(), center = center)
                    drawCircle(Color.White, radius = 10.dp.toPx(), center = center)
                    drawCircle(hsvToColor(hue, 1f, 1f), radius = 6.5.dp.toPx(), center = center)
                }
            }

            // opacity
            if (!solidOnly) Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        com.silvaai.futuresteps.ui.FsIcon("droplets", size = 11.dp, tint = cardDim())
                        Text(
                            t("opacity"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = cardDim()
                        )
                    }
                    Text(
                        "${(paint.opacity * 100).roundToInt()}%",
                        style = digitsStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Black),
                        color = com.silvaai.futuresteps.ui.components.cardText()
                    )
                }
                Slider(
                    value = paint.opacity * 100f,
                    onValueChange = { onChange(paint.copy(opacity = (it / 100f).coerceIn(0.05f, 1f))) },
                    valueRange = 5f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = theme.accent.copy(alpha = 0.5f),
                        inactiveTrackColor = Color(0x33808090)
                    )
                )
            }

            // angle + radial
            if (!solidOnly) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(0, 45, 90, 135).forEach { ang ->
                    val sel = paint.radial == "none" && paint.angle == ang && paint.mode == "gradient"
                    ChromeButton(
                        onClick = { onChange(paint.copy(angle = ang, radial = "none")) },
                        variant = ChromeVariant.Small,
                        capsule = sel,
                        modifier = Modifier.weight(1f).testTag("paintAngle$ang")
                    ) {
                        // v2.0.8: the arrow points WHERE the gradient flows
                        // (0 = up, 45 = up-right, 90 = right, 135 = down-right)
                        val rot = gradientArrowRotation(ang)
                        com.silvaai.futuresteps.ui.FsIcon(
                            "arrow-up", size = 13.dp,
                            tint = if (sel) theme.capsule.text else theme.text,
                            modifier = Modifier.graphicsLayer { rotationZ = rot }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val selOut = paint.radial == "out"
                ChromeButton(
                    onClick = { onChange(paint.copy(radial = "out", mode = if (paint.isDefault) "gradient" else paint.mode)) },
                    variant = ChromeVariant.Small, capsule = selOut, modifier = Modifier.weight(1f)
                ) {
                    com.silvaai.futuresteps.ui.FsIcon("circle", size = 12.dp, tint = if (selOut) theme.capsule.text else theme.text)
                    ChromeLabel(t("centerOut"), variant = ChromeVariant.Small, capsule = selOut)
                }
                val selIn = paint.radial == "in"
                ChromeButton(
                    onClick = { onChange(paint.copy(radial = "in", mode = if (paint.isDefault) "gradient" else paint.mode)) },
                    variant = ChromeVariant.Small, capsule = selIn, modifier = Modifier.weight(1f)
                ) {
                    com.silvaai.futuresteps.ui.FsIcon("target", size = 12.dp, tint = if (selIn) theme.capsule.text else theme.text)
                    ChromeLabel(t("outCenter"), variant = ChromeVariant.Small, capsule = selIn)
                }
            }
        }

        // presets
        if (!solidOnly) Column {
            Text(
                t("presets"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                color = cardDim()
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaintPresets.take(4).forEach { preset ->
                    PresetSwatch(preset) { onChange(preset) }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaintPresets.drop(4).forEach { preset ->
                    PresetSwatch(preset) { onChange(preset) }
                }
            }
        }
    }
}

@Composable
private fun PresetSwatch(preset: PaintSpec, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .drawBehind {
                drawPaint(preset)
                drawRect(Color.White.copy(alpha = 0.45f), style = Stroke(2.dp.toPx()))
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    )
}

package com.silvaai.futuresteps.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.Task
import com.silvaai.futuresteps.data.durText
import com.silvaai.futuresteps.data.priorityColor
import com.silvaai.futuresteps.data.subRatio
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.paint.parseHex
import com.silvaai.futuresteps.ui.screens.categoryLabel
import com.silvaai.futuresteps.ui.screens.prioLabel
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.theme.digitsStyle
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// =============================================================================
// 24-HOUR EQUALIZER  —  the day (24 h) split equally between the N tasks (24 ÷ N).
//
//  * Every slice / segment is painted with the SAME colours the user chose for that task's card.
//  * Tap a slice (or its legend chip) to open a technical "summary" HUD for the task; tap again to close.
//  * Disc and Strip views share the same selection, legend and HUD.
//
// Resource notes: static drawing only (no infinite animation); the HUD expands with ONE short animation.
// =============================================================================

private val FallbackPalette = listOf(
    0xFF38BDF8, 0xFFA78BFA, 0xFF34D399, 0xFFF59E0B, 0xFFF472B6, 0xFF60A5FA
)

/**
 * The colours a task paints in the equalizer = its card colours.
 * A task whose card still uses the default theme paint gets a neutral palette colour.
 */
fun taskStops(task: Task, index: Int): List<Color> {
    val cols = if (task.paint.mode == "default") emptyList()
    else task.paint.colors.filter { it.isNotBlank() }.map { parseHex(it) }
    return if (cols.isEmpty()) listOf(Color(FallbackPalette[index % FallbackPalette.size])) else cols
}

private fun gradientBrush(stops: List<Color>, start: Offset, end: Offset): Brush =
    if (stops.size == 1) SolidColor(stops[0]) else Brush.linearGradient(stops, start, end)

private fun fmtH(v: Float): String {
    val s = String.format(Locale.US, "%.1f", v)
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

private fun fmtHm(hours: Float): String {
    val total = (hours * 60f).roundToInt().coerceIn(0, 24 * 60)
    return String.format(Locale.US, "%02d:%02d", total / 60, total % 60)
}

private fun pad2(v: Int): String = String.format(Locale.US, "%02d", v)

/** Public entry point used by the Home screen. [view] is "disc" or "bar". */
@Composable
fun EqualizerSection(tasks: List<Task>, view: String) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selIndex = tasks.indexOfFirst { it.id == selectedId }
    val env = LocalFsEnv.current

    val onToggle: (Int) -> Unit = { i ->
        val id = tasks.getOrNull(i)?.id
        selectedId = if (id == null || id == selectedId) null else id
    }
    val onClear: () -> Unit = { selectedId = null }

    Column(Modifier.fillMaxWidth().animateContentSize(tween(250))) {
        if (view == "disc") EqDisc(tasks, selIndex, onToggle, onClear)
        else EqStrip(tasks, selIndex, onToggle)

        Spacer(Modifier.height(12.dp))
        EqLegend(tasks, selIndex, onToggle)
        Spacer(Modifier.height(10.dp))

        val sel = tasks.getOrNull(selIndex)
        if (sel != null) {
            EqHud(sel, selIndex, tasks.size)
        } else {
            Text(
                t("eqTapHint"),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = env.theme.textDim
            )
        }
    }
}

// ---------------------------------------------------------------------------
// DISC
// ---------------------------------------------------------------------------

@Composable
private fun EqDisc(tasks: List<Task>, selIndex: Int, onToggle: (Int) -> Unit, onClear: () -> Unit) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val n = tasks.size.coerceAtLeast(1)
    val seg = 360f / n
    val perHour = 24f / n
    val stopsList = remember(tasks) { tasks.mapIndexed { i, tk -> taskStops(tk, i) } }
    val toggleState = rememberUpdatedState(onToggle)
    val clearState = rememberUpdatedState(onClear)
    val sel = tasks.getOrNull(selIndex)

    // the dial is a technical instrument: always drawn left-to-right
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f)) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(n) {
                            detectTapGestures { p ->
                                val k = size.width / 260f
                                val dx = p.x - size.width / 2f
                                val dy = p.y - size.height / 2f
                                val dist = sqrt(dx * dx + dy * dy)
                                if (dist < 62f * k || dist > 126f * k) {
                                    clearState.value()
                                } else {
                                    var ang = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                    if (ang < 0f) ang += 360f
                                    val idx = (ang / (360f / n)).toInt().coerceIn(0, n - 1)
                                    toggleState.value(idx)
                                }
                            }
                        }
                ) {
                    val k = size.minDimension / 260f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val ringR = 96f * k

                    fun polar(r: Float, deg: Float): Offset {
                        val rad = Math.toRadians(deg.toDouble())
                        return Offset(c.x + r * cos(rad).toFloat(), c.y + r * sin(rad).toFloat())
                    }

                    val face = Brush.radialGradient(
                        listOf(Color(0x24FFFFFF), Color(0x38000000)),
                        center = Offset(c.x, size.height * 0.38f),
                        radius = size.minDimension * 0.75f
                    )

                    // dial face
                    drawCircle(theme.surface, radius = 124f * k, center = c)
                    drawCircle(Color(0x33FFFFFF), radius = 124f * k, center = c, style = Stroke(width = 1f))
                    drawCircle(face, radius = 124f * k, center = c)

                    // 24 hour ticks
                    for (h in 0 until 24) {
                        val a = h * 15f - 90f
                        val major = h % 6 == 0
                        drawLine(
                            theme.textDim,
                            polar(116f * k, a),
                            polar((if (major) 105f else 110f) * k, a),
                            strokeWidth = (if (major) 2.4f else 1f) * k,
                            alpha = if (major) 0.85f else 0.4f
                        )
                    }

                    // task slices painted with the task card colours
                    tasks.forEachIndexed { i, _ ->
                        val a0 = -90f + i * seg
                        val a1 = a0 + seg
                        val on = i == selIndex
                        val dim = selIndex >= 0 && !on
                        val brush = gradientBrush(
                            stopsList[i], polar(ringR, a0), polar(ringR, if (n == 1) a0 + 180f else a1)
                        )
                        val sw = (if (on) 64f else 52f) * k
                        val tl = Offset(c.x - ringR, c.y - ringR)
                        val sz = Size(ringR * 2f, ringR * 2f)
                        if (on) {
                            drawArc(Color.White, a0 + 1f, seg - 2f, false, tl, sz, alpha = 0.22f, style = Stroke(width = sw + 10f * k))
                        }
                        drawArc(brush, a0 + 1f, seg - 2f, false, tl, sz, alpha = if (dim) 0.5f else 1f, style = Stroke(width = sw))
                        drawLine(Color(0x73000000), polar(ringR + 28f * k, a0), polar(ringR - 28f * k, a0), strokeWidth = 1.6f * k)
                    }

                    // hub
                    drawCircle(theme.surface, radius = 62f * k, center = c)
                    drawCircle(Color(0x38FFFFFF), radius = 62f * k, center = c, style = Stroke(width = 1.4f * k))
                    drawCircle(face, radius = 62f * k, center = c)
                }

                // hub text
                Column(
                    Modifier.align(Alignment.Center).widthIn(max = 120.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (sel == null) {
                        Text("$n", style = digitsStyle.copy(fontSize = 25.sp, fontWeight = FontWeight.Black, color = theme.text))
                        Text(
                            t("tasksLabel"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                            color = theme.textDim
                        )
                        Text(
                            "24 ÷ $n = ${fmtH(perHour)}h",
                            style = digitsStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = theme.textDim)
                        )
                        Text(
                            "00:00 — 24:00",
                            style = digitsStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = theme.textDim)
                        )
                    } else {
                        Text(
                            if (sel.title.length > 18) sel.title.take(16) + ".." else sel.title,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 12.5.sp),
                            color = theme.text
                        )
                        Text(
                            categoryLabel(sel.category),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                            color = theme.textDim
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// STRIP
// ---------------------------------------------------------------------------

@Composable
private fun EqStrip(tasks: List<Task>, selIndex: Int, onToggle: (Int) -> Unit) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val n = tasks.size.coerceAtLeast(1)
    val stopsList = remember(tasks) { tasks.mapIndexed { i, tk -> taskStops(tk, i) } }
    val labelShadow = TextStyle(shadow = Shadow(Color(0xCC000000), Offset(0f, 1f), 3f))

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x33000000))
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width / n
                    tasks.forEachIndexed { i, _ ->
                        val stops = stopsList[i]
                        val dim = selIndex >= 0 && i != selIndex
                        val x0 = i * w
                        val brush = if (stops.size == 1)
                            Brush.verticalGradient(listOf(stops[0], stops[0].copy(alpha = 0.8f)))
                        else
                            Brush.linearGradient(stops, Offset(x0, 0f), Offset(x0 + w, size.height))
                        drawRect(brush, topLeft = Offset(x0, 0f), size = Size(w, size.height), alpha = if (dim) 0.5f else 1f)
                        drawRect(Color(0x66FFFFFF), topLeft = Offset(x0, 0f), size = Size(w, 1.dp.toPx()))
                        if (i > 0) drawRect(Color(0x66000000), topLeft = Offset(x0 - 0.5f, 0f), size = Size(1f, size.height))
                    }
                    // hour grid
                    for (h in 0..24) {
                        val x = size.width * h / 24f
                        val tall = h % 6 == 0
                        drawLine(
                            Color.White, Offset(x, 0f), Offset(x, if (tall) size.height else size.height * 0.28f),
                            strokeWidth = 1f, alpha = if (tall) 0.45f else 0.22f
                        )
                    }
                    if (selIndex >= 0) {
                        drawRect(
                            Color.White, topLeft = Offset(selIndex * w, 0f), size = Size(w, size.height),
                            alpha = 0.95f, style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    drawRoundRect(
                        Color(0x59FFFFFF),
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                Row(Modifier.fillMaxSize()) {
                    tasks.forEachIndexed { i, tk ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onToggle(i) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (i == selIndex) {
                                Text(
                                    tk.title,
                                    modifier = Modifier.padding(horizontal = 2.dp),
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    style = labelShadow.copy(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 9.sp),
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    "${fmtH(24f / n)}h",
                                    style = digitsStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Black, shadow = labelShadow.shadow),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(0, 6, 12, 18, 24).forEach { h ->
                    Text(
                        pad2(h) + ":00",
                        style = digitsStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = theme.textDim)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// LEGEND (tap a chip = same as tapping the slice)
// ---------------------------------------------------------------------------

@Composable
private fun EqLegend(tasks: List<Task>, selIndex: Int, onToggle: (Int) -> Unit) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val perHour = 24f / tasks.size.coerceAtLeast(1)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        tasks.withIndex().chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { item ->
                    val i = item.index
                    val tk = item.value
                    val stops = taskStops(tk, i)
                    val shape = RoundedCornerShape(999.dp)
                    Row(
                        Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(shape)
                            .background(Brush.verticalGradient(listOf(theme.chipBgTop, theme.chipBgBottom)))
                            .border(
                                if (i == selIndex) 1.5.dp else 0.5.dp,
                                if (i == selIndex) stops[0] else theme.line,
                                shape
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onToggle(i) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(gradientBrush(stops, Offset(0f, 0f), Offset(30f, 30f)))
                                .border(0.5.dp, Color(0x66FFFFFF), CircleShape)
                        )
                        Text(
                            if (tk.title.isBlank()) "#${i + 1}" else tk.title,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 10.sp),
                            color = theme.text
                        )
                        Text(
                            "${fmtH(perHour)}h",
                            style = digitsStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = theme.textDim)
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// HUD — the technical task summary
// ---------------------------------------------------------------------------

@Composable
private fun EqHud(task: Task, index: Int, total: Int) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val stops = taskStops(task, index)
    val accent = stops[0]
    val perHour = 24f / total.coerceAtLeast(1)
    val from = perHour * index
    val to = perHour * (index + 1)
    val ratio = subRatio(task)
    val doneSteps = task.subtasks.count { it.done }
    val shape = RoundedCornerShape(14.dp)
    val prio = Color(priorityColor(task.priority))
    val dur = durText(task, t("days"), t("hours"), t("minutes"))
    val labelStyle = digitsStyle.copy(
        fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = theme.textDim
    )
    val valueStyle = digitsStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = theme.text)

    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), Color(0x26000000))))
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            .drawBehind {
                // technical corner brackets
                val len = 14.dp.toPx()
                val sw = 2.dp.toPx()
                val m = 6.dp.toPx()
                fun bracket(x: Float, y: Float, dx: Float, dy: Float) {
                    drawLine(accent, Offset(x, y), Offset(x + dx * len, y), strokeWidth = sw)
                    drawLine(accent, Offset(x, y), Offset(x, y + dy * len), strokeWidth = sw)
                }
                bracket(m, m, 1f, 1f)
                bracket(size.width - m, m, -1f, 1f)
                bracket(m, size.height - m, 1f, -1f)
                bracket(size.width - m, size.height - m, -1f, -1f)
            }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // header: index badge · title/category · completion ring
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                ) {
                    Text(
                        "${pad2(index + 1)}/${pad2(total)}",
                        style = digitsStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, color = theme.text)
                    )
                }
                Column(Modifier.weight(1f)) {
                    FsText(task.title, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(prio))
                        Text(
                            prioLabel(task.priority) + "  ·  " + categoryLabel(task.category),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            color = theme.textDim
                        )
                    }
                }
                ProgressRing(ratio = ratio, size = 46.dp, stroke = 5.dp)
            }

            // colour signature of the task card + divider
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(gradientBrush(stops, Offset(0f, 0f), Offset(600f, 0f)))
            )

            // data grid (2 rows x 3 cells)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudCell(t("eqSlot"), fmtHm(from) + " → " + fmtHm(to), labelStyle, valueStyle, Modifier.weight(1.5f))
                HudCell(t("eqShare"), fmtH(perHour) + "h", labelStyle, valueStyle, Modifier.weight(0.8f))
                HudCell(t("subtasks"), "$doneSteps/${task.subtasks.size}", labelStyle, valueStyle, Modifier.weight(0.8f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudCell(t("timeWindow"), task.window.start + " → " + task.window.end, labelStyle, valueStyle, Modifier.weight(1.5f))
                HudCell(t("reminder"), if (task.reminder.isBlank()) "—" else task.reminder, labelStyle, valueStyle, Modifier.weight(0.8f))
                HudCell(t("duration"), if (dur.isBlank()) "—" else dur, labelStyle, valueStyle, Modifier.weight(0.8f))
            }
        }
    }
}

@Composable
private fun HudCell(label: String, value: String, labelStyle: TextStyle, valueStyle: TextStyle, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label.uppercase(), style = labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = valueStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

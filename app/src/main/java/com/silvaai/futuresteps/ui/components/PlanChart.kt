package com.silvaai.futuresteps.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.silvaai.futuresteps.data.Plan
import com.silvaai.futuresteps.ui.paint.parseHex

// =============================================================================
// PLAN CHART  (achievement tracks)
//   plan.chart   = "bar"  -> columns  (plan.bar3d = false: flat · true: 3D extruded)
//   plan.chart   = "dot"  -> points   (plan.dotsLinked = true: joined by a line · false: separate)
//   plan.chartColor       -> the colour of the bars / dots / line
// One short grow-in animation (0.7 s) whenever the plan changes, then it is completely static.
// =============================================================================

private fun shade(c: Color, f: Float): Color =
    Color((c.red * f).coerceIn(0f, 1f), (c.green * f).coerceIn(0f, 1f), (c.blue * f).coerceIn(0f, 1f), 1f)

private fun tint(c: Color, f: Float): Color =
    Color(
        (c.red + (1f - c.red) * f).coerceIn(0f, 1f),
        (c.green + (1f - c.green) * f).coerceIn(0f, 1f),
        (c.blue + (1f - c.blue) * f).coerceIn(0f, 1f),
        1f
    )

private fun DrawScope.chartText(
    s: String, x: Float, y: Float, sizePx: Float, color: Color, bold: Boolean, align: Paint.Align
) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = color.toArgb()
    p.textSize = sizePx
    p.textAlign = align
    p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    drawContext.canvas.nativeCanvas.drawText(s, x, y, p)
}

@Composable
fun PlanChart(plan: Plan, axisColor: Color, modifier: Modifier = Modifier) {
    val stages = plan.stages
    val chartColor = remember(plan.chartColor) { parseHex(plan.chartColor) }
    val grow = remember { Animatable(0f) }
    val percentsKey = stages.joinToString(",") { it.percent.toString() }

    LaunchedEffect(plan.chart, plan.bar3d, plan.dotsLinked, plan.chartColor, percentsKey) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(700, easing = FsEasing))
    }

    Canvas(modifier.fillMaxWidth().aspectRatio(340f / 200f)) {
        val k = size.width / 340f
        val w = 340f
        val h = 200f
        val left = 34f
        val right = 12f
        val top = 14f
        val bottom = 30f
        val px = w - left - right
        val py = h - top - bottom
        val n = maxOf(1, stages.size)
        val step = px / n
        val g = grow.value

        fun y(v: Float): Float = (top + py * (1f - v / 100f)) * k
        fun cx(i: Int): Float = (left + step * i + step / 2f) * k
        val y0 = y(0f)

        // grid lines + % labels
        for (gv in listOf(0, 25, 50, 75, 100)) {
            drawLine(
                Color(0x47808090),
                Offset(left * k, y(gv.toFloat())),
                Offset((w - right) * k, y(gv.toFloat())),
                strokeWidth = k,
                pathEffect = if (gv == 0) null else PathEffect.dashPathEffect(floatArrayOf(3f * k, 5f * k))
            )
            chartText("$gv%", (left - 7f) * k, y(gv.toFloat()) + 4f * k, 10.5f * k, axisColor, true, Paint.Align.RIGHT)
        }
        // frame
        drawLine(axisColor, Offset(left * k, top * k), Offset(left * k, (top + py) * k), strokeWidth = 1.6f * k)
        drawLine(axisColor, Offset(left * k, (top + py) * k), Offset((w - right) * k, (top + py) * k), strokeWidth = 1.6f * k)

        if (plan.chart == "bar") {
            stages.forEachIndexed { i, s ->
                val bw = minOf(38f, step * 0.52f) * k
                val full = maxOf(2f, y0 - y(s.percent.toFloat()))
                val bh = full * g
                val topY = y0 - bh
                if (!plan.bar3d) {
                    // ---------- flat column ----------
                    val x = cx(i) - bw / 2f
                    drawRoundRect(
                        Color(0x59000000), Offset(x, topY + 3f * k), Size(bw, bh),
                        cornerRadius = CornerRadius(6f * k, 6f * k)
                    )
                    drawRoundRect(
                        Brush.verticalGradient(listOf(chartColor, chartColor.copy(alpha = 0.55f)), startY = topY, endY = y0),
                        Offset(x, topY), Size(bw, bh),
                        cornerRadius = CornerRadius(6f * k, 6f * k)
                    )
                    chartText("${s.percent}", cx(i), topY - 6f * k, 10.5f * k, axisColor, true, Paint.Align.CENTER)
                } else {
                    // ---------- 3D extruded column ----------
                    val d = bw * 0.30f             // depth to the right
                    val dy = d * 0.55f             // depth upwards
                    val x = cx(i) - (bw + d) / 2f
                    // ground shadow
                    drawRoundRect(
                        Color(0x40000000), Offset(x - 2f * k, y0 - 3f * k), Size(bw + d + 4f * k, 6f * k),
                        cornerRadius = CornerRadius(3f * k, 3f * k)
                    )
                    // front face
                    drawRect(
                        Brush.verticalGradient(listOf(chartColor, shade(chartColor, 0.74f)), startY = topY, endY = y0),
                        Offset(x, topY), Size(bw, bh)
                    )
                    // right side face (darker)
                    val side = Path()
                    side.moveTo(x + bw, topY)
                    side.lineTo(x + bw + d, topY - dy)
                    side.lineTo(x + bw + d, y0 - dy)
                    side.lineTo(x + bw, y0)
                    side.close()
                    drawPath(side, shade(chartColor, 0.55f))
                    // top face (lighter)
                    val topFace = Path()
                    topFace.moveTo(x, topY)
                    topFace.lineTo(x + d, topY - dy)
                    topFace.lineTo(x + bw + d, topY - dy)
                    topFace.lineTo(x + bw, topY)
                    topFace.close()
                    drawPath(topFace, tint(chartColor, 0.38f))
                    // crisp highlight on the front-left edge
                    drawLine(Color(0x66FFFFFF), Offset(x + 1f * k, topY), Offset(x + 1f * k, y0), strokeWidth = 1.2f * k)
                    chartText("${s.percent}", x + (bw + d) / 2f, topY - dy - 6f * k, 10.5f * k, axisColor, true, Paint.Align.CENTER)
                }
            }
        } else {
            // ---------- dots (optionally linked by a line) ----------
            fun dotY(v: Int): Float = y0 - (y0 - y(v.toFloat())) * g
            if (plan.dotsLinked && stages.size > 1) {
                val line = Path()
                stages.forEachIndexed { i, s ->
                    if (i == 0) line.moveTo(cx(i), dotY(s.percent)) else line.lineTo(cx(i), dotY(s.percent))
                }
                drawPath(
                    line, Color(0x66000000),
                    style = Stroke(width = 4.5f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    line, chartColor,
                    style = Stroke(width = 3f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            stages.forEachIndexed { i, s ->
                val c = Offset(cx(i), dotY(s.percent))
                drawCircle(Color(0x73000000), radius = 7.5f * k, center = Offset(c.x, c.y + 3f * k))
                drawCircle(chartColor, radius = 7f * k, center = c)
                drawCircle(Color.White, radius = 7f * k, center = c, style = Stroke(width = 1.6f * k))
                chartText("${s.percent}", c.x, c.y - 12f * k, 10.5f * k, axisColor, true, Paint.Align.CENTER)
            }
        }

        // stage labels
        stages.forEachIndexed { i, s ->
            val label = if (s.label.length > 9) s.label.take(9) else s.label
            chartText(label, cx(i), (h - 10f) * k, 10f * k, axisColor, true, Paint.Align.CENTER)
        }
    }
}

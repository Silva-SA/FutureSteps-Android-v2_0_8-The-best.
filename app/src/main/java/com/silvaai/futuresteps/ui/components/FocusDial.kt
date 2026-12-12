package com.silvaai.futuresteps.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxWidth
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.digitsStyle

/**
 * The focus dial — 60 ticks, Orbitron minute numbers, gradient sweep ring.
 */
@Composable
fun FocusDial(
    progress: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val theme = LocalFsEnv.current.theme
    Box(modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val R = size.minDimension / 2f
            val numR = R * 0.66f
            val tickInner = R * 0.76f

            // ticks
            for (i in 0 until 60) {
                val major = i % 5 == 0
                val ang = Math.toRadians((i * 6.0) - 90.0)
                val cos = kotlin.math.cos(ang).toFloat()
                val sin = kotlin.math.sin(ang).toFloat()
                val len = if (major) 13.dp.toPx() else 7.dp.toPx()
                drawLine(
                    color = theme.textDim,
                    start = Offset(c.x + cos * tickInner, c.y + sin * tickInner),
                    end = Offset(c.x + cos * (tickInner + len), c.y + sin * (tickInner + len)),
                    strokeWidth = if (major) 2.6.dp.toPx() else 1.1.dp.toPx(),
                    alpha = if (major) 0.9f else 0.45f,
                    cap = StrokeCap.Round
                )
            }

            // numbers 5..60 (native canvas for exact font control)
            val textPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 9.5.dp.toPx()
                color = android.graphics.Color.argb(
                    (theme.textDim.alpha * 255).toInt(),
                    (theme.textDim.red * 255).toInt(),
                    (theme.textDim.green * 255).toInt(),
                    (theme.textDim.blue * 255).toInt()
                )
                typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                textAlign = android.graphics.Paint.Align.CENTER
            }
            for (m in 5..60 step 5) {
                val ang = Math.toRadians((m * 6.0) - 90.0)
                val x = c.x + kotlin.math.cos(ang).toFloat() * numR
                val y = c.y + kotlin.math.sin(ang).toFloat() * numR + textPaint.textSize / 2.8f
                drawContext.canvas.nativeCanvas.drawText("$m", x, y, textPaint)
            }

            // outer track + sweep
            val ringR = R * 0.86f
            drawCircle(color = Color(0x66000000), radius = ringR, center = c, style = Stroke(9.dp.toPx()))
            val sweep = 360f * progress.coerceIn(0f, 1f)
            val brush = Brush.linearGradient(listOf(Color(0xFF7DD3FC), Color(0xFF38BDF8), Color(0xFF2563EB)))
            drawArc(
                brush = brush,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(c.x - ringR, c.y - ringR),
                size = androidx.compose.ui.geometry.Size(ringR * 2, ringR * 2),
                style = Stroke(9.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                brush = brush,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(c.x - ringR, c.y - ringR),
                size = androidx.compose.ui.geometry.Size(ringR * 2, ringR * 2),
                style = Stroke(18.dp.toPx(), cap = StrokeCap.Round),
                alpha = 0.25f
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = { content() })
    }
}

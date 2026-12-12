package com.silvaai.futuresteps.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.Task
import com.silvaai.futuresteps.data.TimeWindow
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.theme.digitsStyle
import com.silvaai.futuresteps.ui.paint.paintPrimary

// ---------------------------------------------------------------------------
// Weekly rhythm bar chart (Tt component)
// ---------------------------------------------------------------------------

@Composable
fun WeekBars(values: List<Float>, letters: List<String>, todayIdx: Int, barColor: Color? = null) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(800, easing = FsEasing)) }

    Row(
        Modifier
            .fillMaxWidth()
            .height(110.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        values.forEachIndexed { i, v ->
            Column(
                Modifier
                    .weight(1f)
                    .height(110.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(88.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val h = (v.coerceIn(0f, 1f) * 84f).coerceAtLeast(4f)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((h * grow.value).dp)
                            .drawBehind {
                                val brush = Brush.verticalGradient(
                                    listOf(Color(0xFF7DD3FC), Color(0xFF38BDF8), Color(0xFF2563EB))
                                )
                                val fill = barColor ?: Color.Unspecified
                                drawRoundRect(
                                    brush = if (barColor == null) brush else androidx.compose.ui.graphics.SolidColor(fill),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                                if (i == todayIdx) {
                                    drawRoundRect(
                                        color = Color(0x66FFFFFF),
                                        topLeft = Offset(0f, 0f),
                                        size = Size(size.width, 2.dp.toPx()),
                                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                    )
                                }
                            }
                    )
                }
                Text(
                    letters.getOrElse(i) { "" },
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 9.sp),
                    color = if (i == todayIdx) theme.accent else theme.textDim
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 24-hour equalizer — disc & bar views (Ft / Rt components)
// ---------------------------------------------------------------------------

@Composable
fun PeriodRow(icon: String, label: String, count: Int, max: Int) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        com.silvaai.futuresteps.ui.FsIcon(icon, size = 13.dp, tint = cardDim())
        Text(
            label,
            style = TextStyle(fontFamily = baseFamily(LocalFsEnv.current), fontWeight = FontWeight.Bold, fontSize = 11.sp),
            color = cardText(),
            modifier = Modifier.padding(end = 6.dp)
        )
        Box(Modifier.weight(1f)) {
            ProgressBar(if (max == 0) 0f else count.toFloat() / max)
        }
        Text(
            "$count",
            style = digitsStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = cardText()
        )
    }
}

package com.silvaai.futuresteps.ui.screens

import androidx.compose.foundation.layout.Box
import com.silvaai.futuresteps.ui.components.animIn
import com.silvaai.futuresteps.ui.components.Digits
import kotlin.math.roundToInt
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.AppState
import com.silvaai.futuresteps.data.Duration
import com.silvaai.futuresteps.data.dayKeyAgo
import com.silvaai.futuresteps.data.dayOfWeekAgo
import com.silvaai.futuresteps.data.subRatio
import com.silvaai.futuresteps.data.taskComplete
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.FsChip
import com.silvaai.futuresteps.ui.components.FsText
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.ProgressBar
import com.silvaai.futuresteps.ui.components.ProgressRing
import com.silvaai.futuresteps.ui.components.PeriodRow
import com.silvaai.futuresteps.ui.components.WeekBars
import com.silvaai.futuresteps.ui.components.cardDim
import com.silvaai.futuresteps.ui.components.cardText
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.theme.digitsStyle

@Composable
private fun fmtMinutes(totalMinutes: Int, env: FsEnv): String {
    if (totalMinutes <= 0) return t("none")
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    val hLabel = t("hours")
    val mLabel = t("sessionMin")
    return buildString {
        if (h > 0) append(h).append(" ").append(hLabel).append(" ")
        if (m > 0 || h == 0) append(m).append(" ").append(mLabel)
    }.trim()
}

/** Stats screen (Ut component). */
@Composable
fun StatsScreen(state: AppState, env: FsEnv) {
    val tasks = state.tasks
    val avg = if (tasks.isEmpty()) 0f else tasks.map { subRatio(it) }.average().toFloat()
    val doneCount = tasks.count { taskComplete(it) }
    val active = tasks.size - doneCount

    // best streak (computed only when the history changes)
    val best = remember(state.history, doneCount) {
        var streak = 0
        var maxStreak = 0
        if (state.history.isNotEmpty()) {
            for (i in 0 until 400) {
                val stat = state.history[dayKeyAgo(i)]
                if (stat != null && stat.done > 0) {
                    streak++
                    if (streak > maxStreak) maxStreak = streak
                } else {
                    streak = 0
                }
            }
        }
        if (doneCount > 0) maxOf(maxStreak, 1) else maxStreak
    }

    val avgTaskMin = tasks.map { it.duration.totalMinutes() }.filter { it > 0 }
        .takeIf { it.isNotEmpty() }?.average()?.toInt() ?: 0
    val totalScheduled = tasks.sumOf { it.duration.totalMinutes() }

    // last 7 days
    val values = remember(state.history) {
        (6 downTo 0).map { off ->
            val st = state.history[dayKeyAgo(off)]
            if (st == null || st.total == 0) 0f else st.done.toFloat() / st.total
        }
    }
    val letterSet = lettersFor(env.lang)
    val letters = (6 downTo 0).map { off -> letterSet[dayOfWeekAgo(off)] }

    // time-of-day distribution
    val periods = remember(tasks) {
        intArrayOf(0, 0, 0, 0).also { acc ->
            tasks.forEach { task ->
                val h = task.window.start.split(":").firstOrNull()?.toIntOrNull() ?: 9
                when (h) {
                    in 5..11 -> acc[0]++
                    in 12..16 -> acc[1]++
                    in 17..21 -> acc[2]++
                    else -> acc[3]++
                }
            }
        }
    }
    val maxPeriod = periods.max()

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // overall completion (same layout as the original: ring + title + bar + two chips)
        MetalFrame {
            Row(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProgressRing(ratio = avg, size = 118.dp, stroke = 10.dp, sub = t("completion"))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FsText(t("overall"), fontSize = 15.sp, fontWeight = FontWeight.Black)
                    ProgressBar(avg)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FsChip {
                            FsIcon("trending-up", size = 10.dp, tint = cardText())
                            Digits("${(avg * 100).roundToInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                        FsChip {
                            FsIcon("list-checks", size = 10.dp, tint = cardText())
                            Digits("$doneCount/${tasks.size}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 6 KPI cards, three per row (each icon has its own accent colour)
        class Kpi(val icon: String, val value: String, val label: String, val accent: Color, val unit: String)
        val kpis = listOf(
            Kpi("trophy", if (best > 0) "$best" else t("none"), t("bestStreak"), Color(0xFFF59E0B), if (best > 0) t("days") else ""),
            Kpi("timer", fmtMinutes(avgTaskMin, env), t("avgTask"), env.theme.accent, ""),
            Kpi("calendar-clock", fmtMinutes(totalScheduled, env), t("totalScheduled"), Color(0xFFA78BFA), ""),
            Kpi("list-checks", "$doneCount/${tasks.size}", t("completedTasks"), Color(0xFF34D399), ""),
            Kpi("target", "$active", t("activeTasks"), Color(0xFF38BDF8), ""),
            Kpi("hourglass", "${state.focus.sessionsToday}", t("focusSessions"), Color(0xFFF472B6), "")
        )
        kpis.chunked(3).forEachIndexed { rowIdx, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { colIdx, k ->
                    Box(Modifier.weight(1f).animIn((rowIdx * 3 + colIdx) * 60)) {
                        MetalFrame(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FsIcon(k.icon, size = 15.dp, tint = k.accent)
                                Spacer(Modifier.height(6.dp))
                                FsText(
                                    k.value,
                                    fontSize = if (k.value.length > 6) 13.sp else 15.sp,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                                if (k.unit.isNotEmpty()) {
                                    Text(
                                        k.unit,
                                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 8.sp),
                                        color = cardDim()
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    k.label,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 11.sp,
                                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 8.5.sp),
                                    color = cardDim()
                                )
                            }
                        }
                    }
                }
            }
        }

        // weekly productivity
        MetalFrame {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FsIcon("trending-up", size = 16.dp, tint = cardDim())
                    FsText(t("weekly"), fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
                }
                WeekBars(values, letters, 6)
            }
        }

        // periods
        MetalFrame {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FsText(t("periods"), fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
                }
                PeriodRow("sunrise", t("morning"), periods[0], maxPeriod)
                PeriodRow("sun", t("afternoon"), periods[1], maxPeriod)
                PeriodRow("sunset", t("evening"), periods[2], maxPeriod)
                PeriodRow("moon", t("night"), periods[3], maxPeriod)
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

package com.silvaai.futuresteps.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.AppState
import com.silvaai.futuresteps.data.currentStreak
import com.silvaai.futuresteps.data.dayKeyAgo
import com.silvaai.futuresteps.data.dayOfWeekAgo
import com.silvaai.futuresteps.data.subRatio
import com.silvaai.futuresteps.data.taskComplete
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.AccordionCard
import com.silvaai.futuresteps.ui.components.EqualizerSection
import com.silvaai.futuresteps.ui.components.FsChip
import com.silvaai.futuresteps.ui.components.FsText
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.MonthTableSection
import com.silvaai.futuresteps.ui.components.ProgressBar
import com.silvaai.futuresteps.ui.components.ProgressRing
import com.silvaai.futuresteps.ui.components.SegButton
import com.silvaai.futuresteps.ui.components.SegLabel
import com.silvaai.futuresteps.ui.components.SegRow
import com.silvaai.futuresteps.ui.components.WeekBars
import com.silvaai.futuresteps.ui.components.cardDim
import com.silvaai.futuresteps.ui.components.cardText
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily

private val dayLettersAr = listOf("أ", "إ", "ث", "أ", "خ", "ج", "س")
private val dayLettersEn = listOf("S", "M", "T", "W", "T", "F", "S")
private val dayLettersEs = listOf("D", "L", "M", "X", "J", "V", "S")
private val dayLettersFr = listOf("D", "L", "M", "M", "J", "V", "S")

fun lettersFor(lang: String): List<String> = when (lang) {
    "ar" -> dayLettersAr
    "es" -> dayLettersEs
    "fr" -> dayLettersFr
    else -> dayLettersEn
}

/** Home screen: today's achievement, weekly rhythm, 24h equalizer, monthly days table. */
@Composable
fun HomeScreen(state: AppState, env: FsEnv, onEqView: (String) -> Unit, onAction: (Action) -> Unit = {}) {
    val tasks = state.tasks
    val doneCount = tasks.count { taskComplete(it) }
    val ratio = if (tasks.isEmpty()) 0f else tasks.map { subRatio(it) }.average().toFloat()
    val streak = remember(state.history, doneCount) { currentStreak(state.history, doneCount > 0) }

    // last 7 days (oldest → today), each with its real weekday letter
    val allLetters = lettersFor(env.lang)
    val days = remember(state.history) {
        (6 downTo 0).map { off -> Pair(dayOfWeekAgo(off), state.history[dayKeyAgo(off)]) }
    }
    val values = days.map { (_, stat) ->
        if (stat == null || stat.total == 0) 0f else stat.done.toFloat() / stat.total
    }
    val letters = days.map { (dow, _) -> allLetters[dow] }
    val todayIdx = 6

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ---- today's achievement ----
        AccordionCard(
            icon = "zap",
            title = t("todayScore"),
            extra = {
                FsChip {
                    Text("●", fontSize = 9.sp, color = Color(0xFFF59E0B))
                    Text(
                        "$streak ${t("streakWord")}",
                        fontSize = 11.sp,
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold),
                        color = cardText()
                    )
                }
            }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(ratio = ratio, size = 104.dp, stroke = 9.dp, sub = t("completion"))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                t("completedTasks"),
                                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                color = cardDim()
                            )
                            Text(
                                "$doneCount/${tasks.size}",
                                style = com.silvaai.futuresteps.ui.theme.digitsStyle.copy(fontSize = 11.sp),
                                color = cardText()
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        ProgressBar(ratio)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FsChip {
                            FsIcon("activity", size = 11.dp, tint = cardText())
                            Text(
                                "${(ratio * 100).toInt()}% ${t("donePct")}",
                                fontSize = 11.sp,
                                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold),
                                color = cardText()
                            )
                        }
                        FsChip {
                            FsIcon("zap", size = 11.dp, tint = cardText())
                            Text(
                                "$streak ${t("streak")}",
                                fontSize = 11.sp,
                                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold),
                                color = cardText()
                            )
                        }
                    }
                }
            }
        }

        // ---- weekly rhythm ----
        AccordionCard(icon = "activity", title = t("weeklyRhythm"), defaultOpen = true) {
            WeekBars(values = values, letters = letters, todayIdx = todayIdx)
        }

        // ---- equalizer ----
        MetalFrame {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FsIcon("gauge", size = 17.dp, tint = cardDim())
                    Text(
                        t("equalizer"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
                        color = cardText(),
                        modifier = Modifier.weight(1f)
                    )
                    SegRow(modifier = Modifier.weight(1.4f), height = 32.dp) {
                        SegButton(state.settings.eqView == "disc", { onEqView("disc") }) {
                            FsIcon("disc-3", size = 13.dp, tint = if (state.settings.eqView == "disc") Color.White else cardDim())
                            SegLabel(
                                t("disc"), state.settings.eqView == "disc", fontSize = 13,
                                idleColor = env.theme.text   // v1.7: the word was dim 12sp — hard to read
                            )
                        }
                        SegButton(state.settings.eqView == "bar", { onEqView("bar") }) {
                            FsIcon("chart-column", size = 13.dp, tint = if (state.settings.eqView == "bar") Color.White else cardDim())
                            SegLabel(
                                t("bar"), state.settings.eqView == "bar", fontSize = 13,
                                idleColor = env.theme.text
                            )
                        }
                    }
                }
                Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).fillMaxWidth()) {
                    if (tasks.isEmpty()) {
                        Text(
                            t("noTasks"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 14.sp),
                            color = cardDim(),
                            modifier = Modifier.align(Alignment.Center).padding(vertical = 32.dp)
                        )
                    } else {
                        EqualizerSection(tasks, state.settings.eqView)
                    }
                }
            }
        }

        // ---- monthly days table (v2.0: opens expanded by default) ----
        MonthTableSection(
            tasks = state.tasks,
            dayEntries = state.dayEntries,
            monthNames = state.monthNames,
            plans = state.plans,
            storagePath = state.settings.storagePath,
            onAction = onAction
        )

        Spacer(Modifier.height(4.dp))
    }
}

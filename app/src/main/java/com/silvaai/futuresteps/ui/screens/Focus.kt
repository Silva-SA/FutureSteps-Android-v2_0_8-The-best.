package com.silvaai.futuresteps.ui.screens

import android.content.Context
import android.os.Vibrator
import androidx.compose.ui.platform.LocalContext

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.AppState
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeRound
import com.silvaai.futuresteps.ui.components.ChromeSwitch
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.components.Digits
import com.silvaai.futuresteps.ui.components.FocusDial
import com.silvaai.futuresteps.ui.components.FsChip
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.cardDim
import com.silvaai.futuresteps.ui.components.cardText
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.theme.digitsStyle
import kotlinx.coroutines.delay

private fun mmss(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(java.util.Locale.US, "%02d:%02d", safe / 60, safe % 60)
}

/** Short vibration pattern when a focus / break phase ends (needs only the normal VIBRATE permission). */
@Suppress("DEPRECATION")
private fun vibrateDone(ctx: Context) {
    try {
        val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        v.vibrate(longArrayOf(0, 120, 80, 200), -1)
    } catch (e: Exception) {
        // no vibrator / permission revoked: silently ignore
    }
}

/** Remaining whole seconds (rounded up) until [endAt]. */
private fun remainingSeconds(endAt: Long): Int {
    val ms = endAt - System.currentTimeMillis()
    return if (ms <= 0L) 0 else ((ms + 999L) / 1000L).toInt()
}

/**
 * Pomodoro focus screen (Gt component).
 *
 * Battery-friendly timer: the phase end is stored as a wall-clock time (endAt). The UI wakes up
 * once per second ONLY while this screen is visible and the timer is running; when the screen is
 * left (or the app is in the background) nothing runs at all, and the correct time is recomputed
 * the moment you come back. Ticks are never written to disk.
 */
@Composable
fun FocusScreen(state: AppState, store: AppStore, env: FsEnv) {
    val focus = state.focus
    val phaseTotal = (if (focus.mode == "break") state.settings.breakMin else state.settings.focusMin) * 60
    val progress = if (phaseTotal <= 0) 0f
    else (1f - focus.secondsLeft.toFloat() / phaseTotal).coerceIn(0f, 1f)

    val visible = store.foreground
    val ctx = LocalContext.current
    LaunchedEffect(focus.running, focus.endAt, focus.mode, visible) {
        if (!focus.running || !visible) return@LaunchedEffect
        while (true) {
            val f = store.state.value.focus
            if (!f.running) break
            val now = System.currentTimeMillis()
            val leftMs = f.endAt - now
            if (leftMs <= 0L) {
                vibrateDone(ctx)
                store.dispatch(Action.FocusComplete(now))
                break
            }
            val leftSec = ((leftMs + 999L) / 1000L).toInt()
            if (leftSec != f.secondsLeft) {
                store.dispatch(Action.FocusPatch(persist = false) { copy(secondsLeft = leftSec) })
            }
            // sleep exactly until the next whole-second boundary
            val untilNext = leftMs % 1000L
            delay(if (untilNext < 50L) untilNext + 1000L else untilNext)
        }
    }

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MetalFrame {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(Modifier.fillMaxWidth(0.82f)) {
                    FocusDial(progress = progress) {
                        Digits(
                            mmss(focus.secondsLeft),
                            fontSize = 40.sp
                        )
                        Text(
                            when {
                                focus.running -> if (focus.mode == "focus") t("focusRunning") else t("focusBreak")
                                focus.secondsLeft < phaseTotal -> t("focusPaused")
                                else -> t("focusReady")
                            },
                            style = TextStyle(
                                fontFamily = baseFamily(env),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 1.5.sp
                            ),
                            color = cardDim(),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        if (focus.mode == "break") {
                            Spacer(Modifier.height(6.dp))
                            FsChip {
                                FsIcon("hourglass", size = 10.dp, tint = cardText())
                                Text(
                                    t("focusBreak"),
                                    fontSize = 10.sp,
                                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold),
                                    color = cardText()
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    ChromeButton(
                        onClick = {
                            store.dispatch(Action.FocusReset(phaseTotal))
                        },
                        variant = ChromeVariant.Icon
                    ) { FsIcon("rotate-ccw", size = 16.dp) }

                    // chrome-round play/pause
                    Box(
                        Modifier
                            .height(84.dp)
                    ) {
                        ChromeRound(
                            running = focus.running,
                            onClick = {
                                if (focus.running) {
                                    val left = remainingSeconds(focus.endAt)
                                    store.dispatch(Action.FocusPatch { copy(running = false, secondsLeft = left, endAt = 0L) })
                                } else {
                                    val startAt = System.currentTimeMillis()
                                    val secs = if (focus.secondsLeft > 0) focus.secondsLeft else phaseTotal
                                    store.dispatch(
                                        Action.FocusPatch {
                                            copy(running = true, secondsLeft = secs, endAt = startAt + secs * 1000L)
                                        }
                                    )
                                }
                            }
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChromeSwitch(on = focus.dnd, onChange = { v -> store.dispatch(Action.FocusPatch { copy(dnd = v) }) })
                        Text(
                            t("dnd"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            color = cardDim()
                        )
                    }
                }

                Text(
                    "${t("dnd")} · ${if (focus.dnd) "ON" else "OFF"}",
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = cardDim()
                )
            }
        }

        // 3 stat mini cards
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FocusStat("flame", "${focus.longestMin}", t("sessionMin"), t("longest"), Modifier.weight(1f))
            FocusStat("brain-circuit", "${focus.minutesFocused}", t("sessionMin"), t("focusedMin"), Modifier.weight(1f))
            FocusStat("hourglass", "${focus.sessionsToday}", "×", t("sessionsToday"), Modifier.weight(1f))
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun FocusStat(icon: String, value: String, unit: String, label: String, modifier: Modifier = Modifier) {
    MetalFrame(modifier) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FsIcon(icon, size = 16.dp, tint = LocalFsEnv.current.theme.accent)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Digits(value, fontSize = 18.sp)
                Text(
                    unit,
                    style = TextStyle(fontFamily = baseFamily(LocalFsEnv.current), fontWeight = FontWeight.Bold, fontSize = 9.sp),
                    color = cardDim()
                )
            }
            Text(
                label,
                style = TextStyle(fontFamily = baseFamily(LocalFsEnv.current), fontWeight = FontWeight.Bold, fontSize = 9.sp),
                color = cardDim()
            )
        }
    }
}

package com.silvaai.futuresteps.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.silvaai.futuresteps.data.AppState
import com.silvaai.futuresteps.data.BaseCategories
import com.silvaai.futuresteps.data.Storage
import com.silvaai.futuresteps.data.Task
import com.silvaai.futuresteps.data.priorityColor
import com.silvaai.futuresteps.data.durText
import com.silvaai.futuresteps.data.subRatio
import com.silvaai.futuresteps.data.taskComplete
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.components.ConfirmCard
import com.silvaai.futuresteps.ui.components.Digits
import com.silvaai.futuresteps.ui.components.FsChip
import com.silvaai.futuresteps.ui.components.FsText
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.ProgressBar
import com.silvaai.futuresteps.ui.components.ProgressRing
import com.silvaai.futuresteps.ui.components.SubCheck
import com.silvaai.futuresteps.ui.components.animIn
import com.silvaai.futuresteps.ui.components.cardDim
import com.silvaai.futuresteps.ui.components.cardText
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily

@Composable
fun prioLabel(priority: String): String = when (priority) {
    "high" -> t("pHigh")
    "medium" -> t("pMed")
    else -> t("pLow")
}

@Composable
fun categoryLabel(category: String): String =
    if (category in BaseCategories || category == "cat_other") t(category)
    else category

fun windowLabel(task: Task): String = "${task.window.start} → ${task.window.end}"

// ---------------------------------------------------------------------------
// Task card — stripes/dots/text priority, chips, ring, accordion subs
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskCard(task: Task, index: Int, env: FsEnv, store: AppStore, onEdit: () -> Unit) {
    val theme = env.theme
    val ctx = LocalContext.current
    val openFail = t("openFailed")
    var confirmDelete by remember { mutableStateOf(false) }
    val ratio = subRatio(task)
    val complete = taskComplete(task)
    val prio = Color(priorityColor(task.priority))
    val striped = task.prioDisplay == "stripe"

    Box(Modifier.fillMaxWidth().animIn((index * 70).coerceAtMost(350))) {
        MetalFrame(paint = task.paint) {
            Box(Modifier.fillMaxWidth()) {
                // priority stripe (absolute inline-start bar with glow)
                if (striped) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .padding(start = 6.dp, top = 14.dp, bottom = 14.dp)
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .width(4.dp)
                                .drawBehind {
                                    drawRoundRect(
                                        color = prio,
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(99f, 99f)
                                    )
                                    drawRoundRect(
                                        color = prio.copy(alpha = 0.45f),
                                        topLeft = androidx.compose.ui.geometry.Offset(-3.dp.toPx(), 0f),
                                        size = androidx.compose.ui.geometry.Size(size.width + 6.dp.toPx(), size.height),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(99f, 99f)
                                    )
                                }
                        )
                    }
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (striped) 20.dp else 16.dp,
                            end = 16.dp,
                            top = 16.dp,
                            bottom = 14.dp
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (task.prioDisplay == "text") {
                                    Text(
                                        prioLabel(task.priority),
                                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 11.sp),
                                        color = prio
                                    )
                                }
                                FsText(
                                    task.title,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (complete) {
                                    Box(contentAlignment = Alignment.Center) {
                                        FsIcon("star-fill", size = 18.dp, tint = Color(0xFFFDE68A))
                                        FsIcon("star", size = 18.dp, tint = Color(0xFFB45309))
                                    }
                                }
                            }

                            // brief description — one collapsed line under the title,
                            // with a chevron to expand it fully and to fold it back
                            if (task.desc.isNotBlank()) {
                                var descOpen by remember(task.id) { mutableStateOf(false) }
                                var descOverflows by remember(task.id, task.desc) { mutableStateOf(false) }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    Text(
                                        task.desc,
                                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                        color = cardDim(),
                                        maxLines = if (descOpen) Int.MAX_VALUE else 1,
                                        overflow = TextOverflow.Ellipsis,
                                        onTextLayout = { if (!descOpen && it.hasVisualOverflow) descOverflows = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (descOpen || descOverflows) {
                                        ChromeButton(
                                            onClick = { descOpen = !descOpen },
                                            variant = ChromeVariant.IconSmall
                                        ) {
                                            FsIcon(if (descOpen) "chevron-up" else "chevron-down", size = 12.dp)
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            // wraps to as many lines as the chips need (attachments included)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (task.prioDisplay == "dot") {
                                    Box(
                                        Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .drawBehind { drawCircle(prio) }
                                    )
                                }
                                FsChip { ChipMeta(categoryLabel(task.category)) }
                                if (task.reminder.isNotBlank()) {
                                    FsChip {
                                        FsIcon("bell", size = 10.dp, tint = cardText())
                                        Digits(task.reminder, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                FsChip {
                                    FsIcon("clock-3", size = 10.dp, tint = cardText())
                                    Digits(windowLabel(task), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                val dur = durText(task, t("days"), t("hours"), t("minutes"))
                                if (dur.isNotBlank()) {
                                    FsChip {
                                        FsIcon("hourglass", size = 10.dp, tint = cardText())
                                        Digits(dur, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                // tappable attachments — links come first and open in the
                                // browser, files open in the system viewer (v1.6)
                                if (task.attachments.isNotEmpty()) {
                                    task.attachments.sortedBy { it.kind != "link" }.take(3).forEach { att ->
                                        FsChip(
                                            modifier = Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                if (!Storage.open(ctx, att)) {
                                                    Toast.makeText(ctx, openFail, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        ) {
                                            FsIcon(
                                                if (att.kind == "link") "link-2" else "paperclip",
                                                size = 10.dp,
                                                tint = cardText()
                                            )
                                            val short = if (att.name.length > 12) att.name.take(11) + "…" else att.name
                                            Text(
                                                short,
                                                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                                color = cardText(),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (task.attachments.size > 3) {
                                        FsChip {
                                            FsIcon("paperclip", size = 10.dp, tint = cardText())
                                            Digits("+${task.attachments.size - 3}", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        ProgressRing(ratio = ratio, size = 62.dp, stroke = 7.dp)
                    }

                    Spacer(Modifier.height(12.dp))
                    ProgressBar(ratio)

                    // subtasks accordion
                    var open by remember(task.id) { mutableStateOf(false) }
                    AnimatedVisibility(
                        visible = open,
                        enter = expandVertically(tween(380)),
                        exit = shrinkVertically(tween(280))
                    ) {
                        Column(
                            Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            task.subtasks.forEach { sub ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SubCheck(on = sub.done, onClick = {
                                        store.dispatch(Action.ToggleSub(task.id, sub.id))
                                    })
                                    Text(
                                        sub.title,
                                        style = TextStyle(
                                            fontFamily = baseFamily(env),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            textDecoration = if (sub.done) TextDecoration.LineThrough else null
                                        ),
                                        color = cardText().copy(alpha = if (sub.done) 0.55f else 1f)
                                    )
                                }
                            }
                            if (task.subtasks.isEmpty()) {
                                Text(
                                    t("noTasks"),
                                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                    color = cardDim()
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChromeButton(onClick = { open = !open }, variant = ChromeVariant.Small) {
                            FsIcon("chevron-down", size = 14.dp)
                            Digits(
                                "${task.subtasks.count { it.done }}/${task.subtasks.size}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        ChromeButton(onClick = onEdit, variant = ChromeVariant.IconSmall) {
                            FsIcon("pencil", size = 14.dp)
                        }
                        ChromeButton(
                            onClick = { confirmDelete = true },
                            variant = ChromeVariant.IconSmall,
                            ghost = true
                        ) {
                            FsIcon("trash", size = 14.dp, tint = Color(0xFFE8E8F0))
                        }
                    }
                }
            }
        }
    }

    // delete confirmation (v1.7) — a warning + explicit confirm, nothing is lost by accident
    if (confirmDelete) {
        ConfirmCard(
            title = t("confirmDelete"),
            itemName = task.title,
            message = t("confirmDeleteTask"),
            confirmLabel = t("confirmDeleteBtn"),
            cancelLabel = t("cancel"),
            onConfirm = {
                store.dispatch(Action.DeleteTask(task.id))
                confirmDelete = false
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
fun ChipMeta(text: String, fontSize: Int = 10) {
    val env = LocalFsEnv.current
    Text(
        text,
        style = TextStyle(
            fontFamily = baseFamily(env),
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize.sp
        ),
        color = cardText()
    )
}

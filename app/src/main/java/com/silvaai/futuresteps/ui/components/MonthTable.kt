package com.silvaai.futuresteps.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.DayEntry
import com.silvaai.futuresteps.data.DayRatings
import com.silvaai.futuresteps.data.MonthPdf
import com.silvaai.futuresteps.data.MonthPdfSpec
import com.silvaai.futuresteps.data.Plan
import com.silvaai.futuresteps.data.Storage
import com.silvaai.futuresteps.data.Task
import com.silvaai.futuresteps.data.ratingColor
import com.silvaai.futuresteps.data.ratingTextOn
import com.silvaai.futuresteps.data.todayKey
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.screens.SectionLabel
import com.silvaai.futuresteps.ui.screens.lettersFor
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.paint.parseHex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ---------------------------------------------------------------------------
// Monthly Days Table ("جدول الأيام الشهري") — Home section
//
// * current month + real system year (recomputed from the clock),
// * one column per weekday, one SQUARE cell per day. The day number sits in
//   the CENTRE of the cell (v1.9: no more per-cell pencil button — the whole
//   cell is one clean, easy tap target for the "passed" strike),
// * tap the cell BODY → diagonal line (top-right → bottom-left) strikes
//   through the number = day passed; tap again → the line is removed (undo
//   for accidental taps),
// * the PENCIL button in the section header (next to the export button and
//   the "!" help button) opens the month's day list (v1.9): one row per day —
//   number, weekday name, rating colour, markers — and tapping a row opens
//   the day window: rating (fills the cell), linked task cards, note,
// * "!" button next to the month name → full how-to / benefits window,
// * everything persists through AppStore / Repository like the rest of the app.
// ---------------------------------------------------------------------------

private fun localeFor(lang: String): Locale = when (lang) {
    "ar" -> Locale("ar")
    "es" -> Locale("es")
    "fr" -> Locale("fr")
    else -> Locale.US
}

private fun ratingLabelKey(rating: String): String = when (rating) {
    "excellent" -> "rtExcellent"
    "verygood" -> "rtVeryGood"
    "good" -> "rtGood"
    "average" -> "rtAverage"
    "bad" -> "rtBad"
    else -> "none"
}

/** "yyyy-MM-dd" key of a day of the month (same format as todayKey/history). */
private fun dayKeyOf(year: Int, month0: Int, day: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", year, month0 + 1, day)

/** First paint colour of a task card (its identity colour in the equalizer / task list). */
private fun taskDotColor(task: Task): Color = try {
    val hex = task.paint.colors.firstOrNull { it.length == 7 } ?: "#3B82F6"
    Color(android.graphics.Color.parseColor(hex))
} catch (e: Exception) {
    Color(0xFF3B82F6)
}

@Composable
fun MonthTableSection(
    tasks: List<Task>,
    dayEntries: Map<String, DayEntry>,
    monthNames: Map<String, String> = emptyMap(),
    plans: List<Plan> = emptyList(),
    storagePath: String = "",
    onAction: (Action) -> Unit
) {
    val env = LocalFsEnv.current
    var helpOpen by remember { mutableStateOf(false) }
    var exportOpen by remember { mutableStateOf(false) }
    var daysOpen by remember { mutableStateOf(false) }
    var openDayKey by remember { mutableStateOf<String?>(null) }
    val today = todayKey()

    // real system clock: current month + year (re-read whenever the day changes)
    val cal = Calendar.getInstance()
    val year = cal.get(Calendar.YEAR)
    val month0 = cal.get(Calendar.MONTH)
    // Arabic weeks start on Saturday, the other languages on Sunday — same letters as the weekly rhythm.
    val weekStart = if (env.lang == "ar") Calendar.SATURDAY else Calendar.SUNDAY
    val firstCal = Calendar.getInstance().apply { set(year, month0, 1, 0, 0, 0) }
    val daysInMonth = firstCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val lead = (firstCal.get(Calendar.DAY_OF_WEEK) - weekStart + 7) % 7
    val rowCount = (lead + daysInMonth + 6) / 7
        val monthName = SimpleDateFormat("MMMM", localeFor(env.lang)).format(firstCal.time)
        val weekdayLetters = lettersFor(env.lang)
        // the user's own title for THIS month (v1.8), keyed "yyyy-MM"
        val monthKey = String.format(Locale.US, "%04d-%02d", year, month0 + 1)
        val customMonth = monthNames[monthKey].orEmpty()

        // v2.0: the section opens EXPANDED by default (defaultOpen = true) so the whole
        // month is readable the moment the Home screen appears
        AccordionCard(icon = "calendar-range", title = t("monthTable"), defaultOpen = true) {
        // month name (the user's own title when set, v1.8) + real year + month-options
        // button + "!" help button (same line, opposite side)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsText(customMonth.ifBlank { monthName }, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Digits("$year", fontSize = 13.sp, color = cardDim())
            // v1.9: the day list — replaces the per-cell pencil button. Sits between
            // the year and the two v1.8 buttons (export + "!"), same IconSmall chrome
            ChromeButton(onClick = { daysOpen = true }, variant = ChromeVariant.IconSmall) {
                FsIcon("pencil", size = 14.dp)
            }
            ChromeButton(onClick = { exportOpen = true }, variant = ChromeVariant.IconSmall) {
                FsIcon("file-down", size = 14.dp)
            }
            ChromeButton(onClick = { helpOpen = true }, variant = ChromeVariant.IconSmall) {
                ChromeLabel("!", variant = ChromeVariant.IconSmall)
            }
        }

        // weekday header — one column per day of the week
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            weekdayLetters.forEach { letter ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    ChipText(letter, fontSize = 10)
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        // the month grid: rows of tall cells (v1.7: bigger than square — more room to
        // tap the day body and the corner pencil button comfortably)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until rowCount) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (c in 0 until 7) {
                        val day = r * 7 + c - lead + 1
                        if (day in 1..daysInMonth) {
                            val key = dayKeyOf(year, month0, day)
                            val entry = dayEntries[key]
                            MonthDayCell(
                                day = day,
                                entry = entry,
                                isToday = key == today,
                                isFuture = key > today,
                                onBodyTap = {
                                    // body tap: cross the day out; tap again to undo an accidental tap
                                    onAction(Action.SetDayPassed(key, !(entry?.passed ?: false)))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // v2.0.6: the notes UNDER the day cells — one line per noted day: the
        // day NUMBER alone, then the note in full exactly as the user wrote
        // it. Shown in the APP ONLY (the PDF export keeps its own paragraph
        // format); when no day carries a note the card stays exactly as it is
        val notedDays = (1..daysInMonth).mapNotNull { day ->
            val note = dayEntries[dayKeyOf(year, month0, day)]?.note?.trim().orEmpty()
            if (note.isNotEmpty()) day to note else null
        }
        if (notedDays.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                notedDays.forEach { (day, note) ->
                    val noteShape = RoundedCornerShape(9.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(noteShape)
                            .background(Brush.verticalGradient(listOf(env.theme.chipBgTop, env.theme.chipBgBottom)))
                            .border(1.dp, env.theme.chipBorder, noteShape)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // the day number alone — the day this note belongs to
                        Digits(
                            text = "$day",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = env.theme.accent
                        )
                        FsIcon("pencil", size = 11.dp, tint = cardDim())
                        // the note in full, exactly as the user wrote it
                        Text(
                            note,
                            style = TextStyle(
                                fontFamily = baseFamily(env),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = cardText(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    // ---- "!" how-to / benefits window ----
    if (helpOpen) {
        MonthHelpPopup(onDismiss = { helpOpen = false })
    }

    // ---- month options window (v1.8): custom name + PDF export ----
    if (exportOpen) {
        MonthExportPopup(
            monthKey = monthKey,
            initialName = customMonth,
            localeMonthName = monthName,
            year = year,
            month0 = month0,
            tasks = tasks,
            plans = plans,
            dayEntries = dayEntries,
            storagePath = storagePath,
            onAction = onAction,
            onDismiss = { exportOpen = false }
        )
    }

    // ---- month days list (v1.9): the header pencil button's window; tapping a
    // day opens the day window ABOVE it (dialogs stack), so editing several days
    // in a row needs no reopening ----
    if (daysOpen) {
        MonthDaysPickerPopup(
            year = year,
            month0 = month0,
            daysInMonth = daysInMonth,
            dayEntries = dayEntries,
            today = today,
            onPickDay = { key -> openDayKey = key },
            onDismiss = { daysOpen = false }
        )
    }

    // ---- day window (rating / linked tasks / note) ----
    openDayKey?.let { key ->
        val entry = dayEntries[key] ?: DayEntry()
        val day = key.substringAfterLast('-').toInt()
        val dateCal = Calendar.getInstance().apply { set(year, month0, day, 0, 0, 0) }
        val dayTitle = SimpleDateFormat("EEEE, d MMMM", localeFor(env.lang)).format(dateCal.time)
        androidx.compose.runtime.key(key) {
            DayPopup(
                title = dayTitle,
                isToday = key == today,
                entry = entry,
                tasks = tasks,
                plans = plans,
                onRate = { onAction(Action.RateDay(key, it)) },
                onToggleTask = { onAction(Action.ToggleDayTask(key, it)) },
                onTogglePlan = { onAction(Action.ToggleDayPlan(key, it)) },
                onNote = { onAction(Action.SetDayNote(key, it)) },
                onClear = {
                    onAction(Action.ClearDay(key))
                    openDayKey = null
                },
                onClose = { openDayKey = null }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// One square day cell
// ---------------------------------------------------------------------------

@Composable
private fun MonthDayCell(
    day: Int,
    entry: DayEntry?,
    isToday: Boolean,
    isFuture: Boolean,
    onBodyTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val rating = entry?.rating?.takeIf { it != "none" }
    val fill = if (rating != null) Color(ratingColor(rating)) else null
    val onFill = if (rating != null) Color(ratingTextOn(rating)) else theme.text
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier
            .aspectRatio(0.8f)   // v1.7: taller than wide — a bigger, easier tap target
            .clip(shape)
            .background(
                if (fill != null) Brush.verticalGradient(listOf(lerp(fill, Color.White, 0.22f), fill))
                else Brush.verticalGradient(listOf(theme.chipBgTop, theme.chipBgBottom))
            )
            .border(
                width = if (isToday) 1.5.dp else 1.dp,
                color = when {
                    isToday -> theme.accent
                    fill != null -> onFill.copy(alpha = 0.38f)
                    else -> theme.chipBorder
                },
                shape = shape
            )
            .drawWithContent {
                drawContent()
                if (entry?.passed == true) {
                    // diagonal line: physical top-right corner → physical bottom-left corner
                    val lineColor = if (rating != null) onFill else theme.textDim
                    val stroke = 2.dp.toPx()
                    drawLine(
                        color = lineColor.copy(alpha = 0.30f),
                        start = Offset(size.width, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = stroke * 2.4f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = lineColor,
                        start = Offset(size.width, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onBodyTap      // body tap: toggle the diagonal "passed" line
            )
    ) {
        // day number — CENTRED in the cell; the "passed" diagonal strikes through
        // it like a strike-through, which is exactly its meaning. v1.9: the whole
        // cell is the tap target — the per-cell pencil button is gone; the day
        // window opens from the pencil button in the section header (day list)
        Digits(
            text = "$day",
            fontSize = 14.sp,
            color = when {
                fill != null -> onFill
                isToday -> theme.accent
                isFuture -> theme.textDim.copy(alpha = 0.55f)
                else -> theme.text
            },
            modifier = Modifier.align(Alignment.Center)
        )
        // micro markers (linked tasks / linked plans / note) — physical bottom-right corner.
        // v2.0.7: isNotBlank — a note of pure spaces (the user just opened the
        // field) marks nothing
        if (entry != null && (entry.taskIds.isNotEmpty() || entry.planIds.isNotEmpty() || entry.note.isNotBlank())) {
            Row(
                Modifier
                    .align(if (rtl) Alignment.BottomStart else Alignment.BottomEnd)
                    .padding(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (entry.taskIds.isNotEmpty()) {
                    FsIcon("list-checks", size = 10.dp, tint = if (fill != null) onFill else cardDim())
                }
                if (entry.planIds.isNotEmpty()) {
                    FsIcon("route", size = 10.dp, tint = if (fill != null) onFill else cardDim())
                }
                if (entry.note.isNotBlank()) {
                    FsIcon("pencil", size = 10.dp, tint = if (fill != null) onFill else cardDim())
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Day window: rating + linked task cards + note
// ---------------------------------------------------------------------------

@Composable
private fun DayPopup(
    title: String,
    isToday: Boolean,
    entry: DayEntry,
    tasks: List<Task>,
    plans: List<Plan>,
    onRate: (String) -> Unit,
    onToggleTask: (String) -> Unit,
    onTogglePlan: (String) -> Unit,
    onNote: (String) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    val env = LocalFsEnv.current
    var tasksOpen by remember { mutableStateOf(entry.taskIds.isNotEmpty()) }
    var plansOpen by remember { mutableStateOf(entry.planIds.isNotEmpty()) }
    var noteOpen by remember { mutableStateOf(entry.note.isNotEmpty()) }

    ModalCard(onDismiss = onClose) {
        // header — weekday + date, small "today / passed" chips, close button
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    title,
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 16.sp),
                    color = cardText()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isToday) {
                        FsChip { ChipText(t("tToday")) }
                    }
                    if (entry.passed) {
                        FsChip {
                            FsIcon("check", size = 10.dp, tint = cardDim())
                            ChipText(t("mtPassed"))
                        }
                    }
                }
            }
            ChromeButton(onClick = onClose, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }

        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ---- rating: fills the cell with the chosen colour ----
            SectionLabel(t("mtRating"))
            DayRatings.forEach { rating ->
                RatingOption(
                    label = t(ratingLabelKey(rating)),
                    color = Color(ratingColor(rating)),
                    selected = entry.rating == rating,
                    onClick = { onRate(if (entry.rating == rating) "none" else rating) }
                )
            }

            // ---- link task cards ----
            ChromeButton(
                onClick = { tasksOpen = !tasksOpen },
                variant = ChromeVariant.Small,
                modifier = Modifier.fillMaxWidth()
            ) {
                FsIcon("link-2", size = 13.dp)
                ChromeLabel(
                    t("mtLinkTasks") + if (entry.taskIds.isNotEmpty()) " · ${entry.taskIds.size}" else "",
                    variant = ChromeVariant.Small
                )
                Spacer(Modifier.weight(1f))
                FsIcon(if (tasksOpen) "chevron-up" else "chevron-down", size = 13.dp)
            }
            AnimatedVisibility(
                visible = tasksOpen,
                enter = expandVertically(tween(300, easing = FsEasing)),
                exit = shrinkVertically(tween(240))
            ) {
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (tasks.isEmpty()) {
                        Text(
                            t("mtNoTasksToLink"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            color = cardDim(),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        )
                    } else {
                        tasks.forEach { task ->
                            val linked = task.id in entry.taskIds
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onToggleTask(task.id) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SubCheck(on = linked, onClick = { onToggleTask(task.id) })
                                val dot = taskDotColor(task)
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .drawBehind {
                                            drawCircle(Brush.verticalGradient(listOf(lerp(dot, Color.White, 0.35f), dot)))
                                        }
                                )
                                Text(
                                    task.title,
                                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                    color = cardText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // ---- link achievement-track plans (v2.0): sits right under the task-link
            // button and lists the plans the user created in the Tracks screen ----
            ChromeButton(
                onClick = { plansOpen = !plansOpen },
                variant = ChromeVariant.Small,
                modifier = Modifier.fillMaxWidth()
            ) {
                FsIcon("route", size = 13.dp)
                ChromeLabel(
                    t("mtLinkPlans") + if (entry.planIds.isNotEmpty()) " · ${entry.planIds.size}" else "",
                    variant = ChromeVariant.Small
                )
                Spacer(Modifier.weight(1f))
                FsIcon(if (plansOpen) "chevron-up" else "chevron-down", size = 13.dp)
            }
            AnimatedVisibility(
                visible = plansOpen,
                enter = expandVertically(tween(300, easing = FsEasing)),
                exit = shrinkVertically(tween(240))
            ) {
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (plans.isEmpty()) {
                        Text(
                            t("mtNoPlansToLink"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            color = cardDim(),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        )
                    } else {
                        plans.forEach { plan ->
                            val linked = plan.id in entry.planIds
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onTogglePlan(plan.id) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SubCheck(on = linked, onClick = { onTogglePlan(plan.id) })
                                val dot: Color = parseHex(plan.chartColor)
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .drawBehind {
                                            drawCircle(Brush.verticalGradient(listOf(lerp(dot, Color.White, 0.35f), dot)))
                                        }
                                )
                                Text(
                                    plan.name,
                                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                    color = cardText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // ---- note ----
            ChromeButton(
                onClick = { noteOpen = !noteOpen },
                variant = ChromeVariant.Small,
                modifier = Modifier.fillMaxWidth()
            ) {
                FsIcon("pencil", size = 13.dp)
                ChromeLabel(
                    t("mtNote") + if (entry.note.isNotBlank()) " ·" else "",
                    variant = ChromeVariant.Small
                )
                Spacer(Modifier.weight(1f))
                FsIcon(if (noteOpen) "chevron-up" else "chevron-down", size = 13.dp)
            }
            AnimatedVisibility(
                visible = noteOpen,
                enter = expandVertically(tween(300, easing = FsEasing)),
                exit = shrinkVertically(tween(240))
            ) {
                MetalInput(
                    value = entry.note,
                    onValueChange = onNote,
                    placeholder = t("mtNotePlaceholder"),
                    singleLine = false,
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }

            // ---- footer: clear the day / done ----
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ChromeButton(
                    onClick = onClear,
                    ghost = true,
                    variant = ChromeVariant.Small,
                    modifier = Modifier.weight(1f)
                ) {
                    ChromeLabel(t("mtClearDay"), variant = ChromeVariant.Small, ghost = true)
                }
                ChromeButton(
                    onClick = onClose,
                    capsule = true,
                    variant = ChromeVariant.Small,
                    modifier = Modifier.weight(1f)
                ) {
                    ChromeLabel(t("mtDone"), variant = ChromeVariant.Small, capsule = true)
                }
            }
        }
    }
}

/** One selectable rating row (chip/segment grammar of the design system, tinted by its colour). */
@Composable
private fun RatingOption(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val shape = RoundedCornerShape(11.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(
                if (selected) Brush.verticalGradient(
                    listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0.14f))
                )
                else Brush.verticalGradient(listOf(theme.chipBgTop, theme.chipBgBottom))
            )
            .border(1.5.dp, if (selected) color else theme.chipBorder, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val dot = lerp(color, Color.White, 0.35f)
        Box(
            Modifier
                .size(14.dp)
                .clip(CircleShape)
                .drawBehind { drawCircle(Brush.verticalGradient(listOf(dot, color))) }
        )
        Text(
            label,
            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
            color = cardText(),
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            FsIcon("check", size = 15.dp, tint = color)
        }
    }
}

// ---------------------------------------------------------------------------
// "!" — how to use the table & what it gives you
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthHelpPopup(onDismiss: () -> Unit) {
    val env = LocalFsEnv.current
    ModalCard(onDismiss = onDismiss) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsIcon("calendar-range", size = 17.dp, tint = cardDim())
            FsText(t("monthTable"), fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }
        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                t("mtHelpTitle"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                color = cardDim()
            )
            Text(
                t("mtHelpBody"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 20.sp),
                color = cardText()
            )
            // rating colour legend
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayRatings.forEach { rating ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val c = Color(ratingColor(rating))
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .drawBehind {
                                    drawCircle(Brush.verticalGradient(listOf(lerp(c, Color.White, 0.35f), c)))
                                }
                        )
                        Text(
                            t(ratingLabelKey(rating)),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                            color = cardText()
                        )
                    }
                }
            }
            ChromeButton(
                onClick = onDismiss,
                capsule = true,
                variant = ChromeVariant.Normal,
                modifier = Modifier.fillMaxWidth()
            ) {
                ChromeLabel(t("close"), capsule = true)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Month options window (v1.8): an optional user title for the month + the PDF
// export. The PDF carries the title, the month's number within the year and the
// year, a picture of the days table with its rating colours, and below it one
// entry per day with the note and the names of the linked tasks. Files land in a
// "<monthTable>" subfolder (named in the app language) inside the storage folder
// the user picked in Settings.
// ---------------------------------------------------------------------------
@Composable
private fun MonthExportPopup(
    monthKey: String,
    initialName: String,
    localeMonthName: String,
    year: Int,
    month0: Int,
    tasks: List<Task>,
    plans: List<Plan>,
    dayEntries: Map<String, DayEntry>,
    storagePath: String,
    onAction: (Action) -> Unit,
    onDismiss: () -> Unit
) {
    val env = LocalFsEnv.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var nameDraft by remember(initialName) { mutableStateOf(initialName) }
    var exporting by remember { mutableStateOf(false) }
    // null = idle · "" = failed · anything else = the file that was written
    var result by remember { mutableStateOf<String?>(null) }

    val tree = remember(storagePath) {
        if (storagePath.startsWith("content://")) runCatching { Uri.parse(storagePath) }.getOrNull() else null
    }

    // the storage folder: granted by the system folder picker (same as the Settings
    // section, so the user can fix it right here) — no permission needed
    // attachments folder: notice -> permission dialogs -> system folder picker (see FolderChooser.kt)
    val chooseFolder = rememberFolderChooser { uri -> onAction(Action.Settings { copy(storagePath = uri.toString()) }) }

    // everything the PDF builder needs is resolved HERE in composable scope (t()
    // reads a composition local and cannot run inside a plain lambda); the build
    // itself then runs on Dispatchers.IO with the captured spec
    val monthWord = t("pdfMonthWord")
    val yearWord = t("pdfYearWord")
    val dayWord = t("pdfDayWord")
    val noteTag = t("pdfNoteTag")
    val tasksTag = t("pdfTasksTag")
    val plansTag = t("pdfPlansTag")
    val ratingTag = t("pdfRatingTag")
    val rlExcellent = t(ratingLabelKey("excellent"))
    val rlVeryGood = t(ratingLabelKey("verygood"))
    val rlGood = t(ratingLabelKey("good"))
    val rlAverage = t(ratingLabelKey("average"))
    val rlBad = t(ratingLabelKey("bad"))
    val weekdays = lettersFor(env.lang)
    val monthFolderName = t("monthTable")
    val pdfSpec = MonthPdfSpec(
        lang = env.lang,
        year = year,
        month0 = month0,
        customName = nameDraft.trim(),
        localeMonthName = localeMonthName,
        entries = dayEntries,
        tasks = tasks,
        plans = plans,
        weekdays = weekdays,
        monthWord = monthWord,
        yearWord = yearWord,
        dayWord = dayWord,
        noteTag = noteTag,
        tasksTag = tasksTag,
        plansTag = plansTag,
        ratingTag = ratingTag,
        ratingLabels = mapOf(
            "excellent" to rlExcellent, "verygood" to rlVeryGood, "good" to rlGood,
            "average" to rlAverage, "bad" to rlBad
        )
    )

    fun doExport() {
        val t = tree ?: return
        if (exporting) return
        // exporting also saves the typed title, so what the user sees is what lands
        // in the PDF header — nothing gets lost by forgetting the save button
        if (nameDraft.trim() != initialName) onAction(Action.SetMonthName(monthKey, nameDraft))
        exporting = true
        result = null
        val spec = pdfSpec
        val folderName = monthFolderName
        val title = nameDraft.trim().ifBlank { initialName }.ifBlank { localeMonthName }
        val fileName = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(60)
            .ifBlank { "month" } + " $year-${String.format(Locale.US, "%02d", month0 + 1)}.pdf"
        scope.launch(Dispatchers.IO) {
            val written = runCatching {
                val bytes = MonthPdf.build(spec)
                val dir = Storage.ensureMonthDir(ctx, t, folderName) ?: return@runCatching null
                Storage.writeBytes(ctx, dir, fileName, "application/pdf", bytes)
            }.getOrNull()
            exporting = false
            result = written?.name ?: ""
        }
    }

    ModalCard(onDismiss = onDismiss) {
        // header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsIcon("file-down", size = 17.dp, tint = cardDim())
            FsText(t("monthOptions"), fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }

        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---- 1) optional month name ----
            SectionLabel(t("monthNameLabel"))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetalInput(
                    nameDraft,
                    { nameDraft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = t("monthNameLabel")
                )
                ChromeButton(
                    onClick = { onAction(Action.SetMonthName(monthKey, nameDraft)) },
                    variant = ChromeVariant.Small
                ) {
                    FsIcon("check", size = 12.dp)
                    ChromeLabel(t("save"), variant = ChromeVariant.Small)
                }
            }

            // ---- 2) PDF export ----
            SectionLabel(t("exportPdf"))
            Text(
                t("exportFolderHint"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                color = cardDim()
            )
            if (tree == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        t("folderNotSet"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = cardText(),
                        modifier = Modifier.weight(1f)
                    )
                    ChromeButton(
                        onClick = { chooseFolder() },
                        variant = ChromeVariant.Small
                    ) {
                        FsIcon("folder-open", size = 13.dp)
                        ChromeLabel(t("chooseFolder"), variant = ChromeVariant.Small)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FsIcon("folder-open", size = 13.dp, tint = env.theme.accent)
                    Text(
                        Storage.folderLabel(tree) + " / " + monthFolderName,
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = cardText(),
                        maxLines = 1
                    )
                }
                ChromeButton(
                    onClick = { doExport() },
                    capsule = true,
                    enabled = !exporting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FsIcon("file-down", size = 17.dp, tint = env.theme.capsule.text)
                    ChromeLabel(if (exporting) t("exporting") else t("exportPdf"), capsule = true)
                }
                when {
                    result != null && result!!.isEmpty() -> Text(
                        t("exportFailed"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                        color = Color(0xFFEF4444)
                    )
                    result != null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FsIcon("check", size = 13.dp, tint = env.theme.accent)
                        Text(
                            t("exportedTo") + " " + result,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                            color = env.theme.accent,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Month days list (v1.9): opened by the pencil button in the section header
// (it replaced the per-cell pencil button). One row per day — a number chip in
// the day's rating colour, the weekday name (struck through when the day was
// passed), small markers for linked tasks / note. Tapping a row opens the same
// day window the corner pencil used to open: rating, linked tasks, note.
// ---------------------------------------------------------------------------
@Composable
private fun MonthDaysPickerPopup(
    year: Int,
    month0: Int,
    daysInMonth: Int,
    dayEntries: Map<String, DayEntry>,
    today: String,
    onPickDay: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val weekdayFmt = remember(env.lang) { SimpleDateFormat("EEEE", localeFor(env.lang)) }

    ModalCard(onDismiss = onDismiss) {
        // header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsIcon("pencil", size = 17.dp, tint = cardDim())
            FsText(t("monthDaysTitle"), fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }

        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                t("monthDaysHint"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                color = cardDim()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (day in 1..daysInMonth) {
                    val key = dayKeyOf(year, month0, day)
                    val entry = dayEntries[key]
                    val rating = entry?.rating?.takeIf { it != "none" }
                    val fill = if (rating != null) Color(ratingColor(rating)) else null
                    val onFill = if (rating != null) Color(ratingTextOn(rating)) else theme.text
                    val passed = entry?.passed == true
                    val isToday = key == today
                    val cal = Calendar.getInstance().apply { set(year, month0, day, 0, 0, 0) }
                    val weekday = weekdayFmt.format(cal.time)
                    val rowShape = RoundedCornerShape(10.dp)

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(Brush.verticalGradient(listOf(theme.chipBgTop, theme.chipBgBottom)))
                            .border(1.dp, if (isToday) theme.accent else theme.chipBorder, rowShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onPickDay(key) }
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // day number chip — carries the day's rating colour
                        val chipShape = RoundedCornerShape(8.dp)
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(chipShape)
                                .background(
                                    if (fill != null) Brush.verticalGradient(listOf(lerp(fill, Color.White, 0.22f), fill))
                                    else Brush.verticalGradient(listOf(theme.chipBgTop, theme.chipBgBottom))
                                )
                                .border(
                                    1.dp,
                                    if (fill != null) onFill.copy(alpha = 0.38f) else theme.chipBorder,
                                    chipShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Digits(
                                text = "$day",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (fill != null) onFill else if (isToday) theme.accent else theme.text
                            )
                        }
                        // weekday name — struck through + dimmed when the day was passed
                        Text(
                            weekday,
                            style = TextStyle(
                                fontFamily = baseFamily(env),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textDecoration = if (passed) TextDecoration.LineThrough else null
                            ),
                            color = when {
                                isToday -> theme.accent
                                passed -> theme.textDim
                                else -> cardText()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        // the same micro markers the grid cells keep
                        if (entry != null && (entry.taskIds.isNotEmpty() || entry.planIds.isNotEmpty() || entry.note.isNotEmpty())) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (entry.taskIds.isNotEmpty()) {
                                    FsIcon("list-checks", size = 12.dp, tint = cardDim())
                                }
                                if (entry.planIds.isNotEmpty()) {
                                    FsIcon("route", size = 12.dp, tint = cardDim())
                                }
                                if (entry.note.isNotEmpty()) {
                                    FsIcon("pencil", size = 12.dp, tint = cardDim())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.silvaai.futuresteps.data

import com.silvaai.futuresteps.ui.paint.PaintSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SubTask(val id: String, val title: String, val done: Boolean = false)

/**
 * One attached source of a task:
 * * kind "link" — [uri] holds the URL (opens in the browser when tapped),
 * * other kinds (pdf, jpg, mp4, "file"…) — [uri] holds the SAF Uri of the COPY that
 *   was placed inside the task's own subfolder of the storage folder chosen in Settings.
 */
data class Attachment(val id: String, val name: String, val kind: String, val uri: String = "")

data class Duration(val days: Int = 0, val hours: Int = 1, val minutes: Int = 0) {
    fun totalMinutes(): Int = days * 24 * 60 + hours * 60 + minutes
}

data class TimeWindow(val start: String = "09:00", val end: String = "10:00")

data class Task(
    val id: String,
    val title: String,
    val desc: String = "",                 // brief description — one-line preview under the title
    val category: String = "cat_personal",
    val priority: String = "medium",       // high | medium | low
    val prioDisplay: String = "dot",       // text | stripe | dot
    val paint: PaintSpec = PaintSpec("solid", listOf("#4338CA"), 0, "none", 0.92f),
    val subtasks: List<SubTask> = emptyList(),
    val reminder: String = "",
    val duration: Duration = Duration(),
    val window: TimeWindow = TimeWindow(),
    val attachments: List<Attachment> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class Quote(val id: String, val text: String, val paint: PaintSpec)

data class Stage(val id: String, val label: String, val percent: Int)

data class Plan(
    val id: String,
    val name: String,
    val desc: String = "",
    val category: String = "cat_personal",   // same classification system as the task cards
    val chart: String = "bar",               // bar | dot
    val dotsLinked: Boolean = true,
    /** bars only: true = 3D (extruded) columns, false = flat columns */
    val bar3d: Boolean = false,
    val chartColor: String = "#38BDF8",
    val paint: PaintSpec = PaintSpec(),
    val stages: List<Stage> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) {
    fun average(): Int =
        if (stages.isEmpty()) 0 else stages.sumOf { it.percent } / stages.size
}

data class FocusState(
    val secondsLeft: Int = 1500,
    val running: Boolean = false,
    val mode: String = "focus",            // focus | break
    val sessionsToday: Int = 0,
    val longestMin: Int = 0,
    val minutesFocused: Int = 0,
    val dnd: Boolean = false,
    val lastDay: String = todayKey(),
    /** wall-clock time (ms) when the running phase ends; 0 when paused. Lets the timer cost zero CPU off-screen. */
    val endAt: Long = 0L
)

data class Settings(
    val lang: String = "en",
    val theme: String = "dark",
    val font: String = "chrome",
    val eqView: String = "disc",           // disc | bar
    val storagePath: String = "app-private",
    val focusMin: Int = 25,
    val breakMin: Int = 5,
    val firstLaunch: Boolean = true,
    val langChosen: Boolean = false
)

data class DayStat(val done: Int = 0, val total: Int = 0)

/**
 * One day of the "Monthly Days Table" (keyed "yyyy-MM-dd"):
 * * [passed] — the day was crossed out with the diagonal line (top-right → bottom-left),
 * * [rating] — day rating (DayRatings ids or "none"), the cell fills with that colour,
 * * [taskIds] — task cards linked to this day,
 * * [planIds] — achievement-track plans linked to this day (v2.0),
 * * [note] — free text note for this day.
 */
data class DayEntry(
    val passed: Boolean = false,
    val rating: String = "none",
    val taskIds: List<String> = emptyList(),
    val planIds: List<String> = emptyList(),
    val note: String = ""
)

/** Rating ids of the monthly days table, best → worst. */
val DayRatings = listOf("excellent", "verygood", "good", "average", "bad")

/** Fill colour of each rating: excellent = blue, very good = purple, good = yellow, average = orange, bad = red. */
fun ratingColor(rating: String): Long = when (rating) {
    "excellent" -> 0xFF2563EB
    "verygood" -> 0xFF8B5CF6
    "good" -> 0xFFFACC15
    "average" -> 0xFFF97316
    "bad" -> 0xFFEF4444
    else -> 0L
}

/**
 * Text colour on top of a [ratingColor] fill (v2.0: white on EVERY rating, including the
 * yellow "good" one, so text and the "day passed" strike line look identical across all cells).
 */
fun ratingTextOn(rating: String): Long = 0xFFFFFFFF

data class AppState(
    val settings: Settings = Settings(),
    val tasks: List<Task> = emptyList(),
    val quotes: List<Quote> = emptyList(),
    val quotePaint: PaintSpec = PaintSpec("gradient", listOf("#155E75", "#0F766E"), 120, "none", 0.92f),
    val plans: List<Plan> = emptyList(),
    val focus: FocusState = FocusState(),
    val history: Map<String, DayStat> = emptyMap(),
    val dayEntries: Map<String, DayEntry> = emptyMap(),   // monthly days table (yyyy-MM-dd → entry)
    val monthNames: Map<String, String> = emptyMap(),     // user's custom month titles (yyyy-MM → name, v1.8)
    val screen: String = "home",           // home | tasks | stats | focus | tracks | settings
    val showOnboarding: Boolean = true
)

// ---------------------------------------------------------------------------
// Helpers (ported from the original reducer utils)
// ---------------------------------------------------------------------------

fun todayKey(date: Date = Date()): String {
    val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return f.format(date)
}

/** Key ("yyyy-MM-dd") of the day [daysAgo] days before today (DST-safe). */
fun dayKeyAgo(daysAgo: Int): String {
    val cal = java.util.Calendar.getInstance()
    cal.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
    return todayKey(cal.time)
}

/** 0 = Sunday … 6 = Saturday for the day [daysAgo] days before today. */
fun dayOfWeekAgo(daysAgo: Int): Int {
    val cal = java.util.Calendar.getInstance()
    cal.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
    return cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
}

fun subRatio(t: Task): Float =
    if (t.subtasks.isEmpty()) 0f
    else t.subtasks.count { it.done }.toFloat() / t.subtasks.size

fun taskComplete(t: Task): Boolean = t.subtasks.isNotEmpty() && t.subtasks.all { it.done }

fun priorityColor(priority: String): Long = when (priority) {
    "high" -> 0xFFEF4444
    "medium" -> 0xFFF59E0B
    else -> 0xFF22C55E
}

val BaseCategories = listOf("cat_personal", "cat_scientific", "cat_study", "cat_work", "cat_life")

/** "1h 30m" style label of a task duration (units come from the translations). */
fun durText(t: Task, daysUnit: String, hoursUnit: String, minutesUnit: String): String {
    val parts = ArrayList<String>()
    if (t.duration.days > 0) parts.add("${t.duration.days}$daysUnit")
    if (t.duration.hours > 0) parts.add("${t.duration.hours}$hoursUnit")
    if (t.duration.minutes > 0) parts.add("${t.duration.minutes}$minutesUnit")
    return parts.joinToString(" ")
}

/**
 * Current achievement streak (consecutive days with at least one completed task), exactly like the
 * original app: today may still be empty without breaking the streak.
 */
fun currentStreak(history: Map<String, DayStat>, anyTaskDone: Boolean): Int {
    var n = 0
    for (i in 0 until 365) {
        val rec = history[dayKeyAgo(i)]
        if (rec != null && rec.done > 0) n++
        else if (i == 0 && rec == null) continue
        else break
    }
    return maxOf(n, if (anyTaskDone) 1 else 0)
}

package com.silvaai.futuresteps.state

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.silvaai.futuresteps.data.AppState
import com.silvaai.futuresteps.data.DayEntry
import com.silvaai.futuresteps.data.DayStat
import com.silvaai.futuresteps.data.FocusState
import com.silvaai.futuresteps.data.Plan
import com.silvaai.futuresteps.data.Quote
import com.silvaai.futuresteps.data.Repository
import com.silvaai.futuresteps.data.Task
import com.silvaai.futuresteps.data.taskComplete
import com.silvaai.futuresteps.data.todayKey
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.ui.paint.PaintSpec
import java.util.UUID
import com.silvaai.futuresteps.data.Settings as AppSettings

sealed class Action {
    data class Screen(val screen: String) : Action()
    data class Settings(val patch: AppSettings.() -> AppSettings) : Action()
    object FinishOnboarding : Action()
    object ShowOnboarding : Action()
    data class AddTask(val task: Task) : Action()
    data class UpdateTask(val task: Task) : Action()
    data class DeleteTask(val id: String) : Action()
    data class ToggleSub(val taskId: String, val subId: String) : Action()
    data class AddQuote(val quote: Quote) : Action()
    data class UpdateQuote(val quote: Quote) : Action()
    data class DeleteQuote(val id: String) : Action()
    data class QuotePaint(val paint: PaintSpec) : Action()
    data class UpsertPlan(val plan: Plan) : Action()
    data class DeletePlan(val id: String) : Action()
    data class FocusPatch(val persist: Boolean = true, val patch: FocusState.() -> FocusState) : Action()
    data class FocusReset(val seconds: Int) : Action()
    /** The running phase reached its end at [nowMs] (wall clock). */
    data class FocusComplete(val nowMs: Long) : Action()
    /** Monthly days table: mark / unmark a day as passed (diagonal line). */
    data class SetDayPassed(val key: String, val passed: Boolean) : Action()
    /** Monthly days table: rate a day ([rating] is a DayRatings id, "none" clears the rating). */
    data class RateDay(val key: String, val rating: String) : Action()
    /** Monthly days table: link / unlink one task card to a day. */
    data class ToggleDayTask(val key: String, val taskId: String) : Action()
    /** Monthly days table: link / unlink one achievement-track plan to a day (v2.0). */
    data class ToggleDayPlan(val key: String, val planId: String) : Action()
    /** Monthly days table: set the note of a day. */
    data class SetDayNote(val key: String, val text: String) : Action()
    /** Monthly days table: wipe everything recorded for a day. */
    data class ClearDay(val key: String) : Action()
    /** Monthly days table: the user's own title for one month (yyyy-MM key; blank clears it). */
    data class SetMonthName(val key: String, val name: String) : Action()
}

class AppStore(private val repo: Repository) {

    private val _state = mutableStateOf(repo.load())
    val state: State<AppState> = _state

    /** True while the activity is visible; background work (the focus ticker) stops when false. */
    private val _foreground = mutableStateOf(true)
    var foreground: Boolean
        get() = _foreground.value
        set(v) { _foreground.value = v }

    fun dispatch(action: Action) {
        if (action == Action.FinishOnboarding) repo.markVersionSeen()
        val next = reduce(_state.value, action)
        _state.value = next
        // The 1-second timer ticks are never written to disk (saves battery / flash wear).
        val shouldPersist = when (action) {
            is Action.FocusPatch -> action.persist
            else -> true
        }
        if (shouldPersist) repo.save(next)
    }

    /** Persist the latest state (called when the app leaves the foreground). */
    fun flush() {
        repo.save(_state.value)
    }

    /** JSON text of everything the user created (for "Export backup"). */
    fun backupJson(): String = repo.exportJson(_state.value)

    /** Replaces the whole app state from a backup file. Returns false if the file is not valid. */
    fun restore(raw: String): Boolean {
        val restored = repo.parse(raw) ?: return false
        val next = restored.copy(screen = "settings", showOnboarding = false)
        _state.value = next
        repo.save(next)
        return true
    }

    fun translations(): Map<String, String> = Strings.forLang(_state.value.settings.lang)

    private fun reduce(s: AppState, a: Action): AppState = when (a) {
        is Action.Screen -> s.copy(screen = a.screen)
        is Action.Settings -> {
            val patchFn = a.patch
            val newSettings = patchFn(s.settings)
            val focus = if (s.focus.running) s.focus
            else s.focus.copy(
                secondsLeft = 60 * (if (s.focus.mode == "break") newSettings.breakMin else newSettings.focusMin),
                endAt = 0L
            )
            s.copy(settings = newSettings, focus = focus)
        }
        Action.FinishOnboarding -> s.copy(
            showOnboarding = false,
            settings = s.settings.copy(langChosen = true, firstLaunch = false)
        )
        Action.ShowOnboarding -> s.copy(showOnboarding = true)
        is Action.AddTask -> s.copy(tasks = listOf(a.task) + s.tasks)
        is Action.UpdateTask -> s.copy(tasks = s.tasks.map { if (it.id == a.task.id) a.task else it })
        is Action.DeleteTask -> s.copy(tasks = s.tasks.filter { it.id != a.id })
        is Action.ToggleSub -> {
            val tasks = s.tasks.map { t ->
                if (t.id == a.taskId) t.copy(
                    subtasks = t.subtasks.map { st ->
                        if (st.id == a.subId) st.copy(done = !st.done) else st
                    }
                ) else t
            }
            val done = tasks.count { taskComplete(it) }
            s.copy(tasks = tasks, history = s.history + (todayKey() to DayStat(done, tasks.size)))
        }
        is Action.AddQuote -> s.copy(quotes = listOf(a.quote) + s.quotes)
        is Action.UpdateQuote -> s.copy(quotes = s.quotes.map { if (it.id == a.quote.id) a.quote else it })
        is Action.DeleteQuote -> s.copy(quotes = s.quotes.filter { it.id != a.id })
        is Action.QuotePaint -> s.copy(quotePaint = a.paint)
        is Action.UpsertPlan -> {
            val exists = s.plans.any { it.id == a.plan.id }
            s.copy(plans = if (exists) s.plans.map { if (it.id == a.plan.id) a.plan else it } else s.plans + a.plan)
        }
        is Action.DeletePlan -> s.copy(plans = s.plans.filter { it.id != a.id })
        is Action.FocusPatch -> {
            val patchFn = a.patch
            s.copy(focus = patchFn(s.focus))
        }
        is Action.FocusReset -> s.copy(
            focus = s.focus.copy(running = false, secondsLeft = a.seconds, endAt = 0L)
        )
        is Action.FocusComplete -> {
            val f = s.focus
            val st = s.settings
            if (f.mode == "focus") {
                val mins = st.focusMin
                s.copy(
                    focus = f.copy(
                        mode = "break",
                        secondsLeft = st.breakMin * 60,
                        sessionsToday = f.sessionsToday + 1,
                        minutesFocused = f.minutesFocused + mins,
                        longestMin = maxOf(f.longestMin, mins),
                        running = false,
                        endAt = 0L
                    )
                )
            } else {
                s.copy(focus = f.copy(mode = "focus", secondsLeft = st.focusMin * 60, running = false, endAt = 0L))
            }
        }
        is Action.SetDayPassed -> withDay(s, a.key) { it.copy(passed = a.passed) }
        is Action.RateDay -> withDay(s, a.key) { it.copy(rating = a.rating) }
        is Action.ToggleDayTask -> withDay(s, a.key) {
            val ids = if (a.taskId in it.taskIds) it.taskIds - a.taskId else it.taskIds + a.taskId
            it.copy(taskIds = ids)
        }
        is Action.ToggleDayPlan -> withDay(s, a.key) {
            val ids = if (a.planId in it.planIds) it.planIds - a.planId else it.planIds + a.planId
            it.copy(planIds = ids)
        }
        // v2.0.7: the note is stored EXACTLY as typed — no trimming here.
        // Trimming on every keystroke used to eat every space between the
        // words and every Enter newline while the user was still typing;
        // the display and the export trim for THEMSELVES when they need to
        is Action.SetDayNote -> withDay(s, a.key) { it.copy(note = a.text) }
        is Action.ClearDay -> s.copy(dayEntries = s.dayEntries - a.key)
        is Action.SetMonthName -> {
            val clean = a.name.trim()
            s.copy(monthNames = if (clean.isBlank()) s.monthNames - a.key else s.monthNames + (a.key to clean))
        }
    }

    /** Applies [patch] to the entry of one day; drops the key again when nothing is left on it. */
    private fun withDay(s: AppState, key: String, patch: (DayEntry) -> DayEntry): AppState {
        val cur = s.dayEntries[key] ?: DayEntry()
        val next = patch(cur)
        return if (next == DayEntry()) s.copy(dayEntries = s.dayEntries - key)
        else s.copy(dayEntries = s.dayEntries + (key to next))
    }

    companion object {
        fun newId(): String = UUID.randomUUID().toString().take(12)
    }
}

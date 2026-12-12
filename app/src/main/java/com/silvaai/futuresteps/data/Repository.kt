package com.silvaai.futuresteps.data

import android.content.Context
import android.content.SharedPreferences
import com.silvaai.futuresteps.ui.paint.PaintSpec
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * 100% local persistence (SharedPreferences + org.json).
 * Zero network usage, background single-thread writer for minimal RAM/CPU overhead.
 */
class Repository(context: Context) {

    private val appContext: Context = context.applicationContext

    /** versionCode of the installed build (changes on every update). */
    @Suppress("DEPRECATION")
    private fun currentVersion(): Int = try {
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionCode
    } catch (e: Exception) {
        0
    }

    /** Called when the user taps the start/continue button: this build counts as "seen". */
    fun markVersionSeen() {
        prefs.edit().putInt("seenVersion", currentVersion()).apply()
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("futuresteps.v1", Context.MODE_PRIVATE)

    // One low-priority daemon thread that exists only while there is something to write
    // (core size 0 + 5s keep-alive → zero idle threads, zero idle CPU).
    private val ioExecutor = ThreadPoolExecutor(
        0, 1, 5L, TimeUnit.SECONDS, LinkedBlockingQueue<Runnable>(),
        ThreadFactory { r ->
            Thread(r, "FS-DiskWriter").apply {
                priority = Thread.MIN_PRIORITY
                isDaemon = true
            }
        }
    )

    // Latest state waiting to be written: bursts of changes are coalesced into ONE disk write.
    private val pending = AtomicReference<AppState?>(null)

    fun load(): AppState {
        val raw = prefs.getString("state", null) ?: return seedState()
        val loaded = try {
            fromJson(JSONObject(raw))
        } catch (e: Exception) {
            seedState()
        }
        // First launch after a fresh install or after an app UPDATE → "Start Achieving",
        // otherwise the welcome button says "Continue Achieving".
        return if (prefs.getInt("seenVersion", -1) != currentVersion())
            loaded.copy(settings = loaded.settings.copy(firstLaunch = true))
        else loaded
    }

    /** Pretty JSON of the whole app state (used by "Export backup"). */
    fun exportJson(state: AppState): String = toJson(state).toString(2)

    /** Parses a backup file; null when it is not a valid Future Steps backup. */
    fun parse(raw: String): AppState? = try {
        val o = JSONObject(raw)
        if (!o.has("settings")) null else fromJson(o)
    } catch (e: Exception) {
        null
    }

    fun save(state: AppState) {
        if (pending.getAndSet(state) == null) {
            ioExecutor.execute {
                val latest = pending.getAndSet(null)
                if (latest != null) {
                    try {
                        prefs.edit().putString("state", toJson(latest).toString()).commit()
                    } catch (e: Exception) {
                        // Keep the app alive if storage is full
                    }
                }
            }
        }
    }

    private fun toJson(s: AppState): JSONObject = JSONObject().apply {
        put("settings", JSONObject().apply {
            put("lang", s.settings.lang)
            put("theme", s.settings.theme)
            put("font", s.settings.font)
            put("eqView", s.settings.eqView)
            put("storagePath", s.settings.storagePath)
            put("focusMin", s.settings.focusMin)
            put("breakMin", s.settings.breakMin)
            put("firstLaunch", s.settings.firstLaunch)
            put("langChosen", s.settings.langChosen)
        })
        put("tasks", JSONArray().apply { s.tasks.forEach { put(taskJson(it)) } })
        put("quotes", JSONArray().apply { s.quotes.forEach { put(quoteJson(it)) } })
        put("quotePaint", paintJson(s.quotePaint))
        put("plans", JSONArray().apply { s.plans.forEach { put(planJson(it)) } })
        put("focus", JSONObject().apply {
            put("secondsLeft", s.focus.secondsLeft)
            put("running", false)
            put("mode", s.focus.mode)
            put("sessionsToday", s.focus.sessionsToday)
            put("longestMin", s.focus.longestMin)
            put("minutesFocused", s.focus.minutesFocused)
            put("dnd", s.focus.dnd)
            put("lastDay", s.focus.lastDay)
        })
        put("history", JSONObject().apply {
            s.history.forEach { (k, v) ->
                put(k, JSONObject().apply { put("done", v.done); put("total", v.total) })
            }
        })
        put("dayEntries", JSONObject().apply {
            s.dayEntries.forEach { (k, v) ->
                put(k, JSONObject().apply {
                    put("passed", v.passed)
                    put("rating", v.rating)
                    put("taskIds", JSONArray(v.taskIds))
                    put("planIds", JSONArray(v.planIds))
                    put("note", v.note)
                })
            }
        })
        put("monthNames", JSONObject().apply {
            s.monthNames.forEach { (k, v) -> put(k, v) }
        })
        put("screen", s.screen)
    }

    private fun fromJson(o: JSONObject): AppState {
        val st = o.optJSONObject("settings") ?: JSONObject()
        val settings = Settings(
            lang = st.optString("lang", "en"),
            theme = st.optString("theme", "dark"),
            font = st.optString("font", "chrome"),
            eqView = st.optString("eqView", "disc"),
            storagePath = st.optString("storagePath", ""),
            focusMin = st.optInt("focusMin", 25),
            breakMin = st.optInt("breakMin", 5),
            firstLaunch = st.optBoolean("firstLaunch", true),
            langChosen = st.optBoolean("langChosen", false)
        )
        val tasks = (o.optJSONArray("tasks") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { taskFrom(arr.getJSONObject(it)) }
        }
        val quotes = (o.optJSONArray("quotes") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { idx ->
                val q = arr.getJSONObject(idx)
                Quote(
                    id = q.optString("id"),
                    text = q.optString("text"),
                    paint = if (q.has("paint")) paintFrom(q.getJSONObject("paint"))
                    else PaintSpec("gradient", listOf("#155E75", "#0F766E"), 120, "none", 0.92f)
                )
            }
        }
        val plans = (o.optJSONArray("plans") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { planFrom(arr.getJSONObject(it)) }
        }
        val fo = o.optJSONObject("focus") ?: JSONObject()
        val focus = FocusState(
            secondsLeft = fo.optInt("secondsLeft", settings.focusMin * 60),
            running = false,
            mode = fo.optString("mode", "focus"),
            sessionsToday = fo.optInt("sessionsToday", 0),
            longestMin = fo.optInt("longestMin", 0),
            minutesFocused = fo.optInt("minutesFocused", 0),
            dnd = fo.optBoolean("dnd", false),
            lastDay = fo.optString("lastDay", todayKey())
        )
        val history = (o.optJSONObject("history") ?: JSONObject()).let { ho ->
            ho.keys().asSequence().associateWith { k ->
                val d = ho.getJSONObject(k)
                DayStat(d.optInt("done", 0), d.optInt("total", 0))
            }
        }
        val dayEntries = (o.optJSONObject("dayEntries") ?: JSONObject()).let { deo ->
            deo.keys().asSequence().associateWith { k ->
                val e = deo.getJSONObject(k)
                DayEntry(
                    passed = e.optBoolean("passed", false),
                    rating = e.optString("rating", "none"),
                    taskIds = (e.optJSONArray("taskIds") ?: JSONArray()).let { arr ->
                        (0 until arr.length()).map { arr.optString(it) }
                    },
                    planIds = (e.optJSONArray("planIds") ?: JSONArray()).let { arr ->
                        (0 until arr.length()).map { arr.optString(it) }
                    },
                    note = e.optString("note", "")
                )
            }
        }
        val monthNames = (o.optJSONObject("monthNames") ?: JSONObject()).let { mno ->
            val m = mutableMapOf<String, String>()
            mno.keys().forEach { k -> m[k] = mno.optString(k) }
            m
        }
        return AppState(
            settings = settings,
            tasks = tasks,
            quotes = quotes,
            quotePaint = paintFrom(o.optJSONObject("quotePaint") ?: JSONObject()),
            plans = plans,
            focus = focus,
            history = history,
            dayEntries = dayEntries,
            monthNames = monthNames,
            screen = o.optString("screen", "home")
        ).let {
            val fixedFocus = if (it.focus.lastDay != todayKey())
                it.focus.copy(sessionsToday = 0, minutesFocused = 0, lastDay = todayKey())
            else it.focus
            it.copy(
                showOnboarding = true,
                focus = fixedFocus.copy(running = false, mode = "focus", secondsLeft = 60 * it.settings.focusMin, endAt = 0L)
            )
        }
    }

    private fun paintJson(p: PaintSpec): JSONObject = JSONObject().apply {
        put("mode", p.mode)
        put("colors", JSONArray(p.colors))
        put("angle", p.angle)
        put("radial", p.radial)
        put("opacity", p.opacity.toDouble())
    }

    private fun paintFrom(o: JSONObject): PaintSpec = PaintSpec(
        mode = o.optString("mode", "default"),
        colors = (o.optJSONArray("colors") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { arr.optString(it) }
        },
        angle = o.optInt("angle", 135),
        radial = o.optString("radial", "none"),
        opacity = o.optDouble("opacity", 1.0).toFloat()
    )

    private fun taskJson(t: Task): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("desc", t.desc)
        put("category", t.category)
        put("priority", t.priority)
        put("prioDisplay", t.prioDisplay)
        put("paint", paintJson(t.paint))
        put("subtasks", JSONArray().apply {
            t.subtasks.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("title", s.title); put("done", s.done)
                })
            }
        })
        put("reminder", t.reminder)
        put("duration", JSONObject().apply {
            put("days", t.duration.days); put("hours", t.duration.hours); put("minutes", t.duration.minutes)
        })
        put("window", JSONObject().apply {
            put("start", t.window.start); put("end", t.window.end)
        })
        put("attachments", JSONArray().apply {
            t.attachments.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("name", a.name); put("kind", a.kind); put("uri", a.uri)
                })
            }
        })
        put("createdAt", t.createdAt)
    }

    private fun taskFrom(o: JSONObject): Task = Task(
        id = o.optString("id"),
        title = o.optString("title"),
        desc = o.optString("desc", ""),
        category = o.optString("category", "cat_personal"),
        priority = o.optString("priority", "medium"),
        prioDisplay = o.optString("prioDisplay", "dot"),
        paint = paintFrom(o.optJSONObject("paint") ?: JSONObject()),
        subtasks = (o.optJSONArray("subtasks") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map {
                val s = arr.getJSONObject(it)
                SubTask(s.optString("id"), s.optString("title"), s.optBoolean("done", false))
            }
        },
        reminder = o.optString("reminder", ""),
        duration = (o.optJSONObject("duration") ?: JSONObject()).let { d ->
            Duration(d.optInt("days", 0), d.optInt("hours", 1), d.optInt("minutes", 0))
        },
        window = (o.optJSONObject("window") ?: JSONObject()).let { w ->
            TimeWindow(w.optString("start", "09:00"), w.optString("end", "10:00"))
        },
        attachments = (o.optJSONArray("attachments") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map {
                val a = arr.getJSONObject(it)
                Attachment(a.optString("id"), a.optString("name"), a.optString("kind", "file"), a.optString("uri", ""))
            }
        },
        createdAt = o.optLong("createdAt", System.currentTimeMillis())
    )

    private fun quoteJson(q: Quote): JSONObject = JSONObject().apply {
        put("id", q.id)
        put("text", q.text)
        put("paint", paintJson(q.paint))
    }

    private fun planJson(p: Plan): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("desc", p.desc)
        put("category", p.category)
        put("chart", p.chart)
        put("dotsLinked", p.dotsLinked)
        put("bar3d", p.bar3d)
        put("chartColor", p.chartColor)
        put("paint", paintJson(p.paint))
        put("createdAt", p.createdAt)
        put("stages", JSONArray().apply {
            p.stages.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("label", s.label); put("percent", s.percent)
                })
            }
        })
    }

    private fun planFrom(o: JSONObject): Plan = Plan(
        id = o.optString("id"),
        name = o.optString("name"),
        desc = o.optString("desc", ""),
        category = o.optString("category", "cat_personal"),
        chart = o.optString("chart", "bar"),
        dotsLinked = o.optBoolean("dotsLinked", true),
        bar3d = o.optBoolean("bar3d", false),
        chartColor = o.optString("chartColor", "#38BDF8"),
        paint = paintFrom(o.optJSONObject("paint") ?: JSONObject()),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        stages = (o.optJSONArray("stages") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map {
                val s = arr.getJSONObject(it)
                Stage(s.optString("id"), s.optString("label"), s.optInt("percent", 0))
            }
        }
    )
}

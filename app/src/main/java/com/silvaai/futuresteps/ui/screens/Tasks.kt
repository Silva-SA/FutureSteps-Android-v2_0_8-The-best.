package com.silvaai.futuresteps.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.AppState
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import com.silvaai.futuresteps.data.Storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.silvaai.futuresteps.data.Attachment
import com.silvaai.futuresteps.data.BaseCategories
import com.silvaai.futuresteps.data.Duration
import com.silvaai.futuresteps.data.SubTask
import com.silvaai.futuresteps.data.Task
import com.silvaai.futuresteps.data.TimeWindow
import com.silvaai.futuresteps.data.priorityColor
import com.silvaai.futuresteps.data.taskComplete
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.components.rememberFolderChooser
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeLabel
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.components.FloatingQuickBar
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.MetalInput
import com.silvaai.futuresteps.ui.components.ModalCard
import com.silvaai.futuresteps.ui.components.SegButton
import com.silvaai.futuresteps.ui.components.SegLabel
import com.silvaai.futuresteps.ui.components.SegRow
import com.silvaai.futuresteps.ui.components.SortSpec
import com.silvaai.futuresteps.ui.components.applySort
import com.silvaai.futuresteps.ui.components.cardDim
import com.silvaai.futuresteps.ui.components.cardText
import com.silvaai.futuresteps.ui.paint.DefaultPaint
import com.silvaai.futuresteps.ui.paint.PaintPicker
import com.silvaai.futuresteps.ui.paint.PaintSpec
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.theme.digitsStyle

// ---------------------------------------------------------------------------
// Tasks screen
// ---------------------------------------------------------------------------

@Composable
fun TasksScreen(state: AppState, store: AppStore, env: FsEnv) {
    var filter by remember { mutableStateOf("all") }
    var sort by remember { mutableStateOf(SortSpec()) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val filtered = when (filter) {
        "done" -> state.tasks.filter { taskComplete(it) }
        "today" -> state.tasks.filter { !taskComplete(it) }
        else -> state.tasks
    }

    // quick-bar sort (display-only): "category" brings the chosen classification to the
    // front, "time" follows the four newest/oldest × ascending/descending orders
    val visible = applySort(filtered, sort, { it.category }, { it.createdAt })
    // every classification of the app plus the custom ones found on the task cards
    val categories = BaseCategories +
        state.tasks.map { it.category }.filter { it !in BaseCategories && it != "cat_other" }.distinct()

    // the screen owns its scroll so the floating quick section stays pinned while the list scrolls
    Box(Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        ) {
            SegRow(height = 38.dp) {
                FilterButton("all", t("tAll"), filter == "all") { filter = "all" }
                FilterButton("today", t("tToday"), filter == "today") { filter = "today" }
                FilterButton("done", t("tDone"), filter == "done") { filter = "done" }
            }

            if (filtered.isEmpty()) {
                MetalFrame {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FsIcon("list-todo", size = 30.dp, tint = cardDim().copy(alpha = 0.4f))
                        Text(
                            t("noTasks"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 14.sp),
                            color = cardDim()
                        )
                        // v2.0.7: a simple line that teaches how the screen works
                        Text(
                            t("emptyTasksHint"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = cardDim().copy(alpha = 0.8f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 28.dp)
                        )
                    }
                }
            }

            visible.forEachIndexed { i, task ->
                TaskCard(task, i, env, store, onEdit = { editing = task; showEditor = true })
            }

            ChromeButton(
                onClick = {
                    editing = null
                    showEditor = true
                },
                variant = ChromeVariant.Wide,
                modifier = Modifier.fillMaxWidth()
            ) {
                FsIcon("plus", size = 18.dp)
                ChromeLabel(t("addTask"), variant = ChromeVariant.Wide)
            }
        }

        // floating expandable section: second "new task" entry point + sort +
        // the Whiteboard (v2.0); the wide add button at the end stays where it was
        FloatingQuickBar(
            addLabel = t("addTask"),
            categories = categories,
            sort = sort,
            onAdd = {
                editing = null
                showEditor = true
            },
            onSort = { sort = it },
            onWhiteboard = { com.silvaai.futuresteps.ui.whiteboard.WhiteboardHost.open() },
            whiteboardLabel = t("wbName"),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 2.dp, bottom = 8.dp)
        )
    }

    if (showEditor) {
        TaskEditorModal(
            base = editing ?: newEmptyTask(),
            isNew = editing == null,
            store = store,
            env = env,
            onDismiss = { showEditor = false }
        )
    }
}

fun newEmptyTask(): Task = Task(
    id = AppStore.newId(),
    title = "",
    category = "cat_personal",
    priority = "medium",
    prioDisplay = "dot",
    paint = PaintSpec("solid", listOf("#4338CA"), 0, "none", 0.92f),
    subtasks = emptyList(),
    reminder = "",
    duration = Duration(0, 1, 0),
    window = TimeWindow("09:00", "10:00"),
    attachments = emptyList()
)

@Composable
private fun androidx.compose.foundation.layout.RowScope.FilterButton(
    id: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    SegButton(selected, onClick, height = 38.dp) {
        FsIcon(
            when (id) {
                "all" -> "list-todo"
                "today" -> "sun"
                else -> "badge-check"
            },
            size = 13.dp,
            tint = if (selected) androidx.compose.ui.graphics.Color.White else cardDim()
        )
        SegLabel(label, selected)
    }
}

// ---------------------------------------------------------------------------
// Task editor (Bt component): meta, priority, paint, subs, times, vault
// ---------------------------------------------------------------------------

@Composable
fun SectionLabel(text: String) {
    val env = LocalFsEnv.current
    Text(
        text,
        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 0.5.sp),
        color = cardDim(),
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
    )
}

@Composable
fun TaskEditorModal(base: Task, isNew: Boolean, store: AppStore, env: FsEnv, onDismiss: () -> Unit) {
    var task by remember { mutableStateOf(base) }
    var customCat by remember { mutableStateOf(if (base.category in BaseCategories) "" else base.category) }
    var catOther by remember { mutableStateOf(base.category == "cat_other" || base.category !in BaseCategories) }
    var newSub by remember { mutableStateOf("") }

    fun update(t: Task) { task = t }

    // v1.6 — real sources: links open in the browser when tapped, documents are COPIED
    // from the file manager / gallery into the task's own subfolder of the storage
    // folder chosen in Settings (created automatically in the background).
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val openFailText = t("openFailed")
    var showAttachPopup by remember { mutableStateOf(false) }
    var copying by remember { mutableStateOf(false) }
    var copyError by remember { mutableStateOf(false) }
    // a document pick waiting while the user first chooses the storage folder ("docs" | "gallery")
    var pendingPick by remember { mutableStateOf<String?>(null) }

    fun copyIntoTask(uris: List<Uri>) {
        val tree = Storage.folder(store.state.value.settings) ?: return
        val title = task.title.ifBlank { task.id.takeLast(8) }
        copying = true
        copyError = false
        scope.launch {
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { Storage.copyDoc(ctx, tree, title, it) }
            }
            copying = false
            if (added.isEmpty()) copyError = true
            else update(task.copy(attachments = task.attachments + added))
        }
    }

    val docsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (!uris.isNullOrEmpty()) copyIntoTask(uris)
    }
    // the raw intent picker: receives whatever the device's OWN gallery / file manager
    // returns (multi-select arrives as clipData, a single pick as data)
    val rawPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uris = mutableListOf<Uri>()
            res.data?.clipData?.let { cd -> for (i in 0 until cd.itemCount) uris += cd.getItemAt(i).uri }
            if (uris.isEmpty()) res.data?.data?.let { uris += it }
            if (uris.isNotEmpty()) copyIntoTask(uris)
        }
    }

    // "from gallery"      -> the manufacturer's own gallery app (Samsung Gallery, Google Photos, MIUI Gallery...)
    // "from file manager" -> the manufacturer's own file manager (Samsung My Files, MIUI File Manager...)
    // If a device has none of the known ones, the system document browser (never the Photo Picker,
    // which on some devices sends the user to the Play Store) answers instead, so the button always works.
    fun launchThePick(kind: String) {
        val own = if (kind == "docs") Storage.filesPickIntent(ctx) else Storage.galleryPickIntent(ctx)
        val fallback = { if (kind == "docs") docsPicker.launch(arrayOf("*/*")) else docsPicker.launch(arrayOf("image/*", "video/*")) }
        if (own == null) fallback()
        else try {
            rawPicker.launch(own)
        } catch (e: Exception) {
            fallback()
        }
    }

    // the storage folder: the system folder picker itself grants it (SAF)
    // attachments folder: notice -> permission dialogs -> system folder picker (see FolderChooser.kt).
    // Denied / cancelled: the user simply stays here and taps again (pendingPick is dropped).
    val chooseFolder = rememberFolderChooser(onAbort = { pendingPick = null }) { uri ->
        val pick = pendingPick
        pendingPick = null
        store.dispatch(Action.Settings { copy(storagePath = uri.toString()) })
        if (pick != null) launchThePick(pick)
    }

    fun beginPick(kind: String) {
        // folder chosen AND storage permission granted (also when switched on by hand in the
        // system settings): go straight to the pick. Otherwise run the chooser first — notice,
        // permission, folder — and only then continue with the pick the user wanted.
        if (Storage.hasFolder(store.state.value.settings) && Storage.permissionsGranted(ctx)) launchThePick(kind)
        else {
            pendingPick = kind
            chooseFolder()
        }
    }

    // v2.0.8: Save / Cancel are PINNED to the card's bottom edge — they stay on
    // screen however long the form is — and together with the X at the top they
    // are the only way out: Back and a tap on the dimmed area no longer throw
    // the typed task away
    ModalCard(
        onDismiss = onDismiss,
        lockExit = true,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChromeButton(
                    onClick = {
                        if (task.title.isNotBlank()) {
                            if (isNew) store.dispatch(Action.AddTask(task))
                            else store.dispatch(Action.UpdateTask(task))
                        }
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.6f),
                    capsule = true
                ) {
                    FsIcon("check", size = 17.dp, tint = env.theme.capsule.text)
                    ChromeLabel(t("save"), capsule = true)
                }
                ChromeButton(onClick = onDismiss, ghost = true, modifier = Modifier.weight(1f)) {
                    ChromeLabel(t("cancel"), ghost = true)
                }
            }
        }
    ) {
        // header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (isNew) t("addTask") else t("editTask"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 16.sp),
                color = cardText(),
                modifier = Modifier.weight(1f)
            )
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall, modifier = Modifier.testTag("taskEditorClose")) {
                FsIcon("x", size = 14.dp)
            }
        }

        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            SectionLabel(t("taskName"))
            MetalInput(
                value = task.title,
                onValueChange = { update(task.copy(title = it)) },
                placeholder = t("taskName"),
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel(t("taskDesc"))
            MetalInput(
                value = task.desc,
                onValueChange = { update(task.copy(desc = it)) },
                placeholder = t("taskDesc"),
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel(t("category"))
            FlowChips(
                options = BaseCategories + "cat_other",
                selected = if (catOther) "cat_other" else task.category,
                onSelect = {
                    catOther = it == "cat_other"
                    update(task.copy(category = if (catOther) "cat_other" else it))
                }
            )
            if (catOther) {
                Spacer(Modifier.height(8.dp))
                MetalInput(
                    value = customCat,
                    onValueChange = {
                        customCat = it
                        update(task.copy(category = it))
                    },
                    placeholder = t("customCat"),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionLabel(t("priority"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("high", "medium", "low").forEach { p ->
                    val selected = task.priority == p
                    ChromeButton(
                        onClick = { update(task.copy(priority = p)) },
                        variant = ChromeVariant.Small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .drawBehind { drawCircle(Color(priorityColor(p))) }
                        )
                        ChromeLabel(prioLabel(p), variant = ChromeVariant.Small)
                    }
                }
            }

            SectionLabel(t("prioStyle"))
            SegRow(height = 32.dp) {
                listOf("text", "stripe", "dot").forEach { style ->
                    SegButton(task.prioDisplay == style, { update(task.copy(prioDisplay = style)) }, height = 32.dp, modifier = Modifier.weight(1f)) {
                        SegLabel(
                            when (style) {
                                "text" -> t("prioText")
                                "stripe" -> t("prioStripe")
                                else -> t("prioDot")
                            },
                            task.prioDisplay == style
                        )
                    }
                }
            }

            SectionLabel(t("cardColor"))
            PaintPicker(paint = task.paint, onChange = { update(task.copy(paint = it)) })

            SectionLabel(t("subtasks"))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                task.subtasks.forEach { sub ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LocalFsEnv.current.theme.surface2),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                sub.title.take(1).uppercase(),
                                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 12.sp),
                                color = cardDim()
                            )
                        }
                        Text(
                            sub.title,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 13.sp),
                            color = cardText(),
                            modifier = Modifier.weight(1f)
                        )
                        ChromeButton(
                            onClick = { update(task.copy(subtasks = task.subtasks.filter { it.id != sub.id })) },
                            variant = ChromeVariant.IconSmall,
                            ghost = true
                        ) { FsIcon("x", size = 13.dp, tint = Color(0xFFE8E8F0)) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetalInput(
                    value = newSub,
                    onValueChange = { newSub = it },
                    placeholder = t("addSubtask"),
                    modifier = Modifier.weight(1f)
                )
                ChromeButton(
                    onClick = {
                        if (newSub.isNotBlank()) {
                            update(task.copy(subtasks = task.subtasks + SubTask(AppStore.newId(), newSub.trim())))
                            newSub = ""
                        }
                    },
                    variant = ChromeVariant.Icon
                ) { FsIcon("plus", size = 16.dp) }
            }

            SectionLabel(t("reminder"))
            MetalInput(
                value = task.reminder,
                onValueChange = { v -> update(task.copy(reminder = v.filter { it.isDigit() || it == ':' })) },
                placeholder = "08:00",
                modifier = Modifier.fillMaxWidth()
            )

            SectionLabel(t("timeWindow"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        t("from"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = cardDim(),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    MetalInput(
                        value = task.window.start,
                        onValueChange = { v -> update(task.copy(window = task.window.copy(start = v.filter { it.isDigit() || it == ':' }))) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        t("to"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = cardDim(),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    MetalInput(
                        value = task.window.end,
                        onValueChange = { v -> update(task.copy(window = task.window.copy(end = v.filter { it.isDigit() || it == ':' }))) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            SectionLabel(t("duration"))
            SegRow(height = 44.dp) {
                DurationStepper("days", task, ::update, Modifier.weight(1f))
                DurationStepper("hours", task, ::update, Modifier.weight(1f))
                DurationStepper("minutes", task, ::update, Modifier.weight(1f))
            }

            SectionLabel(t("attachments") + " · ${task.attachments.size}")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                task.attachments.forEach { att ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LocalFsEnv.current.theme.surface2)
                            .clickable {
                                // open it like any other Android app would
                                if (!Storage.open(ctx, att)) {
                                    Toast.makeText(ctx, openFailText, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        FsIcon(
                            if (att.kind == "link") "link-2" else "paperclip",
                            size = 11.dp,
                            tint = LocalFsEnv.current.theme.accent
                        )
                        Text(
                            att.name,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = cardText(),
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            att.kind.uppercase(),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 9.sp),
                            color = cardDim()
                        )
                        ChromeButton(
                            onClick = { update(task.copy(attachments = task.attachments.filter { it.id != att.id })) },
                            variant = ChromeVariant.IconSmall
                        ) { FsIcon("x", size = 12.dp) }
                    }
                }
                if (copying) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LocalFsEnv.current.theme.surface2)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        FsIcon("hourglass", size = 11.dp, tint = LocalFsEnv.current.theme.accent)
                        Text(
                            t("copying"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = cardDim()
                        )
                    }
                }
                if (copyError) {
                    Text(
                        t("copyFailed"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = LocalFsEnv.current.theme.accent
                    )
                }
                ChromeButton(
                    onClick = { showAttachPopup = true },
                    variant = ChromeVariant.Small
                ) {
                    FsIcon("paperclip", size = 13.dp)
                    ChromeLabel(t("addAttach"), variant = ChromeVariant.Small)
                }
            }
        }
    }

    // "add a source" window: a real link (paste & open later) or a document copied
    // from the system file manager / gallery into the task's own storage subfolder
    if (showAttachPopup) {
        AttachPopup(
            folderSet = Storage.hasFolder(store.state.value.settings),
            onDismiss = { showAttachPopup = false },
            onLink = { name, url ->
                val label = name.ifBlank {
                    url.trim().removePrefix("https://").removePrefix("http://").take(30)
                }
                update(task.copy(attachments = task.attachments + Attachment(AppStore.newId(), label, "link", url.trim())))
            },
            onPickDocs = {
                showAttachPopup = false
                beginPick("docs")
            },
            onPickGallery = {
                showAttachPopup = false
                beginPick("gallery")
            }
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DurationStepper(
    field: String,
    task: Task,
    update: (Task) -> Unit,
    modifier: Modifier = Modifier
) {
    val env = LocalFsEnv.current
    val max = when (field) { "days" -> 30; "hours" -> 23; else -> 59 }
    val value = when (field) {
        "days" -> task.duration.days
        "hours" -> task.duration.hours
        else -> task.duration.minutes
    }
    val label = when (field) { "days" -> t("days"); "hours" -> t("hours"); else -> t("minutes") }

    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        StepperBtn("−") { update(task.copy(duration = decDuration(task.duration, field))) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$value",
                style = digitsStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Black),
                color = cardText()
            )
            Text(
                label,
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 8.5.sp),
                color = cardDim()
            )
        }
        StepperBtn("+") { update(task.copy(duration = incDuration(task.duration, field, max))) }
    }
}

@Composable
private fun StepperBtn(symbol: String, onClick: () -> Unit) {
    val env = LocalFsEnv.current
    Box(
        Modifier
            .padding(horizontal = 8.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    ) {
        Text(
            symbol,
            color = env.theme.accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black
        )
    }
}

private fun decDuration(d: Duration, field: String): Duration = when (field) {
    "days" -> d.copy(days = (d.days - 1).coerceAtLeast(0))
    "hours" -> d.copy(hours = (d.hours - 1).coerceAtLeast(0))
    else -> d.copy(minutes = (d.minutes - 1).coerceAtLeast(0))
}

private fun incDuration(d: Duration, field: String, max: Int): Duration = when (field) {
    "days" -> d.copy(days = (d.days + 1).coerceAtMost(max))
    "hours" -> d.copy(hours = (d.hours + 1).coerceAtMost(max))
    else -> d.copy(minutes = (d.minutes + 1).coerceAtMost(max))
}

@Composable
fun FlowChips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { opt ->
                    ChromeButton(
                        onClick = { onSelect(opt) },
                        variant = ChromeVariant.Small,
                        capsule = opt == selected,
                        modifier = Modifier.weight(1f)
                    ) {
                        ChromeLabel(categoryLabel(opt), variant = ChromeVariant.Small, capsule = opt == selected)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// "Add a source" window: link (paste a URL, opens in the browser when tapped)
// or document (system file manager / gallery — copied into the task folder)
// ---------------------------------------------------------------------------

@Composable
private fun AttachPopup(
    folderSet: Boolean,
    onDismiss: () -> Unit,
    onLink: (name: String, url: String) -> Unit,
    onPickDocs: () -> Unit,
    onPickGallery: () -> Unit
) {
    var mode by remember { mutableStateOf("choose") }   // choose | link | docs
    val env = LocalFsEnv.current

    ModalCard(onDismiss = onDismiss) {
        // header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                t("attachSource"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 16.sp),
                color = cardText(),
                modifier = Modifier.weight(1f)
            )
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            when (mode) {
                // paste a link
                "link" -> {
                    var url by remember { mutableStateOf("") }
                    var name by remember { mutableStateOf("") }
                    SectionLabel(t("linkUrl"))
                    MetalInput(
                        value = url,
                        onValueChange = { url = it },
                        placeholder = t("linkHint"),
                        modifier = Modifier.fillMaxWidth()
                    )
                    SectionLabel(t("linkName"))
                    MetalInput(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = t("linkName"),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    ChromeButton(
                        onClick = {
                            if (url.isNotBlank()) {
                                onLink(name, url)
                                onDismiss()
                            }
                        },
                        enabled = url.isNotBlank(),
                        variant = ChromeVariant.Small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FsIcon("link-2", size = 13.dp)
                        ChromeLabel(t("save"), variant = ChromeVariant.Small)
                    }
                }
                // where should the document come from?
                "docs" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChromeButton(
                            onClick = onPickDocs,
                            variant = ChromeVariant.Small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FsIcon("folder-open", size = 13.dp)
                            ChromeLabel(t("fromFiles"), variant = ChromeVariant.Small)
                        }
                        ChromeButton(
                            onClick = onPickGallery,
                            variant = ChromeVariant.Small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FsIcon("image", size = 13.dp)
                            ChromeLabel(t("fromGallery"), variant = ChromeVariant.Small)
                        }
                        if (!folderSet) {
                            Text(
                                t("pickFolderFirst"),
                                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                color = cardDim()
                            )
                        }
                    }
                }
                // the two kinds of sources
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChromeButton(
                            onClick = { mode = "link" },
                            variant = ChromeVariant.Small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FsIcon("link-2", size = 13.dp)
                            ChromeLabel(t("attachLink"), variant = ChromeVariant.Small)
                        }
                        ChromeButton(
                            onClick = { mode = "docs" },
                            variant = ChromeVariant.Small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FsIcon("paperclip", size = 13.dp)
                            ChromeLabel(t("attachDoc"), variant = ChromeVariant.Small)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

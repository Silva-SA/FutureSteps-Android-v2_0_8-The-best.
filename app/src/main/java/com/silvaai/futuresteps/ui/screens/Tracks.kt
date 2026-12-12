package com.silvaai.futuresteps.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.AppState
import com.silvaai.futuresteps.data.BaseCategories
import com.silvaai.futuresteps.data.Plan
import com.silvaai.futuresteps.data.Stage
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeLabel
import com.silvaai.futuresteps.ui.components.ChromeSwitch
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.components.ConfirmCard
import com.silvaai.futuresteps.ui.components.Digits
import com.silvaai.futuresteps.ui.components.FloatingQuickBar
import com.silvaai.futuresteps.ui.components.FsChip
import com.silvaai.futuresteps.ui.components.FsText
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.MetalInput
import com.silvaai.futuresteps.ui.components.ModalCard
import com.silvaai.futuresteps.ui.components.PlanChart
import com.silvaai.futuresteps.ui.components.ProgressBar
import com.silvaai.futuresteps.ui.components.ProgressRing
import com.silvaai.futuresteps.ui.components.SegButton
import com.silvaai.futuresteps.ui.components.SegLabel
import com.silvaai.futuresteps.ui.components.SegRow
import com.silvaai.futuresteps.ui.components.SortSpec
import com.silvaai.futuresteps.ui.components.animIn
import com.silvaai.futuresteps.ui.components.applySort
import com.silvaai.futuresteps.ui.components.cardDim
import com.silvaai.futuresteps.ui.components.cardText
import com.silvaai.futuresteps.ui.paint.PaintPicker
import com.silvaai.futuresteps.ui.paint.PaintSpec
import com.silvaai.futuresteps.ui.paint.parseHex
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily

private val ChartColors = listOf("#38BDF8", "#A78BFA", "#34D399", "#F59E0B", "#F472B6", "#F87171", "#FDE047")

private fun newPlan(): Plan = Plan(
    id = AppStore.newId(),
    name = "",
    desc = "",
    category = "cat_personal",
    chart = "bar",
    dotsLinked = true,
    bar3d = false,
    chartColor = "#38BDF8",
    paint = PaintSpec(),
    stages = listOf(Stage(AppStore.newId(), "Year 1", 40))
)

/** Achievement tracks screen. */
@Composable
fun TracksScreen(state: AppState, store: AppStore, env: FsEnv) {
    var editing by remember { mutableStateOf<Plan?>(null) }
    var sort by remember { mutableStateOf(SortSpec()) }

    // quick-bar sort (display-only): "category" brings the chosen classification to the
    // front, "time" follows the four newest/oldest × ascending/descending orders
    val visible = applySort(state.plans, sort, { it.category }, { it.createdAt })
    // every classification of the app plus the custom ones found on the plan cards
    val categories = BaseCategories +
        state.plans.map { it.category }.filter { it !in BaseCategories && it != "cat_other" }.distinct()

    // the screen owns its scroll so the floating quick section stays pinned while the list scrolls
    Box(Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        ) {
            ChromeButton(
                onClick = { editing = newPlan() },
                modifier = Modifier.fillMaxWidth(),
                variant = ChromeVariant.Wide
            ) {
                FsIcon("plus", size = 18.dp)
                ChromeLabel(t("addPlan"), variant = ChromeVariant.Wide)
            }

            if (state.plans.isEmpty()) {
                MetalFrame {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FsIcon("route", size = 30.dp, tint = env.theme.textDim.copy(alpha = 0.5f))
                        Text(
                            t("emptyPlans"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 14.sp),
                            color = env.theme.textDim,
                            textAlign = TextAlign.Center
                        )
                        // v2.0.7: a simple line that teaches how the screen works
                        Text(
                            t("emptyPlansHint"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = env.theme.textDim.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 28.dp)
                        )
                    }
                }
            }

            visible.forEachIndexed { i, plan ->
                PlanCard(plan, i, store, env, onEdit = { editing = plan })
            }
        }

        // floating expandable section: second "new plan" entry point + sort +
        // the Whiteboard (v2.0); the wide add button at the top stays where it was
        FloatingQuickBar(
            addLabel = t("addPlan"),
            categories = categories,
            sort = sort,
            onAdd = { editing = newPlan() },
            onSort = { sort = it },
            onWhiteboard = { com.silvaai.futuresteps.ui.whiteboard.WhiteboardHost.open() },
            whiteboardLabel = t("wbName"),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 2.dp, bottom = 8.dp)
        )
    }

    val ed = editing
    if (ed != null) {
        PlanEditor(base = ed, store = store, onDismiss = { editing = null })
    }
}

// ---------------------------------------------------------------------------
// Plan card
// ---------------------------------------------------------------------------

@Composable
private fun PlanCard(plan: Plan, index: Int, store: AppStore, env: FsEnv, onEdit: () -> Unit) {
    val avg = if (plan.stages.isEmpty()) 0f else plan.stages.sumOf { it.percent }.toFloat() / plan.stages.size / 100f
    val paint = plan.paint.takeIf { !it.isDefault }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save(p: Plan) = store.dispatch(Action.UpsertPlan(p))

    Box(Modifier.fillMaxWidth().animIn(minOf(index * 80, 320))) {
        MetalFrame(Modifier.fillMaxWidth(), paint = paint) {
            val axis = if (plan.paint.isDefault) env.theme.tc else cardText()
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                // title + average ring
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FsIcon("route", size = 14.dp, tint = if (plan.paint.isDefault) env.theme.accent else cardText())
                            FsText(plan.name, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, modifier = Modifier.weight(1f))
                        }
                        if (plan.desc.isNotBlank()) {
                            // v1.7: a chevron appears when the description is long — tap to
                            // expand the full text in place (same behaviour as task cards)
                            var descOpen by remember(plan.id) { mutableStateOf(false) }
                            var descOverflows by remember(plan.id, plan.desc) { mutableStateOf(false) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    plan.desc,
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
                        // classification chip — same classification system as the task cards
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FsChip {
                                FsIcon("layers", size = 9.dp, tint = cardText())
                                ChipMeta(categoryLabel(plan.category))
                            }
                        }
                        Row(
                            Modifier.padding(top = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProgressBar(avg, Modifier.weight(1f))
                            Text(
                                t("average"),
                                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp),
                                color = cardDim()
                            )
                        }
                    }
                    ProgressRing(ratio = avg, size = 58.dp, stroke = 7.dp)
                }

                // toolbar: chart kind · linked/separated (dots) · flat/3D (bars)
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegRow(height = 26.dp) {
                        SegButton(plan.chart == "bar", { save(plan.copy(chart = "bar")) }) {
                            FsIcon("chart-column", size = 12.dp, tint = if (plan.chart == "bar") Color.White else cardDim())
                        }
                        SegButton(plan.chart == "dot", { save(plan.copy(chart = "dot")) }) {
                            FsIcon("chart-scatter", size = 12.dp, tint = if (plan.chart == "dot") Color.White else cardDim())
                        }
                    }
                    if (plan.chart == "dot") {
                        ChromeButton(
                            onClick = { save(plan.copy(dotsLinked = !plan.dotsLinked)) },
                            variant = ChromeVariant.Small
                        ) {
                            FsIcon(if (plan.dotsLinked) "link-2" else "unlink-2", size = 12.dp)
                            ChromeLabel(if (plan.dotsLinked) t("linked") else t("separated"), variant = ChromeVariant.Small)
                        }
                    } else {
                        ChromeButton(
                            onClick = { save(plan.copy(bar3d = !plan.bar3d)) },
                            variant = ChromeVariant.Small
                        ) {
                            FsIcon("layers", size = 12.dp)
                            ChromeLabel(if (plan.bar3d) t("bars3d") else t("barsFlat"), variant = ChromeVariant.Small)
                        }
                    }
                }

                // actions (v1.7): EDIT opens the full editor — the exact same window as
                // "add plan", pre-filled; DELETE opens a confirmation window first
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Spacer(Modifier.weight(1f))
                    ChromeButton(
                        onClick = onEdit,
                        variant = ChromeVariant.Small
                    ) {
                        FsIcon("pencil", size = 12.dp)
                        ChromeLabel(t("edit"), variant = ChromeVariant.Small)
                    }
                    ChromeButton(
                        onClick = { confirmDelete = true },
                        variant = ChromeVariant.Small,
                        ghost = true
                    ) {
                        FsIcon("trash", size = 12.dp)
                        ChromeLabel(t("del"), variant = ChromeVariant.Small)
                    }
                }

                // chart
                Box(
                    Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x21000000))
                        .padding(8.dp)
                ) {
                    if (plan.stages.isNotEmpty()) {
                        PlanChart(plan, axis)
                    } else {
                        Text(
                            t("emptyPlans"),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            textAlign = TextAlign.Center,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            color = cardDim()
                        )
                    }
                }

                // stage chips (two per row)
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    plan.stages.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { s ->
                                FsChip {
                                    FsIcon("milestone", size = 9.dp, tint = cardText())
                                    Text(
                                        s.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                        color = cardText(),
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Digits("${s.percent}%", fontSize = 10.sp, fontWeight = FontWeight.Black)
                                }
                            }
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
            itemName = plan.name,
            message = t("confirmDeletePlan"),
            confirmLabel = t("confirmDeleteBtn"),
            cancelLabel = t("cancel"),
            onConfirm = {
                store.dispatch(Action.DeletePlan(plan.id))
                confirmDelete = false
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

// ---------------------------------------------------------------------------
// Plan editor
// ---------------------------------------------------------------------------

@Composable
private fun PlanEditor(base: Plan, store: AppStore, onDismiss: () -> Unit) {
    val env = LocalFsEnv.current
    var plan by remember { mutableStateOf(base) }
    var customColor by remember { mutableStateOf(false) }
    var customCat by remember { mutableStateOf(if (base.category in BaseCategories) "" else base.category) }
    var catOther by remember { mutableStateOf(base.category == "cat_other" || base.category !in BaseCategories) }
    val isNew = base.name.isBlank()

    fun patch(f: (Plan) -> Plan) {
        plan = f(plan)
    }

    fun patchStage(id: String, f: (Stage) -> Stage) {
        patch { p -> p.copy(stages = p.stages.map { if (it.id == id) f(it) else it }) }
    }

    // v2.0.8: Save / Cancel are PINNED to the card's bottom edge — they stay on
    // screen however long the form is — and together with the X at the top they
    // are the only way out: Back and a tap on the dimmed area no longer throw
    // the half-made plan away
    ModalCard(
        onDismiss = onDismiss,
        lockExit = true,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChromeButton(
                    onClick = {
                        if (plan.name.isNotBlank()) {
                            store.dispatch(Action.UpsertPlan(plan))
                            onDismiss()
                        }
                    },
                    capsule = true,
                    modifier = Modifier.weight(1f)
                ) {
                    FsIcon("check", size = 17.dp, tint = env.theme.capsule.text)
                    ChromeLabel(t("save"), capsule = true)
                }
                ChromeButton(onClick = onDismiss, ghost = true) {
                    ChromeLabel(t("cancel"), ghost = true)
                }
            }
        }
    ) {
        // header
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FsText(
                if (isNew) t("addPlan") else t("editPlan"),
                fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f)
            )
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall, modifier = Modifier.testTag("planEditorClose")) {
                FsIcon("x", size = 14.dp)
            }
        }

        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            SectionLabel(t("planName"))
            MetalInput(plan.name, { v -> patch { it.copy(name = v) } }, placeholder = t("planName"))
            SectionLabel(t("planDesc"))
            MetalInput(plan.desc, { v -> patch { it.copy(desc = v) } }, placeholder = t("planDesc"))

            // classification — the same chips + "Other…" custom input as the task editor
            SectionLabel(t("category"))
            FlowChips(
                options = BaseCategories + "cat_other",
                selected = if (catOther) "cat_other" else plan.category,
                onSelect = {
                    catOther = it == "cat_other"
                    patch { p -> p.copy(category = if (catOther) "cat_other" else it) }
                }
            )
            if (catOther) {
                Spacer(Modifier.height(8.dp))
                MetalInput(
                    customCat,
                    { v ->
                        customCat = v
                        patch { p -> p.copy(category = v) }
                    },
                    placeholder = t("customCat"),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // live preview of what the user is designing
            if (plan.stages.isNotEmpty()) {
                Box(
                    Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x21000000))
                        .padding(8.dp)
                ) {
                    PlanChart(plan, env.theme.tc)
                }
            }

            // chart kind
            SectionLabel(t("chartKind"))
            SegRow(height = 40.dp) {
                SegButton(plan.chart == "bar", { patch { it.copy(chart = "bar") } }) {
                    FsIcon("chart-column", size = 13.dp, tint = if (plan.chart == "bar") Color.White else cardDim())
                    SegLabel(t("bars"), plan.chart == "bar", fontSize = 13)
                }
                SegButton(plan.chart == "dot", { patch { it.copy(chart = "dot") } }) {
                    FsIcon("chart-scatter", size = 13.dp, tint = if (plan.chart == "dot") Color.White else cardDim())
                    SegLabel(t("dots"), plan.chart == "dot", fontSize = 13)
                }
            }

            if (plan.chart == "dot") {
                // dots only: linked / separated
                SectionLabel(t("dotsStyle"))
                SegRow(height = 40.dp) {
                    SegButton(plan.dotsLinked, { patch { it.copy(dotsLinked = true) } }) {
                        FsIcon("link-2", size = 13.dp, tint = if (plan.dotsLinked) Color.White else cardDim())
                        SegLabel(t("linked"), plan.dotsLinked, fontSize = 13)
                    }
                    SegButton(!plan.dotsLinked, { patch { it.copy(dotsLinked = false) } }) {
                        FsIcon("unlink-2", size = 13.dp, tint = if (!plan.dotsLinked) Color.White else cardDim())
                        SegLabel(t("separated"), !plan.dotsLinked, fontSize = 13)
                    }
                }
            } else {
                // bars only: flat / 3D
                SectionLabel(t("barStyle"))
                SegRow(height = 40.dp) {
                    SegButton(!plan.bar3d, { patch { it.copy(bar3d = false) } }) {
                        FsIcon("chart-column", size = 13.dp, tint = if (!plan.bar3d) Color.White else cardDim())
                        SegLabel(t("barsFlat"), !plan.bar3d, fontSize = 13)
                    }
                    SegButton(plan.bar3d, { patch { it.copy(bar3d = true) } }) {
                        FsIcon("layers", size = 13.dp, tint = if (plan.bar3d) Color.White else cardDim())
                        SegLabel(t("bars3d"), plan.bar3d, fontSize = 13)
                    }
                }
            }

            // chart colour (bars / dots / line)
            SectionLabel(t("chartColor"))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartColors.forEach { hex ->
                    val on = plan.chartColor.equals(hex, ignoreCase = true)
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(parseHex(hex))
                            .border(
                                if (on) 3.dp else 2.dp,
                                if (on) Color.White else Color(0x8CFFFFFF),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                patch { it.copy(chartColor = hex) }
                            }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            ChromeButton(onClick = { customColor = !customColor }, variant = ChromeVariant.Small) {
                FsIcon("palette", size = 13.dp)
                ChromeLabel(t("chartColorHint") + " …", variant = ChromeVariant.Small)
            }
            if (customColor) {
                Spacer(Modifier.height(10.dp))
                PaintPicker(
                    paint = PaintSpec("solid", listOf(plan.chartColor), 135, "none", 1f),
                    onChange = { p -> patch { it.copy(chartColor = p.colors.firstOrNull() ?: it.chartColor) } },
                    solidOnly = true
                )
            }

            // card colour (same technique as the task cards)
            SectionLabel(t("cardColor"))
            PaintPicker(paint = plan.paint, onChange = { p -> patch { it.copy(paint = p) } })

            // stages
            SectionLabel(t("stages"))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.stages.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetalInput(
                            s.label,
                            { v -> patchStage(s.id) { it.copy(label = v) } },
                            modifier = Modifier.weight(1f),
                            placeholder = t("stageName"),
                            fontSize = 13
                        )
                        SegRow(modifier = Modifier.width(112.dp), height = 40.dp) {
                            SegButton(false, { patchStage(s.id) { it.copy(percent = (it.percent - 5).coerceAtLeast(0)) } }, modifier = Modifier.width(28.dp)) {
                                Text("−", style = TextStyle(fontWeight = FontWeight.Black, fontSize = 16.sp), color = cardText())
                            }
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Digits("${s.percent}%", fontSize = 12.sp)
                            }
                            SegButton(false, { patchStage(s.id) { it.copy(percent = (it.percent + 5).coerceAtMost(100)) } }, modifier = Modifier.width(28.dp)) {
                                Text("+", style = TextStyle(fontWeight = FontWeight.Black, fontSize = 16.sp), color = cardText())
                            }
                        }
                        ChromeButton(
                            onClick = { patch { p -> p.copy(stages = p.stages.filter { it.id != s.id }) } },
                            variant = ChromeVariant.IconSmall
                        ) { FsIcon("trash", size = 13.dp) }
                    }
                }
                ChromeButton(
                    onClick = {
                        patch { p ->
                            p.copy(stages = p.stages + Stage(AppStore.newId(), "Stage ${p.stages.size + 1}", 50))
                        }
                    },
                    variant = ChromeVariant.Small,
                    modifier = Modifier.fillMaxWidth()
                ) { ChromeLabel(t("addStage"), variant = ChromeVariant.Small) }
            }
        }
    }
}

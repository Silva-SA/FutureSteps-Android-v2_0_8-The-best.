package com.silvaai.futuresteps.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.AppState
import com.silvaai.futuresteps.data.Storage
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.components.rememberFolderChooser
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeLabel
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.components.Digits
import com.silvaai.futuresteps.ui.components.FsChip
import com.silvaai.futuresteps.ui.components.FsText
import com.silvaai.futuresteps.ui.components.LogoSize
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.MetalInput
import com.silvaai.futuresteps.ui.components.ModalCard
import com.silvaai.futuresteps.ui.components.SegButton
import com.silvaai.futuresteps.ui.components.SegLabel
import com.silvaai.futuresteps.ui.components.SegRow
import com.silvaai.futuresteps.ui.components.SilvaLogo
import com.silvaai.futuresteps.ui.components.cardDim
import com.silvaai.futuresteps.ui.components.cardText
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.data.Settings as AppSettings

// ---------------------------------------------------------------------------
// Option tables (to add a theme / font later: add one entry here + its colours / translation key)
// ---------------------------------------------------------------------------

private class ThemeOpt(val id: String, val nameKey: String, val colors: List<Long>)

private val ThemeOpts = listOf(
    ThemeOpt("dark", "thDark", listOf(0xFF1A1817, 0xFF25221F, 0xFF52525B)),
    ThemeOpt("light", "thLight", listOf(0xFFFFFFFF, 0xFFF2F4F7, 0xFF007AFF)),
    ThemeOpt("indigo", "thIndigo", listOf(0xFF040810, 0xFF0D1C35, 0xFF22D3EE)),
    ThemeOpt("rose", "thRose", listOf(0xFF0D0B0C, 0xFFFF2D78, 0xFFFF5E9B)),
    ThemeOpt("earthy", "thEarthy", listOf(0xFF0E0D0C, 0xFFF59E0B, 0xFFFBBF24))
)

private class FontOpt(val id: String, val nameKey: String)

private val FontOpts = listOf(
    FontOpt("chrome", "fChrome"),
    FontOpt("metal", "fMetal"),
    FontOpt("contrast", "fContrast"),
    FontOpt("bronze", "fBronze"),
    FontOpt("tajawal", "fTajawal")
)

/**
 * Settings screen: eight collapsible accordion sections. EVERY section starts collapsed;
 * opening one closes the previous one (single-open accordion like the original app).
 */
@Composable
fun SettingsScreen(state: AppState, store: AppStore, env: FsEnv, onShowOnboarding: () -> Unit) {
    val s = state.settings
    var open by remember { mutableIntStateOf(-1) }          // -1 = all collapsed (default)
    var aboutOpen by remember { mutableStateOf(false) }

    fun patch(f: AppSettings.() -> AppSettings) {
        store.dispatch(Action.Settings(f))
    }

    fun toggle(idx: Int) {
        open = if (open == idx) -1 else idx
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // 1 — language
        SettingItem(open == 1, { toggle(1) }, "languages", t("sLanguage")) {
            LangOptions.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { opt ->
                        val on = s.lang == opt.code
                        ChromeButton(
                            onClick = { patch { copy(lang = opt.code) } },
                            variant = ChromeVariant.Small,
                            capsule = on,
                            modifier = Modifier.weight(1f)
                        ) {
                            Digits(
                                opt.flag,
                                fontSize = 10.sp,
                                color = if (on) env.theme.capsule.text else Color(0xFF191922)
                            )
                            ChromeLabel(opt.native, variant = ChromeVariant.Small, capsule = on)
                            if (on) FsIcon("check", size = 13.dp, tint = env.theme.capsule.text)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        // 2 — appearance engine (theme)
        SettingItem(open == 2, { toggle(2) }, "palette", t("sTheme")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeOpts.forEach { th ->
                    val on = s.theme == th.id
                    OptionRow(on, onClick = { patch { copy(theme = th.id) } }) {
                        Row(
                            Modifier
                                .size(56.dp, 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, Color(0x59FFFFFF), RoundedCornerShape(12.dp))
                        ) {
                            th.colors.forEach { c ->
                                Box(Modifier.weight(1f).fillMaxHeight().background(Color(c)))
                            }
                        }
                        FsText(t(th.nameKey), fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (on) CheckBadge()
                    }
                }
            }
        }

        // 3 — global font style (every row previews its own engine)
        SettingItem(open == 3, { toggle(3) }, "type", t("sFont")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FontOpts.forEach { f ->
                    val on = s.font == f.id
                    val previewEnv = FsEnv(env.lang, env.theme, f.id)
                    OptionRow(on, onClick = { patch { copy(font = f.id) } }) {
                        CompositionLocalProvider(LocalFsEnv provides previewEnv) {
                            FsText("Aa", fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(40.dp))
                            FsText(t(f.nameKey), fontSize = 13.sp, modifier = Modifier.weight(1f))
                        }
                        if (on) CheckBadge()
                    }
                }
            }
        }

        // 4 — 24-hour equalizer view
        SettingItem(open == 4, { toggle(4) }, "gauge", t("sEq")) {
            SegRow(height = 38.dp) {
                SegButton(s.eqView == "disc", { patch { copy(eqView = "disc") } }) {
                    FsIcon("disc-3", size = 14.dp, tint = if (s.eqView == "disc") Color.White else cardDim())
                    SegLabel(t("disc"), s.eqView == "disc", fontSize = 13)
                }
                SegButton(s.eqView == "bar", { patch { copy(eqView = "bar") } }) {
                    FsIcon("chart-column", size = 14.dp, tint = if (s.eqView == "bar") Color.White else cardDim())
                    SegLabel(t("bar"), s.eqView == "bar", fontSize = 13)
                }
            }
        }

        // 5 — data storage + backup
        SettingItem(open == 5, { toggle(5) }, "folder-open", t("sStorage")) {
            StorageSection(state, store, env) { newPath -> patch { copy(storagePath = newPath) } }
        }

        // 6 — focus timer
        SettingItem(open == 6, { toggle(6) }, "timer", t("sFocus")) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        t("focusMin"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = cardDim(),
                        modifier = Modifier.width(84.dp)
                    )
                    Stepper(s.focusMin, 5, 120, Modifier.weight(1f)) { v -> patch { copy(focusMin = v) } }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        t("breakMin"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = cardDim(),
                        modifier = Modifier.width(84.dp)
                    )
                    Stepper(s.breakMin, 5, 60, Modifier.weight(1f)) { v -> patch { copy(breakMin = v) } }
                }
            }
        }

        // 7 — welcome screen
        SettingItem(open == 7, { toggle(7) }, "sparkle", t("sWelcome")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChromeButton(onClick = onShowOnboarding, modifier = Modifier.fillMaxWidth()) {
                    FsIcon("monitor-check", size = 15.dp)
                    ChromeLabel(t("viewWelcome"))
                }
                ChromeButton(
                    onClick = {
                        patch { copy(firstLaunch = true) }
                        onShowOnboarding()
                    },
                    ghost = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FsIcon("rotate-ccw", size = 14.dp, tint = Color(0xFFE8E8F0))
                    ChromeLabel(t("resetFirst"), ghost = true)
                }
            }
        }

        // 8 — about
        SettingItem(open == 8, { toggle(8) }, "info", t("sAbout")) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { aboutOpen = true }
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SilvaLogo(LogoSize.Md)
                Text(
                    t("aboutLead"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    color = cardDim(),
                    textAlign = TextAlign.Center
                )
                FsChip {
                    Text(
                        t("aboutTitle") + " →",
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                        color = cardText()
                    )
                }
            }
        }
    }

    if (aboutOpen) AboutModal(env) { aboutOpen = false }
}

// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

/** One accordion row of the settings screen (collapsed by default). */
@Composable
private fun SettingItem(
    expanded: Boolean,
    onToggle: () -> Unit,
    icon: String,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val env = LocalFsEnv.current
    val rot by animateFloatAsState(if (expanded) 180f else 0f, tween(250), label = "settingChevron")
    val iconShape = RoundedCornerShape(12.dp)

    MetalFrame {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(iconShape)
                        .background(Brush.verticalGradient(listOf(Color(0x24FFFFFF), Color(0x33000000))))
                        .border(1.dp, Color(0x24FFFFFF), iconShape),
                    contentAlignment = Alignment.Center
                ) {
                    FsIcon(icon, size = 15.dp, tint = env.theme.accent)
                }
                FsText(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.weight(1f))
                FsIcon("chevron-down", size = 17.dp, tint = cardDim(), modifier = Modifier.graphicsLayer { rotationZ = rot })
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(300)),
                exit = shrinkVertically(tween(220))
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    content = content
                )
            }
        }
    }
}

/** A selectable row (theme / font choice). */
@Composable
private fun OptionRow(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val env = LocalFsEnv.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0x40000000), Color(0x0DFFFFFF))))
            .border(1.5.dp, if (selected) env.theme.accent else Color(0x1FFFFFFF), shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
private fun CheckBadge() {
    val env = LocalFsEnv.current
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(env.theme.accent),
        contentAlignment = Alignment.Center
    ) {
        FsIcon("check", size = 13.dp, tint = Color.White)
    }
}

/** − value + stepper (steps of 5, like the original). */
@Composable
private fun Stepper(value: Int, min: Int, max: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val env = LocalFsEnv.current
    SegRow(modifier = modifier, height = 46.dp) {
        SegButton(false, { onChange((value - 5).coerceAtLeast(min)) }, modifier = Modifier.width(38.dp)) {
            Text("−", style = TextStyle(fontWeight = FontWeight.Black, fontSize = 20.sp), color = cardText())
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Digits("$value", fontSize = 16.sp)
            Text(
                "min",
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 9.sp),
                color = cardDim()
            )
        }
        SegButton(false, { onChange((value + 5).coerceAtMost(max)) }, modifier = Modifier.width(38.dp)) {
            Text("+", style = TextStyle(fontWeight = FontWeight.Black, fontSize = 20.sp), color = cardText())
        }
    }
}

// ---------------------------------------------------------------------------
// Storage (v1.6): the REAL task-attachments folder — the system folder picker
// grants the folder itself (SAF; works with internal memory, memory cards, USB OTG)
// and needs no runtime permission (v2.0.8 security pass: none is requested any more).
// Backup export / import keeps working through the system file picker.
// ---------------------------------------------------------------------------

/** Largest backup file that is ever read into memory (a real backup is a few KB). */
private const val MAX_BACKUP_BYTES = 5 * 1024 * 1024

/** Reads the whole stream, or returns null as soon as it turns out to be bigger than [limit] bytes. */
private fun java.io.InputStream.readCapped(limit: Int): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val n = read(buf)
        if (n < 0) break
        total += n
        if (total > limit) return null
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

@Composable
private fun StorageSection(state: AppState, store: AppStore, env: FsEnv, onPath: (String) -> Unit) {
    val ctx = LocalContext.current
    var message by remember { mutableStateOf("") }
    val okText = t("backupDone")
    val failText = t("backupFailed")

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            message = try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(store.backupJson().toByteArray(Charsets.UTF_8)) }
                okText
            } catch (e: Exception) {
                failText
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            message = try {
                // a backup of tasks / notes is a few KB; anything above 5 MB is not a backup
                val raw = ctx.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readCapped(MAX_BACKUP_BYTES)
                    bytes?.toString(Charsets.UTF_8)
                }
                if (raw != null && store.restore(raw)) okText else failText
            } catch (e: Exception) {
                failText
            }
        }
    }

    // the storage folder: granted by the system folder picker itself (SAF) — no permission needed
    // attachments folder: notice -> permission dialogs -> system folder picker (see FolderChooser.kt)
    val chooseFolder = rememberFolderChooser { uri -> onPath(uri.toString()) }

    val folder = Storage.folder(state.settings)
    val folderName = folder?.let { Storage.folderLabel(it) } ?: ""

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // current folder + chooser
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FsIcon("folder-open", size = 15.dp, tint = env.theme.accent)
            Column(Modifier.weight(1f)) {
                Text(
                    t("storageFolder"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp),
                    color = cardText()
                )
                Text(
                    if (folder != null) folderName else t("folderNotSet"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    color = if (folder != null) cardText() else cardDim(),
                    maxLines = 1
                )
            }
            ChromeButton(
                onClick = { chooseFolder() },
                variant = ChromeVariant.Small
            ) {
                FsIcon("folder-open", size = 13.dp)
                ChromeLabel(t("chooseFolder"), variant = ChromeVariant.Small)
            }
        }
        Text(
            t("storageHint"),
            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
            color = cardDim()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChromeButton(
                onClick = { exporter.launch("FutureSteps-backup.json") },
                variant = ChromeVariant.Small,
                modifier = Modifier.weight(1f)
            ) {
                FsIcon("arrow-up", size = 13.dp)
                ChromeLabel(t("backupExport"), variant = ChromeVariant.Small)
            }
            ChromeButton(
                onClick = { importer.launch(arrayOf("*/*")) },
                variant = ChromeVariant.Small,
                modifier = Modifier.weight(1f)
            ) {
                FsIcon("hard-drive", size = 13.dp)
                ChromeLabel(t("backupImport"), variant = ChromeVariant.Small)
            }
        }
        if (message.isNotEmpty()) {
            Text(
                message,
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                color = env.theme.accent
            )
        }
        Text(
            t("backupHint"),
            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
            color = cardDim()
        )
    }
}

// ---------------------------------------------------------------------------
// About modal
// ---------------------------------------------------------------------------

@Composable
private fun AboutModal(env: FsEnv, onDismiss: () -> Unit) {
    ModalCard(onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FsText(t("aboutTitle"), fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            SilvaLogo(LogoSize.Lg)
            Spacer(Modifier.height(20.dp))
            FsText(t("tagline"), fontSize = 15.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(
                t("aboutBody"),
                lineHeight = 20.sp,
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Medium, fontSize = 12.sp),
                color = cardDim()
            )
            Spacer(Modifier.height(18.dp))
            listOf("100% Offline", "Compose", "Clean Arch", "SAF", "0% Battery").chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    row.forEach { b ->
                        FsChip { Digits(b, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            ChromeButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                ChromeLabel(t("close"))
            }
        }
    }
}

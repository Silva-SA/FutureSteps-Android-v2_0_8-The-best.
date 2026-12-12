package com.silvaai.futuresteps.ui.whiteboard

import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeLabel
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.ModalCard
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily

// ---------------------------------------------------------------------------
// Bottom tool bar (v2.0.3) — pen / text / image / shapes / move / eraser /
// page / delete-selection. Each colour tool carries a dot in its CURRENT
// colour; tapping pen, text or shapes slides its own panel in right above the
// bar (see WbPanels.kt), so there is no separate "palette" button any more.
// ---------------------------------------------------------------------------

@Composable
internal fun WbBottomBar(
    tool: WbTool,
    style: WbStyle,
    hasSelection: Boolean,
    boardColor: Long,
    panelOpen: Boolean,
    hint: String,
    hintVisible: Boolean,
    onTool: (WbTool) -> Unit,
    onOpenPage: () -> Unit,
    onOpenEmoji: () -> Unit,
    onPickImage: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    val env = LocalFsEnv.current
    val barShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(barShape)
            .background(wbChromeBrush())
            .border(1.dp, wbChromeLine(), barShape)
            .navigationBarsPadding()
    ) {
        // one-line hint that teaches the current tool's gesture, auto-hides —
        // and steps aside while a panel occupies the space above the tools
        AnimatedVisibility(visible = hintVisible && !panelOpen) {
            Text(
                hint,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = wbSheetDim(),
                textAlign = TextAlign.Center
            )
        }
        // horizontally scrollable so all tools stay reachable on narrow screens
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // tapping a tool selects it AND opens its panel (pen / text / shapes / eraser)
            WbToolButton(
                icon = "pencil", label = t("wbPen"), selected = tool == WbTool.PEN,
                dot = Color(style.penColor), tag = "wbToolPen"
            ) { onTool(WbTool.PEN) }
            WbToolButton(
                icon = "type", label = t("wbText"), selected = tool == WbTool.TEXT,
                dot = Color(style.textColor), tag = "wbToolText"
            ) { onTool(WbTool.TEXT) }
            // image from the device gallery (system browser, no store)
            WbToolButton(icon = "image", label = t("wbImage"), selected = false, tag = "wbToolImage") { onPickImage() }
            WbToolButton(
                icon = "layout-grid", label = t("wbShapes"), selected = tool == WbTool.SHAPE,
                dot = if (style.shapeKind == "emoji") null else Color(style.shapeColor), tag = "wbToolShapes"
            ) { onTool(WbTool.SHAPE) }
            // v2.0.4: the system-emoji picker — every emoji the keyboard carries
            WbToolButton(icon = "sparkles", label = t("shEmoji"), selected = false, tag = "wbToolEmoji") { onOpenEmoji() }
            // move/resize/select — grabs any item in one tap (the double-tap
            // model applies to the DRAWING tools only)
            WbToolButton(
                icon = "arrow-up", label = t("wbSelect"), selected = tool == WbTool.SELECT, tag = "wbToolSelect"
            ) {
                onTool(WbTool.SELECT)
            }
            // v2.0.4: the eraser opens its SIZE panel (ghost circle on the page)
            WbToolButton(
                icon = "droplets", label = t("wbEraser"), selected = tool == WbTool.ERASER, tag = "wbToolEraser"
            ) {
                onTool(WbTool.ERASER)
            }
            // page panel: paper colour + blank / millimetre-grid style, with a
            // dot in the current paper colour
            WbToolButton(
                icon = "whiteboard", label = t("wbPage"), selected = false, dot = Color(boardColor), tag = "wbToolPage"
            ) {
                onOpenPage()
            }
            if (hasSelection) {
                WbToolButton(icon = "trash", label = t("del"), selected = false, tag = "wbToolDelete") { onDeleteSelected() }
            }
        }
    }
}

/** One tool slot: icon + caption, theme chrome styling, a colour dot when relevant. */
@Composable
private fun WbToolButton(
    icon: String,
    label: String,
    selected: Boolean,
    tag: String,
    dot: Color? = null,
    onClick: () -> Unit
) {
    val env = LocalFsEnv.current
    val shape = RoundedCornerShape(13.dp)
    Column(
        Modifier
            .testTag(tag)
            .clip(shape)
            .background(
                if (selected) Brush.verticalGradient(listOf(env.theme.accentHi, env.theme.accent))
                else if (env.theme.isDark) Brush.verticalGradient(listOf(Color(0x29FFFFFF), Color(0x0DFFFFFF)))
                else Brush.verticalGradient(listOf(Color(0x14000000), Color(0x0D000000)))
            )
            .border(1.dp, if (selected) Color(0x66FFFFFF) else wbChromeLine(), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            FsIcon(icon, size = 17.dp, tint = if (selected) Color.White else wbSheetText())
            if (dot != null) {
                // the current colour of this tool: a real disc with a dark rim,
                // readable on the themed chrome and on the selected capsule alike
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .testTag("${tag}Dot")
                        .clip(CircleShape)
                        .drawBehind { drawCircle(dot) }
                        .border(1.5.dp, Color(0x66000000), CircleShape)
                )
            }
        }
        Text(
            label,
            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 8.5.sp),
            color = if (selected) Color.White else wbSheetDim(),
            maxLines = 1
        )
    }
}

/** One-line field painted live in the chosen weight / slant / underline / colour. */
@Composable
private fun WbStyledField(
    value: String,
    onValueChange: (String) -> Unit,
    style: WbStyle,
    paper: Long,
    focusRequester: FocusRequester,
    onDone: () -> Unit
) {
    val env = LocalFsEnv.current
    val shape = RoundedCornerShape(12.dp)
    val look = TextStyle(
        // the SAME system face the board paints with (Typeface.DEFAULT)
        fontFamily = FontFamily.Default,
        fontWeight = if (style.textBold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (style.textItalic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (style.textUnderline) TextDecoration.Underline else null,
        fontSize = 20.sp,
        color = Color(style.textColor)
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .clip(shape)
            .background(Color(paper), shape)
            .border(1.5.dp, env.theme.accent.copy(alpha = 0.6f), shape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        textStyle = look,
        singleLine = true,
        cursorBrush = SolidColor(env.theme.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        decorationBox = { inner ->
            if (value.isEmpty()) {
                Text(
                    t("wbTextPlaceholder"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    color = Color(0xFF9A9AA6),
                    maxLines = 1
                )
            }
            inner()
        }
    )
}

// ---------------------------------------------------------------------------
// Export sheet: PDF (month-table pipeline) or PNG — into the whiteboard folder
// ---------------------------------------------------------------------------

@Composable
internal fun WbExportSheet(
    tree: android.net.Uri?,
    exporting: Boolean,
    result: String?,
    folderName: String,
    onPickFolder: () -> Unit,
    onExport: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val env = LocalFsEnv.current
    ModalCard(onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsIcon("file-down", size = 16.dp, tint = env.theme.accent)
            FsText2(t("wbExport"), Modifier.weight(1f))
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                t("wbExportHint"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                color = Color(0xFF8A8A94)
            )
            if (tree == null) {
                Text(
                    t("folderNotSet"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    color = Color(0xFF3A3A44)
                )
                ChromeButton(onClick = onPickFolder, variant = ChromeVariant.Small, modifier = Modifier.fillMaxWidth()) {
                    FsIcon("folder-open", size = 13.dp)
                    ChromeLabel(t("chooseFolder"), variant = ChromeVariant.Small)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FsIcon("folder-open", size = 13.dp, tint = env.theme.accent)
                    Text(
                        Storage2Label(tree) + " / " + folderName,
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = Color(0xFF3A3A44),
                        maxLines = 1
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChromeButton(
                        onClick = { onExport(true) },
                        capsule = true,
                        enabled = !exporting,
                        modifier = Modifier.weight(1f)
                    ) {
                        FsIcon("file-down", size = 15.dp, tint = Color.White)
                        ChromeLabel(if (exporting) t("exporting") else "PDF", capsule = true)
                    }
                    ChromeButton(
                        onClick = { onExport(false) },
                        enabled = !exporting,
                        variant = ChromeVariant.Small,
                        modifier = Modifier.weight(1f)
                    ) {
                        FsIcon("image", size = 15.dp)
                        ChromeLabel("PNG", variant = ChromeVariant.Small)
                    }
                }
                when {
                    result != null && result.isEmpty() -> Text(
                        t("exportFailed"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                        color = Color(0xFFEF4444)
                    )
                    result != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FsIcon("check", size = 13.dp, tint = env.theme.accent)
                        Text(
                            t("exportedTo") + " " + result,
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                            color = env.theme.accent
                        )
                    }
                }
            }
        }
    }
}

private fun Storage2Label(tree: android.net.Uri): String =
    com.silvaai.futuresteps.data.Storage.folderLabel(tree)

// ---------------------------------------------------------------------------
// Reset confirmation (destructive → warning with an explicit confirm button)
// ---------------------------------------------------------------------------

@Composable
internal fun WbResetConfirm(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val env = LocalFsEnv.current
    ModalCard(onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsIcon("trash", size = 15.dp, tint = env.theme.accent)
            FsText2(t("wbResetTitle"), Modifier.weight(1f))
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                t("wbResetBody"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = Color(0xFF5A5A66)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier
                        .weight(1.6f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFF87171), Color(0xFFDC2626), Color(0xFFB91C1C))))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onConfirm)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FsIcon("trash", size = 15.dp, tint = Color.White)
                    Text(
                        t("confirmDeleteBtn"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                        color = Color.White
                    )
                }
                ChromeButton(onClick = onDismiss, ghost = true, modifier = Modifier.weight(1f)) {
                    ChromeLabel(t("cancel"), ghost = true)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Exit confirmation — the board holds unsaved work; closing (X or back) warns
// first, exactly like the reset warning
// ---------------------------------------------------------------------------

@Composable
internal fun WbExitConfirm(onClose: () -> Unit, onDismiss: () -> Unit) {
    val env = LocalFsEnv.current
    ModalCard(onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsIcon("x", size = 15.dp, tint = env.theme.accent)
            FsText2(t("wbExitTitle"), Modifier.weight(1f))
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                t("wbExitBody"),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = Color(0xFF5A5A66)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier
                        .weight(1.6f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFF87171), Color(0xFFDC2626), Color(0xFFB91C1C))))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FsIcon("x", size = 15.dp, tint = Color.White)
                    Text(
                        t("wbExitBtn"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                        color = Color.White
                    )
                }
                ChromeButton(onClick = onDismiss, ghost = true, modifier = Modifier.weight(1f)) {
                    ChromeLabel(t("wbStayBtn"), ghost = true)
                }
            }
        }
    }
}

/** header title helper (modal headers use the app's chrome text look). */
@Composable
private fun FsText2(text: String, modifier: Modifier = Modifier) {
    val env = LocalFsEnv.current
    Text(
        text,
        modifier,
        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 16.sp),
        color = Color(0xFF2A2A34)
    )
}

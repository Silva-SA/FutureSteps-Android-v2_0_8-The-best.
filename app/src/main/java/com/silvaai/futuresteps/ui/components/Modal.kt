package com.silvaai.futuresteps.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily

/**
 * A real dialog window (dimmed scrim, back-button dismiss, keyboard-aware) hosting a
 * metal-frame card capped at 430dp wide like the original.
 *
 * v2.0.8: [footer] is a bar PINNED to the card's bottom edge (the editors' Save /
 * Cancel row) — the content above it scrolls, the buttons never leave the screen.
 * With [lockExit] the window closes ONLY through its own buttons: Back and a tap
 * on the dimmed area do nothing, so a slip of the finger never throws away a
 * half-typed task / plan / quote. The X at the top is part of the content and
 * keeps scrolling with it, exactly as before.
 */
@Composable
fun ModalCard(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    lockExit: Boolean = false,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val screenH = LocalConfiguration.current.screenHeightDp
    val env = LocalFsEnv.current
    Dialog(
        onDismissRequest = { if (!lockExit) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !lockExit,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (lockExit) Modifier
                    else Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            MetalFrame(
                modifier = modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 430.dp)
                    .heightIn(max = (screenH - 64).dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* swallow clicks inside the card */ }
                    )
            ) {
                if (footer != null) {
                    // the card grows with its content up to the screen cap; the
                    // scrolling part takes what is left above the pinned bar
                    Column(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            content()
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    // the hairline that separates the bar from the form
                                    drawLine(
                                        color = env.theme.line,
                                        start = Offset.Zero,
                                        end = Offset(size.width, 0f),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)
                        ) {
                            footer()
                        }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 20.dp)
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

/**
 * Confirmation window (v1.7): a warning message + an explicit destructive button,
 * shown before deleting a task or a plan so nothing is lost by an accidental tap.
 * The red capsule is unmistakably different from every other button in the app.
 */
@Composable
fun ConfirmCard(
    title: String,
    itemName: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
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
            FsIcon("trash", size = 15.dp, tint = env.theme.accent)
            Text(
                title,
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 16.sp),
                color = cardText(),
                modifier = Modifier.weight(1f)
            )
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            if (itemName.isNotBlank()) {
                Text(
                    itemName,
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                    color = cardText(),
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(
                message,
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = cardDim()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // destructive confirm — red capsule, impossible to mistake
                Row(
                    Modifier
                        .weight(1.6f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFF87171), Color(0xFFDC2626), Color(0xFFB91C1C))
                            )
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onConfirm
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FsIcon("trash", size = 15.dp, tint = Color.White)
                    Text(
                        confirmLabel,
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                        color = Color.White
                    )
                }
                ChromeButton(onClick = onDismiss, ghost = true, modifier = Modifier.weight(1f)) {
                    ChromeLabel(cancelLabel, ghost = true)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Generic notice card: an info title, a paragraph, a primary button and a Cancel button. */
@Composable
private fun NoticeCard(
    titleKey: String,
    bodyKey: String,
    goKey: String,
    goIcon: String,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    val env = LocalFsEnv.current
    ModalCard(onDismiss = onDismiss) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsIcon("info", size = 15.dp, tint = env.theme.accent)
            Text(
                t(titleKey),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Black, fontSize = 16.sp),
                color = cardText(),
                modifier = Modifier.weight(1f)
            )
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(
                t(bodyKey),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = cardDim()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChromeButton(onClick = onContinue, modifier = Modifier.weight(1.6f)) {
                    FsIcon(goIcon, size = 15.dp)
                    ChromeLabel(t(goKey))
                }
                ChromeButton(onClick = onDismiss, ghost = true, modifier = Modifier.weight(1f)) {
                    ChromeLabel(t("cancel"), ghost = true)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/**
 * Plain-language notice shown BEFORE the permission dialogs and the system folder picker:
 * what the app will write into the chosen folder and read back, that it can reach nothing
 * else, and that nothing leaves the device.
 */
@Composable
fun FolderExplainCard(onContinue: () -> Unit, onDismiss: () -> Unit) =
    NoticeCard("folderExplainTitle", "folderExplainBody", "folderExplainGo", "folder-open", onContinue, onDismiss)

/**
 * Shown when Android will no longer display the permission dialog (the user denied it
 * more than once): the only way left is the app's own page in the system settings.
 */
@Composable
fun PermissionBlockedCard(onOpenSettings: () -> Unit, onDismiss: () -> Unit) =
    NoticeCard("storagePermBlockedTitle", "storagePermBlockedBody", "storagePermOpenSettings", "settings", onOpenSettings, onDismiss)

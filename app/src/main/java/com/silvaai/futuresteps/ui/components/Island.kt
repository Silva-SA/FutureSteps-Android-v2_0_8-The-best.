package com.silvaai.futuresteps.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.Quote
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.FsColors
import kotlinx.coroutines.delay
import com.silvaai.futuresteps.ui.paint.PaintPicker
import com.silvaai.futuresteps.ui.paint.PaintSpec
import com.silvaai.futuresteps.ui.paint.paintPrimary
import com.silvaai.futuresteps.ui.paint.drawPaint
import com.silvaai.futuresteps.ui.theme.baseFamily

/**
 * Look of the COLLAPSED island pill — change these functions to restyle it in ONE place
 * (e.g. return theme.bg2 / theme.surface so the pill blends with the app background).
 * Icons and text inside the collapsed pill use [collapsedContent] (white on the default black pill).
 */
object IslandStyle {
    /** The collapsed pill follows the app theme: same surface colour as the cards. */
    fun collapsedBackground(theme: FsColors): Color = theme.surface
    fun collapsedBorder(theme: FsColors): Color = theme.line
    /** Text / icon colour inside the collapsed pill (readable on every theme, light or dark). */
    fun collapsedContent(theme: FsColors): Color = theme.text
}

/**
 * The Dynamic-Island wisdom widget: a collapsed pill that expands into the
 * full wisdom card (island / island.expanded / island-content).
 */
@Composable
fun QuoteIsland(
    quotes: List<Quote>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    /** rotate to the next wisdom every 6 s while collapsed (pass false when the app is in the background) */
    autoRotate: Boolean,
    fallbackPaint: PaintSpec,
    onUpdate: (Quote) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: (text: String, paint: PaintSpec) -> Unit,
    onPaintChange: (PaintSpec) -> Unit
) {
    val env = LocalFsEnv.current
    var index by remember { mutableIntStateOf(0) }
    var editorOpen by remember { mutableStateOf(false) }
    var painterOpen by remember { mutableStateOf(false) }
    var editingQuote by remember { mutableStateOf<Quote?>(null) }

    val quote = quotes.getOrNull(index % quotes.size.coerceAtLeast(1))
    val activePaint = quote?.paint ?: fallbackPaint

    val shape = if (expanded) RoundedCornerShape(42.dp) else RoundedCornerShape(999.dp)
    val theme = env.theme
    val pill = IslandStyle.collapsedContent(theme)
    val accentTone = paintPrimary(activePaint)   // the colour the user picked for this wisdom

    // gentle auto-rotation: ONE wake-up every 6 s, only while collapsed, visible and in the foreground
    LaunchedEffect(autoRotate, expanded, editorOpen, painterOpen, quotes.size) {
        if (autoRotate && !expanded && !editorOpen && !painterOpen && quotes.size >= 2) {
            while (true) {
                delay(6000L)
                index = (index + 1) % quotes.size
            }
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 240.dp, max = 400.dp)
            .then(if (expanded) Modifier.fillMaxWidth() else Modifier)
            .animateContentSize(tween(500))
            .clip(shape)
            .background(if (expanded) Color.Black else IslandStyle.collapsedBackground(theme))
            .border(0.5.dp, if (expanded) Color(0x1AFFFFFF) else IslandStyle.collapsedBorder(theme), shape)
            .drawBehind { if (expanded) drawPaint(activePaint) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { if (!expanded) onExpandedChange(true) }
            .padding(if (expanded) 20.dp else 0.dp)
    ) {
        if (!expanded) {
            Row(
                Modifier
                    .height(36.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(accentTone.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    FsIcon("quote", size = 12.dp, tint = accentTone)
                }
                Crossfade(
                    targetState = quote?.id ?: "",
                    modifier = Modifier.weight(1f),
                    animationSpec = tween(400),
                    label = "islandQuote"
                ) { id ->
                    Text(
                        quotes.firstOrNull { it.id == id }?.text ?: t("noQuote"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                        color = pill.copy(alpha = 0.9f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(3) { i ->
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (i == index % 3) accentTone else pill.copy(alpha = 0.25f))
                        )
                    }
                }
            }
        } else {
            // header
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x1AFFFFFF)),
                    contentAlignment = Alignment.Center
                ) { FsIcon("quote", size = 16.dp, tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(
                        t("appName"),
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                        color = Color.White,
                        lineHeight = 13.sp
                    )
                    Text(
                        "${quotes.size} ${t("wisdomsLabel")}",
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = Color(0x80FFFFFF)
                    )
                }
                IslandCircleBtn("palette", t("quoteColor")) { painterOpen = true }
                IslandCircleBtn("x", "") { onExpandedChange(false) }
            }

            Spacer(Modifier.height(8.dp))

            // text
            Text(
                quote?.text ?: t("noQuote"),
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 24.sp),
                color = Color.White
            )

            // footer
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .drawBehind {
                        drawRect(
                            Brush.verticalGradient(listOf(Color(0x1AFFFFFF), Color(0x1AFFFFFF))),
                            topLeft = Offset(0f, 0f),
                            size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IslandCircleBtn("pencil", t("edit")) {
                    quote?.let { editingQuote = it; editorOpen = true }
                }
                IslandCircleBtn("trash", t("del")) {
                    quote?.let { onDelete(it.id); index = 0 }
                }
                Spacer(Modifier.weight(1f))
                if (quotes.size > 1) {
                    IslandCircleBtn("arrow-left", "") {
                        index = (index - 1 + quotes.size) % quotes.size
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        quotes.take(5).forEachIndexed { i, _ ->
                            Box(
                                Modifier
                                    .size(if (i == index % quotes.size) 16.dp else 6.dp, 6.dp)
                                    .clip(CircleShape)
                                    .background(if (i == index % quotes.size) Color.White else Color(0x4DFFFFFF))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { index = i }
                            )
                        }
                    }
                    IslandCircleBtn("arrow-right", "") {
                        index = (index + 1) % quotes.size
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // add button (white pill)
            Row(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { editingQuote = null; editorOpen = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FsIcon("plus", size = 14.dp, tint = Color.Black)
                Text(
                    t("addQuote"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                    color = Color.Black
                )
            }
        }
    }
    } // outer centered Box

    // ---- editors ----
    if (editorOpen) {
        QuoteEditorModal(
            initial = editingQuote,
            initialPaint = editingQuote?.paint ?: fallbackPaint,
            onSave = { text, paint ->
                if (editingQuote == null) onAdd(text, paint)
                else editingQuote?.let { onUpdate(it.copy(text = text, paint = paint)) }
                editorOpen = false
            },
            onPaintChangeOnly = onPaintChange,
            onDismiss = { editorOpen = false }
        )
    }

    if (painterOpen && quote != null) {
        ModalCard(onDismiss = { painterOpen = false }) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    t("quoteColor"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp),
                    color = cardText(),
                    modifier = Modifier.weight(1f)
                )
                ChromeButton(onClick = { painterOpen = false }, variant = ChromeVariant.IconSmall) {
                    FsIcon("x", size = 14.dp)
                }
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                PaintPicker(
                    paint = quote.paint,
                    onChange = { p -> onUpdate(quote.copy(paint = p)) }
                )
            }
        }
    }
}

@Composable
private fun IslandCircleBtn(icon: String, contentDesc: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        Modifier
            .then(modifier)
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(0x1AFFFFFF))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        FsIcon(icon, size = 14.dp, tint = Color(0xCCFFFFFF))
    }
}

/**
 * The wisdom editor: paint-tinted card with textarea + full paint picker.
 */
@Composable
fun QuoteEditorModal(
    initial: Quote?,
    initialPaint: PaintSpec,
    onSave: (String, PaintSpec) -> Unit,
    onPaintChangeOnly: (PaintSpec) -> Unit,
    onDismiss: () -> Unit
) {
    val env = LocalFsEnv.current
    var text by remember { mutableStateOf(initial?.text ?: "") }
    var paint by remember { mutableStateOf(initial?.paint ?: initialPaint) }

    val screenH = LocalConfiguration.current.screenHeightDp
    // v2.0.8: the window closes ONLY through its own buttons — Save / Cancel
    // pinned below, the X at the top. Back and a tap on the dimmed area do
    // nothing, so a slip of the finger never throws the quote away
    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(16.dp)
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .heightIn(max = (screenH - 64).dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF141618))
                .drawBehind { drawPaint(paint) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { }
                )
        ) {
            // the form (title, X, text, colour picker) scrolls under the bar
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)
            ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x1AFFFFFF)),
                    contentAlignment = Alignment.Center
                ) { FsIcon("quote", size = 16.dp, tint = Color.White) }
                Text(
                    if (initial == null) t("addQuote") else t("edit"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp),
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                IslandCircleBtn("x", "", Modifier.testTag("quoteEditorClose")) { onDismiss() }
            }

            Spacer(Modifier.height(12.dp))

            MetalInput(
                value = text,
                onValueChange = { text = it },
                placeholder = t("quotePlaceholder"),
                singleLine = false,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().height(120.dp)
            )

            Spacer(Modifier.height(16.dp))

            PaintPicker(paint = paint, onChange = { paint = it })
            }

            // v2.0.8: Save / Cancel PINNED to the card's bottom edge — on screen
            // however far the colour settings reach
            Row(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(Color(0x1AFFFFFF), Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                    }
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ChromeButton(
                    onClick = {
                        if (text.isNotBlank()) onSave(text.trim(), paint)
                        else onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    capsule = true
                ) {
                    FsIcon("check", size = 16.dp, tint = env.theme.capsule.text)
                    ChromeLabel(t("save"), capsule = true)
                }
                ChromeButton(onClick = onDismiss, ghost = true, modifier = Modifier.weight(1f)) {
                    ChromeLabel(t("cancel"), ghost = true)
                }
            }
        }
    }
    }
}

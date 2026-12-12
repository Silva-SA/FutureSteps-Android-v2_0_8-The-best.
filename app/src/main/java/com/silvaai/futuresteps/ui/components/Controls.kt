package com.silvaai.futuresteps.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.theme.digitsStyle
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Segmented control (seg / seg-blue)
// ---------------------------------------------------------------------------

@Composable
fun SegRow(
    modifier: Modifier = Modifier,
    height: Dp = 32.dp,
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalFsEnv.current.theme
    Row(
        modifier
            .fillMaxWidth()
            .height(height + 8.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Brush.verticalGradient(listOf(Color(0x59000000), Color(0x0FFFFFFF))))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(13.dp))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        content()
    }
}

@Composable
fun RowScope.SegButton(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 32.dp,
    content: @Composable RowScope.() -> Unit
) {
    val theme = LocalFsEnv.current.theme
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .height(height)
            .clip(shape)
            .then(
                if (selected) Modifier
                    .background(Brush.verticalGradient(listOf(Color(0xFF60A5FA), Color(0xFF2563EB), Color(0xFF1D4ED8))))
                    .drawBehind {
                        drawRect(
                            Brush.verticalGradient(listOf(Color(0x80FFFFFF), Color.Transparent)),
                            size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())
                        )
                    }
                else Modifier
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        content()
    }
}

@Composable
fun SegLabel(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    fontSize: Int = 13,
    idleColor: Color? = null
) {
    val env = LocalFsEnv.current
    Text(
        text,
        modifier,
        style = TextStyle(
            fontFamily = baseFamily(env),
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize.sp
        ),
        // "idleColor" lets a caller lift the unselected label out of the dim gray
        // (v1.7: the Home equalizer toggle words were hard to read at 12sp + textDim)
        color = if (selected) Color.White else (idleColor ?: env.theme.textDim)
    )
}

// ---------------------------------------------------------------------------
// Chip (chips row of task meta)
// ---------------------------------------------------------------------------

@Composable
fun FsChip(
    modifier: Modifier = Modifier,
    height: Dp = 24.dp,
    content: @Composable RowScope.() -> Unit
) {
    val env = LocalFsEnv.current
    val theme = env.theme
    Row(
        modifier
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(Brush.verticalGradient(listOf(theme.chipBgTop, theme.chipBgBottom)))
            .border(1.dp, theme.chipBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        content()
    }
}

@Composable
fun ChipText(text: String, modifier: Modifier = Modifier, fontSize: Int = 11) {
    val env = LocalFsEnv.current
    Text(
        text,
        modifier,
        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = fontSize.sp),
        color = cardText()
    )
}

// ---------------------------------------------------------------------------
// Metal input (metal-input)
// ---------------------------------------------------------------------------

@Composable
fun MetalInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    fontSize: Int = 14,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions =
        androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions =
        androidx.compose.foundation.text.KeyboardActions.Default
) {
    val env = LocalFsEnv.current
    val theme = env.theme
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(theme.inputTop, theme.inputBottom)))
            .border(
                width = if (focused) 1.dp else 1.dp,
                brush = if (focused) SolidColor(theme.accent) else SolidColor(theme.inputBorder),
                shape = shape
            )
            .drawBehind {
                if (focused) {
                    drawRoundRect(
                        color = Color(0x403B82F6),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = Stroke(width = 6.dp.toPx())
                    )
                }
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        androidx.compose.foundation.layout.Column {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                textStyle = TextStyle(
                    fontFamily = baseFamily(env),
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize.sp,
                    color = theme.text
                ),
                cursorBrush = SolidColor(theme.accent),
                visualTransformation = VisualTransformation.None,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                style = TextStyle(
                                    fontFamily = baseFamily(env),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = fontSize.sp
                                ),
                                color = theme.textDim.copy(alpha = 0.75f),
                                maxLines = 1
                            )
                        }
                        inner()
                    }
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Chrome switch (chrome-switch)
// ---------------------------------------------------------------------------

@Composable
fun ChromeSwitch(
    on: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalFsEnv.current.theme
    val trackW = 58.dp
    val trackH = 32.dp
    val knobSize = 26.dp
    val off = animateDpAsState(if (on) trackW - knobSize - 4.dp else 2.dp, tween(250), label = "knob")
    Box(
        modifier
            .size(trackW, trackH)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (on) Brush.verticalGradient(listOf(Color(0xFF1D4ED8), Color(0xFF2563EB), Color(0xFF3B82F6)))
                else Brush.verticalGradient(listOf(Color(0xFF3A3A42), Color(0xFF26262D), Color(0xFF33333B)))
            )
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(999.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onChange(!on) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .offset { IntOffset(off.value.roundToPx(), 0) }
                .size(knobSize)
                .clip(CircleShape)
                .drawBehind {
                    drawCircle(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to Color.White, 0.40f to Color(0xFFD8D9E0),
                                0.70f to Color(0xFF9FA1AC), 1f to Color(0xFFE7E8EE)
                            ),
                            center = Offset(size.width * 0.34f, size.height * 0.28f),
                            radius = size.width * 0.95f
                        )
                    )
                }
        )
    }
}

// ---------------------------------------------------------------------------
// Sub-check (chrome 22px checkbox)
// ---------------------------------------------------------------------------

@Composable
fun SubCheck(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(7.dp)
    val env = LocalFsEnv.current
    Box(
        modifier
            .size(22.dp)
            .clip(shape)
            .background(
                if (on) Brush.verticalGradient(listOf(Color(0xFF7DD3FC), Color(0xFF2563EB)))
                else Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFFFDFDFE), 0.40f to Color(0xFFC6C7CF),
                        0.60f to Color(0xFF9C9EA9), 1f to Color(0xFFE4E5EB)
                    )
                )
            )
            .border(1.dp, if (on) Color(0x66FFFFFF) else Color(0x80FFFFFF), shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (on) {
            com.silvaai.futuresteps.ui.FsIcon("check", size = 14.dp, tint = Color.White)
        }
    }
}

// ---------------------------------------------------------------------------
// Progress bar (pbar) + progress ring
// ---------------------------------------------------------------------------

@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    fillBrush: Brush = Brush.verticalGradient(listOf(Color(0xFF7DD3FC), Color(0xFF38BDF8), Color(0xFF2563EB)))
) {
    val theme = LocalFsEnv.current.theme
    val p = progress.coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0x14FFFFFF))))
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0x14FFFFFF))),
                    size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx())
                )
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth(p)
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(fillBrush)
        )
    }
}

@Composable
fun ProgressRing(
    ratio: Float,
    size: Dp = 96.dp,
    stroke: Dp = 9.dp,
    label: String? = null,
    sub: String? = null,
    modifier: Modifier = Modifier
) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val p = ratio.coerceIn(0f, 1f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(size)) {
            val r = (this.size.minDimension - stroke.toPx()) / 2f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            // track
            drawCircle(color = Color(0x59000000), radius = r, center = c, style = Stroke(stroke.toPx()))
            // progress with glow
            val sweep = 360f * p
            val arcBrush = Brush.linearGradient(listOf(Color(0xFF7DD3FC), Color(0xFF38BDF8), Color(0xFF2563EB)))
            drawArc(
                brush = arcBrush,
                startAngle = -90f, sweepAngle = sweep, useCenter = false,
                topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                style = Stroke(stroke.toPx() * 1.8f, cap = StrokeCap.Round), alpha = 0.30f
            )
            drawArc(
                brush = arcBrush,
                startAngle = -90f, sweepAngle = sweep, useCenter = false,
                topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                style = Stroke(stroke.toPx(), cap = StrokeCap.Round)
            )
            // inner hairline
            drawCircle(
                color = Color(0x24FFFFFF), radius = r - stroke.toPx() - 2.5f, center = c,
                style = Stroke(1f)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label ?: "${(p * 100).roundToInt()}%",
                style = digitsStyle.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = if (size >= 90.dp) 20.sp else 14.sp
                ),
                color = cardText()
            )
            if (sub != null) {
                Text(
                    sub,
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 9.sp),
                    color = cardDim().copy(alpha = 0.8f)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Accordion card (gt component: icon + title + extra + chevron, expandable)
// ---------------------------------------------------------------------------

@Composable
fun AccordionCard(
    icon: String,
    title: String,
    extra: (@Composable () -> Unit)? = null,
    defaultOpen: Boolean = false,
    body: @Composable ColumnScope.() -> Unit
) {
    val env = LocalFsEnv.current
    var open by remember { mutableStateOf(defaultOpen) }
    val rot by animateFloatAsState(if (open) 180f else 0f, tween(300), label = "chev")
    MetalFrame {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { open = !open }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                com.silvaai.futuresteps.ui.FsIcon(icon, size = 17.dp, tint = cardDim())
                Text(
                    title,
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
                    color = cardText(),
                    modifier = Modifier.weight(1f)
                )
                extra?.invoke()
                com.silvaai.futuresteps.ui.FsIcon(
                    "chevron-down", size = 16.dp, tint = cardDim(),
                    modifier = Modifier.graphicsLayer { rotationZ = rot }
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = open,
                enter = androidx.compose.animation.expandVertically(animationSpec = tween(380, easing = FsEasing)),
                exit = androidx.compose.animation.shrinkVertically(animationSpec = tween(280))
            ) {
                androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp), content = body)
            }
        }
    }
}


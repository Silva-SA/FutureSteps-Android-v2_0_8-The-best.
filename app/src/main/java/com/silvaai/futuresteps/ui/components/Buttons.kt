package com.silvaai.futuresteps.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.ui.theme.FsColors
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily

enum class ChromeVariant(val height: Dp, val radius: Dp, val fontSize: Int, val padH: Dp, val width: Dp?) {
    Normal(46.dp, 14.dp, 15, 18.dp, null),
    Small(36.dp, 11.dp, 13, 12.dp, null),
    Icon(40.dp, 12.dp, 14, 0.dp, 40.dp),
    IconSmall(34.dp, 10.dp, 13, 0.dp, 34.dp),
    Wide(52.dp, 16.dp, 15, 18.dp, null),
    Hero(56.dp, 18.dp, 17, 34.dp, null)
}

private val chromeGradient = Brush.verticalGradient(
    colorStops = arrayOf(
        0.00f to Color.White,
        0.16f to Color(0xFFE9EAEE),
        0.38f to Color(0xFFC9CAD2),
        0.49f to Color(0xFF9698A2),
        0.52f to Color(0xFF83858F),
        0.66f to Color(0xFFBCBEC8),
        0.88f to Color(0xFFEDEDF2),
        1.00f to Color.White
    )
)

private val ghostGradient = Brush.verticalGradient(
    colorStops = arrayOf(
        0.00f to Color(0xFF4B4B54),
        0.45f to Color(0xFF35353D),
        0.55f to Color(0xFF2A2A31),
        1.00f to Color(0xFF3F3F48)
    )
)

@Composable
fun ChromeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ChromeVariant = ChromeVariant.Normal,
    ghost: Boolean = false,
    capsule: Boolean = false,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val caps = theme.capsule

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, tween(120), label = "cs")
    val ty by animateDpAsState(if (pressed) 2.dp else 0.dp, tween(120), label = "ct")

    var sweep by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(pressed) {
        if (pressed) {
            sweep = 0f
            val t = androidx.compose.animation.core.Animatable(0f)
            t.animateTo(1f, tween(900)) { sweep = value }
        }
    }

    val bgBrush = when {
        capsule -> Brush.verticalGradient(listOf(caps.top, caps.mid, caps.bottom))
        ghost -> ghostGradient
        else -> chromeGradient
    }
    val borderColor = when {
        capsule -> Color(0x66FFFFFF)
        ghost -> Color(0x2EFFFFFF)
        else -> Color(0x8CFFFFFF)
    }
    val shape = RoundedCornerShape(variant.radius)

    val baseModifier = modifier
        .then(if (variant.width != null) Modifier.width(variant.width) else Modifier)
        .height(variant.height)
        .shadow4(if (capsule) 6.dp else 4.dp, shape)
        .graphicsLayer {
            scaleX = scale; scaleY = scale
            translationY = ty.toPx()
        }
        .clip(shape)
        .background(bgBrush)
        .border(1.dp, borderColor, shape)
        .drawBehind {
            // inset highlights like the original
            if (capsule) {
                drawRect(Brush.verticalGradient(listOf(Color(0x80FFFFFF), Color.Transparent)), size = androidx.compose.ui.geometry.Size(size.width, 1.5.dp.toPx()))
            } else if (!ghost) {
                drawRect(Brush.verticalGradient(listOf(Color(0xF2FFFFFF), Color.Transparent)), size = androidx.compose.ui.geometry.Size(size.width, 1.5.dp.toPx()))
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0x4714141C))),
                    topLeft = Offset(0f, size.height - 4.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width, 4.dp.toPx())
                )
            }
        }
        .drawWithContent {
            drawContent()
            if (sweep < 1f) {
                val bandW = size.width
                val x = -bandW + sweep * (bandW * 2f)
                translate(x, 0f) {
                    drawRect(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.30f to Color.Transparent,
                                0.46f to Color(0xBFFFFFFF),
                                0.54f to Color(0x26FFFFFF),
                                0.70f to Color.Transparent
                            ),
                            startX = 0f,
                            endX = bandW
                        ),
                        size = androidx.compose.ui.geometry.Size(bandW, size.height)
                    )
                }
            }
        }
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)

    Box(baseModifier, contentAlignment = Alignment.Center) {
        if (pressed) {
            Box(Modifier.matchParentSize().background(Color(0x12000000)))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            modifier = Modifier.padding(horizontal = variant.padH)
        ) {
            content()
        }
    }
}

private fun Modifier.shadow4(elevation: Dp, shape: androidx.compose.ui.graphics.Shape): Modifier =
    this.shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color(0x4D000000),
        spotColor = Color(0x8C000000)
    )

/** Text label inside a chrome button. */
@Composable
fun ChromeLabel(
    text: String,
    variant: ChromeVariant = ChromeVariant.Normal,
    ghost: Boolean = false,
    capsule: Boolean = false,
    modifier: Modifier = Modifier
) {
    val env = LocalFsEnv.current
    val color = when {
        capsule -> env.theme.capsule.text
        ghost -> Color(0xFFE8E8F0)
        else -> Color(0xFF191922)
    }
    val shadow = when {
        capsule -> null
        ghost -> Shadow(Color(0x99000000), Offset(0f, 1f), 0f)
        else -> Shadow(Color(0xA6FFFFFF), Offset(0f, 1f), 0f)
    }
    androidx.compose.material3.Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = baseFamily(env),
            fontWeight = FontWeight.ExtraBold,
            fontSize = variant.fontSize.sp,
            letterSpacing = 0.2.sp,
            shadow = shadow
        ),
        color = color
    )
}

/** chrome-round — the 84dp metallic play/pause button of the focus screen. */
@Composable
fun ChromeRound(running: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(120), label = "cr")
    Box(
        modifier
            .size(84.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; translationY = if (pressed) 3.dp.toPx() else 0f }
            .clip(androidx.compose.foundation.shape.CircleShape)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to Color.White,
                            0.22f to Color(0xFFE6E7EC),
                            0.46f to Color(0xFFB9BAC4),
                            0.58f to Color(0xFF83858F),
                            0.74f to Color(0xFFB7B9C4),
                            1.00f to Color(0xFFEFEFF4)
                        ),
                        center = Offset(size.width * 0.32f, size.height * 0.26f),
                        radius = size.width * 0.95f
                    )
                )
                drawCircle(Color(0x99FFFFFF), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (pressed) {
            Box(Modifier.matchParentSize().background(Color(0x14000000)))
        }
        if (running) {
            FsIcon("pause", size = 30.dp, tint = Color(0xFF17171E))
        } else {
            Box(Modifier.padding(start = 4.dp)) {
                FsIcon("play", size = 30.dp, tint = Color(0xFF17171E))
            }
        }
    }
}

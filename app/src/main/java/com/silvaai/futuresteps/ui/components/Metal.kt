package com.silvaai.futuresteps.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.silvaai.futuresteps.ui.paint.PaintSpec
import com.silvaai.futuresteps.ui.paint.drawPaint
import com.silvaai.futuresteps.ui.paint.paintPalette
import com.silvaai.futuresteps.ui.theme.CardPalette
import com.silvaai.futuresteps.ui.theme.FsColors
import com.silvaai.futuresteps.ui.theme.LocalCardPalette
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import kotlinx.coroutines.delay

val FsEasing = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)

/** fadeUp entrance animation (anim-in): one-shot, finishes after ~450ms and then costs nothing. */
fun Modifier.animIn(delayMs: Int = 0): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        a.animateTo(1f, tween(450, easing = FsEasing))
    }
    this.graphicsLayer { alpha = a.value }
}

// ---------------------------------------------------------------------------
// Page background: bg1→bg2→bg3 vertical gradient + ambient radial spots + vignette.
// (4 cheap draw ops, recorded once — no per-frame work)
// ---------------------------------------------------------------------------

fun Modifier.fsAppBackground(theme: FsColors): Modifier = this.drawBehind {
    drawRect(Brush.verticalGradient(listOf(theme.bg1, theme.bg2, theme.bg3)))
    theme.blurb.forEach { spot ->
        drawRect(
            Brush.radialGradient(
                colorStops = arrayOf(0f to spot.color, spot.endFrac to Color.Transparent),
                center = Offset(size.width * spot.cx, size.height * spot.cy),
                radius = size.width * spot.radiusF
            )
        )
    }
    drawRect(
        Brush.radialGradient(
            colorStops = arrayOf(0.55f to Color.Transparent, 1f to Color(0x29000000)),
            center = Offset(size.width / 2f, 0f),
            radius = size.width * 1.1f
        )
    )
}

// ---------------------------------------------------------------------------
// Metal frame card (metal-frame / metal-inner / metal-glare)
// The card takes the size of its content.
// ---------------------------------------------------------------------------

private val NoPalette = CardPalette(Color.Unspecified, Color.Unspecified, Color.Unspecified)

@Composable
fun MetalFrame(
    modifier: Modifier = Modifier,
    paint: PaintSpec? = null,
    cornerRadius: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    val theme = LocalFsEnv.current.theme
    val outerShape = RoundedCornerShape(cornerRadius)
    val innerShape = RoundedCornerShape(cornerRadius - 1.4.dp)
    val palette = remember(paint, theme.bg1) {
        if (paint == null) null else paintPalette(paint, theme.bg1)
    }

    Box(
        modifier
            .shadow(
                elevation = 8.dp,
                shape = outerShape,
                clip = false,
                ambientColor = Color(0x66000000),
                spotColor = if (theme.isDark) Color(0x99000000) else Color(0x22000000)
            )
            .drawBehind {
                // metallic gradient frame
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colorStops = theme.frameStops.toTypedArray(),
                        start = Offset(0f, size.height * 0.1f),
                        end = Offset(size.width, size.height * 0.9f)
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                )
            }
    ) {
        Box(
            Modifier
                .padding(1.4.dp)
                .clip(innerShape)
                .background(theme.surface)
                .drawBehind {
                    if (paint != null) drawPaint(paint)
                    // glare overlay
                    drawRect(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color(0x24FFFFFF),
                                0.16f to Color.Transparent,
                                0.84f to Color.Transparent,
                                1f to Color(0x1A000000)
                            )
                        )
                    )
                }
        ) {
            CompositionLocalProvider(LocalCardPalette provides (palette ?: NoPalette)) {
                content()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Text helpers on painted vs. plain cards
// ---------------------------------------------------------------------------

@Composable
fun cardText(): Color {
    val pal = LocalCardPalette.current
    val env = LocalFsEnv.current
    return if (pal.text == Color.Unspecified) env.theme.text else pal.text
}

@Composable
fun cardDim(): Color {
    val pal = LocalCardPalette.current
    val env = LocalFsEnv.current
    return if (pal.dim == Color.Unspecified) env.theme.textDim else pal.dim
}

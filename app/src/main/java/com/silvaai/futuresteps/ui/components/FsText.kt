package com.silvaai.futuresteps.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.ui.theme.LocalCardPalette
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import com.silvaai.futuresteps.ui.theme.digitsStyle
import com.silvaai.futuresteps.ui.theme.titleShadow

/**
 * fs-text — the title typography. Follows the 5 global font engines:
 * chrome (specular sheen) / metal / contrast / bronze / tajawal.
 * Over a painted card, the auto-contrast palette wins (like --pst in CSS).
 * The sheen is a STATIC gradient (no infinite animation → zero idle CPU/GPU/battery).
 */
@Composable
fun FsText(
    text: String,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    modifier: Modifier = Modifier,
    color: Color? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified
) {
    val env = LocalFsEnv.current
    val pal = LocalCardPalette.current
    val shadow = titleShadow(env.theme.isDark)

    val base = TextStyle(
        fontFamily = baseFamily(env),
        fontWeight = fontWeight,
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing
    )

    val solid: Color? = when {
        color != null -> color
        pal.text != Color.Unspecified -> pal.text           // painted card palette overrides everything
        env.engine == "metal" -> env.theme.fsMetal
        env.engine == "contrast" -> env.theme.tc
        env.engine == "bronze" || env.engine == "chrome" -> null
        else -> env.theme.text                               // tajawal & default
    }

    if (solid != null) {
        Text(
            text = text,
            modifier = modifier,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            style = base.copy(color = solid, shadow = shadow)
        )
    } else {
        val stops = if (env.engine == "bronze") env.theme.bronzeStops else env.theme.chromeStops
        SheenText(
            text = text,
            stops = stops,
            style = base,
            modifier = modifier,
            shadow = shadow,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            fallback = env.theme.text
        )
    }
}

/** Static gradient text (brush spans the measured text width). */
@Composable
fun SheenText(
    text: String,
    stops: List<Pair<Float, Color>>,
    style: TextStyle,
    modifier: Modifier = Modifier,
    shadow: Shadow? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    fallback: Color = Color.White
) {
    var widthPx by remember(text) { mutableStateOf(0f) }
    val finalStyle = if (widthPx > 0f) {
        TextStyle(
            brush = Brush.linearGradient(
                colorStops = stops.toTypedArray(),
                start = Offset(0f, 0f),
                end = Offset(widthPx, 0f)
            ),
            fontSize = style.fontSize,
            fontWeight = style.fontWeight,
            fontStyle = style.fontStyle,
            fontFamily = style.fontFamily,
            letterSpacing = style.letterSpacing,
            lineHeight = style.lineHeight,
            shadow = shadow
        )
    } else {
        style.copy(color = fallback, shadow = shadow)
    }
    Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        style = finalStyle,
        onTextLayout = { result ->
            val w = result.size.width.coerceAtLeast(1).toFloat()
            if (w != widthPx) widthPx = w
        }
    )
}

/** Digits (Orbitron) — for counters/timers (digits class). */
@Composable
fun Digits(
    text: String,
    fontSize: TextUnit = 14.sp,
    modifier: Modifier = Modifier,
    color: Color? = null,
    fontWeight: FontWeight = FontWeight.Black
) {
    val env = LocalFsEnv.current
    val pal = LocalCardPalette.current
    val resolved = color ?: if (pal.text != Color.Unspecified) pal.text else env.theme.text
    Text(
        text = text,
        modifier = modifier,
        style = digitsStyle.copy(
            fontWeight = fontWeight,
            fontSize = fontSize,
            color = resolved
        )
    )
}

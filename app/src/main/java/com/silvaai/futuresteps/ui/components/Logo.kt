package com.silvaai.futuresteps.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.OrbitronFamily
import com.silvaai.futuresteps.ui.theme.OutfitFamily
import com.silvaai.futuresteps.ui.theme.PlayfairItalicFamily

/** The three sizes of the original LogoLockup (sm = app header, md = about card, lg = welcome / about). */
enum class LogoSize(
    val word: TextUnit,
    val ring: Dp,
    val ringText: TextUnit,
    val ringLift: Dp,
    val presents: TextUnit,
    val presentsGap: Dp
) {
    Sm(20.sp, 10.dp, 5.sp, 6.dp, 6.sp, 4.dp),
    Md(30.sp, 12.dp, 6.5.sp, 9.dp, 8.sp, 5.dp),
    Lg(48.sp, 16.dp, 8.sp, 16.dp, 11.sp, 8.dp)
}

/**
 * The Silva.AI™ master logo (logo-silva / logo-ai / tm-ring / logo-presents).
 *
 * IMPORTANT: the team logo is a brand mark — it is ALWAYS laid out left-to-right and its text is
 * never mirrored, whatever the app language is (Arabic included). Do not remove the Ltr provider.
 */
@Composable
fun SilvaLogo(size: LogoSize = LogoSize.Md, modifier: Modifier = Modifier) {
    val env = LocalFsEnv.current
    val theme = env.theme

    val silvaStops = if (theme.isDark)
        listOf(
            0f to Color(0xFFA7AEBB), 0.25f to Color(0xFFF5F7FB), 0.45f to Color(0xFF8E97A6),
            0.58f to Color.White, 0.78f to Color(0xFF9AA3B2), 1f to Color(0xFFE8ECF3)
        )
    else
        listOf(
            0f to Color(0xFF1B2430), 0.25f to Color(0xFF475569), 0.45f to Color(0xFF8896AB),
            0.58f to Color(0xFF1E293B), 0.78f to Color(0xFF64748B), 1f to Color(0xFF141D2B)
        )
    val aiStops = if (theme.isDark)
        listOf(0f to Color(0xFFF2F4F8), 0.40f to Color(0xFFB9BEC9), 0.55f to Color(0xFF7A8090), 1f to Color(0xFFDDE1E9))
    else
        listOf(0f to Color(0xFF2B3648), 0.40f to Color(0xFF5B6474), 1f to Color(0xFF1E293B))

    val silvaStyle = TextStyle(
        fontFamily = PlayfairItalicFamily,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Black,
        fontSize = size.word
    )
    val aiStyle = TextStyle(
        fontFamily = OrbitronFamily,
        fontWeight = FontWeight.Black,
        fontSize = size.word
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
            Row(verticalAlignment = Alignment.Bottom) {
                SheenText("Silva", silvaStops, silvaStyle)
                Spacer(Modifier.width(2.dp))
                SheenText(".AI", aiStops, aiStyle)
                Spacer(Modifier.width(3.dp))
                // tm-ring
                Box(
                    Modifier
                        .padding(bottom = size.ringLift)
                        .size(size.ring)
                        .clip(CircleShape)
                        .drawBehind {
                            drawCircle(Color(0xFF17171C))
                            drawCircle(
                                Brush.linearGradient(
                                    listOf(Color(0xFFF4F6FA), Color(0xFF9AA1AF), Color(0xFFE4E7EE)),
                                    start = Offset(0f, 0f), end = Offset(this.size.width, this.size.height)
                                ),
                                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "TM",
                        style = TextStyle(
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = size.ringText
                        ),
                        color = Color(0xFFC9CEDA)
                    )
                }
            }
            Spacer(Modifier.height(size.presentsGap))
            Text(
                "P\u00A0R\u00A0E\u00A0S\u00A0E\u00A0N\u00A0T\u00A0S",
                modifier = Modifier.padding(start = 8.dp),
                style = TextStyle(
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = size.presents,
                    letterSpacing = size.presents * 0.55f
                ),
                color = theme.presents
            )
        }
    }
}

package com.silvaai.futuresteps.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily

private data class DockItem(val id: String, val icon: String, val labelKey: String)

private val dockItems = listOf(
    DockItem("home", "house", "navHome"),
    DockItem("tasks", "list-checks", "navTasks"),
    DockItem("stats", "chart-column", "navStats"),
    DockItem("focus", "timer", "navFocus"),
    DockItem("tracks", "route", "navTracks"),
    DockItem("settings", "settings", "navSettings")
)

/** The floating glass dock at the bottom (dock / dock-item / dock-item.on). */
@Composable
fun FsDock(current: String, onSelect: (String) -> Unit, t: (String) -> String) {
    val env = LocalFsEnv.current
    val theme = env.theme
    val caps = theme.capsule
    Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(theme.dock)
                .border(1.dp, theme.dockBorder, RoundedCornerShape(30.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            dockItems.forEach { item ->
                val active = current == item.id
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .then(
                            if (active) Modifier.background(
                                Brush.verticalGradient(listOf(caps.top, caps.mid, caps.bottom))
                            ) else Modifier
                        )
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onSelect(item.id)
                        }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box {
                        FsIcon(
                            item.icon,
                            size = 20.dp,
                            tint = if (active) caps.text else theme.textDim
                        )
                    }
                    Text(
                        t(item.labelKey),
                        maxLines = 1,
                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp),
                        color = if (active) caps.text else theme.textDim
                    )
                }
            }
        }
    }
}

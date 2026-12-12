package com.silvaai.futuresteps.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renders one of the 60+ Lucide-style icons extracted from the original app.
 * e.g. FsIcon("house"), FsIcon("chevron-down"), FsIcon("play") ...
 * With tint = Color.Unspecified the icon keeps its drawn colour (near-black).
 */
@Composable
fun FsIcon(
    name: String,
    size: Dp = 20.dp,
    tint: Color = Color.Unspecified,
    modifier: Modifier = Modifier
) {
    val vec = fsIcon(name) ?: return
    Icon(
        imageVector = vec,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size)
    )
}

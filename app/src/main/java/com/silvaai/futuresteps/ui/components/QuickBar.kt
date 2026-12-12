package com.silvaai.futuresteps.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.screens.FlowChips
import com.silvaai.futuresteps.ui.screens.SectionLabel

// ---------------------------------------------------------------------------
// Floating quick bar — Tasks & Achievement Tracks screens (v1.5)
//
// A floating section pinned to the bottom-end corner of the screen with an
// expand / collapse toggle. Expanded it offers:
//   * "add"  — a SECOND entry point for "new task" / "new plan" (the original
//     wide button in each screen stays where it was),
//   * "sort" — opens a window with two arrangements:
//       - by classification: pick any category (personal, scientific, study,
//         work, life, other… + the custom ones found on the cards) — cards of
//         that classification come first,
//       - by time: newest descending / newest ascending / oldest descending /
//         oldest ascending (the card's createdAt).
// Sorting is display-only: it reorders the visible list, never rewrites the
// store, and "sortReset" returns to the default order.
// ---------------------------------------------------------------------------

/** Sort chosen in the quick bar. "none" = the default (store) order. */
data class SortSpec(
    val kind: String = "none",            // none | category | time
    val category: String = "cat_personal",
    val time: String = "newest_desc"      // newest_desc | newest_asc | oldest_desc | oldest_asc
)

/**
 * Applies [spec] to a card list (stable sort — cards keep their relative order
 * inside equal keys). "category" brings the cards of the chosen classification
 * to the front; the four time orders follow their literal names:
 * newest descending = newest first, newest ascending = newest last,
 * oldest descending = oldest first, oldest ascending = oldest last.
 */
fun <T> applySort(
    items: List<T>,
    spec: SortSpec,
    categoryOf: (T) -> String,
    timeOf: (T) -> Long
): List<T> = when (spec.kind) {
    "category" -> items.sortedByDescending { categoryOf(it) == spec.category }
    "time" -> when (spec.time) {
        "newest_desc" -> items.sortedByDescending(timeOf)
        "newest_asc" -> items.sortedBy(timeOf)
        "oldest_desc" -> items.sortedBy(timeOf)
        "oldest_asc" -> items.sortedByDescending(timeOf)
        else -> items
    }
    else -> items
}

/** The four time orders shown in the sort window: id → string key. */
private val TimeOrders = listOf(
    "newest_desc" to "sortNewDesc",
    "newest_asc" to "sortNewAsc",
    "oldest_desc" to "sortOldDesc",
    "oldest_asc" to "sortOldAsc"
)

/**
 * The floating section itself. The caller pins it (typically
 * `Modifier.align(Alignment.BottomEnd)`) over its own scrolling column.
 * v2.0: [onWhiteboard] adds a third action — the Whiteboard — shown exactly
 * like the other two (icon + label, same slide-up + fade animation).
 */
@Composable
fun FloatingQuickBar(
    addLabel: String,
    categories: List<String>,
    sort: SortSpec,
    onAdd: () -> Unit,
    onSort: (SortSpec) -> Unit,
    onWhiteboard: () -> Unit = {},
    whiteboardLabel: String = "",
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }

    Column(
        modifier.width(IntrinsicSize.Max),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // the three actions, sliding up + fading in above the toggle
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 }
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChromeButton(
                    onClick = onAdd,
                    variant = ChromeVariant.Small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FsIcon("plus", size = 13.dp)
                    ChromeLabel(addLabel, variant = ChromeVariant.Small)
                }
                ChromeButton(
                    onClick = { sortOpen = true },
                    variant = ChromeVariant.Small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FsIcon("list-todo", size = 13.dp)
                    ChromeLabel(t("sortMenu"), variant = ChromeVariant.Small)
                }
                if (whiteboardLabel.isNotBlank()) {
                    ChromeButton(
                        onClick = onWhiteboard,
                        variant = ChromeVariant.Small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FsIcon("whiteboard", size = 13.dp)
                        ChromeLabel(whiteboardLabel, variant = ChromeVariant.Small)
                    }
                }
            }
        }

        // expand / collapse toggle
        ChromeButton(onClick = { expanded = !expanded }, variant = ChromeVariant.Icon) {
            FsIcon(if (expanded) "x" else "chevron-up", size = 16.dp)
        }
    }

    if (sortOpen) {
        SortPopup(sort = sort, categories = categories, onSort = onSort, onDismiss = { sortOpen = false })
    }
}

// ---------------------------------------------------------------------------
// Sort window: by classification (pick one) or by time (four orders)
// ---------------------------------------------------------------------------

@Composable
private fun SortPopup(
    sort: SortSpec,
    categories: List<String>,
    onSort: (SortSpec) -> Unit,
    onDismiss: () -> Unit
) {
    // the mode being BROWSED (starts on the mode currently applied, if any)
    var mode by remember { mutableStateOf(if (sort.kind == "none") "category" else sort.kind) }

    ModalCard(onDismiss = onDismiss) {
        // header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FsText(t("sortMenu"), fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            ChromeButton(onClick = onDismiss, variant = ChromeVariant.IconSmall) {
                FsIcon("x", size = 14.dp)
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            // the two arrangements
            SegRow(height = 40.dp) {
                SegButton(mode == "category", { mode = "category" }, modifier = Modifier.weight(1f)) {
                    FsIcon("layers", size = 13.dp, tint = if (mode == "category") Color.White else cardDim())
                    SegLabel(t("sortCategory"), mode == "category", fontSize = 13)
                }
                SegButton(mode == "time", { mode = "time" }, modifier = Modifier.weight(1f)) {
                    FsIcon("hourglass", size = 13.dp, tint = if (mode == "time") Color.White else cardDim())
                    SegLabel(t("sortTime"), mode == "time", fontSize = 13)
                }
            }

            when (mode) {
                "category" -> {
                    // every classification of the app + the custom ones found on the cards
                    SectionLabel(t("category"))
                    FlowChips(
                        options = categories,
                        selected = if (sort.kind == "category") sort.category else "",
                        onSelect = {
                            onSort(SortSpec(kind = "category", category = it))
                            onDismiss()
                        }
                    )
                }
                else -> {
                    // the four time orders (chevron down = descending, up = ascending)
                    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeOrders.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { (id, key) ->
                                    val on = sort.kind == "time" && sort.time == id
                                    ChromeButton(
                                        onClick = {
                                            onSort(SortSpec(kind = "time", time = id))
                                            onDismiss()
                                        },
                                        variant = ChromeVariant.Small,
                                        capsule = on,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        FsIcon(
                                            if (id.endsWith("_desc")) "chevron-down" else "chevron-up",
                                            size = 13.dp,
                                            tint = if (on) Color.White else Color.Unspecified
                                        )
                                        ChromeLabel(t(key), variant = ChromeVariant.Small, capsule = on)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // back to the default order
            Spacer(Modifier.height(8.dp))
            ChromeButton(
                onClick = {
                    onSort(SortSpec())
                    onDismiss()
                },
                ghost = true,
                variant = ChromeVariant.Small,
                modifier = Modifier.fillMaxWidth()
            ) {
                ChromeLabel(t("sortReset"), variant = ChromeVariant.Small, ghost = true)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

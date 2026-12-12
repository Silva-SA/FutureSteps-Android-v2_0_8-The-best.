package com.silvaai.futuresteps.ui.whiteboard

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.data.Storage
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.components.rememberFolderChooser
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeLabel
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ---------------------------------------------------------------------------
// Whiteboard editor (v2.0.4) — a full-screen page rendered INSIDE the app's
// own main window. The v2.0.3 model is kept (unified gesture handler, tool
// panels, 8 resize handles), with the changes the user asked for:
//
//   * FREE INK IS DRAWN OVER EVERYTHING: with the pen / text / shape tool a
//     single tap-drag ALWAYS paints — whole items (text / photo / shape) are
//     selected by a DOUBLE tap only, so drawing over them needs no mode
//     switch (user request).
//   * freehand ink is stored NORMALISED: "move" just rewrites the origin and
//     "resize" rescales the relative points — a grabbed stroke no longer
//     jumps away under the finger (the v2.0.3 move read the ORIGIN box, so
//     the ink "disappeared" while dragging).
//   * a shape can be dragged out in ANY direction: the box is the rect
//     between the touch-down point and the finger (any sign of dx / dy).
//   * the ERASER carries a real SIZE: a panel above the bar (slider, 6..300
//     px radius) with a live ghost circle that follows the finger while
//     rubbing and grows / shrinks under the panel's size strip.
//   * an EXPORT TOAST under the top bar reports success / failure and fades
//     away on its own (3500 ms — the same lifetime as the floating eye);
//     tapping it does nothing.
//   * every bar / panel follows the app's APPEARANCE ENGINE: the theme's
//     surfaces, lines, text + accent colours and the app's font family, and
//     the system status bar is styled by the theme (not forced white).
// ---------------------------------------------------------------------------

/** The tool currently active on the board. */
internal enum class WbTool { PEN, TEXT, SHAPE, ERASER, SELECT }

/** remembers the drawing settings shared by the pen / text / shape tools. */
internal class WbStyle(
    penColor: Long = 0xFF111827,
    penWidth: Float = 6f,
    textColor: Long = 0xFF111827,
    textSize: Float = 48f,
    textBold: Boolean = false,
    textItalic: Boolean = false,
    textUnderline: Boolean = false,
    shapeKind: String = "rect",
    shapeColor: Long = 0xFF2563EB,
    shapeWidth: Float = 6f,
    shapeFill: Long = 0L,
    emoji: String = "😀"
) {
    var penColor by mutableStateOf(penColor)
    var penWidth by mutableStateOf(penWidth)
    var textColor by mutableStateOf(textColor)
    var textSize by mutableStateOf(textSize)
    var textBold by mutableStateOf(textBold)
    var textItalic by mutableStateOf(textItalic)
    var textUnderline by mutableStateOf(textUnderline)
    var shapeKind by mutableStateOf(shapeKind)
    var shapeColor by mutableStateOf(shapeColor)
    var shapeWidth by mutableStateOf(shapeWidth)
    /** fill colour of the shapes (0 = outline only) */
    var shapeFill by mutableStateOf(shapeFill)
    /** the system emoji to stamp (v2.0.4) */
    var emoji by mutableStateOf(emoji)

    /** an independent copy — the panels and the text editor work on drafts */
    fun duplicate(): WbStyle = WbStyle(
        penColor, penWidth, textColor, textSize, textBold, textItalic, textUnderline,
        shapeKind, shapeColor, shapeWidth, shapeFill, emoji
    )

    /** overwrites every value of this style with [other]'s — a "Save" */
    fun copyFrom(other: WbStyle) {
        penColor = other.penColor
        penWidth = other.penWidth
        textColor = other.textColor
        textSize = other.textSize
        textBold = other.textBold
        textItalic = other.textItalic
        textUnderline = other.textUnderline
        shapeKind = other.shapeKind
        shapeColor = other.shapeColor
        shapeWidth = other.shapeWidth
        shapeFill = other.shapeFill
        emoji = other.emoji
    }
}

/**
 * Opens/closes the editor from ANY screen. The host composable itself lives at
 * the root of FsApp (above the dock, covering the whole display), so the status
 * bar can be re-styled around it by MainActivity.
 */
object WhiteboardHost {
    var isOpen by mutableStateOf(false)
        private set

    fun open() { isOpen = true }
    fun close() { isOpen = false }
}

/** move/resize state of the item being dragged. */
internal data class DragState(
    val itemId: String,
    val mode: String,             // "move" | "resize:<handle id>"
    val start: Offset,
    val itemStart: Bounds,
    /** the item exactly AS GRABBED — every resize event recomputes from it, so
     *  a fast finger (many move events per gesture) can never compound the scale */
    val original: WbItem? = null
)

/** the public board rect the engine's hit-tests and bounds speak (WbEngine.kt). */
internal typealias Bounds = WbBounds

internal fun itemBounds(item: WbItem): Bounds = when (item) {
    // v2.0.8: the REAL measured wording box — the selection frame, the
    // handles, the hit-test and the export all wrap the text's true extents
    // now. Measurement is pure measureText (cheap), so the editor calls it
    // directly on every frame — no cache in front of it (the old cache could
    // alias two wordings onto one box and grew with every keystroke).
    is WbItem.Text -> textBounds(item)
    is WbItem.Photo -> Bounds(item.x, item.y, item.w, item.h)
    is WbItem.Shape -> Bounds(item.x, item.y, item.w, item.h)
    is WbItem.Stroke -> item.bounds()
}


/** shared tap bookkeeping of the double-tap-to-select model (v2.0.4). */
private const val DOUBLE_TAP_MS = 320L

/**
 * The full-screen editor. Rendered as the LAST child of FsApp's root Box: it
 * overlays the dock and every screen, while the system status bar is styled by
 * MainActivity to match the app's appearance engine.
 */
@Composable
fun WhiteboardScreen(
    storagePath: String,
    onAction: (Action) -> Unit
) {
    val env = LocalFsEnv.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // raw-pixel density of this display: the style sliders hold LOGICAL units
    // (so the UI text stays sane), while the board items store RAW pixels —
    // every value crosses this factor exactly once, at item creation
    val density = LocalDensity.current.density
    val caps = env.theme.capsule

    // ---- board state ----
    var items by remember { mutableStateOf(listOf<WbItem>()) }
    var undoStack by remember { mutableStateOf(listOf<List<WbItem>>()) }
    var redoStack by remember { mutableStateOf(listOf<List<WbItem>>()) }
    val style = remember { WbStyle() }
    var tool by remember { mutableStateOf(WbTool.PEN) }
    var barsVisible by remember { mutableStateOf(true) }      // auto: down = hide, lift = show
    var barsHidden by remember { mutableStateOf(false) }      // manual: the eye button
    var eyeVisible by remember { mutableStateOf(true) }       // floating eye while hidden
    var eyeTick by remember { mutableStateOf(0) }             // tap counter → restarts the fade timer
    var selectedId by remember { mutableStateOf<String?>(null) }
    var pendingStroke by remember { mutableStateOf<WbItem.Stroke?>(null) }
    var pendingShape by remember { mutableStateOf<WbItem.Shape?>(null) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }

    // ---- double-tap-to-select (v2.0.4): a whole item is grabbed ONLY when the
    // same item is tapped twice quickly; the first tap just marks the candidate.
    // TEXT keeps its own workflow: a text is grabbed by a plain tap-drag in the
    // TEXT tool (tap the selected one again to edit it) — the user asked for the
    // double tap on shapes, photos and freehand ink, so the pen can paint over them
    var lastTapItem by remember { mutableStateOf<String?>(null) }
    var lastTapAtMs by remember { mutableStateOf(0L) }
    var lastEmptyTapMs by remember { mutableStateOf(0L) }

    // eraser size (v2.0.4): real radius in BOARD px, remembered across opens
    var eraserRadius by remember { mutableStateOf(26f) }
    // ghost circle of the eraser while a finger rubs (board coordinates)
    var eraserGhost by remember { mutableStateOf<Offset?>(null) }

    // zoom / pan (like the system photo viewer). offset is in SCREEN pixels;
    // board point = (screen point - offset) / scale — the same inverse
    // transform the gestures and the renderer both use.
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    // page look (v2.0.2): the board colour + millimetre-grid or blank paper,
    // chosen from the "Page" button in the bottom bar — exports follow it too
    var boardColor by remember { mutableStateOf(0xFFFFFFFFL) }
    var boardGrid by remember { mutableStateOf(false) }

    // ---- tool panels (v2.0.3) ----
    // `panel` is the sheet attached above the bar; the tool panels edit a DRAFT
    // copy of the style and "Save" copies it back, X / a tap on the page drops
    // it. The page panel previews LIVE on the page and X restores these two:
    var panel by remember { mutableStateOf<WbPanel?>(null) }
    val styleDraft = remember { WbStyle() }
    var pageOpenColor by remember { mutableStateOf(0xFFFFFFFFL) }
    var pageOpenGrid by remember { mutableStateOf(false) }

    // ---- export toast (v2.0.4): success / failure message under the top bar,
    // fades away on its own — tapping it changes nothing ----
    var toast by remember { mutableStateOf<WbToast?>(null) }
    var toastTick by remember { mutableStateOf(0) }

    // popups
    var showExportSheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var exportResult by remember { mutableStateOf<String?>(null) }

    // live text editor (v2.0.8): ONE dotted box on the paper, the keyboard
    // typing straight into it — DYNAMIC now: the box hugs the real measured
    // wording (StaticLayout), growing and shrinking with every keystroke and
    // every line, with a balanced inner padding on both sides. The wording
    // anchors at the READING edge (right in Arabic, left in Latin) and the
    // whole box sits on the paper where it was opened — a commit NEVER moves
    // a pixel: the dotted box becomes the committed text's own bounds.
    // `liveTextId` names the text being edited; `liveBox` is the box geometry
    // (board units), recomputed from the live item's measured wording.
    var liveTextId by remember { mutableStateOf<String?>(null) }
    var liveBox by remember { mutableStateOf<WbBounds?>(null) }
    // v2.0.8: the editor's own value — text, caret AND the keyboard's composing
    // span. Hoisted here (the String overload used to keep its own caret) so
    // the caret is placed ON PURPOSE when a box opens: at the END of an
    // existing wording (the user continues from where they stopped), at 0
    // for a fresh box. The text itself always lives in `items`.
    var liveValue by remember { mutableStateOf(TextFieldValue("")) }
    // v2.0.8 (multi-line): where the field laid out its FIRST baseline and how
    // tall its text came out — reported by the field's onTextLayout. The
    // platform may give a line that ends with a line break a taller box than
    // the board's renderer uses (the metrics of a fallback font), so the field
    // is shifted to keep that first baseline on the board's and the dotted
    // frame grows to keep its pad below the last line the field shows
    var liveFirstBaseline by remember { mutableFloatStateOf(0f) }
    var liveTextHeight by remember { mutableIntStateOf(0) }
    val liveFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val softKeyboard = LocalSoftwareKeyboardController.current
    val boardRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // shape properties (v2.0.7): the panel opened from "set shape properties"
    // edits the SELECTED shape when one is parked in `shapeTargetId` (even a
    // shape placed long ago), otherwise the defaults of the next shapes.
    // `shapePropsKind` remembers the default shape kind across that detour.
    var shapeTargetId by remember { mutableStateOf<String?>(null) }
    var shapePropsKind by remember { mutableStateOf(style.shapeKind) }

    // per-tool hint chip: shows on every tool change, auto-hides after a moment
    var showHint by remember { mutableStateOf(true) }
    LaunchedEffect(tool) {
        showHint = true
        delay(5200)
        showHint = false
    }

    // floating eye: appears with the manual hide, fades after a few seconds,
    // and every tap on the page (eyeTick) brings it back
    LaunchedEffect(barsHidden, eyeTick) {
        if (barsHidden) {
            eyeVisible = true
            delay(3500)
            eyeVisible = false
        }
    }

    // export toast: 3.5 s lifetime — the same duration the floating eye uses —
    // then it is gone; toastTick restarts the timer when a new export lands
    LaunchedEffect(toast, toastTick) {
        if (toast != null) {
            delay(3500)
            toast = null
        }
    }

    // the selected item, resolved on every board change (null once deleted)
    val selectedItem = selectedId?.let { id -> items.firstOrNull { it.id == id } }

    fun pushUndo() {
        undoStack = (undoStack + listOf(items)).takeLast(40)
        redoStack = emptyList()
    }

    // ---- live text (v2.0.8): the DYNAMIC dotted box that hugs the wording ----

    /** inner breathing room of the live box, both sides, balanced (board px). */
    fun livePad(): Float = 10f * density / scale

    fun commitLiveText() {
        val id = liveTextId ?: return
        liveTextId = null
        liveBox = null
        focusManager.clearFocus()
        softKeyboard?.hide()
        // nothing stays selected once the wording lands — no stray frame
        selectedId = null
        val item = items.firstOrNull { it.id == id } as? WbItem.Text ?: return
        // v2.0.8 (multi-line): a wording whose LAST line is empty — Enter was
        // the last key — drops that invisible tail, so the box never keeps a
        // phantom line under the wording
        val wording = item.text.trimEnd('\n')
        if (wording.isBlank()) {
            // an emptied box never happened: remove it AND the undo entry
            // its creation pushed, so undo never "does nothing" once
            items = items.filter { it.id != id }
            if (undoStack.isNotEmpty() && undoStack.last().none { it.id == id }) {
                undoStack = undoStack.dropLast(1)
            }
            return
        }
        if (wording != item.text) {
            items = items.map { if (it.id == id) (it as WbItem.Text).copy(text = wording) else it }
        }
        // v2.0.8: NOTHING moves on commit. The box (and the committed text
        // inside it) already sat at its true position while typing — the old
        // code re-anchored x from a WRONG estimated width, which produced
        // the visible leftward jump the moment the field closed.
    }

    /**
     * Drops a fresh dotted text box on the paper. [at] = the tapped spot
     * (null = the button flow: the box opens CENTRED in the upper fifth of
     * the visible page, always above the open keyboard; a tap low on the
     * screen pans the VIEW up until the box sits at ~32 % of the height).
     * v2.0.8: the box starts at the comfortable one-line minimum (the pad
     * plus a few characters) and GROWS with the wording as it is typed.
     */
    fun newLiveText(at: Offset?) {
        commitLiveText()
        val sizePx = style.textSize * density
        val pad = livePad()
        val boxW = sizePx * 3f + pad * 2f          // the healthy one-line start
        val boxH = sizePx * 1.4f
        val visW = boardSize.width / scale
        val visH = boardSize.height / scale
        val visLeft = (0f - offset.x) / scale
        val visTop = (0f - offset.y) / scale
        val bx: Float
        val by: Float
        if (at != null) {
            // the reading edge sits ON the tap, clamped inside the visible page
            bx = if (boardRtl) (at.x - boxW).coerceIn(visLeft + 8f / scale, visLeft + visW - boxW - 8f / scale)
            else at.x.coerceIn(visLeft + 8f / scale, visLeft + visW - boxW - 8f / scale)
            by = at.y
            // a tap low on the screen: pan the view until the box sits at
            // ~32 % of the height — visible above the open keyboard
            val screenY = (by + boxH * 0.5f) * scale + offset.y
            val targetY = boardSize.height * 0.32f
            if (screenY > targetY) offset = Offset(offset.x, offset.y - (screenY - targetY))
        } else {
            // centred column start: the reading edge lands at the centre
            val c = visLeft + (visW - boxW) / 2f
            bx = if (boardRtl) c + boxW - boxW else c   // = c: the box grows from centre outwards
            by = visTop + visH * 0.18f + sizePx
        }
        pushUndo()
        val id = newWbId()
        items = items + WbItem.Text(
            id = id,
            // v2.0.8: x = the box's LEFT edge; on an RTL board the wording
            // anchored at the RIGHT (reading) edge grows LEFTWARDS as it is
            // typed, and the live overlay recomputes the item's real
            // measured bounds on every keystroke — so the box follows the
            // wording and the reading edge never moves
            x = bx,
            y = by,
            text = "",
            color = style.textColor,
            size = sizePx,
            bold = style.textBold,
            italic = style.textItalic,
            underline = style.textUnderline
        )
        // v2.0.7: NOT selected and NO handles while typing — the dotted box
        // is the only thing on the page; the double tap owns the selection
        selectedId = null
        liveTextId = id
        liveValue = TextFieldValue("", TextRange(0))
        liveBox = WbBounds(bx - pad, by - sizePx - pad, boxW + pad * 2f, boxH + pad * 2f)
    }

    /**
     * Opens the LIVE editor on an already placed text: the dotted box wraps
     * the wording's REAL measured bounds where it already sits — nothing
     * jumps when the cursor appears (same pad both sides, same edge).
     * v2.0.8: the caret opens at the END of the wording.
     */
    fun startLiveEdit(item: WbItem.Text) {
        commitLiveText()
        val b = itemBounds(item)
        val pad = livePad()
        selectedId = null
        liveTextId = item.id
        liveValue = TextFieldValue(item.text, TextRange(item.text.length))
        liveBox = WbBounds(b.x - pad, b.y - pad, b.w + pad * 2f, b.h + pad * 2f)
        // the box must stay visible above the open keyboard — pan up when
        // the text sits low on the screen
        val screenY = (b.y + b.h * 0.5f) * scale + offset.y
        val targetY = boardSize.height * 0.32f
        if (screenY > targetY) offset = Offset(offset.x, offset.y - (screenY - targetY))
    }

    fun undo() {
        // v2.0.7: tapping a top-bar button first finishes a live wording
        commitLiveText()
        val last = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        redoStack = (redoStack + listOf(items)).takeLast(40)
        items = last
        selectedId = null
    }

    fun redo() {
        commitLiveText()
        val next = redoStack.lastOrNull() ?: return
        redoStack = redoStack.dropLast(1)
        undoStack = (undoStack + listOf(items)).takeLast(40)
        items = next
        selectedId = null
    }

    fun applyZoom(centroid: Offset, zoom: Float, pan: Offset) {
        val newScale = (scale * zoom).coerceIn(1f, 6f)
        val eff = newScale / scale
        offset = Offset(
            centroid.x - (centroid.x - offset.x) * eff + pan.x,
            centroid.y - (centroid.y - offset.y) * eff + pan.y
        )
        scale = newScale
        if (scale <= 1.001f) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    // the ± buttons of the zoom control: step around the SCREEN centre; only
    // the VIEW transform changes — every drawn item stays exactly where it was
    fun zoomStep(factor: Float) {
        applyZoom(Offset(boardSize.width / 2f, boardSize.height / 2f), factor, Offset.Zero)
    }

    fun resetZoom() {
        scale = 1f
        offset = Offset.Zero
    }

    // ---- panels: open (copy the current values into the draft), save (copy
    // back and close), close (drop the draft / restore the page) ----
    fun openPanel(p: WbPanel) {
        if (p == WbPanel.PAGE) {
            pageOpenColor = boardColor
            pageOpenGrid = boardGrid
        } else {
            styleDraft.copyFrom(style)
        }
        // a fresh panel session never inherits an old shape target — only
        // the "set shape properties" pill sets one (v2.0.7)
        shapeTargetId = null
        panel = p
    }

    fun savePanel() {
        val p = panel ?: return
        if (p != WbPanel.PAGE) style.copyFrom(styleDraft)
        // v2.0.7: the shape panel opened from "set shape properties" also
        // restyles the SELECTED shape it was opened for — even one placed
        // long ago (one undoable step, only when something really changed)
        if (p == WbPanel.SHAPE_STYLE) {
            val targetId = shapeTargetId
            if (targetId != null) {
                val newW = styleDraft.shapeWidth * density / scale
                val sel = items.firstOrNull { it.id == targetId } as? WbItem.Shape
                if (sel != null && (sel.color != styleDraft.shapeColor ||
                        sel.fill != styleDraft.shapeFill ||
                        abs(sel.width - newW) > 0.01f)
                ) {
                    pushUndo()
                    items = items.map {
                        if (it.id == targetId && it is WbItem.Shape) (it as WbItem.Shape).copy(
                            color = styleDraft.shapeColor, width = newW, fill = styleDraft.shapeFill
                        ) else it
                    }
                }
                // the default shape kind survives the detour through the
                // selected shape's own look
                style.shapeKind = shapePropsKind
            }
            shapeTargetId = null
        }
        // v2.0.6: styling while a live text is being typed restyles THAT
        // text at once — what you see is what you keep typing in
        if (p == WbPanel.TEXT) {
            val id = liveTextId
            if (id != null) {
                items = items.map { it ->
                    if (it.id == id && it is WbItem.Text) (it as WbItem.Text).copy(
                        color = style.textColor, size = style.textSize * density,
                        bold = style.textBold, italic = style.textItalic,
                        underline = style.textUnderline
                    ) else it
                }
            }
        }
        panel = null
    }

    fun closePanel() {
        if (panel == WbPanel.PAGE) {
            boardColor = pageOpenColor
            boardGrid = pageOpenGrid
        }
        panel = null
        shapeTargetId = null
    }

    fun togglePanel(p: WbPanel) {
        if (panel == p) closePanel() else openPanel(p)
    }

    fun onToolClicked(clicked: WbTool) {
        // v2.0.7: tapping ANY tool button first FINISHES the wording — the
        // user ends the text by moving on, exactly like the outside tap
        commitLiveText()
        when (clicked) {
            // v2.0.6: tapping a tool ACTIVATES it at once — no panel slides
            // in any more; the tool's own panel moved to the "edit its
            // properties" pill beside the zoom control
            WbTool.PEN -> { tool = WbTool.PEN; closePanel() }
            // the text button drops a Word-style box directly on the paper
            // and the keyboard opens into it — typing starts right away
            WbTool.TEXT -> {
                tool = WbTool.TEXT
                closePanel()
                newLiveText(null)
                return
            }
            WbTool.SHAPE -> {
                tool = WbTool.SHAPE
                when (panel) {
                    WbPanel.SHAPES, WbPanel.SHAPE_STYLE, WbPanel.EMOJI -> closePanel()
                    else -> openPanel(WbPanel.SHAPES)
                }
            }
            // the eraser is READY at once; its size panel sits behind the
            // "edit its attributes" pill (v2.0.6)
            WbTool.ERASER -> { tool = WbTool.ERASER; closePanel() }
            WbTool.SELECT -> { tool = WbTool.SELECT; closePanel() }
        }
        selectedId = null
    }

    fun pickShape(kind: String) {
        if (kind == "emoji") {
            // the emoji entry opens its OWN picker: there is no outline / fill to
            // style — pick the glyph and stamp it on the page
            style.shapeKind = "emoji"
            styleDraft.copyFrom(style)
            panel = WbPanel.EMOJI
            return
        }
        // v2.0.7: picking the shape CLOSES the strip — the very next drag or
        // tap draws it on the page, no second stop in between. Its colours /
        // thickness / fill moved to the "set shape properties" pill beside
        // the zoom control (they apply even to a shape placed long ago)
        style.shapeKind = kind
        styleDraft.copyFrom(style)
        panel = null
    }

    // ---- real eraser (v2.0.4): whole shapes/text/photos vanish on touch,
    // freehand strokes split at the erased points; the radius is the user's
    // choice from the eraser panel. The undo snapshot is armed once per
    // gesture so one rubbing pass = one undo step ----
    fun eraseAt(p: Offset, armUndo: () -> Unit) {
        val r = eraserRadius / scale
        var changed = false
        val out = mutableListOf<WbItem>()
        for (item in items) {
            when (item) {
                is WbItem.Stroke -> {
                    val runs = splitStrokeAtEraser(item, p.x, p.y, r)
                    if (runs.size == 1 && runs[0].points.size == item.points.size) {
                        out += item                      // untouched — keep as is
                    } else {
                        changed = true
                        out += runs                      // empty list = fully erased
                    }
                }
                else -> {
                    if (eraserHitsWhole(item, p.x, p.y, r)) changed = true else out += item
                }
            }
        }
        if (changed) {
            armUndo()
            items = out
            selectedId = null
        }
    }

    // ---- storage + export (same SAF pipeline as the month table) ----
    val tree = remember(storagePath) {
        if (storagePath.startsWith("content://")) runCatching { Uri.parse(storagePath) }.getOrNull() else null
    }
    // attachments folder: notice -> permission dialogs -> system folder picker (see FolderChooser.kt)
    val chooseFolder = rememberFolderChooser { uri -> onAction(Action.Settings { copy(storagePath = uri.toString()) }) }

    // ---- gallery: the SYSTEM browser every manufacturer ships (gallery /
    // documents) — never the photo picker that bounces to the Play Store ----
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { WbExport.decodeSampled(ctx.contentResolver, uri, 2048) }
                if (bmp != null) {
                    pushUndo()
                    val maxW = (boardSize.width * 0.5f).coerceAtLeast(300f)
                    val ratio = bmp.height.toFloat() / bmp.width.toFloat()
                    val w = minOf(bmp.width.toFloat(), maxW)
                    val id = newWbId()
                    items = items + WbItem.Photo(
                        id = id, x = boardSize.width * 0.25f, y = boardSize.height * 0.25f,
                        w = w, h = w * ratio, bitmap = bmp
                    )
                    // v2.0.6: NOT selected on arrival — an inserted photo is
                    // selected by the DOUBLE tap only, and a tap anywhere
                    // outside a selection drops it right away, so the pen
                    // can paint straight over the fresh photo
                }
            }
        }
    }

    val wbFolderName = t("wbFolderName")
    // captured BEFORE the coroutines: t() is @Composable and only reads the
    // translation map — the strings cannot change while an export runs
    val exportOkPrefix = t("exportedTo")
    val exportFailedText = t("exportFailed")

    fun doExport(asPdf: Boolean) {
        val dirTree = tree ?: run {
            toast = WbToast(ok = false, text = exportFailedText)
            toastTick++
            return
        }
        if (exporting) return
        exporting = true
        exportResult = null
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val fileName = "FS-Whiteboard-$stamp." + if (asPdf) "pdf" else "png"
        // v2.0.8: the export page is computed by the ENGINE from the items'
        // own bounds — the union of EVERYTHING drawn on BOTH sides of the
        // origin (the board is pannable, so content can sit at negative
        // coordinates the old "positive only" math cut off), plus a margin
        // ring, downscaled if it would exceed the memory-safe ceiling.
        val captured = items
        val cb = WbExport.contentBounds(captured)
        // the visible page is the fallback when the board is EMPTY: a clean
        // blank page at the screen's own proportions
        val w: Int
        val h: Int
        if (cb == null) {
            w = boardSize.width.coerceAtLeast(1)
            h = boardSize.height.coerceAtLeast(1)
        } else {
            val over = maxOf(
                (cb.w + WbExport.EXPORT_MARGIN_PX * 2f) / WbExport.EXPORT_MAX_PX,
                (cb.h + WbExport.EXPORT_MARGIN_PX * 2f) / WbExport.EXPORT_MAX_PX,
                1f
            )
            w = ((cb.w + WbExport.EXPORT_MARGIN_PX * 2f) / over).toInt().coerceAtLeast(1)
            h = ((cb.h + WbExport.EXPORT_MARGIN_PX * 2f) / over).toInt().coerceAtLeast(1)
        }
        scope.launch(Dispatchers.IO) {
            val dir = Storage.ensureMonthDir(ctx, dirTree, wbFolderName)
            val written = if (dir == null) null else runCatching {
                // the ALL exporters: full content bounds on both sides of the
                // origin, the margin ring, the same downscale — nothing cut
                val bytes = if (asPdf) WbExport.toPdfAll(captured, bg = boardColor, grid = boardGrid)
                else WbExport.toPngAll(captured, bg = boardColor, grid = boardGrid)
                Storage.writeBytes(ctx, dir, fileName, if (asPdf) "application/pdf" else "image/png", bytes)
            }.getOrNull()
            exporting = false
            exportResult = written?.name ?: ""
            // the v2.0.4 toast: success names the file, failure says why — it
            // fades away on its own, no tap involved
            toast = if (written != null) WbToast(ok = true, text = "$exportOkPrefix ${written.name}")
            else WbToast(ok = false, text = exportFailedText)
            toastTick++
        }
    }

    // back button: closes an open panel first, then behaves like the X —
    // silent when the page is empty, confirm-first when there is work
    BackHandler(enabled = true) {
        when {
            panel != null -> closePanel()
            items.isEmpty() -> WhiteboardHost.close()
            else -> { commitLiveText(); showExitConfirm = true }
        }
    }
    // v2.0.6: while a live text is being typed the back button first
    // finishes it — the wording is committed and the keyboard closes
    BackHandler(enabled = liveTextId != null) { commitLiveText() }

    Box(
        Modifier
            .fillMaxSize()
            // the paper colour the user picked in the Page sheet (v2.0.2)
            .background(Color(boardColor))
    ) {
        // The canvas carries NO graphicsLayer: pointer positions arrive in raw
        // screen pixels, and the zoom/pan transform is applied by hand to BOTH
        // the drawing (nativeCanvas translate/scale) and the hit-test math, so
        // touch behaviour and pixels always agree.
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { boardSize = it }
                .pointerInput(tool, style.penColor, style.penWidth, style.shapeKind, style.shapeColor, style.shapeWidth, style.shapeFill, density) {
                    // captured once per gesture session (viewConfiguration lives
                    // on PointerInputScope, not inside the per-gesture scope)
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // v2.0.6: a touch on the page first FINISHES a live text —
                        // the wording is committed and the keyboard closes; the touch
                        // itself is swallowed, so dismissing the keyboard can never
                        // stamp, paint or grab anything by accident
                        if (liveTextId != null) {
                            commitLiveText()
                            if (panel != null) closePanel()
                            return@awaitEachGesture
                        }
                        // while a panel is open, a touch on the page only CLOSES
                        // it — it never paints a dot, places a text or grabs an item
                        if (panel != null) {
                            closePanel()
                            return@awaitEachGesture
                        }
                        barsVisible = false
                        var multi = false
                        var moved = false
                        val start = down.position
                        var stroke: WbItem.Stroke? = null
                        var shape: WbItem.Shape? = null
                        var drag: DragState? = null
                        var dragUndoArmed = false
                        var eraseUndoArmed = false
                        // true when the finger went down on a text that was ALREADY
                        // selected: if this turns out to be a tap (no movement),
                        // that tap re-opens the text editor
                        var tappedSelectedText = false
                        // v2.0.7: the finger went down as the SECOND tap on a text
                        // (the double tap) — a clean end opens the live editor on
                        // it: the cursor lands in the wording, keyboard open
                        var doubleTapText = false
                        // v2.0.5: the pen went down on an UNSELECTED whole item — the
                        // gesture is UNDECIDED: a drag becomes ink over the item, a
                        // clean tap selects the item (and marks the double-tap candidate)
                        var penOverItem = false
                        // v2.0.4: a whole item under the finger at DOWN — grabbed
                        // immediately when the DOUBLE-tap window is open (the same
                        // item was just tapped), otherwise left alone so the pen
                        // can paint right over it
                        var grabbedOnDown: WbItem? = null
                        fun armDragUndo() {
                            if (!dragUndoArmed) {
                                pushUndo()
                                dragUndoArmed = true
                            }
                        }
                        fun armEraseUndo() {
                            if (!eraseUndoArmed) {
                                pushUndo()
                                eraseUndoArmed = true
                            }
                        }

                        fun toBoard(p: Offset) = Offset((p.x - offset.x) / scale, (p.y - offset.y) / scale)

                        // grabs an item: selects it and prepares the drag —
                        // "resize:<handle>" when the finger sits on one of the EIGHT
                        // handles of the selection, "move" otherwise
                        fun beginDrag(hit: WbItem, at: Offset) {
                            val b = itemBounds(hit)
                            val wasSelected = hit.id == selectedId
                            val handle = if (wasSelected) hitResizeHandle(b, at, scale, slop) else null
                            val mode = if (handle != null) "resize:$handle" else "move"
                            drag = DragState(itemId = hit.id, mode = mode, start = at, itemStart = b, original = hit)
                            tappedSelectedText = wasSelected && mode == "move" && hit is WbItem.Text
                            selectedId = hit.id
                        }

                        // ---- tool start ----
                        val startBoard = toBoard(start)
                        // a resize handle of the current selection has priority over
                        // anything drawn underneath it
                        val current = selectedId?.let { id -> items.firstOrNull { it.id == id } }
                        val onHandle = current != null &&
                            hitResizeHandle(itemBounds(current), startBoard, scale, slop) != null
                        if (tool == WbTool.ERASER) {
                            eraseAt(startBoard) { armEraseUndo() }
                            eraserGhost = startBoard
                        } else if (current != null && onHandle) {
                            beginDrag(current, startBoard)
                            // v2.0.8: the TEXT tool touching a frame handle of the
                            // selected WORDING is a tap on the wording — a clean end
                            // opens the editor, exactly like a tap on its middle.
                            // The second tap of a double tap often lands near the
                            // wording's edge (a short word is mostly edge): it used
                            // to end as "nothing grabbed" and drop a NEW empty box
                            // there instead of reopening the wording. A drag on the
                            // handle still resizes
                            if (tool == WbTool.TEXT && current is WbItem.Text) tappedSelectedText = true
                        } else {
                            when (tool) {
                                WbTool.PEN, WbTool.TEXT, WbTool.SHAPE -> {
                                    // v2.0.5 gesture model:
                                    //  · ALREADY-SELECTED item under the finger → grabbed by a
                                    //    SINGLE tap-drag (move it in any direction at once)
                                    //  · other shapes / photos / ink → the touch stays
                                    //    UNDECIDED: a DRAG paints right over the item (the
                                    //    pen annotates on top of it), a clean TAP just marks
                                    //    the double-tap candidate; the double tap grabs it
                                    //  · a text keeps its single-tap workflow in the TEXT tool
                                    //    (tap the selected one again to edit the wording)
                                    val under = hitWholeItem(items, startBoard.x, startBoard.y)
                                    val now = System.currentTimeMillis()
                                    val isDouble = under != null && under.id == lastTapItem &&
                                        now - lastTapAtMs < DOUBLE_TAP_MS
                                    val textSingle = tool == WbTool.TEXT && under is WbItem.Text
                                    val selectedSingle = under != null && under.id == selectedId
                                    if (under is WbItem.Text && isDouble) {
                                        // v2.0.7: the DOUBLE tap on a TEXT opens the live
                                        // editor right away — two taps and the cursor sits in
                                        // the wording with the keyboard open, like every
                                        // notes app. No grab: a clean end opens the editor
                                        doubleTapText = true
                                        lastTapItem = under.id
                                        lastTapAtMs = now
                                    } else if (under != null && (isDouble || textSingle || selectedSingle)) {
                                        grabbedOnDown = under
                                        beginDrag(under, startBoard)
                                        lastTapItem = under.id
                                        lastTapAtMs = now
                                    } else if (under != null && tool == WbTool.PEN) {
                                        // PEN over an UNSELECTED item: undecided — a drag
                                        // becomes ink (armed below), a clean tap marks the
                                        // double-tap candidate at gesture end
                                        lastTapItem = under.id
                                        lastTapAtMs = now
                                        penOverItem = true
                                        // the ink is armed but NOT shown yet: only when the
                                        // finger actually moves does it become a stroke
                                        stroke = WbItem.Stroke(
                                            id = newWbId(), points = listOf(startBoard.x to startBoard.y),
                                            color = style.penColor, width = style.penWidth * density / scale
                                        )
                                    } else {
                                        if (under != null) {
                                            // TEXT / SHAPE tool on an unselected item: mark the
                                            // double-tap candidate and paint NOTHING this touch
                                            lastTapItem = under.id
                                            lastTapAtMs = now
                                            return@awaitEachGesture
                                        }
                                        lastTapItem = null
                                        when (tool) {
                                            WbTool.PEN -> {
                                                stroke = WbItem.Stroke(
                                                    id = newWbId(), points = listOf(startBoard.x to startBoard.y),
                                                    color = style.penColor, width = style.penWidth * density / scale
                                                )
                                                pendingStroke = stroke
                                            }
                                            WbTool.SHAPE -> {
                                                if (style.shapeKind == "emoji") {
                                                    // an emoji is STAMPED by the drag box height
                                                    shape = WbItem.Shape(
                                                        id = newWbId(), kind = "emoji",
                                                        x = startBoard.x, y = startBoard.y, w = 1f, h = 1f,
                                                        color = 0L, width = 0f, fill = 0L, emoji = style.emoji
                                                    )
                                                    pendingShape = shape
                                                } else {
                                                    shape = WbItem.Shape(
                                                        id = newWbId(), kind = style.shapeKind,
                                                        x = startBoard.x, y = startBoard.y, w = 1f, h = 1f,
                                                        color = style.shapeColor, width = style.shapeWidth * density / scale,
                                                        fill = style.shapeFill
                                                    )
                                                    pendingShape = shape
                                                }
                                            }
                                            else -> {}
                                        }
                                    }
                                }
                                WbTool.SELECT -> {
                                    val hit = hitTest(items, startBoard.x, startBoard.y)
                                    if (hit != null) beginDrag(hit, startBoard) else selectedId = null
                                }
                                else -> {}
                            }
                        }

                        // ---- move loop ----
                        var prevCentroid: Offset? = null
                        var prevSpread = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                // ---- two fingers: pinch zoom + pan ----
                                multi = true
                                if (stroke != null || shape != null) {
                                    stroke = null; shape = null
                                    pendingStroke = null; pendingShape = null
                                }
                                drag = null
                                val pts = pressed.map { it.position }
                                val c = Offset(
                                    pts.map { it.x }.average().toFloat(),
                                    pts.map { it.y }.average().toFloat()
                                )
                                val spread = if (pts.size >= 2) {
                                    val dx = pts[1].x - pts[0].x; val dy = pts[1].y - pts[0].y
                                    sqrt(dx * dx + dy * dy)
                                } else 0f
                                val pc = prevCentroid
                                if (pc != null && prevSpread > 0f && spread > 0f) {
                                    applyZoom(c, (spread / prevSpread).coerceIn(0.4f, 2.5f), c - pc)
                                }
                                prevCentroid = c
                                if (pts.size >= 2) prevSpread = spread
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else {
                                // ---- one finger: the active tool ----
                                val change = pressed[0]
                                val pos = change.position
                                if ((pos - start).getDistance() > slop) moved = true
                                val p = toBoard(pos)
                                // v2.0.5: the pen over an unselected item turns into
                                // INK the moment the finger really moves — the armed
                                // stroke becomes visible and follows the finger
                                if (penOverItem && moved && stroke != null) penOverItem = false
                                val s = stroke
                                if (s != null && (!penOverItem || moved)) {
                                    val ns = s.copy(points = s.points + (p.x to p.y))
                                    stroke = ns
                                    pendingStroke = ns
                                }
                                val sh = shape
                                if (sh != null) {
                                    // v2.0.4: the box is the RECT between the
                                    // touch-down point and the finger — ANY
                                    // direction: left, right, up or down. An emoji
                                    // stamps a square of the max side.
                                    if (sh.kind == "emoji") {
                                        val side = maxOf(abs(p.x - sh.x), abs(p.y - sh.y)).coerceAtLeast(24f)
                                        val nsh = sh.copy(
                                            x = if (p.x < sh.x) sh.x - side else sh.x,
                                            y = if (p.y < sh.y) sh.y - side else sh.y,
                                            w = side, h = side
                                        )
                                        shape = nsh
                                        pendingShape = nsh
                                    } else {
                                        val nsh = sh.copy(
                                            x = minOf(sh.x, p.x),
                                            y = minOf(sh.y, p.y),
                                            w = abs(p.x - sh.x).coerceAtLeast(4f),
                                            h = abs(p.y - sh.y).coerceAtLeast(4f)
                                        )
                                        shape = nsh
                                        pendingShape = nsh
                                    }
                                }
                                val d = drag
                                if (d != null) {
                                    // one undo step for the whole drag, armed on
                                    // the first real movement only
                                    if (moved) armDragUndo()
                                    items = items.map { item ->
                                        if (item.id != d.itemId) item else moveItem(item, d, p)
                                    }
                                }
                                if (tool == WbTool.ERASER) {
                                    eraserGhost = p
                                    eraseAt(p) { armEraseUndo() }
                                }
                                if (stroke != null || shape != null || drag != null || tool == WbTool.ERASER) {
                                    change.consume()
                                }
                            }
                        }

                        // ---- gesture end ----
                        if (!multi) {
                            if (barsHidden && !moved) {
                                // tap while the bars are manually hidden: it belongs to the
                                // floating eye ONLY — restore it, never paint a dot / place text
                                eyeTick++
                                stroke = null
                                shape = null
                            } else {
                                // v2.0.4: freehand ink is committed NORMALISED — the
                                // bounds' top-left becomes the origin, so later moves
                                // and resizes never jump away from the finger
                                stroke?.let {
                                    val b = it.bounds()
                                    val abs = it.absPoints()
                                    pushUndo()
                                    items = items + it.copy(
                                        ox = b.x, oy = b.y,
                                        points = abs.map { (x, y) -> (x - b.x) to (y - b.y) },
                                        normalize = true
                                    )
                                    showHint = false
                                }
                                shape?.let {
                                    if (it.w > 8f && it.h > 8f) {
                                        pushUndo()
                                        items = items + it
                                        showHint = false
                                    }
                                }
                                if (!moved) {
                                    // ---- tap ----
                                    // v2.0.6: a CLEAN TAP of the pen on an unselected item
                                    // drops the armed ink — it was only the double-tap
                                    // candidate mark. Selection stays with the DOUBLE tap
                                    // and the text flows; a tap on an item never selects
                                    if (penOverItem && stroke != null) {
                                        stroke = null
                                        pendingStroke = null
                                    }
                                    if (selectedId != null && drag == null) {
                                        // a tap OUTSIDE the selection — empty paper, ink
                                        // or another item — cancels the selection at once
                                        val hitAny = hitTest(items, startBoard.x, startBoard.y)
                                        if (hitAny?.id != selectedId) selectedId = null
                                    }
                                    when (tool) {
                                        // v2.0.8: "drag == null" — a clean tap that
                                        // only grabbed a selection handle is never
                                        // a tap on empty paper
                                        WbTool.TEXT -> if (stroke == null && grabbedOnDown == null && shape == null && drag == null) {
                                            // v2.0.6: a tap on empty paper drops the live
                                            // text box right THERE — the keyboard opens
                                            // into it, exactly like the text button
                                            newLiveText(startBoard)
                                        }
                                        WbTool.SHAPE -> if (shape != null && shape!!.w <= 8f && grabbedOnDown == null) {
                                            // a tap without a drag: stamp the shape at a default size
                                            val sh = shape!!
                                            val side = 140f * density / scale
                                            pushUndo()
                                            val placed = if (sh.kind == "emoji") sh.copy(
                                                x = startBoard.x, y = startBoard.y, w = side, h = side
                                            ) else sh.copy(
                                                x = startBoard.x, y = startBoard.y, w = side * 1.5f, h = side
                                            )
                                            items = items + placed
                                            // v2.0.6: the stamp is NOT selected — the
                                            // double tap owns the selection now
                                            showHint = false
                                            shape = null
                                            pendingShape = null
                                        }
                                        WbTool.SELECT -> if (drag == null) {
                                            // double tap on empty paper resets the zoom to 100 %
                                            val now = System.currentTimeMillis()
                                            if (now - lastEmptyTapMs < DOUBLE_TAP_MS) resetZoom()
                                            lastEmptyTapMs = now
                                        }
                                        else -> {}
                                    }
                                    // a tap (no drag) on a text that was already selected
                                    // opens the LIVE editor on it — the wording stays
                                    // editable right on the paper (v2.0.6)
                                    val d = drag
                                    if (tappedSelectedText && d != null) {
                                        (items.firstOrNull { it.id == d.itemId } as? WbItem.Text)
                                            ?.let { startLiveEdit(it) }
                                    }
                                    // v2.0.7: the DOUBLE tap on a text — the cursor lands
                                    // in the wording, the keyboard opens: two taps and
                                    // the text is being edited
                                    if (doubleTapText) {
                                        (items.firstOrNull { it.id == lastTapItem } as? WbItem.Text)
                                            ?.let { startLiveEdit(it) }
                                    }
                                }
                            }
                        }
                        pendingStroke = null
                        pendingShape = null
                        eraserGhost = null
                        barsVisible = true
                    }
                }
        ) {
            // ONE renderer for the screen and both exporters, wrapped in the
            // hand-applied zoom/pan transform
            val native = drawContext.canvas.nativeCanvas
            native.save()
            native.translate(offset.x, offset.y)
            native.scale(scale, scale)
            // millimetre-grid paper (zooms with the page, like real paper) —
            // the same shared renderer the PNG/PDF exports use
            if (boardGrid) {
                drawGridLines(
                    native,
                    (0f - offset.x) / scale, (0f - offset.y) / scale,
                    (size.width - offset.x) / scale, (size.height - offset.y) / scale,
                    boardColor
                )
            }
            // v2.0.6: the live text is drawn by its OWN overlay field — the
            // canvas skips it so the wording never shows twice
            WbRender.draw(
                native,
                items.filter { it.id != liveTextId } + listOfNotNull(pendingStroke, pendingShape)
            )
            native.restore()

            // eraser ghost (v2.0.4): the exact circle the eraser cuts with —
            // its radius on SCREEN is the radius in board px × the zoom, so
            // it always shows the real size of what will be rubbed away
            eraserGhost?.let { g ->
                val r = eraserRadius * scale
                drawCircle(
                    color = Color(0xFFEF4444).copy(alpha = 0.30f),
                    radius = r,
                    center = Offset(offset.x + g.x * scale, offset.y + g.y * scale)
                )
                drawCircle(
                    color = Color(0xFFEF4444).copy(alpha = 0.85f),
                    radius = r,
                    center = Offset(offset.x + g.x * scale, offset.y + g.y * scale),
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // selection outline (screen-only decoration, hand-transformed).
            // v2.0.7: the LIVE text wears its dotted box only — never a solid
            // selection frame with handles while the keyboard is typing
            selectedItem?.let { sel ->
                if (sel.id != liveTextId) {
                    drawSelection(itemBounds(sel), scale, offset, env.theme.accent)
                }
            }
        }

        // ---- live text editor (v2.0.8): the DYNAMIC dotted box on the
        // paper. The box hugs the wording's REAL measured bounds — it grows
        // and shrinks with every keystroke and line, padding balanced on both
        // sides. The item's [x] IS the wording's left edge on both RTL and
        // LTR boards (the renderer always draws from x), so the box grows
        // RIGHTWARDS from the insertion spot on every board and every
        // language: what the user typed never re-anchors, never jumps. A tap
        // outside — or on any button — commits the wording IN PLACE; the box
        // is exactly where the committed text's bounds are ----
        val liveItem = items.firstOrNull { it.id == liveTextId } as? WbItem.Text
        // v2.0.8 (multi-line): the board draws every line one Roboto line
        // height apart from the first baseline; the platform's text layout
        // may put that first baseline lower (a line that ends with a line
        // break can take a fallback font's taller box). The field is shifted
        // UP by the difference so its first baseline sits on the board's —
        // what the user types never jumps on commit, and the first line does
        // not drop the moment Enter adds a second one. Whole pixels only: the
        // field keeps rendering text on the pixel grid. It is 0 for a single
        // line (the two ascents then round to the same value), so the tested
        // single-line geometry is untouched
        val liveBaselineFix = if (liveItem == null || liveTextHeight == 0) 0
        else -(liveFirstBaseline + WbRender.textPaintOf(liveItem).fontMetrics.ascent).roundToInt()
        // v2.0.8: the box geometry follows the live wording's own measured
        // bounds (plus the pad) on EVERY keystroke — computed here in the
        // composition so the dotted frame and the field resize together. The
        // measurement uses the SAME StaticLayout the renderer paints with,
        // so the frame, the field and the committed pixels always agree.
        val liveRect: WbBounds? = liveItem?.let { li ->
            val b = itemBounds(li)
            // the pad is SCREEN-sized (10 dp at every zoom): the same pad
            // livePad() wraps the box with, so opening the editor on an
            // existing wording never resizes the box a notch
            val pad = 10f * density / scale
            // the field's first baseline is shifted by whole pixels onto the
            // board's (see liveBaselineFix below); the frame follows the text
            // as the field shows it whenever that is lower than the board's box
            val extra = (liveTextHeight + liveBaselineFix - b.h).coerceAtLeast(0f)
            WbBounds(
                b.x - pad, b.y - pad,
                b.w + pad * 2f, b.h + pad * 2f + extra
            )
        } ?: liveBox
        if (liveItem != null && liveRect != null) {
                                val left = offset.x + liveRect.x * scale
                                val top = offset.y + liveRect.y * scale
                                val w = liveRect.w * scale
                                val h = liveRect.h * scale
                                val dens = LocalDensity.current
                                // v2.0.7 FIX: a full-size LTR frame carries the overlay — the
                                // ROOT Box resolves its children's start slot in the app's RTL,
                                // which used to park the box on the RIGHT edge and then push it
                                // off the screen by the offset (the "drifting box" bug). The full-
                                // size wrapper fills the root regardless of direction, and inside
                                // it the LTR context pins absoluteOffset to the physical top-left.
                                // The FIELD inside keeps the board's own direction, so Arabic
                                // typing, cursor and scrolling stay native
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Box(Modifier.fillMaxSize()) {
                                        Box(
                                            Modifier
                                                .absoluteOffset { IntOffset(left.roundToInt(), top.roundToInt()) }
                                                .size(with(dens) { w.toDp() }, with(dens) { h.toDp() })
                                                .drawBehind {
                                                    // the Word-style DOTTED frame — the ONLY frame of the
                                                    // live box, drawn right on its edges
                                                    drawRoundRect(
                                                        color = env.theme.accent,
                                                        topLeft = Offset.Zero,
                                                        size = size,
                                                        cornerRadius = CornerRadius(7f, 7f),
                                                        style = Stroke(
                                                            width = 1.6.dp.toPx(),
                                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f))
                                                        )
                                                    )
                                                }
                                        ) {
                                            CompositionLocalProvider(
                                                LocalLayoutDirection provides if (boardRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                            ) {
                                                BasicTextField(
                                                    value = liveValue.copy(text = liveItem.text),
                                                    onValueChange = { v ->
                                                        liveValue = v.boardLineBreaks()
                                                        val txt = liveValue.text
                                                        items = items.map {
                                                            if (it.id == liveItem.id) (it as WbItem.Text).copy(text = txt) else it
                                                        }
                                                    },
                                                    onTextLayout = { laid ->
                                                        liveFirstBaseline = laid.firstBaseline
                                                        liveTextHeight = laid.size.height
                                                    },
                                                    modifier = Modifier
                                                        // the first baseline on the board's own (v2.0.8)
                                                        .graphicsLayer { translationY = liveBaselineFix.toFloat() }
                                                        .fillMaxSize()
                                // the field's inner padding = the box's own
                                // screen pad (10 dp on every side): the
                                // glyphs start EXACTLY at the wording's
                                // measured top-left — the committed text
                                // paints on the very spot the field showed
                                .padding(10.dp)
                                .focusRequester(liveFocus)
                                .testTag("wbLiveText")
                                // v2.0.8 (multi-line): the wording is never
                                // soft-wrapped at the box's edge and a line
                                // break at the very end is never clipped —
                                // see wordingRoom() below
                                .wordingRoom(with(dens) { 6.dp.roundToPx() }),
                            textStyle = TextStyle(
                                // v2.0.8: the SAME system face the board paints
                                // with (WbRender.textPaintOf = Typeface.DEFAULT).
                                // The field used to type in the app's own
                                // font — taller and wider than the board's:
                                // the typed lines overflowed their box and the
                                // wording changed its look the moment it was
                                // committed. Now what is typed is what lands
                                fontFamily = FontFamily.Default,
                                fontWeight = if (liveItem.bold) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (liveItem.italic) FontStyle.Italic else FontStyle.Normal,
                                textDecoration = if (liveItem.underline) TextDecoration.Underline else null,
                                // divided by the system fontScale: the field
                                // then renders at the same PIXEL size the
                                // canvas paints, on every device font setting
                                fontSize = with(dens) { (liveItem.size * scale / dens.fontScale).toSp() },
                                // v2.0.8: LEFT (physical start) inside the LTR
                                // positioning frame: the glyphs sit against
                                // the SAME left edge the renderer draws x
                                // from, so the wording and its box never
                                // re-anchor on any board or language; inside
                                // the field's own RTL the Arabic run itself
                                // still flows natively right-to-left
                                textAlign = TextAlign.Left,
                                color = Color(liveItem.color)
                            ),
                            // v2.0.8: MULTI-LINE. `singleLine` used to turn the
                            // keyboard's Enter into a dead "Done" key and to
                            // scroll a long wording sideways. Now the keyboard
                            // offers Enter and the caret drops to a new line —
                            // for a fresh box and for a reopened wording alike
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                            singleLine = false,
                            cursorBrush = SolidColor(env.theme.accent),
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxSize()) {
                                    if (liveItem.text.isEmpty()) {
                                        // TopStart follows the READING edge inside
                                        // the field's own direction (right in Arabic)
                                        Text(
                                            t("wbTypeHere"),
                                            style = TextStyle(
                                                fontFamily = baseFamily(env),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = with(dens) { (liveItem.size * scale * 0.55f).toSp() }
                                            ),
                                            color = env.theme.textDim,
                                            modifier = Modifier.align(Alignment.TopStart)
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                    }
                }
                }
            }
            // the keyboard opens by itself: the field grabs the focus the
            // moment the box appears
            LaunchedEffect(liveItem.id) { liveFocus.requestFocus() }
        }

        // ---- top bar (v2.0.4): the app's OWN chrome — the appearance
        // engine's surface gradient, line colour, text colours and font
        // family — so the bar reads as part of the app, above the paper. The
        // background starts at the very top of the screen (under the system
        // clock, which MainActivity styles by the same theme) ----
        AnimatedVisibility(
            visible = barsVisible && !barsHidden,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(env.theme.dock, env.theme.surface))
                    )
                    .statusBarsPadding()
                    .border(1.dp, env.theme.line)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // close — silent when empty, confirm-first when the page has work
                ChromeButton(onClick = {
                    if (items.isEmpty()) WhiteboardHost.close() else { commitLiveText(); showExitConfirm = true }
                }, variant = ChromeVariant.IconSmall) {
                    FsIcon("x", size = 14.dp, tint = env.theme.text)
                }
                // eye: hide the bars at will (they come back with the floating eye)
                ChromeButton(onClick = { barsHidden = true; eyeTick++ }, variant = ChromeVariant.IconSmall) {
                    FsIcon("eye-off", size = 14.dp, tint = env.theme.text)
                }
                // undo
                ChromeButton(onClick = { undo() }, variant = ChromeVariant.IconSmall, enabled = undoStack.isNotEmpty()) {
                    FsIcon("rotate-ccw", size = 14.dp, tint = if (undoStack.isEmpty()) env.theme.textDim else env.theme.text)
                }
                // redo
                ChromeButton(onClick = { redo() }, variant = ChromeVariant.IconSmall, enabled = redoStack.isNotEmpty()) {
                    FsIcon("rotate-cw", size = 14.dp, tint = if (redoStack.isEmpty()) env.theme.textDim else env.theme.text)
                }
                Spacer(Modifier.weight(1f))
                // reset to a blank page — behind a confirmation warning
                ChromeButton(onClick = { commitLiveText(); showResetConfirm = true }, variant = ChromeVariant.IconSmall) {
                    FsIcon("trash", size = 14.dp, tint = env.theme.text)
                }
                Spacer(Modifier.weight(1f))
                // export — the app's accent capsule, exactly like its other CTAs
                ChromeButton(
                    onClick = { commitLiveText(); showExportSheet = true },
                    variant = ChromeVariant.Small,
                    capsule = true
                ) {
                    FsIcon("file-down", size = 14.dp, tint = caps.text)
                    ChromeLabel(t("wbExport"), variant = ChromeVariant.Small, capsule = true)
                }
            }
        }

        // ---- export toast (v2.0.4): right UNDER the top bar, above the page
        // and below every other chrome. It fades in, lives 3.5 s (the same
        // lifetime as the floating eye), then fades away on its own — the tap
        // does not interact with it in any way ----
        AnimatedVisibility(
            visible = toast != null && barsVisible && !barsHidden,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 2 },
            exit = fadeOut(tween(400)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 52.dp)
        ) {
            toast?.let { msg ->
                Row(
                    Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                        .background(
                            if (msg.ok) env.theme.accent.copy(alpha = 0.94f)
                            else Color(0xFFDC2626).copy(alpha = 0.94f)
                        )
                        .border(1.dp, Color(0x66FFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    FsIcon(
                        if (msg.ok) "check" else "x",
                        size = 13.dp,
                        tint = Color.White
                    )
                    Text(
                        msg.text,
                        style = TextStyle(
                            fontFamily = baseFamily(env),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        // ---- floating eye (manual hide mode): fades after a few seconds,
        // any tap on the page brings it back ----
        AnimatedVisibility(
            visible = barsHidden && eyeVisible,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(400)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 8.dp, end = 12.dp)
        ) {
            ChromeButton(onClick = { barsHidden = false }, variant = ChromeVariant.IconSmall) {
                FsIcon("eye", size = 14.dp, tint = Color(0xFF191922))
            }
        }

        // ---- floating row above the bottom bar (v2.0.3): the tool's
        // "properties" pills, next to the zoom control (− / percentage / +).
        // The percentage chip RESETS the view to the default 100 % — a pure
        // view change, nothing drawn ever moves or is lost. v2.0.7: the row
        // vanishes THE INSTANT a panel opens (no fading exit that could
        // linger under the panel on slow devices — the shapes strip used to
        // sit right on top of this row) and it comes back when the sheet
        // closes. It sits above the navigation bar on every device ----
        if (barsVisible && !barsHidden && panel == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 92.dp)
            ) {
                // v2.0.6: "edit its properties" — the tool's own panel now lives
                // HERE, beside the zoom control; tapping the tool itself stays
                // a pure tool switch (pen / text / eraser)
                AnimatedVisibility(visible = tool == WbTool.PEN || tool == WbTool.TEXT || tool == WbTool.ERASER) {
                    ChromeButton(
                        onClick = {
                            openPanel(
                                when (tool) {
                                    WbTool.PEN -> WbPanel.PEN
                                    WbTool.TEXT -> WbPanel.TEXT
                                    else -> WbPanel.ERASER
                                }
                            )
                        },
                        variant = ChromeVariant.Small,
                        modifier = Modifier.testTag("wbPropsPill")
                    ) {
                        FsIcon("settings", size = 13.dp)
                        ChromeLabel(
                            t(if (tool == WbTool.ERASER) "wbEditPropsF" else "wbEditProps"),
                            variant = ChromeVariant.Small
                        )
                    }
                }
                // v2.0.7: "set shape properties" — styles the SELECTED shape
                // (even one placed long ago) or, with nothing selected, the
                // defaults of the next shapes to draw
                AnimatedVisibility(visible = tool == WbTool.SHAPE) {
                    ChromeButton(
                        onClick = {
                            val sel = selectedItem as? WbItem.Shape
                            if (sel != null && sel.kind != "emoji") {
                                shapeTargetId = sel.id
                                shapePropsKind = style.shapeKind
                                styleDraft.shapeKind = sel.kind
                                styleDraft.shapeColor = sel.color
                                styleDraft.shapeWidth = sel.width * scale / density
                                styleDraft.shapeFill = sel.fill
                            } else {
                                shapeTargetId = null
                                styleDraft.copyFrom(style)
                            }
                            panel = WbPanel.SHAPE_STYLE
                        },
                        variant = ChromeVariant.Small,
                        modifier = Modifier.testTag("wbShapePropsPill")
                    ) {
                        FsIcon("settings", size = 13.dp)
                        ChromeLabel(t("wbShapeProps"), variant = ChromeVariant.Small)
                    }
                }
                Row(
                    Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                        .background(env.theme.dock)
                        .border(1.dp, env.theme.line)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChromeButton(
                        onClick = { zoomStep(1f / 1.25f) },
                        variant = ChromeVariant.IconSmall,
                        enabled = scale > 1.01f
                    ) {
                        FsIcon("zoom-out", size = 14.dp, tint = if (scale > 1.01f) env.theme.text else env.theme.textDim)
                    }
                    Text(
                        "${(scale * 100).roundToInt()}%",
                        style = TextStyle(
                            fontFamily = baseFamily(env),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = if (scale > 1.01f) env.theme.accent else env.theme.textDim
                        )
                    )
                    // tap the percentage → back to the default size (drawings safe)
                    Box(
                        Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { resetZoom() }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        FsIcon("target", size = 13.dp, tint = if (scale > 1.01f) env.theme.accent else env.theme.textDim)
                    }
                    ChromeButton(onClick = { zoomStep(1.25f) }, variant = ChromeVariant.IconSmall) {
                        FsIcon("zoom-in", size = 14.dp, tint = env.theme.text)
                    }
                }
            }
        }

        // ---- bottom chrome: the tool panel (slides in above the tools) + the
        // tool bar, as ONE sheet. The panel cross-fades + expands when another
        // one replaces it and shrinks into the bar when it closes ----
        AnimatedVisibility(
            visible = barsVisible && !barsHidden,
            enter = slideInVertically(tween(200)) { it } + fadeIn(tween(150)),
            exit = slideOutVertically(tween(150)) { it } + fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(Modifier.fillMaxWidth()) {
                AnimatedContent(
                    targetState = panel,
                    transitionSpec = {
                        (fadeIn(tween(140)) + expandVertically(tween(220))) togetherWith
                            (fadeOut(tween(120)) + shrinkVertically(tween(220)))
                    },
                    label = "wbPanel",
                    modifier = Modifier.fillMaxWidth()
                ) { p ->
                    when (p) {
                        WbPanel.PEN -> WbPenPanel(
                            style = styleDraft, paper = boardColor,
                            onSave = { savePanel() }, onClose = { closePanel() }
                        )
                        WbPanel.TEXT -> WbTextPanel(
                            style = styleDraft, paper = boardColor,
                            onSave = { savePanel() }, onClose = { closePanel() }
                        )
                        WbPanel.SHAPES -> WbShapeStrip(
                            selected = styleDraft.shapeKind,
                            onPick = { pickShape(it) },
                            onClose = { closePanel() }
                        )
                        WbPanel.SHAPE_STYLE -> WbShapePanel(
                            style = styleDraft, paper = boardColor,
                            onBack = { panel = WbPanel.SHAPES },
                            onSave = { savePanel() }, onClose = { closePanel() }
                        )
                        WbPanel.EMOJI -> WbEmojiPanel(
                            picked = style.emoji,
                            // v2.0.6: "use it" leaves the SHAPES on the picked
                            // emoji — the very next tap on the page stamps it
                            // (and NOT selected: the double tap owns the
                            // selection, so the pen can paint right over it)
                            onPick = {
                                style.shapeKind = "emoji"
                                style.emoji = it
                                panel = null
                                tool = WbTool.SHAPE
                            },
                            onClose = { closePanel() }
                        )
                        WbPanel.ERASER -> WbEraserPanel(
                            radius = eraserRadius,
                            onRadius = { eraserRadius = it },
                            onClose = { closePanel() }
                        )
                        WbPanel.PAGE -> WbPagePanel(
                            color = boardColor, grid = boardGrid,
                            onColor = { boardColor = it }, onGrid = { boardGrid = it },
                            onSave = { savePanel() }, onClose = { closePanel() }
                        )
                        null -> {}
                    }
                }
                WbBottomBar(
                    tool = tool,
                    style = style,
                    hasSelection = selectedId != null,
                    boardColor = boardColor,
                    panelOpen = panel != null,
                    hint = when (tool) {
                        WbTool.PEN -> t("wbHintPen")
                        WbTool.TEXT -> t("wbHintText")
                        WbTool.SHAPE -> t("wbHintShape")
                        WbTool.ERASER -> t("wbHintEraser")
                        WbTool.SELECT -> t("wbHintSelect")
                    },
                    hintVisible = showHint,
                    onTool = { onToolClicked(it) },
                    onOpenPage = { togglePanel(WbPanel.PAGE) },
                    // v2.0.6: the emoji button arrives with an emoji ALREADY picked
                    // inside the shapes (the last used one) — "use it" then stamps
                    // it on the very next tap, no detour through the shape strip
                    onOpenEmoji = {
                        style.shapeKind = "emoji"
                        styleDraft.copyFrom(style)
                        openPanel(WbPanel.EMOJI)
                    },
                    onPickImage = { galleryPicker.launch("image/*") },
                    onDeleteSelected = {
                        val id = selectedId
                        if (id != null) {
                            pushUndo()
                            items = items.filter { it.id != id }
                            selectedId = null
                        }
                    }
                )
            }
        }
    }

    // ---- popups (each its own window, above the board) ----
    if (showExportSheet) {
        WbExportSheet(
            tree = tree,
            exporting = exporting,
            result = exportResult,
            folderName = wbFolderName,
            onPickFolder = { chooseFolder() },
            onExport = { asPdf ->
                showExportSheet = false
                doExport(asPdf)
            },
            onDismiss = { showExportSheet = false }
        )
    }
    if (showResetConfirm) {
        WbResetConfirm(
            onConfirm = {
                pushUndo()
                items = emptyList()
                selectedId = null
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false }
        )
    }
    if (showExitConfirm) {
        WbExitConfirm(
            onClose = {
                showExitConfirm = false
                WhiteboardHost.close()
            },
            onDismiss = { showExitConfirm = false }
        )
    }
    // (v2.0.6: the old text-editor DIALOG is gone — the text tool now types
    // straight into the Word-style live box on the paper, and its look is
    // edited through the "edit its properties" panel)
}

/** the export toast model (v2.0.4). */
internal data class WbToast(val ok: Boolean, val text: String)

/**
 * Applies a drag to an item. "move" shifts it by the finger delta; "resize:<handle>"
 * pulls one of the EIGHT handles (nw / n / ne / e / se / s / sw / w): the corners
 * resize both axes, the edge midpoints resize one axis, and the OPPOSITE side
 * always stays anchored — like a professional drawing editor. Photos keep their
 * aspect ratio from the corners and stretch from the edges, texts scale their
 * FONT from the corners and STRETCH their glyphs from the edge midpoints
 * (the font size never changes there — v2.0.8), shapes follow each axis,
 * freehand ink scales around the anchor.
 */
internal fun moveItem(item: WbItem, d: DragState, p: Offset): WbItem {
    val dx = p.x - d.start.x
    val dy = p.y - d.start.y
    if (!d.mode.startsWith("resize:")) return when (item) {
        is WbItem.Text -> {
            // v2.0.8: the baseline sits a measured distance below bounds.y
            // (top → baseline = −fm.ascent ≈ 0.925 × size on the default font)
            // — recompute the SAME offset for the moved item so the drag
            // moves the text by exactly the finger delta, no size-sized jump
            val base = textBaselineBelowTop(item)
            item.copy(x = d.itemStart.x + dx, y = d.itemStart.y + dy + base)
        }
        is WbItem.Photo -> item.copy(x = d.itemStart.x + dx, y = d.itemStart.y + dy)
        is WbItem.Shape -> item.copy(x = d.itemStart.x + dx, y = d.itemStart.y + dy)
        // v2.0.4: normalised ink moves by the ORIGIN alone — the points stay
        // relative, so the ink follows the finger exactly and can never jump
        is WbItem.Stroke -> item.movedTo(d.itemStart.x + dx, d.itemStart.y + dy)
    }
    val b = d.itemStart
    val (sx, sy) = handleAxes(d.mode.substringAfter("resize:"))
    // the anchor is the side OPPOSITE the handle — it never moves
    val axf = (1f - sx) / 2f
    val ayf = (1f - sy) / 2f
    val ax = b.x + axf * b.w
    val ay = b.y + ayf * b.h
    // every event recomputes the result from the item AS GRABBED: the deltas are
    // absolute (measured from d.start against d.itemStart), never compounding
    val orig = d.original ?: item
    return when (item) {
        is WbItem.Text -> {
            val o = orig as? WbItem.Text ?: item
            // the wording's UNSTRETCHED box: every middle-handle stretch is a
            // ratio of it, while the anchors hold the STRETCHED box's edges (b)
            val flat = textBounds(o.copy(sx = 1f, sy = 1f))
            when {
                // CORNERS keep the font-scale behaviour (fix round 2): the size
                // follows the height RATIO (b.h against o.size), so a grab with
                // a zero delta changes nothing, and any sx / sy stretch rides
                // along untouched — textWidth / textBounds already carry it
                sx != 0f && sy != 0f -> {
                    val size2 = (o.size * (b.h + (sx * dx + sy * dy) / 2f) / b.h.coerceAtLeast(1f)).coerceAtLeast(14f)
                    val f = size2 / o.size
                    // the baseline offset scales with the font — measured, not
                    // a guessed 1.4 × size: the anchored side truly stays put
                    val base2 = textBaselineBelowTop(o) * f
                    item.copy(
                        x = ax - axf * textWidth(o) * f,
                        y = ay - ayf * (b.h * f) + base2,
                        size = size2
                    )
                }
                // EAST / WEST middles (v2.0.8): stretch the glyphs
                // horizontally — the font size never changes and the
                // opposite edge stays anchored
                sx != 0f -> {
                    val sx2 = if (flat.w > 1f) ((b.w + sx * dx) / flat.w).coerceAtLeast(0.2f) else o.sx
                    item.copy(sx = sx2, x = ax - axf * flat.w * sx2)
                }
                // NORTH / SOUTH middles (v2.0.8): stretch the glyphs
                // vertically around the line-0 baseline — the opposite
                // edge stays anchored
                else -> {
                    val sy2 = if (flat.h > 1f) ((b.h + sy * dy) / flat.h).coerceAtLeast(0.15f) else o.sy
                    val topOff = flat.y - o.y
                    item.copy(
                        sy = sy2,
                        y = if (sy > 0f) b.y - topOff * sy2
                        else (b.y + b.h) - (topOff + flat.h) * sy2
                    )
                }
            }
        }
        is WbItem.Photo -> when {
            // corners keep the aspect ratio; the edges stretch one axis
            sx != 0f && sy != 0f -> {
                val f = maxOf((b.w + sx * dx) / b.w, 40f / b.w, 40f / b.h)
                val w2 = b.w * f
                val h2 = b.h * f
                item.copy(x = ax - axf * w2, y = ay - ayf * h2, w = w2, h = h2)
            }
            sx != 0f -> {
                val w2 = (b.w + sx * dx).coerceAtLeast(40f)
                item.copy(x = ax - axf * w2, w = w2)
            }
            else -> {
                val h2 = (b.h + sy * dy).coerceAtLeast(40f)
                item.copy(y = ay - ayf * h2, h = h2)
            }
        }
        is WbItem.Shape -> when {
            sx != 0f && sy != 0f -> {
                // an emoji stays a SQUARE: one uniform scale from every handle
                if (item.kind == "emoji") {
                    val f = maxOf((b.w + sx * dx) / b.w, (b.h + sy * dy) / b.h).coerceAtLeast(24f / maxOf(b.w, b.h))
                    val w2 = maxOf(b.w, b.h) * f
                    item.copy(
                        x = ax - axf * w2,
                        y = ay - ayf * w2,
                        w = w2, h = w2
                    )
                } else {
                    val w2 = (b.w + sx * dx).coerceAtLeast(24f)
                    val h2 = (b.h + sy * dy).coerceAtLeast(24f)
                    item.copy(x = ax - axf * w2, y = ay - ayf * h2, w = w2, h = h2)
                }
            }
            sx != 0f -> {
                val w2 = (b.w + sx * dx).coerceAtLeast(24f)
                item.copy(x = ax - axf * w2, w = w2)
            }
            else -> {
                val h2 = (b.h + sy * dy).coerceAtLeast(24f)
                item.copy(y = ay - ayf * h2, h = h2)
            }
        }
        is WbItem.Stroke -> {
            // one uniform scale — ink must not distort — around the anchor point,
            // rescaled from the ORIGINAL ink on every event; zero-width ink (a
            // vertical line) falls back to its height
            val raw = when {
                b.w > 0f && sx != 0f -> (b.w + sx * dx) / b.w
                b.h > 0f -> (b.h + sy * dy) / b.h
                else -> 0f
            }
            if (raw <= 0f) item
            else {
                val f = raw.coerceAtLeast(0.08f)
                val base = (d.original as? WbItem.Stroke) ?: item
                item.scaledFrom(base, f, ax, ay)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// on-screen selection decoration (Compose drawing; the coordinates are
// hand-transformed from board space into screen space to match the canvas).
// The EIGHT handles are drawn exactly where hitResizeHandle() listens (WbEngine).
// ---------------------------------------------------------------------------

private fun DrawScope.drawSelection(b: Bounds, scale: Float, offset: Offset, accent: Color) {
    val left = offset.x + b.x * scale
    val top = offset.y + b.y * scale
    val w = b.w * scale
    val h = b.h * scale
    drawRoundRect(
        color = accent.copy(alpha = 0.9f),
        topLeft = Offset(left - SEL_GAP_PX, top - SEL_GAP_PX),
        size = Size(w + SEL_GAP_PX * 2f, h + SEL_GAP_PX * 2f),
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 2.dp.toPx())
    )
    // the eight resize handles: four corners (diagonal) + four edge midpoints
    // (single-axis) — white halo + accent disc, on the item box itself
    for (hd in WB_HANDLES) {
        val c = Offset(left + hd.fx * w, top + hd.fy * h)
        drawCircle(Color.White, radius = SEL_HANDLE_DRAW_PX + 2f, center = c)
        drawCircle(accent, radius = SEL_HANDLE_DRAW_PX, center = c)
    }
}

// ---------------------------------------------------------------------------
// v2.0.8: the multi-line live editor's two guards
// ---------------------------------------------------------------------------

/**
 * The field reports its parent's size — the wording's own box — but lays its
 * text out [room] pixels wider than that box and as tall as the text needs.
 * A long wording therefore stays on ONE line exactly as the board's renderer
 * draws it (lines break at '\n' only), instead of soft-wrapping at the box's
 * edge the moment the two measures differ by a pixel; the caret after the
 * last glyph stays inside too, and a wording that ends in a line break is
 * never clipped. Nothing visible can land in the extra strip — the dotted
 * frame is drawn by the parent box, not the field.
 */
private fun Modifier.wordingRoom(room: Int): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        Constraints(
            minWidth = constraints.maxWidth + room,
            maxWidth = constraints.maxWidth + room,
            minHeight = constraints.maxHeight,
            maxHeight = Constraints.Infinity
        )
    )
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
}

/**
 * The board's renderer breaks a line at '\n' only. A keyboard may hand in
 * "\r\n" or a bare '\r' for the same Enter press: fold them into '\n' and
 * keep the caret and the keyboard's composing span on the same characters.
 */
internal fun TextFieldValue.boardLineBreaks(): TextFieldValue {
    if ('\r' !in text) return this
    val wording = text.replace("\r\n", "\n").replace('\r', '\n')
    // every '\r' in front of an offset removes exactly one character before it
    fun moved(offset: Int): Int {
        val before = text.substring(0, offset.coerceIn(0, text.length))
        return (offset - before.count { it == '\r' }).coerceIn(0, wording.length)
    }
    return copy(
        text = wording,
        selection = TextRange(moved(selection.start), moved(selection.end)),
        composition = composition?.let { TextRange(moved(it.min), moved(it.max)) }
    )
}

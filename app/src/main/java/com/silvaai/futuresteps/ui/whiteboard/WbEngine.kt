package com.silvaai.futuresteps.ui.whiteboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import androidx.compose.ui.geometry.Offset
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Whiteboard engine (v2.0) — the data model + renderer + exporters of the
 * "Whiteboard" full-screen drawing editor.
 *
 * The board is a LIST of immutable items; every edit (stroke point, move,
 * resize, delete) produces a new list, and the undo stack just keeps the old
 * lists (bounded, so RAM stays flat). Rendering is pure Canvas, both on
 * screen (Compose Canvas) and on export (Bitmap / PDF), so what the user
 * draws is exactly what gets exported.
 *
 * Everything runs 100% offline — images are embedded from the device only,
 * exports are written through SAF into the user's chosen folder.
 *
 * v2.0.3: shapes carry an optional FILL colour, the selection handle has a
 * shared screen-size geometry, and tapping a text / photo / shape selects it
 * directly (`hitWholeItem`).
 */

// ---------------------------------------------------------------------------
// Model
// ---------------------------------------------------------------------------

/**
 * One element on the whiteboard. Freehand ink lives in [Stroke]; whole items
 * ([Text], [Photo], [Shape]) are the objects a DOUBLE tap selects (v2.0.4) and
 * the eraser removes whole.
 */
sealed class WbItem {
    abstract val id: String

    /**
     * A freehand stroke: raw points, colour and width (the pen / the eraser).
     * v2.0.4: the points are stored in a NORMALISED box — [ox],[oy] is the
     * top-left of the ink's bounds and every point is relative to it, so a
     * "move" just changes [ox],[oy] (cheap + exact) and a "resize" rescales the
     * relative points around a corner. `normalize = false` (the default, and
     * the value used by every legacy test) keeps the points ABSOLUTE for
     * compatibility with the JVM test suite.
     */
    data class Stroke(
        override val id: String,
        val points: List<Pair<Float, Float>>,
        val color: Long,
        val width: Float,
        val eraser: Boolean = false,
        val ox: Float = 0f,
        val oy: Float = 0f,
        val normalize: Boolean = false
    ) : WbItem() {

        /** (absolute x, absolute y) of every recorded point. */
        fun absPoints(): List<Pair<Float, Float>> =
            if (!normalize) points else points.map { (it.first + ox) to (it.second + oy) }

        /** this ink moved so its bounds' top-left lands at (x, y) (absolute). */
        fun movedTo(x: Float, y: Float): WbItem.Stroke =
            if (normalize) copy(ox = x, oy = y)
            else {
                val b = bounds()
                val dx = x - b.x
                val dy = y - b.y
                copy(points = points.map { (it.first + dx) to (it.second + dy) })
            }

        /**
         * this ink rescaled by [f] around the anchor (ax, ay) of the ORIGINAL
         * box. The anchor refers to the ORIGINAL's bounds (its nib width
         * included) — the new bounds' offset comes out of the same box, so the
         * anchored edge lands exactly where it started (no nib-width drift).
         */
        fun scaledFrom(base: WbItem.Stroke, f: Float, ax: Float, ay: Float): WbItem.Stroke =
            if (!normalize) copy(
                points = base.points.map { (ax + (it.first - ax) * f) to (ay + (it.second - ay) * f) },
                width = (base.width * f).coerceAtLeast(1f)
            )
            else {
                val b = base.bounds()
                copy(
                    ox = ax + (b.x - ax) * f,
                    oy = ay + (b.y - ay) * f,
                    width = (base.width * f).coerceAtLeast(1f),
                    // the relative points are rescaled TOO — the ink really
                    // grows, not just its origin box
                    points = base.points.map { it.first * f to it.second * f }
                )
            }

        /** tight bounds of the ink (top-left + size), including the nib width. */
        fun bounds(): WbBounds {
            val pts = absPoints()
            if (pts.isEmpty()) return WbBounds(ox, oy, 0f, 0f)
            val minX = pts.minOf { it.first } - width
            val minY = pts.minOf { it.second } - width
            return WbBounds(
                minX, minY,
                pts.maxOf { it.first } - minX + width,
                pts.maxOf { it.second } - minY + width
            )
        }
    }

    /** A text box (drag to move, edit the string any time). */
    data class Text(
        override val id: String,
        var x: Float,
        var y: Float,
        val text: String,
        val color: Long,
        val size: Float,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        // v2.0.8: the glyph stretch of the EDGE-MIDDLE handles — 1 keeps the
        // font's own shape. sx stretches around the LEFT edge (x), sy around
        // the BASELINE of line 0 (y), so a stretch never moves the anchor
        // side. The corner handles still scale [size]; these ride along.
        val sx: Float = 1f,
        val sy: Float = 1f
    ) : WbItem()

    /** A photo picked from the device gallery, drawn at [x],[y] sized [w]×[h]. */
    data class Photo(
        override val id: String,
        var x: Float,
        var y: Float,
        var w: Float,
        var h: Float,
        /** decoded once, kept as long as the item lives */
        val bitmap: Bitmap
    ) : WbItem()

    /**
     * A shape (rectangle, circle, arrow, house, laptop, chip …) with an outline
     * colour + stroke width and — since v2.0.3 — an optional fill colour
     * ([fill] = 0 means outline only, the default). `kind = "emoji"` carries a
     * system emoji glyph in [emoji] drawn at the font size h (v2.0.4).
     */
    data class Shape(
        override val id: String,
        val kind: String,
        var x: Float,
        var y: Float,
        var w: Float,
        var h: Float,
        val color: Long,
        val width: Float,
        val fill: Long = 0L,
        val emoji: String = ""
    ) : WbItem()
}

/**
 * v2.0.8 (fix round 2): text measurement is PURE measureText — per SOURCE
 * line, with the renderer's own paint. No StaticLayout in the measuring path
 * and no cache. The previous round built the bounds from a StaticLayout with
 * a cache in front of it; both proved harmful: the cache's Int key could
 * alias two different wordings onto one box and grew with every keystroke,
 * and the layout's height math extended the box a whole phantom line below
 * the glyphs (inflating every export page the wording took part in).
 * measureText is the same native shaping the renderer draws with, and it is
 * microseconds even for long wordings — the live editor can re-measure on
 * every keystroke / drag frame without a cache.
 */
fun textWidth(t: WbItem.Text): Float = textBounds(t).w

/**
 * The measured bounds of a text item: the box that wraps the REAL painted
 * glyphs. [x],[y] is the LEFT edge / BASELINE the renderer draws from
 * (WbRender.drawText): the top rises the first line's ASCENT above the
 * baseline and the bottom lands on the LAST line's descent — exactly the
 * painted extent, no phantom line below it. Rendering and measuring share
 * ONE paint definition (WbRender.textPaintOf), so the frame, the hit-test
 * and the painted glyphs always agree.
 */
fun textBounds(t: WbItem.Text): WbBounds {
    // v2.0.8: sx / sy — the edge-middle handles' glyph stretch — widen /
    // heighten the box around the SAME anchors the renderer scales around
    // (the LEFT edge x and the line-0 BASELINE y), so the frame, the
    // hit-test and the export always agree with the painted glyphs
    if (t.text.isEmpty()) return WbBounds(t.x, t.y - t.size * t.sy, t.size * 3f * t.sx, t.size * 1.4f * t.sy)
    return try {
        val paint = WbRender.textPaintOf(t)
        var w = 0f
        var lines = 0
        for (line in t.text.split('\n')) {
            lines++
            w = maxOf(w, paint.measureText(line))
        }
        // sandbox guards: a headless JVM (no native graphics) reports ZERO
        // font metrics — fall back to the platform-independent line shape
        // anchored at the baseline, instead of emitting a degenerate box
        val fm = paint.fontMetrics
        val hasMetrics = fm.ascent < 0f && fm.descent > fm.ascent
        val top: Float
        val bottom: Float
        if (hasMetrics) {
            // baseline of line 0 sits at t.y; line n's baseline at
            // t.y + n·lineH; the box ends at the last line's descent —
            // exactly the painted extent, no phantom line below it;
            // sy stretches every distance from the line-0 baseline
            top = t.y + fm.ascent * t.sy
            bottom = t.y + ((lines - 1) * (fm.descent - fm.ascent) + fm.descent) * t.sy
        } else {
            top = t.y
            bottom = t.y + lines * t.size * 1.4f * t.sy
        }
        WbBounds(
            t.x, top,
            (if (w > 0f) w else t.text.length * t.size * 0.6f) * t.sx,
            (bottom - top).coerceAtLeast(t.size * 0.6f)
        )
    } catch (e: Exception) {
        // headless JVM sandbox without native graphics: keep the pipeline
        // alive with the platform-independent estimate
        WbBounds(t.x, t.y - t.size * t.sy, t.text.length * t.size * 0.6f * t.sx, t.size * 1.4f * t.sy)
    }
}

/**
 * The measured distance from a text's bounds TOP down to its BASELINE (the
 * [x],[y] the renderer actually draws from): −fm.ascent of the real font.
 * The drag / resize geometry converts between box-top and baseline with
 * THIS, so moving never jumps by a guessed size-sized offset.
 */
fun textBaselineBelowTop(t: WbItem.Text): Float = try {
    // v2.0.8: the sy stretch moves the box's top away from the baseline by
    // the same factor the renderer scales with
    -WbRender.textPaintOf(t).fontMetrics.ascent * t.sy
} catch (e: Exception) {
    t.size * 0.925f * t.sy
}

/** A public float rect on the board (the bounds of an item, top-left + size). */
data class WbBounds(val x: Float, val y: Float, val w: Float, val h: Float)

/** The shape catalogue of the "insert shape" sheet, in display order. */
data class WbShapeKind(val id: String, val labelKey: String, val category: String)

val WbShapeKinds = listOf(
    WbShapeKind("rect", "shRect", "basic"),
    WbShapeKind("circle", "shCircle", "basic"),
    WbShapeKind("triangle", "shTriangle", "basic"),
    WbShapeKind("line", "shLine", "basic"),
    WbShapeKind("arrow", "shArrow", "basic"),
    WbShapeKind("parallelogram", "shParallelogram", "basic"),
    WbShapeKind("car", "shCar", "life"),
    WbShapeKind("carReal", "shCarReal", "life"),
    WbShapeKind("person", "shPerson", "life"),
    WbShapeKind("house", "shHouse", "life"),
    WbShapeKind("mountain", "shMountain", "life"),
    WbShapeKind("waves", "shWaves", "life"),
    WbShapeKind("laptop", "shLaptop", "tech"),
    WbShapeKind("bulb", "shBulb", "tech"),
    WbShapeKind("chip", "shChip", "tech"),
    WbShapeKind("code", "shCode", "tech"),
    WbShapeKind("braces", "shBraces", "tech"),
    WbShapeKind("terminal", "shTerminal", "tech"),
    WbShapeKind("ai", "shAi", "tech"),
    WbShapeKind("neural", "shNeural", "tech"),
    WbShapeKind("wifi", "shWifi", "tech"),
    WbShapeKind("cloud", "shCloud", "tech"),
    WbShapeKind("network", "shNetwork", "tech")
)

fun newWbId(): String = UUID.randomUUID().toString().take(12)

// ---------------------------------------------------------------------------
// Hit testing / geometry
// ---------------------------------------------------------------------------

private const val HIT_SLOP = 28f

private fun hitRect(x: Float, y: Float, w: Float, h: Float, px: Float, py: Float): Boolean =
    px >= x - HIT_SLOP && px <= x + w + HIT_SLOP && py >= y - HIT_SLOP && py <= y + h + HIT_SLOP

/**
 * True when the point lies on / inside the item. Freehand ink answers along
 * its whole length (v2.0.3: the distance to every SEGMENT, not only to the
 * recorded points — a long straight line can be grabbed in its middle).
 */
private fun itemContains(it: WbItem, px: Float, py: Float): Boolean = when (it) {
    is WbItem.Stroke -> strokeContains(it, px, py)
    is WbItem.Text -> textHit(it, px, py)
    is WbItem.Photo -> hitRect(it.x, it.y, it.w, it.h, px, py)
    is WbItem.Shape -> hitRect(it.x, it.y, it.w, it.h, px, py)
}

/** The text hit-test — the real measured wording box, plus the touch slop. */
private fun textHit(t: WbItem.Text, px: Float, py: Float): Boolean {
    val b = textBounds(t)
    return hitRect(b.x, b.y, b.w, b.h, px, py)
}

internal fun strokeContains(s: WbItem.Stroke, px: Float, py: Float): Boolean {
    val reach = s.width / 2f + HIT_SLOP
    val reach2 = reach * reach
    var prevX = 0f
    var prevY = 0f
    var hasPrev = false
    for ((ax, ay) in s.absPoints()) {
        if (!hasPrev) {
            // a single recorded point (a tap = a dot) is tested on its own
            val dx0 = ax - px
            val dy0 = ay - py
            if (dx0 * dx0 + dy0 * dy0 <= reach2) return true
        } else {
            val dx = ax - prevX
            val dy = ay - prevY
            val len2 = dx * dx + dy * dy
            val t = if (len2 <= 0f) 0f else (((px - prevX) * dx + (py - prevY) * dy) / len2).coerceIn(0f, 1f)
            val ex = px - (prevX + dx * t)
            val ey = py - (prevY + dy * t)
            if (ex * ex + ey * ey <= reach2) return true
        }
        prevX = ax
        prevY = ay
        hasPrev = true
    }
    return false
}

/** The topmost item whose area contains (px, py), or null. */
fun hitTest(items: List<WbItem>, px: Float, py: Float): WbItem? {
    for (i in items.indices.reversed()) {
        if (itemContains(items[i], px, py)) return items[i]
    }
    return null
}

/**
 * The topmost TEXT / PHOTO / SHAPE under the point — the objects a tap can
 * select directly (v2.0.3). Freehand ink never blocks it: a line laid over a
 * text must not stop the user from grabbing that text.
 */
fun hitWholeItem(items: List<WbItem>, px: Float, py: Float): WbItem? {
    for (i in items.indices.reversed()) {
        val it = items[i]
        if (it !is WbItem.Stroke && itemContains(it, px, py)) return it
    }
    return null
}

// ---------------------------------------------------------------------------
// Selection decoration geometry (v2.0.3) — shared by the on-screen outline and
// the hit test, so the handles react exactly where they are drawn and keep
// their SCREEN size at every zoom level. v2.0.3: EIGHT handles like a
// professional editor — the four corners resize both axes, the four edge
// midpoints resize one axis, and the OPPOSITE side always stays anchored.
// ---------------------------------------------------------------------------

/** gap between the item box and the outline, in screen pixels. */
const val SEL_GAP_PX = 8f

/** touch radius of a resize handle, in screen pixels. */
const val SEL_HANDLE_PX = 13f

/** radius of a drawn handle disc, in screen pixels (smaller than the touch target). */
const val SEL_HANDLE_DRAW_PX = 7f

/** One resize handle: id + position as fractions of the selection box. */
internal data class WbHandle(val id: String, val fx: Float, val fy: Float)

/** The eight handles in fixed physical order (north-west first, clockwise). */
internal val WB_HANDLES: List<WbHandle> = listOf(
    WbHandle("nw", 0f, 0f), WbHandle("n", 0.5f, 0f), WbHandle("ne", 1f, 0f),
    WbHandle("e", 1f, 0.5f), WbHandle("se", 1f, 1f), WbHandle("s", 0.5f, 1f),
    WbHandle("sw", 0f, 1f), WbHandle("w", 0f, 0.5f)
)

/**
 * Where the handle [id] sits on the box [b], in BOARD coordinates. The handles
 * sit ON the item box (not outside it), so what the finger grabs is what it sees.
 */
internal fun resizeHandleCenter(b: Bounds, id: String): Offset {
    val h = WB_HANDLES.first { it.id == id }
    return Offset(b.x + h.fx * b.w, b.y + h.fy * b.h)
}

/** The nearest handle within the touch radius of the board point [p], or null. */
internal fun hitResizeHandle(b: Bounds, p: Offset, scale: Float, touchSlopPx: Float): String? {
    var best: String? = null
    var bestD = Float.MAX_VALUE
    val r = (SEL_HANDLE_PX + touchSlopPx) / scale
    // the box's own centre is NEVER a handle: the middle of a selection is
    // the MOVE zone, however large the platform's touch slop is — a drag
    // started at the centre must move the item, never resize it. A handle
    // only wins when it is the CLOSEST anchor of {the 8 handles, the centre}.
    val cdx = p.x - (b.x + b.w / 2f)
    val cdy = p.y - (b.y + b.h / 2f)
    val centerD2 = cdx * cdx + cdy * cdy
    for (h in WB_HANDLES) {
        val c = resizeHandleCenter(b, h.id)
        val dx = p.x - c.x
        val dy = p.y - c.y
        val d2 = dx * dx + dy * dy
        if (d2 <= r * r && d2 <= bestD && d2 < centerD2) {
            bestD = d2
            best = h.id
        }
    }
    return best
}

/**
 * (sx, sy) of a handle: which side it pulls (−1 = west/north edge, +1 = east/south
 * edge, 0 = the axis does not move). The anchor fraction of the OPPOSITE side is
 * (1 − s) / 2, so an east handle anchors x = 0 (the west edge stays put).
 */
internal fun handleAxes(id: String): Pair<Float, Float> = when (id) {
    "nw" -> -1f to -1f
    "n" -> 0f to -1f
    "ne" -> 1f to -1f
    "e" -> 1f to 0f
    "se" -> 1f to 1f
    "s" -> 0f to 1f
    "sw" -> -1f to 1f
    else -> -1f to 0f     // "w"
}

/**
 * The text [item] rewritten with new wording and the editor's current look —
 * its position never moves (v2.0.3: tapping an existing text edits it in place).
 */
fun applyTextLook(
    item: WbItem.Text,
    text: String,
    color: Long,
    sizePx: Float,
    bold: Boolean,
    italic: Boolean,
    underline: Boolean
): WbItem.Text = item.copy(
    text = text, color = color, size = sizePx, bold = bold, italic = italic, underline = underline
)

// ---------------------------------------------------------------------------
// Eraser geometry (v2.0.2) — pure functions, unit-tested on the JVM.
// The eraser is a REAL object eraser now: freehand strokes are cut at the
// points it crosses, while shapes / text / photos are removed WHOLE as soon
// as any of their edges is touched (user request).
// ---------------------------------------------------------------------------

/**
 * Splits a freehand stroke at the eraser point: every point inside radius [r]
 * of (x, y) is removed and the surviving runs become NEW strokes (fresh ids,
 * same colour/width). An empty result means the stroke was fully erased; a
 * single run with all the original points means it was untouched.
 */
fun splitStrokeAtEraser(stroke: WbItem.Stroke, x: Float, y: Float, r: Float): List<WbItem.Stroke> {
    val r2 = r * r
    val runs = mutableListOf<List<Pair<Float, Float>>>()
    var cur = mutableListOf<Pair<Float, Float>>()
    for (pt in stroke.absPoints()) {
        val dx = pt.first - x
        val dy = pt.second - y
        if (dx * dx + dy * dy <= r2) {
            if (cur.isNotEmpty()) {
                runs += cur
                cur = mutableListOf()
            }
        } else {
            cur += pt
        }
    }
    if (cur.isNotEmpty()) runs += cur
    // the surviving runs are stored ABSOLUTE: the eraser only ever cuts ink
    // that is already on the page, and every stroke the editor commits (or
    // resizes) carries normalize = true — so the flag is dropped here, never
    // carried over from the pre-split stroke
    return runs.map { run -> stroke.copy(id = newWbId(), points = run, ox = 0f, oy = 0f, normalize = false) }
}

/** True when the eraser point (radius [r]) touches ANY part of a whole item. */
fun eraserHitsWhole(item: WbItem, x: Float, y: Float, r: Float): Boolean {
    val b = itemBounds(item)
    val pad = r * 0.6f
    return x >= b.x - pad && x <= b.x + b.w + pad &&
        y >= b.y - pad && y <= b.y + b.h + pad
}

// ---------------------------------------------------------------------------
// Millimetre-grid paper (v2.0.2) — the optional square grid of the page.
// [WB_GRID] is in BOARD pixels so it zooms with the page like real paper.
// ---------------------------------------------------------------------------

/** grid cell size in board pixels (≈15dp on a typical phone). */
const val WB_GRID = 40f

/**
 * Draws the grid INSIDE the region [x0..x1]×[y0..y1] (the caller's own
 * coordinate space). Works on any android.graphics.Canvas — the on-screen
 * editor and both exporters share this one implementation, so exports look
 * exactly like the page. The line colour adapts to the page colour for
 * readability. [lineScale] lets a downscaled export keep the lines visible:
 * the exporters draw under their own scale transform, so a 1 px stroke
 * would shrink below a pixel — they pass the downscale factor here.
 */
fun drawGridLines(
    canvas: android.graphics.Canvas,
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    bg: Long,
    lineScale: Float = 1f
) {
    val c = bg.toInt()
    val red = (c shr 16) and 0xFF
    val green = (c shr 8) and 0xFF
    val blue = c and 0xFF
    // luminance of the page colour decides dark or light grid lines
    val lum = (0.299 * red + 0.587 * green + 0.114 * blue) / 255.0
    val line = if (lum > 0.55) 0x12000000 else 0x16FFFFFF
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = line.toInt()
        strokeWidth = maxOf(1f, lineScale)
    }
    var x = kotlin.math.floor(x0 / WB_GRID) * WB_GRID
    while (x <= x1) {
        canvas.drawLine(x, y0, x, y1, paint)
        x += WB_GRID
    }
    var y = kotlin.math.floor(y0 / WB_GRID) * WB_GRID
    while (y <= y1) {
        canvas.drawLine(x0, y, x1, y, paint)
        y += WB_GRID
    }
}

// ---------------------------------------------------------------------------
// Shape geometry — every shape is built inside its own x/y/w/h box from
// fractions of that box, exactly like vector clip-art, so it stays crisp at
// any size. The primitives are split by what a FILL may touch (v2.0.3):
//   closed   → closed outlines: filled when the shape has a fill, always stroked
//   fillOnly → a closed silhouette for the fill alone (its outline is in `open`)
//   open     → lines / arcs / stick figures: stroked, never filled
// ---------------------------------------------------------------------------

private class ShapeGeo {
    val closed = ArrayList<Path>()
    val fillOnly = ArrayList<Path>()
    val open = ArrayList<Path>()
}

private fun shapeGeometry(s: WbItem.Shape): ShapeGeo {
    val g = ShapeGeo()
    fun px(fx: Float) = s.x + s.w * fx
    fun py(fy: Float) = s.y + s.h * fy
    fun poly(close: Boolean, vararg f: Pair<Float, Float>): Path =
        Path().apply {
            f.forEachIndexed { i, (fx, fy) ->
                val x = px(fx)
                val y = py(fy)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            if (close) this.close()
        }
    fun circle(cx: Float, cy: Float, r: Float): Path =
        Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }

    when (s.kind) {
        "rect" -> g.closed += poly(true, 0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f)
        "circle" -> g.closed += Path().apply {
            addOval(RectF(s.x, s.y, s.x + s.w, s.y + s.h), Path.Direction.CW)
        }
        "triangle" -> g.closed += poly(true, 0.5f to 0f, 1f to 1f, 0f to 1f)
        "parallelogram" -> g.closed += poly(true, 0.25f to 0f, 1f to 0f, 0.75f to 1f, 0f to 1f)
        "line" -> g.open += poly(false, 0f to 0.5f, 1f to 0.5f)
        "car" -> {
            val body = arrayOf(
                0.05f to 0.7f, 0.15f to 0.7f, 0.25f to 0.45f, 0.45f to 0.45f, 0.6f to 0.3f,
                0.8f to 0.3f, 0.9f to 0.45f, 0.97f to 0.45f, 0.97f to 0.7f, 0.9f to 0.7f, 0.8f to 0.7f
            )
            g.open += poly(false, *body)
            g.fillOnly += poly(true, *body)
        }
        // v2.0.4: a REAL car — a smooth side-view sedan: body silhouette with a
        // curved roof, two windows, two wheel arches + hubs, a headlight and a
        // bumper line. Fractions of the box, so it stays crisp at any size.
        "carReal" -> {
            val body = Path().apply {
                // front bumper up to the hood
                moveTo(px(0.03f), py(0.68f))
                lineTo(px(0.03f), py(0.52f))
                quadTo(px(0.05f), py(0.46f), px(0.12f), py(0.45f))
                // hood
                lineTo(px(0.30f), py(0.44f))
                // windscreen → roof → rear window
                quadTo(px(0.36f), py(0.20f), px(0.50f), py(0.19f))
                quadTo(px(0.64f), py(0.19f), px(0.70f), py(0.44f))
                // trunk
                lineTo(px(0.92f), py(0.45f))
                quadTo(px(0.97f), py(0.46f), px(0.97f), py(0.52f))
                lineTo(px(0.97f), py(0.68f))
                // bumper + underside
                quadTo(px(0.97f), py(0.73f), px(0.90f), py(0.73f))
                lineTo(px(0.10f), py(0.73f))
                quadTo(px(0.03f), py(0.73f), px(0.03f), py(0.68f))
                close()
            }
            g.closed += body
            // windows: one under the windscreen, one under the rear window
            g.closed += Path().apply {
                moveTo(px(0.33f), py(0.43f))
                quadTo(px(0.38f), py(0.245f), px(0.49f), py(0.24f))
                lineTo(px(0.49f), py(0.43f))
                close()
            }
            g.closed += Path().apply {
                moveTo(px(0.53f), py(0.43f))
                lineTo(px(0.53f), py(0.24f))
                quadTo(px(0.63f), py(0.24f), px(0.67f), py(0.43f))
                close()
            }
            // front + rear lights
            g.closed += circle(px(0.065f), py(0.50f), s.h * 0.028f)
            g.closed += circle(px(0.935f), py(0.50f), s.h * 0.024f)
        }
        // v2.0.4: a mountain range — three peaks with snow caps and a base line.
        "mountain" -> {
            val ridge = Path().apply {
                moveTo(px(0f), py(0.98f))
                lineTo(px(0.04f), py(0.86f))
                // left peak
                lineTo(px(0.22f), py(0.14f))
                lineTo(px(0.36f), py(0.58f))
                // middle peak (the tallest)
                lineTo(px(0.48f), py(0.30f))
                lineTo(px(0.62f), py(0.02f))
                lineTo(px(0.78f), py(0.52f))
                // right peak
                lineTo(px(0.88f), py(0.26f))
                lineTo(px(0.97f), py(0.84f))
                lineTo(px(1f), py(0.98f))
                close()
            }
            g.closed += ridge
            // snow cap of the middle peak
            g.closed += poly(true, 0.575f to 0.11f, 0.625f to 0.11f, 0.665f to 0.27f, 0.6f to 0.22f, 0.545f to 0.30f)
            // snow cap of the left peak
            g.closed += poly(true, 0.185f to 0.26f, 0.235f to 0.26f, 0.27f to 0.40f, 0.21f to 0.36f, 0.165f to 0.42f)
        }
        // v2.0.4: ocean waves — three stacked sine-like curves rolling to the right.
        "waves" -> {
            for (i in 0..2) {
                val top = 0.24f + i * 0.27f
                g.open += Path().apply {
                    moveTo(px(0.02f), py(top))
                    cubicTo(px(0.16f), py(top - 0.16f), px(0.30f), py(top + 0.16f), px(0.44f), py(top))
                    cubicTo(px(0.58f), py(top - 0.16f), px(0.72f), py(top + 0.16f), px(0.86f), py(top))
                    cubicTo(px(0.91f), py(top + 0.07f), px(0.96f), py(top + 0.07f), px(0.99f), py(top))
                }
            }
        }
        "arrow" -> {
            g.open += poly(false, 0f to 0.5f, 0.78f to 0.5f)
            g.closed += poly(true, 0.78f to 0.25f, 1f to 0.5f, 0.78f to 0.75f)
        }
        "person" -> {
            g.closed += circle(px(0.5f), py(0.22f), s.h * 0.16f)
            g.open += Path().apply {
                moveTo(px(0.5f), py(0.4f)); lineTo(px(0.5f), py(0.78f))
                moveTo(px(0.22f), py(0.55f)); lineTo(px(0.78f), py(0.55f))
                moveTo(px(0.5f), py(0.78f)); lineTo(px(0.28f), py(1f))
                moveTo(px(0.5f), py(0.78f)); lineTo(px(0.72f), py(1f))
            }
        }
        "house" -> {
            g.open += poly(false, 0f to 0.5f, 0.5f to 0f, 1f to 0.5f)
            g.open += poly(false, 0.12f to 0.42f, 0.12f to 1f, 0.88f to 1f, 0.88f to 0.42f)
            // the roof + the walls as one closed silhouette, for the fill only
            g.fillOnly += poly(
                true, 0f to 0.5f, 0.5f to 0f, 1f to 0.5f, 0.88f to 0.42f, 0.88f to 1f, 0.12f to 1f, 0.12f to 0.42f
            )
        }
        "laptop" -> {
            g.closed += Path().apply {
                addRect(
                    RectF(px(0.18f), py(0f), px(0.82f), py(0.72f)),
                    Path.Direction.CW
                )
            }
            g.closed += poly(true, 0f to 1f, 1f to 1f, 0.9f to 0.78f, 0.1f to 0.78f)
        }
        "bulb" -> {
            g.closed += circle(px(0.5f), py(0.36f), s.h * 0.32f)
            g.open += Path().apply {
                moveTo(px(0.4f), py(0.66f)); lineTo(px(0.4f), py(0.82f))
                moveTo(px(0.6f), py(0.66f)); lineTo(px(0.6f), py(0.82f))
                moveTo(px(0.34f), py(0.88f)); lineTo(px(0.66f), py(0.88f))
            }
        }
        "chip" -> {
            g.closed += Path().apply {
                addRect(
                    RectF(px(0.22f), py(0.22f), px(0.78f), py(0.78f)),
                    Path.Direction.CW
                )
            }
            g.open += Path().apply {
                for (i in 0..3) {
                    val f = 0.3f + i * 0.135f
                    moveTo(px(f), py(0.22f)); lineTo(px(f), py(0f))
                    moveTo(px(f), py(0.78f)); lineTo(px(f), py(1f))
                }
            }
        }
        "code" -> {
            g.open += poly(false, 0.38f to 0.2f, 0.12f to 0.5f, 0.38f to 0.8f)
            g.open += poly(false, 0.62f to 0.2f, 0.88f to 0.5f, 0.62f to 0.8f)
        }
        "braces" -> g.open += Path().apply {
            moveTo(px(0.42f), py(0f))
            cubicTo(px(0.18f), py(0f), px(0.3f), py(0.4f), px(0.08f), py(0.5f))
            cubicTo(px(0.3f), py(0.6f), px(0.18f), py(1f), px(0.42f), py(1f))
            moveTo(px(0.58f), py(0f))
            cubicTo(px(0.82f), py(0f), px(0.7f), py(0.4f), px(0.92f), py(0.5f))
            cubicTo(px(0.7f), py(0.6f), px(0.82f), py(1f), px(0.58f), py(1f))
        }
        "terminal" -> {
            g.closed += Path().apply {
                addRect(RectF(s.x, s.y, s.x + s.w, s.y + s.h), Path.Direction.CW)
            }
            g.open += Path().apply {
                moveTo(px(0.12f), py(0.32f)); lineTo(px(0.28f), py(0.46f)); lineTo(px(0.12f), py(0.6f))
                moveTo(px(0.36f), py(0.64f)); lineTo(px(0.6f), py(0.64f))
            }
        }
        "ai" -> {
            g.closed += poly(
                true, 0.5f to 0f, 0.56f to 0.34f, 0.9f to 0.4f, 0.56f to 0.46f, 0.5f to 0.8f,
                0.44f to 0.46f, 0.1f to 0.4f, 0.44f to 0.34f
            )
            g.closed += circle(px(0.86f), py(0.86f), s.h * 0.08f)
            g.closed += circle(px(0.12f), py(0.86f), s.h * 0.06f)
        }
        "neural" -> {
            val layers = listOf(listOf(0.5f), listOf(0.22f, 0.5f, 0.78f), listOf(0.25f, 0.75f))
            val xs = listOf(0.14f, 0.5f, 0.86f)
            val links = Path()
            for (l in 0 until layers.size - 1) {
                layers[l].forEach { fy -> layers[l + 1].forEach { ty ->
                    links.moveTo(px(xs[l]), py(fy))
                    links.lineTo(px(xs[l + 1]), py(ty))
                } }
            }
            g.open += links
            layers.forEachIndexed { l, ys ->
                ys.forEach { fy -> g.closed += circle(px(xs[l]), py(fy), s.w * 0.055f) }
            }
        }
        "wifi" -> {
            // a real Wi-Fi mark: a dot with three CONCENTRIC arcs arching over
            // it (each a top fan of 110°, centred on the dot). Android measures
            // angles clockwise from 3 o'clock, so the old 45° → 135° drew the
            // BOTTOM halves of three unrelated ovals — an upside-down symbol
            // whose middle arc ran straight through the dot (v2.0.3 fix)
            val cx = 0.5f
            val cy = 0.82f
            listOf(0.2f, 0.36f, 0.52f).forEach { r ->
                g.open += Path().apply {
                    addArc(RectF(px(cx - r), py(cy - r), px(cx + r), py(cy + r)), 235f, 110f)
                }
            }
            g.closed += circle(px(cx), py(cy), s.w * 0.05f)
        }
        "cloud" -> g.closed += Path().apply {
            moveTo(px(0.22f), py(0.78f))
            cubicTo(px(0f), py(0.78f), px(0f), py(0.42f), px(0.24f), py(0.44f))
            cubicTo(px(0.3f), py(0.12f), px(0.72f), py(0.12f), px(0.78f), py(0.44f))
            cubicTo(px(1f), py(0.42f), px(1f), py(0.78f), px(0.78f), py(0.78f))
            close()
        }
        "network" -> {
            val cx = px(0.5f)
            val cy = py(0.5f)
            val sats = listOf(
                px(0.1f) to py(0.12f), px(0.9f) to py(0.12f),
                px(0.1f) to py(0.88f), px(0.9f) to py(0.88f)
            )
            val links = Path()
            sats.forEach { (sx, sy) -> links.moveTo(cx, cy); links.lineTo(sx, sy) }
            g.open += links
            g.closed += circle(cx, cy, s.w * 0.07f)
            sats.forEach { (sx, sy) -> g.closed += circle(sx, sy, s.w * 0.05f) }
        }
    }
    return g
}

/** Outline paint of a shape / a stroke in the board's colour format. */
internal fun wbStrokePaint(color: Long, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color.toInt()
    strokeWidth = width
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
}

/** Fill paint of a shape in the board's colour format. */
internal fun wbFillPaint(color: Long): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color.toInt()
    style = Paint.Style.FILL
}

/** Fills first, then strokes — so the outline always sits on top of the fill. */
private fun drawGeometry(c: Canvas, g: ShapeGeo, stroke: Paint, fill: Paint?) {
    if (fill != null) {
        g.closed.forEach { c.drawPath(it, fill) }
        g.fillOnly.forEach { c.drawPath(it, fill) }
    }
    g.closed.forEach { c.drawPath(it, stroke) }
    g.open.forEach { c.drawPath(it, stroke) }
}

// ---------------------------------------------------------------------------
// Renderer — one function draws the whole board onto an android Canvas.
// Used by the on-screen canvas AND by both exporters → identical output.
// ---------------------------------------------------------------------------

object WbRender {

    fun draw(c: Canvas, items: List<WbItem>) {
        items.forEach { item ->
            when (item) {
                is WbItem.Stroke -> drawStroke(c, item)
                is WbItem.Text -> drawText(c, item)
                is WbItem.Photo -> c.drawBitmap(item.bitmap, null, RectF(item.x, item.y, item.x + item.w, item.y + item.h), null)
                is WbItem.Shape -> drawShape(c, item)
            }
        }
    }

    /**
     * The shared text paint of the renderer and the bounds measurement: one
     * definition, so the frame, the hit-test and the painted glyphs always
     * agree — the font size, the weight / slant / underline flags included.
     */
    internal fun textPaintOf(t: WbItem.Text): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = t.color.toInt()
        textSize = t.size
        typeface = Typeface.create(
            Typeface.DEFAULT,
            when {
                t.bold && t.italic -> Typeface.BOLD_ITALIC
                t.bold -> Typeface.BOLD
                t.italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
        )
        isUnderlineText = t.underline
    }

    private fun drawStroke(c: Canvas, s: WbItem.Stroke) {
        val pts = s.absPoints()
        if (pts.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (s.eraser) android.graphics.Color.WHITE else s.color.toInt()
            strokeWidth = s.width
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        if (pts.size == 1) {
            val (x, y) = pts.first()
            c.drawPoint(x, y, paint.apply { style = Paint.Style.FILL })
            return
        }
        val path = Path()
        val (x0, y0) = pts.first()
        path.moveTo(x0, y0)
        for (i in 1 until pts.size) {
            val (x, y) = pts[i]
            path.lineTo(x, y)
        }
        c.drawPath(path, paint)
    }

    /**
     * v2.0.8 (fix round 2): one `drawText` per SOURCE line — the same native
     * shaping every build before the StaticLayout experiment used, which the
     * user's devices proved correct for Arabic and Latin alike. The old
     * layout path aligned each line to the PARAGRAPH edge inside a width of
     * Int.MAX_VALUE: an RTL (Arabic) paragraph is start-aligned, so its lines
     * were pushed to x ≈ 2·10⁹ — painted two billion pixels off the page.
     * The wording measured fine (selectable, editable) yet never showed —
     * the "committed text invisible" bug. Here every line's run box starts
     * AT the item's own x, its baseline advancing by the real font line
     * height; the baseline of line 0 sits exactly where drawText(t.x, t.y)
     * always drew it, so nothing committed ever moves.
     */
    private fun drawText(c: Canvas, t: WbItem.Text) {
        if (t.text.isEmpty()) return
        val paint = textPaintOf(t)
        val fm = paint.fontMetrics
        val lineH = fm.descent - fm.ascent
        c.save()
        c.translate(t.x, t.y)
        // v2.0.8: the edge-middle handles' glyph stretch — the LEFT edge and
        // the line-0 BASELINE are the fixed anchors, exactly where the
        // resize math pinned them
        if (t.sx != 1f || t.sy != 1f) c.scale(t.sx, t.sy)
        var baseline = 0f
        for (line in t.text.split('\n')) {
            if (line.isNotEmpty()) c.drawText(line, 0f, baseline, paint)
            baseline += lineH
        }
        c.restore()
    }

    private fun drawShape(c: Canvas, s: WbItem.Shape) {
        if (s.kind == "emoji" && s.emoji.isNotEmpty()) {
            // v2.0.4: a system emoji glyph, drawn by the platform font at the
            // emoji font size = h — exactly what the system keyboard produces
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = s.h
            }
            c.drawText(s.emoji, s.x, s.y + s.h * 0.82f, paint)
            return
        }
        drawGeometry(
            c, shapeGeometry(s), wbStrokePaint(s.color, s.width),
            if (s.fill != 0L) wbFillPaint(s.fill) else null
        )
    }

    /**
     * Draws any catalogue shape inside [box] with the given paints — the strip
     * tiles, the style-panel header and the unit tests all go through it, so a
     * preview always looks exactly like the shape that lands on the page.
     * v2.0.4: `kind = "emoji"` previews the emoji glyph itself.
     */
    fun drawShapePreview(c: Canvas, kind: String, box: RectF, stroke: Paint, fill: Paint? = null, emoji: String = "") {
        if (kind == "emoji" && emoji.isNotEmpty()) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = box.height().coerceAtLeast(1f)
            }
            val tw = paint.measureText(emoji)
            c.drawText(emoji, box.left + (box.width() - tw) / 2f, box.top + box.height() * 0.82f, paint)
            return
        }
        drawGeometry(
            c,
            shapeGeometry(WbItem.Shape("preview", kind, box.left, box.top, box.width(), box.height(), 0L, 0f)),
            stroke, fill
        )
    }
}

// ---------------------------------------------------------------------------
// Exporters — run on Dispatchers.IO, pure android.graphics (no Compose)
// ---------------------------------------------------------------------------

object WbExport {

    /**
     * The FULL extent of everything drawn on the board (v2.0.8), in ORIGINAL
     * board coordinates — before any zoom / pan of the CURRENT view. Items
     * left of the origin (negative x — the page the user panned away from)
     * are included on BOTH sides: the union of every item's bounds, or null
     * when the board is empty (the caller then exports the plain page).
     */
    fun contentBounds(items: List<WbItem>): WbBounds? {
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        items.forEach { it2 ->
            val b = when (it2) {
                is WbItem.Text -> textBounds(it2)
                is WbItem.Photo -> WbBounds(it2.x, it2.y, it2.w, it2.h)
                is WbItem.Shape -> WbBounds(it2.x, it2.y, it2.w, it2.h)
                is WbItem.Stroke -> it2.bounds()
            }
            minX = minOf(minX, b.x)
            minY = minOf(minY, b.y)
            maxX = maxOf(maxX, b.x + b.w)
            maxY = maxOf(maxY, b.y + b.h)
        }
        if (minX == Float.MAX_VALUE) return null
        return WbBounds(minX, minY, maxX - minX, maxY - minY)
    }

    /** a comfortable breathing margin around the content, ~5 % capped to look good. */
    const val EXPORT_MARGIN_PX = 40f

    /** hard ceiling for the exported bitmap — 4096 × 4096 keeps the RAM sane on old 6.0 phones. */
    const val EXPORT_MAX_PX = 4096

    /**
     * PNG of EVERYTHING: the page hugs the real content bounds (both sides
     * of the origin included) plus the [margin] ring, then everything is
     * uniformly DOWNSCALED if the page would exceed [maxPx] per side, so a
     * huge drawing exports completely without exploding the heap. An empty
     * board exports the plain blank page.
     */
    fun toPngAll(
        items: List<WbItem>,
        margin: Float = EXPORT_MARGIN_PX,
        maxPx: Int = EXPORT_MAX_PX,
        bg: Long = 0xFFFFFFFF,
        grid: Boolean = false
    ): ByteArray {
        val cb = contentBounds(items)
        val x0: Float; val y0: Float; var wF: Float; var hF: Float
        if (cb == null) {
            x0 = 0f; y0 = 0f; wF = 720f; hF = 1280f
        } else {
            x0 = cb.x - margin; y0 = cb.y - margin
            wF = cb.w + margin * 2f; hF = cb.h + margin * 2f
        }
        // uniform downscale to the memory-safe ceiling
        val over = maxOf(wF / maxPx, hF / maxPx, 1f)
        wF /= over; hF /= over
        val w = wF.toInt().coerceAtLeast(1)
        val h = hF.toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bg.toInt())
        // scale = output px per original board px — everything, both sides
        // of the origin, lands inside the page with nothing cropped
        val s = 1f / over
        c.save()
        c.scale(s, s)
        c.translate(-x0, -y0)
        // v2.0.8 (fix round 2): the grid is drawn INSIDE the same transform
        // as the content, over the FULL board rect. The cells keep the
        // board's own WB_GRID size at the content's scale (never stretched),
        // the phase follows the board origin — the exact grid the screen
        // shows — and the rect covers every output pixel, so no strip at the
        // left / bottom (or any) edge is ever left bare, however far the
        // content sits from the origin or how hard the page is downscaled
        if (grid) drawGridLines(c, x0, y0, x0 + wF * over, y0 + hF * over, bg, over)
        WbRender.draw(c, items)
        c.restore()
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    /**
     * PDF of EVERYTHING: the same measured page as the PNG export (hugging
     * the content, the margin, the same downscale factor) — one pipeline,
     * two formats, identical output.
     */
    fun toPdfAll(
        items: List<WbItem>,
        margin: Float = EXPORT_MARGIN_PX,
        maxPx: Int = EXPORT_MAX_PX,
        bg: Long = 0xFFFFFFFF,
        grid: Boolean = false
    ): ByteArray {
        val cb = contentBounds(items)
        val x0: Float; val y0: Float; var wF: Float; var hF: Float
        if (cb == null) {
            x0 = 0f; y0 = 0f; wF = 720f; hF = 1280f
        } else {
            x0 = cb.x - margin; y0 = cb.y - margin
            wF = cb.w + margin * 2f; hF = cb.h + margin * 2f
        }
        val over = maxOf(wF / maxPx, hF / maxPx, 1f)
        wF /= over; hF /= over
        val w = wF.toInt().coerceAtLeast(1)
        val h = hF.toInt().coerceAtLeast(1)
        val doc = PdfDocument()
        return try {
            val info = PdfDocument.PageInfo.Builder(w, h, 1).create()
            val page = doc.startPage(info)
            page.canvas.drawColor(bg.toInt())
            val s = 1f / over
            // the grid INSIDE the content transform, over the full board
            // rect — the same uniform, board-phased, fully-covering grid as
            // the PNG export (see toPngAll)
            page.canvas.save()
            page.canvas.scale(s, s)
            page.canvas.translate(-x0, -y0)
            if (grid) drawGridLines(page.canvas, x0, y0, x0 + wF * over, y0 + hF * over, bg, over)
            WbRender.draw(page.canvas, items)
            page.canvas.restore()
            doc.finishPage(page)
            val out = ByteArrayOutputStream()
            doc.writeTo(out)
            out.toByteArray()
        } finally {
            doc.close()
        }
    }

    /** Renders the board to a PNG bitmap of [w]×[h] pixels. The page colour
     *  and the millimetre-grid style follow what the user picked (v2.0.2). */
    fun toPng(items: List<WbItem>, w: Int, h: Int, bg: Long = 0xFFFFFFFF, grid: Boolean = false): ByteArray {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bg.toInt())
        if (grid) drawGridLines(c, 0f, 0f, w.toFloat(), h.toFloat(), bg)
        WbRender.draw(c, items)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    /**
     * Builds a PDF of the board: the page renders through the SAME bitmap path
     * as the PNG export (guaranteed identical output), then the bitmap is
     * placed on an A4-ish page sized to the board. One pipeline, two formats.
     */
    fun toPdf(items: List<WbItem>, pageW: Int, pageH: Int, bg: Long = 0xFFFFFFFF, grid: Boolean = false): ByteArray {
        val doc = PdfDocument()
        return try {
            val info = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = doc.startPage(info)
            // draw exactly what the screen / PNG export draws
            page.canvas.drawColor(bg.toInt())
            if (grid) drawGridLines(page.canvas, 0f, 0f, pageW.toFloat(), pageH.toFloat(), bg)
            WbRender.draw(page.canvas, items)
            doc.finishPage(page)
            val out = ByteArrayOutputStream()
            doc.writeTo(out)
            out.toByteArray()
        } finally {
            doc.close()
        }
    }

    /**
     * Decodes a picked gallery image downsampled so a photo never blows up the heap:
     * the longest side ends up at most [maxDim] px (a 2048 px photo is ~16 MB as ARGB_8888;
     * the old "2 x maxDim" ceiling allowed ~64 MB per photo). Streams are always closed,
     * only provider (content://) uris are read, and every failure - including running out
     * of memory - comes back as null instead of crashing the app.
     */
    fun decodeSampled(context: android.content.ContentResolver, uri: android.net.Uri, maxDim: Int): Bitmap? = try {
        if (uri.scheme != "content") null
        else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }
}

package com.silvaai.futuresteps.data

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.ByteArrayOutputStream
import java.util.Calendar

/**
 * Builds the "Monthly Days Table" PDF (v1.8). Pure Kotlin — no Compose — so it runs
 * safely on a background thread. Everything the page shows is drawn with the Android
 * Canvas: the whole layout mirrors what the on-screen grid shows.
 *
 * Page content, exactly as requested:
 *  1. header — the user's own title for the month (or the locale month name when no
 *     custom title was set), then the month's number within the year and the year;
 *  2. a picture of the days table — weekday columns, every cell with its rating colour,
 *     centred day number and the diagonal "day passed" line;
 *  3. below the table — one entry per day: the day number with the note the user wrote
 *     and the names of the task cards linked to that day.
 *
 * Text is laid out with StaticLayout + FIRSTSTRONG so Arabic paragraphs get full bidi
 * (shaping + right alignment) and Latin languages stay left aligned.
 */
class MonthPdfSpec(
    val lang: String,                       // "ar" flips the grid direction + alignment
    val year: Int,
    val month0: Int,                        // 0-based month, like Calendar
    val customName: String,                 // the user's optional title ("اسم الشهر")
    val localeMonthName: String,            // e.g. "November" / "نوفمبر"
    val entries: Map<String, DayEntry>,
    val tasks: List<Task>,                  // task ids → names for the day entries
    val plans: List<Plan>,                  // plan ids → names for the day entries (v2.0)
    val weekdays: List<String>,             // 7 letters, in week-start order
    val monthWord: String,                  // "Month" / "الشهر"
    val yearWord: String,                   // "of" / "من عام"
    val dayWord: String,                    // "Day" / "اليوم"
    val noteTag: String,                    // "Note" / "الملاحظة"
    val tasksTag: String,                   // "Tasks linked to this day" / "المهام المرتبطة باليوم"
    val plansTag: String,                   // "Plans linked to this day" / "مخططات مسارات الإنجاز المرتبطة باليوم"
    val ratingTag: String,                  // "Rating" / "التقييم"
    val ratingLabels: Map<String, String>   // rating id → localized label
)

object MonthPdf {

    // A4 portrait, in PDF points (1/72")
    private const val PAGE_W = 595f
    private const val PAGE_H = 842f
    private const val MARGIN = 40f
    // v2.0.6: the day-body paragraph indent — like a TAB press under the
    // "Day N" heading
    private const val BODY_TAB = 26f

    private val INK = 0xFF111827.toInt()      // near-black text
    private val INK_SOFT = 0xFF374151.toInt() // body text
    private val INK_DIM = 0xFF6B7280.toInt()  // captions
    private val GRID_LINE = 0xFFD1D5DB.toInt()
    private val CELL_EMPTY = 0xFFF3F4F6.toInt()

    fun build(spec: MonthPdfSpec): ByteArray {
        val rtl = spec.lang == "ar"
        val contentW = PAGE_W - 2f * MARGIN

        // ---- the same month geometry the on-screen grid uses ----
        val weekStart = if (rtl) Calendar.SATURDAY else Calendar.SUNDAY
        val first = Calendar.getInstance().apply { set(spec.year, spec.month0, 1, 0, 0, 0) }
        val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
        val lead = (first.get(Calendar.DAY_OF_WEEK) - weekStart + 7) % 7
        val rows = (lead + daysInMonth + 6) / 7

        val gap = 6f
        val cellW = (contentW - 6f * gap) / 7f
        val cellH = 58f

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 24f; typeface = Typeface.DEFAULT_BOLD }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_DIM; textSize = 12f; typeface = Typeface.DEFAULT }
        val weekdayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_DIM; textSize = 10f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_SOFT; textSize = 10.5f; typeface = Typeface.DEFAULT }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GRID_LINE; strokeWidth = 1f }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GRID_LINE; style = Paint.Style.STROKE; strokeWidth = 1f }

        val taskNames = spec.tasks.associate { it.id to it.title }
        val planNames = spec.plans.associate { it.id to it.name }

        val doc = PdfDocument()
        var pageNum = 0
        var canvas: Canvas? = null
        var y = 0f
        var currentPage: PdfDocument.Page? = null

        /**
         * Opens a page. [withHeader] draws the month title block (first page);
         * continuation pages get a small running head so printed pages stay identifiable.
         */
        fun openPage(withHeader: Boolean) {
            pageNum += 1
            currentPage = doc.startPage(
                PdfDocument.PageInfo.Builder(PAGE_W.toInt(), PAGE_H.toInt(), pageNum).create()
            )
            val c = currentPage!!.canvas
            canvas = c
            y = MARGIN
            if (withHeader) {
                val title = spec.customName.trim().ifBlank { spec.localeMonthName }
                y += drawCenteredBlock(c, title, titlePaint, contentW, y) + 6f
                val subtitle = buildString {
                    if (spec.customName.isNotBlank()) { append(spec.localeMonthName); append(" · ") }
                    append(spec.monthWord); append(' '); append("${spec.month0 + 1}")
                    append(' '); append(spec.yearWord); append(' '); append("${spec.year}")
                }
                y += drawCenteredBlock(c, subtitle, subPaint, contentW, y) + 12f
            } else {
                val running = "${spec.customName.ifBlank { spec.localeMonthName }} · ${spec.year}-${pad2(spec.month0 + 1)}"
                y += drawBlock(c, running, subPaint, contentW, y) + 6f
            }
        }

        fun closePage() {
            currentPage?.let { doc.finishPage(it) }
            currentPage = null
        }

        // ---- page 1: title + the table picture ----
        openPage(true)
        val cv = canvas!!

        // weekday letters (RTL: the first weekday letter is the RIGHT-most column)
        for (c in 0 until 7) {
            cv.drawText(spec.weekdays[c], colCenterX(c, cellW, gap, rtl), y + 10f, weekdayPaint)
        }
        y += 20f

        // day cells
        for (r in 0 until rows) {
            for (c in 0 until 7) {
                val day = r * 7 + c - lead + 1
                if (day !in 1..daysInMonth) continue
                val left = colLeftX(c, cellW, gap, rtl)
                val top = y
                val rect = RectF(left, top, left + cellW, top + cellH)

                val entry = spec.entries[dayKey(spec.year, spec.month0, day)]
                val rating = entry?.rating?.takeIf { it != "none" }
                fillPaint.color = if (rating != null) ratingColor(rating).toInt() else CELL_EMPTY
                cv.drawRoundRect(rect, 8f, 8f, fillPaint)
                strokePaint.color = if (rating != null) {
                    (ratingTextOn(rating).toInt() and 0x00FFFFFF) or 0x66000000
                } else GRID_LINE
                cv.drawRoundRect(rect, 8f, 8f, strokePaint)

                // day number, centred — the rating fill's own contrast colour
                numberPaint.color = if (rating != null) ratingTextOn(rating).toInt() else INK
                cv.drawText("$day", rect.centerX(), rect.centerY() + 4.5f, numberPaint)

                // the diagonal "day passed" line: physical top-right → bottom-left,
                // exactly like the on-screen cell
                if (entry?.passed == true) {
                    val dPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (rating != null) ratingTextOn(rating).toInt() else INK_DIM
                        strokeWidth = 2f
                    }
                    cv.drawLine(rect.right, rect.top, rect.left, rect.bottom, dPaint)
                }
            }
            y += cellH + gap
        }

        // separator between the table picture and the day-by-day list
        y += 4f
        cv.drawLine(MARGIN, y, PAGE_W - MARGIN, y, linePaint)
        y += 14f

        // ---- day-by-day list: number + rating + note + linked task names + linked plan names ----
        for (day in 1..daysInMonth) {
            val entry = spec.entries[dayKey(spec.year, spec.month0, day)]
            val rating = entry?.rating?.takeIf { it != "none" }
            val names = entry?.taskIds?.mapNotNull { taskNames[it] }.orEmpty()
            val planNamesOfDay = entry?.planIds?.mapNotNull { planNames[it] }.orEmpty()
            val hasBody = (entry?.note?.isNotBlank() == true) || names.isNotEmpty() || planNamesOfDay.isNotEmpty()

            val headText = buildString {
                append(spec.dayWord); append(' '); append("$day")
                if (rating != null) {
                    append("  ·  "); append(spec.ratingTag); append(": ")
                    append(spec.ratingLabels[rating] ?: "")
                }
                if (!hasBody && rating == null) append(" —")
            }
            val headLayout = block(headText, headPaint, contentW)
            // v2.0.6: paragraph format — every label on its OWN line with its
            // content UNDER it ("Notes", then the note; "Linked task cards",
            // then one name per line; "Achievement-track plan cards", then one
            // name per line), and the whole body indented from the reading
            // edge like a TAB press: Arabic moves in from the right, Latin
            // from the left
            val bodyText = buildString {
                if (entry?.note?.isNotBlank() == true) {
                    append(spec.noteTag); append(':')
                    append('\n'); append(entry.note)
                }
                if (names.isNotEmpty()) {
                    if (isNotEmpty()) append('\n')
                    append(spec.tasksTag); append(':')
                    names.forEach { n -> append('\n'); append("• "); append(n) }
                }
                if (planNamesOfDay.isNotEmpty()) {
                    if (isNotEmpty()) append('\n')
                    append(spec.plansTag); append(':')
                    planNamesOfDay.forEach { n -> append('\n'); append("• "); append(n) }
                }
            }
            val bodyLayout = if (bodyText.isEmpty()) null else block(bodyText, bodyPaint, contentW - BODY_TAB)

            val needH = headLayout.height + (bodyLayout?.height ?: 0) + 10f
            if (y + needH > PAGE_H - MARGIN) {
                closePage()
                openPage(false)
            }
            val c = canvas!!

            c.save(); c.translate(MARGIN, y); headLayout.draw(c); c.restore()
            y += headLayout.height + 2f
            if (bodyLayout != null) {
                // the TAB indent: Arabic pulls the body in from the RIGHT edge
                // (a narrower block pins its right-aligned paragraphs inward),
                // Latin pushes it in from the LEFT edge
                val bodyX = if (rtl) MARGIN else MARGIN + BODY_TAB
                c.save(); c.translate(bodyX, y); bodyLayout.draw(c); c.restore()
                y += bodyLayout.height
            }
            y += 10f
        }

        closePage()

        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    // ------------------------------------------------------------------
    // layout helpers
    // ------------------------------------------------------------------

    /** Left edge of column [c] — columns flow right→left for Arabic. */
    private fun colLeftX(c: Int, cellW: Float, gap: Float, rtl: Boolean): Float =
        if (rtl) PAGE_W - MARGIN - (c + 1) * cellW - c * gap
        else MARGIN + c * (cellW + gap)

    private fun colCenterX(c: Int, cellW: Float, gap: Float, rtl: Boolean): Float =
        colLeftX(c, cellW, gap, rtl) + cellW / 2f

    /**
     * One bidi-aware paragraph block. The classic StaticLayout constructor applies
     * the default FIRSTSTRONG heuristic (full Arabic bidi + shaping) and ALIGN_NORMAL
     * pins each paragraph to its own start edge — right for Arabic, left for Latin.
     */
    private fun block(text: String, tp: TextPaint, width: Float): StaticLayout =
        StaticLayout(text, tp, width.toInt(), Layout.Alignment.ALIGN_NORMAL, 1.15f, 0f, false)

    /** Draws one block at [y]; returns the block's pixel height. */
    private fun drawBlock(canvas: Canvas, text: String, tp: TextPaint, width: Float, y: Float): Int {
        val l = block(text, tp, width)
        canvas.save(); canvas.translate(MARGIN, y); l.draw(canvas); canvas.restore()
        return l.height
    }

    /** Draws one centered block (title / subtitle) at [y]; returns its pixel height. */
    private fun drawCenteredBlock(canvas: Canvas, text: String, tp: TextPaint, width: Float, y: Float): Int {
        val l = block(text, tp, width)
        val x = (PAGE_W - l.width) / 2f
        canvas.save(); canvas.translate(x, y); l.draw(canvas); canvas.restore()
        return l.height
    }

    private fun pad2(n: Int): String = if (n < 10) "0$n" else "$n"

    private fun dayKey(year: Int, month0: Int, day: Int): String =
        String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month0 + 1, day)
}

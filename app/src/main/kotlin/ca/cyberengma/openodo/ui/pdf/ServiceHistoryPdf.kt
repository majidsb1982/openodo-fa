// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import ca.cyberengma.openodo.core.history.ServiceHistory
import ca.cyberengma.openodo.core.history.ServiceHistoryEntry
import ca.cyberengma.openodo.core.model.RecordCategory
import ca.cyberengma.openodo.core.money.CurrencyMinorDigits
import ca.cyberengma.openodo.core.units.DistanceUnit
import ca.cyberengma.openodo.ui.util.Jalali
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Builds the Persian "شناسنامه سرویس خودرو" summary with Android's native
 * PdfDocument. Uses StaticLayout for RTL shaping, so no extra libraries or
 * fonts are needed. All text is drawn right-to-left.
 */
object ServiceHistoryPdf {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun write(history: ServiceHistory, today: LocalDate, out: OutputStream) {
        val document = PdfDocument()
        try {
            Renderer(document, history, today).render()
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    fun bytes(history: ServiceHistory, today: LocalDate): ByteArray =
        ByteArrayOutputStream().also { write(history, today, it) }.toByteArray()

    private class Renderer(
        private val document: PdfDocument,
        private val history: ServiceHistory,
        private val today: LocalDate,
    ) {
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var pageNumber = 0
        private var y = 0f

        private val ink = Color.rgb(27, 29, 28)
        private val muted = Color.rgb(104, 115, 113)
        private val accent = Color.rgb(47, 104, 112)
        private val headerBg = Color.rgb(36, 83, 90)
        private val headerRowBg = Color.rgb(232, 237, 236)
        private val rowAltBg = Color.rgb(247, 248, 247)
        private val border = Color.rgb(216, 222, 220)

        private val bold = Typeface.create("sans-serif", Typeface.BOLD)
        private val regular = Typeface.create("sans-serif", Typeface.NORMAL)

        private fun paint(size: Float, color: Int, typeface: Typeface = regular): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size
                this.typeface = typeface
            }

        private fun layout(text: String, paint: TextPaint, width: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setIncludePad(false)
                .setLineSpacing(0f, 1.2f)
                .build()

        private fun drawParagraph(text: String, paint: TextPaint, top: Float, width: Int, x: Float = MARGIN): Float {
            val c = canvas ?: return top
            val l = layout(text, paint, width.toInt())
            c.save()
            c.translate(x, top)
            l.draw(c)
            c.restore()
            return top + l.height
        }

        private fun newPage() {
            finishPage()
            pageNumber += 1
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val p = document.startPage(info)
            page = p
            canvas = p.canvas
            y = MARGIN
        }

        private fun finishPage() {
            val p = page ?: return
            val c = p.canvas
            val footerPaint = paint(8f, muted)
            val footer = layout("خودرویار • شناسنامهٔ سرویس خودرو • صفحهٔ ${persianDigits(pageNumber.toString())}", footerPaint, PAGE_WIDTH - MARGIN.toInt() * 2, Layout.Alignment.ALIGN_NORMAL)
            c.save()
            c.translate(MARGIN, PAGE_HEIGHT - MARGIN - footer.height + 8f)
            footer.draw(c)
            c.restore()
            document.finishPage(p)
            page = null
            canvas = null
        }

        private fun ensureSpace(needed: Float) {
            if (canvas == null || y + needed > PAGE_HEIGHT - MARGIN - 22f) newPage()
        }

        private fun sectionTitle(title: String) {
            ensureSpace(28f)
            y += 6f
            y = drawParagraph(title, paint(12f, accent, bold), y, (PAGE_WIDTH - MARGIN * 2).toInt())
            y += 4f
        }

        fun render() {
            newPage()
            drawHeader()
            drawVehicleInfo()
            drawTotals()
            drawServiceLog()
            finishPage()
        }

        private fun drawHeader() {
            val c = canvas ?: return
            val bandHeight = 104f
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), bandHeight, Paint().apply { color = headerBg })
            val width = (PAGE_WIDTH - MARGIN * 2).toInt()
            var top = 22f
            top = drawParagraph("شناسنامه سرویس خودرو", paint(22f, Color.WHITE, bold), top, width)
            top += 2f
            top = drawParagraph("خودرویار — گزارش آفلاین خودرو", paint(10f, Color.WHITE, regular), top, width)
            val dateLine = "تاریخ گزارش: ${Jalali.format(today)}"
            drawParagraph(dateLine, paint(9f, Color.WHITE, regular), bandHeight - 24f, width)
            y = bandHeight + 16f
        }

        private fun drawVehicleInfo() {
            val v = history.vehicle
            sectionTitle("مشخصات خودرو")
            val width = (PAGE_WIDTH - MARGIN * 2).toInt()
            val body = paint(10f, ink)
            val rows = buildList {
                add("نام خودرو: ${v.name}")
                val makeModel = listOf(v.make, v.model).filter { it.isNotBlank() }.joinToString(" ")
                if (makeModel.isNotBlank()) add("سازنده و مدل: $makeModel")
                if (v.year > 0) add("سال ساخت: ${persianDigits(v.year.toString())}")
                v.vin?.takeIf { it.isNotBlank() }?.let { add("شمارهٔ شاسی (VIN): $it") }
                val odometer = history.currentOdometer?.let { formatDistance(it.value, v.distanceUnit) } ?: "ثبت نشده"
                add("کیلومترشمار فعلی: $odometer")
                add("واحد پول: ${v.currency}")
            }
            rows.forEach { line ->
                ensureSpace(18f)
                y = drawParagraph(line, body, y, width)
                y += 2f
            }
        }

        private fun drawTotals() {
            sectionTitle("خلاصهٔ هزینه‌ها")
            val width = (PAGE_WIDTH - MARGIN * 2).toInt()
            val body = paint(10f, ink)
            val grand = history.grandTotal
            if (grand == null) {
                y = drawParagraph("هنوز هزینهٔ سرویس یا تعمیری ثبت نشده است.", body, y, width)
                return
            }
            RecordCategory.entries.forEach { category ->
                val minor = history.totalsByCategory[category] ?: return@forEach
                ensureSpace(18f)
                y = drawParagraph(
                    "${categoryLabel(category)}: ${formatMoney(minor, grand.currency)} ${grand.currency}",
                    body,
                    y,
                    width,
                )
                y += 2f
            }
            ensureSpace(22f)
            y = drawParagraph(
                "جمع کل: ${formatMoney(grand.minor, grand.currency)} ${grand.currency}",
                paint(11f, accent, bold),
                y,
                width,
            )
        }

        private fun drawServiceLog() {
            sectionTitle("سوابق سرویس و تعمیر (به ترتیب تاریخ)")
            val width = (PAGE_WIDTH - MARGIN * 2).toInt()
            val right = PAGE_WIDTH - MARGIN
            val widths = listOf(72f, 64f, 50f, width - 72f - 64f - 50f - 104f, 104f)
            val headers = listOf("تاریخ", "کیلومتر", "دسته", "نوع سرویس، شرح و تعمیرگاه", "هزینه")
            val headerPaint = paint(9f, ink, bold)
            val cellPaint = paint(9f, ink)

            fun columnLeft(index: Int): Float {
                var x = right
                for (i in 0 until index) x -= widths[i]
                return x - widths[index]
            }

            fun rowLayouts(cells: List<String>, paint: TextPaint): List<StaticLayout> =
                cells.mapIndexed { index, text -> layout(text, paint, (widths[index] - 8f).toInt()) }

            fun drawRow(cells: List<String>, paint: TextPaint, background: Int?) {
                val layouts = rowLayouts(cells, paint)
                val rowHeight = (layouts.maxOfOrNull { it.height } ?: 0) + 10f
                ensureSpace(rowHeight + 2f)
                val c = canvas ?: return
                if (background != null) {
                    c.drawRect(MARGIN, y, right, y + rowHeight, Paint().apply { color = background })
                }
                layouts.forEachIndexed { index, l ->
                    c.save()
                    c.translate(columnLeft(index) + 4f, y + 5f)
                    l.draw(c)
                    c.restore()
                }
                c.drawLine(MARGIN, y + rowHeight, right, y + rowHeight, Paint().apply { color = border; strokeWidth = 0.6f })
                y += rowHeight
            }

            ensureSpace(40f)
            drawRow(headers, headerPaint, headerRowBg)
            if (history.entries.isEmpty()) {
                y = drawParagraph("هنوز سرویس یا تعمیری ثبت نشده است.", cellPaint, y + 8f, width)
                y += 4f
                return
            }
            history.entries.forEachIndexed { index, entry ->
                val beforePage = pageNumber
                val cells = listOf(
                    Jalali.format(entry.date),
                    formatDistance(entry.odometer.value, history.vehicle.distanceUnit),
                    categoryLabel(entry.category),
                    detailText(entry),
                    "${formatMoney(entry.total.minor, entry.total.currency)} ${entry.total.currency}",
                )
                drawRow(cells, cellPaint, if (index % 2 == 1) rowAltBg else null)
                // Repeat the table header after a page break.
                if (pageNumber != beforePage) {
                    drawRow(headers, headerPaint, headerRowBg)
                }
            }
        }

        private fun detailText(entry: ServiceHistoryEntry): String = buildList {
            if (entry.typeNames.isNotEmpty()) add(entry.typeNames.joinToString("، "))
            entry.description?.let { add(it) }
            entry.shopName?.let { add("تعمیرگاه: $it") }
        }.joinToString("\n").ifBlank { "—" }
    }

    internal fun categoryLabel(category: RecordCategory): String = when (category) {
        RecordCategory.SERVICE -> "سرویس"
        RecordCategory.REPAIR -> "تعمیر"
        RecordCategory.UPGRADE -> "ارتقا"
        RecordCategory.OTHER -> "سایر"
    }

    internal fun formatMoney(minor: Long, currency: String): String {
        val digits = CurrencyMinorDigits.of(currency)
        return persianDecimal(BigDecimal(minor).movePointLeft(digits), minFraction = digits, maxFraction = digits)
    }

    internal fun formatDistance(metres: Long, unit: DistanceUnit): String {
        val value = ca.cyberengma.openodo.core.units.Metres(metres).to(unit)
        return "${persianDecimal(value, minFraction = 0, maxFraction = 1)} ${distanceUnitLabel(unit)}"
    }

    private fun distanceUnitLabel(unit: DistanceUnit): String = when (unit) {
        DistanceUnit.METRES -> "متر"
        DistanceUnit.KILOMETRES -> "کیلومتر"
        DistanceUnit.MILES -> "مایل"
    }

    internal fun persianDigits(text: String): String = buildString(text.length) {
        for (ch in text) append(if (ch in '0'..'9') '۰' + (ch - '0') else ch)
    }

    internal fun persianDecimal(value: BigDecimal, minFraction: Int, maxFraction: Int): String {
        val rounded = value.setScale(maxFraction, RoundingMode.HALF_EVEN)
        val scaled = if (minFraction > 0) rounded.setScale(minFraction, RoundingMode.HALF_EVEN) else rounded.stripTrailingZeros()
        val plain = scaled.toPlainString()
        val negative = plain.startsWith("-")
        val abs = if (negative) plain.substring(1) else plain
        val dot = abs.indexOf('.')
        val intPart = if (dot >= 0) abs.substring(0, dot) else abs
        val fracPart = if (dot >= 0) abs.substring(dot + 1) else ""
        val grouped = buildString {
            val rev = intPart.reversed()
            for (i in rev.indices) {
                if (i > 0 && i % 3 == 0) append('٬')
                append(rev[i])
            }
        }.reversed()
        val body = if (fracPart.isNotEmpty()) "$grouped٫$fracPart" else grouped
        return persianDigits(if (negative) "-$body" else body)
    }
}

package app.kairo.ui.finance

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import app.kairo.R
import app.kairo.data.db.TxKind
import app.kairo.data.money.Money
import app.kairo.ui.theme.KairoLightColorTokens
import java.io.OutputStream
import java.time.format.DateTimeFormatter

/**
 * The report as an A4 PDF, drawn with Android's own [PdfDocument] (points, 72 per inch). Always on
 * white for print: totals, statistics, month by month, categories, then every transaction.
 */
internal class ReportPdf(private val r: ReportExport, res: Resources) {
    // The app's own font: some phones' system font is a whole CJK set, which made the file 11 MB.
    private val regular = face(res, 400)
    private val medium = face(res, 600)
    private val doc = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var n = 0
    private var y = 0f
    private val canvas: Canvas get() = page!!.canvas

    // No "tnum" (the one exception to rule 8) and no joined letters: PdfDocument writes those shapes
    // without their characters, so numbers and words like "Gifts" couldn't be copied or searched.
    private fun paint(size: Float, color: Int = Ink, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color; typeface = if (bold) medium else regular
        fontFeatureSettings = "'liga' 0, 'clig' 0, 'dlig' 0"
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = paint(10f); private val bodyBold = paint(10f, bold = true)
    private val small = paint(9f, Muted); private val head = paint(14f, Teal, bold = true)

    fun write(out: OutputStream) {
        try {
            newPage()
            text("Kairo report", Left, paint(24f, bold = true)); y += 20f
            text(fullSpan(r.start, r.end), Left, paint(12f)); y += 15f
            wrapped(r.scope, small); y += 18f
            totals(); stats()
            section("Month by month") { months() }
            if (r.expenseCats.isNotEmpty()) section("Expenses by category") { categories(r.expenseCats, r.expense) }
            if (r.incomeCats.isNotEmpty()) section("Income by category") { categories(r.incomeCats, r.income) }
            if (r.rows.isNotEmpty()) section("Transactions") { transactions() }
            endPage()
            doc.writeTo(out)
        } finally { doc.close() }
    }

    private fun newPage() { n++; page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, n).create()); y = 64f }
    private fun endPage() {
        val p = page ?: return
        val s = "$n"; canvas.drawText(s, Right - small.measureText(s), 818f, small)
        doc.finishPage(p); page = null
    }
    /** Starts a new page when [h] points don't fit; true when it did. */
    private fun room(h: Float): Boolean = if (y + h > Bottom) { endPage(); newPage(); true } else false

    private fun text(s: String, x: Float, p: TextPaint, max: Float = Float.MAX_VALUE) {
        val t = if (max == Float.MAX_VALUE) s else TextUtils.ellipsize(s, p, max, TextUtils.TruncateAt.END).toString()
        canvas.drawText(t, x, y, p)
    }
    /** Over as many lines as it needs: which accounts, categories and tags are in must never be cut off. */
    private fun wrapped(s: String, p: TextPaint) {
        var rest = s
        while (true) {
            val fit = p.breakText(rest, true, Right - Left, null)
            if (fit >= rest.length) { text(rest, Left, p); return }
            val at = rest.lastIndexOf(' ', fit).takeIf { it > 0 } ?: fit.coerceAtLeast(1)
            text(rest.take(at), Left, p); y += 13f; room(20f)
            rest = rest.drop(at).trimStart()
        }
    }
    private fun right(s: String, x: Float, p: TextPaint) = canvas.drawText(s, x - p.measureText(s), y, p)
    private fun line() { fill.color = Line; canvas.drawRect(Left, y + 6f, Right, y + 6.6f, fill) }

    private fun section(name: String, content: () -> Unit) { y += 30f; room(70f); text(name, Left, head); y += 20f; content() }

    private fun totals() {
        val tiles = listOfNotNull(
            if (r.hasIncome) Triple("Total income", Money.format(r.income), Green) else null,
            if (r.hasExpense) Triple("Total expenses", Money.format(r.expense), Ink) else null,
            if (r.both) Triple("Net", Money.format(r.income - r.expense, sign = true), if (r.income < r.expense) Red else Green) else null,
        )
        val gap = 10f; val w = (Right - Left - gap * 2) / 3
        tiles.forEachIndexed { i, (label, value, color) ->
            val x = Left + i * (w + gap)
            fill.color = Tile; canvas.drawRoundRect(RectF(x, y, x + w, y + 60f), 16f, 16f, fill)
            canvas.drawText(label, x + 14f, y + 22f, small)
            val p = paint(17f, color, bold = true)
            while (p.measureText(value) > w - 28f && p.textSize > 9f) p.textSize -= 0.5f
            canvas.drawText(value, x + 14f, y + 44f, p)
        }
        y += 84f
    }

    private fun stats() {
        fun stat(k: String, v: String) { text(k, Left, small); val w = bodyBold; val t = TextUtils.ellipsize(v, w, 340f, TextUtils.TruncateAt.END).toString(); right(t, Right, w); line(); y += 20f }
        stat("Transactions", "${r.rows.size}" + if (r.both) " (${r.incomeCount} income, ${r.expenseCount} expense)" else "")
        if (r.hasIncome) stat("Average income a month", Money.format(r.monthlyIncome))
        if (r.hasExpense) stat("Average expenses a month", Money.format(r.monthlyExpense))
        r.biggest?.let { stat("Biggest expense", "${r.title(it)}, ${it.date.format(Day)} · ${Money.format(it.amountPaise)}") }
        y -= 20f
    }

    private fun table(cols: List<Pair<String, Float>>) { text(cols[0].first, Left, small); cols.drop(1).forEach { (s, x) -> right(s, x, small) }; line(); y += 20f }

    private fun months() {
        val cols = listOfNotNull("Month" to Left, "Transactions" to 220f, if (r.hasIncome) "Income" to 330f else null, if (r.hasExpense) "Expenses" to 440f else null, if (r.both) "Net" to Right else null)
        table(cols)
        r.months.forEach { m ->
            if (room(20f)) table(cols)
            text(m.month.format(Month), Left, body); right("${m.count}", 220f, body)
            if (r.hasIncome) right(Money.format(m.income), 330f, body)
            if (r.hasExpense) right(Money.format(m.expense), 440f, body)
            if (r.both) right(Money.format(m.income - m.expense, sign = true), Right, bodyBold)
            line(); y += 20f
        }
        y -= 20f
    }

    private fun categories(l: List<CatShare>, total: Long) {
        val cols = listOf("Category" to Left, "Transactions" to 400f, "Share" to 450f, "Amount" to Right)
        table(cols)
        val top = l.maxOf { it.paise }.coerceAtLeast(1)   // the longest bar is the biggest category, as on screen
        l.forEach { s ->
            if (room(22f)) table(cols)
            text(s.cat?.name ?: "No category", Left, body, 130f)
            fill.color = Tile; canvas.drawRoundRect(RectF(190f, y - 7f, 330f, y + 1f), 4f, 4f, fill)
            fill.color = s.cat?.let { KairoLightColorTokens.accent(it.color).toArgb() } ?: Muted
            canvas.drawRoundRect(RectF(190f, y - 7f, 190f + (140f * s.paise / top).coerceAtLeast(8f), y + 1f), 4f, 4f, fill)
            right("${s.count}", 400f, body); right(percent(s.paise, total), 450f, body); right(Money.format(s.paise), Right, bodyBold)
            line(); y += 22f
        }
        y -= 22f
    }

    private fun transactions() {
        fun header() { text("Date", Left, small); text("Title", 112f, small); text("Category", 270f, small); text("Account", 370f, small); right("Amount", Right, small); line(); y += 20f }
        header()
        val green = paint(10f, Green, bold = true)
        r.rows.forEach { t ->
            if (room(20f)) header()
            val income = t.kind == TxKind.Income
            text(t.date.format(Day), Left, body); text(r.title(t), 112f, body, 150f); text(r.category(t), 270f, body, 92f); text(r.account(t), 370f, body, 80f)
            right(Money.format(if (income) t.amountPaise else -t.amountPaise, sign = true), Right, if (income) green else bodyBold)
            line(); y += 20f
        }
    }

    private companion object {
        fun face(res: Resources, weight: Int): Typeface = Typeface.CustomFallbackBuilder(
            FontFamily.Builder(Font.Builder(res, R.font.google_sans_flex).setFontVariationSettings("'wght' $weight").build()).build(),
        ).setSystemFallback("sans-serif").build()
        const val Left = 40f; const val Right = 555f; const val Bottom = 790f
        const val Ink = 0xFF1B1B1B.toInt(); const val Muted = 0xFF5F6368.toInt(); const val Teal = 0xFF00666A.toInt()
        const val Green = 0xFF146C2E.toInt(); const val Red = 0xFFB3261E.toInt(); const val Tile = 0xFFF1F3F6.toInt(); const val Line = 0xFFE1E3E6.toInt()
        val Day: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
        val Month: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
    }
}

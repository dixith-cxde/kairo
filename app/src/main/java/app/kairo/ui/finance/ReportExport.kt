package app.kairo.ui.finance

import app.kairo.data.db.AccountEntity
import app.kairo.data.db.CategoryEntity
import app.kairo.data.db.TransactionEntity
import app.kairo.data.db.TxKind
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Everything an exported report holds, for the same period, accounts, categories and tags as the
 * one on screen. It covers income and spending together; with categories picked (they belong to one
 * side) only that side, so a net of unrelated numbers never appears. Transfers are left out.
 */
internal class ReportExport(
    q: ReportQuery, txs: List<TransactionEntity>, accounts: List<AccountEntity>, private val cats: List<CategoryEntity>,
) {
    val scope: String = q.scope(accounts, cats, names = true)
    val start: LocalDate = q.range().first
    val end: LocalDate = q.range().second
    val hasIncome = q.categories.isEmpty() || q.income
    val hasExpense = q.categories.isEmpty() || !q.income
    val both = hasIncome && hasExpense
    private val inRows = if (hasIncome) q.covered(txs, TxKind.Income) else emptyList()
    private val outRows = if (hasExpense) q.covered(txs, TxKind.Expense) else emptyList()
    val income = inRows.sumOf { it.amountPaise }
    val expense = outRows.sumOf { it.amountPaise }
    val rows = (inRows + outRows).sortedWith(compareByDescending<TransactionEntity> { it.date }.thenByDescending { it.time })
    // Months from the first transaction on, as on screen.
    private val first = txs.filter { it.kind != TxKind.Transfer }.minOfOrNull { YearMonth.from(it.date) }
    val months = byMonth(rows, start, end).filter { m -> first == null || m.month >= first }
    val incomeCats = byCategory(inRows, cats)
    val expenseCats = byCategory(outRows, cats)
    val incomeCount = inRows.size
    val expenseCount = outRows.size
    val biggest = outRows.maxByOrNull { it.amountPaise }
    private val used = months.size
    val monthlyExpense = if (used == 0) 0 else expense / used
    val monthlyIncome = if (used == 0) 0 else income / used

    private val accMap = accounts.associateBy { it.id }
    private val catMap = cats.associateBy { it.id }
    fun title(t: TransactionEntity) = t.note.ifBlank { category(t) }
    fun category(t: TransactionEntity) = t.categoryId?.let { catMap[it]?.name } ?: "No category"
    fun account(t: TransactionEntity) = accMap[t.accountId]?.name.orEmpty()

    /** The report as one CSV: a summary, months, categories, then every transaction. */
    fun csv(): String = buildString {
        fun line(vararg f: Any) { append(f.joinToString(",") { if (it is String) cell(it) else it.toString() }).append("\r\n") }
        append('\uFEFF') // so Excel reads it as UTF-8
        line("Kairo report"); line("Period", start.toString(), end.toString()); line("Covers", scope); line("Currency", "INR")
        line(); line("Summary")
        if (hasIncome) line("Total income", Rs(income))
        if (hasExpense) line("Total expenses", Rs(expense))
        if (both) line("Net", Rs(income - expense))
        line("Transactions", rows.size)
        if (hasIncome) line("Income transactions", incomeCount)
        if (hasExpense) line("Expense transactions", expenseCount)
        if (hasIncome) line("Average income a month", Rs(monthlyIncome))
        if (hasExpense) line("Average expenses a month", Rs(monthlyExpense))
        biggest?.let { line("Biggest expense", Rs(it.amountPaise), title(it), it.date.toString()) }
        line(); line("Month by month"); line("Month", "Income", "Expenses", "Net", "Transactions")
        months.forEach { line(it.month.toString(), Rs(it.income), Rs(it.expense), Rs(it.income - it.expense), it.count) }
        fun cats(name: String, l: List<CatShare>, total: Long) {
            if (l.isEmpty()) return
            line(); line(name); line("Category", "Amount", "Share %", "Transactions")
            l.forEach { line(it.cat?.name ?: "No category", Rs(it.paise), String.format(java.util.Locale.ROOT, "%.1f", it.paise * 100.0 / total.coerceAtLeast(1)).toBigDecimal(), it.count) }
        }
        cats("Expenses by category", expenseCats, expense)
        cats("Income by category", incomeCats, income)
        line(); line("Transactions"); line("Date", "Time", "Type", "Title", "Category", "Account", "Amount", "Tags", "Description")
        rows.forEach { t ->
            line(t.date.toString(), t.time?.format(Hm).orEmpty(), t.kind.name, t.note, category(t), account(t),
                Rs(if (t.kind == TxKind.Expense) -t.amountPaise else t.amountPaise), t.tags, t.description)
        }
    }

    /** Paise as plain rupees ("-1234.50"), no float maths. */
    private class Rs(val paise: Long) {
        override fun toString() = java.math.BigDecimal.valueOf(paise, 2).toPlainString()
    }

    /** Quoted when needed; text that a spreadsheet would run as a formula gets a leading '. */
    private fun cell(s: String): String {
        val safe = if (s.isNotEmpty() && s[0] in "=+-@") "'$s" else s
        return if (safe.any { it in ",\"\r\n" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private companion object { val Hm: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm") }
}

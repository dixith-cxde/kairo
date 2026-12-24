package app.kairo.ui.finance

import app.kairo.data.db.CategoryEntity
import app.kairo.data.db.TransactionEntity
import app.kairo.data.db.TxKind
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** One category's part of a total; [cat] null = no category. */
internal class CatShare(val cat: CategoryEntity?, val paise: Long, val count: Int)

/** One month of the export: transfers are never counted. */
internal class MonthLine(val month: YearMonth, val income: Long, val expense: Long, val count: Int)

/** The transactions of one [kind] a report covers. */
internal fun ReportQuery.covered(txs: List<TransactionEntity>, kind: TxKind): List<TransactionEntity> {
    val (start, end) = range()
    return txs.filter { t ->
        t.kind == kind && !t.date.isBefore(start) && !t.date.isAfter(end) &&
            (accounts.isEmpty() || t.accountId in accounts) && (categories.isEmpty() || t.categoryId in categories) &&
            (tags.isEmpty() || tags.any { tg -> "#$tg" in t.tags.split(' ') })
    }
}

internal fun byCategory(rows: List<TransactionEntity>, cats: List<CategoryEntity>): List<CatShare> {
    val map = cats.associateBy { it.id }
    return rows.groupBy { it.categoryId?.let(map::get) }.map { (c, l) -> CatShare(c, l.sumOf { it.amountPaise }, l.size) }.sortedByDescending { it.paise }
}

/** Every month of the range, empty ones too, so gaps show. */
internal fun byMonth(rows: List<TransactionEntity>, start: LocalDate, end: LocalDate): List<MonthLine> {
    val g = rows.groupBy { YearMonth.from(it.date) }
    return generateSequence(YearMonth.from(start)) { it.plusMonths(1) }.takeWhile { !it.isAfter(YearMonth.from(end)) }.map { m ->
        val l = g[m].orEmpty()
        MonthLine(m, l.filter { it.kind == TxKind.Income }.sumOf { it.amountPaise }, l.filter { it.kind == TxKind.Expense }.sumOf { it.amountPaise }, l.size)
    }.toList()
}

/** "day" up to a month, "week" up to a quarter, else "month". */
internal fun bucketUnit(start: LocalDate, end: LocalDate): String {
    val days = ChronoUnit.DAYS.between(start, end) + 1
    return when { days <= 31 -> "day"; days <= 92 -> "week"; else -> "month" }
}

/** Day, week (Monday) or month buckets across the range, summed by [sum]. */
internal fun buckets(start: LocalDate, end: LocalDate, unit: String, sum: (LocalDate, LocalDate) -> Long): List<Bucket> = when (unit) {
    "day" -> generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }
        .map { d -> Bucket("${d.dayOfMonth}", d.format(DateTimeFormatter.ofPattern("EEE d MMM")), sum(d, d)) }.toList()
    "week" -> generateSequence(start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }.takeWhile { !it.isAfter(end) }
        .map { w -> Bucket(w.format(DateTimeFormatter.ofPattern("d/M")), "Week of " + w.format(DateTimeFormatter.ofPattern("d MMM")), sum(maxOf(w, start), minOf(w.plusDays(6), end))) }.toList()
    else -> generateSequence(YearMonth.from(start)) { it.plusMonths(1) }.takeWhile { !it.isAfter(YearMonth.from(end)) }
        .map { m -> Bucket(m.format(DateTimeFormatter.ofPattern("MMM")), m.format(DateTimeFormatter.ofPattern("MMM yyyy")), sum(maxOf(m.atDay(1), start), minOf(m.atEndOfMonth(), end))) }.toList()
}

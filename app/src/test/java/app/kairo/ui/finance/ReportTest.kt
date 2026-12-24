package app.kairo.ui.finance

import app.kairo.data.db.AccountEntity
import app.kairo.data.db.AccountType
import app.kairo.data.db.CategoryEntity
import app.kairo.data.db.TransactionEntity
import app.kairo.data.db.TxKind
import app.kairo.data.model.ListColor
import app.kairo.data.model.ListShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The report's money maths: what is counted, how it adds up, and what an exported file says. */
class ReportTest {
    private val bank = AccountEntity(1, "Bank", AccountType.entries[0], ListColor.Green)
    private val cash = AccountEntity(2, "Cash", AccountType.entries[0], ListColor.Teal)
    private val food = CategoryEntity(10, "Food", "x", ListColor.Coral, ListShape.entries[0])
    private val fuel = CategoryEntity(11, "Fuel", "x", ListColor.Amber, ListShape.entries[0])
    private val salary = CategoryEntity(12, "Salary", "x", ListColor.Green, ListShape.entries[0], income = true)
    private val accounts = listOf(bank, cash)
    private val cats = listOf(food, fuel, salary)

    private fun day(s: String) = LocalDate.parse(s)
    private fun tx(date: String, paise: Long, cat: Long? = 10, kind: TxKind = TxKind.Expense, acc: Long = 1, tags: String = "", note: String = "") =
        TransactionEntity(accountId = acc, kind = kind, amountPaise = paise, categoryId = cat, date = day(date), note = note, tags = tags)

    private val txs = listOf(
        tx("2026-01-31", 99_00),                                        // the day before the range
        tx("2026-02-01", 100_50, note = "Lunch, \"big\"", tags = "#trip"), // first day
        tx("2026-02-10", 200_00, cat = 11, acc = 2, tags = "#trip #car"),
        tx("2026-03-31", 300_25),                                       // last day
        tx("2026-04-01", 77_00),                                        // the day after
        tx("2026-03-05", 5_000_00, cat = 12, kind = TxKind.Income),
        tx("2026-03-06", -400_00, cat = null, kind = TxKind.Transfer), tx("2026-03-06", 400_00, cat = null, kind = TxKind.Transfer, acc = 2),
    )
    private val q = ReportQuery(period = Period.Custom, from = day("2026-02-01"), to = day("2026-03-31"))
    private fun export(q: ReportQuery = this.q, txs: List<TransactionEntity> = this.txs) = ReportExport(q, txs, accounts, cats)

    @Test fun totalsCountBothEndDaysAndLeaveTransfersOut() {
        val r = export()
        assertEquals(600_75L, r.expense); assertEquals(5_000_00L, r.income)
        assertEquals(3, r.expenseCount); assertEquals(1, r.incomeCount)
        assertTrue(r.rows.none { it.kind == TxKind.Transfer })
        assertEquals(300_25L, r.biggest!!.amountPaise)
    }

    @Test fun monthsAndCategoriesAddUpToTheTotals() {
        val r = export()
        assertEquals(listOf(YearMonth.of(2026, 2), YearMonth.of(2026, 3)), r.months.map { it.month })
        assertEquals(listOf(300_50L, 300_25L), r.months.map { it.expense })
        assertEquals(r.income, r.months.sumOf { it.income }); assertEquals(r.rows.size, r.months.sumOf { it.count })
        assertEquals(listOf("Food" to 400_75L, "Fuel" to 200_00L), r.expenseCats.map { it.cat!!.name to it.paise })
        assertEquals(600_75L / 2, r.monthlyExpense)
    }

    @Test fun monthsBeforeTheFirstTransactionDoNotCount() {
        val r = export(q.copy(from = day("2025-06-01")))
        assertEquals(YearMonth.of(2026, 1), r.months.first().month); assertEquals(3, r.months.size)
    }

    @Test fun filtersNarrowTheReport() {
        assertEquals(200_00L, export(q.copy(accounts = setOf(2))).expense)
        assertEquals(300_50L, export(q.copy(tags = setOf("trip"))).expense)
        assertEquals(200_00L, export(q.copy(tags = setOf("car"))).expense)
        assertEquals(0L, export(q.copy(tags = setOf("tri"))).expense) // whole tags only
        val food = export(q.copy(categories = setOf(10)))
        assertEquals(400_75L, food.expense); assertFalse(food.hasIncome); assertFalse(food.both)
    }

    @Test fun theExportNamesEveryFilter() {
        assertEquals("All accounts · all categories", export().scope)
        val r = export(q.copy(accounts = setOf(2), categories = setOf(10, 11), tags = setOf("trip", "car")))
        assertEquals("Cash · Food, Fuel · #car #trip", r.scope)
        assertTrue("Covers,\"Cash · Food, Fuel · #car #trip\"" in r.csv())
    }

    @Test fun csvIsExactQuotedAndSafe() {
        val csv = export(txs = txs + tx("2026-03-01", 1_05, cat = 99, note = "=SUM(A1)")).csv()
        assertTrue("Total expenses,601.80\r\n" in csv); assertTrue("Net,4398.20\r\n" in csv)
        assertTrue("2026-02-01,,Expense,\"Lunch, \"\"big\"\"\",Food,Bank,-100.50,#trip,\r\n" in csv)
        assertTrue("2026-03-01,,Expense,'=SUM(A1),No category,Bank,-1.05,,\r\n" in csv)
    }

    @Test fun anEmptyPeriodIsAllZeros() {
        val r = export(txs = emptyList())
        assertEquals(0L, r.expense); assertEquals(0L, r.monthlyExpense); assertEquals(null, r.biggest)
        assertTrue("Net,0.00" in r.csv())
    }

    @Test fun bucketsCoverTheRangeOnce() {
        for ((from, to, unit) in listOf(Triple("2026-03-01", "2026-03-31", "day"), Triple("2026-02-04", "2026-03-31", "week"), Triple("2025-11-15", "2026-03-31", "month"))) {
            assertEquals(unit, bucketUnit(day(from), day(to)))
            val b = buckets(day(from), day(to), unit) { a, z -> java.time.temporal.ChronoUnit.DAYS.between(a, z) + 1 }
            assertEquals(java.time.temporal.ChronoUnit.DAYS.between(day(from), day(to)) + 1, b.sumOf { it.paise })
        }
    }

    @Test fun percentNeverSaysZeroForSomething() {
        assertEquals("<1%", percent(1, 1000)); assertEquals("0%", percent(0, 1000)); assertEquals("33%", percent(1, 3)); assertEquals("0%", percent(5, 0))
    }

    @Test fun filesAlwaysCarryTheYear() {
        assertEquals("1 Jul 2026 – 24 Dec 2026", fullSpan(day("2026-07-01"), day("2026-12-24")))
    }

    @Test fun filtersSurviveAScreenRebuild() {
        val all = q.copy(income = true, accounts = setOf(1, 2), categories = setOf(12), tags = setOf("trip"))
        val saved = with(ReportQuery.Saver) { androidx.compose.runtime.saveable.SaverScope { true }.save(all) }!!
        assertEquals(all, ReportQuery.Saver.restore(saved))
    }
}

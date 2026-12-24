@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package app.kairo.ui.finance

import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.common.FitText

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.kairo.data.db.AccountEntity
import app.kairo.data.db.CategoryEntity
import app.kairo.ui.calendar.GroupItem
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Period presets (report filters). Custom is any From – To range of days. */
enum class Period(val label: String, val icon: Int) {
    ThisMonth("This month", app.kairo.R.drawable.ic_today), LastMonth("Last month", app.kairo.R.drawable.ic_history),
    Last3("Last 3 months", app.kairo.R.drawable.ic_date_range), Last6("Last 6 months", app.kairo.R.drawable.ic_date_range),
    ThisYear("This year", app.kairo.R.drawable.ic_calendar_month), Custom("Custom", app.kairo.R.drawable.ic_edit),
}

/** What a report covers. Empty sets mean "All". */
data class ReportQuery(
    val income: Boolean = false, val period: Period = Period.Last6,
    val from: LocalDate = LocalDate.now().minusMonths(1).plusDays(1), val to: LocalDate = LocalDate.now(),
    val accounts: Set<Long> = emptySet(), val categories: Set<Long> = emptySet(), val tags: Set<String> = emptySet(),
) {
    /** First and last day the report covers. */
    fun range(today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> = period.range(today, from, to)
    fun title(): String = if (period != Period.Custom) period.label else span(from, to)

    /** "All accounts · 3 categories · #trip": every filter that is on. [names] spells the categories out (exports). */
    fun scope(accs: List<AccountEntity>, cats: List<CategoryEntity>, names: Boolean = false): String = listOfNotNull(
        if (accounts.isEmpty()) "All accounts" else accs.filter { it.id in accounts }.joinToString { it.name },
        when {
            categories.isEmpty() -> "all categories"
            names -> cats.filter { it.id in categories }.joinToString { it.name }
            else -> "${categories.size} categor" + if (categories.size == 1) "y" else "ies"
        },
        tags.takeIf { it.isNotEmpty() }?.sorted()?.joinToString(" ") { "#$it" },
    ).joinToString(" · ")

    companion object {
        /** Keeps the filters when Android rebuilds the screen (a rotation, or while a file is being saved). */
        val Saver = listSaver<ReportQuery, Any>(
            save = { listOf(it.income, it.period.name, it.from.toString(), it.to.toString(), it.accounts.toLongArray(), it.categories.toLongArray(), ArrayList(it.tags)) },
            restore = { l ->
                @Suppress("UNCHECKED_CAST")
                ReportQuery(l[0] as Boolean, Period.valueOf(l[1] as String), LocalDate.parse(l[2] as String), LocalDate.parse(l[3] as String),
                    (l[4] as LongArray).toSet(), (l[5] as LongArray).toSet(), (l[6] as List<String>).toSet())
            },
        )
    }
}

/** A preset's days; Custom uses [from]–[to], never past today. */
fun Period.range(today: LocalDate, from: LocalDate, to: LocalDate): Pair<LocalDate, LocalDate> {
    val now = YearMonth.from(today)
    return when (this) {
        Period.ThisMonth -> now.atDay(1) to today
        Period.LastMonth -> now.minusMonths(1).let { it.atDay(1) to it.atEndOfMonth() }
        Period.Last3 -> now.minusMonths(2).atDay(1) to today
        Period.Last6 -> now.minusMonths(5).atDay(1) to today
        Period.ThisYear -> today.withDayOfYear(1) to today
        Period.Custom -> from to minOf(to, today)
    }
}

/** "3 Oct 2026 – 19 Dec 2026": always with years, for a file kept long after. */
internal fun fullSpan(a: LocalDate, b: LocalDate): String = if (a == b) a.format(DMonY) else a.format(DMonY) + " – " + b.format(DMonY)

/** "3 – 19 Dec", "3 Oct – 19 Dec", "3 Oct 2025 – 19 Dec 2026": only as much as needed. */
fun span(a: LocalDate, b: LocalDate): String = when {
    a == b -> a.format(DMonY)
    a.year != b.year -> a.format(DMonY) + " – " + b.format(DMonY)
    a.month == b.month -> "${a.dayOfMonth} – " + b.format(DMon)
    else -> a.format(DMon) + " – " + b.format(DMon)
}

private val DMon = DateTimeFormatter.ofPattern("d MMM")
private val DMonY = DateTimeFormatter.ofPattern("d MMM yyyy")

/** Show: Spending | Income (the shared Expressive connected group). */
@Composable
internal fun ShowGroup(income: Boolean, onPick: (Boolean) -> Unit) {
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    ExpressiveGroup(
        listOf(false, true), { it == income }, onPick,
        height = 44.dp,
        colors = ToggleButtonDefaults.colors(containerColor = k.chip, contentColor = c.onSurfaceVariant, checkedContainerColor = c.primary, checkedContentColor = c.onPrimary),
        contentPadding = ToggleButtonDefaults.contentPaddingFor(ToggleButtonDefaults.MinHeight),
    ) { v, _ -> FitText(if (v) "Income" else "Spending", style = MaterialTheme.typography.labelLarge) }
}

/** Toggle one id in a set; picking every one means All (an empty set). */
internal fun <T> Set<T>.flip(x: T, all: Int): Set<T> = (if (x in this) this - x else this + x).let { if (it.size >= all) emptySet() else it }

@Composable
internal fun ColumnGap() = Column(Modifier.height(8.dp)) {}

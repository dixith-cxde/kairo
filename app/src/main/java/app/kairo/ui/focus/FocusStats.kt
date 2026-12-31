@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.focus.FocusSessionEntity
import app.kairo.focus.OUT_DONE
import app.kairo.focus.OUT_GAVE_UP
import app.kairo.focus.OUT_STOPPED
import app.kairo.ui.common.ConnectedGroup
import app.kairo.ui.common.FitText
import app.kairo.ui.theme.KairoTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val zone get() = ZoneId.systemDefault()
fun FocusSessionEntity.day(): LocalDate = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()

enum class StatsRange(val shortLabel: String, val title: String) {
    Week("Week", "This week"),
    Month("Month", "This month"),
    Year("Year", "This year"),
    All("All", "All time"),
}

/**
 * Focus stats supporting **This week · This month · This year · All time** with Today Focus/Break
 * cards, range chart, Focus–Break ratio, 4-bucket Focus breakdown, month calendar, year heatmap,
 * 24-hour dial, By item filter, and session history. Uses Kairo's darker dynamic `bg` and plain `onSurface` heading.
 */
@Composable
fun FocusStatsPage(app: KairoApplication, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }
    val all by remember { app.database.focus().sessionsSince(0L) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by app.focus.settings.collectAsStateWithLifecycle()
    val items = rememberFocusItems(app)
    var range by rememberSaveable { mutableStateOf(StatsRange.Week) }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<FocusSessionEntity?>(null) }

    val start: LocalDate = when (range) {
        StatsRange.Week -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        StatsRange.Month -> today.withDayOfMonth(1)
        StatsRange.Year -> today.withDayOfYear(1)
        StatsRange.All -> all.minOfOrNull { it.day() } ?: today.withDayOfYear(1)
    }

    val allFocus = remember(all) { all.filter { !it.isBreak } }
    val inRange = remember(all, start, today) { all.filter { !it.day().isBefore(start) && !it.day().isAfter(today) } }
    val focusRows = remember(inRange) { inRange.filter { !it.isBreak } }
    val breakRows = remember(inRange) { inRange.filter { it.isBreak } }

    val todayFocusMin = remember(all) { all.filter { it.counted && it.day() == today }.sumOf { it.minutes } }
    val todayBreakMin = remember(all) { all.filter { it.isBreak && it.day() == today }.sumOf { it.minutes } }
    val minutesByDate = remember(allFocus) {
        allFocus.filter { it.counted }.groupBy { it.day() }.mapValues { (_, xs) -> xs.sumOf { it.minutes } }
    }

    val (buckets, chartGoal, defaultPick) = remember(range, focusRows, start, today, prefs.goalMin) {
        when (range) {
            StatsRange.Week -> {
                val list = (0 until 7).map { i ->
                    val d = start.plusDays(i.toLong())
                    val m = focusRows.filter { it.counted && it.day() == d }.sumOf { it.minutes }
                    ChartBucket(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), dayTitle(d, today), m)
                }
                Triple(list, prefs.goalMin, (today.toEpochDay() - start.toEpochDay()).toInt().coerceIn(0, 6))
            }
            StatsRange.Month -> {
                val len = today.lengthOfMonth()
                val list = (0 until len).map { i ->
                    val d = start.plusDays(i.toLong())
                    val m = focusRows.filter { it.counted && it.day() == d }.sumOf { it.minutes }
                    ChartBucket("${d.dayOfMonth}", dayTitle(d, today), m)
                }
                Triple(list, prefs.goalMin, (today.dayOfMonth - 1).coerceIn(0, len - 1))
            }
            StatsRange.Year -> {
                val year = today.year
                val list = (1..12).map { month ->
                    val ym = YearMonth.of(year, month)
                    val m = focusRows.filter { it.counted && YearMonth.from(it.day()) == ym }.sumOf { it.minutes }
                    val lbl = ym.month.getDisplayName(TextStyle.NARROW, Locale.getDefault())
                    ChartBucket(lbl, ym.format(DateTimeFormatter.ofPattern("MMMM yyyy")), m)
                }
                Triple(list, null, (today.monthValue - 1).coerceIn(0, 11))
            }
            StatsRange.All -> {
                val firstYm = YearMonth.from(start)
                val lastYm = YearMonth.from(today)
                val months = mutableListOf<YearMonth>()
                var cur = firstYm
                while (!cur.isAfter(lastYm)) {
                    months.add(cur)
                    cur = cur.plusMonths(1)
                }
                val list = if (months.size > 24) {
                    (start.year..today.year).map { y ->
                        val m = focusRows.filter { it.counted && it.day().year == y }.sumOf { it.minutes }
                        ChartBucket("$y", "$y", m)
                    }
                } else {
                    months.map { ym ->
                        val m = focusRows.filter { it.counted && YearMonth.from(it.day()) == ym }.sumOf { it.minutes }
                        ChartBucket(
                            ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(1),
                            ym.format(DateTimeFormatter.ofPattern("MMM yyyy")),
                            m,
                        )
                    }
                }
                Triple(list, null, list.lastIndex.coerceAtLeast(0))
            }
        }
    }

    val pick = picked ?: defaultPick
    val totalFocusMin = remember(focusRows) { focusRows.filter { it.counted }.sumOf { it.minutes } }
    val totalBreakMin = remember(breakRows) { breakRows.sumOf { it.minutes } }
    val activeDays = remember(focusRows) { focusRows.filter { it.counted }.map { it.day() }.distinct().size }
    val chartSub = remember(range, focusRows, activeDays, prefs.goalMin, start, today) {
        val sessText = "${focusRows.size} ${if (focusRows.size == 1) "session" else "sessions"}"
        when (range) {
            StatsRange.Week, StatsRange.Month -> {
                val goalDays = (0..today.toEpochDay() - start.toEpochDay()).count { off ->
                    (minutesByDate[start.plusDays(off)] ?: 0) >= prefs.goalMin
                }
                val span = (today.toEpochDay() - start.toEpochDay() + 1).toInt().coerceAtLeast(1)
                "$sessText · goal met on $goalDays of $span days"
            }
            StatsRange.Year, StatsRange.All -> {
                val avg = if (activeDays > 0) totalFocusMin / activeDays else 0
                "$sessText · $activeDays active days · avg ${minShort(avg)}/day"
            }
        }
    }

    val streak = remember(minutesByDate, today) {
        var n = 0; var d = today
        while ((minutesByDate[d] ?: 0) > 0) { n++; d = d.minusDays(1) }
        if (n == 0) {
            d = today.minusDays(1)
            while ((minutesByDate[d] ?: 0) > 0) { n++; d = d.minusDays(1) }
        }
        n
    }
    val hours = remember(focusRows) {
        (0 until 12).map { b -> focusRows.filter { it.counted && Instant.ofEpochMilli(it.startedAt).atZone(zone).hour / 2 == b }.sumOf { it.minutes } }
    }
    val quarters = remember(focusRows) {
        (0 until 4).map { q -> focusRows.filter { it.counted && Instant.ofEpochMilli(it.startedAt).atZone(zone).hour / 6 == q }.sumOf { it.minutes } }
    }
    val byItem = remember(focusRows) {
        focusRows.filter { it.counted }.groupBy { keyOf(it.taskId, it.habitId, it.eventId) }
            .map { (k, xs) -> Triple(k, xs.sumOf { it.minutes }, xs) }.sortedByDescending { it.second }.take(6)
    }
    val history = remember(focusRows, filter) {
        focusRows.filter { filter == null || keyOf(it.taskId, it.habitId, it.eventId) == filter }.take(50).groupBy { it.day() }
    }

    CompositionLocalProvider(LocalContentColor provides c.onSurface) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(KairoTheme.colors.bg)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = FocusCherry.ScreenPad, end = FocusCherry.ScreenPad, bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "top") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                ) {
                    IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(painterResource(R.drawable.ic_arrow_back), "Back")
                    }
                    Column(Modifier.padding(start = 4.dp)) {
                        Text(range.title, style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                        FitText(
                            "Focus stats",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = c.onSurface,
                        )
                    }
                }
            }
            item(key = "today") {
                Row(
                    Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Tile(
                        icon = R.drawable.ic_timer_filled,
                        tint = c.onPrimaryContainer,
                        value = minShort(todayFocusMin),
                        label = "Focus today",
                        modifier = Modifier.weight(1f),
                        containerColor = c.primaryContainer,
                        contentColor = c.onPrimaryContainer,
                    )
                    Tile(
                        icon = R.drawable.ic_local_cafe,
                        tint = c.onTertiaryContainer,
                        value = minShort(todayBreakMin),
                        label = "Break today",
                        modifier = Modifier.weight(1f),
                        containerColor = c.tertiaryContainer,
                        contentColor = c.onTertiaryContainer,
                    )
                }
            }
            item(key = "range") {
                ConnectedGroup(
                    StatsRange.entries,
                    range,
                    { it.shortLabel },
                    Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(bottom = 14.dp),
                ) { range = it; picked = null }
            }
            item(key = "hero") {
                RangeChartCard(
                    label = range.title,
                    total = totalFocusMin,
                    sub = chartSub,
                    buckets = buckets,
                    goal = chartGoal,
                    picked = pick,
                    onPick = { picked = it },
                )
            }
            item(key = "tiles") {
                Row(
                    Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Tile(
                        icon = R.drawable.ic_celebration,
                        tint = c.onPrimaryContainer,
                        value = "${focusRows.count { it.outcome == OUT_DONE }}",
                        label = "Finished",
                        modifier = Modifier.weight(1f),
                        containerColor = c.primaryContainer,
                        contentColor = c.onPrimaryContainer,
                    )
                    Tile(
                        icon = R.drawable.ic_stop_circle,
                        tint = c.onTertiaryContainer,
                        value = "${focusRows.count { it.outcome == OUT_STOPPED }}",
                        label = "Stopped early",
                        modifier = Modifier.weight(1f),
                        containerColor = c.tertiaryContainer,
                        contentColor = c.onTertiaryContainer,
                    )
                    Tile(
                        icon = R.drawable.ic_flag,
                        tint = c.onErrorContainer,
                        value = "${focusRows.count { it.outcome == OUT_GAVE_UP }}",
                        label = "Gave up",
                        modifier = Modifier.weight(1f),
                        containerColor = c.errorContainer,
                        contentColor = c.onErrorContainer,
                    )
                }
            }
            if (totalFocusMin + totalBreakMin > 0) {
                item(key = "ratio") {
                    Column(Modifier.padding(bottom = 12.dp)) { FocusBreakRatioCard(totalFocusMin, totalBreakMin) }
                }
            }
            item(key = "breakdown") {
                Column(Modifier.padding(bottom = 12.dp)) { FocusBreakdownCard(quarters) }
            }
            if (range == StatsRange.Month) {
                item(key = "calendar") {
                    Column(Modifier.padding(bottom = 12.dp)) { FocusMonthCalendarCard(today.withDayOfMonth(1), minutesByDate) }
                }
            }
            if (range == StatsRange.Year || range == StatsRange.All) {
                item(key = "heatmap") {
                    Column(Modifier.padding(bottom = 12.dp)) { FocusYearHeatmapCard(minutesByDate) }
                }
            }
            item(key = "when") {
                WhenCard(hours, streak, focusRows.filter { it.counted }.maxOfOrNull { it.minutes } ?: 0)
            }
            if (byItem.isNotEmpty()) {
                item(key = "byh") { Header("By item") }
                item(key = "bystack") {
                    StackedItemBar(
                        weights = byItem.map { it.second.toFloat() },
                        modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(bottom = 10.dp),
                    )
                }
                byItem.forEachIndexed { i, (k, min, xs) ->
                    item(key = "bi:$k") {
                        Column(Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth()) {
                            ItemBar(items.of(xs.first()), min, xs.size, min / byItem.first().second.toFloat(), i, byItem.size, filter == k) {
                                filter = if (filter == k) null else k
                            }
                        }
                    }
                }
            }
            item(key = "hh") { Header("History") }
            if (filter != null) {
                item(key = "chip") {
                    Row(Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth()) {
                        FilterChipRow(items.of(filter!!)) { filter = null }
                    }
                }
            }
            history.forEach { (d, rows) ->
                item(key = "d:$d") {
                    Row(Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(start = 6.dp, top = 12.dp, bottom = 8.dp)) {
                        Text(dayTitle(d, today), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(
                            minText(rows.filter { it.counted }.sumOf { it.minutes }),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = c.onSurfaceVariant,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                }
                rows.forEachIndexed { i, x ->
                    item(key = "s:${x.id}") {
                        Column(Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth()) {
                            SessionRow(items.of(x), x, i, rows.size) { open = x }
                            if (i < rows.lastIndex) Spacer(Modifier.height(FocusCherry.SegmentGap))
                        }
                    }
                }
            }
            if (history.isEmpty()) {
                item(key = "empty") {
                    FocusCardItem(0, 1, Modifier.widthIn(max = FocusCherry.PaneMaxWidth).padding(top = 8.dp)) {
                        Text(
                            "No focus sessions yet",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
    open?.let { x -> SessionSheet(app, x, items.of(x), today, onDismiss = { open = null }, onAgain = onBack) }
}

@Composable
private fun Header(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(start = 6.dp, top = 20.dp, bottom = 8.dp),
)

fun dayTitle(d: LocalDate, today: LocalDate): String = when (d) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> d.format(DateTimeFormatter.ofPattern("EEEE, d MMM"))
}

private val hm = DateTimeFormatter.ofPattern("h:mm a")
fun at(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(hm)

fun sessionMeta(x: FocusSessionEntity): String {
    val end = x.startedAt + x.minutes * 60_000L + x.pausedMs
    return at(x.startedAt) + " – " + at(end) + if (x.pauseList.isNotEmpty()) " · paused ${x.pauseList.size}×" else ""
}

fun outcomeText(x: FocusSessionEntity) = when (x.outcome) {
    OUT_DONE -> "Finished"
    OUT_STOPPED -> "Stopped at ${x.minutes} min"
    else -> "Gave up at ${x.minutes} min"
}

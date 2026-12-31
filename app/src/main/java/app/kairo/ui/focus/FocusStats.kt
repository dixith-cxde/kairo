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
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.focus.FocusSessionEntity
import app.kairo.focus.OUT_DONE
import app.kairo.focus.OUT_GAVE_UP
import app.kairo.focus.OUT_STOPPED
import app.kairo.ui.common.ConnectedGroup
import app.kairo.ui.theme.CherryType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val zone get() = ZoneId.systemDefault()
fun FocusSessionEntity.day(): LocalDate = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()

/**
 * Focus stats restyled in Cherry matching Tomato's stats visual hierarchy: `surfaceContainer` bg,
 * bold display title, 20dp tinted summary tiles, `surfaceBright` pill-bar chart card, 40dp
 * horizontal stacked breakdown bar, and segmented history rows.
 */
@Composable
fun FocusStatsPage(app: KairoApplication, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }
    val since = remember { today.minusDays(60).atStartOfDay(zone).toInstant().toEpochMilli() }
    val all by remember(since) { app.database.focus().sessionsSince(since) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by app.focus.settings.collectAsStateWithLifecycle()
    val items = rememberFocusItems(app)
    var week by rememberSaveable { mutableStateOf(true) }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<FocusSessionEntity?>(null) }

    val start = if (week) today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) else today.minusDays(29)
    val days = if (week) 7 else 30
    val inRange = all.filter { !it.day().isBefore(start) && !it.day().isAfter(today) }
    val byDay = (0 until days).map { i -> inRange.filter { it.counted && it.day() == start.plusDays(i.toLong()) }.sumOf { it.minutes } }
    val shownDays = if (week) (today.toEpochDay() - start.toEpochDay() + 1).toInt() else days
    val pick = picked ?: (today.toEpochDay() - start.toEpochDay()).toInt()
    val streak = run {
        var n = 0; var d = today
        while (all.any { it.counted && it.day() == d }) { n++; d = d.minusDays(1) }
        if (n == 0) {
            d = today.minusDays(1)
            while (all.any { it.counted && it.day() == d }) { n++; d = d.minusDays(1) }
        }
        n
    }
    val hours = (0 until 12).map { b -> inRange.filter { it.counted && Instant.ofEpochMilli(it.startedAt).atZone(zone).hour / 2 == b }.sumOf { it.minutes } }
    val byItem = inRange.filter { it.counted }.groupBy { keyOf(it.taskId, it.habitId, it.eventId) }
        .map { (k, xs) -> Triple(k, xs.sumOf { it.minutes }, xs) }.sortedByDescending { it.second }.take(6)
    val history = inRange.filter { filter == null || keyOf(it.taskId, it.habitId, it.eventId) == filter }.take(40).groupBy { it.day() }

    CompositionLocalProvider(LocalContentColor provides c.onSurface) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(c.surfaceContainer)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = FocusCherry.ScreenPad, end = FocusCherry.ScreenPad, bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "top") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(top = 12.dp, bottom = 14.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = c.surfaceBright,
                            contentColor = c.onSurface,
                        ),
                    ) {
                        Icon(painterResource(R.drawable.ic_arrow_back), "Back", Modifier.size(20.dp))
                    }
                    Column {
                        Text("Focus stats", style = CherryType.topBarTitle, color = c.onSurface)
                        Text(if (week) "This week" else "Last 30 days", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    }
                }
            }
            item(key = "range") {
                ConnectedGroup(
                    listOf(true, false),
                    week,
                    { if (it) "This week" else "Last 30 days" },
                    Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth().padding(bottom = 14.dp),
                ) { week = it; picked = null }
            }
            item(key = "hero") {
                DaysCard(
                    label = if (week) "This week" else "Last 30 days",
                    total = byDay.sum(),
                    sub = "${inRange.size} ${if (inRange.size == 1) "session" else "sessions"} · goal met on ${byDay.count { it >= prefs.goalMin }} of $shownDays days",
                    byDay = byDay,
                    goal = prefs.goalMin,
                    start = start,
                    week = week,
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
                        value = "${inRange.count { it.outcome == OUT_DONE }}",
                        label = "Finished",
                        modifier = Modifier.weight(1f),
                        containerColor = c.primaryContainer,
                        contentColor = c.onPrimaryContainer,
                    )
                    Tile(
                        icon = R.drawable.ic_stop_circle,
                        tint = c.onTertiaryContainer,
                        value = "${inRange.count { it.outcome == OUT_STOPPED }}",
                        label = "Stopped early",
                        modifier = Modifier.weight(1f),
                        containerColor = c.tertiaryContainer,
                        contentColor = c.onTertiaryContainer,
                    )
                    Tile(
                        icon = R.drawable.ic_flag,
                        tint = c.onErrorContainer,
                        value = "${inRange.count { it.outcome == OUT_GAVE_UP }}",
                        label = "Gave up",
                        modifier = Modifier.weight(1f),
                        containerColor = c.errorContainer,
                        contentColor = c.onErrorContainer,
                    )
                }
            }
            item(key = "when") {
                WhenCard(hours, streak, inRange.filter { it.counted }.maxOfOrNull { it.minutes } ?: 0)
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

/** "9:00 AM – 9:27 AM · paused 1×" (the end counts the pauses). */
fun sessionMeta(x: FocusSessionEntity): String {
    val end = x.startedAt + x.minutes * 60_000L + x.pausedMs
    return at(x.startedAt) + " – " + at(end) + if (x.pauseList.isNotEmpty()) " · paused ${x.pauseList.size}×" else ""
}

fun outcomeText(x: FocusSessionEntity) = when (x.outcome) {
    OUT_DONE -> "Finished"
    OUT_STOPPED -> "Stopped at ${x.minutes} min"
    else -> "Gave up at ${x.minutes} min"
}

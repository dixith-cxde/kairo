@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.kairo.ui.theme.KairoTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val zone get() = ZoneId.systemDefault()
fun FocusSessionEntity.day(): LocalDate = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()

/**
 * Focus stats (canvas "focus stats"): this week or the last 30 days; a bar a day against the goal;
 * finished / stopped / gave up; when you focus; by item (tap to filter the history); history by day.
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
    // Streak: days in a row with counted focus, up to today (today may still be empty).
    val streak = run {
        var n = 0; var d = today
        while (all.any { it.counted && it.day() == d }) { n++; d = d.minusDays(1) }
        if (n == 0) { d = today.minusDays(1); while (all.any { it.counted && it.day() == d }) { n++; d = d.minusDays(1) } }
        n
    }
    val hours = (0 until 12).map { b -> inRange.filter { it.counted && Instant.ofEpochMilli(it.startedAt).atZone(zone).hour / 2 == b }.sumOf { it.minutes } }
    val byItem = inRange.filter { it.counted }.groupBy { keyOf(it.taskId, it.habitId, it.eventId) }
        .map { (k, xs) -> Triple(k, xs.sumOf { it.minutes }, xs) }.sortedByDescending { it.second }.take(6)
    val history = inRange.filter { filter == null || keyOf(it.taskId, it.habitId, it.eventId) == filter }.take(40).groupBy { it.day() }

    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides c.onSurface) {
    LazyColumn(Modifier.fillMaxSize().background(KairoTheme.colors.bg).statusBarsPadding(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 48.dp)) {
        item(key = "top") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") }
                Text("Focus", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
            }
        }
        item(key = "range") {
            ConnectedGroup(listOf(true, false), week, { if (it) "This week" else "Last 30 days" }, Modifier.padding(bottom = 12.dp)) { week = it; picked = null }
        }
        item(key = "hero") {
            DaysCard(
                label = if (week) "This week" else "Last 30 days", total = byDay.sum(),
                sub = "${inRange.size} ${if (inRange.size == 1) "session" else "sessions"} · goal met on ${byDay.count { it >= prefs.goalMin }} of $shownDays days",
                byDay = byDay, goal = prefs.goalMin, start = start, week = week, picked = pick, onPick = { picked = it },
            )
        }
        item(key = "tiles") {
            Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(R.drawable.ic_celebration, c.primary, "${inRange.count { it.outcome == OUT_DONE }}", "Finished", Modifier.weight(1f))
                Tile(R.drawable.ic_stop_circle, c.onSurfaceVariant, "${inRange.count { it.outcome == OUT_STOPPED }}", "Stopped early", Modifier.weight(1f))
                Tile(R.drawable.ic_flag, c.error, "${inRange.count { it.outcome == OUT_GAVE_UP }}", "Gave up", Modifier.weight(1f))
            }
        }
        item(key = "when") { WhenCard(hours, streak, inRange.filter { it.counted }.maxOfOrNull { it.minutes } ?: 0) }
        if (byItem.isNotEmpty()) {
            item(key = "byh") { Header("By item") }
            byItem.forEachIndexed { i, (k, min, xs) ->
                item(key = "bi:$k") {
                    ItemBar(items.of(xs.first()), min, xs.size, min / byItem.first().second.toFloat(), i, byItem.size, filter == k) { filter = if (filter == k) null else k }
                }
            }
        }
        item(key = "hh") { Header("History") }
        if (filter != null) item(key = "chip") { FilterChipRow(items.of(filter!!)) { filter = null } }
        history.forEach { (d, rows) ->
            item(key = "d:$d") {
                Row(Modifier.padding(start = 8.dp, top = 12.dp, bottom = 8.dp)) {
                    Text(dayTitle(d, today), style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(minText(rows.filter { it.counted }.sumOf { it.minutes }), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
                }
            }
            rows.forEachIndexed { i, x ->
                item(key = "s:${x.id}") {
                    SessionRow(items.of(x), x, i, rows.size) { open = x }
                    if (i < rows.lastIndex) Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
                }
            }
        }
        if (history.isEmpty()) item(key = "empty") {
            Text("No focus sessions yet", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(24.dp))
        }
    }
    }
    open?.let { x -> SessionSheet(app, x, items.of(x), today, onDismiss = { open = null }, onAgain = onBack) }
}

@Composable
private fun Header(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp))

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

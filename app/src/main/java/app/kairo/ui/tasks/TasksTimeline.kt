@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.kairo.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.model.Task
import app.kairo.data.model.TaskList
import app.kairo.ui.common.EmptyState
import app.kairo.ui.common.Selection
import app.kairo.ui.shapes.polygon
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val RailW = 32.dp

/**
 * The time column is as wide as the widest time shown today (plus its 8dp gap), so the times sit
 * on the same 16dp margin as the cards' right edge (owner, 2026-12-19: a fixed 60dp left a wide
 * gap on the left).
 */
@Composable
internal fun rememberTimeWidth(times: List<LocalTime>, now: LocalTime): Dp {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val big = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold)
    val small = MaterialTheme.typography.labelSmall
    val nowStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val px = listOf(measurer.measure(now.format(HourMin), nowStyle).size.width) +
        times.map { measurer.measure(it.format(HourMin), big).size.width } +
        times.map { measurer.measure(it.format(AmPm), small).size.width }
    return with(density) { px.max().toDp() } + 8.dp + 1.dp // +1: rounding, so a label never wraps
}

/** One step on the timeline. */
private sealed interface Step {
    data class Item(val task: Task) : Step
    data class Gap(val minutes: Int) : Step
    data object Now : Step
}

/** The current time for the now marker, updated as each minute turns. */
@Composable
internal fun rememberNow(): LocalTime = produceState(LocalTime.now()) {
    while (true) { val t = LocalTime.now(); delay(60_000L - t.second * 1000L - t.nano / 1_000_000L + 50); value = LocalTime.now() }
}.value

/**
 * Timeline mode (owner, 2026-12-11): only today's tasks. Timed ones sit on a rail in time order,
 * each node in its list's shape (filled when done; tap it to complete), a "now" line between past
 * and future, and "2 h free" where an hour or more is open. Untimed ones follow under Anytime.
 */
internal fun LazyListScope.timeline(
    today: LocalDate, now: LocalTime, tasks: List<Task>, lists: Map<Long, TaskList>, selection: Selection,
    room: Dp, timeW: Dp, toggle: (Task) -> Unit, onOpen: (Task) -> Unit,
) {
    val day = tasks.filter { it.due == today }
    val timed = day.filter { it.time != null }.sortedBy { it.time }
    val anytime = day.filter { it.time == null }.sortedBy { it.done }
    if (day.isEmpty()) {
        item(key = "tl-empty") { EmptyState("A clear day", "Nothing due today.", size = 120.dp, modifier = Modifier.padding(top = 24.dp), icon = R.drawable.ic_task_alt) }
        return
    }
    val steps = buildList {
        timed.forEachIndexed { i, t ->
            val prev = timed.getOrNull(i - 1)?.time
            val nowHere = now <= t.time!! && (prev == null || now > prev)
            if (prev != null && !nowHere) {
                val gap = (t.time.toSecondOfDay() - prev.toSecondOfDay()) / 60
                if (gap >= 60) add(Step.Gap(gap))
            }
            if (nowHere) add(Step.Now)
            add(Step.Item(t))
        }
        if (timed.isNotEmpty() && now > timed.last().time) add(Step.Now)
    }
    // A short day fills the screen (owner, 2026-12-12): the room left over after every row's own height
    // is shared between the task rows, up to 64dp each. A long day keeps rows at their own height and scrolls.
    val natural = steps.sumOf { s -> when (s) { is Step.Item -> 78; is Step.Gap -> 36; Step.Now -> 28 }.toInt() }.dp +
        (if (anytime.isNotEmpty()) 52.dp + 75.dp * anytime.size else 0.dp)
    // Each "free" row takes a full share (its label stays centred in the open time), each task a third.
    val shares = timed.size / 3f + steps.count { it is Step.Gap }
    val space = if (timed.isEmpty()) 0.dp else ((room - natural) / shares).coerceIn(0.dp, 96.dp)
    steps.forEachIndexed { i, s ->
        val first = i == 0; val last = i == steps.lastIndex
        when (s) {
            is Step.Item -> item(key = "tl-${s.task.id}") { TimelineTask(s.task, lists[s.task.listId], now, first, last, space, timeW, toggle, onOpen) }
            is Step.Gap -> item(key = "tl-gap-$i") { GapRow(s.minutes, first, last, space, timeW) }
            Step.Now -> item(key = "tl-now") { NowRow(now, first, last, timeW) }
        }
    }
    if (anytime.isNotEmpty()) {
        item(key = "tl-any") { SectionTitle("Anytime", anytime.size, false) {} }
        rows(Section("a", "Anytime", anytime), lists, today, selection, toggle, onOpen, 0, swipe = false)
    }
}

/** A row with the rail drawn behind it: from the node down, or from the top, or both. */
@Composable
private fun Rail(first: Boolean, last: Boolean, nodeY: Dp, timeW: Dp, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier.fillMaxWidth().drawBehind {
            val x = (timeW + RailW / 2).toPx(); val y = nodeY.toPx()
            drawLine(line, Offset(x, if (first) y else 0f), Offset(x, if (last) y else size.height), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        },
        content = content,
    )
}

@Composable
private fun TimelineTask(task: Task, list: TaskList?, now: LocalTime, first: Boolean, last: Boolean, space: Dp, timeW: Dp, toggle: (Task) -> Unit, onOpen: (Task) -> Unit) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val time = task.time!!
    val late = !task.done && time < now
    val accent = list?.let { k.accent(it.color) } ?: c.onSurfaceVariant
    val shape = list?.shape?.polygon?.toShape() ?: CircleShape
    Rail(first, last, nodeY = 30.dp, timeW) {
        Column(Modifier.width(timeW).padding(top = 14.dp, end = 8.dp), horizontalAlignment = Alignment.End) {
            Text(time.format(HourMin), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
                color = when { late -> c.error; task.done -> c.onSurfaceVariant; else -> c.onSurface }, maxLines = 1)
            Text(time.format(AmPm), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
        // The node: the list's shape, outlined while open, filled with a check when done.
        Box(Modifier.width(RailW).padding(top = 14.dp), contentAlignment = Alignment.TopCenter) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Checkbox, onClickLabel = if (task.done) "Mark not done" else "Complete") { toggle(task) },
                contentAlignment = Alignment.Center,
            ) {
                if (task.done) Box(Modifier.size(22.dp).background(accent, shape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(14.dp), tint = app.kairo.ui.habits.HabitLook.onColor())
                } else Box(Modifier.size(22.dp).background(k.bg, shape).border(2.dp, accent, shape))
            }
        }
        // No swipe on the timeline (owner, 2026-12-12): tap opens, the node completes. [space] spreads
        // a short day down the screen.
        Box(Modifier.weight(1f).padding(bottom = 8.dp + space / 3)) {
            val focusOn = rememberFocusOn()
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(k.item).clickable { onOpen(task) }
                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(task.title, style = MaterialTheme.typography.bodyLarge, color = if (task.done) c.onSurfaceVariant else c.onSurface,
                        textDecoration = if (task.done) TextDecoration.LineThrough else null, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Meta(task.copy(time = null), list, task.due ?: LocalDate.now(), noDay = true)
                }
                // Focus on this task (owner, 2026-12-12), only while it's open.
                if (!task.done) androidx.compose.material3.IconButton(onClick = { focusOn(task) }, shapes = androidx.compose.material3.IconButtonDefaults.shapes()) {
                    Icon(painterResource(R.drawable.ic_timer), "Focus on ${task.title}", tint = c.onSurfaceVariant)
                }
            }
        }
    }
}

/** "Now 3:42 PM" on a primary line across the content. */
@Composable
private fun NowRow(now: LocalTime, first: Boolean, last: Boolean, timeW: Dp) {
    val c = MaterialTheme.colorScheme
    Rail(first, last, nodeY = 14.dp, timeW, Modifier.height(28.dp).padding(bottom = 0.dp)) {
        Text(now.format(HourMin), style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
            color = c.primary, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(timeW).padding(end = 8.dp).align(Alignment.CenterVertically))
        Box(Modifier.width(RailW).align(Alignment.CenterVertically), contentAlignment = Alignment.Center) {
            Box(Modifier.size(14.dp).background(KairoTheme.colors.bg, CircleShape).padding(2.dp).background(c.primary, CircleShape))
        }
        Box(Modifier.weight(1f).height(2.dp).align(Alignment.CenterVertically).background(c.primary, CircleShape))
    }
}

/** An hour or more with nothing on: "2 h 30 min free". */
@Composable
private fun GapRow(minutes: Int, first: Boolean, last: Boolean, space: Dp, timeW: Dp) {
    Rail(first, last, nodeY = 0.dp, timeW, Modifier.height(36.dp + space)) {
        Spacer(Modifier.width(timeW + RailW + 16.dp))
        Text(minText(minutes) + " free", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterVertically).padding(bottom = 8.dp))
    }
}

private fun minText(m: Int) = listOfNotNull((m / 60).takeIf { it > 0 }?.let { "$it h" }, (m % 60).takeIf { it > 0 }?.let { "$it min" }).joinToString(" ")

private val HourMin: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm")
private val AmPm: DateTimeFormatter = DateTimeFormatter.ofPattern("a")

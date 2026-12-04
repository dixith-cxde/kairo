package app.kairo.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.data.calendar.CalEvent
import app.kairo.focus.FocusSessionEntity
import app.kairo.focus.FocusState
import app.kairo.habits.Goal
import app.kairo.ui.habits.HabitLook
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class ItemKind { None, Task, Event, Habit, Gone }

/** Something to focus on (canvas `items`): a task, an event today, a habit, or just a timer. */
data class FocusItem(
    val key: String, val kind: ItemKind, val title: String, val meta: String, val icon: Int, val color: Color,
    val id: Long = 0, val event: CalEvent? = null, val habitLeftMin: Int = 0,
)

/** Today's open tasks, today's events, and habits; plus "Just a timer". Keys: "none", "t:1", "e:9", "h:2". */
class FocusItems(val all: List<FocusItem>) {
    private val byKey = all.associateBy { it.key }
    fun of(key: String, fallbackTitle: String = ""): FocusItem = byKey[key]
        ?: if (key == "none") all.first()
        else FocusItem(key, ItemKind.Gone, fallbackTitle.ifBlank { "Deleted item" }, "", R.drawable.ic_timer, Color.Gray)
    fun of(s: FocusState) = of(keyOf(s), s.eventTitle)
    fun of(x: FocusSessionEntity) = of(keyOf(x.taskId, x.habitId, x.eventId), x.title)
}

fun keyOf(s: FocusState) = keyOf(s.taskId, s.habitId, s.eventId)
fun keyOf(task: Long?, habit: Long?, event: Long?) = when {
    task != null -> "t:$task"
    habit != null -> "h:$habit"
    event != null -> "e:$event"
    else -> "none"
}

private val hm = DateTimeFormatter.ofPattern("h:mm a")

@Composable
fun rememberFocusItems(app: KairoApplication): FocusItems {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val tasks by app.repository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val lists by app.repository.lists.collectAsStateWithLifecycle(initialValue = emptyList())
    val habits by app.habits.habits.collectAsStateWithLifecycle(initialValue = emptyList())
    val today = remember { LocalDate.now() }
    val events by produceState(emptyList<CalEvent>(), app) {
        value = runCatching { app.phoneCalendar.events(today, today.plusDays(1)) }.getOrDefault(emptyList()).filter { !it.allDay }
    }
    val now = LocalDateTime.now()
    val none = FocusItem("none", ItemKind.None, "Just a timer", "", R.drawable.ic_timer, c.onSurfaceVariant)
    val ev = events.map { e ->
        val ended = !e.end.isAfter(now)
        val tag = if (ended) " · Ended" else if (!e.start.isAfter(now)) " · Now" else ""
        FocusItem("e:${e.eventId}", ItemKind.Event, e.title.ifBlank { "Event" }, e.start.format(hm) + " – " + e.end.format(hm) + tag,
            R.drawable.ic_event, Color(e.color), e.eventId, event = e)
    }
    val ts = tasks.filter { !it.done && !it.archived }.sortedWith(compareBy({ it.due ?: LocalDate.MAX }, { it.time })).map { t ->
        val list = lists.firstOrNull { it.id == t.listId }
        val whenTxt = when {
            t.due == null -> "No date"
            t.due.isBefore(today) -> "Overdue"
            t.due == today -> t.time?.let { "Due " + it.format(hm) } ?: "Today"
            else -> t.due.format(DateTimeFormatter.ofPattern("EEE d MMM"))
        }
        FocusItem("t:${t.id}", ItemKind.Task, t.title, whenTxt + (list?.let { " · " + it.name } ?: ""), R.drawable.ic_task_alt,
            list?.let { k.accent(it.color) } ?: c.secondary, t.id)
    }
    val hs = habits.filter { !it.archived }.map { h ->
        val time = h.goal == Goal.Time
        val got = h.count(today).toInt(); val goal = h.target.toInt()
        FocusItem("h:${h.id}", ItemKind.Habit, h.name, if (time) "$got of $goal min today" else "",
            HabitLook.icon(h.icon, true) ?: R.drawable.ic_local_fire_department, k.accent(h.color), h.id,
            habitLeftMin = if (time) (goal - got).coerceAtLeast(5) else 0)
    }
    return FocusItems(listOf(none) + ev + ts + hs)
}

/** The item's icon in a soft tile of its colour (canvas .fic). */
@Composable
fun ItemTile(item: FocusItem, size: Dp = 40.dp) {
    // Theme colours, not the list's accent (owner, 2026-12-04: orange tiles in stats looked off).
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(size).background(c.secondaryContainer, RoundedCornerShape(size * 0.3f)), contentAlignment = Alignment.Center) {
        Icon(painterResource(item.icon), null, Modifier.size(size * 0.55f), tint = c.onSecondaryContainer)
    }
}

/** "45 min", "2 h", "1 h 40 min". */
fun minText(min: Int) = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60} h"
    else -> "${min / 60} h ${min % 60} min"
}

/** "1h 05m" / "45m" (stats). */
fun minShort(min: Int) = if (min >= 60) "%dh %02dm".format(min / 60, min % 60) else "${min}m"

/** "25:00" under an hour, "1:40:00" past it. */
fun clockText(ms: Long): String {
    val t = (ms + 999) / 1000
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
}

fun timeOfDay(min: Int): String = java.time.LocalTime.of((min / 60) % 24, min % 60).format(hm)

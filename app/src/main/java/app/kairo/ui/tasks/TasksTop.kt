@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.R
import app.kairo.ui.common.FitText
import app.kairo.ui.onboarding.tourTarget
import app.kairo.ui.theme.KairoTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** How the Tasks tab shows tasks: sections (all dates), or today on a timeline (owner, 2026-12-11). */
enum class TasksMode { List, Timeline }

/**
 * Replaces the blue hero card (owner, 2026-12-11). "December 2026" small above, the day's name
 * large (Today / Tomorrow / Yesterday / Monday…), and the List | Timeline switch on the right.
 */
@Composable
internal fun TasksHead(day: LocalDate, today: LocalDate, mode: TasksMode, onMode: (TasksMode) -> Unit) {
    val c = MaterialTheme.colorScheme
    val name = when (day) {
        today -> "Today"; today.plusDays(1) -> "Tomorrow"; today.minusDays(1) -> "Yesterday"
        else -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(day.format(MonthYear), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant, maxLines = 1)
            FitText(name, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Medium), color = c.onSurface)
        }
        ModeSwitch(mode, onMode)
    }
}

/** Two connected icon toggles; the picked one is solid primary (as the nav pill). */
@Composable
private fun ModeSwitch(mode: TasksMode, onMode: (TasksMode) -> Unit) {
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    Row(Modifier.tourTarget("tasks.mode", 20.dp), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        TasksMode.entries.forEach { m ->
            ToggleButton(
                checked = m == mode, onCheckedChange = { onMode(m) },
                shapes = if (m == TasksMode.List) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                colors = ToggleButtonDefaults.colors(containerColor = k.chip, contentColor = c.onSurfaceVariant, checkedContainerColor = c.primary, checkedContentColor = c.onPrimary),
                modifier = Modifier.height(40.dp).semantics { role = Role.RadioButton },
            ) {
                Icon(painterResource(if (m == TasksMode.List) R.drawable.ic_view_agenda else R.drawable.ic_schedule),
                    if (m == TasksMode.List) "List" else "Timeline", Modifier.size(20.dp))
            }
        }
    }
}

/**
 * The week of [picked], Monday first, like Calendar's week view without the load bars: today ringed
 * by a Cookie-9, the picked day on a filled one, a dot under days with open tasks. Swipe for the
 * next or previous week.
 */
@Composable
internal fun TaskWeek(picked: LocalDate, today: LocalDate, hasOpen: (LocalDate) -> Boolean, onPick: (LocalDate) -> Unit) {
    val c = MaterialTheme.colorScheme
    val monday = picked.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val swipe = Modifier.pointerInput(monday) {
        var dx = 0f
        detectHorizontalDragGestures(onDragStart = { dx = 0f },
            onDragEnd = { if (kotlin.math.abs(dx) > 80.dp.toPx()) onPick(picked.plusWeeks(if (dx < 0) 1 else -1)) }) { _, d -> dx += d }
    }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).tourTarget("tasks.week", 28.dp).then(swipe)
            .clip(RoundedCornerShape(28.dp)).background(KairoTheme.colors.item).padding(6.dp),
    ) {
        (0..6).forEach { i ->
            val d = monday.plusDays(i.toLong())
            val on = d == picked; val isToday = d == today
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable(role = Role.RadioButton) { onPick(d) }
                    .semantics { contentDescription = d.format(Aria) + if (isToday) ", today" else "" }
                    .padding(top = 8.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                    color = if (isToday) c.primary else c.onSurfaceVariant)
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    val shape = MaterialShapes.Cookie9Sided.toShape()
                    if (on) Box(Modifier.size(40.dp).background(c.primary, shape))
                    else if (isToday) Box(Modifier.size(40.dp).border(2.dp, c.primary, shape))
                    Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = if (on || isToday) FontWeight.Bold else FontWeight.Medium),
                        color = when { on -> c.onPrimary; isToday -> c.primary; else -> c.onSurface })
                }
                Box(Modifier.size(5.dp).background(if (hasOpen(d)) c.primary else androidx.compose.ui.graphics.Color.Transparent, CircleShape))
            }
        }
    }
}

private val MonthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private val Aria: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM")

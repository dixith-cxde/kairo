@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.tasks

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.scale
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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
        ModeToggle(mode, onMode)
    }
}

/**
 * One tap switches List ↔ Timeline (owner, 2026-12-22, replaces the drop-down): a 48dp squircle,
 * tonal on List, solid primary on Timeline; the icon pops in on change.
 */
@Composable
private fun ModeToggle(mode: TasksMode, onMode: (TasksMode) -> Unit) {
    val c = MaterialTheme.colorScheme
    val timeline = mode == TasksMode.Timeline
    androidx.compose.material3.FilledIconButton(
        onClick = { onMode(if (timeline) TasksMode.List else TasksMode.Timeline) },
        shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
            containerColor = if (timeline) c.primary else c.tertiaryContainer,
            contentColor = if (timeline) c.onPrimary else c.onTertiaryContainer,
        ),
        modifier = Modifier.size(48.dp),
    ) {
        androidx.compose.animation.AnimatedContent(
            timeline, label = "mode",
            transitionSpec = { (androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.6f)) togetherWith androidx.compose.animation.fadeOut() },
        ) { t ->
            Icon(painterResource(if (t) R.drawable.ic_schedule else R.drawable.ic_view_agenda),
                if (t) "Timeline, switch to list" else "List, switch to timeline", Modifier.size(24.dp))
        }
    }
}

/**
 * The week of [picked], Monday first: just the day letters and dates, no card (owner, 2026-12-12).
 * Today is ringed by a Cookie-9, the picked day sits on a filled one that springs in, and a dot
 * marks days with open tasks. Swipe for the next or previous week.
 */
@Composable
internal fun TaskWeek(picked: LocalDate?, today: LocalDate, hasOpen: (LocalDate) -> Boolean, onPick: (LocalDate) -> Unit) {
    val c = MaterialTheme.colorScheme
    val shown = picked ?: today
    val monday = shown.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val swipe = Modifier.pointerInput(monday) {
        var dx = 0f
        detectHorizontalDragGestures(onDragStart = { dx = 0f },
            onDragEnd = { if (kotlin.math.abs(dx) > 80.dp.toPx()) onPick(shown.plusWeeks(if (dx < 0) 1 else -1)) }) { _, d -> dx += d }
    }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).tourTarget("tasks.week", 28.dp).then(swipe),
    ) {
        (0..6).forEach { i ->
            val d = monday.plusDays(i.toLong())
            val on = d == picked; val isToday = d == today
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable(role = Role.RadioButton) { onPick(d) }
                    .semantics { contentDescription = d.format(Aria) + if (isToday) ", today" else "" }
                    .padding(top = 6.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                    color = if (isToday) c.primary else c.onSurfaceVariant)
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    val shape = MaterialShapes.Cookie9Sided.toShape()
                    val grow by animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.spring(0.45f, 700f), label = "dayMark") // design-system week strip: bouncy pop
                    if (isToday && !on) Box(Modifier.size(40.dp).border(2.dp, c.primary, shape))
                    if (grow > 0.01f) Box(Modifier.size(40.dp).graphicsLayer { scaleX = grow; scaleY = grow; rotationZ = 60f * (1f - grow) }.background(c.primary, shape))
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

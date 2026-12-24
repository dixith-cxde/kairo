@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.widgets

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ButtonDefaults
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.components.FilledButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import app.kairo.KairoApplication
import app.kairo.MainActivity
import app.kairo.R
import app.kairo.data.db.TxKind
import app.kairo.data.model.Task
import app.kairo.data.money.Money
import app.kairo.data.settings.ThemeMode
import app.kairo.ui.theme.KairoDarkColorTokens
import app.kairo.ui.theme.KairoLightColorTokens
import app.kairo.ui.theme.kairoScheme
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// ───────── Today · list with tap-to-complete checks (4×2; 2×2 → 4×4) ─────────

/**
 * The Today widget's rows (owner, 2026-12-24): every task due today, then up to 3 upcoming and up
 * to 4 with no date, in one list that scrolls when it is taller than the widget. Each section also
 * keeps tasks ticked in the last second ([TodayWidget.lingering]), shown done. [open] counts only
 * today's open tasks, for the header.
 */
internal class TodayData(
    val open: List<Task>, val today: List<Task>, val upcoming: List<Task>, val noDate: List<Task>,
    val done: Int, val total: Int, val cookie: Bitmap,
)

internal class TodayWidget : KairoWidget<TodayData>() {
    companion object {
        /**
         * Tasks ticked on the widget a moment ago. They stay on the list, shown done, for a second
         * before they drop out (owner, 2026-12-24: the row vanished at once, so the tap gave no feedback).
         */
        val lingering: MutableSet<Long> = java.util.concurrent.ConcurrentHashMap.newKeySet()
        private const val UpcomingMax = 3
        private const val NoDateMax = 4
    }

    override suspend fun load(context: Context): TodayData {
        val app = context.applicationContext as KairoApplication
        val today = LocalDate.now()
        val tasks = app.repository.tasksNow().filter { !it.archived }
        fun showing(t: Task) = !t.done || t.id in lingering
        // Today: due today only, the same as the app's Today view (owner, 2026-12-24: the widget
        // counted overdue tasks too, so it said "19 left" while the app showed one).
        val all = tasks.filter { it.due == today }
        val byTime = compareBy<Task> { it.time ?: LocalTime.MAX }
        val open = all.filter { !it.done }.sortedWith(byTime)
        val todayRows = all.filter(::showing).sortedWith(byTime)
        val upcoming = tasks.filter { it.due != null && it.due.isAfter(today) && showing(it) }
            .sortedWith(compareBy<Task>({ it.due }, { it.time ?: LocalTime.MAX })).take(UpcomingMax)
        val noDate = tasks.filter { it.due == null && showing(it) }.take(NoDateMax)
        val done = all.count { it.done }
        return TodayData(open, todayRows, upcoming, noDate, done, done + open.size, shapeBitmap(MaterialShapes.Cookie4Sided, px(context, 40.dp)))
    }

    @Composable
    override fun Content(context: Context, d: TodayData, t: WTheme) {
        val size = LocalSize.current
        val small = size.width < 220.dp
        val c = GlanceTheme.colors
        val rowH = 52.dp
        val nothing = d.today.isEmpty() && d.upcoming.isEmpty() && d.noDate.isEmpty()
        Column(GlanceModifier.card(t).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(GlanceModifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                ShapeIcon(d.cookie, c.primaryContainer, R.drawable.ic_today, c.onPrimaryContainer, 36.dp, 18.dp)
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight().clickable(openApp(context))) {
                    if (small) Text("${d.open.size} left", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.onSurface), maxLines = 1)
                    else {
                        Text("Today", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.onSurface))
                        Text("${d.done} of ${d.total} done · ${d.open.size} left", style = TextStyle(fontSize = 12.sp, color = c.onSurfaceVariant), maxLines = 1)
                    }
                }
                // The one solid primary action (rule 4: solid primary, bold plus).
                CircleIconButton(
                    imageProvider = ImageProvider(R.drawable.ic_add_bold), contentDescription = "Add task",
                    onClick = openApp(context, MainActivity.ACTION_QUICK_ADD),
                    modifier = GlanceModifier.size(40.dp),
                    backgroundColor = c.primary, contentColor = c.onPrimary,
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            // The same tree every time: the list and the centred "All done" line are always there,
            // only their content changes. The owner's launcher applies an update onto the old views
            // and kept drawing stale ones when parts came and went (2026-12-24).
            Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                LazyColumn(GlanceModifier.fillMaxSize()) {
                    // Today: every task. With none left but more below, a short centred line instead.
                    if (d.today.isEmpty() && !nothing) item(itemId = -1L) {
                        Box(GlanceModifier.fillMaxWidth().height(rowH), contentAlignment = Alignment.Center) {
                            Text("All done for today", style = TextStyle(fontSize = 14.sp, color = c.onSurfaceVariant))
                        }
                    }
                    section(d.today, rowH) { task, seg -> TaskRow(context, task, rowH, seg, small, task.time?.let { tm -> timeText(context, tm, ampm = false) }, t) }
                    if (d.upcoming.isNotEmpty()) item(itemId = -2L) { SectionLabel("Upcoming") }
                    section(d.upcoming, rowH) { task, seg -> TaskRow(context, task, rowH, seg, small, task.due?.let(::dayText), t) }
                    if (d.noDate.isNotEmpty()) item(itemId = -3L) { SectionLabel("No date") }
                    section(d.noDate, rowH) { task, seg -> TaskRow(context, task, rowH, seg, small, null, t) }
                }
                // Nothing at all to show: the line sits in the middle of the widget, whatever its height.
                Text(if (nothing) "All done for today" else "", style = TextStyle(fontSize = 14.sp, color = c.onSurfaceVariant))
            }
        }
    }
}

/** One section's rows, joined as a segmented group (rounded at its ends), 3dp apart. */
private fun androidx.glance.appwidget.lazy.LazyListScope.section(tasks: List<Task>, rowH: Dp, row: @Composable (Task, Int) -> Unit) {
    items(tasks.size, itemId = { tasks[it].id }) { i ->
        val seg = when {
            tasks.size == 1 -> R.drawable.wg_seg_single
            i == 0 -> R.drawable.wg_seg_top
            i == tasks.lastIndex -> R.drawable.wg_seg_bottom
            else -> R.drawable.wg_seg_mid
        }
        Column(GlanceModifier.fillMaxWidth()) {
            row(tasks[i], seg)
            if (i < tasks.lastIndex) Spacer(GlanceModifier.height(3.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = GlanceTheme.colors.primary),
        modifier = GlanceModifier.fillMaxWidth().padding(start = 8.dp, top = 12.dp, bottom = 6.dp))
}

/** A task row: tap the circle to complete it (a plain broadcast, see [WidgetActionReceiver]), the rest to open it. */
@Composable
private fun TaskRow(context: Context, task: Task, rowH: Dp, seg: Int, small: Boolean, trailing: String?, t: WTheme) {
    val c = GlanceTheme.colors
    Row(
        GlanceModifier.fillMaxWidth().height(rowH)
            .background(ImageProvider(seg), ContentScale.FillBounds, tint(t.itemHigh))
            .padding(end = 16.dp).clickable(openTask(context, task.id)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(GlanceModifier.size(44.dp).clickable(WidgetActionReceiver.completeTask(context, task.id)), contentAlignment = Alignment.Center) {
            Image(
                ImageProvider(if (task.done) R.drawable.ic_check_circle else R.drawable.ic_radio_button_unchecked),
                if (task.done) "Done: ${task.title}" else "Complete ${task.title}", GlanceModifier.size(24.dp),
                colorFilter = ColorFilter.tint(if (task.done) c.primary else c.onSurfaceVariant),
            )
        }
        Text(task.title, style = TextStyle(fontSize = 16.sp, color = if (task.done) c.onSurfaceVariant else c.onSurface,
            textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None), maxLines = 1, modifier = GlanceModifier.defaultWeight())
        if (!small && trailing != null) Text(trailing, style = TextStyle(fontSize = 14.sp, color = c.onSurfaceVariant), maxLines = 1)
    }
}

/** "Tomorrow", a weekday within the week ("Fri"), else a short date ("2 Jan"). */
private fun dayText(day: LocalDate): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), day)
    return when {
        days == 1L -> "Tomorrow"
        days in 2..6 -> day.dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.getDefault())
        else -> day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }
}


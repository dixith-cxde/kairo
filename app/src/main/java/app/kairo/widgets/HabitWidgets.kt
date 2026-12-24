package app.kairo.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.kairo.KairoApplication
import app.kairo.habits.Habit
import app.kairo.ui.habits.HabitLook
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as JTextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Due on [d] the way the Habits ring counts it (scheduled, after it was made; a weekly-goal habit only once done). */
private fun Habit.dueOn(d: LocalDate) = !archived && dueForRing(d)
private fun Habit.dueToday(d: LocalDate) = !archived && scheduled(d) && !d.isBefore(createdAt) &&
    (perWeek == null || done(d) || weekDone(d) < perWeek!!)

/** Share of the day's due habits that were done: null = nothing due. */
private fun dayScore(hs: List<Habit>, d: LocalDate): Float? {
    val due = hs.filter { it.dueOn(d) || (it.perWeek != null && it.scheduled(d) && !d.isBefore(it.createdAt) && it.done(d)) }
    return if (due.isEmpty()) null else due.count { it.done(d) } / due.size.toFloat()
}

// ───────── Habits · heatmap (4×2, grows taller); weekly at 4×1 / 3×1; today's habits at 2×2 ─────────

internal class HabitsData(val habits: List<Habit>, val today: LocalDate)

internal class HabitsWidget : KairoWidget<HabitsData>() {
    override suspend fun load(context: Context) =
        HabitsData((context.applicationContext as KairoApplication).habits.habits.first(), LocalDate.now())

    @Composable
    override fun Content(context: Context, d: HabitsData, t: WTheme) {
        val size = LocalSize.current
        when {
            size.height < 100.dp -> Weekly(context, d, t)
            size.width < 220.dp -> TodayGrid(context, d, t)
            else -> Heatmap(context, d, t)
        }
    }

    @Composable
    private fun Header(d: HabitsData, title: String) {
        val c = GlanceTheme.colors
        val due = d.habits.filter { it.dueToday(d.today) }
        Row(GlanceModifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.onSurface), modifier = GlanceModifier.defaultWeight(), maxLines = 1)
            if (due.isNotEmpty()) Text("${due.count { it.done(d.today) }}/${due.size}", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.primary))
        }
    }

    /** Weeks as columns (Monday on top), newest on the right; each cell's strength = share of habits done. */
    @Composable
    private fun Heatmap(context: Context, d: HabitsData, t: WTheme) {
        val size = LocalSize.current
        val gap = 3f
        val w = size.width.value - 24
        val h = size.height.value - 20 - 28 - 6
        val cell = ((h - 6 * gap) / 7).coerceIn(8f, 28f)
        val cols = ((w + gap) / (cell + gap)).toInt().coerceIn(1, 53)
        Column(GlanceModifier.card(t).padding(horizontal = 12.dp, vertical = 10.dp).clickable(openHabits(context))) {
            Header(d, "Habits")
            Spacer(GlanceModifier.height(6.dp))
            Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                // Fit, not a fixed size: launchers report a size a few dp off the real one.
                Image(ImageProvider(heatmapBitmap(context, d, cols, cell, gap)), "Habit heatmap, last $cols weeks",
                    GlanceModifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = tint(GlanceTheme.colors.primary))
            }
        }
    }

    /** This week, Monday to Sunday: full = every due habit done, tonal = some, plain = none or not yet. */
    @Composable
    private fun Weekly(context: Context, d: HabitsData, t: WTheme) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        val mon = d.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val showCount = size.width >= 250.dp
        val dot = ((size.width.value - 2 * minOf(size.width, size.height).value * 0.2f - (if (showCount) 64 else 0) - 6 * 6) / 7).coerceIn(24f, 40f).dp
        Row(GlanceModifier.card(t).clickable(openHabits(context)), verticalAlignment = Alignment.CenterVertically) {
            if (showCount) {
                val due = d.habits.filter { it.dueToday(d.today) }
                Column(GlanceModifier.width(58.dp)) {
                    Text("${due.count { it.done(d.today) }}/${due.size}", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, color = c.onSurface), maxLines = 1)
                    Text("today", style = TextStyle(fontSize = 12.sp, color = c.onSurfaceVariant), maxLines = 1)
                }
                Spacer(GlanceModifier.width(6.dp))
            }
            (0..6).forEach { i ->
                val day = mon.plusDays(i.toLong())
                val score = if (day.isAfter(d.today)) null else dayScore(d.habits, day)
                val (bg, fg) = when {
                    score == null || score == 0f -> t.itemHigh to (if (day == d.today) c.primary else c.onSurfaceVariant)
                    score >= 1f -> c.primary to c.onPrimary
                    else -> c.primaryContainer to c.onPrimaryContainer
                }
                Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                    Box(GlanceModifier.size(dot).background(bg).cornerRadius(dot / 2), contentAlignment = Alignment.Center) {
                        Text(day.dayOfWeek.getDisplayName(JTextStyle.NARROW, Locale.getDefault()),
                            style = TextStyle(fontSize = 13.sp, fontWeight = if (day == d.today) FontWeight.Bold else FontWeight.Medium, color = fg, textAlign = TextAlign.Center))
                    }
                }
            }
        }
    }

    /** Today's habits as their own shapes; tap one to check it off (or undo). */
    @Composable
    private fun TodayGrid(context: Context, d: HabitsData, t: WTheme) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        val list = d.habits.filter { it.dueToday(d.today) }
        val cols = 3
        // Launchers give a few dp less than they report, so keep a margin and centre each shape in an equal column.
        val side = ((size.width.value - 24 - (cols - 1) * 8) / cols - 6).coerceIn(28f, 56f).dp
        val rows = ((size.height.value - 20 - 28 - 6 - 8 + 8) / (side.value + 8)).toInt().coerceAtLeast(1)
        Column(GlanceModifier.card(t).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Box(GlanceModifier.fillMaxWidth().clickable(openHabits(context))) { Header(d, "Today") }
            Spacer(GlanceModifier.height(6.dp))
            if (list.isEmpty()) Text("Nothing due today", style = TextStyle(fontSize = 14.sp, color = c.onSurfaceVariant))
            list.take(cols * rows).chunked(cols).forEachIndexed { r, row ->
                if (r > 0) Spacer(GlanceModifier.height(8.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    (0 until cols).forEach { i ->
                        Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                            row.getOrNull(i)?.let { h -> HabitShape(context, h, d.today, t, side, GlanceModifier.clickable(toggle(h.id))) }
                        }
                    }
                }
            }
        }
    }
}

private fun openHabits(context: Context) = openApp(context, app.kairo.MainActivity.ACTION_HABITS)

/** A habit's own shape: its colour with a filled icon once done, a plain surface with its outline icon before. */
@Composable
internal fun HabitShape(context: Context, h: Habit, day: LocalDate, t: WTheme, side: Dp, modifier: GlanceModifier = GlanceModifier) {
    val done = h.done(day)
    Box(modifier.size(side), contentAlignment = Alignment.Center) {
        Image(ImageProvider(shapeBitmap(HabitLook.polygon(h.shapeName), px(context, side))), null, GlanceModifier.fillMaxSize(),
            colorFilter = tint(if (done) t.accent(h.color) else t.itemHigh))
        val icon = HabitLook.icon(h.icon, done)
        val fg = if (done) t.onAccent else t.accent(h.color)
        if (icon != null) Image(ImageProvider(icon), "${h.name}${if (done) ", done" else ""}", GlanceModifier.size(side * 0.46f), colorFilter = tint(fg))
        else Text(h.name.take(1).uppercase(), style = TextStyle(fontSize = (side.value * 0.38f).sp, fontWeight = FontWeight.Bold, color = fg)) // no icon: its initial
    }
}

/** Cells as white at a strength per day (track 14%, then 35–100%), tinted primary by Glance. */
private fun heatmapBitmap(context: Context, d: HabitsData, cols: Int, cellDp: Float, gapDp: Float): Bitmap {
    val k = minOf(context.resources.displayMetrics.density, 2.5f)
    val cell = cellDp * k; val gap = gapDp * k
    val b = Bitmap.createBitmap(((cols * (cellDp + gapDp) - gapDp) * k).toInt().coerceAtLeast(1), ((7 * (cellDp + gapDp) - gapDp) * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val cv = Canvas(b)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = cell * 0.3f // rounded squares, like the app's day cells
    val thisMon = d.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    for (col in 0 until cols) {
        val mon = thisMon.minusWeeks((cols - 1 - col).toLong())
        for (row in 0..6) {
            val day = mon.plusDays(row.toLong())
            if (day.isAfter(d.today)) continue
            val s = dayScore(d.habits, day)
            paint.alpha = if (s == null || s == 0f) 36 else (90 + 165 * s).toInt()
            val x = col * (cell + gap); val y = row * (cell + gap)
            cv.drawRoundRect(RectF(x, y, x + cell, y + cell), r, r, paint.apply { color = android.graphics.Color.argb(alpha, 255, 255, 255) })
        }
    }
    return b
}

// ───────── Habit ticker · one habit, tap to check (1×1 → 2×2) ─────────

internal class TickerData(val habit: Habit?, val today: LocalDate, val appWidgetId: Int)

internal class HabitTickerWidget : KairoWidget<TickerData>() {
    override suspend fun load(context: Context): TickerData = TickerData(null, LocalDate.now(), -1)

    /** The habit depends on which widget this is, so it's looked up per id. */
    override suspend fun loadFor(context: Context, appWidgetId: Int): TickerData {
        val all = (context.applicationContext as KairoApplication).habits.habits.first()
        val pick = WidgetPrefs.habit(context, appWidgetId)
        return TickerData(all.firstOrNull { it.id == pick }, LocalDate.now(), appWidgetId)
    }

    /** 1×1: the habit's shape alone. 2×2: a card with the shape, its name and the current streak. */
    @Composable
    override fun Content(context: Context, d: TickerData, t: WTheme) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        val h = d.habit
        val big = size.height >= 110.dp && size.width >= 110.dp
        // Launchers give a few dp less than they report, so leave a margin around the shape.
        val side = if (big) (minOf(size.width, size.height) * 0.46f).coerceIn(48.dp, 88.dp)
            else (minOf(size.width, size.height) - 16.dp).coerceAtLeast(32.dp)
        if (h == null) {
            // Not set yet (or the habit was deleted): tap to choose one.
            Box(GlanceModifier.fillMaxSize().clickable(pickHabit(context, d.appWidgetId)), contentAlignment = Alignment.Center) {
                Box(GlanceModifier.size(side).background(t.item).cornerRadius(side / 2), contentAlignment = Alignment.Center) {
                    Image(ImageProvider(app.kairo.R.drawable.ic_add_bold), "Pick a habit", GlanceModifier.size(24.dp), colorFilter = tint(c.primary))
                }
            }
            return
        }
        if (!big) {
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                HabitShape(context, h, d.today, t, side, GlanceModifier.clickable(toggle(h.id)))
            }
            return
        }
        val streak = h.streak(d.today)
        Column(GlanceModifier.card(t).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            HabitShape(context, h, d.today, t, side, GlanceModifier.clickable(toggle(h.id)))
            Spacer(GlanceModifier.height(8.dp))
            Text(h.name, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.onSurface, textAlign = TextAlign.Center), maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(if (streak > 0) app.kairo.R.drawable.ic_local_fire_department_filled else app.kairo.R.drawable.ic_local_fire_department),
                    null, GlanceModifier.size(16.dp), colorFilter = tint(if (streak > 0) t.accent(h.color) else c.onSurfaceVariant))
                Spacer(GlanceModifier.width(4.dp))
                Text(if (streak == 1) "1 day" else "$streak days", style = TextStyle(fontSize = 13.sp, color = c.onSurfaceVariant))
            }
        }
    }
}

private fun pickHabit(context: Context, appWidgetId: Int) = actionStartActivity(
    Intent(context, WidgetSettingsActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
)

private val HabitKey = ActionParameters.Key<Long>("habitId")
private fun toggle(id: Long) = actionRunCallback<ToggleHabit>(actionParametersOf(HabitKey to id))

/** Checks a habit off for today (a count or time habit fills to its goal), or undoes it. */
class ToggleHabit : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as KairoApplication
        val id = parameters[HabitKey] ?: return
        val h = app.habits.habits.first().firstOrNull { it.id == id } ?: return
        val today = LocalDate.now()
        if (h.done(today)) app.habits.clear(id, today) else app.habits.swipe(h, today, done = true)
        updateHabitWidgets(context)
    }
}

suspend fun updateHabitWidgets(context: Context) {
    HabitsWidget().redraw(context, HabitsWidgetReceiver::class.java)
    HabitTickerWidget().redraw(context, HabitTickerWidgetReceiver::class.java)
}

class HabitsWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = HabitsWidget() }
class HabitTickerWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = HabitTickerWidget() }

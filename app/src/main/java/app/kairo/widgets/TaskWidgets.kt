@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.widgets

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.provider.CalendarContract
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.kairo.KairoApplication
import app.kairo.R
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// Task widgets beside Today (TodayWidget.kt): Progress, Next up and Streak.

// ───────── Progress · shape widget (2×2; 1×1) ─────────

internal class ProgressData(val done: Int, val total: Int)

internal class ProgressWidget : KairoWidget<ProgressData>() {
    override suspend fun load(context: Context): ProgressData {
        val t = (context.applicationContext as KairoApplication).repository.tasksNow().filter { it.due == LocalDate.now() && !it.archived }
        return ProgressData(t.count { it.done }, t.size)
    }

    @Composable
    override fun Content(context: Context, d: ProgressData, t: WTheme) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        val side = minOf(size.width, size.height)       // fills the cell on one axis
        val p = px(context, side)
        val progress = if (d.total == 0) 0f else d.done / d.total.toFloat()
        val left = d.total - d.done
        val k = side.value / 171f
        Box(GlanceModifier.fillMaxSize().clickable(openApp(context)), contentAlignment = Alignment.Center) {
            Box(GlanceModifier.size(side), contentAlignment = Alignment.Center) {
                Image(ImageProvider(shapeBitmap(MaterialShapes.Cookie9Sided, p)), null, GlanceModifier.fillMaxSize(), colorFilter = tint(c.primaryContainer))
                Image(ImageProvider(ringBitmap(p, progress, track = true)), null, GlanceModifier.fillMaxSize(), colorFilter = tint(c.onPrimaryContainer))
                Image(ImageProvider(ringBitmap(p, progress, track = false)), "${d.done} of ${d.total} tasks done", GlanceModifier.fillMaxSize(), colorFilter = tint(c.primary))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (d.total > 0 && left == 0) "✓" else "$left",
                        style = TextStyle(fontWeight = FontWeight.Bold, fontSize = (32 * k).coerceAtLeast(16f).sp, color = c.onPrimaryContainer))
                    if (side >= 90.dp) Text(if (d.total > 0 && left == 0) "all done" else "left today",
                        style = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, color = c.onPrimaryContainer))
                }
            }
        }
    }
}


/**
 * The Progress ring, as on the canvas (radius 52, stroke 8 in a 171 box): a plain track circle,
 * or the wavy progress arc (r = 52 + 2·sin 10t) from 12 o'clock. White, tinted by Glance.
 */
private fun ringBitmap(px: Int, progress: Float, track: Boolean): Bitmap {
    val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val k = px / 171f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 8 * k; strokeCap = Paint.Cap.ROUND
        color = if (track) android.graphics.Color.argb(41, 255, 255, 255) else android.graphics.Color.WHITE // 16% track
    }
    val c = Canvas(b)
    val mid = px / 2f
    if (track) c.drawCircle(mid, mid, 52 * k, paint)
    else if (progress > 0f) {
        val path = Path()
        val steps = (360 * progress).toInt().coerceAtLeast(2)
        for (i in 0..steps) {
            val t = i / 360.0 * 2 * PI
            val r = (52 + 2 * sin(10 * t)) * k
            val x = (mid + r * cos(t - PI / 2)).toFloat()
            val y = (mid + r * sin(t - PI / 2)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        c.drawPath(path, paint)
    }
    return b
}


// ───────── Next up · text (2×1; 4×1) ─────────

/** The next thing today: a timed task or a calendar event (whichever comes first), else the first untimed task. */
internal class NextData(val time: String?, val title: String?, val detail: String?, val action: Action?, val sunny: Bitmap)

internal class NextUpWidget : KairoWidget<NextData>() {
    override suspend fun load(context: Context): NextData {
        val app = context.applicationContext as KairoApplication
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val sunny = shapeBitmap(MaterialShapes.Sunny, px(context, 52.dp))
        val open = app.repository.tasksNow().filter { !it.done && !it.archived && it.due == today }
        val task = open.filter { it.time != null && !it.time.isBefore(now.toLocalTime().withSecond(0).withNano(0)) }.minByOrNull { it.time!! }
        val event = if (app.phoneCalendar.hasPermission())
            runCatching { app.phoneCalendar.events(today, today.plusDays(1)) }.getOrDefault(emptyList())
                .filter { !it.allDay && it.end.isAfter(now) }.minByOrNull { it.start }
        else null
        val taskAt = task?.let { LocalDateTime.of(today, it.time) }
        return when {
            event != null && (taskAt == null || event.start.isBefore(taskAt)) -> NextData(
                if (event.start.isBefore(now)) "Now" else timeText(context, event.start.toLocalTime(), ampm = true),
                event.title.ifBlank { "Event" }, event.calendar,
                actionStartActivity(Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)),
                sunny,
            )
            task != null -> NextData(timeText(context, task.time!!, ampm = true), task.title, inText(now, taskAt!!), openTask(context, task.id), sunny)
            open.isNotEmpty() -> open.first().let { NextData("Today", it.title, "${open.size} open today", openTask(context, it.id), sunny) }
            else -> NextData(null, null, null, null, sunny)
        }
    }

    private fun inText(now: LocalDateTime, at: LocalDateTime): String {
        val min = java.time.Duration.between(now, at).toMinutes()
        return when { min < 1 -> "now"; min < 60 -> "in $min min"; else -> "in ${min / 60} h ${if (min % 60 > 0) "${min % 60} min" else ""}".trim() }
    }

    @Composable
    override fun Content(context: Context, d: NextData, t: WTheme) {
        val c = GlanceTheme.colors
        val wide = LocalSize.current.width >= 220.dp
        Row(
            GlanceModifier.card(t).padding(start = 10.dp, end = 12.dp).clickable(d.action ?: openApp(context)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapeIcon(d.sunny, c.tertiary, R.drawable.ic_bolt, c.onTertiary, 52.dp, 22.dp)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(d.time ?: "Next up", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.tertiary), maxLines = 1)
                Text(d.title ?: "Nothing else today", style = TextStyle(fontSize = 14.sp, color = c.onSurface), maxLines = 1)
                if (wide && d.detail != null) Text(d.detail, style = TextStyle(fontSize = 12.sp, color = c.onSurfaceVariant), maxLines = 1)
            }
        }
    }
}

// ───────── Streak · shape widget (1×1) ─────────

/** Days in a row with at least one task finished (today counts once something's done; same rule as Stats). */
internal class StreakWidget : KairoWidget<Int>() {
    override suspend fun load(context: Context): Int {
        val zone = ZoneId.systemDefault()
        val days = (context.applicationContext as KairoApplication).repository.tasksNow()
            .mapNotNull { t -> t.completedAt?.takeIf { t.done }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } }.toSet()
        val today = LocalDate.now()
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    @Composable
    override fun Content(context: Context, d: Int, t: WTheme) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        val side = minOf(size.width, size.height)
        Box(GlanceModifier.fillMaxSize().clickable(openApp(context)), contentAlignment = Alignment.Center) {
            Box(GlanceModifier.size(side), contentAlignment = Alignment.Center) {
                Image(ImageProvider(shapeBitmap(MaterialShapes.Sunny, px(context, side))), "$d day streak", GlanceModifier.fillMaxSize(),
                    colorFilter = tint(c.tertiaryContainer))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(ImageProvider(R.drawable.ic_local_fire_department), null, GlanceModifier.size(20.dp), colorFilter = tint(c.onTertiaryContainer))
                    Text("$d", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.onTertiaryContainer))
                }
            }
        }
    }
}

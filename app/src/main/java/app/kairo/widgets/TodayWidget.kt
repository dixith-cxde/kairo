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
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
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

internal class TodayData(val open: List<Task>, val done: Int, val total: Int, val cookie: Bitmap)

internal class TodayWidget : KairoWidget<TodayData>() {
    override suspend fun load(context: Context): TodayData {
        val app = context.applicationContext as KairoApplication
        val today = LocalDate.now()
        val all = app.repository.tasks.first().filter { it.due != null && !it.due.isAfter(today) && !it.archived }
        val open = all.filter { !it.done }.sortedWith(compareBy<Task>({ it.due }, { it.time ?: LocalTime.MAX }))
        val done = all.count { it.done && it.due == today }
        return TodayData(open, done, done + open.size, shapeBitmap(MaterialShapes.Cookie4Sided, px(context, 40.dp)))
    }

    @Composable
    override fun Content(context: Context, d: TodayData, t: WTheme) {
        val size = LocalSize.current
        val small = size.width < 220.dp
        // Rows are at least 44dp, 3dp apart; extra height first adds rows, then grows them
        // (up to 56dp), so the card never ends in empty space. A 4×2 (~158dp) fits two.
        val avail = size.height.value - 20 - 40 - 6
        val rows = ((avail + 3) / 47).toInt().coerceIn(1, 6)
        val rowH = ((avail - 3 * (rows - 1)) / rows).coerceIn(minOf(44f, avail), 56f).dp
        val c = GlanceTheme.colors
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
            if (d.open.isEmpty()) Text("All done for today", style = TextStyle(fontSize = 14.sp, color = c.onSurfaceVariant), modifier = GlanceModifier.padding(start = 6.dp))
            val shown = d.open.take(rows)
            shown.forEachIndexed { i, task ->
                val seg = when {
                    shown.size == 1 -> R.drawable.wg_seg_single
                    i == 0 -> R.drawable.wg_seg_top
                    i == shown.lastIndex -> R.drawable.wg_seg_bottom
                    else -> R.drawable.wg_seg_mid
                }
                Row(
                    GlanceModifier.fillMaxWidth().height(rowH)
                        .background(ImageProvider(seg), ContentScale.FillBounds, tint(t.itemHigh))
                        .padding(end = 16.dp).clickable(openTask(context, task.id)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // A plain tap target, not a CheckBox: its checked-change response never reached
                    // the app on the vivo launcher (owner, 2026-12-04). Plain clicks do (the timer's).
                    Box(GlanceModifier.size(44.dp).clickable(actionRunCallback<CompleteTask>(actionParametersOf(TaskKey to task.id))), contentAlignment = Alignment.Center) {
                        Image(ImageProvider(R.drawable.ic_radio_button_unchecked), "Complete ${task.title}", GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(c.onSurfaceVariant))
                    }
                    Text(task.title, style = TextStyle(fontSize = 16.sp, color = c.onSurface), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                    if (!small && task.time != null) Text(timeText(context, task.time, ampm = false), style = TextStyle(fontSize = 14.sp, color = c.onSurfaceVariant))
                }
                if (i < shown.lastIndex) Spacer(GlanceModifier.height(3.dp))
            }
        }
    }
}

private val TaskKey = ActionParameters.Key<Long>("taskId")

class CompleteTask : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as KairoApplication
        val id = parameters[TaskKey] ?: return
        app.repository.task(id).first()?.takeIf { !it.done }?.let { app.repository.setDone(it, true) }
        updateAllWidgets(context)
    }
}


@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.widgets

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.format.DateFormat
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import app.kairo.MainActivity
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sin

/*
 * Kairo's home-screen widgets (canvas "Widgets" board, docs/05-widgets.md), built with Jetpack Glance.
 *
 * - Colors: the app's own scheme (seed or wallpaper, same as in the app) through GlanceTheme;
 *   containers are Kairo's neutral grays (rule 3). One solid primary action per widget at most.
 * - Shapes: the real MaterialShapes polygons, drawn to a white bitmap and tinted by Glance, so the
 *   Progress cookie and Streak sunny are the library shapes, not approximations.
 * - Glance can't animate, so the app's springs and the slow cookie spin don't exist here.
 */

// ───────── shared ─────────

internal fun openApp(context: Context, action: String? = null): Action =
    actionStartActivity(Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        action?.let { putExtra(MainActivity.EXTRA_ACTION, it) }
    })

internal fun openTask(context: Context, id: Long) = openApp(context, MainActivity.taskAction(id))

/** A MaterialShapes polygon as a white bitmap (tinted by Glance), fitted into a px × px square. */
internal fun shapeBitmap(poly: RoundedPolygon, px: Int): Bitmap {
    val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val path = poly.toPath(Path())
    val bounds = RectF().also { path.computeBounds(it, true) }
    path.transform(Matrix().apply { setRectToRect(bounds, RectF(0f, 0f, px.toFloat(), px.toFloat()), Matrix.ScaleToFit.CENTER) })
    Canvas(b).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    return b
}

internal fun px(context: Context, dp: Dp) = (dp.value * context.resources.displayMetrics.density).toInt().coerceIn(48, 720)

/** A library shape with an icon centered on it (the canvas's `.wsh`). */
@Composable
internal fun ShapeIcon(shape: Bitmap, fill: ColorProvider, icon: Int, iconColor: ColorProvider, size: Dp, iconSize: Dp) {
    Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        Image(ImageProvider(shape), null, GlanceModifier.fillMaxSize(), colorFilter = tint(fill))
        Image(ImageProvider(icon), null, GlanceModifier.size(iconSize), colorFilter = tint(iconColor))
    }
}

internal fun timeText(context: Context, t: LocalTime, ampm: Boolean): String =
    t.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else if (ampm) "h:mm a" else "h:mm", Locale.getDefault()))

/**
 * Refresh Kairo widgets. [tasks] / [money]: which data changed; [theme]: settings changed.
 * Quick add and Actions show no data, so they only redraw for a theme change.
 */
suspend fun updateAllWidgets(context: Context, tasks: Boolean = true, money: Boolean = true, theme: Boolean = true, habits: Boolean = true) {
    if (tasks || theme) {
        TodayWidget().redraw(context, TodayWidgetReceiver::class.java)
        ProgressWidget().redraw(context, ProgressWidgetReceiver::class.java)
        NextUpWidget().redraw(context, NextUpWidgetReceiver::class.java)
        StreakWidget().redraw(context, StreakWidgetReceiver::class.java)
    }
    if (money || theme) MoneyWidget().redraw(context, MoneyWidgetReceiver::class.java)
    if (tasks || money || theme) StatsWidget().redraw(context, StatsWidgetReceiver::class.java)
    if (theme) {
        QuickAddWidget().redraw(context, QuickAddWidgetReceiver::class.java)
        ActionsWidget().redraw(context, ActionsWidgetReceiver::class.java)
        updateTimerWidget(context)
    }
    if (habits || theme) updateHabitWidgets(context)
}

// ───────── receivers ─────────

class TodayWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodayWidget() }
class ProgressWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ProgressWidget() }
class MoneyWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MoneyWidget() }
class QuickAddWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = QuickAddWidget() }
class NextUpWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NextUpWidget() }
class StreakWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = StreakWidget() }
class StatsWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = StatsWidget() }
class ActionsWidgetReceiver : KairoWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ActionsWidget() }

/**
 * Picker previews from real content (Android 15+). The system rate-limits these calls, so each
 * widget is published once per app version + [PreviewRev]; failures retry on the next launch.
 * Older Androids (and any widget whose call failed) fall back to the XML previewLayout.
 */
private const val PreviewRev = 5 // 5: Today counts due-today only (2026-12-24)

suspend fun publishWidgetPreviews(context: Context) {
    if (android.os.Build.VERSION.SDK_INT < 35) return
    val prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode * 100 + PreviewRev
    val m = androidx.glance.appwidget.GlanceAppWidgetManager(context)
    listOf(
        TodayWidgetReceiver::class, ProgressWidgetReceiver::class, MoneyWidgetReceiver::class, QuickAddWidgetReceiver::class,
        NextUpWidgetReceiver::class, StreakWidgetReceiver::class, StatsWidgetReceiver::class, ActionsWidgetReceiver::class,
        HabitsWidgetReceiver::class, HabitTickerWidgetReceiver::class,
    ).forEach { r ->
        val key = "preview-${r.simpleName}"
        if (prefs.getLong(key, -1) == version) return@forEach
        val result = runCatching { m.setWidgetPreviews(r) }
            .onFailure { android.util.Log.w("KairoWidgets", "preview ${r.simpleName} failed", it) }.getOrNull()
        if (result == androidx.glance.appwidget.GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS) prefs.edit().putLong(key, version).apply()
        else android.util.Log.w("KairoWidgets", "preview ${r.simpleName}: result $result")
    }
}

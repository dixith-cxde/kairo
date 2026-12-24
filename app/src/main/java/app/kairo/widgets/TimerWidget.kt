@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.graphics.toArgb
import androidx.graphics.shapes.toPath
import app.kairo.KairoApplication
import app.kairo.MainActivity
import app.kairo.R
import app.kairo.data.settings.ThemeMode
import app.kairo.focus.FocusState
import app.kairo.focus.Phase
import app.kairo.ui.theme.kairoScheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * The Focus timer on the home screen: the official M3 Expressive diagonal Pill (MaterialShapes.Pill,
 * leaning bottom-left to top-right) in a fixed 2x2 cell, at its own proportions (owner, 2026-12-04: the
 * pill is diagonal, not a straight stadium). The content follows the diagonal like a weather pill
 * (owner, 2026-12-24): clock in the upper-right lobe, small round Start/Pause and Stop lower-left.
 *
 * A plain AppWidgetProvider, not Glance (owner, 2026-11-30: taps did nothing, time didn't sync).
 * Glance redraws through WorkManager, which battery-strict phones delay for minutes; here a tap is
 * a broadcast straight to this receiver, and the widget is redrawn on the spot with RemoteViews.
 * The clock is a native Chronometer, so it counts down by itself.
 */
class TimerWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = TimerWidgets.draw(context, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        TimerWidgets.draw(context, intArrayOf(id))

    override fun onReceive(context: Context, intent: Intent) {
        val focus = (context.applicationContext as KairoApplication).focus
        when (intent.action) {
            ACTION_TOGGLE -> { if (focus.state.value.running) focus.pause() else focus.start(); TimerWidgets.draw(context) }
            ACTION_STOP -> { focus.stopByUser(); TimerWidgets.draw(context) }
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_TOGGLE = "app.kairo.timer.TOGGLE"
        const val ACTION_STOP = "app.kairo.timer.STOP"
    }
}

/** Called by FocusController whenever the timer changes. */
fun updateTimerWidget(context: Context) = TimerWidgets.draw(context)

internal object TimerWidgets {
    fun draw(context: Context, only: IntArray? = null) {
        val mgr = AppWidgetManager.getInstance(context)
        val ids = only ?: mgr.getAppWidgetIds(ComponentName(context, TimerWidgetReceiver::class.java))
        if (ids.isEmpty()) return
        val app = context.applicationContext as KairoApplication
        val s = app.focus.state.value
        val settings = runCatching { runBlocking { app.settings.settings.first() } }.getOrNull()
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val dark = when (settings?.theme) { ThemeMode.Light -> false; ThemeMode.Dark -> true; else -> night }
        val scheme = settings?.let { kairoScheme(context, it, dark) } ?: return
        ids.forEach { id ->
            val alpha = WidgetPrefs.alpha(context, id)
            val o = mgr.getAppWidgetOptions(id)
            @Suppress("DEPRECATION")
            val sizes: List<SizeF> = o.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty().ifEmpty {
                listOf(SizeF(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160).toFloat(), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160).toFloat()))
            }
            val views = RemoteViews(sizes.associateWith { sz -> build(context, s, sz.width, sz.height, scheme, alpha) })
            runCatching { mgr.updateAppWidget(id, views) }
        }
    }

    private fun build(context: Context, s: FocusState, w: Float, h: Float, scheme: androidx.compose.material3.ColorScheme, alpha: Float): RemoteViews {
        val isBreak = s.phase == Phase.Break
        val bg = (if (isBreak) scheme.tertiaryContainer else scheme.primaryContainer).toArgb()
        val fg = (if (isBreak) scheme.onTertiaryContainer else scheme.onPrimaryContainer).toArgb()
        val v = RemoteViews(context.packageName, R.layout.widget_timer_square)

        val side = minOf(w, h)
        v.setImageViewBitmap(R.id.bg, pill(context, side, bg, alpha))
        v.setTextViewText(R.id.label, when (s.phase) { Phase.Idle -> "Focus"; Phase.Focus -> "Focus ${s.session}/${s.sessions}"; Phase.Break -> "Break" })
        v.setTextColor(R.id.label, fg)
        v.setChronometer(R.id.clock, SystemClock.elapsedRealtime() + s.leftMs(), null, s.running)
        v.setChronometerCountDown(R.id.clock, true)
        v.setTextColor(R.id.clock, fg)
        // MaterialShapes.Pill in a side × side square is two lobes of radius 0.43·side centred at
        // (0.57, 0.43) and (0.43, 0.57): the clock sits in the upper-right lobe, the buttons in the
        // lower-left one, like the big number and icon on a weather pill (owner, 2026-12-24).
        val ox = (w - side) / 2; val oy = (h - side) / 2
        place(v, R.id.clockBox, ox + side * 0.22f, oy + side * 0.15f, side * 0.68f, side * 0.38f)
        place(v, R.id.buttonBox, ox + side * 0.06f, oy + side * 0.54f, side * 0.66f, side * 0.30f)
        v.setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_SP, (side * 0.18f).coerceIn(20f, 36f))

        v.setImageViewResource(R.id.play, if (s.running) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled)
        v.setColorStateList(R.id.play, "setBackgroundTintList", ColorStateList.valueOf(scheme.primary.toArgb()))
        v.setColorStateList(R.id.play, "setImageTintList", ColorStateList.valueOf(scheme.onPrimary.toArgb()))
        v.setImageViewResource(R.id.stop, R.drawable.ic_stop_filled)
        v.setColorStateList(R.id.stop, "setBackgroundTintList", ColorStateList.valueOf(scheme.surface.toArgb()))
        v.setColorStateList(R.id.stop, "setImageTintList", ColorStateList.valueOf(scheme.onSurface.toArgb()))
        v.setViewVisibility(R.id.stop, if (s.phase == Phase.Idle) android.view.View.GONE else android.view.View.VISIBLE)

        v.setOnClickPendingIntent(R.id.play, broadcast(context, TimerWidgetReceiver.ACTION_TOGGLE, 1))
        v.setOnClickPendingIntent(R.id.stop, broadcast(context, TimerWidgetReceiver.ACTION_STOP, 2))
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(
            context, 3, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ACTION, MainActivity.ACTION_FOCUS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ))
        return v
    }

    private fun place(v: RemoteViews, id: Int, x: Float, y: Float, w: Float, h: Float) {
        val dp = TypedValue.COMPLEX_UNIT_DIP
        v.setViewLayoutMargin(id, RemoteViews.MARGIN_START, x, dp)
        v.setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, y, dp)
        v.setViewLayoutWidth(id, w, dp)
        v.setViewLayoutHeight(id, h, dp)
    }

    private fun broadcast(context: Context, action: String, code: Int) = PendingIntent.getBroadcast(
        context, code, Intent(context, TimerWidgetReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** MaterialShapes.Pill at its own proportions in a side × side dp square, in [color] at [alpha]. */
    private fun pill(context: Context, sideDp: Float, color: Int, alpha: Float): Bitmap {
        val d = context.resources.displayMetrics.density
        val scale = minOf(d, 600f / sideDp) // keep the bitmap small for RemoteViews
        val n = (sideDp * scale).toInt().coerceAtLeast(1)
        val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val path = MaterialShapes.Pill.toPath(Path())
        val bounds = RectF().also { path.computeBounds(it, true) }
        // CENTER keeps the shape's aspect ratio: no stretching, whatever the launcher's cell size.
        path.transform(Matrix().apply { setRectToRect(bounds, RectF(0f, 0f, n.toFloat(), n.toFloat()), Matrix.ScaleToFit.CENTER) })
        val a = (android.graphics.Color.alpha(color) * alpha.coerceIn(0f, 1f)).toInt()
        Canvas(b).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.alpha = a })
        return b
    }
}

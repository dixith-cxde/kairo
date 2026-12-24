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
import android.graphics.Paint
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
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
 * The Focus timer on the home screen: the M3 Expressive diagonal Pill, leaning bottom-left to
 * top-right, 3x2 by default and resizable (owner, 2026-12-24: 2x2 was too small). It is the
 * MaterialShapes.Pill construction (two lobes of radius 0.43) with the lobes pulled apart to fill
 * the width, so in a square cell it is exactly the library shape and it never looks stretched.
 * The content follows the diagonal: clock upper right, a wide Start/Pause and round Stop lower left.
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

        // A very wide or tall cell keeps a pill of at most 2:1, centred.
        val pw = minOf(w, h * 2f); val ph = minOf(h, w)
        val wide = pw >= ph * 1.25f
        v.setImageViewBitmap(R.id.bg, pill(context, pw, ph, bg, alpha))
        v.setTextViewText(R.id.label, when (s.phase) { Phase.Idle -> "Focus"; Phase.Focus -> "Focus ${s.session}/${s.sessions}"; Phase.Break -> "Break" })
        v.setTextColor(R.id.label, fg)
        v.setChronometer(R.id.clock, SystemClock.elapsedRealtime() + s.leftMs(), null, s.running)
        v.setChronometerCountDown(R.id.clock, true)
        v.setTextColor(R.id.clock, fg)
        val ox = (w - pw) / 2; val oy = (h - ph) / 2
        val btn = (ph * 0.29f).coerceIn(36f, 72f)
        val hours = s.leftMs() >= 3_600_000 // "1:20:42" needs a smaller size
        if (wide) {
            place(v, R.id.clockBox, ox + pw * 0.28f, oy + ph * 0.09f, pw * 0.62f, ph * 0.45f)
            place(v, R.id.buttonBox, ox + ph * 0.13f, oy + ph * 0.55f, btn * 2.6f + 8f, btn)
        } else {
            place(v, R.id.clockBox, ox + pw * 0.22f, oy + ph * 0.15f, pw * 0.68f, ph * 0.38f)
            place(v, R.id.buttonBox, ox + pw * 0.06f, oy + ph * 0.54f, pw * 0.66f, btn)
        }
        val clock = if (wide) minOf(ph * 0.29f, pw * 0.19f) else ph * 0.18f
        v.setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_SP, (if (hours) clock * 0.72f else clock).coerceIn(18f, 64f))
        v.setTextViewTextSize(R.id.label, TypedValue.COMPLEX_UNIT_SP, if (wide) 15f else 13f)
        size(v, R.id.play, if (wide) btn * 1.6f else btn, btn)
        size(v, R.id.stop, btn, btn)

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
        size(v, id, w, h)
    }

    private fun size(v: RemoteViews, id: Int, w: Float, h: Float) {
        v.setViewLayoutWidth(id, w, TypedValue.COMPLEX_UNIT_DIP)
        v.setViewLayoutHeight(id, h, TypedValue.COMPLEX_UNIT_DIP)
    }

    private fun broadcast(context: Context, action: String, code: Int) = PendingIntent.getBroadcast(
        context, code, Intent(context, TimerWidgetReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** The leaning pill in a w × h dp box: lobes of radius 0.43 × the short side, in opposite corners. */
    private fun pill(context: Context, w: Float, h: Float, color: Int, alpha: Float): Bitmap {
        val scale = minOf(context.resources.displayMetrics.density, 600f / maxOf(w, h)) // keep the bitmap small for RemoteViews
        val pw = w * scale; val ph = h * scale
        val b = Bitmap.createBitmap(pw.toInt().coerceAtLeast(1), ph.toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val r = 0.43f * minOf(pw, ph)
        val a = (android.graphics.Color.alpha(color) * alpha.coerceIn(0f, 1f)).toInt()
        Canvas(b).drawLine(r, ph - r, pw - r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; this.alpha = a; strokeWidth = 2 * r; strokeCap = Paint.Cap.ROUND
        })
        return b
    }
}

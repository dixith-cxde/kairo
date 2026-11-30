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
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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
import androidx.glance.color.ColorProvider as DayNight

// ───────── Timer · the Focus timer with start/pause and stop (2×2) ─────────

/**
 * A bold pill (owner, 2026-11-30): wide 2×1, tall 1×2 / 2×3, or square 2×2. Same timer as the Focus tab (FocusController). The clock is a native Chronometer inside the
 * widget, so it counts down on the home screen by itself; the widget is only redrawn when the
 * timer starts, pauses, stops or changes phase.
 */
internal class TimerWidget : KairoWidget<app.kairo.focus.FocusState>() {
    override suspend fun load(context: Context) = (context.applicationContext as KairoApplication).focus.state.value

    @Composable
    override fun Content(context: Context, d: app.kairo.focus.FocusState, t: WTheme) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        val w = size.width; val h = size.height
        val short = minOf(w, h)
        val isBreak = d.phase == app.kairo.focus.Phase.Break
        val label = when (d.phase) {
            app.kairo.focus.Phase.Idle -> "Focus"
            app.kairo.focus.Phase.Focus -> "Focus ${d.session}/${d.sessions}"
            app.kairo.focus.Phase.Break -> "Break"
        }
        val wide = w >= h * 1.6f
        val tall = h >= w * 1.4f
        // The clock: a native Chronometer counting down on its own; base = now + time left, taken at
        // every redraw, so it matches the app (Glance itself can't tick).
        val clockSp = when {
            wide -> (h.value * 0.42f).coerceIn(20f, 44f)
            tall -> (w.value * 0.30f).coerceIn(18f, 48f)
            else -> (short.value * 0.26f).coerceIn(24f, 60f)
        }
        val clock = android.widget.RemoteViews(context.packageName, R.layout.widget_timer_clock).apply {
            setChronometer(R.id.clock, android.os.SystemClock.elapsedRealtime() + d.leftMs(), null, d.running)
            setChronometerCountDown(R.id.clock, true)
            setTextColor(R.id.clock, (if (isBreak) c.onTertiaryContainer else c.onPrimaryContainer).getColor(context).toArgb())
            setTextViewTextSize(R.id.clock, android.util.TypedValue.COMPLEX_UNIT_SP, clockSp)
        }
        val open = openApp(context, MainActivity.ACTION_FOCUS)
        val bg = if (isBreak) c.tertiaryContainer else c.primaryContainer
        val fg = if (isBreak) c.onTertiaryContainer else c.onPrimaryContainer
        val btn = (short.value * if (wide) 0.62f else 0.30f).coerceIn(36f, 64f).dp
        // A bold pill on any size (owner, 2026-11-30): radius = half the short side.
        val shell = GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(if (wide || tall) pillRadius(w, h) else short * 0.34f).background(bg)

        @Composable fun Play() = Box(
            GlanceModifier.size(btn).cornerRadius(btn / 2).background(c.primary).clickable(actionRunCallback<TimerToggle>()),
            contentAlignment = Alignment.Center,
        ) { Image(ImageProvider(if (d.running) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled), if (d.running) "Pause" else "Start", GlanceModifier.size(btn * 0.5f), colorFilter = tint(c.onPrimary)) }
        @Composable fun Stop() = Box(
            GlanceModifier.size(btn).cornerRadius(btn / 2).background(c.surface).clickable(actionRunCallback<TimerStop>()),
            contentAlignment = Alignment.Center,
        ) { Image(ImageProvider(R.drawable.ic_stop_filled), "Stop", GlanceModifier.size(btn * 0.45f), colorFilter = tint(c.onSurface)) }
        @Composable fun Label() = Text(label, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = fg), maxLines = 1)

        when {
            wide -> Row(shell.padding(start = h * 0.38f, end = h * 0.18f), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight().clickable(open)) {
                    if (h >= 64.dp) Label()
                    androidx.glance.appwidget.AndroidRemoteViews(clock)
                }
                Play()
                if (d.phase != app.kairo.focus.Phase.Idle) { Spacer(GlanceModifier.width(6.dp)); Stop() }
            }
            tall -> Column(shell.padding(vertical = w * 0.22f, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Label()
                Box(GlanceModifier.fillMaxWidth().defaultWeight().clickable(open), contentAlignment = Alignment.Center) {
                    androidx.glance.appwidget.AndroidRemoteViews(clock)
                }
                Play()
                if (d.phase != app.kairo.focus.Phase.Idle) { Spacer(GlanceModifier.height(6.dp)); Stop() }
            }
            else -> Column(shell.padding(short * 0.12f), horizontalAlignment = Alignment.CenterHorizontally) {
                Label()
                Box(GlanceModifier.fillMaxWidth().defaultWeight().clickable(open), contentAlignment = Alignment.Center) {
                    androidx.glance.appwidget.AndroidRemoteViews(clock)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Play()
                    if (d.phase != app.kairo.focus.Phase.Idle) { Spacer(GlanceModifier.width(8.dp)); Stop() }
                }
            }
        }
    }
}

class TimerToggle : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val f = (context.applicationContext as KairoApplication).focus
        if (f.state.value.running) f.pause() else f.start()
    }
}

class TimerStop : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        (context.applicationContext as KairoApplication).focus.stopByUser()
    }
}

/** Called by FocusController whenever the timer changes. */
suspend fun updateTimerWidget(context: Context) = TimerWidget().redraw(context, TimerWidgetReceiver::class.java)


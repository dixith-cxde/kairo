package app.kairo.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.unit.ColorProvider
import app.kairo.KairoApplication
import app.kairo.data.model.ListColor
import app.kairo.data.settings.ThemeMode
import androidx.compose.ui.graphics.Color
import app.kairo.ui.theme.KairoDarkColorTokens
import app.kairo.ui.theme.KairoLightColorTokens
import app.kairo.ui.theme.kairoScheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.glance.color.ColorProvider as DayNight

/**
 * Theme for one render: GlanceTheme colors + Kairo's item / itemHigh surfaces, honoring the app's
 * theme setting. [accent]: a list/habit colour as the app shows it; [onAccent]: text/icon on it.
 */
internal class WTheme(
    val colors: ColorProviders, val item: ColorProvider, val itemHigh: ColorProvider,
    val accent: (ListColor) -> ColorProvider, val onAccent: ColorProvider,
)

/** [alpha]: the widget's background opacity, 0 (none) to 1 (its own widget settings). */
internal suspend fun widgetTheme(context: Context, alpha: Float = 1f): WTheme {
    val s = (context.applicationContext as KairoApplication).settings.settings.first()
    val light = kairoScheme(context, s, false)
    val dark = kairoScheme(context, s, true)
    val l = KairoLightColorTokens
    val d = KairoDarkColorTokens
    val kl = l.themed(light, false); val kd = d.themed(dark, true)
    // Same surface ladder as the app (KairoColors.themed): rows = surfaceContainer, raised = High.
    val li = kl.item.copy(alpha = alpha); val di = kd.item.copy(alpha = alpha)
    val onL = Color.White; val onD = Color(0xFF1B1B1B) // HabitLook.onColor
    return when (s.theme) {
        ThemeMode.Dark -> WTheme(androidx.glance.material3.ColorProviders(dark, dark), ColorProvider(di), ColorProvider(kd.itemHigh),
            { ColorProvider(kd.accent(it)) }, ColorProvider(onD))
        ThemeMode.Light -> WTheme(androidx.glance.material3.ColorProviders(light, light), ColorProvider(li), ColorProvider(kl.itemHigh),
            { ColorProvider(kl.accent(it)) }, ColorProvider(onL))
        ThemeMode.System -> WTheme(
            androidx.glance.material3.ColorProviders(light, dark),
            DayNight(day = li, night = di), DayNight(day = kl.itemHigh, night = kd.itemHigh),
            { DayNight(day = kl.accent(it), night = kd.accent(it)) }, DayNight(day = onL, night = onD),
        )
    }
}

internal fun tint(c: ColorProvider) = ColorFilter.tint(c)

/**
 * The widget's background. Its shape follows its size (owner, 2026-11-30): a 2×1 or 1×2 is a full
 * pill, a 2×2 a big 48dp rounded square, larger widgets keep the system widget radius.
 */
@Composable
internal fun GlanceModifier.card(t: WTheme): GlanceModifier {
    val s = LocalSize.current
    val short = minOf(s.width, s.height)
    val m = fillMaxSize().appWidgetBackground().background(t.item)
    return when {
        short < 100.dp -> m.cornerRadius(short / 2).padding(horizontal = short * 0.2f) // pill: keep content off the round ends
        maxOf(s.width, s.height) <= 220.dp -> m.cornerRadius(minOf(48.dp, short / 2))
        else -> m.cornerRadius(android.R.dimen.system_app_widget_background_radius)
    }
}

/** Full pill whatever the size (the timer): radius = half the short side. */
internal fun pillRadius(w: Dp, h: Dp): Dp = minOf(w, h) / 2

// ───────── per-widget settings ─────────

internal object WidgetPrefs {
    private fun prefs(c: Context) = c.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    fun alpha(c: Context, appWidgetId: Int): Float = prefs(c).getFloat("alpha-$appWidgetId", 1f)
    fun setAlpha(c: Context, appWidgetId: Int, a: Float) = prefs(c).edit().putFloat("alpha-$appWidgetId", a.coerceIn(0f, 1f)).apply()
    /** The habit a Habit ticker widget checks off; -1 = not chosen yet. */
    fun habit(c: Context, appWidgetId: Int): Long = prefs(c).getLong("habit-$appWidgetId", -1)
    fun setHabit(c: Context, appWidgetId: Int, id: Long) = prefs(c).edit().putLong("habit-$appWidgetId", id).apply()
}

/**
 * One redraw at a time. Glance allows one composition per widget id: Android's update broadcast and
 * the app's own data-change redraw used to overlap at app start, and the second failed with
 * "Another session for N has started", so that change never reached the home screen.
 */
private val redrawLock = Mutex()

/** Bumped on every redraw so running widget sessions load fresh data (see [KairoWidget]). */
internal object WidgetTick { val flow = MutableStateFlow(0) }

/**
 * Redraws the widgets placed from [receiver] (or just [only]) right now: each is composed to
 * RemoteViews here and handed to AppWidgetManager. No Glance session, so no WorkManager: vivo's
 * battery rules held those back for minutes, so ticks and changes looked lost (owner, 2026-12-04).
 * The ids come from Android itself (Glance's stored map went stale and drew the timer into others).
 */
internal suspend fun GlanceAppWidget.redraw(context: Context, receiver: Class<*>, only: IntArray? = null) = redrawLock.withLock {
    val mgr = AppWidgetManager.getInstance(context)
    val ids = only ?: mgr.getAppWidgetIds(ComponentName(context, receiver))
    if (ids.isEmpty()) return@withLock
    WidgetTick.flow.value++
    val glance = GlanceAppWidgetManager(context)
    ids.forEach { id ->
        runCatching {
            val o = mgr.getAppWidgetOptions(id)
            val gid = glance.getGlanceIdBy(id)
            @Suppress("DEPRECATION")
            val sizes: List<SizeF> = o.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty().ifEmpty {
                listOf(SizeF(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).toFloat(), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110).toFloat()))
            }
            val views = sizes.distinct().associateWith { sz -> compose(context, gid, o, DpSize(sz.width.dp, sz.height.dp)) }
            mgr.updateAppWidget(id, if (views.size == 1) views.values.first() else RemoteViews(views))
        }.onFailure { Log.w("KairoWidget", "redraw $id failed", it) }
    }
}

/**
 * Every Kairo Glance widget's receiver: Android's "update" and resize draw straight away through
 * [redraw] instead of starting a Glance session (see there).
 */
abstract class KairoWidgetReceiver : GlanceAppWidgetReceiver() {
    // Taken in onReceive, before Glance: its own receiver already holds the broadcast open (goAsync)
    // and finishes it itself, so drawing from onUpdate finished it twice and crashed.
    override fun onReceive(context: Context, intent: android.content.Intent) {
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE ->
                intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)?.let { draw(context, it) } ?: super.onReceive(context, intent)
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED ->
                draw(context, intArrayOf(intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)))
            else -> super.onReceive(context, intent)
        }
    }

    private fun draw(context: Context, ids: IntArray) {
        val pending = goAsync()
        (context.applicationContext as KairoApplication).appScope.launch {
            try { glanceAppWidget.redraw(context, this@KairoWidgetReceiver.javaClass, ids) } finally { pending.finish() }
        }
    }
}

/**
 * Each widget loads its data, then renders it for the home screen and the picker preview.
 * Glance keeps a widget's session alive between updates and only recomposes it, so data loaded once
 * went stale: the timer kept its old state, Start/Pause/Stop seemed to do nothing and the clock
 * drifted (owner report, 2026-11-30). Now every redraw reloads the data and the theme.
 */
internal abstract class KairoWidget<D> : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    abstract suspend fun load(context: Context): D
    /** Data for one placed widget (the Habit ticker's habit is per widget); -1 = the picker preview. */
    open suspend fun loadFor(context: Context, appWidgetId: Int): D = load(context)
    @Composable abstract fun Content(context: Context, d: D, t: WTheme)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        render(context, appWidgetId) { WidgetPrefs.alpha(context, appWidgetId) }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) = render(context, -1) { 1f }

    private suspend fun render(context: Context, appWidgetId: Int, alpha: () -> Float) {
        val first = widgetTheme(context, alpha()) to loadFor(context, appWidgetId)
        provideContent {
            val tick by WidgetTick.flow.collectAsState()
            var now by remember { mutableStateOf(first) }
            // Reload only on a later tick: the first frame already has fresh data, and swapping it
            // straight away changed the tree while Glance was copying it (ConcurrentModificationException,
            // a blank widget).
            val startTick = remember { tick }
            LaunchedEffect(tick) { if (tick != startTick) now = widgetTheme(context, alpha()) to loadFor(context, appWidgetId) }
            GlanceTheme(colors = now.first.colors) { Content(context, now.second, now.first) }
        }
    }
}

package app.kairo.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.kairo.KairoApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Debug only. Hosts each Kairo widget at launcher-like cell sizes (one cell ≈ 79dp) so layouts can be
 * checked by screenshot. Start: `adb shell am start -n app.kairo/.widgets.WidgetGalleryActivity --es only habits`.
 */
class WidgetGalleryActivity : Activity() {
    private lateinit var host: AppWidgetHost

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        host = AppWidgetHost(this, 4242).also { it.deleteHost() }
        val mgr = AppWidgetManager.getInstance(this)
        val only = intent.getStringExtra("only")
        val all = listOf(
            "quick" to Triple(QuickAddWidgetReceiver::class.java, listOf(4 to 1, 2 to 1), null),
            "actions" to Triple(ActionsWidgetReceiver::class.java, listOf(4 to 1, 4 to 2, 2 to 1, 2 to 2), null),
            "habits" to Triple(HabitsWidgetReceiver::class.java, listOf(4 to 2, 4 to 3, 4 to 1, 3 to 1, 2 to 2), null),
            "ticker" to Triple(HabitTickerWidgetReceiver::class.java, listOf(1 to 1, 2 to 2, 1 to 1), "ticker"),
            "timer" to Triple(TimerWidgetReceiver::class.java, listOf(3 to 2, 2 to 2, 4 to 2), null),
            "today" to Triple(TodayWidgetReceiver::class.java, listOf(4 to 3, 2 to 2), null),
        ).filter { only == null || it.first == only }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(48), dp(16), dp(48)) }
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.rgb(40, 40, 40)); addView(col) })
        val app = application as KairoApplication
        app.appScope.launch {
            val habits = app.habits.habits.first()
            runOnUiThread {
                all.forEach { (name, spec) ->
                    val (cls, sizes, kind) = spec
                    val provider = ComponentName(this@WidgetGalleryActivity, cls)
                    sizes.forEachIndexed { n, (cw, ch) ->
                        val w = cw * 79f; val h = ch * 79f
                        val id = host.allocateAppWidgetId()
                        val opts = Bundle().apply {
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w.toInt()); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w.toInt())
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h.toInt()); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h.toInt())
                            putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(w, h)))
                        }
                        if (!mgr.bindAppWidgetIdIfAllowed(id, provider, opts)) { col.addView(label("$name: bind refused (run grantbind)")); return@forEachIndexed }
                        // Ticker: first habit, then the second one, then none (the "pick" state).
                        if (kind == "ticker") habits.getOrNull(n)?.let { WidgetPrefs.setHabit(this@WidgetGalleryActivity, id, it.id) }
                        col.addView(label("$name ${cw}×$ch"))
                        val v = host.createView(this@WidgetGalleryActivity, id, mgr.getAppWidgetInfo(id))
                        v.setPadding(0, 0, 0, 0) // launchers report sizes without the host's default padding
                        col.addView(v, LinearLayout.LayoutParams(dp(w), dp(h)).apply { bottomMargin = dp(12) })
                        sendBroadcast(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setComponent(provider)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id)))
                    }
                }
            }
        }
    }

    override fun onStart() { super.onStart(); host.startListening() }
    override fun onStop() { super.onStop(); host.stopListening() }
    override fun onDestroy() { if (isFinishing) host.deleteHost(); super.onDestroy() }

    private fun label(s: String) = TextView(this).apply { text = s; setTextColor(Color.LTGRAY); textSize = 12f }
    private fun dp(v: Number) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}

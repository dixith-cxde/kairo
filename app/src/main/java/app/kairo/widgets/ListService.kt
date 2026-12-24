package app.kairo.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceComponents
import androidx.glance.appwidget.GlanceRemoteViewsService
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap

/**
 * Hands a scrolling widget's rows to the launcher (Android 12 only; later versions get the rows
 * inside the update itself). Glance's own service starts a WorkManager session each time the
 * launcher asks, and vivo holds those back for minutes, so the rows sat on "Loading…" after an
 * update or restart (2026-12-24). [redraw] has already prepared the rows, so this answers at once,
 * and draws the widget first only when the app's process has just started and has none yet.
 *
 * [GlanceComponents] is meant for Google's own libraries (lint: RestrictedApi), so a Glance update may
 * change it: check the Today widget on an Android 12 phone after one.
 */
class ListService : GlanceRemoteViewsService() {
    override fun onGetViewFactory(intent: Intent?): RemoteViewsFactory {
        val rows = super.onGetViewFactory(intent)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        return object : RemoteViewsFactory by rows {
            override fun onDataSetChanged() {
                if (id !in drawn) runBlocking { TodayWidget().redraw(this@ListService, TodayWidgetReceiver::class.java, intArrayOf(id)) }
            }
            // Glance would drop the prepared rows here, but the launcher reconnects and asks again.
            override fun onDestroy() = Unit
        }
    }

    companion object {
        /** Widgets drawn since the process started, so their rows are ready. */
        internal val drawn: MutableSet<Int> = ConcurrentHashMap.newKeySet()

        /** Glance's usual parts, with this service for the rows. */
        @android.annotation.SuppressLint("RestrictedApi")
        internal fun components(context: Context) = GlanceComponents.getDefault(context).let {
            GlanceComponents(it.actionTrampolineActivity, it.invisibleActionTrampolineActivity, it.actionCallbackBroadcastReceiver, ComponentName(context, ListService::class.java))
        }
    }
}

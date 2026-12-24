package app.kairo.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionSendBroadcast
import app.kairo.KairoApplication
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Taps on a widget's task check and habit tick. These used to be Glance action callbacks, which
 * never ran on the owner's vivo launcher (owner, 2026-12-24: ticking a task on the widget did
 * nothing). The timer widget's buttons always worked, and they are plain broadcasts to our own
 * receiver, so these are now the same. Each tap carries its own data URI, so every row gets its
 * own PendingIntent instead of all sharing the first one.
 */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1L).takeIf { it > 0 } ?: return
        val app = context.applicationContext as KairoApplication
        val pending = goAsync()
        app.appScope.launch {
            try {
                when (intent.action) {
                    ACTION_COMPLETE_TASK -> {
                        val task = app.repository.tasksNow().firstOrNull { it.id == id }?.takeIf { !it.done } ?: return@launch
                        // Shown done for a second, then it drops off the list (TodayWidget.lingering).
                        TodayWidget.lingering += id
                        app.repository.setDone(task, true)
                        updateAllWidgets(context, money = false, theme = false, habits = false)
                        delay(1_000)
                        TodayWidget.lingering -= id
                        TodayWidget().redraw(context, TodayWidgetReceiver::class.java)
                    }
                    ACTION_TOGGLE_HABIT -> {
                        val h = app.habits.habitsNow().firstOrNull { it.id == id } ?: return@launch
                        val today = LocalDate.now()
                        if (h.done(today)) app.habits.clear(id, today) else app.habits.swipe(h, today, done = true)
                        updateHabitWidgets(context)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_COMPLETE_TASK = "app.kairo.widget.COMPLETE_TASK"
        const val ACTION_TOGGLE_HABIT = "app.kairo.widget.TOGGLE_HABIT"
        private const val EXTRA_ID = "id"

        private fun send(context: Context, action: String, id: Long): Action = actionSendBroadcast(
            Intent(context, WidgetActionReceiver::class.java).setAction(action)
                .setData(Uri.parse("kairo://widget/$action/$id")).putExtra(EXTRA_ID, id),
        )

        fun completeTask(context: Context, id: Long): Action = send(context, ACTION_COMPLETE_TASK, id)
        fun toggleHabit(context: Context, id: Long): Action = send(context, ACTION_TOGGLE_HABIT, id)
    }
}

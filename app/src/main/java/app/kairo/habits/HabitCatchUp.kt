package app.kairo.habits

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.kairo.KairoApplication
import app.kairo.MainActivity
import app.kairo.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Evening catch-up (owner, 2026-12-12; on by default, Settings → Reminders): one notification at
 * 8 PM listing the habits still open today, instead of a ping per habit. Left out: habits done or
 * swiped "not done", paused or not due today, a weekly goal already met, and habits whose own
 * reminder is at 8 PM or later (they still get that reminder).
 */
object HabitCatchUp {
    val AT: LocalTime = LocalTime.of(20, 0)
    private const val CODE = 7_900_000
    const val NOTE = 7_900_001

    /** The habits the 8 PM note would list on [day]. */
    fun open(habits: List<Habit>, day: LocalDate): List<Habit> = habits.filter { h ->
        !h.archived && h.scheduled(day) && !h.settled(day) &&
            (h.perWeek == null || h.weekDone(day, day) < h.perWeek!!) &&
            HabitReminders.times(h).none { it >= AT } // its own reminder at or after 8 PM covers it
    }

    /** Sets the next 8 PM alarm, or cancels it when [on] is false. */
    fun schedule(context: Context, on: Boolean) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, CODE, Intent(context, HabitCatchUpReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.cancel(pi)
        if (!on) { NotificationManagerCompat.from(context).cancel(NOTE); return }
        val now = LocalDateTime.now()
        val today = LocalDateTime.of(now.toLocalDate(), AT)
        val at = if (today.isAfter(now)) today else today.plusDays(1)
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }
}

/** 8 PM: list today's open habits (if any) and set tomorrow's alarm. */
class HabitCatchUpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as KairoApplication
        val pending = goAsync()
        app.appScope.launch {
            try {
                val s = app.settings.settings.first()
                if (s.habitCatchUp) {
                    val open = HabitCatchUp.open(app.habits.habits.first(), LocalDate.now())
                    if (open.isNotEmpty()) notify(context, open, s.appLock)
                }
                HabitCatchUp.schedule(context, s.habitCatchUp)
            } finally { pending.finish() }
        }
    }

    private fun notify(context: Context, open: List<Habit>, private: Boolean) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val tap = PendingIntent.getActivity(
            context, HabitCatchUp.NOTE, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (open.size == 1) "1 habit left today" else "${open.size} habits left today"
        val names = open.joinToString(", ") { it.name }
        val n = NotificationCompat.Builder(context, HabitReminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_task_alt)
            .setContentTitle(title)
            .setContentText(names)
            .setStyle(NotificationCompat.InboxStyle().also { st -> open.take(6).forEach { st.addLine(it.name) } })
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(tap).setAutoCancel(true)
            .apply {
                if (private) setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(
                    NotificationCompat.Builder(context, HabitReminders.CHANNEL).setSmallIcon(R.drawable.ic_task_alt)
                        .setContentTitle(title).setContentText("Unlock to see them").build(),
                )
            }
            .build()
        NotificationManagerCompat.from(context).notify(HabitCatchUp.NOTE, n)
    }
}

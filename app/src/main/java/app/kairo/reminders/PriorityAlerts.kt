package app.kairo.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.data.db.EventPriorityEntity
import app.kairo.data.model.Priority
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Full-screen alerts (owner, 2026-12-23): a task or event with Medium or High priority opens a whole
 * page when its time comes, like Samsung Reminder's high-priority reminders, even with the app closed.
 *
 * How it stays cheap: one exact alarm per item (AlarmManager), nothing polls. When the alarm fires
 * and the phone is idle (locked/screen-off, or on Home/Kairo) with "Display over other apps" allowed,
 * Kairo opens [AlertActivity] directly without showing a notification first; if the user dismisses
 * that page without acting, [AlertActivity] posts a quiet fallback notification. If overlay access
 * is off while locked/screen-off, Android requires a notification with a full-screen intent to open
 * the page, which [AlertActivity] clears once visible. When another app is open, only a heads-up
 * notification is posted.
 */
object PriorityAlerts {
    const val CHANNEL = "alerts"
    const val EXTRA_KIND = "kind"
    const val EXTRA_ID = "id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_TEXT = "text"
    const val EXTRA_PRIORITY = "priority"
    const val EXTRA_BEGIN = "begin"
    const val EXTRA_PRIVATE = "private"
    const val KIND_TASK = "task"
    const val KIND_EVENT = "event"

    fun wantsFullScreen(p: Priority) = p == Priority.Medium || p == Priority.High

    /** Notification ids / request codes for events live above task ids. */
    fun eventCode(eventId: Long) = 1_000_000 + (eventId % 1_000_000).toInt()

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, "Priority alerts (full screen)", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Medium and high priority tasks and events"
            enableVibration(true)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** Can Android show the page over the lock screen (Android 14+ lets the user turn this off)? */
    fun canFullScreen(context: Context) =
        Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun canOverlay(context: Context) = Settings.canDrawOverlays(context)

    /** Has the user granted Usage access so Kairo can tell Home screen apart from other apps? */
    fun canUsageStats(context: Context): Boolean {
        val appOps = context.getSystemService(android.app.AppOpsManager::class.java)
        val mode = appOps.unsafeCheckOpNoThrow(
            android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName,
        )
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }

    /**
     * Returns true when no third-party app is currently in the foreground (Home launcher, Kairo
     * itself, or no recent app resumed). Requires Usage access; returns false safely otherwise so
     * other apps are never interrupted.
     */
    private fun isHomeOrKairo(context: Context): Boolean {
        if (!canUsageStats(context)) return false
        return runCatching {
            val usm = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 60 * 60_000L, now)
            val event = android.app.usage.UsageEvents.Event()
            var lastPkg: String? = null
            var lastTs = -1L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED && event.timeStamp >= lastTs) {
                    lastTs = event.timeStamp
                    lastPkg = event.packageName
                }
            }
            if (lastPkg == null || lastPkg == context.packageName) return@runCatching true
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val homePkgs = context.packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
            lastPkg in homePkgs
        }.getOrDefault(false)
    }

    fun show(context: Context, kind: String, id: Long, title: String, text: String, priority: Priority, begin: Long = 0, private: Boolean = false) {
        val page = alertIntent(context, kind, id, title, text, priority, begin, private)
        val interactive = context.getSystemService(PowerManager::class.java).isInteractive
        val locked = context.getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
        val canFullScreenNow = !interactive || locked || isHomeOrKairo(context)
        if (canFullScreenNow && canOverlay(context)) {
            val launched = runCatching { context.startActivity(page) }.isSuccess
            if (launched) return
        }
        // Locked/screen-off without overlay permission: Android requires a notification with a
        // full-screen intent to open AlertActivity (AlertActivity clears it once visible).
        // Unlocked inside another app (or without Usage access): post a regular heads-up notification.
        postNotification(
            context, kind, id, title, text, priority, begin, private,
            fullScreen = !interactive || locked,
        )
    }

    /**
     * Posts the priority alert as a notification. When [fullScreen] is false (used when another
     * app is open or when the user dismissed [AlertActivity]), it stays in the shade instead of
     * re-opening the full-screen page. [silent] skips re-ringing/buzzing for post-dismissal notices.
     */
    fun postNotification(
        context: Context,
        kind: String,
        id: Long,
        title: String,
        text: String,
        priority: Priority,
        begin: Long = 0,
        private: Boolean = false,
        fullScreen: Boolean = false,
        silent: Boolean = false,
    ): Boolean {
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return false
        val code = if (kind == KIND_EVENT) eventCode(id) else id.toInt()
        val page = alertIntent(context, kind, id, title, text, priority, begin, private)
        val pi = PendingIntent.getActivity(context, code, page, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (private) "Priority reminder" else title)
            .setContentText(if (private) "Unlock to see it" else text)
            .setCategory(if (kind == KIND_EVENT) NotificationCompat.CATEGORY_EVENT else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (silent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_MAX)
            .setContentIntent(pi)
            .setAutoCancel(true)
        if (fullScreen) builder.setFullScreenIntent(pi, true)
        if (silent) builder.setSilent(true)
        if (kind == KIND_TASK) {
            fun action(a: String) = PendingIntent.getBroadcast(
                context, (id * 10 + a.length).toInt(),
                Intent(context, ReminderActionReceiver::class.java).setAction(a).putExtra(ReminderScheduler.EXTRA_TASK, id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Done", action(ReminderScheduler.ACTION_DONE))
            builder.addAction(0, "Snooze 10 min", action(ReminderScheduler.ACTION_SNOOZE))
        }
        NotificationManagerCompat.from(context).notify(code, builder.build())
        return true
    }

    private fun alertIntent(
        context: Context,
        kind: String,
        id: Long,
        title: String,
        text: String,
        priority: Priority,
        begin: Long,
        private: Boolean,
    ): Intent = Intent(context, AlertActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        .putExtra(EXTRA_KIND, kind)
        .putExtra(EXTRA_ID, id)
        .putExtra(EXTRA_TITLE, title)
        .putExtra(EXTRA_TEXT, text)
        .putExtra(EXTRA_PRIORITY, priority.name)
        .putExtra(EXTRA_BEGIN, begin)
        .putExtra(EXTRA_PRIVATE, private)

    fun dismiss(context: Context, kind: String, id: Long) =
        NotificationManagerCompat.from(context).cancel(if (kind == KIND_EVENT) eventCode(id) else id.toInt())
}

/**
 * Alarms for prioritized phone-calendar events: the next occurrence (within 30 days) of each event
 * with Medium or High priority. All-day events alert at 9:00 on the day. Re-synced when a priority
 * changes, the phone calendar changes, the phone restarts, and after each alert.
 */
class EventAlertScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val app get() = context.applicationContext as KairoApplication

    suspend fun sync() {
        val rows = app.database.eventPriority().allNow().filter { PriorityAlerts.wantsFullScreen(it.priority) }
        val prev = context.getSharedPreferences("eventAlerts", Context.MODE_PRIVATE)
        val old = prev.getStringSet("ids", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
        val want = rows.associateBy { it.eventId }
        (old - want.keys).forEach(::cancel)
        if (want.isNotEmpty() && app.phoneCalendar.hasPermission()) {
            val now = LocalDateTime.now()
            val events = app.phoneCalendar.events(LocalDate.now(), LocalDate.now().plusDays(31))
            want.keys.forEach { id ->
                val next = events.filter { it.eventId == id }.map { if (it.allDay) it.start.toLocalDate().atTime(LocalTime.of(9, 0)) else it.start }
                    .filter { it.isAfter(now) }.minOrNull()
                if (next != null) schedule(id, next) else {
                    cancel(id)
                    // Gone from the phone calendar: forget its priority too.
                    if (app.phoneCalendar.details(id) == null) app.database.eventPriority().clear(id)
                }
            }
        }
        prev.edit().putStringSet("ids", want.keys.map { it.toString() }.toSet()).apply()
    }

    fun schedule(eventId: Long, at: LocalDateTime) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(
            context, PriorityAlerts.eventCode(eventId),
            Intent(context, EventAlertReceiver::class.java).putExtra(PriorityAlerts.EXTRA_ID, eventId).putExtra(PriorityAlerts.EXTRA_BEGIN, millis),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    fun cancel(eventId: Long) {
        PendingIntent.getBroadcast(
            context, PriorityAlerts.eventCode(eventId), Intent(context, EventAlertReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )?.let { alarms.cancel(it); it.cancel() }
    }
}

/** An event's alarm fired: show the page if it still has a high enough priority, then set the next one. */
class EventAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(PriorityAlerts.EXTRA_ID, -1)
        val begin = intent.getLongExtra(PriorityAlerts.EXTRA_BEGIN, System.currentTimeMillis())
        val app = context.applicationContext as KairoApplication
        val pending = goAsync()
        app.appScope.launch {
            try {
                val row: EventPriorityEntity? = app.database.eventPriority().allNow().firstOrNull { it.eventId == id }
                val d = app.phoneCalendar.details(id)
                if (row != null && PriorityAlerts.wantsFullScreen(row.priority) && d != null) {
                    val at = java.time.Instant.ofEpochMilli(begin).atZone(ZoneId.systemDefault()).toLocalTime()
                    val text = if (d.location.isNotBlank()) "${alertTime(at)} · ${d.location}" else alertTime(at)
                    PriorityAlerts.show(context, PriorityAlerts.KIND_EVENT, id, d.title, text, row.priority, begin,
                        private = app.settings.settings.first().appLock)
                }
                EventAlertScheduler(context).sync()
            } finally { pending.finish() }
        }
    }
}

internal fun alertTime(t: LocalTime): String = t.format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))

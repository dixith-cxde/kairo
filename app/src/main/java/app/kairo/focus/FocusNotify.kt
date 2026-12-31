package app.kairo.focus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kairo.KairoApplication
import app.kairo.MainActivity
import app.kairo.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The focus notifications, safe DND filter restoration, and prefs/state persistence. */
internal class FocusNotify(private val app: KairoApplication) {

    fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        app, 7_000_001, Intent(app, FocusReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun openApp() = PendingIntent.getActivity(
        app, 7_000_002, Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ACTION, MainActivity.ACTION_FOCUS),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun stopAlarm() = PendingIntent.getBroadcast(
        app, 7_000_003, Intent(app, TimerAlarmStop::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun action(name: String, code: Int) = PendingIntent.getBroadcast(
        app, 7_000_020 + code, Intent(app, FocusReceiver::class.java).setAction(name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun canNotify() = NotificationManagerCompat.from(app).areNotificationsEnabled()

    fun running(s: FocusState) {
        if (!canNotify()) return
        val left = s.leftMs()
        val title = when {
            s.phase == Phase.Break && s.isLongBreak -> "Long break"
            s.phase == Phase.Break -> "Short break"
            s.pomodoro -> "Focus · session ${s.session} of ${s.sessions}"
            else -> "Focus"
        }
        val n = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .apply {
                when {
                    s.waiting -> setContentText("Starts " + Instant.ofEpochMilli(s.startAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a"))).setShowWhen(false)
                    s.running -> setUsesChronometer(true).setChronometerCountDown(true).setWhen(s.endAt).setShowWhen(true)
                    else -> setContentText("Paused · %d:%02d left".format(left / 60_000, left / 1000 % 60)).setShowWhen(false)
                }
                if (!s.waiting) {
                    addAction(if (s.running) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled, if (s.running) "Pause" else "Resume", action(FocusController.ACTION_TOGGLE, 1))
                    if (s.pomodoro) addAction(R.drawable.ic_skip_next, if (s.phase == Phase.Break) "Skip break" else "Skip", action(FocusController.ACTION_SKIP, 2))
                }
            }
            .setOngoing(true).setSilent(true).setContentIntent(openApp())
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .build()
        runCatching { NotificationManagerCompat.from(app).notify(RUNNING_ID, n) }
    }

    fun cancelRunning() = NotificationManagerCompat.from(app).cancel(RUNNING_ID)

    fun done(title: String, text: String, prefs: FocusPrefs) {
        cancelRunning()
        when (prefs.sound) {
            "Chime" -> TimerAlarm.ring(app, withTone = true, uriString = prefs.alarmUri, useMediaVolume = prefs.mediaVolume)
            "Vibrate" -> TimerAlarm.ring(app, withTone = false)
        }
        if (!canNotify()) return
        val n = NotificationCompat.Builder(app, DONE_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(text)
            .setAutoCancel(true).setContentIntent(openApp()).setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply { if (prefs.sound == "Chime") addAction(R.drawable.ic_close, "Stop", stopAlarm()).setDeleteIntent(stopAlarm()) }
            .setSilent(true)
            .build()
        runCatching { NotificationManagerCompat.from(app).notify(DONE_ID, n) }
    }

    companion object {
        const val CHANNEL = "focus"
        const val DONE_CHANNEL = "focus_done"
        private const val RUNNING_ID = 7_000_010
        private const val DONE_ID = 7_000_011

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Focus timer", NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(DONE_CHANNEL, "Focus finished", NotificationManager.IMPORTANCE_HIGH))
        }
    }
}

/**
 * Do Not Disturb while focusing. Remembers and restores the user's previous interruption filter
 * so we never turn off DND the user enabled manually.
 */
object FocusDnd {
    private const val KEY_SET = "dndSet"
    private const val KEY_PREV = "dndPrevFilter"

    fun granted(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun apply(ctx: Context, prefs: SharedPreferences, want: Boolean) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return
        val mine = prefs.getBoolean(KEY_SET, false)
        if (want && !mine) {
            val current = nm.currentInterruptionFilter
            if (current == NotificationManager.INTERRUPTION_FILTER_ALL) {
                runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
                prefs.edit().putBoolean(KEY_SET, true).putInt(KEY_PREV, current).apply()
            }
        } else if (!want && mine) {
            val prev = prefs.getInt(KEY_PREV, NotificationManager.INTERRUPTION_FILTER_ALL)
            runCatching { nm.setInterruptionFilter(prev) }
            prefs.edit().putBoolean(KEY_SET, false).remove(KEY_PREV).apply()
        }
    }

    fun settingsIntent() = Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

internal fun saveState(prefs: SharedPreferences, s: FocusState, phaseStartedAt: Long) = prefs.edit()
    .putString("phase", s.phase.name).putBoolean("running", s.running).putLong("endAt", s.endAt)
    .putLong("remainingMs", s.remainingMs).putInt("session", s.session).putInt("sessions", s.sessions)
    .putInt("focusMin", s.focusMin).putInt("breakMin", s.breakMin)
    .putInt("longBreakMin", s.longBreakMin).putBoolean("isLongBreak", s.isLongBreak)
    .putLong("profileId", s.profileId)
    .putLong("taskId", s.taskId ?: -1).putLong("habitId", s.habitId ?: -1)
    .putLong("eventId", s.eventId ?: -1).putString("eventTitle", s.eventTitle).putLong("totalMs", s.totalMs)
    .putString("mode", s.mode.name).putInt("timerMin", s.timerMin).putInt("fromMin", s.fromMin).putInt("toMin", s.toMin)
    .putLong("startAt", s.startAt).putString("done", s.done?.name).putString("pauses", s.pauses).putLong("pausedAt", s.pausedAt)
    .putLong("phaseStartedAt", phaseStartedAt)
    .apply()

internal fun loadState(prefs: SharedPreferences) = FocusState(
    phase = runCatching { Phase.valueOf(prefs.getString("phase", Phase.Idle.name) ?: Phase.Idle.name) }.getOrDefault(Phase.Idle),
    running = prefs.getBoolean("running", false),
    endAt = prefs.getLong("endAt", 0),
    remainingMs = prefs.getLong("remainingMs", 0),
    session = prefs.getInt("session", 1),
    sessions = prefs.getInt("sessions", 4),
    focusMin = prefs.getInt("focusMin", 25),
    breakMin = prefs.getInt("breakMin", 5),
    longBreakMin = prefs.getInt("longBreakMin", 15),
    isLongBreak = prefs.getBoolean("isLongBreak", false),
    profileId = prefs.getLong("profileId", FocusProfileEntity.DEFAULT_ID),
    taskId = prefs.getLong("taskId", -1).takeIf { it >= 0 },
    habitId = prefs.getLong("habitId", -1).takeIf { it >= 0 },
    eventId = prefs.getLong("eventId", -1).takeIf { it >= 0 },
    eventTitle = prefs.getString("eventTitle", "") ?: "",
    totalMs = prefs.getLong("totalMs", 0),
    mode = runCatching { FocusMode.valueOf(prefs.getString("mode", "Pomodoro") ?: "Pomodoro") }.getOrDefault(FocusMode.Pomodoro),
    timerMin = prefs.getInt("timerMin", 90),
    fromMin = prefs.getInt("fromMin", -1),
    toMin = prefs.getInt("toMin", -1),
    startAt = prefs.getLong("startAt", 0),
    done = prefs.getString("done", null)?.let { runCatching { Done.valueOf(it) }.getOrNull() },
    pauses = prefs.getString("pauses", "") ?: "",
    pausedAt = prefs.getLong("pausedAt", 0),
)

internal fun loadPrefs(prefs: SharedPreferences) = FocusPrefs(
    goalMin = prefs.getInt("goalMin", 120),
    autoBreak = prefs.getBoolean("autoBreak", true),
    dnd = prefs.getBoolean("dnd", false),
    keepScreen = prefs.getBoolean("keepScreen", false),
    sound = prefs.getString("sound", "Chime") ?: "Chime",
    view = prefs.getString("view", "Ring") ?: "Ring",
    aod = prefs.getBoolean("aod", false),
    secureAod = prefs.getBoolean("secureAod", true),
    mediaVolume = prefs.getBoolean("mediaVolume", false),
    alarmUri = prefs.getString("alarmUri", "") ?: "",
)

internal fun savePrefs(prefs: SharedPreferences, p: FocusPrefs) = prefs.edit()
    .putInt("goalMin", p.goalMin)
    .putBoolean("autoBreak", p.autoBreak)
    .putBoolean("dnd", p.dnd)
    .putBoolean("keepScreen", p.keepScreen)
    .putString("sound", p.sound)
    .putString("view", p.view)
    .putBoolean("aod", p.aod)
    .putBoolean("secureAod", p.secureAod)
    .putBoolean("mediaVolume", p.mediaVolume)
    .putString("alarmUri", p.alarmUri)
    .apply()

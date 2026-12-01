package app.kairo.focus

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kairo.KairoApplication
import app.kairo.MainActivity
import app.kairo.R
import app.kairo.widgets.updateTimerWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Pomodoro-style focus timer. The state is just "when does this phase end", saved to
 * SharedPreferences, so it survives the app being closed. An exact alarm ends each phase, and the
 * notification counts down by itself (Chronometer) — no foreground service, no polling.
 */
class FocusController(private val app: KairoApplication) {
    private val prefs = app.getSharedPreferences("focus", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<FocusState> = _state.asStateFlow()
    private var phaseStartedAt = prefs.getLong("phaseStartedAt", 0)

    // An app update or a restart clears every alarm Kairo set; a running timer re-arms its end alarm
    // (and its live notification) when the app starts again. Past its end, the alarm fires at once.
    // Posted, not called: set() redraws the widget, which reads app.focus, still being created here.
    init { android.os.Handler(android.os.Looper.getMainLooper()).post { _state.value.takeIf { it.running }?.let { set(it) } } }

    fun start(taskId: Long? = _state.value.taskId, habitId: Long? = _state.value.habitId) {
        val s = _state.value
        val phase = if (s.phase == Phase.Idle) Phase.Focus else s.phase
        val ms = if (s.phase == Phase.Idle || s.remainingMs == 0L) (if (phase == Phase.Break) s.breakMin else s.focusMin) * 60_000L else s.remainingMs
        if (s.phase == Phase.Idle) TimerAlarm.buzz(app) // start: a firm buzz (owner, 2026-11-30)
        TimerAlarm.stop()
        phaseStartedAt = System.currentTimeMillis()
        val total = if (s.phase == Phase.Idle || s.remainingMs == 0L) ms else s.lengthMs
        set(s.copy(phase = phase, running = true, endAt = System.currentTimeMillis() + ms, remainingMs = 0, taskId = taskId, habitId = if (taskId != null) null else habitId, totalMs = total))
    }

    fun pause() {
        val s = _state.value
        if (!s.running) return
        set(s.copy(running = false, remainingMs = s.leftMs()))
    }

    /** Stop button: a firm buzz, silence any alarm, back to idle. */
    fun stopByUser() { TimerAlarm.buzz(app); TimerAlarm.stop(); stop() }

    fun stop() = set(FocusState(sessions = _state.value.sessions, focusMin = _state.value.focusMin, breakMin = _state.value.breakMin, taskId = _state.value.taskId, habitId = _state.value.habitId))

    fun addFive() {
        val s = _state.value
        val more = s.copy(totalMs = s.lengthMs + 5 * 60_000) // so a saved session counts the extra five
        if (s.running) set(more.copy(endAt = s.endAt + 5 * 60_000)) else if (s.phase != Phase.Idle) set(more.copy(remainingMs = s.remainingMs + 5 * 60_000))
    }

    /** Stop, keeping the minutes focused so far (from 5 min; the screen asks first). */
    fun stopAndSave() {
        val s = _state.value
        if (s.canSave()) save(s, (s.focusedMs() / 60_000).toInt())
        TimerAlarm.buzz(app); TimerAlarm.stop(); stop()
    }

    /**
     * Skip (owner, 2026-12-01). In focus: keep the minutes so far (from 5 min) and start the break
     * now, or end the round on the last session. In a break: start the next focus session now.
     */
    fun skip() {
        val s = _state.value
        TimerAlarm.stop()
        val now = System.currentTimeMillis()
        when (s.phase) {
            Phase.Idle -> return
            Phase.Focus -> {
                if (s.canSave(now)) save(s, (s.focusedMs(now) / 60_000).toInt())
                if (s.session >= s.sessions) { stop(); return }
                phaseStartedAt = now
                set(s.copy(phase = Phase.Break, running = true, endAt = now + s.breakMin * 60_000L, remainingMs = 0, totalMs = s.breakMin * 60_000L))
            }
            Phase.Break -> {
                phaseStartedAt = now
                set(s.copy(phase = Phase.Focus, running = true, endAt = now + s.focusMin * 60_000L, remainingMs = 0,
                    totalMs = s.focusMin * 60_000L, session = (s.session + 1).coerceAtMost(s.sessions)))
            }
        }
    }

    fun toggle() { if (_state.value.running) pause() else start() }

    /** One focus row: counts for "Focused today", and for the linked habit. */
    private fun save(s: FocusState, minutes: Int) {
        if (minutes <= 0) return
        val started = phaseStartedAt.takeIf { it > 0 } ?: (System.currentTimeMillis() - minutes * 60_000L)
        app.appScope.launch {
            app.database.focus().insert(FocusSessionEntity(taskId = s.taskId, habitId = s.habitId, startedAt = started, minutes = minutes))
            s.habitId?.let { app.habits.addFocus(it, minutes) }
        }
    }

    fun setTask(id: Long?) = set(_state.value.copy(taskId = id, habitId = null))
    fun setHabit(id: Long?) = set(_state.value.copy(habitId = id, taskId = null))
    /**
     * New timing. While paused, the current phase restarts with the new length (that's what
     * "change the timer" means when you tap the clock); while running it applies from the next phase.
     */
    fun configure(focusMin: Int, breakMin: Int, sessions: Int) {
        val s = _state.value.copy(focusMin = focusMin, breakMin = breakMin, sessions = sessions.coerceAtLeast(_state.value.session))
        set(if (!s.running && s.phase != Phase.Idle) s.copy(remainingMs = s.phaseMs, totalMs = s.phaseMs) else s)
    }

    /** Phase time is up (alarm fired, or the screen noticed). Focus → break → next focus. */
    fun finishPhase() {
        val s = _state.value
        if (s.phase == Phase.Idle) return
        if (s.running && s.endAt > System.currentTimeMillis() + 1000) return // not actually done
        if (s.phase == Phase.Focus) {
            save(s, (s.lengthMs / 60_000).toInt()) // the full length, +5s included
            if (s.session >= s.sessions) { notifyDone("All ${s.sessions} sessions done", "Nice work."); stop(); return }
            notifyDone("Focus session ${s.session} done", "Time for a ${s.breakMin}-minute break")
            phaseStartedAt = System.currentTimeMillis()
            set(s.copy(phase = Phase.Break, running = true, endAt = System.currentTimeMillis() + s.breakMin * 60_000L, remainingMs = 0, totalMs = s.breakMin * 60_000L))
        } else {
            notifyDone("Break's over", "Ready for session ${s.session + 1}?")
            set(s.copy(phase = Phase.Focus, running = false, remainingMs = s.focusMin * 60_000L, session = s.session + 1, totalMs = s.focusMin * 60_000L))
        }
    }

    // ── persistence, alarm, notifications ──

    private fun set(s: FocusState) {
        _state.value = s
        prefs.edit()
            .putString("phase", s.phase.name).putBoolean("running", s.running).putLong("endAt", s.endAt)
            .putLong("remainingMs", s.remainingMs).putInt("session", s.session).putInt("sessions", s.sessions)
            .putInt("focusMin", s.focusMin).putInt("breakMin", s.breakMin).putLong("taskId", s.taskId ?: -1).putLong("habitId", s.habitId ?: -1).putLong("totalMs", s.totalMs)
            .putLong("phaseStartedAt", phaseStartedAt)
            .apply()
        runCatching { updateTimerWidget(app) } // instant RemoteViews redraw (no Glance)
        val alarms = app.getSystemService(AlarmManager::class.java)
        if (s.running) {
            if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.endAt, alarmIntent())
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.endAt, alarmIntent())
        } else alarms.cancel(alarmIntent())
        // The notification stays while paused too, so Resume and Skip work from the shade and lock screen.
        if (s.phase != Phase.Idle) notifyRunning(s) else NotificationManagerCompat.from(app).cancel(RUNNING_ID)
    }

    private fun load() = FocusState(
        phase = Phase.valueOf(prefs.getString("phase", Phase.Idle.name)!!),
        running = prefs.getBoolean("running", false),
        endAt = prefs.getLong("endAt", 0), remainingMs = prefs.getLong("remainingMs", 0),
        session = prefs.getInt("session", 1), sessions = prefs.getInt("sessions", 4),
        focusMin = prefs.getInt("focusMin", 25), breakMin = prefs.getInt("breakMin", 5),
        taskId = prefs.getLong("taskId", -1).takeIf { it >= 0 },
        habitId = prefs.getLong("habitId", -1).takeIf { it >= 0 },
        totalMs = prefs.getLong("totalMs", 0),
    )

    private fun alarmIntent() = PendingIntent.getBroadcast(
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

    /** Ongoing notification: the clock counts down on its own while running; Pause/Resume and Skip. */
    private fun notifyRunning(s: FocusState) {
        if (!canNotify()) return
        val left = s.leftMs()
        val n = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(if (s.phase == Phase.Break) "Break" else "Focus · session ${s.session} of ${s.sessions}")
            .apply {
                if (s.running) setUsesChronometer(true).setChronometerCountDown(true).setWhen(s.endAt).setShowWhen(true)
                else setContentText("Paused · %d:%02d left".format(left / 60_000, left / 1000 % 60)).setShowWhen(false)
            }
            .addAction(if (s.running) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled, if (s.running) "Pause" else "Resume", action(ACTION_TOGGLE, 1))
            .addAction(R.drawable.ic_skip_next, if (s.phase == Phase.Break) "Skip break" else "Skip", action(ACTION_SKIP, 2))
            .setOngoing(true).setSilent(true).setContentIntent(openApp())
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .build()
        runCatching { NotificationManagerCompat.from(app).notify(RUNNING_ID, n) }
    }

    private fun notifyDone(title: String, text: String) {
        NotificationManagerCompat.from(app).cancel(RUNNING_ID)
        TimerAlarm.ring(app) // alarm tone + long vibration until a key, Stop, or 30 s
        if (!canNotify()) return
        val n = NotificationCompat.Builder(app, DONE_CHANNEL)
            .setSmallIcon(R.drawable.ic_timer).setContentTitle(title).setContentText(text)
            .setAutoCancel(true).setContentIntent(openApp()).setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(R.drawable.ic_close, "Stop", stopAlarm()).setDeleteIntent(stopAlarm())
            .setSilent(true) // the alarm tone plays; the notification itself makes no sound
            .build()
        runCatching { NotificationManagerCompat.from(app).notify(DONE_ID, n) }
    }

    companion object {
        const val CHANNEL = "focus"
        const val DONE_CHANNEL = "focus_done"
        private const val RUNNING_ID = 7_000_010
        private const val DONE_ID = 7_000_011
        const val ACTION_TOGGLE = "app.kairo.focus.TOGGLE"
        const val ACTION_SKIP = "app.kairo.focus.SKIP"

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Focus timer", NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(DONE_CHANNEL, "Focus finished", NotificationManager.IMPORTANCE_HIGH))
        }
    }
}

/** The phase's exact alarm, and the running notification's Pause/Resume and Skip. */
class FocusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val focus = (context.applicationContext as KairoApplication).focus
        when (intent.action) {
            FocusController.ACTION_TOGGLE -> focus.toggle()
            FocusController.ACTION_SKIP -> focus.skip()
            else -> focus.finishPhase()
        }
    }
}

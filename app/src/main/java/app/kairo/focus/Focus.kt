package app.kairo.focus

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.kairo.KairoApplication
import app.kairo.widgets.updateTimerWidget
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The focus timer: Pomodoro (with short & long breaks + reusable profiles), Timer, or From–To.
 * Persists state to SharedPreferences, uses exact alarms + Chronometer notification, saves both
 * focus and break sessions to Room for stats, and safely manages DND across focus/break/pause/stop.
 */
class FocusController(private val app: KairoApplication) {
    private val prefs = app.getSharedPreferences("focus", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(loadState(prefs))
    val state: StateFlow<FocusState> = _state.asStateFlow()
    private val _settings = MutableStateFlow(loadPrefs(prefs))
    val settings: StateFlow<FocusPrefs> = _settings.asStateFlow()
    private var phaseStartedAt = prefs.getLong("phaseStartedAt", 0)
    private val notify = FocusNotify(app)

    val profiles: Flow<List<FocusProfileEntity>> get() = app.database.focusProfiles().all()

    init {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            _state.value.takeIf { it.running || it.waiting }?.let { set(it) }
        }
        app.appScope.launch {
            runCatching { app.database.focusProfiles().insert(FocusProfileEntity.default()) }
        }
    }

    // ── what to focus on, and how ──

    fun setTask(id: Long?) = set(_state.value.copy(taskId = id, habitId = null, eventId = null, eventTitle = ""))
    fun setHabit(id: Long?) = set(_state.value.copy(habitId = id, taskId = null, eventId = null, eventTitle = ""))
    fun setEvent(id: Long, title: String) = set(_state.value.copy(eventId = id, eventTitle = title, taskId = null, habitId = null))
    fun setMode(m: FocusMode) = set(_state.value.copy(mode = m))
    fun setTimer(min: Int) = set(_state.value.copy(timerMin = min))
    fun setRange(from: Int, to: Int) = set(_state.value.copy(fromMin = from, toMin = to))

    /** Pomodoro timing; while paused the current phase restarts with the new length. */
    fun configure(focusMin: Int, breakMin: Int, sessions: Int, longBreakMin: Int = _state.value.longBreakMin) {
        val s = _state.value.copy(
            focusMin = focusMin.coerceIn(1, 300),
            breakMin = breakMin.coerceIn(1, 60),
            longBreakMin = longBreakMin.coerceIn(0, 90),
            sessions = sessions.coerceAtLeast(_state.value.session).coerceIn(1, 10),
        )
        set(if (!s.running && s.active && s.done == null && !s.waiting) s.copy(remainingMs = s.phaseMs, totalMs = s.phaseMs) else s)
    }

    fun applyProfile(profile: FocusProfileEntity) {
        val cur = _state.value
        if (cur.active) return
        val nextPrefs = _settings.value.copy(autoBreak = profile.autoStart, dnd = profile.dnd)
        _settings.value = nextPrefs
        savePrefs(prefs, nextPrefs)
        set(
            cur.copy(
                profileId = profile.id,
                focusMin = profile.focusMin.coerceIn(1, 300),
                breakMin = profile.shortBreakMin.coerceIn(1, 60),
                longBreakMin = profile.longBreakMin.coerceIn(0, 90),
                sessions = profile.sessions.coerceIn(1, 10),
            ),
        )
    }

    fun saveProfile(profile: FocusProfileEntity, selectAfter: Boolean = false) {
        app.appScope.launch {
            val dao = app.database.focusProfiles()
            val savedId = if (profile.id == 0L) {
                dao.insert(profile).takeIf { it > 0 } ?: profile.id
            } else {
                dao.update(profile)
                profile.id
            }
            if (savedId > 0 && !_state.value.active && (selectAfter || _state.value.profileId == savedId)) {
                applyProfile(profile.copy(id = savedId))
            }
        }
    }

    fun deleteProfile(profile: FocusProfileEntity) {
        if (profile.id == FocusProfileEntity.DEFAULT_ID) return
        app.appScope.launch {
            val dao = app.database.focusProfiles()
            dao.delete(profile.id)
            if (_state.value.profileId == profile.id && !_state.value.active) {
                dao.get(FocusProfileEntity.DEFAULT_ID)?.let { applyProfile(it) }
            }
        }
    }

    fun setPrefs(p: FocusPrefs) {
        _settings.value = p
        savePrefs(prefs, p)
        set(_state.value)
    }

    // ── the clock ──

    fun start() {
        val s = _state.value
        when {
            s.done != null -> return
            s.phase == Phase.Idle -> begin(s)
            s.waiting -> beginNow(s)
            !s.running -> {
                val now = System.currentTimeMillis()
                val pauses = if (s.pausedAt > 0) logPause(s.pauses, s.pausedAt, now) else s.pauses
                set(s.copy(running = true, endAt = now + s.remainingMs, remainingMs = 0, pauses = pauses, pausedAt = 0))
            }
        }
    }

    private fun begin(s: FocusState) {
        TimerAlarm.buzz(app); TimerAlarm.stop()
        val now = System.currentTimeMillis()
        val fresh = s.copy(phase = Phase.Focus, isLongBreak = false, session = 1, done = null, pauses = "", pausedAt = 0)
        if (s.mode == FocusMode.Range) {
            val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
            val (from, to) = s.range(nowMin)
            if (from > nowMin) {
                val at = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + from * 60_000L
                val len = rangeLength(from, to) * 60_000L
                set(fresh.copy(running = false, startAt = at, remainingMs = len, totalMs = len))
                return
            }
            val len = rangeLength(nowMin, to) * 60_000L
            phaseStartedAt = now
            set(fresh.copy(running = true, endAt = now + len, remainingMs = 0, totalMs = len, startAt = 0))
            return
        }
        phaseStartedAt = now
        val len = fresh.phaseMs
        set(fresh.copy(running = true, endAt = now + len, remainingMs = 0, totalMs = len, startAt = 0))
    }

    private fun beginNow(s: FocusState) {
        val now = System.currentTimeMillis()
        val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
        val len = rangeLength(nowMin, s.range(nowMin).second) * 60_000L
        phaseStartedAt = now
        set(s.copy(running = true, startAt = 0, endAt = now + len, remainingMs = 0, totalMs = len))
    }

    fun pause() {
        val s = _state.value
        if (!s.running) return
        set(s.copy(running = false, remainingMs = s.leftMs(), pausedAt = if (s.phase == Phase.Focus) System.currentTimeMillis() else 0))
    }

    fun toggle() { if (_state.value.running) pause() else start() }

    fun addFive() {
        val s = _state.value
        if (s.done != null || s.waiting) return
        val more = s.copy(totalMs = s.lengthMs + 5 * 60_000)
        if (s.running) set(more.copy(endAt = s.endAt + 5 * 60_000)) else if (s.active) set(more.copy(remainingMs = s.remainingMs + 5 * 60_000))
    }

    fun stopAndSave() {
        val s = _state.value
        if (s.canSave()) saveFocus(s, (s.focusedMs() / 60_000).toInt(), OUT_STOPPED)
        TimerAlarm.buzz(app); TimerAlarm.stop(); stop()
    }

    fun giveUp() {
        val s = _state.value
        val min = (s.focusedMs() / 60_000).toInt()
        if (min >= 1) saveFocus(s, min, OUT_GAVE_UP)
        TimerAlarm.buzz(app); TimerAlarm.stop(); stop()
    }

    fun stopByUser() { TimerAlarm.buzz(app); TimerAlarm.stop(); stop() }

    fun stop() {
        val s = _state.value
        set(
            FocusState(
                sessions = s.sessions,
                focusMin = s.focusMin,
                breakMin = s.breakMin,
                longBreakMin = s.longBreakMin,
                profileId = s.profileId,
                taskId = s.taskId,
                habitId = s.habitId,
                eventId = s.eventId,
                eventTitle = s.eventTitle,
                mode = s.mode,
                timerMin = s.timerMin,
                fromMin = s.fromMin,
                toMin = s.toMin,
            ),
        )
    }

    /**
     * Skip / Forward:
     * - In Focus: saves focused minutes (if >= 5 min), then moves to Short Break (or Long Break
     *   on the last Pomodoro session if longBreakMin > 0), or ends the round cleanly.
     * - In Break: saves elapsed break minutes (if >= 1 min), then starts next Focus (or ends
     *   after a long break).
     */
    fun skip() {
        val s = _state.value
        TimerAlarm.stop()
        when {
            s.phase == Phase.Idle || s.waiting -> return
            s.phase == Phase.Focus -> {
                if (s.canSave()) saveFocus(s, (s.focusedMs() / 60_000).toInt(), OUT_STOPPED)
                when {
                    !s.pomodoro -> stop()
                    s.session < s.sessions -> startBreak(long = false)
                    s.longBreakMin > 0 -> startBreak(long = true)
                    else -> stop()
                }
            }
            else -> {
                val elapsed = ((s.lengthMs - s.leftMs()).coerceAtLeast(0) / 60_000).toInt()
                if (elapsed >= 1) saveBreak(s, elapsed)
                if (s.isLongBreak || s.session >= s.sessions) stop() else nextFocus()
            }
        }
    }

    fun startBreak(long: Boolean = false, silenceAlarm: Boolean = true) {
        val s = _state.value
        val now = System.currentTimeMillis()
        val mins = if (long) s.longBreakMin.coerceAtLeast(1) else s.breakMin.coerceAtLeast(1)
        if (silenceAlarm) TimerAlarm.stop()
        phaseStartedAt = now
        set(
            s.copy(
                phase = Phase.Break,
                isLongBreak = long,
                running = true,
                done = null,
                endAt = now + mins * 60_000L,
                remainingMs = 0,
                totalMs = mins * 60_000L,
                pausedAt = 0,
            ),
        )
    }

    fun nextFocus(silenceAlarm: Boolean = true) {
        val s = _state.value
        val now = System.currentTimeMillis()
        if (silenceAlarm) TimerAlarm.stop()
        phaseStartedAt = now
        set(
            s.copy(
                phase = Phase.Focus,
                isLongBreak = false,
                running = true,
                done = null,
                endAt = now + s.focusMin * 60_000L,
                remainingMs = 0,
                totalMs = s.focusMin * 60_000L,
                session = (s.session + 1).coerceAtMost(s.sessions),
                pauses = "",
                pausedAt = 0,
            ),
        )
    }

    fun anotherRound() { TimerAlarm.stop(); stop(); begin(_state.value) }

    fun finishPhase() {
        val s = _state.value
        val now = System.currentTimeMillis()
        if (s.phase == Phase.Idle || s.done != null) return
        if (s.waiting) {
            if (now >= s.startAt - 1000) { TimerAlarm.buzz(app); beginNow(s) }
            return
        }
        if (!s.running || s.endAt > now + 1000) return
        val curPrefs = _settings.value
        if (s.phase == Phase.Focus) {
            saveFocus(s, (s.lengthMs / 60_000).toInt(), OUT_DONE)
            val isLast = !s.pomodoro || s.session >= s.sessions
            when {
                isLast && s.pomodoro && s.longBreakMin > 0 -> {
                    if (curPrefs.autoBreak) {
                        notify.done("Final focus done", "Time for a ${s.longBreakMin}-minute long break", curPrefs)
                        startBreak(long = true, silenceAlarm = false)
                    } else {
                        notify.done("Final focus done", "Time for a long break", curPrefs)
                        set(s.copy(running = false, remainingMs = 0, isLongBreak = true, done = Done.Focus))
                    }
                }
                isLast -> {
                    notify.done(if (s.pomodoro) "All ${s.sessions} sessions done" else "Focus done", "Nice work.", curPrefs)
                    set(s.copy(running = false, remainingMs = 0, done = Done.All))
                }
                curPrefs.autoBreak -> {
                    notify.done("Focus session ${s.session} done", "Time for a ${s.breakMin}-minute break", curPrefs)
                    startBreak(long = false, silenceAlarm = false)
                }
                else -> {
                    notify.done("Focus session ${s.session} done", "Time for a break", curPrefs)
                    set(s.copy(running = false, remainingMs = 0, isLongBreak = false, done = Done.Focus))
                }
            }
        } else {
            saveBreak(s, (s.lengthMs / 60_000).toInt())
            when {
                s.isLongBreak || s.session >= s.sessions -> {
                    notify.done("All ${s.sessions} sessions done", "Nice work.", curPrefs)
                    set(s.copy(running = false, remainingMs = 0, done = Done.All))
                }
                curPrefs.autoBreak -> {
                    notify.done("Break's over", "Starting session ${s.session + 1}", curPrefs)
                    nextFocus(silenceAlarm = false)
                }
                else -> {
                    notify.done("Break's over", "Ready for session ${s.session + 1}?", curPrefs)
                    set(s.copy(running = false, remainingMs = 0, done = Done.Break))
                }
            }
        }
    }

    private fun saveFocus(s: FocusState, minutes: Int, outcome: String) {
        if (minutes <= 0) return
        val now = System.currentTimeMillis()
        val started = phaseStartedAt.takeIf { it > 0 } ?: (now - minutes * 60_000L)
        val pauses = if (s.pausedAt > 0) logPause(s.pauses, s.pausedAt, now) else s.pauses
        app.appScope.launch {
            app.database.focus().insert(
                FocusSessionEntity(
                    taskId = s.taskId,
                    habitId = s.habitId,
                    startedAt = started,
                    minutes = minutes,
                    outcome = outcome,
                    plan = (s.lengthMs / 60_000).toInt(),
                    pauses = pauses,
                    eventId = s.eventId,
                    title = s.eventTitle,
                    kind = KIND_FOCUS,
                    profileId = s.profileId,
                ),
            )
            if (outcome != OUT_GAVE_UP) s.habitId?.let { app.habits.addFocus(it, minutes) }
        }
    }

    private fun saveBreak(s: FocusState, minutes: Int) {
        if (minutes <= 0) return
        val now = System.currentTimeMillis()
        val started = phaseStartedAt.takeIf { it > 0 } ?: (now - minutes * 60_000L)
        app.appScope.launch {
            app.database.focus().insert(
                FocusSessionEntity(
                    startedAt = started,
                    minutes = minutes,
                    outcome = OUT_DONE,
                    plan = (s.lengthMs / 60_000).toInt(),
                    kind = KIND_BREAK,
                    profileId = s.profileId,
                ),
            )
        }
    }

    private fun set(s: FocusState) {
        _state.value = s
        saveState(prefs, s, phaseStartedAt)
        runCatching { updateTimerWidget(app) }
        val alarms = app.getSystemService(AlarmManager::class.java)
        val at = if (s.waiting) s.startAt else if (s.running) s.endAt else 0L
        if (at > 0) {
            if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, notify.alarmIntent())
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, notify.alarmIntent())
        } else alarms.cancel(notify.alarmIntent())
        if (s.active && s.done == null) notify.running(s) else notify.cancelRunning()
        FocusDnd.apply(app, prefs, _settings.value.dnd && s.phase == Phase.Focus && s.running && s.done == null)
    }

    companion object {
        const val CHANNEL = FocusNotify.CHANNEL
        const val ACTION_TOGGLE = "app.kairo.focus.TOGGLE"
        const val ACTION_SKIP = "app.kairo.focus.SKIP"
        fun createChannels(context: Context) = FocusNotify.createChannels(context)
    }
}

private fun logPause(log: String, from: Long, to: Long) = (if (log.isEmpty()) "" else "$log,") + "$from:${(to - from).coerceAtLeast(0)}"

fun FocusState.range(nowMin: Int): Pair<Int, Int> {
    val from = if (fromMin >= 0) fromMin else ((nowMin + 5 + 14) / 15 * 15) % 1440
    val to = if (toMin >= 0) toMin else (from + 150) % 1440
    return from to to
}

fun rangeLength(a: Int, b: Int) = if (b > a) b - a else b + 1440 - a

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

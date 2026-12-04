package app.kairo.focus

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * One focus session, kept with how it ended (canvas Focus stats, owner 2026-11-28): finished,
 * stopped early (the minutes count) or gave up (kept, but not counted). Room v4; v15 adds the
 * outcome, the planned length, the pauses and a focused-on event.
 */
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long? = null,
    val startedAt: Long,
    /** Minutes actually focused. */
    val minutes: Int,
    /** v13: the habit this session counted for (a Time habit gets the minutes, a Yes habit is done). */
    @ColumnInfo(defaultValue = "NULL") val habitId: Long? = null,
    /** v15: "done", "stopped" or "gave up". */
    @ColumnInfo(defaultValue = "'done'") val outcome: String = OUT_DONE,
    /** v15: the planned length in minutes (0 on older rows). */
    @ColumnInfo(defaultValue = "0") val plan: Int = 0,
    /** v15: pauses as "startMillis:lengthMillis" pairs, comma separated. */
    @ColumnInfo(defaultValue = "''") val pauses: String = "",
    /** v15: a phone-calendar event focused on, and its title then (events live outside Kairo). */
    @ColumnInfo(defaultValue = "NULL") val eventId: Long? = null,
    @ColumnInfo(defaultValue = "''") val title: String = "",
) {
    val counted get() = outcome != OUT_GAVE_UP
    val pauseList: List<Pair<Long, Long>> get() = pauses.split(',').mapNotNull { p ->
        val (a, b) = p.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
        (a.toLongOrNull() ?: return@mapNotNull null) to (b.toLongOrNull() ?: return@mapNotNull null)
    }
    val pausedMs get() = pauseList.sumOf { it.second }
}

const val OUT_DONE = "done"
const val OUT_STOPPED = "stopped"
const val OUT_GAVE_UP = "gave up"

@Dao
interface FocusDao {
    @Insert suspend fun insert(s: FocusSessionEntity): Long
    /** Focused minutes since a moment; a session given up doesn't count. */
    @Query("SELECT COALESCE(SUM(minutes), 0) FROM focus_sessions WHERE startedAt >= :since AND outcome != 'gave up'")
    fun minutesSince(since: Long): Flow<Int>
    @Query("SELECT * FROM focus_sessions WHERE startedAt >= :since ORDER BY startedAt DESC")
    fun sessionsSince(since: Long): Flow<List<FocusSessionEntity>>
    @Query("DELETE FROM focus_sessions WHERE id = :id") suspend fun delete(id: Long)
    /** All focus time spent on one habit (the habit page shows it). */
    @Query("SELECT COALESCE(SUM(minutes), 0) FROM focus_sessions WHERE habitId = :habitId AND outcome != 'gave up'")
    fun minutesForHabit(habitId: Long): Flow<Int>
}

enum class Phase { Idle, Focus, Break }

/** Pomodoro (focus + breaks), Timer (one set length) or From–To (canvas mode group). */
enum class FocusMode(val label: String) { Pomodoro("Pomodoro"), Timer("Timer"), Range("From – To") }

/** A phase that ran out and waits for you (canvas "focus done"): after focus, after a break, or the end. */
enum class Done { Focus, Break, All }

/** A focus phase cut short is saved only from 5 minutes up (owner, 2026-12-01). */
const val MIN_SAVE_MS = 5 * 60_000L

data class FocusState(
    val phase: Phase = Phase.Idle,
    val running: Boolean = false,
    val endAt: Long = 0,          // when running: wall-clock end
    val remainingMs: Long = 0,    // when paused: time left
    val session: Int = 1,         // 1-based, of `sessions`
    val sessions: Int = 4,
    val focusMin: Int = 25,
    val breakMin: Int = 5,
    val taskId: Long? = null,
    /** A focus session counts for a task, a habit or an event (owner, 2026-11-30), only one. */
    val habitId: Long? = null,
    val eventId: Long? = null,
    val eventTitle: String = "",
    /** This phase's full length including any +5s (0 = the configured length). */
    val totalMs: Long = 0,
    val mode: FocusMode = FocusMode.Pomodoro,
    /** Timer mode: the length in minutes (5 min to 10 h). */
    val timerMin: Int = 90,
    /** From–To: minutes of the day. */
    val fromMin: Int = -1,
    val toMin: Int = -1,
    /** From–To later today: when it starts by itself (0 = not waiting). */
    val startAt: Long = 0,
    val done: Done? = null,
    /** Pause log of the running focus phase ("start:length,…") and when the current pause began. */
    val pauses: String = "",
    val pausedAt: Long = 0,
) {
    val phaseMs get() = when {
        phase == Phase.Break -> breakMin * 60_000L
        mode == FocusMode.Timer -> timerMin * 60_000L
        else -> focusMin * 60_000L
    }
    /** Length of the current phase as it actually runs (+5 included). */
    val lengthMs get() = if (totalMs > 0) totalMs else phaseMs
    val active get() = phase != Phase.Idle
    val waiting get() = startAt > 0
    val pomodoro get() = mode == FocusMode.Pomodoro
    /** Time focused so far in this focus phase (0 outside focus). */
    fun focusedMs(now: Long = System.currentTimeMillis()) =
        if (phase == Phase.Focus && !waiting) (lengthMs - leftMs(now)).coerceAtLeast(0) else 0L
    /** Enough focus to keep: 5 minutes (owner, 2026-12-01). */
    fun canSave(now: Long = System.currentTimeMillis()) = focusedMs(now) >= MIN_SAVE_MS
    fun leftMs(now: Long = System.currentTimeMillis()) = when {
        phase == Phase.Idle -> phaseMs
        done != null -> 0L
        running -> (endAt - now).coerceAtLeast(0)
        else -> remainingMs
    }
}

/** Focus settings drawer (canvas zCfg). */
data class FocusPrefs(
    val goalMin: Int = 120,
    val autoBreak: Boolean = true,
    val dnd: Boolean = false,
    val keepScreen: Boolean = false,
    val sound: String = "Chime",
    val view: String = "Ring",
)

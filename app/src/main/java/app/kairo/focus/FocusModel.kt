package app.kairo.focus

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Reusable timer profile (inspired by Tomato's Topics): per-profile durations, session count,
 * auto-start next timer, and DND preference. Room v17 adds `focus_profiles`.
 */
@Entity(tableName = "focus_profiles")
data class FocusProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val focusMin: Int = 25,
    val shortBreakMin: Int = 5,
    val longBreakMin: Int = 15,
    val sessions: Int = 4,
    val autoStart: Boolean = true,
    val dnd: Boolean = false,
) {
    companion object {
        const val DEFAULT_ID = 1L
        fun default() = FocusProfileEntity(
            id = DEFAULT_ID,
            name = "Default",
            focusMin = 25,
            shortBreakMin = 5,
            longBreakMin = 15,
            sessions = 4,
            autoStart = true,
            dnd = false,
        )
    }
}

@Dao
interface FocusProfileDao {
    @Query("SELECT * FROM focus_profiles ORDER BY id = 1 DESC, LOWER(name) ASC")
    fun all(): Flow<List<FocusProfileEntity>>

    @Query("SELECT * FROM focus_profiles WHERE id = :id LIMIT 1")
    suspend fun get(id: Long): FocusProfileEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(profile: FocusProfileEntity): Long

    @Update
    suspend fun update(profile: FocusProfileEntity)

    @Query("DELETE FROM focus_profiles WHERE id = :id AND id != 1")
    suspend fun delete(id: Long)
}

/**
 * One focus or break session, kept with how it ended. Room v17 adds `kind` ("focus" / "break")
 * and nullable `profileId` for Tomato-style Focus–Break ratio and profile attribution.
 */
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long? = null,
    val startedAt: Long,
    /** Minutes actually focused (or on break when `kind == KIND_BREAK`). */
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
    /** v17: "focus" or "break". Existing rows default to "focus". */
    @ColumnInfo(defaultValue = "'focus'") val kind: String = KIND_FOCUS,
    /** v17: optional timer profile active during this session. */
    @ColumnInfo(defaultValue = "NULL") val profileId: Long? = null,
) {
    val isBreak get() = kind == KIND_BREAK
    val counted get() = outcome != OUT_GAVE_UP && !isBreak
    val pauseList: List<Pair<Long, Long>> get() = pauses.split(',').mapNotNull { p ->
        val (a, b) = p.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
        (a.toLongOrNull() ?: return@mapNotNull null) to (b.toLongOrNull() ?: return@mapNotNull null)
    }
    val pausedMs get() = pauseList.sumOf { it.second }
}

const val OUT_DONE = "done"
const val OUT_STOPPED = "stopped"
const val OUT_GAVE_UP = "gave up"
const val KIND_FOCUS = "focus"
const val KIND_BREAK = "break"

@Dao
interface FocusDao {
    @Insert suspend fun insert(s: FocusSessionEntity): Long
    /** Focused minutes since a moment; excludes breaks and given-up sessions. */
    @Query("SELECT COALESCE(SUM(minutes), 0) FROM focus_sessions WHERE startedAt >= :since AND outcome != 'gave up' AND kind = 'focus'")
    fun minutesSince(since: Long): Flow<Int>
    @Query("SELECT * FROM focus_sessions WHERE startedAt >= :since ORDER BY startedAt DESC")
    fun sessionsSince(since: Long): Flow<List<FocusSessionEntity>>
    @Query("DELETE FROM focus_sessions WHERE id = :id") suspend fun delete(id: Long)
    /** All focus time spent on one habit (the habit page shows it); excludes breaks. */
    @Query("SELECT COALESCE(SUM(minutes), 0) FROM focus_sessions WHERE habitId = :habitId AND outcome != 'gave up' AND kind = 'focus'")
    fun minutesForHabit(habitId: Long): Flow<Int>
}

enum class Phase { Idle, Focus, Break }

/** Pomodoro (focus + short/long breaks), Timer (one set length) or From–To. */
enum class FocusMode(val label: String) { Pomodoro("Pomodoro"), Timer("Timer"), Range("From – To") }

/** A phase that ran out and waits for you: after focus, after a break, or the end. */
enum class Done { Focus, Break, All }

/** A focus phase cut short is saved only from 5 minutes up. */
const val MIN_SAVE_MS = 5 * 60_000L

data class FocusState(
    val phase: Phase = Phase.Idle,
    val running: Boolean = false,
    val endAt: Long = 0,
    val remainingMs: Long = 0,
    val session: Int = 1,
    val sessions: Int = 4,
    val focusMin: Int = 25,
    val breakMin: Int = 5,
    val longBreakMin: Int = 15,
    val isLongBreak: Boolean = false,
    val profileId: Long = FocusProfileEntity.DEFAULT_ID,
    val taskId: Long? = null,
    val habitId: Long? = null,
    val eventId: Long? = null,
    val eventTitle: String = "",
    val totalMs: Long = 0,
    val mode: FocusMode = FocusMode.Pomodoro,
    val timerMin: Int = 90,
    val fromMin: Int = -1,
    val toMin: Int = -1,
    val startAt: Long = 0,
    val done: Done? = null,
    val pauses: String = "",
    val pausedAt: Long = 0,
) {
    val phaseMs get() = when {
        phase == Phase.Break && isLongBreak -> longBreakMin.coerceAtLeast(1) * 60_000L
        phase == Phase.Break -> breakMin.coerceAtLeast(1) * 60_000L
        mode == FocusMode.Timer -> timerMin * 60_000L
        else -> focusMin * 60_000L
    }
    val lengthMs get() = if (totalMs > 0) totalMs else phaseMs
    val active get() = phase != Phase.Idle
    val waiting get() = startAt > 0
    val pomodoro get() = mode == FocusMode.Pomodoro
    fun focusedMs(now: Long = System.currentTimeMillis()) =
        if (phase == Phase.Focus && !waiting) (lengthMs - leftMs(now)).coerceAtLeast(0) else 0L
    fun canSave(now: Long = System.currentTimeMillis()) = focusedMs(now) >= MIN_SAVE_MS
    fun leftMs(now: Long = System.currentTimeMillis()) = when {
        phase == Phase.Idle -> phaseMs
        done != null -> 0L
        running -> (endAt - now).coerceAtLeast(0)
        else -> remainingMs
    }
}

/** Focus settings (Tomato-inspired features + Kairo defaults). */
data class FocusPrefs(
    val goalMin: Int = 120,
    val autoBreak: Boolean = true,
    val dnd: Boolean = false,
    val keepScreen: Boolean = false,
    val sound: String = "Chime",
    val view: String = "Ring",
    val aod: Boolean = false,
    val secureAod: Boolean = true,
    val mediaVolume: Boolean = false,
    val alarmUri: String = "",
)

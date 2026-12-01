package app.kairo.focus

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A finished focus session (for "Focused today" and later stats). Room v4. */
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long? = null,
    val startedAt: Long,
    val minutes: Int,
    /** v13: the habit this session counted for (a Time habit gets the minutes, a Yes habit is done). */
    @androidx.room.ColumnInfo(defaultValue = "NULL") val habitId: Long? = null,
)

@Dao
interface FocusDao {
    @Insert suspend fun insert(s: FocusSessionEntity)
    @Query("SELECT COALESCE(SUM(minutes), 0) FROM focus_sessions WHERE startedAt >= :since")
    fun minutesSince(since: Long): Flow<Int>
    /** All focus time spent on one habit (the habit page shows it). */
    @Query("SELECT COALESCE(SUM(minutes), 0) FROM focus_sessions WHERE habitId = :habitId")
    fun minutesForHabit(habitId: Long): Flow<Int>
}

enum class Phase { Idle, Focus, Break }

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
    /** A focus session can count for a task or a habit (owner, 2026-11-30), not both. */
    val habitId: Long? = null,
    /** This phase's full length including any +5s (0 = the configured length). */
    val totalMs: Long = 0,
) {
    val phaseMs get() = (if (phase == Phase.Break) breakMin else focusMin) * 60_000L
    /** Length of the current phase as it actually runs (+5 included). */
    val lengthMs get() = if (totalMs > 0) totalMs else phaseMs
    /** Time focused so far in this focus phase (0 outside focus). */
    fun focusedMs(now: Long = System.currentTimeMillis()) = if (phase == Phase.Focus) (lengthMs - leftMs(now)).coerceAtLeast(0) else 0L
    /** Enough focus to keep: 5 minutes (owner, 2026-12-01). */
    fun canSave(now: Long = System.currentTimeMillis()) = focusedMs(now) >= MIN_SAVE_MS
    fun leftMs(now: Long = System.currentTimeMillis()) = when {
        phase == Phase.Idle -> focusMin * 60_000L
        running -> (endAt - now).coerceAtLeast(0)
        else -> remainingMs
    }
}

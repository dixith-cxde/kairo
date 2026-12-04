package app.kairo.ui.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import app.kairo.focus.FocusController
import app.kairo.focus.FocusMode
import app.kairo.focus.FocusState
import app.kairo.focus.Phase
import app.kairo.focus.range
import app.kairo.focus.rangeLength
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/**
 * The wall clock, ticking once a second while a phase runs (or waits to start). When the time is up
 * the phase moves on here too, in case the alarm is late.
 */
@Composable
fun rememberFocusNow(s: FocusState, focus: FocusController): Long {
    val haptic = LocalHapticFeedback.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.running, s.endAt, s.startAt, s.done) {
        now = System.currentTimeMillis()
        while ((s.running || s.waiting) && s.done == null) {
            now = System.currentTimeMillis()
            if (s.running && now >= s.endAt) { haptic.performHapticFeedback(HapticFeedbackType.Confirm); focus.finishPhase(); break }
            if (s.waiting && now >= s.startAt) { focus.finishPhase(); break }
            delay(1000 - now % 1000)
        }
    }
    return now
}

private fun nowMin() = LocalTime.now().let { it.hour * 60 + it.minute }

/** The planned length before starting (canvas `plan`): From–To in the past starts now. */
fun planMin(s: FocusState): Int = when (s.mode) {
    FocusMode.Pomodoro -> s.focusMin
    FocusMode.Timer -> s.timerMin
    FocusMode.Range -> { val n = nowMin(); val (a, b) = s.range(n); if (a <= n) rangeLength(n, b) else rangeLength(a, b) }
}

/** Phase line, time, and "Ends …" for the clock (canvas `phase`, `zEnds`). */
fun faceOf(s: FocusState, now: Long): ClockFace {
    if (s.phase == Phase.Idle) {
        val plan = planMin(s)
        val n = nowMin(); val (from, to) = s.range(n)
        val phase = when (s.mode) {
            FocusMode.Pomodoro -> "${s.sessions} × ${s.focusMin} min"
            FocusMode.Range -> if (from <= n) "Starts now" else "Starts " + timeOfDay(from)
            FocusMode.Timer -> "Focus"
        }
        val ends = if (s.mode == FocusMode.Range) "Until " + timeOfDay(to) else "Ends " + at(now + plan * 60_000L)
        return ClockFace(1f, clockText(plan * 60_000L), phase, ends)
    }
    val left = s.leftMs(now)
    val phase = when {
        s.waiting -> "Starts " + at(s.startAt)
        s.phase == Phase.Break -> "Break"
        s.pomodoro -> "Focus · ${s.session} of ${s.sessions}"
        else -> "Focus"
    } + if (!s.running && !s.waiting && s.done == null) " · Paused" else ""
    val ends = if (s.waiting) "Until " + at(s.startAt + s.lengthMs) else "Ends " + at(now + left)
    return ClockFace((left / s.lengthMs.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f), clockText(if (s.waiting) s.lengthMs else left), phase, ends)
}

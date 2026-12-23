@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.focus.FocusMode
import app.kairo.focus.range
import app.kairo.focus.rangeLength
import app.kairo.ui.common.TabSearchBar
import app.kairo.ui.onboarding.tourTarget
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The Focus tab (canvas "focus" board): what to focus on, Pomodoro / Timer / From–To, the clock,
 * Start. While a session runs, the tab shows the session itself; its clock opens the full page ([FocusPage]).
 */
@Composable
fun FocusScreen(
    app: KairoApplication, onSearch: () -> Unit, onVoice: () -> Unit, onAccount: () -> Unit,
    onOpenRun: () -> Unit, onOpenStats: () -> Unit,
) {
    val focus = app.focus
    val s by focus.state.collectAsStateWithLifecycle()
    val prefs by focus.settings.collectAsStateWithLifecycle()
    val items = rememberFocusItems(app)
    val now = rememberFocusNow(s, focus)
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val item = items.of(s)
    val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
    val (from, to) = s.range(nowMin)
    val tooLong = s.mode == FocusMode.Range && rangeLength(from, to) > 600

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TabSearchBar("Search in focus", onSearch = onSearch, onVoice = onVoice, onMenu = null, onAccount = onAccount)
        Column(
            Modifier.padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 120.dp), // clear the floating nav
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Mode on the left (idle only), stats and settings on the right (owner, 2026-12-04: stats live on their own page).
            ModeRow(s.mode, editable = !s.active, focus::setMode, onStats = onOpenStats) { sheet = "settings" }
            AnimatedContent(s.active, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "focusIdle") { active ->
                // Running: the whole session right here (owner, 2026-12-12), clean like the idle screen; tap the clock for full screen.
                if (active) Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    RunningSession(app, now, 280.dp, onClockTap = onOpenRun) // one clock loop, so the end haptic fires once
                }
                else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Clean and minimal (owner, 2026-12-04): the clock on the plain screen, a small chip, Start.
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // Pomodoro: tap the clock for presets and custom timing.
                        val tap = if (s.mode == FocusMode.Pomodoro) Modifier.clickable(role = Role.Button, onClickLabel = "Change timer") { sheet = "custom" } else Modifier
                        FocusClock(ClockView.of(prefs.view), faceOf(s, now), 280.dp, Modifier.tourTarget("focus.clock", 140.dp).then(tap))
                    }
                    when (s.mode) {
                        FocusMode.Pomodoro -> {}
                        FocusMode.Timer -> TimerLength(s.timerMin, focus::setTimer)
                        FocusMode.Range -> RangeRow(from, to, if (tooLong) "Up to 10 hours" else null, { sheet = "from" }, { sheet = "to" })
                    }
                    // "Focus on" sits under the timer, right above Start (owner, 2026-12-23).
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        FocusOnChip(item, { sheet = "pick" }, Modifier.tourTarget("focus.task", 16.dp))
                    }
                    StartButton(if (s.mode == FocusMode.Range && from > nowMin) "Start at " + timeOfDay(from) else "Start", !tooLong) {
                        focus.start(); onOpenRun()
                    }
                }
            }
        }
    }

    when (sheet) {
        "pick" -> FocusPickSheet(items, keyOf(s), onDismiss = { sheet = null }) { it ->
            when (it.kind) {
                ItemKind.Task -> focus.setTask(it.id)
                ItemKind.Habit -> { focus.setHabit(it.id); if (it.habitLeftMin > 0) { focus.setMode(FocusMode.Timer); focus.setTimer(it.habitLeftMin) } }
                ItemKind.Event -> {
                    focus.setEvent(it.id, it.title)
                    val e = it.event!!
                    val a = e.start.hour * 60 + e.start.minute; val b = e.end.hour * 60 + e.end.minute
                    // An event that has ended: its length as a Timer; otherwise From–To (canvas pickRow).
                    if (!e.end.isAfter(java.time.LocalDateTime.now())) { focus.setMode(FocusMode.Timer); focus.setTimer(rangeLength(a, b).coerceIn(5, 600)) }
                    else { focus.setMode(FocusMode.Range); focus.setRange(a, b) }
                }
                else -> { focus.setTask(null) }
            }
        }
        "settings" -> FocusSettingsSheet(prefs, focus::setPrefs) { sheet = null }
        "custom" -> CustomSheet(s.focusMin, s.breakMin, s.sessions, focus::configure) { sheet = null }
        "from" -> TimeSheet("From", from, { focus.setRange(it, to) }) { sheet = null }
        "to" -> TimeSheet("To", to, { focus.setRange(from, it) }) { sheet = null }
    }
}

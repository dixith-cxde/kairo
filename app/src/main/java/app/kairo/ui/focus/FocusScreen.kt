@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.focus.FocusMode
import app.kairo.focus.Phase
import app.kairo.focus.range
import app.kairo.focus.rangeLength
import app.kairo.ui.onboarding.tourTarget
import app.kairo.ui.theme.KairoTheme
import java.time.LocalTime

@Composable
fun FocusScreen(
    app: KairoApplication,
    onSearch: () -> Unit,
    onVoice: () -> Unit,
    onAccount: () -> Unit,
    onOpenRun: () -> Unit,
    onOpenStats: () -> Unit,
) {
    val focus = app.focus
    val s by focus.state.collectAsStateWithLifecycle()
    val prefs by focus.settings.collectAsStateWithLifecycle()
    val profiles by remember(app) { focus.profiles }.collectAsStateWithLifecycle(initialValue = emptyList())
    val items = rememberFocusItems(app)
    val now = rememberFocusNow(s, focus)
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var aodActive by rememberSaveable { mutableStateOf(false) }

    val item = items.of(s)
    val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
    val (from, to) = s.range(nowMin)
    val tooLong = s.mode == FocusMode.Range && rangeLength(from, to) > 600
    val isBreak = s.active && s.phase == Phase.Break
    val topTitle = when {
        isBreak && s.isLongBreak -> "Long break"
        isBreak -> "Short break"
        else -> "Focus"
    }
    val activeProfile = profiles.firstOrNull { it.id == s.profileId }
    val topSubtitle = when {
        item.kind != ItemKind.None -> item.title
        activeProfile != null && s.mode == FocusMode.Pomodoro -> "${activeProfile.name} · ${s.mode.label}"
        else -> s.mode.label
    }

    Box(Modifier.fillMaxSize().background(KairoTheme.colors.bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(
                    if (prefs.aod) Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { aodActive = true } else Modifier,
                ),
        ) {
            FocusTopBar(
                title = topTitle,
                subtitle = topSubtitle,
                mode = s.mode,
                profiles = profiles,
                activeProfileId = s.profileId,
                canSwitchMode = !s.active,
                showAodButton = prefs.aod,
                onAod = { aodActive = true },
                onMode = focus::setMode,
                onSelectProfile = focus::applyProfile,
                onManageProfiles = { sheet = "profiles" },
                onSearch = onSearch,
                onVoice = onVoice,
                onStats = onOpenStats,
                onSettings = { sheet = "settings" },
                onAccount = onAccount,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = FocusCherry.ScreenPad)
                    .padding(top = 8.dp, bottom = 112.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                AnimatedContent(
                    s.active,
                    transitionSpec = { fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec) },
                    label = "focusIdle",
                ) { active ->
                    if (active) {
                        Column(
                            Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            RunningSession(app, now, 300.dp, onClockTap = onOpenRun, showItemHeader = false)
                        }
                    } else {
                        val startLabel = if (s.mode == FocusMode.Range && from > nowMin) {
                            "Start at " + timeOfDay(from)
                        } else {
                            "Start"
                        }
                        Column(
                            Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val clockTap = if (s.mode == FocusMode.Pomodoro) {
                                Modifier.clickable(role = Role.Button, onClickLabel = "Change timer") { sheet = "custom" }
                            } else {
                                Modifier
                            }
                            FocusClock(
                                view = ClockView.of(prefs.view),
                                f = faceOf(s, now),
                                size = 292.dp,
                                modifier = Modifier.tourTarget("focus.clock", 146.dp).then(clockTap),
                            )

                            when (s.mode) {
                                FocusMode.Pomodoro -> Spacer(Modifier.height(16.dp))
                                FocusMode.Timer -> {
                                    Spacer(Modifier.height(12.dp))
                                    TimerLength(s.timerMin, focus::setTimer)
                                    Spacer(Modifier.height(16.dp))
                                }
                                FocusMode.Range -> {
                                    Spacer(Modifier.height(12.dp))
                                    RangeRow(from, to, if (tooLong) "Up to 10 hours" else null, { sheet = "from" }, { sheet = "to" })
                                    Spacer(Modifier.height(16.dp))
                                }
                            }

                            IdleControls(
                                startLabel = startLabel,
                                enabled = !tooLong,
                                isPomodoro = s.mode == FocusMode.Pomodoro,
                                onStart = { focus.start(); onOpenRun() },
                                onCustomize = { sheet = if (s.mode == FocusMode.Pomodoro) "custom" else "settings" },
                                onStats = onOpenStats,
                                modifier = Modifier.tourTarget("focus.controls", 48.dp),
                            )

                            Spacer(Modifier.height(28.dp))
                            UpNextFooter(upNextOf(s, now))
                            Spacer(Modifier.height(16.dp))
                            FocusOnChip(
                                item = item,
                                onClick = { sheet = "pick" },
                                modifier = Modifier.tourTarget("focus.task", 22.dp),
                            )
                        }
                    }
                }
            }
        }

        if (aodActive) {
            FocusAodOverlay(
                face = faceOf(s, now),
                secureAod = prefs.secureAod,
                onExit = { aodActive = false },
            )
        }
    }

    when (sheet) {
        "pick" -> FocusPickSheet(items, keyOf(s), onDismiss = { sheet = null }) { it ->
            when (it.kind) {
                ItemKind.Task -> focus.setTask(it.id)
                ItemKind.Habit -> {
                    focus.setHabit(it.id)
                    if (it.habitLeftMin > 0) {
                        focus.setMode(FocusMode.Timer)
                        focus.setTimer(it.habitLeftMin)
                    }
                }
                ItemKind.Event -> {
                    focus.setEvent(it.id, it.title)
                    val e = it.event!!
                    val a = e.start.hour * 60 + e.start.minute
                    val b = e.end.hour * 60 + e.end.minute
                    if (!e.end.isAfter(java.time.LocalDateTime.now())) {
                        focus.setMode(FocusMode.Timer)
                        focus.setTimer(rangeLength(a, b).coerceIn(5, 600))
                    } else {
                        focus.setMode(FocusMode.Range)
                        focus.setRange(a, b)
                    }
                }
                else -> focus.setTask(null)
            }
        }
        "profiles" -> FocusProfilesSheet(
            profiles = profiles,
            activeProfileId = s.profileId,
            sessionActive = s.active,
            onSelect = focus::applyProfile,
            onSave = focus::saveProfile,
            onDelete = focus::deleteProfile,
            onDismiss = { sheet = null },
        )
        "settings" -> FocusSettingsSheet(
            p = prefs,
            onChange = focus::setPrefs,
            onManageProfiles = { sheet = "profiles" },
            onDismiss = { sheet = null },
        )
        "custom" -> CustomSheet(
            focus = s.focusMin,
            brk = s.breakMin,
            longBrk = s.longBreakMin,
            sessions = s.sessions,
            onChange = focus::configure,
            onManageProfiles = { sheet = "profiles" },
            onDismiss = { sheet = null },
        )
        "from" -> TimeSheet("From", from, { focus.setRange(it, to) }) { sheet = null }
        "to" -> TimeSheet("To", to, { focus.setRange(from, it) }) { sheet = null }
    }
}

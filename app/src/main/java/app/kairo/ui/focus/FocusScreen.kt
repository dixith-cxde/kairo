@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
import app.kairo.ui.onboarding.tourTarget
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.ui.common.WavyRing
import app.kairo.data.model.Task
import app.kairo.focus.Phase
import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.common.selectableRowColors
import app.kairo.ui.common.slowSpin
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

/** Focus (canvas Focus board): task chip, big ring in a turning Cookie12, session dots, Stop / Pause / +5. */
@Composable
fun FocusScreen(app: KairoApplication, onBack: () -> Unit) {
    val focus = app.focus
    val s by focus.state.collectAsStateWithLifecycle()
    val tasks by app.repository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val habits by app.habits.habits.collectAsStateWithLifecycle(initialValue = emptyList())
    val since = remember { LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    // remember: the 1 s timer recomposes this screen; a fresh Flow each time re-ran the query every second.
    val todayMin by remember(since) { app.database.focus().minutesSince(since) }.collectAsStateWithLifecycle(initialValue = 0)
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val haptic = LocalHapticFeedback.current
    var pickTask by remember { mutableStateOf(false) }
    var tune by remember { mutableStateOf(false) }

    // Tick once a second while running; when time's up, move to the next phase.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.running, s.endAt) {
        while (s.running) {
            now = System.currentTimeMillis()
            if (now >= s.endAt) { haptic.performHapticFeedback(HapticFeedbackType.Confirm); focus.finishPhase(); break }
            delay(1000 - now % 1000)
        }
    }
    val left = s.leftMs(now)
    val progress = 1f - left / s.phaseMs.toFloat().coerceAtLeast(1f)
    val ring by animateFloatAsState(progress.coerceIn(0f, 1f), MaterialTheme.motionScheme.slowEffectsSpec(), label = "ring")
    val task = tasks.firstOrNull { it.id == s.taskId }
    val habit = habits.firstOrNull { it.id == s.habitId }
    val isBreak = s.phase == Phase.Break
    val ringBg by animateColorAsState(if (isBreak) c.tertiaryContainer else c.primaryContainer, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "ringBg")
    val onRing = if (isBreak) c.onTertiaryContainer else c.onPrimaryContainer

    Scaffold(
        containerColor = k.bg,
        topBar = {
            TopAppBar(
                title = { Text("Focus") },
                navigationIcon = { IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") } },
                actions = { IconButton(onClick = { tune = true }, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_tune), "Focus settings") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = k.bg),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp).padding(bottom = 112.dp), // clear the floating nav
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            AssistChip(
                onClick = { pickTask = true },
                label = { Text(task?.title ?: habit?.name ?: "Pick a task or habit (optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(painterResource(if (habit != null) R.drawable.ic_local_fire_department else R.drawable.ic_task_alt), null, Modifier.size(18.dp)) },
                shape = CircleShape,
                modifier = Modifier.tourTarget("focus.task", 16.dp),
                colors = AssistChipDefaults.assistChipColors(containerColor = c.secondaryContainer, labelColor = c.onSecondaryContainer, leadingIconContentColor = c.onSecondaryContainer),
                border = null,
            )

            // The clock, in one of three views. Tap it while paused/reset to change the timing.
            val prefs = remember { app.getSharedPreferences("focus", android.content.Context.MODE_PRIVATE) }
            var view by remember { mutableStateOf(ClockView.valueOf(prefs.getString("view", ClockView.Ring.name)!!)) }
            val timeText = clockText(left)
            val caption = when (s.phase) {
                Phase.Idle -> "${minText(s.focusMin)} focus · ${s.sessions} sessions"
                Phase.Focus -> "of ${minText(s.focusMin)} · session ${s.session} of ${s.sessions}"
                Phase.Break -> "Break · ${minText(s.breakMin)}"
            }
            val clockMod = Modifier
                .tourTarget("focus.clock", 150.dp)
                .clickable(enabled = !s.running, role = Role.Button, onClickLabel = "Change timer") { tune = true }
                .semantics { contentDescription = "${minText((left / 60_000).toInt())} ${left / 1000 % 60} seconds left" }
            val viewSpring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            AnimatedContent(
                view,
                transitionSpec = {
                    (scaleIn(viewSpring, initialScale = 0.85f) + fadeIn()) togetherWith
                        (scaleOut(targetScale = 0.85f) + fadeOut())
                },
                label = "clockView",
            ) { v ->
                when (v) {
                    ClockView.Ring -> RingClock(ring, timeText, caption, ringBg, onRing, if (isBreak) c.tertiary else c.primary, clockMod)
                    ClockView.Liquid -> LiquidClock(ring, timeText, caption, ringBg, onRing, if (isBreak) c.tertiary else c.primary, clockMod)
                    ClockView.Minimal -> MinimalClock(ring, timeText, caption, if (isBreak) c.tertiary else c.primary, clockMod)
                }
            }
            // View switcher: M3 Expressive connected icon group.
            // Capped width so it stays a compact group under the clock (it used to wrap its content).
            ExpressiveGroup(
                ClockView.entries, isOn = { it == view },
                onPick = { v -> view = v; prefs.edit().putString("view", v.name).apply() },
                modifier = Modifier.widthIn(max = 280.dp).tourTarget("focus.views", 20.dp),
                height = Dp.Unspecified,
                weight = { it.label.length + 4f },
                colors = ToggleButtonDefaults.colors(),
                contentPadding = ToggleButtonDefaults.contentPaddingFor(ToggleButtonDefaults.MinHeight),
            ) { v, _ -> Text(v.label, style = MaterialTheme.typography.labelLarge) }

            // Session dots: done, current (ringed), to go.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.semantics { contentDescription = "Session ${s.session} of ${s.sessions}" }) {
                (1..s.sessions).forEach { i ->
                    val done = i < s.session || (i == s.session && isBreak)
                    val current = i == s.session && s.phase == Phase.Focus
                    val size by androidx.compose.animation.core.animateDpAsState(if (current) 16.dp else 12.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dot")
                    Box(Modifier.size(size).background(if (done || current) c.primary else c.surfaceContainerHighest, CircleShape))
                }
            }

            FocusControls(s, focus)

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(R.drawable.ic_schedule), null, Modifier.size(18.dp), tint = c.onSurfaceVariant)
                Text("Focused today: ", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                Text(minText(todayMin),
                    style = MaterialTheme.typography.labelLargeEmphasized, color = c.onSurface)
            }
        }
    }

    if (pickTask) FocusPickSheet(s, tasks, habits, onDismiss = { pickTask = false })

    if (tune) FocusSettingsSheet(s.focusMin, s.breakMin, s.sessions, onDismiss = { tune = false }) { f, b, n -> focus.configure(f, b, n) }
}


/**
 * Timer settings drawer: presets as a connected group, then sliders for any custom timing.
 * Changes apply right away when the timer isn't running, else from the next phase.
 */
@Composable
private fun FocusSettingsSheet(focusMin: Int, breakMin: Int, sessions: Int, onDismiss: () -> Unit, onChange: (Int, Int, Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val presets = listOf(Triple("Short", 15, 3), Triple("Pomodoro", 25, 5), Triple("Deep", 50, 10))
    var f by remember { mutableStateOf(focusMin.toFloat()) }
    var b by remember { mutableStateOf(breakMin.toFloat()) }
    var n by remember { mutableStateOf(sessions.toFloat()) }
    fun push() = onChange(f.toInt(), b.toInt(), n.toInt())
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Timer", style = MaterialTheme.typography.headlineSmallEmphasized)
            ExpressiveGroup(
                presets,
                isOn = { (_, pf, pb) -> f.toInt() == pf && b.toInt() == pb },
                onPick = { (_, pf, pb) -> f = pf.toFloat(); b = pb.toFloat(); push() },
                height = Dp.Unspecified,
                colors = ToggleButtonDefaults.colors(),
                contentPadding = ToggleButtonDefaults.contentPaddingFor(ToggleButtonDefaults.MinHeight),
            ) { (label, pf, pb), _ ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelLargeEmphasized)
                    Text("$pf · $pb", style = MaterialTheme.typography.labelSmall)
                }
            }
            // 5 min to 5 h in 5-min steps: 60 values, so 58 steps between the two ends.
            SliderRow("Focus", f, 5f..300f, 58, minText(f.toInt())) { f = it; push() }
            SliderRow("Break", b, 1f..30f, 28, "${b.toInt()} min") { b = it; push() }
            SliderRow("Sessions", n, 1f..8f, 6, "${n.toInt()}") { n = it; push() }
            Text("Tip: tap the clock while it's paused to come back here.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, valueText: String, onChange: (Float) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.headlineSmallEmphasized)
        }
        androidx.compose.material3.Slider(
            value = value.coerceIn(range), onValueChange = { onChange(kotlin.math.round(it)) },
            valueRange = range, steps = steps,
        )
    }
}


/** "25:00" under an hour, "1:40:00" past it. */
private fun clockText(ms: Long): String {
    val t = ms / 1000
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
}

/** "45 min", "2 h", "1 h 40 min". */
private fun minText(min: Int) = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60} h"
    else -> "${min / 60} h ${min % 60} min"
}

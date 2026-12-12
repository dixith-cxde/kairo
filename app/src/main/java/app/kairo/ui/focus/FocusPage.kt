@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.focus.Done
import app.kairo.focus.Phase
import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.theme.KairoTheme

/**
 * The running session (canvas "focus run"): hide, clock style, the item, the big clock, session
 * dots, Stop · Pause · +5. When a phase runs out the same page shows what's next ([FocusDone]).
 */
@Composable
fun FocusPage(app: KairoApplication, onBack: () -> Unit) {
    val focus = app.focus
    val s by focus.state.collectAsStateWithLifecycle()
    val prefs by focus.settings.collectAsStateWithLifecycle()
    val c = MaterialTheme.colorScheme
    LaunchedEffect(s.active) { if (!s.active) onBack() } // stopped (here, the widget or the notification)
    // Settings "Keep the screen on": only while this page shows a running clock.
    val view = LocalView.current
    DisposableEffect(prefs.keepScreen, s.running) {
        view.keepScreenOn = prefs.keepScreen && s.running
        onDispose { view.keepScreenOn = false }
    }

    // The page draws on the plain screen, outside any Surface: set the content colour for icons and text.
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides c.onSurface) {
    Column(Modifier.fillMaxSize().background(KairoTheme.colors.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_keyboard_arrow_down), "Hide") }
            Spacer(Modifier.weight(1f))
            if (s.done == null) ExpressiveGroup(
                ClockView.entries, { it.name == prefs.view }, { focus.setPrefs(prefs.copy(view = it.name)) },
                Modifier.width(176.dp).padding(end = 8.dp), height = 40.dp,
            ) { v, _ -> Icon(painterResource(v.icon), v.label, Modifier.size(20.dp)) }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) { RunningSession(app, rememberFocusNow(s, focus), 300.dp) }
    }
    }
}

/**
 * The running session itself: the item, the live clock, session dots and Stop · Pause · +5, or what's
 * next when a phase runs out. Shared by the full page and the Focus tab (owner, 2026-12-12: the tab
 * shows the whole session, not a one-line bar). [onClockTap] opens the full page from the tab.
 */
@Composable
internal fun RunningSession(app: KairoApplication, now: Long, clockSize: androidx.compose.ui.unit.Dp, onClockTap: (() -> Unit)? = null) {
    val focus = app.focus
    val s by focus.state.collectAsStateWithLifecycle()
    val prefs by focus.settings.collectAsStateWithLifecycle()
    val items = rememberFocusItems(app)
    val item = items.of(s)
    val c = MaterialTheme.colorScheme
    var asking by rememberSaveable { mutableStateOf(false) }
    var wasRunning by rememberSaveable { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ItemTile(item, 32.dp)
            Text(item.title, style = MaterialTheme.typography.titleMedium, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        AnimatedContent(s.done, transitionSpec = { (scaleIn(spring, 0.9f) + fadeIn()) togetherWith fadeOut() }, label = "done") { done ->
            if (done == null) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                val tap = onClockTap?.let { Modifier.clickable(onClickLabel = "Full screen", onClick = it) } ?: Modifier
                FocusClock(ClockView.of(prefs.view), faceOf(s, now), clockSize, tap)
                // The session count lives in the clock ("Focus · 1 of 4"), not in dots too (owner, 2026-12-12).
                Controls(
                    running = s.running, waiting = s.waiting,
                    onStop = {
                        // In a break, Stop skips it; in focus it asks (canvas zAskStop) and pauses meanwhile.
                        if (s.phase == Phase.Break) focus.nextFocus()
                        else if (s.waiting) focus.stopByUser()
                        else { wasRunning = s.running; focus.pause(); asking = true }
                    },
                    onToggle = focus::toggle, onPlus5 = focus::addFive,
                )
            } else FocusDone(app, s, item, done)
        }
    }
    if (asking) StopSheet(
        summary = "${minText((s.focusedMs() / 60_000).toInt())} of ${minText((s.lengthMs / 60_000).toInt())} on ${item.title}",
        canSave = s.canSave(),
        onSave = { focus.stopAndSave() }, onGiveUp = { focus.giveUp() },
        onKeepGoing = { if (wasRunning) focus.start() },
        onDismiss = { asking = false },
    )
}

/**
 * Stop · Pause/Resume · +5 (canvas .zctl) with Expressive shape morphing: the middle one is a
 * toggle, round while paused and square while running, squeezing on press; Stop and +5 are round
 * and squeeze on press. Shapes and their spring come from IconButtonDefaults (no hand-made shapes).
 */
@Composable
private fun Controls(running: Boolean, waiting: Boolean, onStop: () -> Unit, onToggle: () -> Unit, onPlus5: () -> Unit) {
    val side = 72.dp // M3 large is 96dp: three in a row overflow a 360dp phone
    val sideShapes = IconButtonDefaults.shapes(shape = IconButtonDefaults.largeRoundShape, pressedShape = IconButtonDefaults.largePressedShape)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        FilledTonalIconButton(onClick = onStop, shapes = sideShapes, modifier = Modifier.size(side)) {
            Icon(painterResource(R.drawable.ic_stop_filled), "Stop", Modifier.size(32.dp))
        }
        FilledIconToggleButton(
            checked = running, onCheckedChange = { onToggle() },
            shapes = IconButtonDefaults.toggleableShapes(
                shape = IconButtonDefaults.extraLargeRoundShape,
                pressedShape = IconButtonDefaults.extraLargePressedShape,
                checkedShape = IconButtonDefaults.extraLargeSquareShape,
            ),
            // Solid primary both ways (the main action, rule 4 spirit); only the shape tells running from paused.
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                checkedContainerColor = MaterialTheme.colorScheme.primary, checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.size(width = 120.dp, height = 96.dp),
        ) {
            val pop = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
            AnimatedContent(running, transitionSpec = { (scaleIn(pop) + fadeIn()) togetherWith (scaleOut() + fadeOut()) }, label = "play") { r ->
                Icon(painterResource(if (r) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled),
                    if (r) "Pause" else if (waiting) "Start now" else "Resume", Modifier.size(40.dp))
            }
        }
        FilledTonalIconButton(onClick = onPlus5, enabled = !waiting, shapes = sideShapes, modifier = Modifier.size(side)) {
            // A glyph "+" sits low beside the digit; an icon plus a trimmed "5" centres optically.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp))
                Text("5", style = MaterialTheme.typography.titleLarge.copy(
                    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                        androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both),
                ))
            }
        }
    }
}

/** A phase ran out (canvas "focus done"): a hero shape, what happened, and what's next. */
@Composable
private fun FocusDone(app: KairoApplication, s: app.kairo.focus.FocusState, item: FocusItem, done: Done) {
    val c = MaterialTheme.colorScheme
    val focus = app.focus
    val (icon, title, text) = when (done) {
        Done.Focus -> Triple(R.drawable.ic_local_cafe, "Time for a break", "Session ${s.session} of ${s.sessions} done")
        Done.Break -> Triple(R.drawable.ic_bolt, "Break over", "Next: session ${s.session + 1} of ${s.sessions}")
        Done.All -> Triple(R.drawable.ic_celebration, if (s.pomodoro) "All ${s.sessions} sessions done" else "Focus done",
            minText(if (s.pomodoro) s.focusMin * s.sessions else (s.lengthMs / 60_000).toInt()) + " on " + item.title +
                if (item.kind == ItemKind.Habit) " · logged to the habit" else "")
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Arch: an official MaterialShapes hero (no Cookie, owner 2026-12-04).
        Box(Modifier.size(144.dp).background(c.primaryContainer, MaterialShapes.Arch.toShape()), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(56.dp), tint = c.onPrimaryContainer)
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.headlineMediumEmphasized, color = c.onSurface)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        when (done) {
            Done.Focus -> {
                Big("Start ${s.breakMin} min break", R.drawable.ic_local_cafe, true) { focus.startBreak() }
                Big("Skip break", null, false) { focus.nextFocus() }
            }
            Done.Break -> Big("Start focus ${s.session + 1} of ${s.sessions}", R.drawable.ic_play_arrow_filled, true) { focus.nextFocus() }
            Done.All -> {
                val task = if (item.kind == ItemKind.Task) item else null
                if (task != null) Big("Mark task done", R.drawable.ic_task_alt, true) {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm) // rule 9: complete
                    app.appScope.launch { app.repository.setDone(listOf(task.id), true) }; focus.stop()
                }
                Big("Another round", R.drawable.ic_replay, task == null) { focus.anotherRound() }
                Big("Close", null, false) { focus.stop() }
            }
        }
    }
}

@Composable
private fun Big(label: String, icon: Int?, filled: Boolean, onClick: () -> Unit) {
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        icon?.let { Icon(painterResource(it), null, Modifier.size(20.dp)); Spacer(Modifier.size(8.dp)) }
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
    val m = Modifier.fillMaxWidth().height(56.dp)
    if (filled) Button(onClick = onClick, shapes = ButtonDefaults.shapes(), modifier = m, content = content)
    else FilledTonalButton(onClick = onClick, shapes = ButtonDefaults.shapes(), modifier = m, content = content)
}

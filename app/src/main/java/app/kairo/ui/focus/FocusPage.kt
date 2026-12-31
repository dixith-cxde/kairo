@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.focus.Done
import app.kairo.focus.FocusState
import app.kairo.focus.Phase
import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.common.FitText
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/**
 * Full-screen running session: matches Kairo's dynamic `bg` (`scheme.surface`) and plain
 * `onSurface` heading, replaces `+5` with Forward/Skip (`focus.skip()`), and supports AOD / Secure AOD.
 */
@Composable
fun FocusPage(app: KairoApplication, onBack: () -> Unit) {
    val focus = app.focus
    val s by focus.state.collectAsStateWithLifecycle()
    val prefs by focus.settings.collectAsStateWithLifecycle()
    val now = rememberFocusNow(s, focus)
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isBreak = s.phase == Phase.Break
    var aodActive by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(s.active) { if (!s.active) onBack() }

    val view = LocalView.current
    DisposableEffect(prefs.keepScreen, s.running, aodActive) {
        view.keepScreenOn = !aodActive && prefs.keepScreen && s.running
        onDispose { if (!aodActive) view.keepScreenOn = false }
    }

    val title = when {
        isBreak && s.isLongBreak -> "Long break"
        isBreak -> "Short break"
        else -> "Focus"
    }

    CompositionLocalProvider(LocalContentColor provides c.onSurface) {
        Box(Modifier.fillMaxSize().background(KairoTheme.colors.bg)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .then(
                        if (prefs.aod) Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { aodActive = true } else Modifier,
                    ),
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    navigationIcon = {
                        IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
                            Icon(painterResource(R.drawable.ic_keyboard_arrow_down), "Hide")
                        }
                    },
                    title = {
                        AnimatedContent(
                            targetState = title,
                            transitionSpec = {
                                slideInVertically(motion.defaultSpatialSpec()) { (-it * 0.8f).toInt() } togetherWith
                                    slideOutVertically(motion.defaultSpatialSpec()) { (it * 0.8f).toInt() }
                            },
                            label = "runTitle",
                        ) { t ->
                            FitText(
                                t,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = c.onSurface,
                            )
                        }
                    },
                    actions = {
                        if (prefs.aod) {
                            IconButton(onClick = { aodActive = true }, shapes = IconButtonDefaults.shapes()) {
                                Icon(painterResource(R.drawable.ic_aod), "Always-On Display", tint = c.onSurfaceVariant)
                            }
                        }
                    },
                )

                if (s.done == null) {
                    Box(Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
                        ExpressiveGroup(
                            ClockView.entries,
                            { it.name == prefs.view },
                            { focus.setPrefs(prefs.copy(view = it.name)) },
                            Modifier.width(184.dp),
                            height = 40.dp,
                        ) { v, _ -> Icon(painterResource(v.icon), v.label, Modifier.size(20.dp)) }
                    }
                }

                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = FocusCherry.ScreenPad),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.widthIn(max = FocusCherry.PaneMaxWidth), contentAlignment = Alignment.Center) {
                        RunningSession(app, now, 320.dp)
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
    }
}

/** Shared running session used on both the Focus tab and full-screen FocusPage. */
@Composable
internal fun RunningSession(
    app: KairoApplication,
    now: Long,
    clockSize: Dp,
    onClockTap: (() -> Unit)? = null,
    showItemHeader: Boolean = true,
) {
    val focus = app.focus
    val s by focus.state.collectAsStateWithLifecycle()
    val prefs by focus.settings.collectAsStateWithLifecycle()
    val items = rememberFocusItems(app)
    val item = items.of(s)
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isBreak = s.phase == Phase.Break
    var asking by rememberSaveable { mutableStateOf(false) }
    var wasRunning by rememberSaveable { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showItemHeader && item.kind != ItemKind.None) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                ItemTile(item, 32.dp)
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val spring = motion.defaultSpatialSpec<Float>()
        AnimatedContent(
            s.done,
            transitionSpec = { (scaleIn(spring, 0.9f) + fadeIn()) togetherWith fadeOut() },
            label = "done",
        ) { done ->
            if (done == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val tap = onClockTap?.let { Modifier.clickable(onClickLabel = "Full screen", onClick = it) } ?: Modifier
                    FocusClock(ClockView.of(prefs.view), faceOf(s, now), clockSize, tap)
                    Spacer(Modifier.height(16.dp))
                    Controls(
                        running = s.running,
                        waiting = s.waiting,
                        isBreak = isBreak,
                        onStop = {
                            if (s.phase == Phase.Break) focus.skip()
                            else if (s.waiting) focus.stopByUser()
                            else {
                                wasRunning = s.running
                                focus.pause()
                                asking = true
                            }
                        },
                        onToggle = focus::toggle,
                        onSkip = focus::skip,
                    )
                    Spacer(Modifier.height(28.dp))
                    UpNextFooter(upNextOf(s, now))
                }
            } else {
                FocusDone(app, s, item, done)
            }
        }
    }

    if (asking) {
        StopSheet(
            summary = "${minText((s.focusedMs() / 60_000).toInt())} of ${minText((s.lengthMs / 60_000).toInt())} on ${item.title}",
            canSave = s.canSave(),
            onSave = { focus.stopAndSave() },
            onGiveUp = { focus.giveUp() },
            onKeepGoing = { if (wasRunning) focus.start() },
            onDismiss = { asking = false },
        )
    }
}

/**
 * Expressive ButtonGroup: Play/Pause (128x96 toggle), Stop (96x96 tonal), and
 * Forward / Skip (64x96 tonal) moving straight to the break / next session.
 */
@Composable
private fun Controls(
    running: Boolean,
    waiting: Boolean,
    isBreak: Boolean,
    onStop: () -> Unit,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val mainColor by animateColorAsState(if (isBreak) c.tertiary else c.primary, motion.slowEffectsSpec(), label = "ctlMain")
    val onMainColor by animateColorAsState(if (isBreak) c.onTertiary else c.onPrimary, motion.slowEffectsSpec(), label = "ctlOnMain")
    val subColor by animateColorAsState(if (isBreak) c.tertiaryContainer else c.secondaryContainer, motion.slowEffectsSpec(), label = "ctlSub")
    val onSubColor by animateColorAsState(if (isBreak) c.onTertiaryContainer else c.onSecondaryContainer, motion.slowEffectsSpec(), label = "ctlOnSub")
    val interactionSources = remember { List(3) { MutableInteractionSource() } }
    val skipLabel = if (isBreak) "Skip break" else "Skip to break"

    ButtonGroup(
        overflowIndicator = { state ->
            ButtonGroupDefaults.OverflowIndicator(
                state,
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = subColor, contentColor = onSubColor),
                modifier = Modifier.size(64.dp, 96.dp),
            )
        },
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        customItem(
            buttonGroupContent = {
                FilledIconToggleButton(
                    checked = running,
                    onCheckedChange = { onToggle() },
                    shapes = IconButtonDefaults.toggleableShapes(
                        checkedShape = MaterialTheme.shapes.extraLarge,
                    ),
                    colors = IconButtonDefaults.filledIconToggleButtonColors(
                        containerColor = mainColor,
                        contentColor = onMainColor,
                        checkedContainerColor = mainColor,
                        checkedContentColor = onMainColor,
                    ),
                    interactionSource = interactionSources[0],
                    modifier = Modifier
                        .size(width = 128.dp, height = 96.dp)
                        .animateWidth(interactionSources[0]),
                ) {
                    val pop = motion.fastSpatialSpec<Float>()
                    AnimatedContent(
                        running,
                        transitionSpec = { (scaleIn(pop) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                        label = "playPause",
                    ) { r ->
                        Icon(
                            painterResource(if (r) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled),
                            if (r) "Pause" else if (waiting) "Start now" else "Resume",
                            Modifier.size(34.dp),
                        )
                    }
                }
            },
            menuContent = { state ->
                DropdownMenuItem(
                    leadingIcon = { Icon(painterResource(if (running) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled), null) },
                    text = { Text(if (running) "Pause" else if (waiting) "Start now" else "Resume") },
                    onClick = { onToggle(); state.dismiss() },
                )
            },
        )
        customItem(
            buttonGroupContent = {
                FilledTonalIconButton(
                    onClick = onStop,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = subColor,
                        contentColor = onSubColor,
                    ),
                    shapes = IconButtonDefaults.shapes(),
                    interactionSource = interactionSources[1],
                    modifier = Modifier
                        .size(96.dp)
                        .animateWidth(interactionSources[1]),
                ) {
                    Icon(painterResource(R.drawable.ic_stop_filled), "Stop", Modifier.size(32.dp))
                }
            },
            menuContent = { state ->
                DropdownMenuItem(
                    leadingIcon = { Icon(painterResource(R.drawable.ic_stop_filled), null) },
                    text = { Text("Stop") },
                    onClick = { onStop(); state.dismiss() },
                )
            },
        )
        customItem(
            buttonGroupContent = {
                FilledTonalIconButton(
                    onClick = onSkip,
                    enabled = !waiting,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = subColor,
                        contentColor = onSubColor,
                    ),
                    shapes = IconButtonDefaults.shapes(),
                    interactionSource = interactionSources[2],
                    modifier = Modifier
                        .size(width = 64.dp, height = 96.dp)
                        .animateWidth(interactionSources[2]),
                ) {
                    Icon(painterResource(R.drawable.ic_skip_next), skipLabel, Modifier.size(32.dp))
                }
            },
            menuContent = { state ->
                DropdownMenuItem(
                    leadingIcon = { Icon(painterResource(R.drawable.ic_skip_next), null) },
                    text = { Text(skipLabel) },
                    onClick = { onSkip(); state.dismiss() },
                )
            },
        )
    }
}

/** Phase-complete screen supporting short & long breaks cleanly. */
@Composable
private fun FocusDone(app: KairoApplication, s: FocusState, item: FocusItem, done: Done) {
    val c = MaterialTheme.colorScheme
    val focus = app.focus
    val heroBg = if (done == Done.Focus) c.tertiaryContainer else c.primaryContainer
    val heroFg = if (done == Done.Focus) c.onTertiaryContainer else c.onPrimaryContainer
    val (icon, title, text) = when (done) {
        Done.Focus -> Triple(
            R.drawable.ic_local_cafe,
            if (s.isLongBreak) "Time for a long break" else "Time for a break",
            "Session ${s.session} of ${s.sessions} done",
        )
        Done.Break -> Triple(R.drawable.ic_bolt, "Break over", "Next: session ${s.session + 1} of ${s.sessions}")
        Done.All -> Triple(
            R.drawable.ic_celebration,
            if (s.pomodoro) "All ${s.sessions} sessions done" else "Focus done",
            minText(if (s.pomodoro) s.focusMin * s.sessions else (s.lengthMs / 60_000).toInt()) +
                " on " + item.title +
                if (item.kind == ItemKind.Habit) " · logged to the habit" else "",
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    ) {
        Box(
            Modifier.size(144.dp).background(heroBg, MaterialShapes.Arch.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), null, Modifier.size(56.dp), tint = heroFg)
        }
        Spacer(Modifier.height(20.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = c.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))

        val haptic = LocalHapticFeedback.current
        Column(verticalArrangement = Arrangement.spacedBy(FocusCherry.SegmentGap + 2.dp)) {
            when (done) {
                Done.Focus -> {
                    val mins = if (s.isLongBreak) s.longBreakMin else s.breakMin
                    StackedAction(
                        if (s.isLongBreak) "Start $mins min long break" else "Start $mins min break",
                        R.drawable.ic_local_cafe,
                        true,
                        0,
                        2,
                    ) { focus.startBreak(long = s.isLongBreak) }
                    StackedAction(if (s.isLongBreak) "Finish session" else "Skip break", null, false, 1, 2) {
                        if (s.isLongBreak) focus.stop() else focus.nextFocus()
                    }
                }
                Done.Break -> {
                    StackedAction("Start focus ${s.session + 1} of ${s.sessions}", R.drawable.ic_play_arrow_filled, true, 0, 1) {
                        focus.nextFocus()
                    }
                }
                Done.All -> {
                    val task = if (item.kind == ItemKind.Task) item else null
                    val total = if (task != null) 3 else 2
                    var idx = 0
                    if (task != null) {
                        StackedAction("Mark task done", R.drawable.ic_task_alt, true, idx++, total) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            app.appScope.launch { app.repository.setDone(listOf(task.id), true) }
                            focus.stop()
                        }
                    }
                    StackedAction("Another round", R.drawable.ic_replay, task == null, idx++, total) { focus.anotherRound() }
                    StackedAction("Close", null, false, idx, total) { focus.stop() }
                }
            }
        }
    }
}

@Composable
private fun StackedAction(
    label: String,
    icon: Int?,
    filled: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val shape = FocusCherry.segmentShape(index, count, FocusCherry.ActionOuter, FocusCherry.ActionInner)
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        icon?.let { Icon(painterResource(it), null, Modifier.size(20.dp)); Spacer(Modifier.size(8.dp)) }
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
    val mod = Modifier.fillMaxWidth().height(56.dp)
    if (filled) Button(onClick = onClick, shape = shape, modifier = mod, content = content)
    else FilledTonalButton(onClick = onClick, shape = shape, modifier = mod, content = content)
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusMode
import app.kairo.ui.theme.CherryType

/**
 * Tomato-style centered bold TopAppBar for the Focus tab. Keeps every existing Kairo action
 * (Search, Voice, App settings, Mode switcher, Focus stats, Focus settings) 1–2 taps away.
 */
@Composable
fun FocusTopBar(
    title: String,
    subtitle: String,
    isBreak: Boolean,
    mode: FocusMode,
    canSwitchMode: Boolean,
    onMode: (FocusMode) -> Unit,
    onSearch: () -> Unit,
    onVoice: () -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
    onAccount: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val titleColor by animateColorAsState(
        if (isBreak) c.tertiary else c.primary,
        motion.slowEffectsSpec(),
        label = "focusTitleColor",
    )
    var menuOpen by remember { mutableStateOf(false) }

    CenterAlignedTopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = c.surface,
        ),
        navigationIcon = {
            FilledTonalIconButton(
                onClick = onSearch,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = c.surfaceContainerHigh,
                    contentColor = c.onSurface,
                ),
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Icon(painterResource(R.drawable.ic_search), "Search in focus", Modifier.size(20.dp))
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(
                    targetState = title,
                    transitionSpec = {
                        slideInVertically(motion.defaultSpatialSpec()) { (-it * 1.25f).toInt() } togetherWith
                            slideOutVertically(motion.defaultSpatialSpec()) { (it * 1.25f).toInt() }
                    },
                    label = "focusTitle",
                ) { t ->
                    Text(
                        t,
                        style = CherryType.topBarTitle,
                        color = titleColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
                AnimatedContent(
                    targetState = subtitle,
                    label = "focusSubtitle",
                ) { sub ->
                    Text(
                        sub,
                        style = MaterialTheme.typography.labelLarge,
                        color = c.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        actions = {
            FilledTonalIconButton(
                onClick = onStats,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = c.surfaceContainerHigh,
                    contentColor = c.onSurface,
                ),
            ) {
                Icon(painterResource(R.drawable.ic_bar_chart), "Focus stats", Modifier.size(20.dp))
            }
            Box(Modifier.padding(end = 8.dp)) {
                FilledTonalIconToggleButton(
                    checked = menuOpen,
                    onCheckedChange = { menuOpen = it },
                    shapes = IconButtonDefaults.toggleableShapes(),
                ) {
                    Icon(painterResource(R.drawable.ic_tune), "Focus menu", Modifier.size(20.dp))
                }
                DropdownMenuPopup(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 2)) {
                        FocusMode.entries.forEachIndexed { i, m ->
                            SelectableDropdownMenuItem(
                                selected = m == mode,
                                enabled = canSwitchMode,
                                onClick = { menuOpen = false; onMode(m) },
                                text = { Text(m.label) },
                                supportingText = { Text(m.hint) },
                                leadingIcon = { Icon(painterResource(m.icon), null, Modifier.size(20.dp)) },
                                shapes = MenuDefaults.itemShape(i, FocusMode.entries.size),
                            )
                        }
                    }
                    Spacer(Modifier.height(MenuDefaults.GroupSpacing))
                    DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 2)) {
                        DropdownMenuItem(
                            onClick = { menuOpen = false; onSettings() },
                            text = { Text("Focus settings") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_tune), null, Modifier.size(20.dp)) },
                        )
                        DropdownMenuItem(
                            onClick = { menuOpen = false; onVoice() },
                            text = { Text("Add by voice") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_mic), null, Modifier.size(20.dp)) },
                        )
                        DropdownMenuItem(
                            onClick = { menuOpen = false; onAccount() },
                            text = { Text("App settings") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_settings), null, Modifier.size(20.dp)) },
                        )
                    }
                }
            }
        },
    )
}

/**
 * Tomato-style expressive 3-button idle control group: Start (128x96 primary pill),
 * Customize / Timer settings (96x96 tonal circle), and Stats (64x96 tonal pill).
 */
@Composable
fun IdleControls(
    startLabel: String,
    enabled: Boolean,
    isPomodoro: Boolean,
    onStart: () -> Unit,
    onCustomize: () -> Unit,
    onStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val interactionSources = remember { List(3) { MutableInteractionSource() } }
    ButtonGroup(
        overflowIndicator = { state ->
            ButtonGroupDefaults.OverflowIndicator(
                state,
                colors = IconButtonDefaults.filledTonalIconButtonColors(),
                modifier = Modifier.size(64.dp, 96.dp),
            )
        },
        modifier = modifier.padding(horizontal = 8.dp),
    ) {
        customItem(
            buttonGroupContent = {
                FilledIconButton(
                    onClick = onStart,
                    enabled = enabled,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = c.primary,
                        contentColor = c.onPrimary,
                    ),
                    shapes = IconButtonDefaults.shapes(),
                    interactionSource = interactionSources[0],
                    modifier = Modifier
                        .size(width = 128.dp, height = 96.dp)
                        .animateWidth(interactionSources[0]),
                ) {
                    Icon(painterResource(R.drawable.ic_play_arrow_filled), startLabel, Modifier.size(34.dp))
                }
            },
            menuContent = { state ->
                DropdownMenuItem(
                    leadingIcon = { Icon(painterResource(R.drawable.ic_play_arrow_filled), null) },
                    text = { Text(startLabel) },
                    onClick = { onStart(); state.dismiss() },
                )
            },
        )
        customItem(
            buttonGroupContent = {
                FilledTonalIconButton(
                    onClick = onCustomize,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = c.secondaryContainer,
                        contentColor = c.onSecondaryContainer,
                    ),
                    shapes = IconButtonDefaults.shapes(),
                    interactionSource = interactionSources[1],
                    modifier = Modifier
                        .size(96.dp)
                        .animateWidth(interactionSources[1]),
                ) {
                    Icon(
                        painterResource(if (isPomodoro) R.drawable.ic_tune else R.drawable.ic_settings),
                        if (isPomodoro) "Customize timer" else "Focus settings",
                        Modifier.size(28.dp),
                    )
                }
            },
            menuContent = { state ->
                DropdownMenuItem(
                    leadingIcon = { Icon(painterResource(R.drawable.ic_tune), null) },
                    text = { Text(if (isPomodoro) "Customize timer" else "Focus settings") },
                    onClick = { onCustomize(); state.dismiss() },
                )
            },
        )
        customItem(
            buttonGroupContent = {
                FilledTonalIconButton(
                    onClick = onStats,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = c.secondaryContainer,
                        contentColor = c.onSecondaryContainer,
                    ),
                    shapes = IconButtonDefaults.shapes(),
                    interactionSource = interactionSources[2],
                    modifier = Modifier
                        .size(width = 64.dp, height = 96.dp)
                        .animateWidth(interactionSources[2]),
                ) {
                    Icon(painterResource(R.drawable.ic_bar_chart), "Focus stats", Modifier.size(26.dp))
                }
            },
            menuContent = { state ->
                DropdownMenuItem(
                    leadingIcon = { Icon(painterResource(R.drawable.ic_bar_chart), null) },
                    text = { Text("Focus stats") },
                    onClick = { onStats(); state.dismiss() },
                )
            },
        )
    }
}

/** Tomato-style centered "Up next" footer with vertically flipping duration & label. */
@Composable
fun UpNextFooter(info: UpNextInfo, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val accent by animateColorAsState(
        if (info.isBreak) c.tertiary else c.primary,
        motion.slowEffectsSpec(),
        label = "upNextColor",
    )
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Up next",
            style = MaterialTheme.typography.titleSmall,
            color = c.onSurfaceVariant,
        )
        AnimatedContent(
            targetState = info.value,
            transitionSpec = {
                slideInVertically(motion.defaultSpatialSpec()) { (-it * 1.25f).toInt() } togetherWith
                    slideOutVertically(motion.defaultSpatialSpec()) { (it * 1.25f).toInt() }
            },
            label = "upNextVal",
        ) { value ->
            Text(
                value,
                style = CherryType.nextDuration,
                color = accent,
                textAlign = TextAlign.Center,
            )
        }
        AnimatedContent(
            targetState = info.label,
            transitionSpec = {
                slideInVertically(motion.defaultSpatialSpec()) { (-it * 1.25f).toInt() } togetherWith
                    slideOutVertically(motion.defaultSpatialSpec()) { (it * 1.25f).toInt() }
            },
            label = "upNextLabel",
        ) { label ->
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                color = c.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** "Focus on" pill chip (styled with Tomato's soft tonal pill). */
@Composable
fun FocusOnChip(item: FocusItem, onClick: () -> Unit, modifier: Modifier = Modifier, isBreak: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        if (isBreak) c.tertiaryContainer else c.secondaryContainer,
        MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "chipBg",
    )
    val fg by animateColorAsState(
        if (isBreak) c.onTertiaryContainer else c.onSecondaryContainer,
        MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "chipFg",
    )
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                if (item.kind == ItemKind.None) "Focus on…" else item.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
            )
        },
        leadingIcon = { Icon(painterResource(item.icon), null, Modifier.size(18.dp)) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp)) },
        shape = CircleShape,
        border = null,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = bg,
            labelColor = fg,
            leadingIconContentColor = fg,
            trailingIconContentColor = fg,
        ),
        modifier = modifier.widthIn(max = 300.dp).height(44.dp),
    )
}

private val FocusMode.hint
    get() = when (this) {
        FocusMode.Pomodoro -> "Focus and break rounds"
        FocusMode.Timer -> "One block of time"
        FocusMode.Range -> "Between two clock times"
    }

private val FocusMode.icon
    get() = when (this) {
        FocusMode.Pomodoro -> R.drawable.ic_timer
        FocusMode.Timer -> R.drawable.ic_hourglass_bottom
        FocusMode.Range -> R.drawable.ic_schedule
    }

/** Focus · break presets, plus Custom (canvas PRE). */
val PRESETS = listOf(Triple(25, 5, 4), Triple(50, 10, 3), Triple(15, 3, 4))

/** Slider stops: 5–60 by 5, to 3 h by 15, to 10 h by 30 (canvas LENV). */
val LEN_STOPS: List<Int> = (5..60 step 5) + (75..180 step 15) + (210..600 step 30)
val FOCUS_STOPS: List<Int> = (5..60 step 5) + (75..300 step 15)
val BREAK_STOPS: List<Int> = (1..30).toList()

/** An M3 slider over fixed stops (index based, so steps stay even on screen). Public for HabitRemind. */
@Composable
fun StopSlider(stops: List<Int>, value: Int, onValue: (Int) -> Unit, modifier: Modifier = Modifier) {
    val i = stops.indices.minByOrNull { kotlin.math.abs(stops[it] - value) } ?: 0
    Slider(
        value = i.toFloat(),
        onValueChange = { onValue(stops[it.toInt().coerceIn(stops.indices)]) },
        valueRange = 0f..stops.lastIndex.toFloat(),
        steps = (stops.size - 2).coerceAtLeast(0),
        modifier = modifier,
        colors = SliderDefaults.colors(
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent,
        ),
    )
}

/** Timer: length from 5 min to 10 h inside a Tomato-style surfaceBright card. */
@Composable
fun TimerLength(min: Int, onMin: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = FocusCherry.segmentShape(0, 1),
        color = c.surfaceBright,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            StopSlider(LEN_STOPS, min, onMin)
            Row(Modifier.fillMaxWidth()) {
                Text("5 min", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("10 h", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            }
        }
    }
}

/** From -> To time boxes styled after Tomato's grouped MinuteInputField cards (16dp outer / 4dp inner / 2dp gap). */
@Composable
fun RangeRow(from: Int, to: Int, error: String?, onFrom: () -> Unit, onTo: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FocusCherry.SegmentGap)) {
            val leftShape = androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = FocusCherry.OuterCorner, bottomStart = FocusCherry.OuterCorner,
                topEnd = FocusCherry.InnerCorner, bottomEnd = FocusCherry.InnerCorner,
            )
            val rightShape = androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = FocusCherry.InnerCorner, bottomStart = FocusCherry.InnerCorner,
                topEnd = FocusCherry.OuterCorner, bottomEnd = FocusCherry.OuterCorner,
            )
            TimeBox("From", timeOfDay(from), leftShape, onFrom, Modifier.weight(1f))
            TimeBox("To", timeOfDay(to), rightShape, onTo, Modifier.weight(1f))
        }
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodyMedium, color = c.error, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun TimeBox(
    label: String,
    time: String,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = shape, color = c.surfaceBright, modifier = modifier) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Text(
                time,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = CherryType.roundedBoldFont,
                    fontFeatureSettings = "tnum",
                ),
                color = c.onSurface,
                maxLines = 1,
            )
        }
    }
}

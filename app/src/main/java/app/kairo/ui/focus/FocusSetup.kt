@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusMode
import app.kairo.ui.theme.KairoTheme

/** "Focus on" as a small chip (owner, 2026-12-04: the old chip was nicer than a big row); opens the picker drawer. */
@Composable
fun FocusOnChip(item: FocusItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.AssistChip(
        onClick = onClick,
        label = { Text(if (item.kind == ItemKind.None) "Focus on…" else item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(item.icon), null, Modifier.size(18.dp)) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp)) },
        shape = androidx.compose.foundation.shape.CircleShape, border = null,
        colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(containerColor = c.secondaryContainer, labelColor = c.onSecondaryContainer,
            leadingIconContentColor = c.onSecondaryContainer, trailingIconContentColor = c.onSecondaryContainer),
        modifier = modifier.widthIn(max = 300.dp),
    )
}

/**
 * The mode as a small dropdown on the left, settings on the right (owner, 2026-12-04: the
 * three-button group read heavy). The menu is the Expressive grouped DropdownMenuPopup (rule 12);
 * the current mode is tinted, no check mark.
 */
@Composable
fun ModeRow(mode: FocusMode, editable: Boolean, onMode: (FocusMode) -> Unit, onStats: () -> Unit, onTune: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (editable) Box {
            // Trigger: a tonal pill (icon, mode, chevron that turns while the menu is open).
            val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chevron")
            androidx.compose.material3.FilledTonalButton(
                onClick = { open = true }, shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(start = 12.dp, end = 10.dp), modifier = Modifier.height(40.dp),
            ) {
                Icon(painterResource(mode.icon), null, Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(mode.label, style = MaterialTheme.typography.labelLarge)
                Icon(painterResource(R.drawable.ic_expand_more), "Change mode", Modifier.padding(start = 4.dp).size(18.dp).rotate(turn))
            }
            // Menu: the Expressive grouped DropdownMenuPopup with selectable items (rule 12).
            DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                    FocusMode.entries.forEachIndexed { i, m ->
                        SelectableDropdownMenuItem(
                            selected = m == mode,
                            onClick = { open = false; onMode(m) },
                            text = { Text(m.label) },
                            supportingText = { Text(m.hint) },
                            shapes = MenuDefaults.itemShape(i, FocusMode.entries.size),
                            leadingIcon = { Icon(painterResource(m.icon), null, Modifier.size(20.dp)) },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onStats, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_bar_chart), "Focus stats", tint = c.onSurfaceVariant)
        }
        Spacer(Modifier.size(4.dp))
        FilledTonalIconButton(onClick = onTune, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_tune), "Focus settings")
        }
    }
}

private val FocusMode.hint get() = when (this) {
    FocusMode.Pomodoro -> "Focus and break rounds"
    FocusMode.Timer -> "One block of time"
    FocusMode.Range -> "Between two clock times"
}

private val FocusMode.icon get() = when (this) {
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

/** An M3 slider over fixed stops (index based, so the steps stay even on screen). */
@Composable
fun StopSlider(stops: List<Int>, value: Int, onValue: (Int) -> Unit, modifier: Modifier = Modifier) {
    val i = stops.indices.minByOrNull { kotlin.math.abs(stops[it] - value) } ?: 0
    Slider(value = i.toFloat(), onValueChange = { onValue(stops[it.toInt().coerceIn(stops.indices)]) },
        valueRange = 0f..stops.lastIndex.toFloat(), steps = (stops.size - 2).coerceAtLeast(0), modifier = modifier,
        // No tick dot per stop (30+ dots read as noise); the canvas XS slider shows only the end stop.
        colors = androidx.compose.material3.SliderDefaults.colors(activeTickColor = androidx.compose.ui.graphics.Color.Transparent, inactiveTickColor = androidx.compose.ui.graphics.Color.Transparent))
}

/** Timer: length from 5 min to 10 h. */
@Composable
fun TimerLength(min: Int, onMin: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        StopSlider(LEN_STOPS, min, onMin)
        Row(Modifier.fillMaxWidth()) {
            Text("5 min", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("10 h", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        }
    }
}

/** From → To (canvas .zrng): each opens the time drawer. */
@Composable
fun RangeRow(from: Int, to: Int, error: String?, onFrom: () -> Unit, onTo: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeBox("From", timeOfDay(from), onFrom, Modifier.weight(1f))
            Icon(painterResource(R.drawable.ic_arrow_forward), null, tint = c.onSurfaceVariant)
            TimeBox("To", timeOfDay(to), onTo, Modifier.weight(1f))
        }
        if (error != null) Text(error, style = MaterialTheme.typography.bodyMedium, color = c.error, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun TimeBox(label: String, time: String, onClick: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = KairoTheme.colors.chip, modifier = modifier) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Text(time, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), color = c.onSurface)
        }
    }
}

/** The big Start (canvas .zgo): solid primary, play icon. */
@Composable
fun StartButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().height(64.dp)) {
        Icon(painterResource(R.drawable.ic_play_arrow_filled), null, Modifier.size(28.dp))
        Spacer(Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

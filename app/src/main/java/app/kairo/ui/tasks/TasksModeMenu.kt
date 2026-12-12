@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.tasks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.kairo.R
import app.kairo.ui.onboarding.tourTarget

private fun icon(m: TasksMode) = if (m == TasksMode.List) R.drawable.ic_view_agenda else R.drawable.ic_schedule

/**
 * List / Timeline (owner, 2026-12-12): the M3 Expressive split button, label and chevron as two
 * halves. Opening it grows the pill itself downward (one shape, not a menu floating beside it) and
 * lists only the other views; the current one stays at the top with the chevron turned up.
 */
@Composable
internal fun ModeMenu(mode: TasksMode, onMode: (TasksMode) -> Unit) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val shown = remember { MutableTransitionState(false) }
    var width by remember { mutableIntStateOf(0) }
    val open = shown.targetState
    val turn by animateFloatAsState(if (open) 180f else 0f, motion.fastSpatialSpec(), label = "chevron")
    fun toggle() { shown.targetState = !shown.targetState }

    Box(Modifier.tourTarget("tasks.mode", 20.dp)) {
        SplitButtonLayout(
            modifier = Modifier.height(40.dp).onSizeChanged { width = it.width },
            leadingButton = {
                SplitButtonDefaults.TonalLeadingButton(onClick = ::toggle, contentPadding = PaddingValues(start = 14.dp, end = 12.dp)) {
                    Icon(painterResource(icon(mode)), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(mode.name, style = MaterialTheme.typography.labelLarge)
                }
            },
            trailingButton = {
                SplitButtonDefaults.TonalTrailingButton(checked = open, onCheckedChange = { toggle() }) {
                    Icon(painterResource(R.drawable.ic_expand_more), "Change view", Modifier.size(20.dp).rotate(turn))
                }
            },
        )
        // Open: the same pill, grown down over the page, with the other views under the current one.
        if (shown.currentState || shown.targetState) Popup(
            alignment = Alignment.TopStart, onDismissRequest = { shown.targetState = false },
            properties = PopupProperties(focusable = true),
        ) {
            val w = with(LocalDensity.current) { width.toDp() }
            Column(Modifier.width(w).clip(RoundedCornerShape(20.dp)).background(c.secondaryContainer)) {
                Row(
                    Modifier.fillMaxWidth().height(40.dp).clickable(onClickLabel = "Close") { shown.targetState = false }
                        .padding(start = 14.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(icon(mode)), null, Modifier.size(18.dp), tint = c.onSecondaryContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(mode.name, style = MaterialTheme.typography.labelLarge, color = c.onSecondaryContainer, modifier = Modifier.weight(1f))
                    Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(20.dp).rotate(turn), tint = c.onSecondaryContainer)
                }
                AnimatedVisibility(
                    shown,
                    enter = expandVertically(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                    exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp)) {
                        TasksMode.entries.filter { it != mode }.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp))
                                    .clickable(role = Role.RadioButton) { shown.targetState = false; onMode(m) }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(painterResource(icon(m)), null, Modifier.size(18.dp), tint = c.onSecondaryContainer)
                                Spacer(Modifier.width(8.dp))
                                Text(m.name, style = MaterialTheme.typography.labelLarge, color = c.onSecondaryContainer)
                            }
                        }
                    }
                }
            }
        }
    }
}

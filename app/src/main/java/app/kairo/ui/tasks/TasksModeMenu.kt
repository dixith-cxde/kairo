@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.tasks

import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.kairo.R
import app.kairo.ui.onboarding.tourTarget

private fun icon(m: TasksMode) = if (m == TasksMode.List) R.drawable.ic_view_agenda else R.drawable.ic_schedule
private val Big = 22.dp
private val Inner = 22.dp // closed: two full bubbles that merge as the menu opens
private val Gap = 2.dp

/**
 * List / Timeline (owner, 2026-12-12): a split button (label | chevron) that, when opened, closes
 * its own split and grows the other views out of its bottom, so the open menu is one pill. [p] runs
 * 0 → 1 on a motion-scheme spring; closing plays it back, so the split returns smoothly.
 */
@Composable
internal fun ModeMenu(mode: TasksMode, onMode: (TasksMode) -> Unit) {
    val panel = remember { MutableTransitionState(false) }
    val p by animateFloatAsState(if (panel.targetState) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "split")
    // The open pill floats above the page; the one in the layout hides under it until fully closed.
    val floating = panel.targetState || !panel.isIdle || p > 0.001f
    var width by remember { mutableIntStateOf(0) }
    fun toggle() { panel.targetState = !panel.targetState }
    Box(Modifier.tourTarget("tasks.mode", 22.dp)) {
        Pill(mode, 0f, null, ::toggle, {}, Modifier.alpha(if (floating) 0f else 1f).onSizeChanged { width = it.width })
        if (floating) Popup(onDismissRequest = { panel.targetState = false }, properties = PopupProperties(focusable = true)) {
            val w = with(LocalDensity.current) { width.toDp() }
            Pill(mode, p, panel, ::toggle, { m -> panel.targetState = false; onMode(m) }, Modifier.width(w))
        }
    }
}

@Composable
private fun Pill(mode: TasksMode, p: Float, panel: MutableTransitionState<Boolean>?, onToggle: () -> Unit, onPick: (TasksMode) -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val q = p.coerceIn(0f, 1f)
    val inner = lerp(Inner, 0.dp, q)
    val bottom = lerp(Big, 0.dp, q)
    fun seg(ts: Dp, te: Dp, be: Dp, bs: Dp) = RoundedCornerShape(topStart = ts, topEnd = te, bottomEnd = be, bottomStart = bs)
    Column(modifier) {
        Row(Modifier.height(44.dp)) {
            Row(
                Modifier.fillMaxHeight().clip(seg(Big, inner, inner, bottom)).background(c.secondaryContainer)
                    .clickable(onClickLabel = "Change view", onClick = onToggle).padding(start = 14.dp, end = 12.dp)
                    .then(if (panel != null) Modifier.weight(1f) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(icon(mode)), null, Modifier.size(18.dp), tint = c.onSecondaryContainer)
                Spacer(Modifier.width(8.dp))
                Text(mode.name, style = MaterialTheme.typography.labelLarge, color = c.onSecondaryContainer, maxLines = 1)
            }
            Spacer(Modifier.width(lerp(Gap, 0.dp, q)))
            Box(
                Modifier.width(44.dp).fillMaxHeight().clip(seg(inner, Big, bottom, inner)).background(c.secondaryContainer)
                    .clickable(onClickLabel = "Change view", role = Role.Button, onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_expand_more), "Change view", Modifier.size(20.dp).rotate(180f * p), tint = c.onSecondaryContainer)
            }
        }
        if (panel != null) AnimatedVisibility(
            panel,
            enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec(), expandFrom = Alignment.Top) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec(), shrinkTowards = Alignment.Top) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = Big, bottomEnd = Big)).background(c.secondaryContainer).padding(4.dp)) {
                TasksMode.entries.filter { it != mode }.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().height(44.dp).clip(CircleShape)
                            .clickable(role = Role.RadioButton) { onPick(m) }.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(icon(m)), null, Modifier.size(18.dp), tint = c.onSecondaryContainer)
                        Spacer(Modifier.width(8.dp))
                        Text(m.name, style = MaterialTheme.typography.labelLarge, color = c.onSecondaryContainer, maxLines = 1)
                    }
                }
            }
        }
    }
}

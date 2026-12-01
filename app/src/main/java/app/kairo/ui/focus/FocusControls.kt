@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusController
import app.kairo.focus.FocusState
import app.kairo.focus.Phase
import app.kairo.ui.onboarding.tourTarget
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/**
 * Timer controls (owner, 2026-12-01): Stop · Start/Pause · Skip, and +5 min under them.
 * Skip in focus keeps the minutes so far (from 5 min) and starts the break; in a break it starts
 * the next focus session straight away. Stop after 5+ minutes asks: save them or discard.
 */
@Composable
internal fun FocusControls(s: FocusState, focus: FocusController) {
    val haptic = LocalHapticFeedback.current
    var asking by rememberSaveable { mutableStateOf(false) }
    val active = s.phase != Phase.Idle
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.tourTarget("focus.controls", 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalIconButton(
                onClick = { if (s.canSave()) asking = true else focus.stopByUser() }, enabled = active,
                shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(64.dp),
            ) { Icon(painterResource(R.drawable.ic_stop_filled), "Stop", Modifier.size(32.dp)) }
            Button(
                onClick = { focus.toggle() }, shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(horizontal = 28.dp), modifier = Modifier.height(80.dp),
            ) {
                val pop = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                AnimatedContent(s.running, transitionSpec = { (scaleIn(pop) + fadeIn()) togetherWith (scaleOut() + fadeOut()) }, label = "play") { running ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(if (running) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled), null, Modifier.size(32.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(if (running) "Pause" else if (s.phase == Phase.Idle) "Start" else "Resume", style = MaterialTheme.typography.titleLargeEmphasized)
                    }
                }
            }
            FilledTonalIconButton(
                onClick = { focus.skip() }, enabled = active,
                shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(64.dp),
            ) { Icon(painterResource(R.drawable.ic_skip_next), if (s.phase == Phase.Break) "Skip break" else "Skip to break", Modifier.size(32.dp)) }
        }
        FilledTonalButton(onClick = { focus.addFive() }, enabled = active, shapes = ButtonDefaults.shapes()) { Text("+5 min") }
    }
    if (asking) StopSheet(
        minutes = (s.focusedMs() / 60_000).toInt(),
        onSave = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); focus.stopAndSave() },
        onDiscard = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); focus.stopByUser() },
        onDismiss = { asking = false },
    )
}

/** Stop with time on the clock (rule 12: a drawer, not a dialog). */
@Composable
private fun StopSheet(minutes: Int, onSave: () -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    fun then(f: () -> Unit) = scope.launch { sheet.hide() }.invokeOnCompletion { f(); onDismiss() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = KairoTheme.colors.bg) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Stop focusing?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp))
            Text("You've focused $minutes min.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { then(onDiscard) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Discard") }
                Button(onClick = { then(onSave) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.4f).height(56.dp)) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)); Text("  Save $minutes min")
                }
            }
        }
    }
}

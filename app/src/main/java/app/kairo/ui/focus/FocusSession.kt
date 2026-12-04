@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.focus.FocusMode
import app.kairo.focus.FocusSessionEntity
import app.kairo.focus.OUT_DONE
import app.kairo.focus.OUT_STOPPED
import app.kairo.ui.common.LocalAppSnackbar
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import kotlinx.coroutines.launch

/** One past session (canvas "focus session"): focused / paused / planned, the timeline, Delete or Focus again. */
@Composable
fun SessionSheet(app: KairoApplication, x: FocusSessionEntity, item: FocusItem, today: LocalDate, onDismiss: () -> Unit, onAgain: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val snackbar = LocalAppSnackbar.current
    val haptic = LocalHapticFeedback.current
    val end = x.startedAt + x.minutes * 60_000L + x.pausedMs
    fun close(then: () -> Unit) { scope.launch { sheet.hide() }.invokeOnCompletion { then(); onDismiss() } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = KairoTheme.colors.bg) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.padding(start = 8.dp)) {
                Text(item.title, style = MaterialTheme.typography.headlineSmall, color = c.onSurface)
                Text(dayTitle(x.day(), today) + " · " + at(x.startedAt) + " – " + at(end), style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(R.drawable.ic_timer, c.primary, minShort(x.minutes), "Focused", Modifier.weight(1f))
                Tile(R.drawable.ic_pause_circle, c.onSurfaceVariant, minShort((x.pausedMs / 60_000).toInt()), "Paused", Modifier.weight(1f))
                Tile(R.drawable.ic_flag, c.onSurfaceVariant, if (x.plan > 0) minShort(x.plan) else "–", "Planned", Modifier.weight(1f))
            }
            Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Step(R.drawable.ic_play_circle, c.primary, "Started", at(x.startedAt))
                x.pauseList.forEach { (a, len) ->
                    Step(R.drawable.ic_pause_circle, c.onSurfaceVariant, "Paused " + minText((len / 60_000).toInt().coerceAtLeast(1)), at(a))
                    Step(R.drawable.ic_play_circle, c.primary, "Back to it", at(a + len))
                }
                when (x.outcome) {
                    OUT_DONE -> Step(R.drawable.ic_celebration, c.primary, "Finished", at(end))
                    OUT_STOPPED -> Step(R.drawable.ic_stop_circle, c.onSurfaceVariant, "Stopped early", at(end))
                    else -> Step(R.drawable.ic_flag, c.error, "Gave up", at(end))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm) // rule 9: delete
                    close {
                        app.appScope.launch {
                            app.database.focus().delete(x.id)
                            if (snackbar.showSnackbar("Session deleted", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) app.database.focus().insert(x)
                        }
                    }
                }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Delete", color = c.error) }
                FilledTonalButton(onClick = {
                    close {
                        val f = app.focus
                        when {
                            x.taskId != null -> f.setTask(x.taskId)
                            x.habitId != null -> f.setHabit(x.habitId)
                            x.eventId != null -> f.setEvent(x.eventId, x.title)
                            else -> f.setTask(null)
                        }
                        if (x.plan > 0 && f.state.value.mode != FocusMode.Pomodoro) { f.setMode(FocusMode.Timer); f.setTimer(x.plan.coerceIn(5, 600)) }
                        onAgain()
                    }
                }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.4f).height(56.dp)) {
                    Icon(painterResource(R.drawable.ic_replay), null, Modifier.size(20.dp)); Text("  Focus again")
                }
            }
        }
    }
}

@Composable
private fun Step(icon: Int, tint: Color, label: String, time: String) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.onSurface, modifier = Modifier.weight(1f).padding(start = 16.dp))
        Text(time, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant)
    }
}


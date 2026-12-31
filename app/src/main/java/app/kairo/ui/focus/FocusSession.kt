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
import app.kairo.ui.common.KairoSheet
import app.kairo.ui.common.LocalAppSnackbar
import app.kairo.ui.theme.CherryType
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Past session detail sheet restyled in Cherry (20dp tinted stat tiles + surfaceBright timeline card). */
@Composable
fun SessionSheet(
    app: KairoApplication,
    x: FocusSessionEntity,
    item: FocusItem,
    today: LocalDate,
    onDismiss: () -> Unit,
    onAgain: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val snackbar = LocalAppSnackbar.current
    val haptic = LocalHapticFeedback.current
    val end = x.startedAt + x.minutes * 60_000L + x.pausedMs
    fun close(then: () -> Unit) {
        scope.launch { sheet.hide() }.invokeOnCompletion { then(); onDismiss() }
    }
    KairoSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        shape = FocusCherry.sheetShape,
        containerColor = c.surfaceContainer,
    ) {
        Column(
            Modifier.padding(horizontal = FocusCherry.ScreenPad).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(start = 6.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = CherryType.displayTitleFont),
                    color = c.onSurface,
                )
                Text(
                    dayTitle(x.day(), today) + " · " + at(x.startedAt) + " – " + at(end),
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(
                    icon = R.drawable.ic_timer,
                    tint = c.onPrimaryContainer,
                    value = minShort(x.minutes),
                    label = "Focused",
                    modifier = Modifier.weight(1f),
                    containerColor = c.primaryContainer,
                    contentColor = c.onPrimaryContainer,
                )
                Tile(
                    icon = R.drawable.ic_pause_circle,
                    tint = c.onTertiaryContainer,
                    value = minShort((x.pausedMs / 60_000).toInt()),
                    label = "Paused",
                    modifier = Modifier.weight(1f),
                    containerColor = c.tertiaryContainer,
                    contentColor = c.onTertiaryContainer,
                )
                Tile(
                    icon = R.drawable.ic_flag,
                    tint = c.onSurfaceVariant,
                    value = if (x.plan > 0) minShort(x.plan) else "–",
                    label = "Planned",
                    modifier = Modifier.weight(1f),
                )
            }
            FocusCardItem(0, 1) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Step(R.drawable.ic_play_circle, c.primary, "Started", at(x.startedAt))
                    x.pauseList.forEach { (a, len) ->
                        Step(R.drawable.ic_pause_circle, c.onSurfaceVariant, "Paused " + minText((len / 60_000).toInt().coerceAtLeast(1)), at(a))
                        Step(R.drawable.ic_play_circle, c.primary, "Back to it", at(a + len))
                    }
                    when (x.outcome) {
                        OUT_DONE -> Step(R.drawable.ic_celebration, c.primary, "Finished", at(end))
                        OUT_STOPPED -> Step(R.drawable.ic_stop_circle, c.tertiary, "Stopped early", at(end))
                        else -> Step(R.drawable.ic_flag, c.error, "Gave up", at(end))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        close {
                            app.appScope.launch {
                                app.database.focus().delete(x.id)
                                if (snackbar.showSnackbar("Session deleted", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                                    app.database.focus().insert(x)
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = c.errorContainer,
                        contentColor = c.onErrorContainer,
                    ),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).height(56.dp),
                ) { Text("Delete") }
                FilledTonalButton(
                    onClick = {
                        close {
                            val f = app.focus
                            when {
                                x.taskId != null -> f.setTask(x.taskId)
                                x.habitId != null -> f.setHabit(x.habitId)
                                x.eventId != null -> f.setEvent(x.eventId, x.title)
                                else -> f.setTask(null)
                            }
                            if (x.plan > 0 && f.state.value.mode != FocusMode.Pomodoro) {
                                f.setMode(FocusMode.Timer)
                                f.setTimer(x.plan.coerceIn(5, 600))
                            }
                            onAgain()
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = c.primaryContainer,
                        contentColor = c.onPrimaryContainer,
                    ),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1.4f).height(56.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_replay), null, Modifier.size(20.dp))
                    Text("  Focus again")
                }
            }
        }
    }
}

@Composable
private fun Step(icon: Int, tint: Color, label: String, time: String) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.onSurface, modifier = Modifier.weight(1f).padding(start = 14.dp))
        Text(time, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant)
    }
}

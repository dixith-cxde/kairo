@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusDnd
import app.kairo.focus.FocusPrefs
import app.kairo.ui.calendar.GroupItem
import app.kairo.ui.calendar.SwitchLine
import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.common.ExpressiveTimePicker
import app.kairo.ui.common.FitText
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/** A Focus drawer: title, optional summary, scrolling body, and a footer (rule 12: drawers, not dialogs). */
@Composable
private fun FocusSheet(
    title: String, summary: String?, onDismiss: () -> Unit,
    footer: @Composable RowScope.(close: (() -> Unit) -> Unit) -> Unit,
    /** Swiped away or tapped outside (default: just close). */
    onCancel: () -> Unit = onDismiss,
    body: @Composable ColumnScope.() -> Unit = {},
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    fun close(then: () -> Unit) { scope.launch { sheet.hide() }.invokeOnCompletion { then(); onDismiss() } }
    ModalBottomSheet(onDismissRequest = onCancel, sheetState = sheet, containerColor = KairoTheme.colors.bg) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = c.onSurface, modifier = Modifier.padding(start = 8.dp))
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
            Spacer(Modifier.height(16.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = body)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { footer(::close) }
        }
    }
}

/** Stop focusing? (canvas "focus stop"): Give up · Keep going · Save. Save keeps the minutes from 5 min up (owner). */
@Composable
fun StopSheet(summary: String, canSave: Boolean, onSave: () -> Unit, onGiveUp: () -> Unit, onKeepGoing: () -> Unit, onDismiss: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    FocusSheet("Stop focusing?", summary, onDismiss, onCancel = { onKeepGoing(); onDismiss() }, footer = { close ->
        TextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); close(onGiveUp) }, shapes = ButtonDefaults.shapes(),
            modifier = Modifier.height(56.dp)) { Text("Give up", color = c.error) }
        FilledTonalButton(onClick = { close(onKeepGoing) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { FitText("Keep going") }
        Button(onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); close(onSave) }, enabled = canSave, shapes = ButtonDefaults.shapes(),
            modifier = Modifier.weight(1f).height(56.dp)) { Text("Save") }
    })
}

/** Custom Pomodoro (canvas "focus custom"): focus and break sliders, 1–8 sessions. */
@Composable
fun CustomSheet(focus: Int, brk: Int, sessions: Int, onChange: (Int, Int, Int) -> Unit, onDismiss: () -> Unit) {
    var f by remember { mutableIntStateOf(focus) }
    var b by remember { mutableIntStateOf(brk) }
    var n by remember { mutableIntStateOf(sessions) }
    fun push() = onChange(f, b, n)
    val total = f * n + b * (n - 1)
    FocusSheet("Timer", "$n × ${minText(f)} · $b min breaks · ${minText(total)}", onDismiss,
        footer = { close -> Button(onClick = { close {} }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Done") } }) {
        GroupItem(0, 4) {
            Label("Presets")
            ExpressiveGroup(PRESETS, { it == Triple(f, b, n) }, { (pf, pb, pn) -> f = pf; b = pb; n = pn; push() }) { p, _ -> FitText("${p.first} · ${p.second}") }
        }
        GroupItem(1, 4) { Label("Focus · ${minText(f)}"); StopSlider(FOCUS_STOPS, f, { f = it; push() }) }
        GroupItem(2, 4) { Label("Break · $b min"); StopSlider(BREAK_STOPS, b, { b = it; push() }) }
        GroupItem(3, 4) {
            Label("Sessions")
            ExpressiveGroup((1..8).toList(), { it == n }, { n = it; push() }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { v, _ -> Text("$v") }
        }
    }
}

/** Focus settings (canvas "focus settings"): daily goal, clock, when time is up, three switches. */
@Composable
fun FocusSettingsSheet(p: FocusPrefs, onChange: (FocusPrefs) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    FocusSheet("Focus settings", null, onDismiss,
        footer = { close -> Button(onClick = { close {} }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Done") } }) {
        GroupItem(0, 6) {
            Label("Daily goal")
            ExpressiveGroup(listOf(60, 120, 180, 240), { it == p.goalMin }, { onChange(p.copy(goalMin = it)) }) { v, _ -> Text("${v / 60} h") }
        }
        GroupItem(1, 6) {
            Label("Clock")
            ExpressiveGroup(ClockView.entries, { it.name == p.view }, { onChange(p.copy(view = it.name)) }) { v, _ ->
                Icon(painterResource(v.icon), null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); FitText(v.label)
            }
        }
        GroupItem(2, 6) {
            Label("When time is up")
            ExpressiveGroup(listOf("Chime", "Vibrate", "Silent"), { it == p.sound }, { onChange(p.copy(sound = it)) }) { v, _ -> FitText(v) }
        }
        GroupItem(3, 6) { SwitchLine("Start breaks by themselves", p.autoBreak, R.drawable.ic_local_cafe) { onChange(p.copy(autoBreak = it)) } }
        GroupItem(4, 6) {
            SwitchLine("Do not disturb while focusing", p.dnd, R.drawable.ic_do_not_disturb_on) {
                // Android asks the user to allow Kairo once, in its own settings page.
                if (it && !FocusDnd.granted(ctx)) runCatching { ctx.startActivity(FocusDnd.settingsIntent()) }
                onChange(p.copy(dnd = it))
            }
        }
        GroupItem(5, 6) { SwitchLine("Keep the screen on", p.keepScreen, R.drawable.ic_wb_sunny) { onChange(p.copy(keepScreen = it)) } }
    }
}

/** From / To time (the app's dial picker in a drawer). */
@Composable
fun TimeSheet(title: String, min: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var h by remember { mutableIntStateOf(min / 60) }
    var m by remember { mutableIntStateOf(min % 60) }
    FocusSheet(title, null, onDismiss, footer = { close ->
        FilledTonalButton(onClick = { close {} }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Cancel") }
        Button(onClick = { close { onPick(h * 60 + m) } }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.4f).height(56.dp)) { Text("Set") }
    }) {
        ExpressiveTimePicker(h, m, { hh, mm -> h = hh; m = mm }, Modifier.fillMaxWidth(), is24 = android.text.format.DateFormat.is24HourFormat(ctx))
    }
}

@Composable
private fun Label(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 8.dp))

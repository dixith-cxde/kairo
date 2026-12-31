@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusDnd
import app.kairo.focus.FocusPrefs
import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.common.ExpressiveTimePicker
import app.kairo.ui.common.FitText
import app.kairo.ui.common.KairoSheet
import app.kairo.ui.theme.CherryType
import kotlinx.coroutines.launch

/**
 * Cherry bottom sheet matching Tomato's 28dp rounded sheet on `surfaceContainer`
 * so `surfaceBright` segmented cards inside pop cleanly.
 */
@Composable
private fun FocusSheet(
    title: String,
    summary: String?,
    onDismiss: () -> Unit,
    footer: @Composable RowScope.(close: (() -> Unit) -> Unit) -> Unit = {},
    showFooter: Boolean = true,
    onCancel: () -> Unit = onDismiss,
    body: @Composable ColumnScope.() -> Unit = {},
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    fun close(then: () -> Unit) {
        scope.launch { sheet.hide() }.invokeOnCompletion { then(); onDismiss() }
    }
    KairoSheet(
        onDismissRequest = onCancel,
        sheetState = sheet,
        shape = FocusCherry.sheetShape,
        containerColor = c.surfaceContainer,
    ) {
        Column(Modifier.padding(horizontal = FocusCherry.ScreenPad).padding(bottom = 16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = CherryType.displayTitleFont),
                color = c.onSurface,
                modifier = Modifier.padding(start = 6.dp),
            )
            if (summary != null) {
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = body)
            if (showFooter) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) { footer(::close) }
            }
        }
    }
}

/** Stop focusing? Restyled with Tomato's stacked 24dp/8dp segmented confirmation buttons. */
@Composable
fun StopSheet(
    summary: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onGiveUp: () -> Unit,
    onKeepGoing: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close(then: () -> Unit) {
        scope.launch { sheet.hide() }.invokeOnCompletion { then(); onDismiss() }
    }
    KairoSheet(
        onDismissRequest = { onKeepGoing(); onDismiss() },
        sheetState = sheet,
        shape = FocusCherry.sheetShape,
        containerColor = c.surfaceContainer,
    ) {
        Column(
            Modifier.padding(horizontal = FocusCherry.ScreenPad).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(FocusCherry.SegmentGap + 2.dp),
        ) {
            Text(
                "Stop focusing?",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = CherryType.displayTitleFont),
                color = c.onSurface,
                modifier = Modifier.padding(start = 6.dp),
            )
            Text(
                summary,
                style = MaterialTheme.typography.bodyLarge,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 12.dp),
            )
            Button(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); close(onSave) },
                enabled = canSave,
                shape = FocusCherry.segmentShape(0, 3, FocusCherry.ActionOuter, FocusCherry.ActionInner),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Save", style = MaterialTheme.typography.titleMedium) }
            FilledTonalButton(
                onClick = { close(onKeepGoing) },
                shape = FocusCherry.segmentShape(1, 3, FocusCherry.ActionOuter, FocusCherry.ActionInner),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { FitText("Keep going") }
            FilledTonalButton(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); close(onGiveUp) },
                shape = FocusCherry.segmentShape(2, 3, FocusCherry.ActionOuter, FocusCherry.ActionInner),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = c.errorContainer,
                    contentColor = c.onErrorContainer,
                ),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Give up", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** Custom Pomodoro styled after Tomato's 3-up pill-grouped minute boxes + segmented sliders. */
@Composable
fun CustomSheet(
    focus: Int,
    brk: Int,
    sessions: Int,
    onChange: (Int, Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var f by remember { mutableIntStateOf(focus) }
    var b by remember { mutableIntStateOf(brk) }
    var n by remember { mutableIntStateOf(sessions) }
    fun push() = onChange(f, b, n)
    val total = f * n + b * (n - 1)
    FocusSheet(
        title = "Timer",
        summary = "Total session: ${minText(total)}",
        onDismiss = onDismiss,
        footer = { close ->
            Button(
                onClick = { close {} },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(56.dp),
            ) { Text("Done") }
        },
    ) {
        // Tomato-inspired 3-up readout boxes (16dp outer / 4dp inner / 2dp gap).
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(FocusCherry.SegmentGap),
        ) {
            DurationReadout("Focus", "%02d".format(f), 0, 3, Modifier.weight(1f))
            DurationReadout("Break", "%02d".format(b), 1, 3, Modifier.weight(1f))
            DurationReadout("Sessions", "$n", 2, 3, Modifier.weight(1f))
        }
        FocusCardItem(0, 4) {
            Label("Presets")
            ExpressiveGroup(
                PRESETS,
                { it == Triple(f, b, n) },
                { (pf, pb, pn) -> f = pf; b = pb; n = pn; push() },
            ) { p, _ -> FitText("${p.first} · ${p.second}") }
        }
        FocusCardItem(1, 4) {
            Label("Focus · ${minText(f)}")
            StopSlider(FOCUS_STOPS, f, { f = it; push() })
        }
        FocusCardItem(2, 4) {
            Label("Break · $b min")
            StopSlider(BREAK_STOPS, b, { b = it; push() })
        }
        FocusCardItem(3, 4) {
            Label("Sessions")
            ExpressiveGroup(
                (1..8).toList(),
                { it == n },
                { n = it; push() },
                contentPadding = PaddingValues(0.dp),
            ) { v, _ -> Text("$v") }
        }
    }
}

@Composable
private fun DurationReadout(
    label: String,
    value: String,
    index: Int,
    count: Int,
    modifier: Modifier,
) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(
        topStart = if (index == 0) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
        bottomStart = if (index == 0) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
        topEnd = if (index == count - 1) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
        bottomEnd = if (index == count - 1) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
    )
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = c.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Surface(shape = shape, color = c.surfaceBright, modifier = Modifier.fillMaxWidth()) {
            Text(
                value,
                style = CherryType.minuteInput,
                color = c.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
    }
}

/** Focus settings restyled with Tomato's surfaceBright segmented cards & expressive switches. */
@Composable
fun FocusSettingsSheet(p: FocusPrefs, onChange: (FocusPrefs) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    FocusSheet(
        title = "Focus settings",
        summary = null,
        onDismiss = onDismiss,
        footer = { close ->
            Button(
                onClick = { close {} },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(56.dp),
            ) { Text("Done") }
        },
    ) {
        FocusCardItem(0, 3) {
            Label("Daily goal")
            ExpressiveGroup(
                listOf(60, 120, 180, 240),
                { it == p.goalMin },
                { onChange(p.copy(goalMin = it)) },
            ) { v, _ -> Text("${v / 60} h") }
        }
        FocusCardItem(1, 3) {
            Label("Clock")
            ExpressiveGroup(
                ClockView.entries,
                { it.name == p.view },
                { onChange(p.copy(view = it.name)) },
            ) { v, _ ->
                Icon(painterResource(v.icon), null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                FitText(v.label)
            }
        }
        FocusCardItem(2, 3) {
            Label("When time is up")
            ExpressiveGroup(
                listOf("Chime", "Vibrate", "Silent"),
                { it == p.sound },
                { onChange(p.copy(sound = it)) },
            ) { v, _ -> FitText(v) }
        }
        Spacer(Modifier.height(12.dp))
        FocusCardItem(0, 3) {
            CherrySwitchRow(
                title = "Start breaks by themselves",
                subtitle = "Begin break automatically when focus ends",
                checked = p.autoBreak,
                icon = R.drawable.ic_local_cafe,
                onChange = { onChange(p.copy(autoBreak = it)) },
            )
        }
        FocusCardItem(1, 3) {
            CherrySwitchRow(
                title = "Do not disturb while focusing",
                subtitle = "Silence notifications during a Focus timer",
                checked = p.dnd,
                icon = R.drawable.ic_do_not_disturb_on,
                onChange = {
                    if (it && !FocusDnd.granted(ctx)) runCatching { ctx.startActivity(FocusDnd.settingsIntent()) }
                    onChange(p.copy(dnd = it))
                },
            )
        }
        FocusCardItem(2, 3) {
            CherrySwitchRow(
                title = "Keep the screen on",
                subtitle = "Stay awake on the full-screen running timer",
                checked = p.keepScreen,
                icon = R.drawable.ic_wb_sunny,
                onChange = { onChange(p.copy(keepScreen = it)) },
            )
        }
    }
}

@Composable
private fun CherrySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    icon: Int,
    onChange: (Boolean) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.padding(end = 16.dp).size(22.dp), tint = c.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            thumbContent = {
                Icon(
                    painterResource(if (checked) R.drawable.ic_check else R.drawable.ic_close),
                    null,
                    Modifier.size(SwitchDefaults.IconSize),
                )
            },
            colors = SwitchDefaults.colors(
                checkedIconColor = c.primary,
            ),
        )
    }
}

/** From / To time (the app's dial picker inside a Cherry bottom sheet). */
@Composable
fun TimeSheet(title: String, min: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var h by remember { mutableIntStateOf(min / 60) }
    var m by remember { mutableIntStateOf(min % 60) }
    FocusSheet(
        title = title,
        summary = null,
        onDismiss = onDismiss,
        footer = { close ->
            FilledTonalButton(
                onClick = { close {} },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(56.dp),
            ) { Text("Cancel") }
            Button(
                onClick = { close { onPick(h * 60 + m) } },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1.4f).height(56.dp),
            ) { Text("Set") }
        },
    ) {
        ExpressiveTimePicker(
            h,
            m,
            { hh, mm -> h = hh; m = mm },
            Modifier.fillMaxWidth(),
            is24 = android.text.format.DateFormat.is24HourFormat(ctx),
        )
    }
}

@Composable
private fun Label(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.padding(bottom = 8.dp),
)

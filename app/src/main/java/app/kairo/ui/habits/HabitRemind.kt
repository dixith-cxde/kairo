@file:OptIn(ExperimentalLayoutApi::class)

package app.kairo.ui.habits

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kairo.ui.calendar.SwitchLine
import app.kairo.ui.common.ExpressiveTimePicker
import app.kairo.ui.focus.StopSlider
import java.time.LocalTime

/** Repeat picks: once, every 2 h, every 3 h, or Custom (owner, 2026-12-01). Minutes; 0 = once. */
private val EveryQuick = listOf(0, 120, 180)
/** Custom: any gap from 30 min to 24 h, in 30-minute steps, on a slider (owner, 2026-12-11). */
private val EveryStops = (30..24 * 60 step 30).toList()
private val UntilTimes = listOf(LocalTime.of(18, 0), LocalTime.of(20, 0), LocalTime.of(21, 0), LocalTime.of(22, 0), LocalTime.of(23, 0))

/**
 * Remind me: on/off, the first time (quick picks or the Cookie dial), then how often through the
 * day and until when. "Every 2 h from 9 AM until 9 PM" = 9, 11, 1, 3, 5, 7, 9.
 */
@Composable
internal fun RemindBody(d: HabitDraft, askNotifications: () -> Unit, onChange: (HabitDraft) -> Unit) {
    val c = MaterialTheme.colorScheme
    var other by rememberSaveable { mutableStateOf(d.time !in QuickTimes) }
    var custom by rememberSaveable { mutableStateOf(d.every !in EveryQuick) }
    Box(Modifier.padding(horizontal = 8.dp)) {
        SwitchLine("Remind me", d.remind) { on -> if (on) askNotifications(); onChange(d.copy(remind = on)) }
    }
    val summary = if (!d.remind) "Off" else clock(d.time) + if (d.every > 0) " · every " + minText(d.every) + " until " + timeLabel(d.until) else ""
    Text(summary, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
    if (!d.remind) return
    Column {
        Box(Modifier.padding(top = 8.dp)) {
            Connected(QuickTimes + listOf(null), { t -> if (t == null) other else !other && t == d.time }, { t -> t?.let(::timeLabel) ?: "Other" }, height = 40) { t ->
                if (t == null) other = true else { other = false; onChange(d.copy(time = t)) }
            }
        }
        // The dial needs its full height; while typing, the time shows as one line (see above).
        if (other && !WindowInsets.isImeVisible) ExpressiveTimePicker(d.time.hour, d.time.minute, { h, m -> onChange(d.copy(time = LocalTime.of(h, m))) },
            Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp))

        Label("Repeat")
        Connected(EveryQuick + listOf(-1), { e -> if (e == -1) custom else !custom && e == d.every },
            { e -> when (e) { -1 -> "Custom"; 0 -> "Once"; else -> minText(e) } }, height = 40) { e ->
            if (e == -1) { custom = true; if (d.every in EveryQuick) onChange(d.copy(every = 60)) } else { custom = false; onChange(d.copy(every = e)) }
        }
        if (custom) Column(Modifier.padding(top = 12.dp)) {
            Text("Every " + minText(d.every), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = c.onSurface, modifier = Modifier.padding(start = 8.dp))
            StopSlider(EveryStops, d.every, { if (it != d.every) onChange(d.copy(every = it)) }, Modifier.padding(horizontal = 8.dp))
        }
        if (d.every > 0) {
            Label("Until")
            Chips(UntilTimes, { it == d.until }, ::timeLabel) { onChange(d.copy(until = it)) }
        }
    }
}

@Composable
private fun Label(text: String) = Text(
    text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp),
)

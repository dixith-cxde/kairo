package app.kairo.ui.quickadd

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import app.kairo.data.model.Priority
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun prioColor(p: Priority) = when (p) {
    Priority.High -> KairoTheme.colors.prioHigh
    Priority.Medium -> KairoTheme.colors.prioMed
    Priority.Low -> KairoTheme.colors.prioLow
    Priority.None -> MaterialTheme.colorScheme.onSurfaceVariant
}

private val DayFmt = DateTimeFormatter.ofPattern("EEE, d MMM")
private val TimeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

internal fun describe(due: LocalDate?, time: java.time.LocalTime?): String {
    if (due == null) return "Add date"
    val today = LocalDate.now()
    val day = when (due) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> due.format(DayFmt)
    }
    return if (time != null) "$day, ${time.format(TimeFmt)}" else day
}

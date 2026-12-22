@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.detail

import app.kairo.ui.common.pressBounce
import app.kairo.ui.shapes.Segmented

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.R
import app.kairo.data.model.Priority
import app.kairo.data.model.Task
import app.kairo.data.model.TaskList
import app.kairo.reminders.rememberAskNotifications
import app.kairo.ui.shapes.polygon
import app.kairo.ui.common.ListPickerMenu
import app.kairo.ui.common.DateChoice
import app.kairo.ui.common.DateSheet
import app.kairo.ui.common.LocalKairoApp
import app.kairo.ui.theme.KairoTheme
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Rows and labels for the task page (split out to keep files under 300 lines).

/** Detail row: icon in a Cookie4 shape (docs/04-screens.md), label, value. */
@Composable
internal fun DetailRow(
    index: Int, count: Int, icon: Int, label: String, value: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    SegmentedListItem(modifier = Modifier.pressBounce(), 
        onClick = onClick,
        shapes = Segmented.shapes(index, count),
        colors = ListItemDefaults.segmentedColors(containerColor = KairoTheme.colors.item),
        leadingContent = {
            Box(
                Modifier.size(40.dp).background(c.secondaryContainer, MaterialShapes.Cookie4Sided.toShape()),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(icon), null, tint = c.onSecondaryContainer, modifier = Modifier.size(20.dp)) }
        },
        supportingContent = { Text(value) },
        trailingContent = trailing,
    ) { Text(label, style = MaterialTheme.typography.bodyLarge) }
}

@Composable internal fun Gap() = Spacer(Modifier.height(ListItemDefaults.SegmentedGap))

internal val DateFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM")
internal val TimeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

/** "Due in 1 h 20 min" / "Due today" / "Overdue · 2 days" pill. */
internal fun dueLabel(t: Task): String? {
    if (t.done || t.due == null) return null
    val today = LocalDate.now()
    if (t.time != null) {
        val mins = Duration.between(LocalDateTime.now(), LocalDateTime.of(t.due, t.time)).toMinutes()
        if (mins in 0..(24 * 60)) return "Due in " + (if (mins >= 60) "${mins / 60} h ${mins % 60} min" else "$mins min")
        if (mins < 0 && t.due == today) return "Overdue"
    }
    return when {
        t.due == today -> "Due today"
        t.due.isBefore(today) -> "Overdue · ${Duration.between(t.due.atStartOfDay(), today.atStartOfDay()).toDays()} d"
        t.due == today.plusDays(1) -> "Due tomorrow"
        else -> null
    }
}

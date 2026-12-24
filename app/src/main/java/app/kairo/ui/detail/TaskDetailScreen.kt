@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.kairo.ui.detail

import app.kairo.ui.common.PillChip
import app.kairo.ui.common.PillMenu
import app.kairo.ui.common.SubtaskEditor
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
import app.kairo.ui.common.imeSpace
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

@Composable
fun TaskDetailScreen(vm: TaskDetailViewModel, lists: List<TaskList>, onBack: () -> Unit) {
    val task by vm.task.collectAsStateWithLifecycle()
    val t = task ?: return
    val list = lists.firstOrNull { it.id == t.listId } ?: TaskList.None
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val askNotifications = rememberAskNotifications()

    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var pickRepeat by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    var title by remember(t.id) { mutableStateOf(t.title) }
    var notes by remember(t.id) { mutableStateOf(t.notes) }
    // Save text edits as you type (Room writes are cheap); skip no-op writes.
    LaunchedEffect(title) { if (title.isNotBlank() && title != t.title) vm.edit { it.copy(title = title.trim()) } }
    LaunchedEffect(notes) { if (notes != t.notes) vm.edit { it.copy(notes = notes) } }
    var subs by remember(t.id) { mutableStateOf(t.subtasks) }
    LaunchedEffect(subs) { if (subs.filter { it.text.isNotBlank() } != t.subtasks) vm.setSubtasks(subs.filter { s -> s.text.isNotBlank() }) }

    Scaffold(
        containerColor = k.bg,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = k.bg),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            Column(
                Modifier
                    .fillMaxSize()
                    // The keyboard pushes the page up, so the field you type in (notes…) stays in view.
                    .imeSpace()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                // List chip (with the list's shape) — tap to move the task.
                Box {
                    PillChip(
                        selected = false, opens = true,
                        onClick = { listMenu = true },
                        label = { Text(list.name) },
                        leadingIcon = { Box(Modifier.size(14.dp).background(k.accent(list.color), list.shape.polygon.toShape())) },
                    )
                    ListPickerMenu(listMenu, lists, t.listId, onDismiss = { listMenu = false }) { l -> vm.edit { it.copy(listId = l.id.takeIf { id -> id > 0 }) } }
                }

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Checkbox(checked = t.done, onCheckedChange = {
                        haptic.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff) // check / uncheck
                        vm.toggleDone()
                    })
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        textStyle = MaterialTheme.typography.headlineSmallEmphasized.copy(
                            color = if (t.done) c.onSurfaceVariant else c.onSurface,
                            textDecoration = if (t.done) TextDecoration.LineThrough else null,
                        ),
                        cursorBrush = SolidColor(c.primary),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.weight(1f),
                    )
                }

                dueLabel(t)?.let { label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = c.onTertiaryContainer,
                        modifier = Modifier
                            .padding(start = 12.dp, top = 8.dp)
                            .background(c.tertiaryContainer, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                Spacer(Modifier.height(20.dp))
                val rows = 5
                DetailRow(0, rows, R.drawable.ic_event, "Date", t.due?.format(DateFmt) ?: "Not set · tap to add") { pickDate = true }
                Gap()
                DetailRow(1, rows, R.drawable.ic_schedule, "Time", t.time?.format(TimeFmt) ?: "No time") { pickTime = true }
                Gap()
                DetailRow(2, rows, R.drawable.ic_repeat, "Repeat", t.repeat?.label() ?: "Doesn't repeat") { pickRepeat = true }
                Gap()
                DetailRow(
                    3, rows, R.drawable.ic_notifications, "Reminder", if (t.reminder) "On" else "Off",
                    trailing = { Switch(checked = t.reminder, onCheckedChange = { on -> if (on) askNotifications(); vm.edit { it.copy(reminder = on) } }) },
                ) { if (!t.reminder) askNotifications(); vm.edit { it.copy(reminder = !it.reminder) } }
                Gap()
                // Priority: a grouped dropdown (owner, 2026-11-30), not tap-to-cycle.
                Box {
                    var prioMenu by remember { mutableStateOf(false) }
                    val closeKeyboard = app.kairo.ui.common.rememberKeyboardCloser()
                    DetailRow(4, rows, if (t.priority == Priority.High) R.drawable.ic_flag_filled else R.drawable.ic_flag,
                        "Priority", if (t.priority == Priority.None) "None" else t.priority.name,
                        trailing = { Icon(painterResource(R.drawable.ic_expand_more), null) }) { closeKeyboard(); prioMenu = true }
                    androidx.compose.material3.DropdownMenuPopup(expanded = prioMenu, onDismissRequest = { prioMenu = false }, modifier = Modifier.align(Alignment.TopEnd)) {
                        androidx.compose.material3.DropdownMenuGroup(shapes = PillMenu.group) {
                            Priority.entries.reversed().forEach { p ->
                                androidx.compose.material3.SelectableDropdownMenuItem(
                                    selected = t.priority == p, onClick = { vm.edit { it.copy(priority = p) }; prioMenu = false },
                                    text = { Text(if (p == Priority.None) "None" else p.name) }, shapes = PillMenu.items,
                                )
                            }
                        }
                    }
                }

                Text(
                    "Subtasks", style = MaterialTheme.typography.titleSmallEmphasized, color = c.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp),
                )
                SubtaskEditor(subs, { subs = it }, Modifier.fillMaxWidth().background(k.item, MaterialTheme.shapes.large).padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), blankRow = false)

                Text(
                    "Notes", style = MaterialTheme.typography.titleSmallEmphasized, color = c.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(k.item, MaterialTheme.shapes.large)
                        .padding(16.dp),
                ) {
                    if (notes.isEmpty()) Text("Add notes", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                    BasicTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
                        cursorBrush = SolidColor(c.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                // Clear the floating toolbar: it rises ~102dp (16dp inset + the FAB, which stands taller than
                // the bar), so 96dp left the last line of notes under it at the end of the scroll.
                Spacer(Modifier.height(120.dp))
            }

            // M3 Expressive floating toolbar + solid Done FAB (canvas TaskDetail board). The app's
            // floating nav steps aside on this page, so the toolbar sits at the bottom; it hides
            // while the keyboard is up so it never covers what you type.
            if (!WindowInsets.isImeVisible) HorizontalFloatingToolbar(
                expanded = true,
                floatingActionButton = {
                    FloatingActionButton(
                        // Completes the task, then closes (owner, 2026-12-24: it only closed the page,
                        // so "Done" never marked anything done). On a done task it just closes.
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.Confirm); if (!t.done) vm.markDone(); onBack() },
                        containerColor = c.primary,
                        contentColor = c.onPrimary,
                    ) { Icon(painterResource(R.drawable.ic_check), if (t.done) "Close" else "Mark done") }
                },
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(toolbarContainerColor = k.navBg),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            ) {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { pickDate = true }) { Icon(painterResource(R.drawable.ic_event), "Date") }
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { if (!t.reminder) askNotifications(); vm.edit { it.copy(reminder = !it.reminder) } }) {
                    Icon(painterResource(R.drawable.ic_notifications), "Reminder")
                }
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Reject) // rule 9: delete
                    vm.delete(onBack)
                }) { Icon(painterResource(R.drawable.ic_delete), "Delete") }
            }
        }
    }

    if (pickRepeat) {
        app.kairo.ui.common.RepeatSheet(t.repeat, t.due, onDismiss = { pickRepeat = false }) { r ->
            // A repeating task needs a date to repeat from: with none, start on the first day the rule hits.
            vm.edit { it.copy(repeat = r, due = it.due ?: r?.next(null)) }
            pickRepeat = false
        }
    }

    if (pickDate || pickTime) {
        // One drawer for date, time and reminder (canvas DatePicker board) — no dialogs.
        val allTasks by LocalKairoApp.current.repository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
        DateSheet(
            initial = DateChoice(t.due, t.time, t.reminder),
            taskDays = allTasks.mapNotNull { it.due }.toSet(),
            onDismiss = { pickDate = false; pickTime = false },
        ) { ch ->
            if (ch.reminder && !t.reminder) askNotifications()
            vm.edit { it.copy(due = ch.date, time = ch.time, reminder = ch.reminder) }
            pickDate = false; pickTime = false
        }
    }
}


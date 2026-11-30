@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.focus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.model.Task
import app.kairo.focus.FocusState
import app.kairo.habits.Goal
import app.kairo.habits.Habit
import app.kairo.ui.common.ConnectedGroup
import app.kairo.ui.common.LocalKairoApp
import app.kairo.ui.common.selectableRowColors

/**
 * "Focus on…": a task or a habit (owner, 2026-11-30). A finished session counts for the habit:
 * a Time habit gets the minutes, a Count habit one step, a Yes habit is marked done.
 */
@Composable
internal fun FocusPickSheet(s: FocusState, tasks: List<Task>, habits: List<Habit>, onDismiss: () -> Unit) {
    val focus = LocalKairoApp.current.focus
    var onHabits by rememberSaveable { mutableStateOf(s.habitId != null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("Focus on…", style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp))
            ConnectedGroup(listOf(false, true), onHabits, { if (it) "Habits" else "Tasks" },
                icon = { if (it) R.drawable.ic_local_fire_department else R.drawable.ic_task_alt }) { onHabits = it }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                if (onHabits) {
                    val rows = listOf<Habit?>(null) + habits
                    rows.forEachIndexed { i, h ->
                        Row(i, rows.size, h?.id == s.habitId && (h != null || s.taskId == null), h?.name ?: "Nothing",
                            h?.let { if (it.goal == Goal.Time) "Adds the minutes to today" else "Counts as done today" }) {
                            focus.setHabit(h?.id); onDismiss()
                        }
                    }
                } else {
                    val rows = listOf<Task?>(null) + tasks.filter { !it.done }.take(30)
                    rows.forEachIndexed { i, t ->
                        Row(i, rows.size, t?.id == s.taskId && (t != null || s.habitId == null), t?.title ?: "Nothing", null) {
                            focus.setTask(t?.id); onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Row(i: Int, n: Int, selected: Boolean, title: String, sub: String?, onClick: () -> Unit) {
    SegmentedListItem(
        selected = selected, onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(i, n),
        colors = selectableRowColors(),
        supportingContent = sub?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        trailingContent = if (selected) { { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(20.dp)) } } else null,
    ) { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (i < n - 1) Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.model.Subtask

/**
 * Subtasks as a checklist or plain bullet points (owner, 2026-12-23). Enter adds the next item,
 * backspace on an empty item removes it, the ✕ removes one. The Checklist / Bullets pair switches
 * the whole list. [items] is the source of truth; every change goes out through [onChange].
 * With [blankRow] off (task details), no items means no rows at all, just "Add item" (owner,
 * 2026-12-24: an empty checkbox row read as a subtask that wasn't there).
 */
@Composable
fun SubtaskEditor(items: List<Subtask>, onChange: (List<Subtask>) -> Unit, modifier: Modifier = Modifier, autoFocus: Boolean = false, blankRow: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val check = items.firstOrNull()?.check ?: true
    // Which row should take the cursor next (after Enter, a delete, or "Add item").
    var focusAt by remember { mutableStateOf(if (autoFocus) maxOf(items.size - 1, 0) else -1) }
    val rows = if (blankRow) items.ifEmpty { listOf(Subtask("", check)) } else items
    val focusers = remember(rows.size) { List(rows.size) { FocusRequester() } }
    LaunchedEffect(focusAt, rows.size) { if (focusAt in focusers.indices) { runCatching { focusers[focusAt].requestFocus() }; focusAt = -1 } }

    fun set(list: List<Subtask>) = onChange(list)
    Column(modifier) {
        rows.forEachIndexed { i, s ->
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                if (check) Checkbox(checked = s.done, onCheckedChange = { on ->
                    haptic.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    set(rows.toMutableList().also { it[i] = s.copy(done = on) })
                })
                else Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Text("•", style = MaterialTheme.typography.titleLarge, color = c.primary) }
                Box(Modifier.weight(1f)) {
                    if (s.text.isEmpty()) Text(if (check) "Subtask" else "Point", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                    BasicTextField(
                        value = s.text,
                        onValueChange = { v -> set(rows.toMutableList().also { it[i] = s.copy(text = v) }) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = if (s.done) c.onSurfaceVariant else c.onSurface,
                            textDecoration = if (s.done) TextDecoration.LineThrough else null,
                        ),
                        cursorBrush = SolidColor(c.primary),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = {
                            if (s.text.isNotBlank()) { set(rows.toMutableList().also { it.add(i + 1, Subtask("", check)) }); focusAt = i + 1 }
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusers[i]).onPreviewKeyEvent { e ->
                            if (e.type == KeyEventType.KeyDown && e.key == Key.Backspace && s.text.isEmpty() && (rows.size > 1 || !blankRow)) {
                                set(rows.toMutableList().also { it.removeAt(i) }); focusAt = maxOf(i - 1, 0); true
                            } else false
                        },
                    )
                }
                if (s.text.isNotEmpty() || rows.size > 1 || !blankRow) IconButton(onClick = {
                    set(rows.toMutableList().also { it.removeAt(i) })
                }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(40.dp)) {
                    Icon(painterResource(R.drawable.ic_close), "Remove", Modifier.size(18.dp), tint = c.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                val add = rows.isEmpty() || rows.last().text.isNotBlank()
                if (add) set(rows + Subtask("", check))
                focusAt = if (add) rows.size else rows.size - 1
            }, shapes = ButtonDefaults.shapes()) {
                Icon(painterResource(R.drawable.ic_add), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Add item")
            }
            Spacer(Modifier.weight(1f))
            ExpressiveGroup(
                listOf(true, false), { it == check }, { on -> set(rows.map { it.copy(check = on, done = on && it.done) }) },
                Modifier.width(112.dp), height = 40.dp,
            ) { on, _ ->
                Icon(painterResource(if (on) R.drawable.ic_checklist else R.drawable.ic_format_list_bulleted), if (on) "Checklist" else "Bullet points", Modifier.size(20.dp))
            }
        }
    }
}

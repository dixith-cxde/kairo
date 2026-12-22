@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.focus

import app.kairo.ui.common.pressBounce
import app.kairo.ui.common.KairoSheet

import app.kairo.ui.shapes.Segmented

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.ui.common.rememberKeyboardCloser
import app.kairo.ui.common.selectableRowColors
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/**
 * "Focus on" drawer (canvas "focus pick"): search, then No item / Events today / Tasks / Habits as
 * selectable segmented lists. The picked row shows in primaryContainer (no check mark, owner 2026-12-04).
 */
@Composable
fun FocusPickSheet(items: FocusItems, selected: String, onDismiss: () -> Unit, onPick: (FocusItem) -> Unit) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val closeKeyboard = rememberKeyboardCloser()
    var q by rememberSaveable { mutableStateOf("") }
    val query = q.trim().lowercase()
    val groups = buildList {
        if (query.isEmpty()) add("No item" to items.all.filter { it.kind == ItemKind.None })
        listOf("Events today" to ItemKind.Event, "Tasks" to ItemKind.Task, "Habits" to ItemKind.Habit).forEach { (title, kind) ->
            val rows = items.all.filter { it.kind == kind && (query.isEmpty() || it.title.lowercase().contains(query)) }
            if (rows.isNotEmpty()) add(title to rows)
        }
    }
    fun pick(it: FocusItem) { closeKeyboard(); scope.launch { sheet.hide() }.invokeOnCompletion { _ -> onPick(it); onDismiss() } }
    KairoSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Focus on", style = MaterialTheme.typography.headlineSmall, color = c.onSurface, modifier = Modifier.padding(start = 8.dp, bottom = 16.dp))
            TextField(
                q, { q = it }, singleLine = true, placeholder = { Text("Search tasks, events, habits") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(focusedContainerColor = k.item, unfocusedContainerColor = k.item,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(Modifier.fillMaxWidth()) {
                groups.forEach { (title, rows) ->
                    item(key = "h:$title") {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = c.primary, modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp))
                    }
                    rows.forEachIndexed { i, it ->
                        item(key = it.key) {
                            SegmentedListItem(modifier = Modifier.pressBounce(), 
                                selected = it.key == selected, onClick = { pick(it) },
                                shapes = Segmented.shapes(i, rows.size),
                                colors = selectableRowColors(),
                                leadingContent = { ItemTile(it) },
                                supportingContent = if (it.meta.isNotEmpty()) { { Text(it.meta, maxLines = 1, overflow = TextOverflow.Ellipsis) } } else null,
                            ) { Text(it.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            if (i < rows.lastIndex) Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
                        }
                    }
                }
                item(key = "end") { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

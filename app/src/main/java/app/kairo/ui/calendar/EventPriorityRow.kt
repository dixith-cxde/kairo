@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.calendar.EventPriorityChoices
import app.kairo.data.calendar.setEventPriority
import app.kairo.data.model.Priority
import app.kairo.ui.common.LocalKairoApp
import app.kairo.ui.common.pressBounce
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable

/**
 * Event page: Priority, kept by Kairo (phone calendars have no such field). Medium and High open
 * a full-screen alert when the event starts. Tap → the grouped Expressive menu, like the task page.
 */
@Composable
internal fun EventPriorityRow(eventId: Long) {
    val kairo = LocalKairoApp.current
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val scope = rememberCoroutineScope()
    val rows by remember { kairo.database.eventPriority().all() }.collectAsState(initial = emptyList())
    val p = rows.firstOrNull { it.eventId == eventId }?.priority ?: Priority.None
    var menu by remember { mutableStateOf(false) }
    val tint = when (p) { Priority.High -> k.prioHigh; Priority.Medium -> k.prioMed; Priority.Low -> k.prioLow; Priority.None -> c.onSurfaceVariant }
    Box(Modifier.padding(top = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).pressBounce().clickable { menu = true }.background(k.item)
                .heightIn(min = 64.dp).padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(if (p == Priority.None) R.drawable.ic_flag else R.drawable.ic_flag_filled), null, tint = tint)
            }
            Column(Modifier.weight(1f)) {
                Text(if (p == Priority.None) "No priority" else "${p.name} priority", style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                if (p == Priority.Medium || p == Priority.High) Text("Opens full screen when it starts", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            Icon(painterResource(R.drawable.ic_expand_more), null, tint = c.onSurfaceVariant)
        }
        DropdownMenuPopup(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.align(Alignment.TopEnd)) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                EventPriorityChoices.reversed().forEach { (o, label) ->
                    SelectableDropdownMenuItem(
                        selected = o == p, onClick = { menu = false; scope.launch { kairo.setEventPriority(eventId, o) } },
                        text = { Text(label) }, shapes = MenuDefaults.itemShapes(),
                    )
                }
            }
        }
    }
}

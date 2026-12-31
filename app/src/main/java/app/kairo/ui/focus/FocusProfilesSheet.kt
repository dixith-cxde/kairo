@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusDnd
import app.kairo.focus.FocusProfileEntity
import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.common.KairoSheet
import app.kairo.ui.common.pressBounce
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/**
 * Reusable timer profiles manager sheet (inspired by Tomato's Topics): select, create, edit,
 * or delete profiles with per-profile Focus / Short Break / Long Break / Sessions / Auto-start / DND.
 */
@Composable
fun FocusProfilesSheet(
    profiles: List<FocusProfileEntity>,
    activeProfileId: Long,
    sessionActive: Boolean,
    onSelect: (FocusProfileEntity) -> Unit,
    onSave: (FocusProfileEntity, selectAfter: Boolean) -> Unit,
    onDelete: (FocusProfileEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<FocusProfileEntity?>(null) }

    fun close() { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }

    KairoSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        shape = FocusCherry.sheetShape,
        containerColor = c.surfaceContainerLow,
    ) {
        val editTarget = editing
        if (editTarget == null) {
            Column(Modifier.padding(horizontal = FocusCherry.ScreenPad).padding(bottom = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Timer profiles", style = MaterialTheme.typography.headlineSmall, color = c.onSurface)
                        Text(
                            if (sessionActive) "Stop the active timer to switch profiles"
                            else "Saved focus, break, auto-start, and DND presets",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sessionActive) c.error else c.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { editing = FocusProfileEntity(id = 0, name = "") },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(painterResource(R.drawable.ic_add), "New profile")
                    }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    profiles.forEachIndexed { i, p ->
                        val selected = p.id == activeProfileId
                        SegmentedListItem(
                            modifier = Modifier.pressBounce(),
                            selected = selected,
                            enabled = !sessionActive || selected,
                            onClick = {
                                if (!sessionActive) {
                                    onSelect(p)
                                    close()
                                }
                            },
                            shapes = FocusCherry.segmentedListShapes(i, profiles.size),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = k.item,
                                selectedContainerColor = c.primaryContainer,
                                selectedContentColor = c.onPrimaryContainer,
                            ),
                            leadingContent = {
                                Icon(
                                    painterResource(if (selected) R.drawable.ic_timer_filled else R.drawable.ic_timer),
                                    null,
                                    Modifier.size(22.dp),
                                )
                            },
                            supportingContent = {
                                val flags = buildList {
                                    if (p.autoStart) add("Auto")
                                    if (p.dnd) add("DND")
                                }.joinToString(" · ")
                                Text(
                                    "${p.focusMin} / ${p.shortBreakMin} / ${p.longBreakMin}m × ${p.sessions}" +
                                        if (flags.isNotEmpty()) " · $flags" else "",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingContent = {
                                FilledTonalIconButton(
                                    onClick = { editing = p },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(painterResource(R.drawable.ic_edit), "Edit ${p.name}", Modifier.size(18.dp))
                                }
                            },
                        ) { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        if (i < profiles.lastIndex) Spacer(Modifier.height(FocusCherry.SegmentGap))
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Button(
                    onClick = { close() },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Done") }
            }
        } else {
            ProfileEditor(
                initial = editTarget,
                isDefault = editTarget.id == FocusProfileEntity.DEFAULT_ID,
                locked = sessionActive && editTarget.id == activeProfileId,
                existingNames = profiles.filter { it.id != editTarget.id }.map { it.name.trim().lowercase() }.toSet(),
                onCancel = { editing = null },
                onSave = { saved ->
                    onSave(saved, editTarget.id == 0L && !sessionActive)
                    editing = null
                },
                onDelete = {
                    onDelete(editTarget)
                    editing = null
                },
            )
        }
    }
}

@Composable
private fun ProfileEditor(
    initial: FocusProfileEntity,
    isDefault: Boolean,
    locked: Boolean,
    existingNames: Set<String>,
    onCancel: () -> Unit,
    onSave: (FocusProfileEntity) -> Unit,
    onDelete: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val ctx = LocalContext.current
    var name by remember(initial) { mutableStateOf(initial.name) }
    var focusMin by remember(initial) { mutableIntStateOf(initial.focusMin) }
    var shortMin by remember(initial) { mutableIntStateOf(initial.shortBreakMin) }
    var longMin by remember(initial) { mutableIntStateOf(initial.longBreakMin) }
    var sessions by remember(initial) { mutableIntStateOf(initial.sessions) }
    var autoStart by remember(initial) { mutableStateOf(initial.autoStart) }
    var dnd by remember(initial) { mutableStateOf(initial.dnd) }

    val trimmed = name.trim()
    val duplicate = trimmed.lowercase() in existingNames
    val canSave = trimmed.isNotEmpty() && !duplicate

    Column(Modifier.padding(horizontal = FocusCherry.ScreenPad).padding(bottom = 16.dp)) {
        Text(
            if (initial.id == 0L) "New profile" else "Edit profile",
            style = MaterialTheme.typography.headlineSmall,
            color = c.onSurface,
            modifier = Modifier.padding(start = 6.dp, bottom = 12.dp),
        )
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            TextField(
                value = name,
                onValueChange = { if (it.length <= 32) name = it },
                singleLine = true,
                placeholder = { Text("Profile name (e.g. Deep Work)") },
                isError = duplicate,
                supportingText = if (duplicate) ({ Text("A profile with this name already exists") }) else null,
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = k.item,
                    unfocusedContainerColor = k.item,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
            if (locked) {
                Text(
                    "Stop the running timer to edit durations or DND.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.error,
                    modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                )
            }
            FocusCardItem(0, 4, color = k.item) {
                Text("Focus · ${minText(focusMin)}", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                StopSlider(FOCUS_STOPS, focusMin, { if (!locked) focusMin = it })
            }
            FocusCardItem(1, 4, color = k.item) {
                Text("Short break · $shortMin min", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                StopSlider(BREAK_STOPS, shortMin, { if (!locked) shortMin = it })
            }
            FocusCardItem(2, 4, color = k.item) {
                Text(
                    if (longMin == 0) "Long break · Off" else "Long break · $longMin min",
                    style = MaterialTheme.typography.titleSmall,
                    color = c.onSurface,
                )
                StopSlider(LONG_BREAK_STOPS, longMin, { if (!locked) longMin = it })
            }
            FocusCardItem(3, 4, color = k.item) {
                Text("Sessions · $sessions", style = MaterialTheme.typography.titleSmall, color = c.onSurface, modifier = Modifier.padding(bottom = 8.dp))
                ExpressiveGroup(
                    (1..8).toList(),
                    { it == sessions },
                    { if (!locked) sessions = it },
                    contentPadding = PaddingValues(0.dp),
                ) { v, _ -> Text("$v") }
            }
            Spacer(Modifier.height(10.dp))
            FocusCardItem(0, 2, color = k.item) {
                CherrySwitchRow(
                    title = "Auto-start next timer",
                    subtitle = "Automatically move between focus and break",
                    checked = autoStart,
                    icon = R.drawable.ic_replay,
                    onChange = { autoStart = it },
                )
            }
            FocusCardItem(1, 2, color = k.item) {
                CherrySwitchRow(
                    title = "Do Not Disturb",
                    subtitle = if (FocusDnd.granted(ctx)) "Silence notifications during focus" else "Tap to grant DND access",
                    checked = dnd,
                    icon = R.drawable.ic_do_not_disturb_on,
                    onChange = {
                        if (locked) return@CherrySwitchRow
                        if (it && !FocusDnd.granted(ctx)) runCatching { ctx.startActivity(FocusDnd.settingsIntent()) }
                        dnd = it
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isDefault && initial.id != 0L && !locked) {
                FilledTonalIconButton(
                    onClick = onDelete,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = c.errorContainer,
                        contentColor = c.onErrorContainer,
                    ),
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), "Delete profile")
                }
            }
            FilledTonalButton(
                onClick = onCancel,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(56.dp),
            ) { Text("Back") }
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = trimmed,
                            focusMin = focusMin,
                            shortBreakMin = shortMin,
                            longBreakMin = longMin,
                            sessions = sessions,
                            autoStart = autoStart,
                            dnd = dnd,
                        ),
                    )
                },
                enabled = canSave,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1.2f).height(56.dp),
            ) { Text("Save") }
        }
    }
}

val LONG_BREAK_STOPS: List<Int> = listOf(0) + (5..60 step 5)

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.ui.common.LocalKairoApp
import app.kairo.ui.common.rememberKeyboardCloser
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/** Profile drawer (rule 12: drawers, not dialogs), opened from the profile card in Settings. */
@Composable
fun ProfileSheet(currentName: String, onDismiss: () -> Unit) {
    val app = LocalKairoApp.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val closeKeyboard = rememberKeyboardCloser()
    var name by rememberSaveable { mutableStateOf(currentName) }
    fun close() = scope.launch { closeKeyboard(); sheet.hide() }.invokeOnCompletion { onDismiss() }
    fun save() {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm) // rule 9: save on a sheet
        scope.launch { app.settings.setName(name) }
        close()
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = KairoTheme.colors.bg) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("Your profile", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 8.dp))
            ProfileEditor(name, { name = it }, onDone = ::save)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { close() }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Cancel") }
                Button(onClick = ::save, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.4f).height(56.dp)) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp))
                    Text("  Save")
                }
            }
        }
    }
}

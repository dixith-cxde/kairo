@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.widgets

import app.kairo.ui.common.KairoSheet

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.data.settings.ThemeMode
import app.kairo.ui.theme.KairoTheme
import app.kairo.ui.theme.kairoScheme
import kotlinx.coroutines.launch

/**
 * A widget's own settings (long-press the widget → settings, or right after placing it): its
 * background opacity, 0–100% (owner, 2026-11-30). A drawer over the home screen, not a dialog.
 */
class WidgetSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val done = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        // Placing a widget works even if the drawer is just closed (configuration_optional).
        setResult(RESULT_OK, done)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val app = application as KairoApplication
        setContent {
            val s by app.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val settings = s ?: return@setContent
            val dark = when (settings.theme) { ThemeMode.System -> isSystemInDarkTheme(); ThemeMode.Light -> false; ThemeMode.Dark -> true }
            val ctx = LocalContext.current
            KairoTheme(darkTheme = dark, colorScheme = remember(settings, dark) { kairoScheme(ctx, settings, dark) }) {
                var alpha by remember { mutableFloatStateOf(WidgetPrefs.alpha(this, id)) }
                val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val scope = rememberCoroutineScope()
                fun close(save: Boolean) = scope.launch {
                    if (save) { WidgetPrefs.setAlpha(this@WidgetSettingsActivity, id, alpha); app.appScope.launch { updateAllWidgets(app) } }
                    sheet.hide()
                }.invokeOnCompletion { finish() }
                KairoSheet(onDismissRequest = { finish() }, sheetState = sheet) {
                    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Widget", style = MaterialTheme.typography.headlineSmall)
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                            Text("Background", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text("${Math.round(alpha * 100)}%", style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(value = alpha, onValueChange = { alpha = it }, valueRange = 0f..1f, steps = 19)
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { close(false) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Cancel") }
                            Button(onClick = { close(true) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.4f).height(56.dp)) { Text("Save") }
                        }
                    }
                }
            }
        }
    }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.reminders

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.MainActivity
import app.kairo.R
import app.kairo.data.model.Priority
import app.kairo.data.settings.ThemeMode
import app.kairo.ui.theme.KairoTheme
import app.kairo.ui.theme.kairoScheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * The full-screen alert page for a Medium or High priority task or event. Opens over the lock
 * screen and turns the screen on. Task: Done · Snooze 10 min · Open. Event: Dismiss · Snooze · Open.
 * With the app lock on, the page doesn't show the name (same as the notification).
 */
class AlertActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()
        show(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(intent)
    }

    private fun show(intent: Intent) {
        val app = application as KairoApplication
        val kind = intent.getStringExtra(PriorityAlerts.EXTRA_KIND) ?: PriorityAlerts.KIND_TASK
        val id = intent.getLongExtra(PriorityAlerts.EXTRA_ID, -1)
        val title = intent.getStringExtra(PriorityAlerts.EXTRA_TITLE).orEmpty()
        val text = intent.getStringExtra(PriorityAlerts.EXTRA_TEXT).orEmpty()
        val prio = runCatching { Priority.valueOf(intent.getStringExtra(PriorityAlerts.EXTRA_PRIORITY)!!) }.getOrDefault(Priority.High)
        val task = kind == PriorityAlerts.KIND_TASK

        fun close() { PriorityAlerts.dismiss(this, kind, id); finish() }
        fun snooze() {
            val at = LocalDateTime.now().plusMinutes(10)
            if (task) app.reminders.schedule(id, at) else EventAlertScheduler(this).schedule(id, at)
            close()
        }
        fun done() { app.appScope.launch { app.repository.task(id).first()?.let { app.repository.setDone(it, true) } }; close() }
        fun open() { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); close() }

        setContent {
            val s by app.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val settings = s ?: return@setContent
            val dark = when (settings.theme) { ThemeMode.System -> isSystemInDarkTheme(); ThemeMode.Light -> false; ThemeMode.Dark -> true }
            val ctx = LocalContext.current
            KairoTheme(darkTheme = dark, colorScheme = remember(settings, dark) { kairoScheme(ctx, settings, dark) }) {
                val c = MaterialTheme.colorScheme
                val k = KairoTheme.colors
                val haptic = LocalHapticFeedback.current
                val accent = if (prio == Priority.High) k.prioHigh else k.prioMed
                Box(Modifier.fillMaxSize().background(k.bg).safeDrawingPadding().padding(24.dp)) {
                    Column(Modifier.align(Alignment.Center).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // Hero shape: the alert's one hero moment.
                        Box(Modifier.size(144.dp).background(accent, MaterialShapes.Cookie12Sided.toShape()), contentAlignment = Alignment.Center) {
                            Icon(painterResource(if (task) R.drawable.ic_alarm else R.drawable.ic_event_filled), null, Modifier.size(56.dp), tint = c.surface)
                        }
                        Text("${prio.name} priority", style = MaterialTheme.typography.labelLarge, color = accent,
                            modifier = Modifier.background(accent.copy(alpha = 0.16f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp))
                        Text(if (settings.appLock) (if (task) "Task reminder" else "Event") else title, style = MaterialTheme.typography.displaySmall,
                            color = c.onSurface, textAlign = TextAlign.Center)
                        if (text.isNotBlank() && !settings.appLock) Text(text, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm) // rule 9: complete
                            if (task) done() else close()
                        }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().height(64.dp)) {
                            Text(if (task) "Done" else "Dismiss", style = MaterialTheme.typography.titleMedium)
                        }
                        FilledTonalButton(onClick = ::snooze, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().height(56.dp)) {
                            Text("Snooze 10 min", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = ::open, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) { Text("Open Kairo") }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

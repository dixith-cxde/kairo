@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.settings

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.kairo.ui.common.pressBounce
import app.kairo.ui.shapes.Segmented

import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import app.kairo.R
import app.kairo.ui.theme.KairoTheme

/**
 * Settings → Reminders: exact alarms, then the 8 PM habit catch-up (owner, 2026-12-12: on by
 * default, can be turned off). Split out of SettingsScreen to keep files under 300 lines.
 */
@Composable
internal fun RemindersSection(catchUp: Boolean, exact: Boolean, onCatchUp: (Boolean) -> Unit) {
    val context = LocalContext.current
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    SegmentedListItem(modifier = Modifier.pressBounce(), 
        onClick = {
            if (!exact) context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
        },
        shapes = Segmented.shapes(0, 3),
        colors = ListItemDefaults.segmentedColors(containerColor = k.item),
        leadingContent = { RoundIcon(R.drawable.ic_alarm) },
        supportingContent = { Text(if (exact) "Allowed · reminders fire on time" else "Not allowed · tap to allow") },
        trailingContent = if (exact) { { Icon(painterResource(R.drawable.ic_task_alt), null, tint = c.tertiary) } } else null,
    ) { Text("Exact alarms") }
    Gap()
    // Full-screen alerts (owner, 2026-12-23): Medium / High priority tasks and events open a page.
    // Over the lock screen needs "full-screen notifications" (Android 14+ can turn it off); while the
    // phone is in use, Android only allows opening it with "Display over other apps".
    var tick by remember { mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose {} }
    val full = remember(tick) { app.kairo.reminders.PriorityAlerts.canFullScreen(context) }
    val over = remember(tick) { app.kairo.reminders.PriorityAlerts.canOverlay(context) }
    val usage = remember(tick) { app.kairo.reminders.PriorityAlerts.canUsageStats(context) }
    SegmentedListItem(modifier = Modifier.pressBounce(),
        onClick = {
            when {
                !full && android.os.Build.VERSION.SDK_INT >= 34 ->
                    runCatching { context.startActivity(Intent(AndroidSettings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))) }
                !over ->
                    runCatching { context.startActivity(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }
                else ->
                    runCatching { context.startActivity(Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))) }
                        .onFailure { runCatching { context.startActivity(Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS)) } }
            }
        },
        shapes = Segmented.shapes(1, 3),
        colors = ListItemDefaults.segmentedColors(containerColor = k.item),
        leadingContent = { RoundIcon(R.drawable.ic_flag) },
        supportingContent = { Text(when {
            !full -> "Off · tap to allow full-screen notifications"
            !over -> "Lock screen only · tap to allow display over other apps"
            !usage -> "Heads-up when unlocked · tap to allow Usage access (full screen on Home)"
            else -> "Full screen when locked or on Home · notification if dismissed or in other apps"
        }) },
        trailingContent = if (full && over && usage) { { Icon(painterResource(R.drawable.ic_task_alt), null, tint = c.tertiary) } } else null,
    ) { Text("Full-screen alerts") }
    Gap()
    SegmentedListItem(modifier = Modifier.pressBounce(), 
        onClick = { onCatchUp(!catchUp) },
        shapes = Segmented.shapes(2, 3),
        colors = ListItemDefaults.segmentedColors(containerColor = k.item),
        leadingContent = { RoundIcon(R.drawable.ic_notifications) },
        supportingContent = { Text("At 8 PM, the habits still open today") },
        trailingContent = { Switch(checked = catchUp, onCheckedChange = onCatchUp) },
    ) { Text("Habit catch-up") }
}

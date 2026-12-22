@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.settings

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
        shapes = Segmented.shapes(0, 2),
        colors = ListItemDefaults.segmentedColors(containerColor = k.item),
        leadingContent = { RoundIcon(R.drawable.ic_alarm) },
        supportingContent = { Text(if (exact) "Allowed · reminders fire on time" else "Not allowed · tap to allow") },
        trailingContent = if (exact) { { Icon(painterResource(R.drawable.ic_task_alt), null, tint = c.tertiary) } } else null,
    ) { Text("Exact alarms") }
    Gap()
    SegmentedListItem(modifier = Modifier.pressBounce(), 
        onClick = { onCatchUp(!catchUp) },
        shapes = Segmented.shapes(1, 2),
        colors = ListItemDefaults.segmentedColors(containerColor = k.item),
        leadingContent = { RoundIcon(R.drawable.ic_notifications) },
        supportingContent = { Text("At 8 PM, the habits still open today") },
        trailingContent = { Switch(checked = catchUp, onCheckedChange = onCatchUp) },
    ) { Text("Habit catch-up") }
}

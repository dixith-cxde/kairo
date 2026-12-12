@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.settings

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.kairo.R
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/** Settings → Data: Ivy Wallet import and export (split out of SettingsScreen to keep it under 300 lines). */
@Composable
internal fun DataSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val k = KairoTheme.colors
    val kairo = context.applicationContext as app.kairo.KairoApplication
    var importing by remember { mutableStateOf<String?>(null) }
    // The v2 import drawer: pick the CSV, see what it holds, then import (was in the Finance drawer).
    var ivy by remember { mutableStateOf(false) }
    if (ivy) app.kairo.ui.finance.IvyImportSheet(kairo.money, onDismiss = { ivy = false }) { msg -> ivy = false; importing = msg }
    SegmentedListItem(
        onClick = { ivy = true },
        shapes = ListItemDefaults.segmentedShapes(0, 2),
        colors = ListItemDefaults.segmentedColors(containerColor = k.item),
        leadingContent = { RoundIcon(R.drawable.ic_download) },
        supportingContent = { Text(importing ?: "CSV from Ivy Wallet (Settings → Export to CSV). Safe to run twice.") },
    ) { Text("Import from Ivy Wallet") }

    Gap()
    var exporting by remember { mutableStateOf<String?>(null) }
    // CreateDocument opens the system "Save as" screen; we get back a Uri to write into.
    val save = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        exporting = "Exporting…"
        scope.launch {
            exporting = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val (csv, rows) = app.kairo.data.money.IvyImport.export(kairo.money)
                context.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(csv) }
                "Saved $rows transactions"
            } }.getOrElse { "Couldn't export: ${it.message}" }
        }
    }
    SegmentedListItem(
        onClick = { save.launch("kairo-ivy-${java.time.LocalDate.now()}.csv") },
        shapes = ListItemDefaults.segmentedShapes(1, 2),
        colors = ListItemDefaults.segmentedColors(containerColor = k.item),
        leadingContent = { RoundIcon(R.drawable.ic_drive_file_move) },
        supportingContent = { Text(exporting ?: "Ivy Wallet CSV with all transactions. Opens in Ivy, Kairo or a spreadsheet.") },
    ) { Text("Export as Ivy Wallet CSV") }
}

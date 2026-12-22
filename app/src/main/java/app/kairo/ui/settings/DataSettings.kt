@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.settings

import androidx.compose.ui.Modifier
import app.kairo.ui.common.pressBounce
import app.kairo.ui.shapes.Segmented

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
    SegmentedListItem(modifier = Modifier.pressBounce(), 
        onClick = { ivy = true },
        shapes = Segmented.shapes(0, 2),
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
    SegmentedListItem(modifier = Modifier.pressBounce(), 
        onClick = { save.launch("kairo-ivy-${java.time.LocalDate.now()}.csv") },
        shapes = Segmented.shapes(1, 2),
        colors = ListItemDefaults.segmentedColors(containerColor = k.item),
        leadingContent = { RoundIcon(R.drawable.ic_drive_file_move) },
        supportingContent = { Text(exporting ?: "Ivy Wallet CSV with all transactions. Opens in Ivy, Kairo or a spreadsheet.") },
    ) { Text("Export as Ivy Wallet CSV") }

    // Debug builds only: test data you can add and take back out (owner, 2026-12-19).
    val debug = context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
    if (debug) {
        Gap()
        var seeded by remember { mutableStateOf(app.kairo.data.TestData.present(context)) }
        var busy by remember { mutableStateOf(false) }
        SegmentedListItem(modifier = Modifier.pressBounce(), 
            onClick = {
                if (busy) return@SegmentedListItem
                busy = true
                scope.launch {
                    if (seeded) app.kairo.data.TestData.remove(kairo) else app.kairo.data.TestData.add(kairo)
                    seeded = app.kairo.data.TestData.present(context); busy = false
                }
            },
            shapes = Segmented.shapes(0, 2),
            colors = ListItemDefaults.segmentedColors(containerColor = k.item),
            leadingContent = { RoundIcon(if (seeded) R.drawable.ic_delete else R.drawable.ic_add) },
            supportingContent = { Text(if (busy) "Working…" else if (seeded) "Takes out only the test tasks, money and habits" else "Tasks, money and habits on top of yours. Debug builds only.") },
        ) { Text(if (seeded) "Remove test data" else "Add test data") }
        Gap()
        var lab by remember { mutableStateOf(false) }
        if (lab) ThemeLabSheet { lab = false }
        val pick = app.kairo.ui.theme.ThemeLab.pick
        SegmentedListItem(modifier = Modifier.pressBounce(), 
            onClick = { lab = true },
            shapes = Segmented.shapes(1, 2),
            colors = ListItemDefaults.segmentedColors(containerColor = k.item),
            leadingContent = { RoundIcon(R.drawable.ic_wallpaper) },
            supportingContent = { Text(pick?.let { p -> "${app.kairo.ui.theme.ThemeLab.seeds.firstOrNull { it.second == p.seed }?.first ?: "Custom"} · ${p.style.label}" } ?: "Try seeds and Material scheme styles live") },
        ) { Text("Theme lab") }
    }
}

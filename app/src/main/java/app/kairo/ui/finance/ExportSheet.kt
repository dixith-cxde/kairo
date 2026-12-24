@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.finance

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.money.MoneyRepository
import app.kairo.ui.common.KairoSheet
import app.kairo.ui.common.LocalAppSnackbar
import app.kairo.ui.common.LocalKairoApp
import app.kairo.ui.common.pressBounce
import app.kairo.ui.shapes.Segmented
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class ExportKind(val mime: String, val ext: String) { Pdf("application/pdf", "pdf"), Csv("text/csv", "csv") }

/**
 * Asks where to save the report for [q], then writes it. Keep this in the report screen, not the
 * sheet: Android can rebuild the app while its save screen is open (a rotation, low memory), and
 * the answer only reaches a launcher that is there again afterwards. The data is read fresh then,
 * because the screen's own lists are still empty at that moment.
 */
@Composable
internal fun rememberReportExport(q: ReportQuery, money: MoneyRepository): (ExportKind) -> Unit {
    val app = LocalKairoApp.current
    val context = LocalContext.current.applicationContext // never the screen: it may be gone by "Open"
    val snackbar = LocalAppSnackbar.current
    fun save(uri: Uri?, kind: ExportKind) {
        if (uri == null) return
        // The app's scope: leaving the screen doesn't stop the write.
        app.appScope.launch(Dispatchers.Main) {
            val done = runCatching { withContext(Dispatchers.IO) { write(context, uri, kind, q, money) } }
            if (done.isFailure) {
                // The save screen has already made the file: don't leave an empty one behind.
                withContext(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) } }
                snackbar.showSnackbar("Couldn't save the report"); return@launch
            }
            if (snackbar.showSnackbar("Report saved", "Open", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, kind.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { snackbar.showSnackbar("No app here opens this file") }
        }
    }
    val pdf = rememberLauncherForActivityResult(CreateDocument(ExportKind.Pdf.mime)) { save(it, ExportKind.Pdf) }
    val csv = rememberLauncherForActivityResult(CreateDocument(ExportKind.Csv.mime)) { save(it, ExportKind.Csv) }
    val (start, end) = q.range()
    return { kind -> (if (kind == ExportKind.Pdf) pdf else csv).launch("kairo-report-$start-to-$end.${kind.ext}") }
}

private suspend fun write(context: Context, uri: Uri, kind: ExportKind, q: ReportQuery, money: MoneyRepository) {
    val report = ReportExport(q, money.transactions.first(), money.accounts.first(), money.categories.first())
    context.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
        if (kind == ExportKind.Pdf) ReportPdf(report, context.resources).write(out) else out.write(report.csv().toByteArray())
    }
}

/** Export the report: a PDF to read or print, or a CSV for a spreadsheet, saved where you choose. */
@Composable
internal fun ExportSheet(onPick: (ExportKind) -> Unit, onDismiss: () -> Unit) {
    KairoSheet(onDismissRequest = onDismiss) {
        Text("Export", style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 20.dp, bottom = 12.dp))
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Option(0, "PDF", "To read, print or send", R.drawable.ic_description) { onPick(ExportKind.Pdf) }
            Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
            Option(1, "Spreadsheet", "CSV for Excel or Google Sheets", R.drawable.ic_receipt_long) { onPick(ExportKind.Csv) }
        }
    }
}

@Composable
private fun Option(i: Int, title: String, text: String, icon: Int, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick, modifier = Modifier.pressBounce(), shapes = Segmented.shapes(i, 2),
        colors = ListItemDefaults.segmentedColors(containerColor = KairoTheme.colors.item),
        leadingContent = { RoundIcon(icon, MaterialTheme.colorScheme.primary, size = 48.dp) },
        supportingContent = { Text(text) },
    ) { Text(title) }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.R
import app.kairo.data.db.TxKind
import app.kairo.data.money.Money
import app.kairo.data.money.MoneyRepository
import app.kairo.ui.theme.KairoTheme

/**
 * v2 Reports (canvas v103 "report filters" then "finance reports"): pick what to show first, then the
 * report. The summary row at the top goes back to the filters.
 */
@Composable
fun ReportScreen(money: MoneyRepository, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    var q by rememberSaveable(stateSaver = ReportQuery.Saver) { mutableStateOf(ReportQuery()) }
    var filtering by rememberSaveable { mutableStateOf(true) }
    var exporting by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableIntStateOf(-1) }
    val export = rememberReportExport(q, money)
    val txs by money.transactions.collectAsStateWithLifecycle(initialValue = emptyList())
    val accounts by money.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val cats by money.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val balances by money.balances.collectAsStateWithLifecycle(initialValue = emptyList())
    val kindCats = cats.filter { it.income == q.income }
    val allTags = txs.flatMap { t -> t.tags.split(' ').filter { it.isNotBlank() }.map { it.removePrefix("#") } }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

    Column(Modifier.fillMaxSize().background(k.bg).statusBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (!filtering) filtering = true else onBack() }, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_arrow_back), "Back", tint = c.onSurface) }
            Text(if (filtering) "New report" else "Report", style = MaterialTheme.typography.titleLarge, color = c.onSurface, modifier = Modifier.weight(1f))
            if (!filtering) FilledTonalIconButton(onClick = { exporting = true }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.padding(end = 12.dp).size(48.dp)) {
                Icon(painterResource(R.drawable.ic_download), "Export")
            }
        }
        if (filtering) {
            Box(Modifier.weight(1f)) {
                ReportSetup(q, { q = it }, accounts, kindCats, allTags)
            }
            Button(onClick = { picked = -1; filtering = false }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(56.dp)) {
                Icon(painterResource(R.drawable.ic_bar_chart), null, Modifier.size(20.dp)); Text("  Show report")
            }
            return@Column
        }

        val (start, end) = q.range()
        val rows = q.covered(txs, if (q.income) TxKind.Income else TxKind.Expense)
        val total = rows.sumOf { it.amountPaise }
        val unit = bucketUnit(start, end)
        val buckets = buckets(start, end, unit) { a, b -> rows.filter { !it.date.isBefore(a) && !it.date.isAfter(b) }.sumOf { it.amountPaise } }
        // Averaged from the first transaction on: the empty months before you used Kairo don't count
        // (they dragged it down, so every real month looked over it and nothing was green).
        val first = txs.filter { it.kind != TxKind.Transfer }.minOfOrNull { it.date }
        val used = buckets(maxOf(start, first ?: start), end, unit) { _, _ -> 0L }.size
        val avg = if (used == 0) 0 else total / used
        val byCat = byCategory(rows, cats)
        if (exporting) ExportSheet(onPick = { exporting = false; export(it) }, onDismiss = { exporting = false })
        val colors = reportColors(byCat)
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // 3dp apart like every Kairo list; the cards above the categories add 9dp, so they sit 12dp apart.
            item {
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(c.secondaryContainer).clickable { filtering = true }.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).background(k.bg, CircleShape), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_tune), null, tint = c.onSecondaryContainer) }
                    Column(Modifier.weight(1f)) {
                        Text(q.title(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = c.onSecondaryContainer)
                        Text(q.scope(accounts, cats), style = MaterialTheme.typography.bodyMedium, color = c.onSecondaryContainer.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(painterResource(R.drawable.ic_edit), "Edit report", tint = c.onSecondaryContainer)
                }
            }
            item {
                Column(Modifier.padding(top = 9.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(k.item).padding(20.dp)) {
                    Text((if (q.income) "Earned" else "Spent") + " · ${rows.size} transaction" + if (rows.size == 1) "" else "s", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    Text(Money.format(total), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = c.onSurface)
                    Text("Average ${short(avg)} a $unit", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    if (rows.isNotEmpty()) ReportPager(buckets, avg, q.income, picked, { picked = it }, byCat, colors)
                }
            }
            item {
                val shown = balances.filter { q.accounts.isEmpty() || it.account.id in q.accounts }
                Column(Modifier.padding(top = 9.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(k.item).padding(20.dp)) {
                    Text((if (q.accounts.isEmpty()) "All accounts" else shown.joinToString { it.account.name }) + " · balance now", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    Text(Money.format(shown.sumOf { it.balancePaise }), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = c.onSurface)
                }
            }
            if (byCat.isNotEmpty()) item {
                Text("By category", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.primary, modifier = Modifier.padding(start = 8.dp, top = 17.dp, bottom = 7.dp))
            }
            itemsIndexed(byCat, key = { _, s -> s.cat?.id ?: -1L }) { i, s -> CategoryCard(s, colors[i], byCat.first().paise, total, i, byCat.size) }
        }
    }
}

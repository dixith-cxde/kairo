@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.finance

import app.kairo.ui.common.pressBounce
import app.kairo.ui.common.KairoSheet

import app.kairo.ui.shapes.Segmented

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.db.AccountEntity
import app.kairo.data.db.CategoryEntity
import app.kairo.ui.calendar.GroupItem
import app.kairo.ui.common.selectableRowColors
import app.kairo.ui.money.accountIcon
import app.kairo.ui.money.categoryIcon
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** One choice in a filter drawer. */
internal data class Opt(val key: String, val label: String, val icon: Int, val color: Color)

/**
 * The report filter page (owner, 2026-12-19: no chip walls). Show as a connected group; Period as
 * a selectable segmented list, each row saying the days it covers; Custom opens a date range
 * drawer. Accounts, Categories and Tags are one row each with what's picked; tapping opens a
 * drawer list, so any number of them fits.
 */
@Composable
internal fun ReportSetup(
    q: ReportQuery, onQ: (ReportQuery) -> Unit, accounts: List<AccountEntity>, cats: List<CategoryEntity>, tags: List<String>, modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val today = LocalDate.now()
    var range by rememberSaveable { mutableStateOf(false) }
    var pick by rememberSaveable { mutableStateOf<String?>(null) }
    val accOpts = accounts.map { Opt(it.id.toString(), it.name, accountIcon(it.type), k.accent(it.color)) }
    val catOpts = cats.map { Opt(it.id.toString(), it.name, categoryIcon(it.icon), k.accent(it.color)) }
    val tagOpts = tags.map { Opt(it, "#$it", R.drawable.ic_label_filled, c.secondary) }

    LazyColumn(modifier, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)) {
        item { Label("Show", top = 0.dp) }
        item { GroupItem(0, 1) { ShowGroup(q.income) { onQ(q.copy(income = it, categories = emptySet())) } } }
        item { Label("Period") }
        itemsIndexed(Period.entries) { i, p ->
            val on = q.period == p
            val (a, b) = p.range(today, q.from, q.to)
            SegmentedListItem(modifier = Modifier.pressBounce(), 
                selected = on,
                onClick = { if (p == Period.Custom) range = true else onQ(q.copy(period = p)) },
                shapes = Segmented.shapes(i, Period.entries.size),
                colors = selectableRowColors(),
                leadingContent = { Icon(painterResource(p.icon), null) },
                supportingContent = { Text(if (p == Period.Custom && !on) "Pick dates" else span(a, b), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")) },
                trailingContent = if (on) {{ Icon(painterResource(R.drawable.ic_check), null) }} else if (p == Period.Custom) {{ Icon(painterResource(R.drawable.ic_chevron_right), null) }} else null,
            ) { Text(p.label) }
            Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
        }
        item { Label("Include") }
        val rows = listOfNotNull(
            Triple("accounts", "Accounts", R.drawable.ic_account_balance_wallet) to summary(q.accounts.map { it.toString() }.toSet(), accOpts, "All accounts"),
            Triple("categories", "Categories", R.drawable.ic_category) to summary(q.categories.map { it.toString() }.toSet(), catOpts, "All categories"),
            if (tagOpts.isNotEmpty()) Triple("tags", "Tags", R.drawable.ic_label_filled) to summary(q.tags, tagOpts, "Any tag") else null,
        )
        itemsIndexed(rows) { i, (row, sum) ->
            SegmentedListItem(modifier = Modifier.pressBounce(), 
                onClick = { pick = row.first },
                shapes = Segmented.shapes(i, rows.size),
                colors = ListItemDefaults.segmentedColors(containerColor = k.item),
                leadingContent = { Icon(painterResource(row.third), null, tint = c.onSurfaceVariant) },
                supportingContent = { Text(sum, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), null, tint = c.onSurfaceVariant) },
            ) { Text(row.second) }
            Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
        }
    }

    if (range) RangeSheet(q.from, q.to, onDismiss = { range = false }) { a, b -> onQ(q.copy(period = Period.Custom, from = a, to = b)); range = false }
    when (pick) {
        "accounts" -> PickSheet("Accounts", "All accounts", accOpts, q.accounts.map { it.toString() }.toSet(), { pick = null }) { s -> onQ(q.copy(accounts = s.map(String::toLong).toSet())) }
        "categories" -> PickSheet("Categories", "All categories", catOpts, q.categories.map { it.toString() }.toSet(), { pick = null }) { s -> onQ(q.copy(categories = s.map(String::toLong).toSet())) }
        "tags" -> PickSheet("Tags", "Any tag", tagOpts, q.tags, { pick = null }) { s -> onQ(q.copy(tags = s)) }
    }
}

/** "All accounts", "Test bank", "Food, Rent +2". */
private fun summary(on: Set<String>, opts: List<Opt>, all: String): String {
    val names = opts.filter { it.key in on }.map { it.label }
    return when { names.isEmpty() -> all; names.size <= 2 -> names.joinToString(", "); else -> names.take(2).joinToString(", ") + " +${names.size - 2}" }
}

@Composable
private fun Label(text: String, top: androidx.compose.ui.unit.Dp = 20.dp) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = top, bottom = 8.dp))

/** A drawer list with All on top, then every choice; several can be on. Picking all of them is All. */
@Composable
internal fun PickSheet(title: String, allLabel: String, opts: List<Opt>, initial: Set<String>, onDismiss: () -> Unit, onDone: (Set<String>) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(initial) }
    fun close() = scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    KairoSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 20.dp, bottom = 12.dp))
        LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(horizontal = 16.dp)) {
            item {
                SegmentedListItem(modifier = Modifier.pressBounce(), 
                    selected = on.isEmpty(), onClick = { on = emptySet() },
                    shapes = Segmented.shapes(0, opts.size + 1), colors = selectableRowColors(),
                    leadingContent = { Icon(painterResource(R.drawable.ic_checklist), null) },
                    trailingContent = if (on.isEmpty()) {{ Icon(painterResource(R.drawable.ic_check), null) }} else null,
                ) { Text(allLabel) }
                Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
            }
            itemsIndexed(opts, key = { _, o -> o.key }) { i, o ->
                val sel = o.key in on
                SegmentedListItem(modifier = Modifier.pressBounce(), 
                    selected = sel, onClick = { on = on.flip(o.key, opts.size) },
                    shapes = Segmented.shapes(i + 1, opts.size + 1), colors = selectableRowColors(),
                    leadingContent = { RoundIcon(o.icon, o.color) },
                    trailingContent = if (sel) {{ Icon(painterResource(R.drawable.ic_check), null) }} else null,
                ) { Text(o.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
            }
        }
        Button(onClick = { onDone(on); close() }, shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(56.dp)) { Text("Done", style = MaterialTheme.typography.titleMedium) }
    }
}

/** Custom period: the M3 date range picker in a drawer; days after today can't be picked. */
@Composable
private fun RangeSheet(from: LocalDate, to: LocalDate, onDismiss: () -> Unit, onSave: (LocalDate, LocalDate) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val todayMs = LocalDate.now().ms()
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = from.ms(), initialSelectedEndDateMillis = to.ms(),
        yearRange = 2000..LocalDate.now().year,
        selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMs },
    )
    val a = state.selectedStartDateMillis?.day()
    val b = state.selectedEndDateMillis?.day()
    KairoSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        DateRangePicker(
            state, Modifier.fillMaxWidth().heightIn(max = 520.dp),
            title = { Text("Custom period", style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 20.dp, top = 4.dp)) },
            headline = {
                Text(
                    when { a == null -> "Start date"; b == null -> span(a, a) + " – End date"; else -> span(a, b) },
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
                )
            },
            showModeToggle = false,
            colors = DatePickerDefaults.colors(containerColor = KairoTheme.colors.bg),
        )
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }, shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(56.dp)) { Text("Cancel") }
            Button(onClick = { if (a != null) onSave(a, b ?: a) }, enabled = a != null, shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(56.dp)) { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)); Text("  Save") }
        }
        Column {}
    }
}

private fun LocalDate.ms() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.day() = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

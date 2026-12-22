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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.R
import app.kairo.data.db.BudgetEntity
import app.kairo.data.db.TxKind
import app.kairo.data.money.Money
import app.kairo.data.money.MoneyRepository
import app.kairo.ui.common.LocalAppSnackbar
import app.kairo.ui.money.BudgetSheet
import app.kairo.ui.money.accountIcon
import app.kairo.ui.money.categoryIcon
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * v2 Budgets page (owner, 2026-12-19: built in the app, no canvas board), in the Bills page style.
 * The month's budget on top (left or over, wavy bar, a day's share of what's left), then one row
 * per category and per account budget. Tap any to edit; New budget in the corner FAB.
 */
@Composable
fun BudgetsPage(money: MoneyRepository, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val scope = rememberCoroutineScope()
    val snackbar = LocalAppSnackbar.current
    val haptic = LocalHapticFeedback.current
    val txs by money.transactions.collectAsStateWithLifecycle(initialValue = emptyList())
    val cats by money.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val accounts by money.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val budgets by money.budgets.collectAsStateWithLifecycle(initialValue = emptyList())
    // null = closed, 0 = new, else the budget being edited.
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    val today = LocalDate.now()
    val ym = YearMonth.from(today)
    val month = txs.filter { it.kind == TxKind.Expense && YearMonth.from(it.date) == ym }
    val spent = month.sumOf { it.amountPaise }
    val byCat = month.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountPaise } }
    val byAcc = month.groupBy { it.accountId }.mapValues { (_, l) -> l.sumOf { it.amountPaise } }
    val daysLeft = ym.lengthOfMonth() - today.dayOfMonth + 1
    val overall = budgets.firstOrNull { it.overall }
    val catRows = budgets.mapNotNull { b -> b.categoryId?.let { id -> cats.firstOrNull { it.id == id } }?.let { b to it } }
    val accRows = budgets.mapNotNull { b -> b.accountId?.let { id -> accounts.firstOrNull { it.id == id } }?.let { b to it } }

    fun delete(b: BudgetEntity) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm) // rule 9: delete
        scope.launch {
            money.deleteBudget(b.id)
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar("Budget deleted", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm); money.restoreBudget(b)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(k.bg)) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp)) {
            item(key = "head") {
                IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_arrow_back), "Back", tint = c.onSurface) }
                Text("Budgets", style = MaterialTheme.typography.headlineMedium, color = c.onSurface, modifier = Modifier.padding(start = 4.dp, top = 12.dp))
                Text(ym.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()) + " · $daysLeft day" + (if (daysLeft == 1) "" else "s") + " left",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
            }
            item(key = "month") { MonthCard(overall, spent, daysLeft) { editing = overall?.id ?: 0L } }
            if (catRows.isNotEmpty()) item(key = "h-cat") { Title("By category") }
            itemsIndexed(catRows, key = { _, r -> "b" + r.first.id }) { i, (b, cat) ->
                Row(Modifier.animateItem()) {
                    BudgetRow(i, catRows.size, categoryIcon(cat.icon), k.accent(cat.color), cat.name, byCat[cat.id] ?: 0, b.limitPaise) { editing = b.id }
                }
            }
            if (accRows.isNotEmpty()) item(key = "h-acc") { Title("By account") }
            itemsIndexed(accRows, key = { _, r -> "b" + r.first.id }) { i, (b, acc) ->
                Row(Modifier.animateItem()) {
                    BudgetRow(i, accRows.size, accountIcon(acc.type), k.accent(acc.color), acc.name, byAcc[acc.id] ?: 0, b.limitPaise) { editing = b.id }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { editing = 0L }, shape = RoundedCornerShape(20.dp), containerColor = c.primary, contentColor = c.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 20.dp).height(64.dp),
            icon = { Icon(painterResource(R.drawable.ic_add_bold), null) }, text = { Text("New budget", style = MaterialTheme.typography.titleMedium) },
        )
    }
    editing?.let { id ->
        BudgetSheet(
            money, budget = budgets.firstOrNull { it.id == id }, budgets = budgets,
            categories = cats.filter { !it.income }, accounts = accounts,
            onDismiss = { editing = null }, onDelete = { editing = null; delete(it) },
        )
    }
}

/** The month's budget: what's left (or over) big, the wavy bar, then "₹x of ₹y · ≈ ₹z a day". No budget: a button to set one. */
@Composable
private fun MonthCard(b: BudgetEntity?, spent: Long, daysLeft: Int, onEdit: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(k.item).clickable(enabled = b != null, onClickLabel = "Edit monthly budget", onClick = onEdit).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Monthly", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        if (b == null) {
            Text(Money.format(spent) + " spent", style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = c.onSurface)
            FilledTonalButton(onClick = onEdit, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(top = 8.dp)) { Text("Set a monthly budget") }
            return@Column
        }
        val left = b.limitPaise - spent
        val over = left < 0
        Text(Money.format(if (over) -left else left) + if (over) " over" else " left",
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = if (over) c.error else c.onSurface)
        LinearWavyProgressIndicator(progress = { (spent.toFloat() / b.limitPaise).coerceIn(0f, 1f) }, color = if (over) c.error else c.primary, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        Text(Money.format(spent) + " of " + Money.format(b.limitPaise) + if (!over && left > 0) " · ≈ " + Money.format(left / daysLeft / 100 * 100) + " a day" else "",
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant)
    }
}

@Composable
private fun BudgetRow(i: Int, n: Int, icon: Int, accent: Color, name: String, used: Long, limit: Long, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val over = used > limit
    Column(
        Modifier.fillMaxWidth().padding(bottom = 3.dp).clip(seg(i, n)).background(KairoTheme.colors.item).clickable(onClick = onClick)
            .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundIcon(icon, accent)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.bodyLarge, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Money.format(used) + " of " + Money.format(limit), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant, maxLines = 1)
            }
            Text(Money.format(if (over) used - limit else limit - used) + if (over) " over" else " left",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = if (over) c.error else c.onSurface, maxLines = 1)
        }
        LinearWavyProgressIndicator(progress = { (used.toFloat() / limit).coerceIn(0f, 1f) }, color = if (over) c.error else accent, modifier = Modifier.fillMaxWidth().padding(start = 52.dp))
    }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp))

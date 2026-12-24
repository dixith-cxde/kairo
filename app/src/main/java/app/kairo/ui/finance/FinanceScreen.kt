@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.finance

import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.onboarding.tourTarget
import app.kairo.ui.common.FitText

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.R
import app.kairo.data.db.TxKind
import app.kairo.data.money.MoneyRepository
import app.kairo.data.settings.AppSettings
import app.kairo.ui.common.EmptyState
import app.kairo.ui.common.ExpressiveSwipe
import app.kairo.ui.common.LocalAppSnackbar
import app.kairo.ui.common.LocalKairoApp
import app.kairo.ui.common.MoneySelectionToolbar
import app.kairo.ui.common.SelectionTopBar
import app.kairo.ui.common.TabSearchBar
import app.kairo.ui.common.rememberSelection
import app.kairo.ui.money.dayLabel
import app.kairo.ui.money.signedPaise
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * v2 Finance tab (canvas v102–v112). Activity: the month's spent card with the budget, upcoming
 * bills, a type filter and transactions by day. Accounts: the counted total and a tile per account.
 * ‹ › move by month. Tap an account tile to see its activity.
 */
@Composable
fun FinanceScreen(money: MoneyRepository, onSearch: () -> Unit, onVoice: () -> Unit, onAccount: () -> Unit, onReports: () -> Unit, onOpenTx: (Long) -> Unit = {}, onBills: () -> Unit = {}, onMenu: () -> Unit = {}, onBudgets: () -> Unit = {}) {
    val app = LocalKairoApp.current
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val scope = rememberCoroutineScope()
    val snackbar = LocalAppSnackbar.current
    val haptic = LocalHapticFeedback.current
    val today = LocalDate.now()
    var accountsView by rememberSaveable { mutableStateOf(false) }
    var monthOff by rememberSaveable { mutableStateOf(0) }
    var kindName by rememberSaveable { mutableStateOf<String?>(null) }
    var accOn by rememberSaveable(stateSaver = IdSetSaver) { mutableStateOf(emptySet<Long>()) }
    var catOn by rememberSaveable(stateSaver = IdSetSaver) { mutableStateOf(emptySet<Long>()) }
    val filtered = accOn.isNotEmpty() || catOn.isNotEmpty()
    var billsOpen by rememberSaveable { mutableStateOf(false) }
    val selection = rememberSelection()
    val kind = kindName?.let(TxKind::valueOf)
    val month = YearMonth.from(today).plusMonths(monthOff.toLong())

    val txs by money.transactions.collectAsStateWithLifecycle(initialValue = emptyList())
    val accounts0 by money.accounts.collectAsStateWithLifecycle(initialValue = null)
    val accounts = accounts0.orEmpty()
    val noAccounts = accounts0?.isEmpty() == true
    var newAccount by rememberSaveable { mutableStateOf(false) }
    val cats by money.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val balances by money.balances.collectAsStateWithLifecycle(initialValue = emptyList())
    val budgets by money.budgets.collectAsStateWithLifecycle(initialValue = emptyList())
    val bills by money.recurring.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by app.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val accMap = accounts.associateBy { it.id }
    val catMap = cats.associateBy { it.id }
    val byId = txs.associateBy { it.id }
    val inMonth = txs.filter { YearMonth.from(it.date) == month }
    val scoped = inMonth.filter { (accOn.isEmpty() || it.accountId in accOn) && (catOn.isEmpty() || it.categoryId in catOn) }
    val spent = scoped.filter { it.kind == TxKind.Expense }.sumOf { it.amountPaise }
    val income = scoped.filter { it.kind == TxKind.Income }.sumOf { it.amountPaise }
    val budget = budgets.firstOrNull { it.overall }?.limitPaise?.takeIf { !filtered }
    // A transfer shows once (its "from" leg).
    val shown = scoped.filter { (kind == null || it.kind == kind) && !(it.kind == TxKind.Transfer && it.amountPaise > 0 && it.transferPeerId != null) }
    // A hidden filter can't stay on: an empty month clears it.
    LaunchedEffect(inMonth.isEmpty()) { if (inMonth.isEmpty()) kindName = null }
    val days = shown.groupBy { it.date }.toSortedMap(compareByDescending { it })
    val monthName = month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())

    fun delete(ids: List<Long>) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm) // rule 9: delete
        scope.launch {
            val rows = money.deleteAll(ids)
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar("Deleted", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm); money.restore(rows)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(k.bg)) {
        Column(Modifier.fillMaxSize()) {
            TabSearchBar("Search in finance", onSearch = onSearch, onVoice = onVoice, onMenu = onMenu, onAccount = onAccount)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 168.dp)) {
                item(key = "head") {
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Year above the month, as in Calendar: the month keeps its full size on 360dp (owner, 2026-12-04).
                        Column(Modifier.weight(1f)) {
                            Text("${month.year}", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant, maxLines = 1)
                            FitText(monthName, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Medium), color = c.onSurface)
                        }
                        // ‹ › sit by the month they change, left of Reports (owner, 2026-11-30).
                        Row(Modifier.tourTarget("fin.month", 24.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { monthOff-- }, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_chevron_left), "Previous month", tint = c.onSurface) }
                            IconButton(onClick = { monthOff++ }, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_chevron_right), "Next month", tint = c.onSurface) }
                            IconButton(onClick = onReports, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(R.drawable.ic_bar_chart), "Reports", tint = c.onSurfaceVariant) }
                        }
                    }
                }
                item(key = "views") { Views(accountsView) { accountsView = it } }
                if (noAccounts) item(key = "noacc") { NoAccountCard(onAdd = { newAccount = true }) }
                if (accountsView) {
                    if (!noAccounts) item(key = "total") { TotalCard(balances, prefs.finExcluded) }
                    val rows = balances.chunked(2)
                    itemsIndexed(rows, key = { _, r -> "acc" + r.first().account.id }) { _, pair ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { b ->
                                val mine = inMonth.filter { it.accountId == b.account.id }
                                AccountTile(
                                    b, mine.filter { it.signedPaise() > 0 }.sumOf { it.signedPaise() }, mine.filter { it.signedPaise() < 0 }.sumOf { -it.signedPaise() },
                                    b.account.id.toString() !in prefs.finExcluded, Modifier.weight(1f),
                                    onCount = { on -> scope.launch { app.settings.setCounted(b.account.id, on) } },
                                    onOpen = { accOn = setOf(b.account.id); accountsView = false },
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    item(key = "spent") { SpentCard(monthName, spent, income, budget, onBudgets) }
                    // Account and Category sit right under the total they change, above the bills (owner, 2026-12-24).
                    if (inMonth.isNotEmpty() || filtered) item(key = "scope") {
                        ActivityFilters(accounts, cats, kind, accOn, catOn, onAcc = { accOn = it }, onCat = { catOn = it })
                    }
                    if (monthOff == 0 && !filtered) item(key = "bills") {
                        BillsBlock(bills, today, billsOpen, onToggle = { billsOpen = !billsOpen },
                            onPay = { b -> haptic.performHapticFeedback(HapticFeedbackType.ToggleOn); scope.launch { money.pay(b); snackbar.showSnackbar("Paid ${b.name}") } },
                            onSkip = { b -> scope.launch { money.skip(b); snackbar.showSnackbar("Skipped ${b.name} this month") } }, onAll = onBills)
                    }
                    // The type chips only when the month has something to filter (owner, 2026-12-04).
                    item(key = "filter") {
                        val motion = MaterialTheme.motionScheme
                        androidx.compose.animation.AnimatedVisibility(
                            inMonth.isNotEmpty(),
                            enter = androidx.compose.animation.expandVertically(motion.defaultSpatialSpec()) + androidx.compose.animation.fadeIn(motion.defaultEffectsSpec()),
                            exit = androidx.compose.animation.shrinkVertically(motion.defaultSpatialSpec()) + androidx.compose.animation.fadeOut(motion.fastEffectsSpec()),
                        ) {
                            Column {
                                TypeFilter(kind) { kn ->
                                    kindName = kn?.name
                                    // Keep only categories that fit the new type (Salary stays on Income).
                                    if (kn == TxKind.Income || kn == TxKind.Expense) catOn = catOn.filter { id -> catMap[id]?.income == (kn == TxKind.Income) }.toSet()
                                }
                            }
                        }
                    }
                    if (days.isEmpty() && !noAccounts) item(key = "empty") {
                        EmptyState("No transactions", "", icon = R.drawable.ic_receipt_long, modifier = Modifier.padding(top = 16.dp))
                    }
                    days.forEach { (d, list) ->
                        item(key = "d$d") { DayHeader(dayLabel(d), list.sumOf { if (it.kind == TxKind.Transfer) 0 else it.signedPaise() }) }
                        itemsIndexed(list, key = { _, t -> "t${t.id}" }) { i, t ->
                            Column(Modifier.animateItem()) {
                                ExpressiveSwipe(
                                    enabled = !selection.active, rightIcon = R.drawable.ic_check, rightLabel = "", leftIcon = R.drawable.ic_delete, leftLabel = "Delete",
                                    onRight = {}, onLeft = { delete(listOf(t.id)) }, rightEnabled = false,
                                ) {
                                    TxRowV2(
                                        t, t.categoryId?.let(catMap::get), accMap[t.accountId], t.transferPeerId?.let { byId[it] }?.let { accMap[it.accountId] }
                                            ?: txs.firstOrNull { it.transferPeerId == t.id }?.let { accMap[it.accountId] },
                                        i, list.size, t.id in selection, selection.active,
                                        onClick = { if (selection.active) selection.toggle(t.id) else onOpenTx(t.id) },
                                        onLongClick = { selection.toggle(t.id) },
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                            }
                        }
                    }
                }
            }
        }
        SelectionTopBar(selection, shown.map { it.id }, Modifier.align(Alignment.TopCenter))
        MoneySelectionToolbar(selection, txs, Modifier.align(Alignment.BottomCenter))
    }
    if (newAccount) NewAccountSheet(money, onDismiss = { newAccount = false }) { msg -> newAccount = false; scope.launch { snackbar.showSnackbar(msg) } }
}

/** Activity | Accounts: a full-width connected pair, the two tabs of Finance. */
@Composable
private fun Views(accounts: Boolean, onPick: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        ExpressiveGroup(
            listOf(false, true), { it == accounts }, onPick, Modifier.weight(1f).tourTarget("fin.views", 24.dp),
            colors = ToggleButtonDefaults.colors(containerColor = c.secondaryContainer, contentColor = c.onSecondaryContainer, checkedContainerColor = c.primary, checkedContentColor = c.onPrimary),
            role = Role.Tab,
        ) { v, _ ->
            Icon(painterResource(if (v) R.drawable.ic_account_balance_wallet else R.drawable.ic_receipt_long), null, Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            FitText(if (v) "Accounts" else "Activity", style = MaterialTheme.typography.labelLarge)
        }
    }
}

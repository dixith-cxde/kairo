@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.finance

import app.kairo.ui.common.KairoSheet

import app.kairo.ui.common.rememberKeyboardCloser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.R
import app.kairo.data.db.AccountEntity
import app.kairo.data.db.RecurringKind
import app.kairo.data.db.TransactionEntity
import app.kairo.data.db.TxKind
import app.kairo.data.money.Money
import app.kairo.data.money.MoneyRepository
import app.kairo.ui.calendar.GroupItem
import app.kairo.ui.calendar.SwitchLine
import app.kairo.ui.common.DateChoice
import app.kairo.ui.common.DateSheet
import app.kairo.ui.money.accountIcon
import app.kairo.ui.money.categoryIcon
import app.kairo.ui.money.dayLabel
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * v2 add / edit drawer (canvas "add expense" board): type group, the big ₹ amount, title, Category
 * and Account menus (From / To with swap for a transfer), date & time, Repeats monthly (adds a
 * bill), tags, description; Cancel / Save. [edit] = the transaction to change (a transfer's "from" leg).
 */
@Composable
fun TxSheet(money: MoneyRepository, initialKind: TxKind, edit: TransactionEntity? = null, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val accounts0 by money.accounts.collectAsStateWithLifecycle(initialValue = null)
    val accounts = accounts0.orEmpty()
    val cats by money.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val txs0 by money.transactions.collectAsStateWithLifecycle(initialValue = null)
    val txs = txs0.orEmpty()
    val peer = edit?.transferPeerId?.let { id -> txs.firstOrNull { it.id == id } } ?: edit?.let { e -> txs.firstOrNull { it.transferPeerId == e.id } }
    var kind by remember { mutableStateOf(edit?.kind ?: initialKind) }
    var amount by remember { mutableStateOf(edit?.let { Money.format(kotlin.math.abs(it.amountPaise)).filter { ch -> ch.isDigit() || ch == '.' } } ?: "") }
    var title by remember { mutableStateOf(edit?.note ?: "") }
    var catId by remember { mutableStateOf(edit?.categoryId) }
    var accId by remember { mutableStateOf(edit?.accountId) }
    var defaulted by remember { mutableStateOf(false) }
    LaunchedEffect(edit, kind, accounts0, txs0) {
        if (edit == null && !defaulted && kind == TxKind.Expense && accounts0 != null && txs0 != null) {
            defaulted = true
            if (accId == null) accId = defaultAccountId(accounts0.orEmpty(), txs0.orEmpty())
        }
    }
    var toId by remember { mutableStateOf(peer?.accountId) }
    var date by remember { mutableStateOf(edit?.date ?: LocalDate.now()) }
    var time by remember { mutableStateOf(edit?.time ?: if (edit == null) LocalTime.now().withSecond(0).withNano(0) else null) }
    var monthly by remember { mutableStateOf(false) }
    var tags by remember { mutableStateOf(edit?.tags?.split(' ')?.map { it.removePrefix("#") }?.filter { it.isNotBlank() } ?: emptyList()) }
    var desc by remember { mutableStateOf(edit?.description ?: "") }
    var pick by remember { mutableStateOf<String?>(null) } // "date", "category", "account"
    val kindCats = cats.filter { it.income == (kind == TxKind.Income) }
    // Category starts empty (the smart line or a past transaction with the same title can fill it).
    // For expenses, the account defaults to the only account or the most used one.
    val cat = cats.firstOrNull { it.id == catId }?.takeIf { it.income == (kind == TxKind.Income) }
    val acc = accounts.firstOrNull { it.id == accId }
    val to = accounts.firstOrNull { it.id == toId && it.id != acc?.id }
    var smart by remember { mutableStateOf("") }
    fun applySmart(text: String) {
        smart = text
        val p = parseSmart(text, cats, accounts, txs)
        p.kind?.let { if (kind != TxKind.Transfer) kind = it }
        amount = p.paise?.let(::amountText) ?: ""
        title = p.title
        p.categoryId?.let { catId = it }
        p.accountId?.let { accId = it }
        p.date?.let { date = it }
    }
    val paise = runCatching { Money.parsePaise(amount) }.getOrDefault(0L)
    val ok = paise > 0 && acc != null && (kind != TxKind.Transfer || to != null)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (edit == null) focus.requestFocus() }
    val closeKeyboard = rememberKeyboardCloser()
    fun close() = scope.launch { closeKeyboard(); sheet.hide() }.invokeOnCompletion { onDismiss() }
    fun save() {
        if (!ok) return
        haptic.performHapticFeedback(HapticFeedbackType.Confirm) // rule 9: save on a sheet
        val t = title.trim().ifBlank { if (kind == TxKind.Transfer) "Transfer" else cat?.name ?: "" }
        scope.launch {
            money.save(edit?.id, kind, paise, acc!!.id, to?.id, if (kind == TxKind.Transfer) null else cat?.id, date, time, t, desc.trim(), tags.joinToString(" ") { "#$it" })
            if (monthly && kind != TxKind.Transfer) money.addRecurring(t, if (kind == TxKind.Income) RecurringKind.Income else RecurringKind.Bill, paise, acc.id, cat?.id, date.plusMonths(1))
        }
        close()
    }

    KairoSheet(
        onDismissRequest = onDismiss, sheetState = sheet,
        // A slim handle: the default one's 22dp above and below left a gap over the form.
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 10.dp).size(32.dp, 4.dp).background(c.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(2.dp))) },
    ) {
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 16.dp).imePadding()) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                // Quick: one line fills the form (new transactions only); the form stays for the details.
                if (edit == null) SmartLine(smart, ::applySmart, Modifier.padding(bottom = 12.dp))
                TypeGroup(kind) { kind = it }
                Box(Modifier.padding(top = 12.dp, bottom = 12.dp)) { AmountField(amount, kind, focus) { amount = it } }
                BasicTextField(
                    title, { title = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface), cursorBrush = SolidColor(c.primary),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).background(k.item, RoundedCornerShape(28.dp)).padding(horizontal = 20.dp, vertical = 18.dp),
                    decorationBox = { inner -> Box { if (title.isEmpty()) Text("Title (optional)", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant); inner() } },
                )
                if (kind != TxKind.Transfer) {
                    PickRow("Category", cat?.name ?: "Choose", cat?.let { categoryIcon(it.icon) }, cat?.let { k.accent(it.color) } ?: c.onSurfaceVariant, seg(0, 9),
                        kindCats, cat, { it.name }, { categoryIcon(it.icon) }, { k.accent(it.color) },
                        newLabel = "New category", onNew = { pick = "category" }) { catId = it.id }
                    PickRow("Account", acc?.name ?: if (accounts.isEmpty()) "Add one" else "Choose", acc?.let { accountIcon(it.type) }, acc?.let { k.accent(it.color) } ?: c.onSurfaceVariant, seg(1, 4),
                        accounts, acc, { it.name }, { accountIcon(it.type) }, { k.accent(it.color) },
                        newLabel = "New account", onNew = { pick = "account" }) { accId = it.id }
                } else {
                    Box {
                        Column {
                            PickRow("From", acc?.name ?: if (accounts.isEmpty()) "Add one" else "Choose", acc?.let { accountIcon(it.type) }, acc?.let { k.accent(it.color) } ?: c.onSurfaceVariant, seg(0, 4),
                                accounts, acc, { it.name }, { accountIcon(it.type) }, { k.accent(it.color) },
                                newLabel = "New account", onNew = { pick = "account" }) { accId = it.id }
                            PickRow("To", to?.name ?: "Choose", to?.let { accountIcon(it.type) }, to?.let { k.accent(it.color) } ?: c.onSurfaceVariant, seg(1, 4),
                                accounts.filter { it.id != acc?.id }, to, { it.name }, { accountIcon(it.type) }, { k.accent(it.color) }) { toId = it.id }
                        }
                        IconButton(onClick = { val a = acc?.id; accId = to?.id; toId = a }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.align(Alignment.CenterStart).padding(start = 72.dp)) {
                            Icon(painterResource(R.drawable.ic_swap_vert), "Swap accounts", tint = c.primary)
                        }
                    }
                }
                val repeatRow = kind != TxKind.Transfer && edit == null
                Row(
                    Modifier.fillMaxWidth().padding(bottom = if (repeatRow) 3.dp else 12.dp).heightIn(min = 56.dp).background(k.item, seg(2, if (repeatRow) 4 else 3)).clickable { pick = "date" }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_schedule), null, tint = c.onSurfaceVariant)
                    Text("  " + dayLabel(date).let { if (it.contains(",")) date.format(DateTimeFormatter.ofPattern("EEE d MMM")) else it } + (time?.let { " · " + it.format(DateTimeFormatter.ofPattern("h:mm a")) } ?: ""),
                        style = MaterialTheme.typography.bodyLarge, color = c.onSurface, modifier = Modifier.weight(1f))
                    Icon(painterResource(R.drawable.ic_chevron_right), null, tint = c.onSurfaceVariant)
                }
                if (repeatRow) GroupItem(3, 4, Modifier.padding(bottom = 9.dp)) { SwitchLine("Repeats monthly", monthly, R.drawable.ic_event_repeat) { monthly = it } }
                TagLine(tags) { tags = it }
                BasicTextField(
                    desc, { desc = it }, textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface), cursorBrush = SolidColor(c.primary), minLines = 3,
                    modifier = Modifier.fillMaxWidth().background(k.item, RoundedCornerShape(28.dp)).padding(horizontal = 20.dp, vertical = 16.dp),
                    decorationBox = { inner -> Box { if (desc.isEmpty()) Text("Description (optional)", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant); inner() } },
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { close() }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Cancel") }
                Button(onClick = ::save, enabled = ok, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.4f).height(56.dp)) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)); Text("  Save " + kind.name.lowercase())
                }
            }
        }
    }
    when (pick) {
        // One drawer for the day and the time (owner, 2026-12-04: the time set there was ignored
        // and a second time picker opened). No reminder: a payment is a record, not a plan.
        "date" -> DateSheet(initial = DateChoice(date, time, false), title = "Date and time", planning = false, onDismiss = { pick = null }) { ch ->
            ch.date?.let { date = it }; time = ch.time; pick = null
        }
        "category" -> NewCategorySheet(money, income = kind == TxKind.Income, onDismiss = { pick = null }) { id, _ -> catId = id; pick = null }
        // The new account is the one with the highest id; pick it for this transaction.
        "account" -> NewAccountSheet(money, onDismiss = { pick = null }) { _ ->
            pick = null
            scope.launch { money.accounts.first().maxByOrNull { it.id }?.let { a -> if (kind == TxKind.Transfer && acc != null) toId = a.id else accId = a.id } }
        }
    }
}

/** Default account for a new expense: the only account, or the one used most in transactions. */
internal fun defaultAccountId(accounts: List<AccountEntity>, txs: List<TransactionEntity>): Long? {
    if (accounts.size <= 1) return accounts.firstOrNull()?.id
    val counts = txs.groupingBy { it.accountId }.eachCount()
    return accounts.maxByOrNull { counts[it.id] ?: 0 }?.id
}

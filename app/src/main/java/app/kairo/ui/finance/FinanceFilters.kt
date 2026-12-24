@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.finance

import app.kairo.ui.common.pressBounce
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.db.AccountEntity
import app.kairo.data.db.CategoryEntity
import app.kairo.data.db.TxKind
import app.kairo.ui.money.accountIcon
import app.kairo.ui.money.categoryIcon
import app.kairo.ui.theme.KairoTheme

/** Saves a set of ids across rotation (as a LongArray). */
internal val IdSetSaver = Saver<Set<Long>, LongArray>(save = { it.toLongArray() }, restore = { it.toSet() })

/**
 * Account and Category side by side, sharing the full width, under the spent card (owner, 2026-12-24). Each opens the same drawer
 * list as Reports, several can be on; an "on" chip names what's picked. Categories follow the type
 * filter: Income shows income categories (Salary…), Expense the spending ones.
 */
@Composable
internal fun ActivityFilters(
    accounts: List<AccountEntity>, cats: List<CategoryEntity>, kind: TxKind?,
    accOn: Set<Long>, catOn: Set<Long>, onAcc: (Set<Long>) -> Unit, onCat: (Set<Long>) -> Unit,
) {
    val k = KairoTheme.colors
    var pick by rememberSaveable { mutableStateOf<String?>(null) }
    val shownCats = when (kind) { TxKind.Income -> cats.filter { it.income }; TxKind.Expense -> cats.filter { !it.income }; else -> cats }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PickChip("Account", accounts.filter { it.id in accOn }.map { it.name }, R.drawable.ic_account_balance_wallet, Modifier.weight(1f)) { pick = "acc" }
        PickChip("Category", cats.filter { it.id in catOn }.map { it.name }, R.drawable.ic_category, Modifier.weight(1f)) { pick = "cat" }
    }
    when (pick) {
        "acc" -> PickSheet("Accounts", "All accounts", accounts.map { Opt(it.id.toString(), it.name, accountIcon(it.type), k.accent(it.color)) },
            accOn.map { it.toString() }.toSet(), { pick = null }) { s -> onAcc(s.map(String::toLong).toSet()) }
        "cat" -> PickSheet("Categories", "All categories", shownCats.map { Opt(it.id.toString(), it.name, categoryIcon(it.icon), k.accent(it.color)) },
            catOn.map { it.toString() }.toSet(), { pick = null }) { s -> onCat(s.map(String::toLong).toSet()) }
    }
}

/** "Account ▾" when nothing is picked; "HDFC ▾" or "Food +2 ▾" (selected) when something is. */
@Composable
private fun PickChip(label: String, on: List<String>, icon: Int, modifier: Modifier, onClick: () -> Unit) {
    val k = KairoTheme.colors
    val text = when { on.isEmpty() -> label; on.size == 1 -> on[0]; else -> on[0] + " +${on.size - 1}" }
    val c = MaterialTheme.colorScheme
    val picked = on.isNotEmpty()
    Surface(selected = picked, onClick = onClick, shape = CircleShape, color = if (picked) c.primary else k.chip,
        contentColor = if (picked) c.onPrimary else c.onSurface, modifier = modifier.height(48.dp).pressBounce(0.96f)) {
        Row(Modifier.padding(start = 18.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(18.dp))
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f).padding(start = 8.dp, end = 4.dp))
            Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp))
        }
    }
}

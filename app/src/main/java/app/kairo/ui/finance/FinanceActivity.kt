@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.finance

import app.kairo.ui.common.pressBounce
import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.onboarding.tourTarget
import app.kairo.ui.common.FitText
import app.kairo.ui.common.WavyBar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.R
import app.kairo.data.db.AccountEntity
import app.kairo.data.db.CategoryEntity
import app.kairo.data.db.RecurringEntity
import app.kairo.data.db.RecurringKind
import app.kairo.data.db.TransactionEntity
import app.kairo.data.db.TxKind
import app.kairo.data.money.Money
import app.kairo.ui.money.categoryIcon
import app.kairo.ui.money.signedPaise
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Canvas spent card: "Spent in November", the big amount, a wavy budget bar (error when over), Income and Net chips. */
@Composable
internal fun SpentCard(month: String, spent: Long, income: Long, budget: Long?, onBudgets: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val over = budget != null && spent > budget
    val p by animateFloatAsState(if (budget == null || budget == 0L) 0f else (spent.toFloat() / budget).coerceIn(0f, 1f), MaterialTheme.motionScheme.slowSpatialSpec(), label = "budget")
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).tourTarget("fin.spent", 28.dp).clip(RoundedCornerShape(28.dp)).background(k.item).clickable(onClickLabel = "Budgets", onClick = onBudgets).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Spent in $month", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        Text(Money.format(spent), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"), color = c.onSurface)
        if (budget != null) {
            WavyBar({ p }, if (over) c.error else c.primary, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            Text(if (over) Money.format(spent - budget) + " over " + Money.format(budget) else Money.format(budget - spent) + " left of " + Money.format(budget),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = if (over) c.error else c.onSurfaceVariant)
        }
        // Only what there is (owner, 2026-12-04): Income when money came in, Net when both moved.
        if (income > 0) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill(R.drawable.ic_arrow_forward, "Income", Money.format(income, sign = true), Modifier.weight(1f), rotate = 135f)
            if (spent > 0) StatPill(R.drawable.ic_swap_vert, "Net", Money.format(income - spent, sign = true), Modifier.weight(1f))
        }
    }
}

/** A 48dp full pill: a round icon, then the label over the amount, which shrinks before it cuts off. */
@Composable
internal fun StatPill(icon: Int, label: String, value: String, modifier: Modifier = Modifier, rotate: Float = 0f) {
    val c = MaterialTheme.colorScheme
    Row(modifier.height(48.dp).background(KairoTheme.colors.chip, CircleShape).padding(start = 8.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).background(c.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(18.dp).rotate(rotate), tint = c.onPrimaryContainer)
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1)
            FitText(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = c.onSurface)
        }
    }
}

/** Canvas v103: "Upcoming bills · 3 due · Spotify is overdue", collapsed by default; open shows the next three with Skip / Pay. */
@Composable
internal fun BillsBlock(bills: List<RecurringEntity>, today: LocalDate, open: Boolean, onToggle: () -> Unit, onPay: (RecurringEntity) -> Unit, onSkip: (RecurringEntity) -> Unit, onAll: () -> Unit = {}) {
    if (bills.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val due = bills.filter { !it.nextDue.isAfter(today.plusDays(7)) }
    val late = bills.firstOrNull { it.nextDue.isBefore(today) }
    val turn by animateFloatAsState(if (open) 180f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "chev")
    val shown = bills.take(3)
    val n = if (open) shown.size + 2 else 1
    Column(Modifier.padding(top = 16.dp)) {
        SegmentedListItem(modifier = Modifier.pressBounce(), 
            onClick = onToggle,
            shapes = ListItemDefaults.shapes(shape = seg(0, n), pressedShape = RoundedCornerShape(28.dp)),
            colors = ListItemDefaults.segmentedColors(containerColor = k.item),
            leadingContent = { RoundIcon(R.drawable.ic_event_repeat, c.primary) },
            supportingContent = { Text(listOfNotNull("${due.size} due", late?.let { "${it.name} is overdue" }).joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingContent = { Icon(painterResource(R.drawable.ic_expand_more), if (open) "Hide bills" else "Show bills", Modifier.rotate(turn), tint = c.onSurfaceVariant) },
        ) { Text("Upcoming bills") }
        if (open) shown.forEachIndexed { i, b ->
            val days = ChronoUnit.DAYS.between(today, b.nextDue)
            SegmentedListItem(
                onClick = {},
                shapes = ListItemDefaults.shapes(shape = seg(i + 1, n)),
                colors = ListItemDefaults.segmentedColors(containerColor = k.item),
                modifier = (Modifier.padding(top = 3.dp)).pressBounce(),
                supportingContent = {
                    Text((if (days < 0) "Overdue · " else if (days == 0L) "Due today · " else "Due " + b.nextDue.format(Short) + " · ") + Money.format(b.amountPaise),
                        color = if (days < 0) c.error else c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
                },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onSkip(b) }, shapes = ButtonDefaults.shapes()) { Text("Skip") }
                        FilledTonalButton(onClick = { onPay(b) }, shapes = ButtonDefaults.shapes(), contentPadding = PaddingValues(horizontal = 16.dp)) {
                            Text(if (b.kind == RecurringKind.Income) "Got it" else "Pay")
                        }
                    }
                },
            ) { Text(b.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (open) SegmentedListItem(
            onClick = onAll, shapes = ListItemDefaults.shapes(shape = seg(n - 1, n), pressedShape = RoundedCornerShape(28.dp)),
            colors = ListItemDefaults.segmentedColors(containerColor = k.item), modifier = (Modifier.padding(top = 3.dp)).pressBounce(),
            trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), null, tint = c.onSurfaceVariant) },
        ) { Text("All bills", color = c.primary) }
    }
}

/** All / Expense / Income / Transfer, the shared Expressive connected group. */
@Composable
internal fun TypeFilter(kind: TxKind?, onPick: (TxKind?) -> Unit) {
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    val opts = listOf<TxKind?>(null) + TxKind.entries
    ExpressiveGroup(
        opts, { it == kind }, onPick, Modifier.padding(top = 16.dp),
        height = 40.dp,
        weight = { (it?.name?.length ?: 3) + 4f },
        colors = ToggleButtonDefaults.colors(containerColor = k.chip, contentColor = c.onSurfaceVariant, checkedContainerColor = c.primary, checkedContentColor = c.onPrimary),
        contentPadding = PaddingValues(horizontal = 4.dp),
    ) { o, _ -> FitText(o?.name ?: "All", style = MaterialTheme.typography.labelLarge) }
}

/** Day header: "Today" on the left, the day's net on the right. */
@Composable
internal fun DayHeader(label: String, net: Long) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.primary, modifier = Modifier.weight(1f))
        Text(Money.format(net, sign = true), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant)
    }
}

/**
 * A transaction row: 44dp category circle, title, category chip and account name, then #tags and
 * the description's first line. On the right the signed amount with the time under it (owner,
 * 2026-12-24: the time looked odd on a line of its own under the chips).
 */
@Composable
internal fun TxRowV2(
    tx: TransactionEntity, cat: CategoryEntity?, account: AccountEntity?, other: AccountEntity?, i: Int, n: Int,
    selected: Boolean, selecting: Boolean, onClick: () -> Unit, onLongClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val signed = tx.signedPaise()
    val color = cat?.let { k.accent(it.color) } ?: c.secondary
    SegmentedListItem(
        selected = selected, onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Select",
        shapes = ListItemDefaults.shapes(shape = seg(i, n), selectedShape = RoundedCornerShape(28.dp), pressedShape = RoundedCornerShape(28.dp)),
        colors = app.kairo.ui.common.selectableRowColors(),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        modifier = (Modifier.heightIn(min = 76.dp)).pressBounce(),
        leadingContent = {
            if (selecting) app.kairo.ui.common.SelectBadge(selected)
            else RoundIcon(if (tx.kind == TxKind.Transfer) R.drawable.ic_swap_vert else cat?.let { categoryIcon(it.icon) } ?: R.drawable.ic_category, color, size = 44.dp)
        },
        supportingContent = {
            val meta = if (tx.kind == TxKind.Transfer) listOfNotNull(if (signed < 0) account?.name else other?.name, if (signed < 0) other?.name else account?.name).joinToString(" → ")
                else listOfNotNull(cat?.name, account?.name).joinToString(" · ")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // The category as a chip in its colour, the account as plain text beside it: one chip, less noise.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)) {
                    if (tx.kind == TxKind.Transfer) MiniChip(meta, c.secondaryContainer, c.onSecondaryContainer)
                    else {
                        cat?.let { MiniChip(it.name, color.copy(alpha = 0.22f).compositeOver(k.item), color) }
                        account?.let { Text(it.name, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)) }
                    }
                }
                val tags = tx.tags.split(' ').filter { it.isNotBlank() }.joinToString(" ") { if (it.startsWith("#")) it else "#$it" }
                if (tags.isNotEmpty()) Text(tags, style = MaterialTheme.typography.bodySmall, color = c.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                tx.description.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(Money.format(signed, sign = true), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    color = if (tx.kind == TxKind.Income) k.chartGreen else c.onSurface, maxLines = 1)
                tx.time?.let { Text(it.format(TxTime), style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant, maxLines = 1) }
            }
        },
    ) {
        Text(tx.note.ifBlank { if (tx.kind == TxKind.Transfer) "Transfer" else cat?.name ?: "Transaction" }, style = MaterialTheme.typography.titleMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val TxTime = DateTimeFormatter.ofPattern("h:mm a")

/** A small label chip inside a row (category, account). */
@Composable
private fun MiniChip(text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color) {
    Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 140.dp).background(bg, CircleShape).padding(horizontal = 9.dp, vertical = 3.dp))
}

/** Canvas .fic: a 40dp circle tinted 22% with the colour, icon filled in the colour. */
@Composable
internal fun RoundIcon(icon: Int, color: androidx.compose.ui.graphics.Color, size: androidx.compose.ui.unit.Dp = 40.dp) {
    Box(Modifier.size(size).background(color.copy(alpha = 0.22f).compositeOver(KairoTheme.colors.item), CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(size / 2), tint = color)
    }
}

internal fun seg(i: Int, n: Int): RoundedCornerShape {
    val big = 28.dp; val small = 8.dp
    return RoundedCornerShape(
        topStart = if (i == 0) big else small, topEnd = if (i == 0) big else small,
        bottomStart = if (i == n - 1) big else small, bottomEnd = if (i == n - 1) big else small,
    )
}

private val Short = DateTimeFormatter.ofPattern("d MMM")

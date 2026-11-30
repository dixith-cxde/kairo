@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.finance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.R
import app.kairo.data.db.AccountEntity
import app.kairo.data.db.CategoryEntity
import app.kairo.data.db.TransactionEntity
import app.kairo.data.db.TxKind
import app.kairo.data.money.Money
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate

/** What a smart line like "250 swiggy upi yesterday" says. Null = not mentioned (leave the field). */
internal data class SmartTx(
    val paise: Long?, val title: String, val categoryId: Long?, val accountId: Long?, val kind: TxKind?, val date: LocalDate?,
)

private val IncomeWords = setOf("salary", "income", "received", "got", "refund", "cashback")

/**
 * Reads one line: the first number is the amount ("2.5k", "₹1,200" work), an account or category
 * name picks it, "today"/"yesterday" set the date, "salary"/"received"… make it income, and the
 * rest is the title. A title used before brings back that transaction's category and account.
 */
internal fun parseSmart(text: String, cats: List<CategoryEntity>, accounts: List<AccountEntity>, recent: List<TransactionEntity>): SmartTx {
    var paise: Long? = null
    var acc: AccountEntity? = null
    var cat: CategoryEntity? = null
    var date: LocalDate? = null
    var income = false
    val rest = mutableListOf<String>()
    for (raw in text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }) {
        val w = raw.lowercase()
        val num = w.removePrefix("₹").removePrefix("rs").replace(",", "")
        val k = num.endsWith("k")
        val n = num.removeSuffix("k").toDoubleOrNull()
        when {
            paise == null && n != null && n > 0 -> paise = Math.round(n * (if (k) 1000 else 1) * 100)
            w == "today" -> date = LocalDate.now()
            w == "yesterday" -> date = LocalDate.now().minusDays(1)
            acc == null && accounts.any { it.name.lowercase() == w || it.name.lowercase().split(' ').contains(w) } ->
                acc = accounts.first { it.name.lowercase() == w || it.name.lowercase().split(' ').contains(w) }
            cat == null && cats.any { it.name.lowercase() == w } -> { cat = cats.first { it.name.lowercase() == w }; rest += raw }
            w in IncomeWords -> { income = true; rest += raw }
            else -> rest += raw
        }
    }
    val title = rest.joinToString(" ").replaceFirstChar { it.uppercase() }
    // Learned: the last transaction with this title.
    val last = if (title.isBlank()) null else recent.filter { it.note.equals(title, ignoreCase = true) }.maxByOrNull { it.date }
    if (last != null && last.kind == TxKind.Income) income = true
    return SmartTx(
        paise, title, cat?.id ?: last?.categoryId, acc?.id ?: last?.accountId,
        if (income) TxKind.Income else if (paise != null || title.isNotBlank()) TxKind.Expense else null, date,
    )
}

/** The smart line above the form: type it like you'd say it, the fields below fill as you go. */
@Composable
internal fun SmartLine(text: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    BasicTextField(
        text, onChange, singleLine = true, cursorBrush = SolidColor(c.primary),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).background(k.item, RoundedCornerShape(28.dp)).padding(horizontal = 16.dp),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(painterResource(R.drawable.ic_bolt), null, Modifier.size(20.dp), tint = c.primary)
                Box(Modifier.padding(start = 12.dp).weight(1f)) {
                    if (text.isEmpty()) Text("250 swiggy upi yesterday", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                    inner()
                }
            }
        },
    )
}

/**
 * The amount: a big tinted block (green for income, blue otherwise), ₹ and the number centred.
 * Focus thickens its outline; long numbers step the size down instead of scrolling sideways.
 */
@Composable
internal fun AmountField(amount: String, kind: TxKind, focus: FocusRequester, onChange: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (kind == TxKind.Income) c.tertiaryContainer else c.primaryContainer, motion.defaultEffectsSpec(), label = "amtBg")
    val fg = if (kind == TxKind.Income) c.onTertiaryContainer else c.onPrimaryContainer
    val ring by animateDpAsState(if (focused) 3.dp else 0.dp, motion.fastSpatialSpec(), label = "amtRing")
    val size = when { amount.length > 10 -> 36.sp; amount.length > 7 -> 44.sp; else -> 56.sp }
    val shape = RoundedCornerShape(32.dp)
    Column(
        Modifier.fillMaxWidth().background(bg, shape).border(ring, c.primary, shape).padding(vertical = 20.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (kind == TxKind.Income) "Received" else if (kind == TxKind.Transfer) "Moving" else "Spent", style = MaterialTheme.typography.labelLarge, color = fg.copy(alpha = 0.8f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("₹", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Medium), color = fg.copy(alpha = 0.7f))
            BasicTextField(
                amount, { v -> if (v.count { it == '.' } <= 1 && v.all { it.isDigit() || it == '.' } && v.substringAfter('.', "").length <= 2 && v.length <= 12) onChange(v) },
                singleLine = true, cursorBrush = SolidColor(fg),
                textStyle = MaterialTheme.typography.displayLarge.copy(fontSize = size, fontWeight = FontWeight.SemiBold, color = fg, fontFeatureSettings = "tnum", textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.padding(start = 6.dp).width(IntrinsicWidth(amount, size.value)).focusRequester(focus).onFocusChanged { focused = it.isFocused },
                decorationBox = { inner -> Box(contentAlignment = Alignment.Center) { if (amount.isEmpty()) Text("0", style = MaterialTheme.typography.displayLarge.copy(fontSize = size, fontWeight = FontWeight.SemiBold), color = fg.copy(alpha = 0.4f)); inner() } },
            )
        }
    }
}

/** Roughly the width of the typed digits, so ₹ stays snug against the number while it's centred. */
private fun IntrinsicWidth(amount: String, sp: Float) = ((amount.length.coerceAtLeast(1) + 0.5f) * sp * 0.62f).dp

/** Paise back to the text the amount field holds ("1250.5"). */
internal fun amountText(paise: Long): String = Money.format(paise).filter { it.isDigit() || it == '.' }

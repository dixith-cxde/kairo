@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.widgets

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.components.FilledButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.kairo.KairoApplication
import app.kairo.MainActivity
import app.kairo.R
import app.kairo.data.db.TxKind
import app.kairo.data.money.Money
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

// Money and Stats widgets.

// ───────── Money · text + action (2×2; 4×2) ─────────

/** [hidden]: app lock is on, so amounts stay off the home screen. */
internal class MoneyData(val spent: Long, val limit: Long?, val month: String, val hidden: Boolean)

internal class MoneyWidget : KairoWidget<MoneyData>() {
    override suspend fun load(context: Context): MoneyData {
        val app = context.applicationContext as KairoApplication
        val ym = YearMonth.now()
        val spent = app.money.transactions.first().filter { it.kind == TxKind.Expense && YearMonth.from(it.date) == ym }.sumOf { it.amountPaise }
        val limit = app.money.budgets.first().firstOrNull { it.overall }?.limitPaise
        val hidden = app.settings.settings.first().appLock
        return MoneyData(spent, limit, ym.month.getDisplayName(JTextStyle.SHORT, Locale.getDefault()), hidden)
    }

    @Composable
    override fun Content(context: Context, d: MoneyData, t: WTheme) {
        val c = GlanceTheme.colors
        val width = LocalSize.current.width
        Column(GlanceModifier.card(t).padding(12.dp)) {
            Row(GlanceModifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(R.drawable.ic_account_balance_wallet), null, GlanceModifier.size(18.dp), colorFilter = tint(c.onSurfaceVariant))
                Spacer(GlanceModifier.width(4.dp))
                Text("Spent · ${d.month}", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.onSurfaceVariant))
            }
            Spacer(GlanceModifier.height(6.dp))
            Text(if (d.hidden) "₹ •••••" else Money.format(d.spent), style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.onSurface), maxLines = 1,
                modifier = GlanceModifier.padding(start = 4.dp))
            if (d.hidden) {
                Text("Hidden · app lock is on", style = TextStyle(fontSize = 11.sp, color = c.onSurfaceVariant), modifier = GlanceModifier.padding(start = 4.dp))
            } else if (d.limit != null && d.limit > 0) {
                val frac = (d.spent.toFloat() / d.limit).coerceIn(0f, 1f)
                val over = d.spent > d.limit
                // Two-part bar like the canvas: used (primary, error when over) · 3dp gap · rest (secondary container).
                val barW = width - 24.dp - 8.dp
                val used = if (over) barW else ((barW.value - 3) * frac).coerceAtLeast(8f).dp
                Spacer(GlanceModifier.height(6.dp))
                Row(GlanceModifier.padding(horizontal = 4.dp).height(8.dp)) {
                    Box(GlanceModifier.width(used).height(8.dp).background(if (over) c.error else c.primary).cornerRadius(4.dp)) {}
                    if (!over && frac < 1f) {
                        Spacer(GlanceModifier.width(3.dp))
                        Box(GlanceModifier.defaultWeight().height(8.dp).background(c.secondaryContainer).cornerRadius(4.dp)) {}
                    }
                }
                Spacer(GlanceModifier.height(6.dp))
                Text("${(d.spent * 100 / d.limit)}% of ${Money.format(d.limit)}", style = TextStyle(fontSize = 11.sp, color = if (over) c.error else c.onSurfaceVariant),
                    maxLines = 1, modifier = GlanceModifier.padding(start = 4.dp))
            } else {
                Text("No monthly budget", style = TextStyle(fontSize = 11.sp, color = c.onSurfaceVariant), modifier = GlanceModifier.padding(start = 4.dp))
            }
            Spacer(GlanceModifier.defaultWeight())
            FilledButton(
                text = "Expense", onClick = openApp(context, MainActivity.ACTION_ADD_EXPENSE),
                icon = ImageProvider(R.drawable.ic_add_bold),
                colors = ButtonDefaults.buttonColors(backgroundColor = c.primary, contentColor = c.onPrimary),
                modifier = GlanceModifier.fillMaxWidth().height(48.dp),
            )
        }
    }
}

// ───────── Stats · week at a glance (4×2; 2×2 → 4×4) ─────────

/** Same rules as the Stats tab (Week): tasks finished per day, change vs the 7 days before, streak, on time. */
internal class StatsData(
    val total: Int, val change: Int?, val days: List<Pair<String, Int>>, val streak: Int, val onTime: Int?, val badge: Bitmap,
)

internal class StatsWidget : KairoWidget<StatsData>() {
    override suspend fun load(context: Context): StatsData {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val start = today.minusDays(6)
        val done = (context.applicationContext as KairoApplication).repository.tasksNow()
            .filter { it.done && it.completedAt != null }
            .map { it to Instant.ofEpochMilli(it.completedAt!!).atZone(zone).toLocalDate() }
        val week = done.filter { !it.second.isBefore(start) && !it.second.isAfter(today) }
        val prev = done.count { !it.second.isBefore(start.minusDays(7)) && it.second.isBefore(start) }
        val days = (0..6).map { i -> start.plusDays(i.toLong()).let { d ->
            d.dayOfWeek.getDisplayName(JTextStyle.NARROW, Locale.getDefault()) to week.count { it.second == d } } }
        val doneDays = done.map { it.second }.toSet()
        var d = if (today in doneDays) today else today.minusDays(1)
        var streak = 0
        while (d in doneDays) { streak++; d = d.minusDays(1) }
        val dated = week.filter { it.first.due != null }
        val onTime = if (dated.isEmpty()) null else dated.count { !it.second.isAfter(it.first.due) } * 100 / dated.size
        return StatsData(
            week.size, if (prev == 0) null else (week.size - prev) * 100 / prev, days, streak, onTime,
            shapeBitmap(MaterialShapes.Cookie9Sided, px(context, 40.dp)), // the Stats badge's Week shape
        )
    }

    @Composable
    override fun Content(context: Context, d: StatsData, t: WTheme) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        val wide = size.width >= 220.dp
        val tall = size.height >= 150.dp
        Column(GlanceModifier.card(t).padding(12.dp).clickable(openApp(context, MainActivity.ACTION_STATS))) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ShapeIcon(d.badge, c.primaryContainer, R.drawable.ic_bar_chart, c.onPrimaryContainer, 40.dp, 20.dp)
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${d.total}", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, color = c.onSurface), maxLines = 1)
                        Spacer(GlanceModifier.width(6.dp))
                        Text("done", style = TextStyle(fontSize = 14.sp, color = c.onSurfaceVariant), maxLines = 1)
                    }
                    Text(
                        when { d.change == null -> "last 7 days"; d.change >= 0 -> "+${d.change}% vs last week"; else -> "${d.change}% vs last week" },
                        style = TextStyle(fontSize = 12.sp, color = if ((d.change ?: 0) < 0) c.error else c.onSurfaceVariant), maxLines = 1,
                    )
                }
            }
            Spacer(GlanceModifier.height(8.dp))
            if (wide) {
                // Seven bars, oldest to today; today's in primary, the rest in primary container.
                val max = (d.days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
                val barArea = (size.height.value - 24 - 40 - 8 - 16 - (if (tall) 28 else 0)).coerceAtLeast(16f)
                Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.Bottom) {
                    d.days.forEachIndexed { i, (label, n) ->
                        Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.Bottom) {
                            val h = if (n == 0) 4f else (barArea * n / max).coerceAtLeast(8f)
                            Box(
                                GlanceModifier.width(14.dp).height(h.dp).cornerRadius(7.dp)
                                    .background(if (n == 0) t.itemHigh else if (i == 6) c.primary else c.primaryContainer),
                            ) {}
                            Text(label, style = TextStyle(fontSize = 11.sp, fontWeight = if (i == 6) FontWeight.Bold else FontWeight.Normal,
                                color = if (i == 6) c.primary else c.onSurfaceVariant))
                        }
                    }
                }
            } else Spacer(GlanceModifier.defaultWeight())
            if (tall || !wide) {
                Spacer(GlanceModifier.height(6.dp))
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Image(ImageProvider(R.drawable.ic_local_fire_department), null, GlanceModifier.size(16.dp), colorFilter = tint(c.tertiary))
                    Spacer(GlanceModifier.width(4.dp))
                    Text("${d.streak} day streak", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.onSurface), maxLines = 1)
                    if (d.onTime != null && wide) {
                        Spacer(GlanceModifier.defaultWeight())
                        Text("${d.onTime}% on time", style = TextStyle(fontSize = 12.sp, color = c.onSurfaceVariant), maxLines = 1)
                    }
                }
            }
        }
    }
}

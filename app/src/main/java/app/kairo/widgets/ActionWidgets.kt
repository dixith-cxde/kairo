package app.kairo.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.kairo.MainActivity
import app.kairo.R

// ───────── Quick add · task field + expense (4×1; 2×1) ─────────

/** A tall pill field to add a task (tap to type, mic to speak) and one tonal ₹ button (owner, 2026-12-24: no focus here). */
internal class QuickAddWidget : KairoWidget<Unit>() {
    override suspend fun load(context: Context) = Unit

    @Composable
    override fun Content(context: Context, d: Unit, t: WTheme) {
        val c = GlanceTheme.colors
        val wide = LocalSize.current.width >= 180.dp
        Row(GlanceModifier.card(t), verticalAlignment = Alignment.CenterVertically) {
            Row(
                GlanceModifier.defaultWeight().height(52.dp).background(t.itemHigh).cornerRadius(26.dp)
                    .clickable(openApp(context, MainActivity.ACTION_QUICK_ADD)).padding(start = if (wide) 18.dp else 14.dp, end = if (wide) 0.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(ImageProvider(R.drawable.ic_add_task), null, GlanceModifier.size(24.dp), colorFilter = tint(c.primary))
                Spacer(GlanceModifier.width(if (wide) 12.dp else 8.dp))
                Text(if (wide) "Add a task" else "Add task", style = TextStyle(fontSize = if (wide) 16.sp else 15.sp, color = c.onSurfaceVariant), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                if (wide) Box(GlanceModifier.size(52.dp).clickable(openApp(context, MainActivity.ACTION_VOICE_ADD)), contentAlignment = Alignment.Center) {
                    Image(ImageProvider(R.drawable.ic_mic), "Speak a task", GlanceModifier.size(24.dp), colorFilter = tint(c.onSurfaceVariant))
                }
            }
            if (wide) {
                Spacer(GlanceModifier.width(8.dp))
                RoundButton(context, R.drawable.ic_currency_rupee, "Add expense", MainActivity.ACTION_ADD_EXPENSE, c.secondaryContainer, c.onSecondaryContainer, 52.dp)
            }
        }
    }
}

@Composable
private fun RoundButton(context: Context, icon: Int, label: String, action: String, bg: ColorProvider, fg: ColorProvider, size: Dp) {
    Box(GlanceModifier.size(size).background(bg).cornerRadius(size / 2).clickable(openApp(context, action)), contentAlignment = Alignment.Center) {
        Image(ImageProvider(icon), label, GlanceModifier.size(24.dp), colorFilter = tint(fg))
    }
}

// ───────── Quick actions · task, money group, focus (4×1; 2×1 → 4×2) ─────────

private class Act(val label: String, val icon: Int, val action: String)

private val MoneyActs = listOf(
    Act("Expense", R.drawable.ic_payments, MainActivity.ACTION_ADD_EXPENSE),
    Act("Income", R.drawable.ic_savings, MainActivity.ACTION_ADD_INCOME),
    Act("Transfer", R.drawable.ic_swap_vert, MainActivity.ACTION_ADD_TRANSFER),
)

private val FocusAct = Act("Focus", R.drawable.ic_timer, MainActivity.ACTION_FOCUS)

/**
 * The create buttons (owner, 2026-11-21), regrouped (owner, 2026-12-24: five equal buttons looked
 * cramped): New task is the one solid primary (rule 4); the money actions are full pills of their
 * own (owner, 2026-12-24: the squarish inner corners of the connected group looked wrong); Focus is
 * tertiary. 4×1 = one row of icons, 4×2 = New task on top, the other four as pills with the label
 * under each, so no text sits inside a round end.
 */
internal class ActionsWidget : KairoWidget<Unit>() {
    override suspend fun load(context: Context) = Unit

    @Composable
    override fun Content(context: Context, d: Unit, t: WTheme) {
        val c = GlanceTheme.colors
        val size = LocalSize.current
        val tall = size.height >= 110.dp
        val narrow = size.width < 220.dp
        if (tall) {
            Column(GlanceModifier.card(t).padding(12.dp)) {
                Row(
                    GlanceModifier.fillMaxWidth().height(56.dp).background(c.primary).cornerRadius(28.dp)
                        .clickable(openApp(context, MainActivity.ACTION_QUICK_ADD)),
                    verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(ImageProvider(R.drawable.ic_add_bold), null, GlanceModifier.size(24.dp), colorFilter = tint(c.onPrimary))
                    Spacer(GlanceModifier.width(8.dp))
                    Text("New task", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.onPrimary))
                }
                Spacer(GlanceModifier.height(8.dp))
                // Takes what's left (launchers give a few dp less than they report); labels only when roomy.
                val labels = !narrow && size.height - 24.dp - 56.dp - 8.dp >= 64.dp
                Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                    (if (narrow) MoneyActs.take(1) else MoneyActs).forEach { a ->
                        ActPill(context, a, c.secondaryContainer, c.onSecondaryContainer, labels)
                        Spacer(GlanceModifier.width(8.dp))
                    }
                    ActPill(context, FocusAct, c.tertiaryContainer, c.onTertiaryContainer, labels)
                }
            }
            return
        }
        Row(GlanceModifier.card(t), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(context, R.drawable.ic_add_bold, "New task", MainActivity.ACTION_QUICK_ADD, c.primary, c.onPrimary, 52.dp)
            Spacer(GlanceModifier.width(8.dp))
            Row(GlanceModifier.defaultWeight().height(52.dp)) {
                val acts = if (narrow) MoneyActs.take(1) else MoneyActs
                acts.forEachIndexed { i, a ->
                    ActPill(context, a, c.secondaryContainer, c.onSecondaryContainer, label = false)
                    if (i < acts.lastIndex) Spacer(GlanceModifier.width(6.dp))
                }
            }
            if (!narrow) {
                Spacer(GlanceModifier.width(8.dp))
                RoundButton(context, R.drawable.ic_timer, "Start focus", MainActivity.ACTION_FOCUS, c.tertiaryContainer, c.onTertiaryContainer, 52.dp)
            }
        }
    }
}

/** One action as a full pill that shares the row's width, its label under it when [label]. */
@Composable
private fun androidx.glance.layout.RowScope.ActPill(context: Context, a: Act, bg: ColorProvider, fg: ColorProvider, label: Boolean) {
    Column(GlanceModifier.defaultWeight().fillMaxHeight().clickable(openApp(context, a.action)), horizontalAlignment = Alignment.CenterHorizontally) {
        // 30dp: half of the tallest pill here, so its ends are always fully round.
        Box(GlanceModifier.fillMaxWidth().defaultWeight().background(bg).cornerRadius(30.dp), contentAlignment = Alignment.Center) {
            Image(ImageProvider(a.icon), a.label, GlanceModifier.size(24.dp), colorFilter = tint(fg))
        }
        if (label) Text(a.label, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = GlanceTheme.colors.onSurfaceVariant),
            maxLines = 1, modifier = GlanceModifier.padding(top = 3.dp))
    }
}

package app.kairo.ui.finance

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.money.Money
import app.kairo.ui.common.WavyBar
import app.kairo.ui.money.categoryIcon
import app.kairo.ui.theme.KairoTheme

/** The report's charts, side by side to swipe: the bars over time, then the categories as a donut. */
@Composable
internal fun ReportPager(buckets: List<Bucket>, avg: Long, income: Boolean, picked: Int, onPick: (Int) -> Unit, cats: List<CatShare>, colors: List<Color>) {
    val c = MaterialTheme.colorScheme
    val pager = rememberPagerState { 2 }
    val slices = slices(cats, colors)
    var slice by remember(cats.size, income) { mutableIntStateOf(0) }
    val pick = if (picked in buckets.indices) picked else buckets.lastIndex
    HorizontalPager(pager, Modifier.fillMaxWidth().height(256.dp), pageSpacing = 20.dp, beyondViewportPageCount = 0) { page ->
        if (page == 0) Column(Modifier.fillMaxSize()) {
            Bars(buckets, avg, income, pick, onPick)
            Text("${buckets[pick].full} · ${Money.format(buckets[pick].paise)}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                color = c.onSurface, modifier = Modifier.padding(top = 12.dp))
        } else Box(Modifier.fillMaxSize().padding(top = 16.dp), contentAlignment = Alignment.Center) {
            Donut(slices, slice.coerceIn(0, slices.lastIndex), { slice = it }, Modifier.size(232.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        repeat(2) { i ->
            val w by animateDpAsState(if (pager.currentPage == i) 24.dp else 8.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dot")
            Box(Modifier.width(w).height(8.dp).background(if (pager.currentPage == i) c.primary else c.outlineVariant, CircleShape))
        }
    }
}

/** One category of the report: a card with its icon, and a bulky wavy bar, its length against the biggest category. */
@Composable
internal fun CategoryCard(s: CatShare, color: Color, biggest: Long, total: Long, i: Int, n: Int) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 84.dp).background(k.item, seg(i, n)).padding(start = 14.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RoundIcon(s.cat?.let { categoryIcon(it.icon) } ?: R.drawable.ic_category, color, size = 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.cat?.name ?: "No category", style = MaterialTheme.typography.titleMedium, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                Text(Money.format(s.paise), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = c.onSurface, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                WavyBar({ if (biggest == 0L) 0f else s.paise.toFloat() / biggest }, color, Modifier.weight(1f), track = false)
                Text(percent(s.paise, total), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(48.dp))
            }
        }
    }
}

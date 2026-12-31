@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.ui.theme.CherryType
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** One bar slot in the generalized RangeChartCard (Week / Month / Year / All time). */
data class ChartBucket(val shortLabel: String, val caption: String, val minutes: Int)

/**
 * Total, subtitle, and pill-ended vertical bar chart inside `KairoTheme.colors.item`.
 * Supports Week (7d), Month (28–31d), Year (12m), and All time (months/years).
 */
@Composable
fun RangeChartCard(
    label: String,
    total: Int,
    sub: String,
    buckets: List<ChartBucket>,
    goal: Int?,
    picked: Int,
    onPick: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val chartH = 148.dp
    val safePicked = picked.coerceIn(0, (buckets.lastIndex).coerceAtLeast(0))
    val maxVal = (buckets.maxOfOrNull { it.minutes } ?: 0).toFloat()
    val max = maxOf(goal?.times(1.15f) ?: 0f, maxVal, 1f)
    val gap = if (buckets.size <= 12) 6.dp else 2.dp
    val showEndSpace = goal != null && goal > 0

    Surface(
        shape = RoundedCornerShape(FocusCherry.OuterCorner),
        color = KairoTheme.colors.item,
        modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
            Text(
                minText(total),
                style = MaterialTheme.typography.displaySmallEmphasized.copy(
                    fontFamily = CherryType.roundedBoldFont,
                    fontFeatureSettings = "tnum",
                ),
                color = c.onSurface,
            )
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            androidx.compose.foundation.layout.BoxWithConstraints(
                Modifier.fillMaxWidth().padding(top = 20.dp),
            ) {
                val endPad = if (showEndSpace) 38.dp else 0.dp
                val availableW = (maxWidth - endPad).coerceAtLeast(1.dp)
                val maxBarW = 36.dp
                val totalGaps = gap * (buckets.size - 1).coerceAtLeast(0)
                val naturalW = if (buckets.isEmpty()) maxBarW else (availableW - totalGaps) / buckets.size
                val barW = minOf(naturalW, maxBarW).coerceAtLeast(2.dp)

                Column(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(chartH)) {
                        Row(
                            Modifier.fillMaxSize().padding(end = endPad),
                            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.Start),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            buckets.forEachIndexed { i, b ->
                                val h by animateFloatAsState(
                                    (b.minutes / max).coerceIn(0.05f, 1f),
                                    MaterialTheme.motionScheme.slowSpatialSpec(),
                                    label = "rangeBar",
                                )
                                val barColor = when {
                                    b.minutes == 0 -> c.surfaceVariant
                                    i == safePicked || (goal != null && goal > 0 && b.minutes >= goal) -> c.primary
                                    else -> c.secondary.copy(alpha = 0.72f)
                                }
                                Box(
                                    Modifier
                                        .width(barW)
                                        .fillMaxHeight(h)
                                        .background(barColor, CircleShape)
                                        .clickable { onPick(i) }
                                        .semantics { contentDescription = "${b.caption}, ${minText(b.minutes)}" },
                                )
                            }
                        }
                        if (showEndSpace) {
                            val y = chartH * (1 - (goal / max).coerceIn(0f, 1f))
                            val line = c.primary.copy(alpha = 0.7f)
                            Canvas(Modifier.fillMaxWidth().height(1.dp).offset(y = y)) {
                                drawLine(
                                    line,
                                    Offset(0f, 0f),
                                    Offset(size.width - 36.dp.toPx(), 0f),
                                    1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                                )
                            }
                            Text(
                                minShort(goal),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                                color = c.primary,
                                modifier = Modifier.align(Alignment.TopEnd).offset(y = y - 7.dp),
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(end = endPad, top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.Start),
                    ) {
                        buckets.forEachIndexed { i, b ->
                            val show = buckets.size <= 12 || i % 5 == 4 || i == safePicked || i == 0 || i == buckets.lastIndex
                            Text(
                                if (show) b.shortLabel else "",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (i == safePicked) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (i == safePicked) c.primary else c.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(barW),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            val selected = buckets.getOrNull(safePicked)
            if (selected != null) {
                Text(
                    "${selected.caption} · ${minText(selected.minutes)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = c.onSurface,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

/** Tomato-style Focus–Break ratio horizontal bar (40dp tall, 16dp outer / 4dp inner corners). */
@Composable
fun FocusBreakRatioCard(focusMin: Int, breakMin: Int) {
    val c = MaterialTheme.colorScheme
    val total = (focusMin + breakMin).coerceAtLeast(1)
    val focusPct = ((focusMin * 100f) / total).toInt().coerceIn(0, 100)
    val breakPct = 100 - focusPct
    Surface(
        shape = RoundedCornerShape(FocusCherry.OuterCorner),
        color = KairoTheme.colors.item,
        modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Focus–break ratio", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "$focusPct%",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = c.primary,
                )
                Row(
                    Modifier.weight(1f).height(40.dp),
                    horizontalArrangement = Arrangement.spacedBy(FocusCherry.SegmentGap),
                ) {
                    if (focusMin > 0) {
                        Box(
                            Modifier
                                .weight(focusMin.toFloat().coerceAtLeast(1f))
                                .fillMaxHeight()
                                .background(
                                    c.primary,
                                    RoundedCornerShape(
                                        topStart = FocusCherry.OuterCorner,
                                        bottomStart = FocusCherry.OuterCorner,
                                        topEnd = if (breakMin > 0) FocusCherry.InnerCorner else FocusCherry.OuterCorner,
                                        bottomEnd = if (breakMin > 0) FocusCherry.InnerCorner else FocusCherry.OuterCorner,
                                    ),
                                ),
                        )
                    }
                    if (breakMin > 0) {
                        Box(
                            Modifier
                                .weight(breakMin.toFloat().coerceAtLeast(1f))
                                .fillMaxHeight()
                                .background(
                                    c.tertiary,
                                    RoundedCornerShape(
                                        topStart = if (focusMin > 0) FocusCherry.InnerCorner else FocusCherry.OuterCorner,
                                        bottomStart = if (focusMin > 0) FocusCherry.InnerCorner else FocusCherry.OuterCorner,
                                        topEnd = FocusCherry.OuterCorner,
                                        bottomEnd = FocusCherry.OuterCorner,
                                    ),
                                ),
                        )
                    }
                }
                Text(
                    "$breakPct%",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = c.tertiary,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Focus · ${minText(focusMin)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                Text("Break · ${minText(breakMin)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

/** Tomato-style 4×6h Focus breakdown stacked bar (`0–6`, `6–12`, `12–18`, `18–24`). */
@Composable
fun FocusBreakdownCard(quarters: List<Int>) {
    val c = MaterialTheme.colorScheme
    val labels = listOf("0–6", "6–12", "12–18", "18–24")
    val total = quarters.sum().coerceAtLeast(1)
    val ranked = quarters.withIndex().sortedByDescending { it.value }.mapIndexed { rank, iv -> iv.index to rank }.toMap()
    Surface(
        shape = RoundedCornerShape(FocusCherry.OuterCorner),
        color = KairoTheme.colors.item,
        modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Focus breakdown", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Text("Focus durations at different times of the day", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth().height(40.dp),
                horizontalArrangement = Arrangement.spacedBy(FocusCherry.SegmentGap),
            ) {
                quarters.forEachIndexed { i, m ->
                    val w = if (quarters.all { it == 0 }) 1f else (m / total.toFloat()).coerceAtLeast(0.06f)
                    val rank = ranked[i] ?: 3
                    val color = if (m == 0) c.surfaceVariant else c.primary.copy(alpha = (1f - rank * 0.18f).coerceAtLeast(0.35f))
                    val shape = RoundedCornerShape(
                        topStart = if (i == 0) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
                        bottomStart = if (i == 0) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
                        topEnd = if (i == quarters.lastIndex) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
                        bottomEnd = if (i == quarters.lastIndex) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
                    )
                    Box(Modifier.weight(w).fillMaxHeight().background(color, shape))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                quarters.forEachIndexed { i, m ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            minShort(m),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = c.onSurface,
                        )
                        Text(labels[i], style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Tomato-style monthly focus history calendar with streak-connected pill cells. */
@Composable
fun FocusMonthCalendarCard(monthStart: LocalDate, minutesByDate: Map<LocalDate, Int>) {
    val c = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val leadBlanks = monthStart.dayOfWeek.value - 1
    val days = (0 until monthStart.lengthOfMonth()).map { monthStart.plusDays(it.toLong()) }
    val cells: List<LocalDate?> = List(leadBlanks) { null } + days
    val rows = cells.chunked(7)
    var picked by remember(monthStart) { mutableStateOf<LocalDate?>(null) }

    Surface(
        shape = RoundedCornerShape(FocusCherry.OuterCorner),
        color = KairoTheme.colors.item,
        modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                monthStart.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                style = MaterialTheme.typography.titleMedium,
                color = c.onSurface,
            )
            Row(Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                    Text(
                        d,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            rows.forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (idx in 0 until 7) {
                        val date = week.getOrNull(idx)
                        if (date == null) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val mins = minutesByDate[date] ?: 0
                            val active = mins > 0
                            val prevActive = idx > 0 && (week.getOrNull(idx - 1)?.let { (minutesByDate[it] ?: 0) > 0 } == true)
                            val nextActive = idx < 6 && (week.getOrNull(idx + 1)?.let { (minutesByDate[it] ?: 0) > 0 } == true)
                            val isSelected = picked == date
                            val shape = when {
                                isSelected -> CircleShape
                                active -> RoundedCornerShape(
                                    topStart = if (prevActive) FocusCherry.InnerCorner else FocusCherry.OuterCorner,
                                    bottomStart = if (prevActive) FocusCherry.InnerCorner else FocusCherry.OuterCorner,
                                    topEnd = if (nextActive) FocusCherry.InnerCorner else FocusCherry.OuterCorner,
                                    bottomEnd = if (nextActive) FocusCherry.InnerCorner else FocusCherry.OuterCorner,
                                )
                                else -> RoundedCornerShape(FocusCherry.InnerCorner)
                            }
                            val bg = when {
                                isSelected -> c.primary
                                active -> c.primaryContainer
                                date == today -> c.secondaryContainer
                                else -> c.surfaceVariant.copy(alpha = 0.4f)
                            }
                            val fg = when {
                                isSelected -> c.onPrimary
                                active -> c.onPrimaryContainer
                                else -> c.onSurfaceVariant
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .background(bg, shape)
                                    .clickable { picked = if (picked == date) null else date },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${date.dayOfMonth}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = fg,
                                )
                            }
                        }
                    }
                }
            }
            val selected = picked
            if (selected != null) {
                Text(
                    "${dayTitle(selected, today)} · ${minText(minutesByDate[selected] ?: 0)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = c.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** Tomato-style 7-row scrollable focus history heatmap with `Less / More` legend. */
@Composable
fun FocusYearHeatmapCard(minutesByDate: Map<LocalDate, Int>, title: String = "Focus history heatmap") {
    val c = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val start = today.minusDays(364).let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }
    val weeks = mutableListOf<List<LocalDate>>()
    var cur = start
    while (!cur.isAfter(today)) {
        weeks.add((0 until 7).map { cur.plusDays(it.toLong()) })
        cur = cur.plusDays(7)
    }
    val maxMin = (minutesByDate.values.maxOrNull() ?: 0).coerceAtLeast(1)
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val scroll = rememberScrollState(Int.MAX_VALUE)

    LaunchedEffect(Unit) { scroll.scrollTo(scroll.maxValue) }

    Surface(
        shape = RoundedCornerShape(FocusCherry.OuterCorner),
        color = KairoTheme.colors.item,
        modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Row(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                        Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                            Text(d, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = c.onSurfaceVariant)
                        }
                    }
                }
                Row(
                    Modifier.weight(1f).horizontalScroll(scroll),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    weeks.forEach { w ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            w.forEach { d ->
                                val mins = minutesByDate[d] ?: 0
                                val future = d.isAfter(today)
                                val cellColor = when {
                                    future -> c.surfaceVariant.copy(alpha = 0.18f)
                                    mins == 0 -> c.surfaceVariant
                                    else -> c.primary.copy(alpha = (0.35f + 0.65f * (mins / maxMin.toFloat())).coerceIn(0.35f, 1f))
                                }
                                Box(
                                    Modifier
                                        .size(14.dp)
                                        .background(cellColor, if (picked == d) CircleShape else RoundedCornerShape(4.dp))
                                        .clickable(enabled = !future) { picked = if (picked == d) null else d },
                                )
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Less", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(end = 6.dp))
                listOf(0f, 0.4f, 0.65f, 0.85f, 1f).forEach { a ->
                    Box(
                        Modifier
                            .padding(horizontal = 2.dp)
                            .size(14.dp)
                            .background(if (a == 0f) c.surfaceVariant else c.primary.copy(alpha = a), RoundedCornerShape(4.dp)),
                    )
                }
                Text("More", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
            }
            picked?.let { d ->
                Text(
                    "${dayTitle(d, today)} · ${minText(minutesByDate[d] ?: 0)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = c.primary,
                )
            }
        }
    }
}

/** 24-hour focus timing dial inside `KairoTheme.colors.item`. */
@Composable
fun WhenCard(hours: List<Int>, streak: Int, longest: Int) {
    val c = MaterialTheme.colorScheme
    val max = (hours.maxOrNull() ?: 0).coerceAtLeast(1)
    val none = hours.all { it == 0 }
    val best = hours.indexOf(hours.maxOrNull() ?: 0)
    val grow = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(hours) { grow.snapTo(0f); grow.animateTo(1f, spec) }
    val bestText = if (none) "–" else timeOfDay(best * 120).replace(":00", "") + "–" + timeOfDay((best * 120 + 120) % 1440).replace(":00", "")
    Surface(
        shape = RoundedCornerShape(FocusCherry.OuterCorner),
        color = KairoTheme.colors.item,
        modifier = Modifier.widthIn(max = FocusCherry.PaneMaxWidth).fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("When you focus", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(156.dp).semantics { contentDescription = "Most focus $bestText" }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                        val thin = 6.dp.toPx()
                        val thick = 16.dp.toPx()
                        val inset = thick / 2
                        val arc = Size(size.width - thick, size.height - thick)
                        val gap = 6f
                        hours.forEachIndexed { i, m ->
                            val share = m / max.toFloat()
                            val w = if (m == 0) thin else thin + (thick - thin) * share * grow.value
                            val col = if (m == 0) c.surfaceVariant else if (i == best) c.primary else c.secondary.copy(alpha = 0.45f + 0.45f * share)
                            drawArc(
                                col,
                                startAngle = -90f + i * 30f + gap / 2 + 4f,
                                sweepAngle = 30f - gap - 8f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arc,
                                style = Stroke(w, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Text("12 AM", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.align(Alignment.TopCenter).offset(y = (-6).dp))
                    Text("12 PM", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomCenter).offset(y = 6.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Best", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                        Text(bestText, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = c.onSurface, textAlign = TextAlign.Center)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Stat("Streak", if (streak == 1) "1 day" else "$streak days")
                    Stat("Longest", minText(longest))
                }
            }
        }
    }
}

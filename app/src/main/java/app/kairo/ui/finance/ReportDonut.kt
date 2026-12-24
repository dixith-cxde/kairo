package app.kairo.ui.finance

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.data.model.ListColor
import app.kairo.data.money.Money
import app.kairo.ui.common.FitText
import app.kairo.ui.theme.KairoTheme
import kotlin.math.atan2
import kotlin.math.hypot

/** One slice of the donut. */
internal class Slice(val label: String, val paise: Long, val color: Color)

/**
 * One colour per category for the donut and the list under it. A category keeps its own colour;
 * when a bigger one already wears it, it takes the next free one, so the top seven never match.
 */
@Composable
internal fun reportColors(cats: List<CatShare>): List<Color> {
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    val free = listOf(ListColor.Green, ListColor.Amber, ListColor.Pink, ListColor.Teal, ListColor.Coral, ListColor.Violet, ListColor.Indigo).toMutableList()
    return cats.map { s ->
        val own = s.cat?.color
        val use = if (own != null && own in free) own else free.firstOrNull() ?: own
        free.remove(use)
        use?.let(k::accent) ?: c.secondary
    }
}

/** Up to seven categories; the small rest is one grey "Others" slice. */
@Composable
internal fun slices(cats: List<CatShare>, colors: List<Color>): List<Slice> {
    val c = MaterialTheme.colorScheme
    val total = cats.sumOf { it.paise }.coerceAtLeast(1)
    val big = cats.take(7).filter { it.paise * 100 / total >= 3 }
    val rest = cats.drop(big.size)
    val keep = if (rest.size == 1) cats else big
    return keep.mapIndexed { i, s -> Slice(s.cat?.name ?: "No category", s.paise, colors[i]) } +
        if (rest.size > 1) listOf(Slice("Others", rest.sumOf { it.paise }, c.outline)) else emptyList()
}

/** By category as a donut: tap a slice to name it in the middle; the picked one is thicker. */
@Composable
internal fun Donut(slices: List<Slice>, picked: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val total = slices.sumOf { it.paise }.coerceAtLeast(1)
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spec) }
    val lift by animateFloatAsState(picked.toFloat(), MaterialTheme.motionScheme.fastSpatialSpec(), label = "slice")
    // Start angles, clockwise from the top.
    val sweeps = slices.map { it.paise * 360f / total }
    val starts = sweeps.runningFold(0f) { a, s -> a + s }
    val pick = slices.getOrNull(picked)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize()
                .semantics { contentDescription = slices.joinToString { "${it.label} ${Money.format(it.paise)}" } }
                .pointerInput(slices.size, total) {
                    detectTapGestures { p ->
                        val dx = p.x - size.width / 2f; val dy = p.y - size.height / 2f
                        val d = hypot(dx, dy); val r = minOf(size.width, size.height) / 2f
                        if (d > r * 1.1f || d < r * 0.45f) return@detectTapGestures
                        val a = (Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 90f + 360f) % 360f
                        val i = starts.indexOfLast { it <= a }.coerceIn(0, slices.lastIndex)
                        onPick(i)
                    }
                },
        ) {
            val outer = size.minDimension / 2f
            slices.forEachIndexed { i, s ->
                val up = (1f - kotlin.math.abs(lift - i)).coerceIn(0f, 1f)
                val r = outer - 6.dp.toPx() * (1f - up)
                val inner = outer - 40.dp.toPx()
                slice(starts[i] * grow.value - 90f, sweeps[i] * grow.value, inner, r, s.color, alone = slices.size == 1)
            }
        }
        if (pick != null) Column(Modifier.widthIn(max = 124.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(pick.label, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            FitText(Money.format(pick.paise), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = c.onSurface)
            Text(percent(pick.paise, total), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = c.onSurfaceVariant)
        }
    }
}

/** "23%", and "<1%" rather than a misleading 0%. */
internal fun percent(part: Long, total: Long): String {
    if (total <= 0 || part <= 0) return "0%"
    val p = Math.round(part * 100.0 / total)
    return if (p == 0L) "<1%" else "$p%"
}

/** A ring segment with rounded corners: the shape inset by the corner radius, then stroked round. */
private fun DrawScope.slice(start: Float, sweep: Float, inner: Float, outer: Float, color: Color, alone: Boolean) {
    if (sweep <= 0f) return
    if (alone) { drawCircle(color, (inner + outer) / 2, style = Stroke(outer - inner)); return }
    val corner = 6.dp.toPx()
    val gap = 3.dp.toPx()
    fun inset(r: Float) = Math.toDegrees(((gap / 2 + corner) / r).toDouble()).toFloat()
    val o = outer - corner; val n = inner + corner
    val so = (sweep - 2 * inset(o)).coerceAtLeast(0.2f); val sn = (sweep - 2 * inset(n)).coerceAtLeast(0.2f)
    val mid = start + sweep / 2
    val path = Path().apply {
        arcTo(Rect(Offset(center.x, center.y), o), mid - so / 2, so, forceMoveTo = true)
        arcTo(Rect(Offset(center.x, center.y), n), mid + sn / 2, -sn, forceMoveTo = false)
        close()
    }
    drawPath(path, color, style = Fill)
    drawPath(path, color, style = Stroke(corner * 2, join = StrokeJoin.Round))
}

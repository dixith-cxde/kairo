@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import app.kairo.R
import app.kairo.ui.theme.rememberFlexFont
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Height and collapse fraction (0 = tall, 1 = toolbar) of a [CollapsingTopBar], plus its scroll hook. */
class CollapsingHeader(val height: Dp, val fraction: Float, val connection: NestedScrollConnection)

/**
 * design-system "collapse controller": the header shrinks before the list scrolls, grows back only
 * once the list is at its top, and snaps to the nearer end when the finger lifts.
 */
@Composable
fun rememberCollapsingHeader(list: LazyListState, max: Dp = 180.dp): CollapsingHeader =
    rememberCollapsingHeader({ list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 }, list.isScrollInProgress, max)

/** The same header for a plain scrolling Column. */
@Composable
fun rememberCollapsingHeader(scroll: androidx.compose.foundation.ScrollState, max: Dp = 180.dp): CollapsingHeader =
    rememberCollapsingHeader({ scroll.value == 0 }, scroll.isScrollInProgress, max)

/** For any scrolling content: "at the top" is learnt from scroll left over after the content moved. */
@Composable
fun rememberCollapsingHeader(max: Dp = 180.dp): CollapsingHeader {
    val top = remember { booleanArrayOf(true) }
    val inner = rememberCollapsingHeader({ top[0] }, false, max)
    val connection = remember(inner.connection) {
        object : NestedScrollConnection by inner.connection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < 0f) top[0] = false
                if (available.y > 0f) top[0] = true
                return Offset.Zero
            }
        }
    }
    return CollapsingHeader(inner.height, inner.fraction, connection)
}

@Composable
private fun rememberCollapsingHeader(atTop: () -> Boolean, scrolling: Boolean, max: Dp): CollapsingHeader {
    val density = LocalDensity.current
    val min = 64.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val minPx = with(density) { min.toPx() }
    val maxPx = with(density) { max.toPx() }
    val h = remember { Animatable(maxPx) }
    val scope = rememberCoroutineScope()
    val connection = remember(minPx, maxPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                val up = dy < 0 // content moving up: collapse first
                if (!up && !atTop()) return Offset.Zero
                val prev = h.value
                val next = (prev + dy).coerceIn(minPx, maxPx)
                if ((next - prev).roundToInt() != 0) scope.launch { h.snapTo(next) }
                return if (up && prev == minPx) Offset.Zero else Offset(0f, next - prev)
            }
        }
    }
    LaunchedEffect(scrolling) {
        if (!scrolling) {
            val target = if (h.value > (minPx + maxPx) / 2 && atTop()) maxPx else minPx
            if (h.value != target) h.animateTo(target, spring(stiffness = Spring.StiffnessMedium))
        }
    }
    val f = 1f - ((h.value - minPx) / (maxPx - minPx)).coerceIn(0f, 1f)
    return CollapsingHeader(with(density) { h.value.toDp() }, f, connection)
}

/**
 * The header of every pushed page: a big bold title bottom-left that shrinks into a 64dp toolbar
 * beside the back button. The background fills in (surfaceContainerHigh) by half collapse. Long
 * titles narrow with the font's width axis (down to 78) instead of cutting off.
 */
@Composable
fun CollapsingTopBar(
    title: String,
    header: CollapsingHeader,
    onBack: () -> Unit,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = MaterialTheme.colorScheme
    val f = header.fraction
    Box(
        Modifier.fillMaxWidth().height(header.height).zIndex(5f)
            .background(c.surfaceContainerHigh.copy(alpha = (f * 2f).coerceIn(0f, 1f))),
    ) {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            FilledIconButton(
                onClick = onBack, shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = c.surfaceContainerLow, contentColor = c.onSurface),
                modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 12.dp).zIndex(1f),
            ) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") }
            Row(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 8.dp), content = actions)
            TitleBlock(title, subtitle, f)
        }
    }
}

@Composable
private fun TitleBlock(title: String, subtitle: String?, f: Float) {
    val c = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.headlineMedium
    val start = lerp(20.dp, 68.dp, f)
    val end = 24.dp
    val size = style.fontSize * androidx.compose.ui.util.lerp(1.2f, 0.8f, f)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val avail = with(density) { (maxWidth - start - end).coerceAtLeast(0.dp).roundToPx() }
        val probe = style.copy(fontSize = size, lineHeight = size * 1.1f, fontWeight = FontWeight.Bold)
        val natural = remember(title, size) { measurer.measure(AnnotatedString(title), probe, maxLines = 1, softWrap = false).size.width }
        val axis = if (avail in 1 until natural) (100f * avail / natural).coerceIn(78f, 100f).roundToInt().toFloat() else 100f
        val font = rememberFlexFont(700, axis)
        Box(
            Modifier.align(BiasAlignment(-1f, androidx.compose.ui.util.lerp(1f, -1f, f)))
                .height(lerp(88.dp, 64.dp, f)).fillMaxWidth().padding(start = start, end = end),
        ) {
            Column(Modifier.align(Alignment.CenterStart)) {
                Text(title, style = probe.copy(fontFamily = font), color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrEmpty()) Text(
                    subtitle, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(1f - f),
                )
            }
        }
    }
}

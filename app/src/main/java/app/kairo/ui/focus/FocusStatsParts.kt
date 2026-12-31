@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusSessionEntity
import app.kairo.focus.OUT_DONE
import app.kairo.focus.OUT_GAVE_UP
import app.kairo.ui.common.PillChip
import app.kairo.ui.common.pressBounce
import app.kairo.ui.theme.CherryType

/** Tomato-style 20dp rounded stat tile supporting tonal container tints (defaults to surfaceBright). */
@Composable
fun Tile(
    icon: Int,
    tint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = app.kairo.ui.theme.KairoTheme.colors.item,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        shape = RoundedCornerShape(FocusCherry.StatCorner),
        color = containerColor,
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = CherryType.roundedBoldFont,
                    fontFeatureSettings = "tnum",
                ),
                color = contentColor,
                maxLines = 1,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.8f),
                maxLines = 2,
            )
        }
    }
}

/** Tomato-style 40dp horizontal stacked bar (16dp outer corners, 4dp inner corners, 2dp gap). */
@Composable
fun StackedItemBar(weights: List<Float>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val total = weights.sum().coerceAtLeast(1f)
    val palette = listOf(c.primary, c.tertiary, c.secondary, c.primary.copy(alpha = 0.65f), c.tertiary.copy(alpha = 0.65f), c.secondary.copy(alpha = 0.65f))
    Row(
        modifier = modifier.height(40.dp),
        horizontalArrangement = Arrangement.spacedBy(FocusCherry.SegmentGap),
    ) {
        weights.forEachIndexed { i, w ->
            val share = (w / total).coerceAtLeast(0.03f)
            val shape = RoundedCornerShape(
                topStart = if (i == 0) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
                bottomStart = if (i == 0) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
                topEnd = if (i == weights.lastIndex) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
                bottomEnd = if (i == weights.lastIndex) FocusCherry.OuterCorner else FocusCherry.InnerCorner,
            )
            Box(
                Modifier
                    .weight(share)
                    .fillMaxHeight()
                    .background(palette[i % palette.size], shape),
            )
        }
    }
}

/** By item row: Tomato segmented card (`16/4dp`, `2dp` gap, `32dp` selected/pressed morph). */
@Composable
fun ItemBar(item: FocusItem, min: Int, n: Int, share: Float, i: Int, count: Int, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val k = app.kairo.ui.theme.KairoTheme.colors
    SegmentedListItem(
        modifier = Modifier.pressBounce(),
        selected = on,
        onClick = onClick,
        shapes = FocusCherry.segmentedListShapes(i, count),
        colors = ListItemDefaults.segmentedColors(
            containerColor = k.item,
            selectedContainerColor = c.primaryContainer,
            selectedContentColor = c.onPrimaryContainer,
        ),
        leadingContent = { ItemTile(item) },
        supportingContent = {
            LinearWavyProgressIndicator(
                progress = { share },
                color = if (on) c.onPrimaryContainer else c.primary,
                trackColor = if (on) k.item.copy(alpha = 0.4f) else c.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(minShort(min), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
                Text(if (n == 1) "1 session" else "$n sessions", style = MaterialTheme.typography.labelSmall)
            }
        },
    ) { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (i < count - 1) Spacer(Modifier.height(FocusCherry.SegmentGap))
}

/** The history filter, with × to show all. */
@Composable
fun FilterChipRow(item: FocusItem, onClear: () -> Unit) {
    PillChip(
        selected = false,
        opens = true,
        onClick = onClear,
        label = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(item.icon), null, Modifier.size(18.dp)) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_close), "Show all", Modifier.size(18.dp)) },
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
    )
}

/** One past session: segmented row on KairoTheme.colors.item. */
@Composable
fun SessionRow(item: FocusItem, x: FocusSessionEntity, i: Int, n: Int, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    SegmentedListItem(
        modifier = Modifier.pressBounce(),
        onClick = onClick,
        shapes = FocusCherry.segmentedListShapes(i, n),
        colors = ListItemDefaults.segmentedColors(containerColor = app.kairo.ui.theme.KairoTheme.colors.item),
        leadingContent = { ItemTile(item) },
        supportingContent = { Text(sessionMeta(x), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            Text(
                outcomeText(x),
                style = MaterialTheme.typography.labelMedium,
                color = when (x.outcome) {
                    OUT_DONE -> c.primary
                    OUT_GAVE_UP -> c.error
                    else -> c.tertiary
                },
            )
        },
    ) { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

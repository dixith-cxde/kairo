@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import app.kairo.ui.common.PillChip
import app.kairo.ui.common.pressBounce
import app.kairo.ui.shapes.Segmented

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusSessionEntity
import app.kairo.focus.OUT_DONE
import app.kairo.focus.OUT_GAVE_UP
import app.kairo.ui.common.selectableRowColors
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** A small number tile (canvas .ztile). */
@Composable
fun Tile(icon: Int, tint: Color, value: String, label: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = KairoTheme.colors.item, modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(22.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), color = c.onSurface, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, maxLines = 2)
        }
    }
}

/** By item: the item, a wavy bar of its share, time and sessions. Selected = the history is filtered to it. */
@Composable
fun ItemBar(item: FocusItem, min: Int, n: Int, share: Float, i: Int, count: Int, on: Boolean, onClick: () -> Unit) {
    SegmentedListItem(modifier = Modifier.pressBounce(), 
        selected = on, onClick = onClick, shapes = Segmented.shapes(i, count), colors = selectableRowColors(),
        leadingContent = { ItemTile(item) },
        supportingContent = { LinearWavyProgressIndicator(progress = { share }, color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(minShort(min), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
                Text(if (n == 1) "1 session" else "$n sessions", style = MaterialTheme.typography.labelSmall)
            }
        },
    ) { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (i < count - 1) androidx.compose.foundation.layout.Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
}

/** The history filter, with × to show all. */
@Composable
fun FilterChipRow(item: FocusItem, onClear: () -> Unit) {
    PillChip(selected = false, opens = true, onClick = onClear, label = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(item.icon), null, Modifier.size(18.dp)) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_close), "Show all", Modifier.size(18.dp)) },
        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
}

/** One past session: item, times, and how it ended. */
@Composable
fun SessionRow(item: FocusItem, x: FocusSessionEntity, i: Int, n: Int, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    SegmentedListItem(modifier = Modifier.pressBounce(), 
        onClick = onClick, shapes = Segmented.shapes(i, n), colors = ListItemDefaults.segmentedColors(containerColor = KairoTheme.colors.item),
        leadingContent = { ItemTile(item) },
        supportingContent = { Text(sessionMeta(x), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            Text(outcomeText(x), style = MaterialTheme.typography.labelMedium,
                color = when (x.outcome) { OUT_DONE -> c.primary; OUT_GAVE_UP -> c.error; else -> c.onSurfaceVariant })
        },
    ) { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

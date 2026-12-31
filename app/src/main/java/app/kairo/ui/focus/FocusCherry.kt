@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Cherry design tokens scoped to the Focus tab, its running screen, sheets, and Focus stats.
 * Mirrors Tomato's spacing, corner hierarchy, and surface contrast without copying its code or colors.
 */
internal object FocusCherry {
    val OuterCorner = 16.dp
    val InnerCorner = 4.dp
    val StatCorner = 20.dp
    val SheetCorner = 28.dp
    val MorphCorner = 32.dp
    val SegmentGap = 2.dp
    val ActionOuter = 24.dp
    val ActionInner = 8.dp
    val ScreenPad = 16.dp
    val PaneMaxWidth = 600.dp
    val RingMaxSize = 340.dp

    fun segmentShape(index: Int, count: Int, outer: Dp = OuterCorner, inner: Dp = InnerCorner): RoundedCornerShape =
        when {
            count <= 1 -> RoundedCornerShape(outer)
            index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
            index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
            else -> RoundedCornerShape(inner)
        }

    @Composable
    fun segmentedListShapes(index: Int, count: Int): ListItemShapes {
        val base = segmentShape(index, count)
        val pressed = RoundedCornerShape(MorphCorner)
        val focused = RoundedCornerShape(OuterCorner)
        return ListItemDefaults.shapes(
            shape = base,
            selectedShape = pressed,
            pressedShape = pressed,
            focusedShape = focused,
            hoveredShape = RoundedCornerShape(SheetCorner),
            draggedShape = pressed,
        )
    }

    val sheetShape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner)
}

/** Grouped segmented card on surfaceBright with Tomato-matching 16dp outer / 4dp inner / 2dp gap. */
@Composable
internal fun FocusCardItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceBright,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = if (index < count - 1) FocusCherry.SegmentGap else 0.dp)
            .clip(FocusCherry.segmentShape(index, count))
            .background(color)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = content,
    )
}

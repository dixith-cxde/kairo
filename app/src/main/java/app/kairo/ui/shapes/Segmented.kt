package app.kairo.ui.shapes

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Grouped rows and cards (design-system shape.md §3): the group reads as one block, 24dp outer
 * corners (16dp for card groups), 8dp inner corners between items, 2–4dp apart.
 */
object Segmented {
    val Outer = 24.dp
    val CardOuter = 16.dp
    val Inner = 8.dp
    val Gap = 3.dp

    fun shape(index: Int, count: Int, outer: Dp = Outer, inner: Dp = Inner): RoundedCornerShape = when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(outer, outer, inner, inner)
        index == count - 1 -> RoundedCornerShape(inner, inner, outer, outer)
        else -> RoundedCornerShape(inner)
    }

    /** Grid: only the grid's four outer corners are round; a short last row still closes each column. */
    fun gridShape(index: Int, count: Int, columns: Int, outer: Dp = CardOuter, inner: Dp = Inner): RoundedCornerShape {
        if (count <= 1 || columns <= 0) return RoundedCornerShape(outer)
        val col = index % columns
        val top = index < columns
        val bottom = index + columns >= count
        val left = col == 0
        val right = col == columns - 1 || index == count - 1 && top
        return RoundedCornerShape(
            topStart = if (top && left) outer else inner, topEnd = if (top && right) outer else inner,
            bottomStart = if (bottom && left) outer else inner, bottomEnd = if (bottom && right) outer else inner,
        )
    }

    /** For M3 SegmentedListItem: the group shape, rounding fully while pressed or selected. */
    @Composable
    fun shapes(index: Int, count: Int): ListItemShapes {
        val seg = shape(index, count)
        val full = RoundedCornerShape(Outer)
        return ListItemDefaults.shapes(shape = seg, selectedShape = full, pressedShape = full, focusedShape = seg, hoveredShape = seg, draggedShape = full)
    }
}

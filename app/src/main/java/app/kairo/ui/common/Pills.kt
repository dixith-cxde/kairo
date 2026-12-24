@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.common

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuGroupShapes
import androidx.compose.material3.MenuItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.kairo.ui.theme.KairoTheme

/*
 * Owner, 2026-12-24: everything smaller than a card is fully round (chips, dropdowns, small tiles,
 * extended FABs), roomier and filled, to sit with the connected button groups.
 */

/** The height of a chip: taller than M3's 32dp, so it reads as a bubble. */
val PillHeight = 40.dp

/**
 * Kairo's one chip: the M3 [FilterChip] as a full 40dp pill, filled with the group grey, solid
 * primary when [selected], with a press bounce. [opens]: tapping opens or removes something instead of
 * switching the chip on, so it is an M3 [AssistChip], which screen readers call a button, not a checkbox.
 * It is drawn 40dp high; Compose itself takes touches from 48dp around it.
 */
@Composable
fun PillChip(
    selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null, opens: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    if (opens) {
        val icon = if (selected) c.onPrimary else c.onSurfaceVariant
        AssistChip(
            onClick = onClick, label = label, modifier = modifier.height(PillHeight).pressBounce(0.94f),
            leadingIcon = leadingIcon, trailingIcon = trailingIcon, shape = CircleShape, border = null,
            colors = AssistChipDefaults.assistChipColors(
                containerColor = if (selected) c.primary else KairoTheme.colors.chip, labelColor = if (selected) c.onPrimary else c.onSurface,
                leadingIconContentColor = icon, trailingIconContentColor = icon,
            ),
        )
        return
    }
    FilterChip(
        selected = selected, onClick = onClick, label = label, modifier = modifier.height(PillHeight).pressBounce(0.94f),
        leadingIcon = leadingIcon, trailingIcon = trailingIcon, shape = CircleShape, border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = KairoTheme.colors.chip, labelColor = c.onSurface, iconColor = c.onSurfaceVariant,
            selectedContainerColor = c.primary, selectedLabelColor = c.onPrimary,
            selectedLeadingIconColor = c.onPrimary, selectedTrailingIconColor = c.onPrimary,
        ),
    )
}

/** Dropdown menus: a 28dp bubble whose items are full pills (28 minus the menu's own padding). */
object PillMenu {
    val group = MenuGroupShapes(RoundedCornerShape(28.dp), RoundedCornerShape(28.dp))
    val items = MenuItemShapes(CircleShape, CircleShape)
    val item = CircleShape
}

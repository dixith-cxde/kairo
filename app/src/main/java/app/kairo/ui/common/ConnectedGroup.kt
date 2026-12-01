@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kairo.ui.theme.KairoTheme

/** Kairo's group colours: chip grey, the picked one solid primary (canvas .cg). */
@Composable
fun groupColors(): ToggleButtonColors = ToggleButtonDefaults.colors(
    containerColor = KairoTheme.colors.chip, contentColor = MaterialTheme.colorScheme.onSurface,
    checkedContainerColor = MaterialTheme.colorScheme.primary, checkedContentColor = MaterialTheme.colorScheme.onPrimary,
)

/**
 * The one M3 Expressive connected button group in Kairo, built on the real [ButtonGroup]:
 * - pressing a button springs it wider and squeezes its neighbours ([ButtonGroupScope.animateWidth]),
 *   whether it is picked or not;
 * - its corners morph on the motion scheme (connected shapes: inner corners 8dp → fully round when
 *   pressed or checked).
 * Use it for every row of choices instead of a Row of ToggleButtons (owner, 2026-12-01).
 * [isOn] allows several at once (weekday toggles); [weight] shares the width (by label length, say).
 */
@Composable
fun <T> ExpressiveGroup(
    options: List<T>,
    isOn: (T) -> Boolean,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    weight: (T) -> Float = { 1f },
    colors: ToggleButtonColors = groupColors(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp),
    role: Role = Role.RadioButton,
    itemModifier: (T) -> Modifier = { Modifier },
    content: @Composable RowScope.(option: T, on: Boolean) -> Unit,
) {
    ButtonGroup(
        overflowIndicator = {},
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { i, o ->
            customItem(
                buttonGroupContent = {
                    val interaction = remember { MutableInteractionSource() }
                    val on = isOn(o)
                    ToggleButton(
                        checked = on,
                        onCheckedChange = { onPick(o) },
                        enabled = enabled,
                        interactionSource = interaction,
                        shapes = when {
                            options.size == 1 -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            i == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            i == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        colors = colors,
                        contentPadding = contentPadding,
                        modifier = Modifier.weight(weight(o)).animateWidth(interaction).height(height)
                            .semantics { this.role = role }.then(itemModifier(o)),
                    ) { content(o, on) }
                },
                menuContent = {},
            )
        }
    }
}

/** Single choice with a text label (and optional icon): the common case of [ExpressiveGroup]. */
@Composable
fun <T> ConnectedGroup(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    icon: ((T) -> Int)? = null,
    enabled: Boolean = true,
    onPick: (T) -> Unit,
) {
    val many = options.size >= 4
    ExpressiveGroup(
        options, { it == selected }, onPick, modifier, enabled,
        // 4+ options: share the width by label length so "Upcoming" fits beside "All".
        weight = { if (many) label(it).length + 4f else 1f },
        contentPadding = PaddingValues(horizontal = if (many) 6.dp else 12.dp),
    ) { o, _ ->
        icon?.let { Icon(painterResource(it(o)), null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)) }
        FitText(label(o))
    }
}

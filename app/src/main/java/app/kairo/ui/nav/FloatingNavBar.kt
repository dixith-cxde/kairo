@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.nav

import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.kairo.ui.shapes.SmoothCornerShape
import app.kairo.ui.theme.Motion
import androidx.compose.runtime.getValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.roundToInt
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.ui.onboarding.tourTarget
import app.kairo.navigation.Tab
import app.kairo.ui.theme.KairoTheme

// design-system navigation-and-chrome.md: FloatingNavBarContainer + CustomNavigationBarItem.
private val BarHeight = 90.dp     // with labels
private val BarRadius = 32.dp     // R, smooth corners
private val Fab = 56.dp
private val FabCorner = 16.dp
private val FabMenu = 56.dp

/** Bottom padding a root-tab list needs to scroll clear of the floating bar (bar + inset + 30dp). */
val NavBarClearance = BarHeight + 30.dp

/**
 * The floating bottom bar: a squircle surfaceContainer card across the screen (14dp gutters with
 * 3-button nav, else the inset), 90dp tall, five tabs with icon + label and a bouncy pill
 * indicator. The create (+) FAB floats 16dp above its right end and opens Kairo's create menu.
 */
@Composable
fun FloatingNavBar(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    collapsed: Boolean,
    modifier: Modifier = Modifier,
    menu: @Composable FloatingActionButtonMenuScope.() -> Unit,
) {
    val k = KairoTheme.colors
    val density = androidx.compose.ui.platform.LocalDensity.current
    val insets = androidx.compose.foundation.layout.WindowInsets.navigationBars
    val inset = with(density) { insets.getBottom(density).toDp() }.coerceIn(0.dp, 96.dp)
    val gutter = if (inset > 30.dp) 14.dp else inset.coerceAtLeast(8.dp)
    Box(modifier.fillMaxWidth()) {
        // Bottom fade (design-system 1.9): lists fade out under the floating bar.
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(inset + BarHeight + 16.dp)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.2f to Color.Transparent, 0.8f to k.bg, 1f to k.bg)),
        )
        Box(Modifier.align(Alignment.BottomEnd).padding(end = gutter + 4.dp, bottom = inset + BarHeight + 16.dp)) {
            CreateButton(open = menuOpen, onClick = { onMenu(!menuOpen) }, menu = menu)
        }
        val shape = SmoothCornerShape(BarRadius)
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = inset, start = gutter, end = gutter)
                .fillMaxWidth()
                .height(BarHeight)
                .tourTarget("nav", BarRadius)
                .graphicsLayer { this.shape = shape; clip = true; shadowElevation = 3.dp.toPx() }
                .background(k.navBg)
                .padding(horizontal = 10.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { tab -> NavItem(tab, tab == selected) { onSelect(tab) } }
        }
    }
}

/** CustomNavigationBarItem: 56×32 pill (secondaryContainer) that springs in, icon pops to 1.1. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val iconColor by animateColorAsState(if (selected) c.primary else c.onSurfaceVariant, tween(150), label = "navIcon")
    val textColor by animateColorAsState(if (selected) c.primary else c.onSurfaceVariant, tween(150), label = "navText")
    val scale by animateFloatAsState(if (selected) 1.1f else 1f, Motion.bouncy(), label = "navScale")
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            // No ripple (design-system) and no vibration on tab change (owner, 2026-11-30).
            .selectable(selected = selected, role = Role.Tab, onClick = onClick, interactionSource = remember { MutableInteractionSource() }, indication = null)
            .semantics { contentDescription = tab.label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(64.dp, 32.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter = fadeIn(tween(100)) + scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)),
                exit = fadeOut(tween(100)) + scaleOut(tween(100, easing = Motion.EaseInQuart)),
            ) {
                Box(Modifier.fillMaxSize().padding(horizontal = 4.dp).background(c.secondaryContainer, RoundedCornerShape(16.dp)))
            }
            Icon(
                painterResource(if (selected) tab.selectedIcon else tab.icon), null, tint = iconColor,
                modifier = Modifier.size(24.dp).graphicsLayer { scaleX = scale; scaleY = scale },
            )
        }
        Text(
            tab.label, maxLines = 1,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
            color = textColor, modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics { },
        )
    }
}

/**
 * Solid primary, bold plus (Kairo). It is the button of the real M3 Expressive FAB menu, so the menu
 * items rise from it. The menu reports only the button's size to the row, so opening it doesn't
 * shift the centred group.
 */
@Composable
private fun CreateButton(open: Boolean, onClick: () -> Unit, menu: @Composable FloatingActionButtonMenuScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val rest = Fab
    val side by animateDpAsState(if (open) FabMenu else rest, motion.fastSpatialSpec(), label = "fabSide")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        when { open -> FabMenu / 2; pressed -> 12.dp; else -> FabCorner },
        motion.fastSpatialSpec(), label = "fabCorner",
    )
    val turn by animateFloatAsState(if (open) 90f else 0f, motion.defaultSpatialSpec(), label = "fabTurn")
    val slot = rest // the row always reserves the resting size
    Box(
        Modifier.layout { m, _ ->
            val p = m.measure(Constraints())
            val s = slot.roundToPx()
            // Bottom-right of the menu (where its button sits) lines up with the slot's bottom-right.
            // FloatingActionButtonMenu pads its button by 16dp at the end and bottom; cancel that.
            val extra = (side.roundToPx() - s) / 2 + 16.dp.roundToPx()
            layout(s, s) { p.place(s - p.width + extra, s - p.height + extra) }
        },
    ) {
        FloatingActionButtonMenu(
            expanded = open,
            button = {
                val shape = RoundedCornerShape(corner)
                FloatingActionButton(
                    onClick = onClick,
                    shape = shape,
                    containerColor = c.primary,
                    contentColor = c.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                    interactionSource = interaction,
                    modifier = Modifier.size(side).tourTarget("add", corner).floatShadow(shape, KairoTheme.colors.floatShadow),
                ) {
                    Icon(
                        painterResource(if (open) R.drawable.ic_close else R.drawable.ic_add_bold),
                        contentDescription = if (open) "Close create menu" else "Create",
                        modifier = Modifier.size(if (open) 20.dp else 28.dp).graphicsLayer { rotationZ = if (open) turn - 90f else turn },
                    )
                }
            },
            content = menu,
        )
    }
}

/** Canvas shadow under floating things. */
internal fun Modifier.floatShadow(shape: Shape, color: Color): Modifier =
    dropShadow(shape, Shadow(radius = 8.dp, color = color, offset = DpOffset(0.dp, 3.dp)))

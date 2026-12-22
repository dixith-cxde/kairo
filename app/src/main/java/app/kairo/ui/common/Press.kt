@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.kairo.R

/** design-system press scale: shrinks to [pressed] while held and springs back with a bounce. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.96f): Modifier {
    val down by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (down) pressed else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press",
    )
    return graphicsLayer { scaleX = s; scaleY = s }
}

/**
 * design-system "expressive check" (extensions §1), Kairo's version: unchecked is a 26dp rounded
 * square ringed in the priority colour; checking pops a primary Cookie-9 in with a bouncy spring
 * and a little turn, and the tick scales up on it. Haptics stay with the caller (rule 9).
 */
@Composable
fun ExpressiveCheck(checked: Boolean, onToggle: () -> Unit, ring: Color, modifier: Modifier = Modifier, label: String? = null) {
    val c = MaterialTheme.colorScheme
    val p by animateFloatAsState(
        if (checked) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "check",
    )
    val cookie = MaterialShapes.Cookie9Sided.toShape()
    val box = RoundedCornerShape(8.dp)
    Box(
        modifier.size(48.dp).clip(RoundedCornerShape(24.dp))
            .toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(24.dp).graphicsLayer { alpha = (1f - p).coerceIn(0f, 1f) }.border(2.dp, ring, box))
        Box(
            Modifier.size(30.dp).graphicsLayer {
                scaleX = p; scaleY = p; alpha = p.coerceIn(0f, 1f); rotationZ = 40f * (1f - p)
            }.background(c.primary, cookie),
        )
        Icon(
            painterResource(R.drawable.ic_check), label, tint = c.onPrimary,
            modifier = Modifier.size(18.dp).graphicsLayer { scaleX = p; scaleY = p; alpha = p.coerceIn(0f, 1f) },
        )
    }
}

/**
 * Press scale for anything clickable, without sharing its interaction source: watches the finger
 * in the initial pass (consumes nothing), so clicks, long-presses and swipes still work.
 */
fun Modifier.pressBounce(pressed: Float = 0.96f): Modifier = composed {
    var down by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val s by animateFloatAsState(
        if (down) pressed else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "bounce",
    )
    graphicsLayer { scaleX = s; scaleY = s }.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            down = true
            do {
                val e = awaitPointerEvent(PointerEventPass.Initial)
            } while (e.changes.any { it.pressed })
            down = false
        }
    }
}

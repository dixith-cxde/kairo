package app.kairo.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import app.kairo.R

/**
 * The launch logo (owner, 2026-12-04; redone 2026-12-22): the hand-written mark is drawn left to
 * right like a pen stroke, white on dark and black on light, no circle, on the same dark gray as the launch window, then fades
 * into the app. Drawn by the app, not the system splash, which Funtouch OS (Android 12) never showed.
 * Swallows taps while it is up. [onGone] runs once it has fully faded (at once when there is no
 * splash): sheets are their own windows and would draw above it, so widget actions wait for this.
 */
@Composable
fun LogoSplash(coldStart: Boolean, onGone: () -> Unit = {}) {
    val motion = MaterialTheme.motionScheme
    val ms = androidx.compose.ui.res.integerResource(R.integer.splash_ms).toLong()
    // Not on rotation; the second starts when the logo is first on screen, not at launch.
    var visible by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(coldStart) }
    LaunchedEffect(Unit) { if (visible) { kotlinx.coroutines.delay(ms); visible = false } }
    val shown = remember { MutableTransitionState(visible) }
    shown.targetState = visible
    val gone = !shown.currentState && shown.isIdle
    LaunchedEffect(gone) { if (gone) onGone() }
    AnimatedVisibility(shown, enter = EnterTransition.None, exit = fadeOut(motion.defaultEffectsSpec())) {
        // Owner, 2026-12-22: no circle; the mark alone, white on dark and black on light, written
        // left to right like a pen stroke (a soft-edged reveal across the mark's own width).
        val dark = androidx.compose.foundation.isSystemInDarkTheme()
        val pen = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(Unit) { pen.animateTo(1f, androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
        Box(
            Modifier.fillMaxSize().background(colorResource(R.color.kairo_bg))
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            Image(
                androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground), contentDescription = "Kairo",
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(if (dark) Color.White else Color.Black),
                modifier = Modifier.size(240.dp)
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        // The mark spans x 24.73–83.53 of its 108 canvas. Sweep the feathered edge
                        // from 24 (fully hidden) to 85 + soft (opaque edge past the rightmost tip).
                        val markStart = size.width * (24f / 108f)
                        val markEnd = size.width * (85f / 108f)
                        val soft = 10.dp.toPx()
                        val lead = markStart + (markEnd + soft - markStart) * pen.value
                        drawRect(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(Color.Black, Color.Transparent),
                                startX = lead - soft,
                                endX = lead,
                            ),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    },
            )
        }
    }
}

package app.kairo.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import app.kairo.R

/**
 * The launch logo (owner, 2026-12-04): the cat mark on its gray icon circle pops in, turns upright
 * and blinks (res/drawable/splash_logo.xml), on the same dark gray as the launch window, then fades
 * into the app. Drawn by the app, not the system splash, which Funtouch OS (Android 12) never showed.
 * Swallows taps while it is up. [onGone] runs once it has fully faded (at once when there is no
 * splash): sheets are their own windows and would draw above it, so widget actions wait for this.
 */
@OptIn(ExperimentalAnimationGraphicsApi::class)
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
        val logo = AnimatedImageVector.animatedVectorResource(R.drawable.splash_logo)
        var play by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { play = true }
        Box(
            Modifier.fillMaxSize().background(colorResource(R.color.kairo_bg))
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            // Same proportions as the launcher icon: the mark's 108dp canvas, its 72dp circle.
            Box(Modifier.size(160.dp).background(Color(0xFFD6D6D6), CircleShape))
            Image(rememberAnimatedVectorPainter(logo, atEnd = play), contentDescription = "Kairo", modifier = Modifier.size(240.dp))
        }
    }
}

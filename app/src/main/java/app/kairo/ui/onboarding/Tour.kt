@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.kairo.R
import kotlinx.coroutines.delay

// Spotlight tour (Stash HomeTour pattern): a hole in a scrim over one control, a primary ring
// around it, and a card with what it does. The hole glides between targets on the spatial spring.

/** Where the tour's targets are on screen (window coordinates), recorded by [tourTarget]. */
object TourTargets {
    val rects = mutableStateMapOf<String, Pair<Rect, Float>>() // rect, corner radius px
}

object TourTargetScope {
    @Composable fun Modifier.target(id: String, cornerRadius: Dp) = tourTarget(id, cornerRadius)
}

/** Records this element's bounds for the tour while it's on screen; forgets them when it leaves. */
@Composable
fun Modifier.tourTarget(id: String, cornerRadius: Dp): Modifier {
    val width = LocalWindowInfo.current.containerSize.width
    val r = with(LocalDensity.current) { cornerRadius.toPx() }
    DisposableEffect(id) { onDispose { TourTargets.rects.remove(id) } }
    return onGloballyPositioned { lc ->
        val b = lc.boundsInWindow()
        if (b.width > 0 && b.left >= 0f && b.right <= width + 1f) TourTargets.rects[id] = b to r
    }
}

/** The spotlight tour for one tab ([tourSteps]); [onDone] when finished or skipped. */
@Composable
fun TourOverlay(tab: app.kairo.navigation.Tab, onDone: () -> Unit) {
    val steps = remember(tab) { tourSteps(tab) }
    var step by remember(tab) { mutableIntStateOf(0) }
    val s = steps[step]
    val c = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val target = s.id?.let { TourTargets.rects[it] }
    // A control may need a frame or two to be laid out; skip it only if it never shows up.
    if (s.id != null && target == null) {
        LaunchedEffect(s.id) { delay(400); if (step < steps.lastIndex) step++ else onDone() }
        return
    }
    // Even breathing room around every control; the hole's corners are the control's + this (concentric).
    val pad = with(density) { 8.dp.toPx() }
    BackHandler { onDone() }
    CompositionLocalProvider(LocalContentColor provides c.onSurface) {
        BoxWithConstraints(
            Modifier.fillMaxSize()
                // Blocks taps on the app underneath while the tour is up.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            val screenW = with(density) { maxWidth.toPx() }
            val screenH = with(density) { maxHeight.toPx() }
            // No target: the hole shrinks to a point in the middle and the card centres.
            val rect = target?.first?.inflate(pad) ?: Rect(Offset(screenW / 2, screenH / 2), 0f)
            val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            val l by animateFloatAsState(rect.left, spec, label = "l"); val t by animateFloatAsState(rect.top, spec, label = "t")
            val r by animateFloatAsState(rect.right, spec, label = "r"); val b by animateFloatAsState(rect.bottom, spec, label = "b")
            val rad by animateFloatAsState((target?.second ?: 0f) + pad, spec, label = "rad")
            val scrim = Color.Black.copy(alpha = 0.6f)
            val ring = c.primary
            Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                drawRect(scrim)
                if (r - l > 1f) {
                    drawRoundRect(Color.Transparent, Offset(l, t), Size(r - l, b - t), CornerRadius(rad), blendMode = BlendMode.Clear)
                    // The ring sits just outside the hole (its stroke centred half a width out), so it
                    // never covers the control; its corners stay concentric with the hole's.
                    val sw = 3.dp.toPx(); val h = sw / 2
                    drawRoundRect(ring, Offset(l - h, t - h), Size(r - l + sw, b - t + sw), CornerRadius(rad + h), style = Stroke(sw))
                }
            }
            val below = target != null && rect.center.y < screenH / 2
            val yPx = when {
                target == null -> screenH / 2
                below -> rect.bottom + with(density) { 20.dp.toPx() }
                else -> rect.top - with(density) { 20.dp.toPx() }
            }
            val fxIn = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val fxOut = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                step, transitionSpec = { fadeIn(fxIn) togetherWith fadeOut(fxOut) }, label = "tip",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .offset { IntOffset(0, yPx.toInt()) }
                    // Above the target: the card's bottom sits on yPx; centred: its middle does.
                    .graphicsLayer { translationY = if (below) 0f else if (target == null) -size.height / 2 else -size.height },
            ) { i -> TourCard(steps, i, onNext = { if (i < steps.lastIndex) step++ else onDone() }, onSkip = onDone) }
        }
    }
}

@Composable
private fun TourCard(steps: List<Step>, i: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val st = steps[i]
    val lastStep = i == steps.lastIndex
    Column(
        Modifier.fillMaxWidth().background(c.surfaceContainerHigh, RoundedCornerShape(28.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(c.primaryContainer, MaterialShapes.Cookie6Sided.toShape()), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Icon(painterResource(st.icon), null, tint = c.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
            Text(st.title, style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f))
            Text("${i + 1} of ${steps.size}", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        }
        Text(st.body, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            if (!lastStep) TextButton(onClick = onSkip, shapes = ButtonDefaults.shapes()) { Text("Skip tour") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onNext, shapes = ButtonDefaults.shapes()) { Text(if (lastStep) "Done" else "Next") }
        }
    }
}

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.R
import app.kairo.ui.common.slowSpin

/** Clock styles (settings "Clock", and the icon group on the running page). */
enum class ClockView(val label: String, val icon: Int) {
    Ring("Ring", R.drawable.ic_donut_large), Liquid("Liquid", R.drawable.hi_water_drop), Minimal("Minimal", R.drawable.ic_123);
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: Ring }
}

/** What every clock shows: the phase, the time left, and when it ends. [left] is the share of time left (1 → 0). */
data class ClockFace(val left: Float, val time: String, val phase: String, val ends: String)

/** The clock in the chosen style; [size] is 240dp in the tab card, 300dp on the running page. */
@Composable
fun FocusClock(view: ClockView, f: ClockFace, size: Dp, modifier: Modifier = Modifier) {
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    AnimatedContent(
        view, modifier.semantics { contentDescription = "${f.phase}, ${f.time}" },
        transitionSpec = { (scaleIn(spring, initialScale = 0.85f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.85f) + fadeOut()) },
        label = "clockView",
    ) { v ->
        when (v) {
            ClockView.Ring -> RingClock(f, size)
            ClockView.Liquid -> LiquidClock(f, size)
            ClockView.Minimal -> MinimalClock(f, size)
        }
    }
}

/**
 * Ring: the native M3 Expressive CircularWavyProgressIndicator. Owner, 2026-12-23: the wave stays
 * on to the end (the default flattens it under 10% and over 95%, so it read as a plain ring) and the
 * line is twice the default thickness. Owner, 2026-12-24: the first 3% stay flat (the wave started
 * at once, on a sliver of arc) and the waves are spread 1.6x the default wavelength (peaks sat too
 * close). The wave speed follows the wavelength, as in the default.
 */
private const val WaveFrom = 0.03f
private val LineWavelength = androidx.compose.material3.WavyProgressIndicatorDefaults.LinearDeterminateWavelength * 1.6f
private val RingWavelength = androidx.compose.material3.WavyProgressIndicatorDefaults.CircularWavelength * 1.6f

@Composable
private fun RingClock(f: ClockFace, size: Dp) {
    val d = androidx.compose.material3.WavyProgressIndicatorDefaults.circularIndicatorStroke
    val t = androidx.compose.material3.WavyProgressIndicatorDefaults.circularTrackStroke
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = d.width * 2, cap = d.cap)
    val track = androidx.compose.ui.graphics.drawscope.Stroke(width = t.width * 2, cap = t.cap)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.material3.CircularWavyProgressIndicator(
            progress = { 1f - f.left }, modifier = Modifier.size(size - 12.dp),
            stroke = stroke, trackStroke = track, amplitude = { p -> if (p < WaveFrom) 0f else 1f },
            wavelength = RingWavelength, waveSpeed = RingWavelength,
        )
        Digits(f, size)
    }
}

/** Liquid: the official Cookie-12 fills up as time passes, a gently moving wave on top (owner, 2026-12-04: keep the cookie). */
@Composable
private fun LiquidClock(f: ClockFace, size: Dp) {
    val c = MaterialTheme.colorScheme
    val drift by slowSpin(4_000)
    val shape = MaterialShapes.Cookie12Sided.toPath()
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width; val h = this.size.height
            val path = Path().apply { addPath(shape); transform(Matrix().apply { scale(w, h) }) }
            drawPath(path, c.surfaceContainerHighest)
            clipPath(path) {
                val amp = h * 0.025f
                val top = (h + amp) * f.left.coerceIn(0f, 1f) // full time left: the wave sits just below the shape, hidden
                val wave = Path().apply {
                    moveTo(0f, top)
                    for (x in 0..48) lineTo(w * x / 48, top + kotlin.math.sin(x / 48f * 4 * Math.PI + drift / 180 * Math.PI).toFloat() * amp)
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(wave, c.primaryContainer)
            }
        }
        Digits(f, size, c.onSurface)
    }
}

/** Minimal: big digits and a wavy line of the time left. */
@Composable
private fun MinimalClock(f: ClockFace, size: Dp) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.height(size * 0.8f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(f.phase, style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
        Text(f.time, style = MaterialTheme.typography.displayLargeEmphasized.copy(lineHeight = 68.sp, fontFeatureSettings = "tnum"),
            color = c.onSurface, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(32.sp, 64.sp),
            modifier = Modifier.fillMaxWidth(0.7f), textAlign = TextAlign.Center)
        // Same wave as the Ring (owner, 2026-12-24): flat for the first 3%, then on to the end, 1.6x apart.
        LinearWavyProgressIndicator(progress = { 1f - f.left }, color = c.primary,
            amplitude = { p -> if (p < WaveFrom) 0f else 1f }, wavelength = LineWavelength, waveSpeed = LineWavelength,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp).fillMaxWidth(0.6f))
        Text(f.ends, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
    }
}

@Composable
private fun Digits(f: ClockFace, size: Dp, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.size(width = size * 0.7f, height = size * 0.5f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(f.phase, style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant, maxLines = 1)
        Text(f.time, style = MaterialTheme.typography.displayLargeEmphasized.copy(lineHeight = 76.sp, fontFeatureSettings = "tnum"), color = color,
            maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(28.sp, if (size > 260.dp) 76.sp else 60.sp),
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(f.ends, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, maxLines = 1)
    }
}

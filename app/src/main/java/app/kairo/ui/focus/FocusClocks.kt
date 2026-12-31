@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.R
import app.kairo.ui.common.slowSpin
import app.kairo.ui.theme.CherryType

/** Clock styles (settings "Clock", and the icon group on the running page). */
enum class ClockView(val label: String, val icon: Int) {
    Ring("Ring", R.drawable.ic_donut_large),
    Liquid("Liquid", R.drawable.hi_water_drop),
    Minimal("Minimal", R.drawable.ic_123);

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: Ring
    }
}

/** What every clock shows: the phase, the time left, and when it ends. [left] is the share of time left (1 -> 0). */
data class ClockFace(
    val left: Float,
    val time: String,
    val phase: String,
    val ends: String,
    val isBreak: Boolean = false,
    val badge: String? = null,
)

/**
 * The clock in the chosen style, restyled in Cherry (matching Tomato's clean dial proportions:
 * 16dp ring stroke, 8dp gap, 60dp break wavelength, large rounded-bold tabular digits).
 */
@Composable
fun FocusClock(view: ClockView, f: ClockFace, size: Dp, modifier: Modifier = Modifier) {
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    AnimatedContent(
        view,
        modifier.semantics { contentDescription = "${f.phase}, ${f.time}" },
        transitionSpec = {
            (scaleIn(spring, initialScale = 0.88f) + fadeIn()) togetherWith
                (scaleOut(targetScale = 0.88f) + fadeOut())
        },
        label = "clockView",
    ) { v ->
        when (v) {
            ClockView.Ring -> RingClock(f, size)
            ClockView.Liquid -> LiquidClock(f, size)
            ClockView.Minimal -> MinimalClock(f, size)
        }
    }
}

private const val WaveFrom = 0.03f
private val RingStrokeWidth = 16.dp
private val RingGap = 8.dp
private val BreakWavelength = 60.dp
private val LineWavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength * 1.6f

@Composable
private fun RingClock(f: ClockFace, size: Dp) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val accent by animateColorAsState(
        if (f.isBreak) c.tertiary else c.primary,
        motion.slowEffectsSpec(),
        label = "ringAccent",
    )
    val track by animateColorAsState(
        if (f.isBreak) c.tertiaryContainer else c.primaryContainer,
        motion.slowEffectsSpec(),
        label = "ringTrack",
    )
    val progress by animateFloatAsState(
        (1f - f.left).coerceIn(0f, 1f),
        motion.defaultEffectsSpec(),
        label = "ringProgress",
    )
    val strokePx = with(LocalDensity.current) { RingStrokeWidth.toPx() }
    val ringStroke = Stroke(width = strokePx, cap = StrokeCap.Round)

    Box(
        modifier = Modifier
            .widthIn(max = size)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = f.isBreak,
            transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.defaultEffectsSpec()) },
            label = "ringStyle",
            modifier = Modifier.fillMaxSize(),
        ) { isBreak ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (isBreak) {
                    CircularWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(0.92f),
                        color = accent,
                        trackColor = track,
                        stroke = ringStroke,
                        trackStroke = ringStroke,
                        gapSize = RingGap,
                        wavelength = BreakWavelength,
                        waveSpeed = BreakWavelength,
                        amplitude = { p -> if (p < WaveFrom) 0f else 1f },
                    )
                } else {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(0.92f),
                        color = accent,
                        trackColor = track,
                        strokeWidth = RingStrokeWidth,
                        gapSize = RingGap,
                        strokeCap = StrokeCap.Round,
                    )
                }
            }
        }
        Digits(f, size)
    }
}

/** Liquid: the official Cookie-12 fills up as time passes, tinted by Focus (primary) / Break (tertiary). */
@Composable
private fun LiquidClock(f: ClockFace, size: Dp) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val drift by slowSpin(4_000)
    val fill by animateColorAsState(
        if (f.isBreak) c.tertiaryContainer else c.primaryContainer,
        motion.slowEffectsSpec(),
        label = "liquidFill",
    )
    val shape = MaterialShapes.Cookie12Sided.toPath()
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val path = Path().apply { addPath(shape); transform(Matrix().apply { scale(w, h) }) }
            drawPath(path, c.surfaceContainerHighest)
            clipPath(path) {
                val amp = h * 0.025f
                val top = (h + amp) * f.left.coerceIn(0f, 1f)
                val wave = Path().apply {
                    moveTo(0f, top)
                    for (x in 0..48) {
                        lineTo(w * x / 48, top + kotlin.math.sin(x / 48f * 4 * Math.PI + drift / 180 * Math.PI).toFloat() * amp)
                    }
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(wave, fill)
            }
        }
        Digits(f, size, c.onSurface)
    }
}

/** Minimal: big rounded-bold tabular digits and a wavy progress bar matching the active phase color. */
@Composable
private fun MinimalClock(f: ClockFace, size: Dp) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val accent by animateColorAsState(
        if (f.isBreak) c.tertiary else c.primary,
        motion.slowEffectsSpec(),
        label = "minimalAccent",
    )
    val track by animateColorAsState(
        if (f.isBreak) c.tertiaryContainer else c.primaryContainer,
        motion.slowEffectsSpec(),
        label = "minimalTrack",
    )
    val targetMax = if (f.time.length < 6) 72.sp else 64.sp
    Column(
        Modifier.height(size * 0.8f).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            f.time,
            style = TextStyle(
                fontFamily = CherryType.roundedBoldFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = targetMax,
                letterSpacing = (-2.6).sp,
                fontFeatureSettings = "tnum",
            ),
            color = c.onSurface,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(32.sp, targetMax),
            modifier = Modifier.fillMaxWidth(0.76f),
            textAlign = TextAlign.Center,
        )
        LinearWavyProgressIndicator(
            progress = { (1f - f.left).coerceIn(0f, 1f) },
            color = accent,
            trackColor = track,
            amplitude = { p -> if (p < WaveFrom) 0f else 1f },
            wavelength = LineWavelength,
            waveSpeed = LineWavelength,
            modifier = Modifier.padding(top = 12.dp, bottom = 10.dp).fillMaxWidth(0.65f),
        )
        Text(
            f.badge ?: f.phase,
            style = MaterialTheme.typography.titleSmall,
            color = c.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun Digits(
    f: ClockFace,
    size: Dp,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val c = MaterialTheme.colorScheme
    val maxSp = if (size > 260.dp) {
        if (f.time.length < 6) 72.sp else 64.sp
    } else {
        if (f.time.length < 6) 64.sp else 54.sp
    }
    Column(
        Modifier.fillMaxWidth(0.72f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            f.time,
            style = TextStyle(
                fontFamily = CherryType.roundedBoldFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = maxSp,
                letterSpacing = (-2.6).sp,
                fontFeatureSettings = "tnum",
            ),
            color = color,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(28.sp, maxSp),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        if (!f.badge.isNullOrBlank()) {
            Text(
                f.badge,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = c.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

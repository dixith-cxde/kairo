@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.common

import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Kairo's bulky wavy bar (owner, 2026-12-24): M3's wavy progress at a 7dp stroke instead of 4dp, wavy at any length
 * (M3 flattens it under 10%). [track] false = a plain, still bar, for comparing amounts rather than progress
 * (a list of them all moving would keep the screen drawing for nothing).
 */
@Composable
fun WavyBar(progress: () -> Float, color: Color, modifier: Modifier = Modifier, track: Boolean = true) {
    val density = LocalDensity.current
    val stroke = remember(density) { with(density) { Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round) } }
    LinearWavyProgressIndicator(
        progress = progress, modifier = modifier.height(14.dp), color = color, stroke = stroke, trackStroke = stroke,
        trackColor = if (track) WavyProgressIndicatorDefaults.trackColor else Color.Transparent, stopSize = if (track) WavyProgressIndicatorDefaults.LinearTrackStopIndicatorSize else 0.dp,
        amplitude = { p -> if (p >= 0.97f && track) 0f else 1f },
        gapSize = 6.dp, wavelength = 36.dp, waveSpeed = if (track) 18.dp else 0.dp,
    )
}

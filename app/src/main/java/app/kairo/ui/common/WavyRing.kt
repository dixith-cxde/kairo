package app.kairo.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * A big wavy progress ring for the Focus timer, drawn like M3's CircularWavyProgressIndicator
 * (round-capped wavy arc, flat track, a small gap at both ends, waves drifting while it runs) but
 * with a wave depth we choose. Why not the real one (owner, 2026-12-01): its wave depth is tied to
 * its wavelength, and a fractional amplitude draws flat in material3 1.5.0, so on a 284dp ring it is
 * either packed tight or deeply squiggly. Use the real indicator everywhere else.
 */
@Composable
fun WavyRing(
    progress: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 6.dp,
    amplitude: Dp = 2.5.dp,
    wavelength: Dp = 24.dp,
    gap: Dp = 3.dp,
    moving: Boolean = true,
) {
    val drift by slowSpin(1_000) // one wavelength a second, like M3's wavy indicators (owner: 6s was too slow)
    Canvas(modifier) {
        val sw = stroke.toPx(); val amp = amplitude.toPx(); val wl = wavelength.toPx()
        val r = (min(size.width, size.height) - sw) / 2f - amp
        val c = Offset(size.width / 2, size.height / 2)
        val p = progress.coerceIn(0f, 1f)
        val start = -PI / 2
        val sweep = 2 * PI * p
        // The gap is measured between the round caps, so add a stroke width (two half caps).
        val gapA = ((gap.toPx() + sw) / r).toDouble()
        val style = Stroke(sw, cap = StrokeCap.Round)
        // Track: the time left, flat.
        val trackFrom = start + sweep + (if (p > 0f) gapA else 0.0)
        val trackTo = start + 2 * PI - (if (p > 0f) gapA else 0.0)
        if (trackTo > trackFrom) drawArc(
            trackColor, Math.toDegrees(trackFrom).toFloat(), Math.toDegrees(trackTo - trackFrom).toFloat(), false,
            topLeft = Offset(c.x - r, c.y - r), size = Size(2 * r, 2 * r), style = style,
        )
        if (p <= 0f) return@Canvas
        // Progress: a sine riding on the circle, full depth to the very ends, so the ends ride the
        // wave too as it drifts (owner: pinned ends looked like it started and stopped at a point).
        val arc = r * sweep
        val phase = if (moving) drift / 360.0 * 2 * PI else 0.0
        val steps = (arc / 2f).toInt().coerceAtLeast(2)
        val path = Path()
        for (i in 0..steps) {
            val s = arc * i / steps
            val rr = r + amp * sin(2 * PI * s / wl - phase)
            val a = start + s / r
            val x = (c.x + rr * cos(a)).toFloat(); val y = (c.y + rr * sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = style)
    }
}

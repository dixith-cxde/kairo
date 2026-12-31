@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import android.app.Activity
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.kairo.ui.theme.CherryType

/**
 * OLED Always-On Display overlay inspired by Tomato: pure black canvas, dimmed grayscale ring
 * and digits, minute-by-minute pixel drift for burn-in protection, system bars hidden, and
 * optional Secure AOD (`FLAG_ALLOW_LOCK_WHILE_SCREEN_ON` so the device locks while AOD stays visible).
 */
@Composable
fun FocusAodOverlay(
    face: ClockFace,
    secureAod: Boolean,
    onExit: () -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    BackHandler(enabled = true) { onExit() }

    DisposableEffect(secureAod, view) {
        val activity = generateSequence(ctx) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }

        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (secureAod) window?.addFlags(WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON)
        activity?.setShowWhenLocked(true)
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON)
            activity?.setShowWhenLocked(false)
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val aodFg = Color(0xFFE0E0E0)
    val aodRing = Color(0xFF9E9E9E)
    val aodTrack = Color(0xFF1F1F1F)
    val strokePx = with(density) { 8.dp.toPx() }
    val ringStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
    val minuteKey = face.time.substringBeforeLast(':')

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Exit Always-On Display",
                onClick = onExit,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val maxShiftX = with(density) { ((maxWidth - 250.dp - 32.dp) / 2).coerceAtLeast(0.dp).roundToPx() }
        val maxShiftY = with(density) { ((maxHeight - 250.dp - 48.dp) / 2).coerceAtLeast(0.dp).roundToPx() }
        var offX by remember { mutableIntStateOf(0) }
        var offY by remember { mutableIntStateOf(0) }
        var stepX by remember { mutableIntStateOf(2) }
        var stepY by remember { mutableIntStateOf(2) }

        LaunchedEffect(minuteKey) {
            if (maxShiftX > 0) {
                var nx = offX + stepX
                if (nx > maxShiftX || nx < -maxShiftX) {
                    stepX = -stepX
                    nx = offX + stepX
                }
                offX = nx.coerceIn(-maxShiftX, maxShiftX)
            }
            if (maxShiftY > 0) {
                var ny = offY + stepY
                if (ny > maxShiftY || ny < -maxShiftY) {
                    stepY = -stepY
                    ny = offY + stepY
                }
                offY = ny.coerceIn(-maxShiftY, maxShiftY)
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offX, offY) }
                .widthIn(max = 250.dp)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            val progress = (1f - face.left).coerceIn(0f, 1f)
            if (face.isBreak) {
                CircularWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    color = aodRing,
                    trackColor = aodTrack,
                    stroke = ringStroke,
                    trackStroke = ringStroke,
                    gapSize = 4.dp,
                    wavelength = 42.dp,
                    waveSpeed = 0.dp,
                    amplitude = { 1f },
                )
            } else {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    color = aodRing,
                    trackColor = aodTrack,
                    strokeWidth = 8.dp,
                    gapSize = 4.dp,
                    strokeCap = StrokeCap.Round,
                )
            }
            Column(
                Modifier.fillMaxWidth(0.75f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val maxSp = if (face.time.length < 6) 56.sp else 48.sp
                Text(
                    face.time,
                    style = TextStyle(
                        fontFamily = CherryType.roundedBoldFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = maxSp,
                        letterSpacing = (-2).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = aodFg,
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(24.sp, maxSp),
                    textAlign = TextAlign.Center,
                )
                Text(
                    face.phase,
                    style = MaterialTheme.typography.labelLarge,
                    color = aodRing,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.AnimatedContent
import app.kairo.ui.onboarding.tourTarget
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.KairoApplication
import app.kairo.R
import app.kairo.ui.common.WavyRing
import app.kairo.data.model.Task
import app.kairo.focus.Phase
import app.kairo.ui.common.ExpressiveGroup
import app.kairo.ui.common.selectableRowColors
import app.kairo.ui.common.slowSpin
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

enum class ClockView(val label: String) { Ring("Ring"), Liquid("Liquid"), Minimal("Minimal") }

/**
 * Ring (owner, 2026-12-01: the old one was short, thick waves inside the same Cookie-12 as Liquid,
 * "a thick jelly bean"). Now an open ring on the plain screen: a 6dp line with shallow, even waves,
 * a flat track for the time left and a small gap between them ([app.kairo.ui.common.WavyRing]).
 */
@Composable
internal fun RingClock(p: Float, time: String, caption: String, bg: androidx.compose.ui.graphics.Color, on: androidx.compose.ui.graphics.Color,
                      accent: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    // Owner, 2026-12-01: shallow, even waves close to the track; see WavyRing for why not the M3 one.
    Box(modifier.size(300.dp), contentAlignment = Alignment.Center) {
        WavyRing(p, accent, c.onSurface.copy(alpha = 0.14f), Modifier.size(284.dp))
        ClockText(time, caption, c.onSurface)
    }
}

/** Liquid: the Cookie12 fills up as time passes, with a gently moving wave on top. */
@Composable
internal fun LiquidClock(p: Float, time: String, caption: String, bg: androidx.compose.ui.graphics.Color, on: androidx.compose.ui.graphics.Color,
                        accent: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val phase by slowSpin(4_000) // wave drift (ambient loop)
    val shape = MaterialShapes.Cookie12Sided.toPath()
    Box(modifier.size(300.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val path = androidx.compose.ui.graphics.Path().apply {
                addPath(shape); transform(androidx.compose.ui.graphics.Matrix().apply { scale(size.width, size.height) })
            }
            drawPath(path, bg)
            clipPath(path) {
                val top = size.height * (1f - p)
                val wave = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, top)
                    for (x in 0..48) {
                        val fx = size.width * x / 48
                        lineTo(fx, top + kotlin.math.sin(x / 48f * 4 * Math.PI + phase / 180 * Math.PI).toFloat() * size.height * 0.025f)
                    }
                    lineTo(size.width, size.height); lineTo(0f, size.height); close()
                }
                drawPath(wave, accent.copy(alpha = 0.55f))
            }
        }
        ClockText(time, caption, on)
    }
}

/** Minimal: huge rounded digits and a wavy line. */
@Composable
internal fun MinimalClock(p: Float, time: String, caption: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier.height(300.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(time, style = MaterialTheme.typography.displayLargeEmphasized.copy(lineHeight = 100.sp),
            maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(40.sp, 96.sp),
            modifier = Modifier.fillMaxWidth(0.9f), textAlign = TextAlign.Center)
        Text(caption, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.material3.LinearWavyProgressIndicator(progress = { p }, color = accent,
            modifier = Modifier.padding(top = 24.dp).fillMaxWidth(0.8f).height(12.dp))
    }
}

@Composable
internal fun ClockText(time: String, caption: String, color: androidx.compose.ui.graphics.Color) {
    // Width of the space inside the 256dp ring; auto-size keeps "4:59:59" inside it.
    Column(Modifier.size(width = 210.dp, height = 120.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(time, style = MaterialTheme.typography.displayLargeEmphasized.copy(lineHeight = 76.sp), color = color,
            maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(32.sp, 72.sp),
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(caption, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

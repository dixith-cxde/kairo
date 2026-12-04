@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.ui.theme.KairoTheme
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Total, sessions line, and a bar a day like the Finance reports (owner, 2026-12-04): full-round
 * pills filling their columns with 2dp gaps, a dashed goal line with its value. Days at or over
 * the goal are solid primary, the rest primaryContainer, empty days a short outline pill.
 */
@Composable
fun DaysCard(label: String, total: Int, sub: String, byDay: List<Int>, goal: Int, start: LocalDate, week: Boolean, picked: Int, onPick: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val chartH = 140.dp
    val max = maxOf(goal * 1.15f, (byDay.maxOrNull() ?: 0).toFloat())
    Surface(shape = RoundedCornerShape(28.dp), color = KairoTheme.colors.item, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
            Text(minText(total), style = MaterialTheme.typography.displaySmallEmphasized.copy(fontFeatureSettings = "tnum"), color = c.onSurface)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            Box(Modifier.fillMaxWidth().padding(top = 20.dp).height(chartH)) {
                Row(Modifier.fillMaxSize().padding(end = 36.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                    byDay.forEachIndexed { i, m ->
                        val h by animateFloatAsState((m / max).coerceIn(0.04f, 1f), MaterialTheme.motionScheme.slowSpatialSpec(), label = "bar")
                        Box(
                            Modifier.weight(1f).fillMaxHeight(h).background(
                                when { m == 0 -> c.outlineVariant; m >= goal || i == picked -> c.primary; else -> c.primaryContainer }, CircleShape,
                            ).clickable { onPick(i) }.semantics { contentDescription = "${start.plusDays(i.toLong())}, ${minText(m)}" },
                        )
                    }
                }
                val y = chartH * (1 - goal / max)
                val line = c.onSurfaceVariant.copy(alpha = 0.6f)
                Canvas(Modifier.fillMaxWidth().height(1.dp).offset(y = y)) {
                    drawLine(line, Offset(0f, 0f), Offset(size.width - 34.dp.toPx(), 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                }
                Text(minShort(goal), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"), color = c.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.TopEnd).offset(y = y - 7.dp))
            }
            Row(Modifier.fillMaxWidth().padding(end = 36.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                byDay.indices.forEach { i ->
                    val d = start.plusDays(i.toLong())
                    val txt = if (week) d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()) else if (i % 5 == 4 || i == picked) "${d.dayOfMonth}" else ""
                    Text(txt, style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (i == picked) FontWeight.Bold else FontWeight.Normal),
                        color = if (i == picked) c.onSurface else c.onSurfaceVariant, maxLines = 1, softWrap = false,
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
            Text(dayTitle(start.plusDays(picked.toLong()), LocalDate.now()) + " · " + minText(byDay.getOrElse(picked) { 0 }),
                style = MaterialTheme.typography.labelLarge, color = c.onSurface, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

/**
 * When you focus, as a 24-hour dial (owner, 2026-12-04: not a row of small pills): twelve 2-hour
 * arcs round a clock face, midnight at the top; the more minutes, the thicker and stronger the
 * arc. Best hours, streak and longest sit beside it.
 */
@Composable
fun WhenCard(hours: List<Int>, streak: Int, longest: Int) {
    val c = MaterialTheme.colorScheme
    val max = (hours.maxOrNull() ?: 0).coerceAtLeast(1)
    val none = hours.all { it == 0 }
    val best = hours.indexOf(hours.maxOrNull() ?: 0)
    val grow = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(hours) { grow.snapTo(0f); grow.animateTo(1f, spec) }
    val bestText = if (none) "–" else timeOfDay(best * 120).replace(":00", "") + "–" + timeOfDay((best * 120 + 120) % 1440).replace(":00", "")
    Surface(shape = RoundedCornerShape(28.dp), color = KairoTheme.colors.item, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("When you focus", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(156.dp).semantics { contentDescription = "Most focus $bestText" }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                        val thin = 6.dp.toPx(); val thick = 16.dp.toPx()
                        val inset = thick / 2
                        val arc = Size(size.width - thick, size.height - thick)
                        val gap = 6f // degrees between arcs
                        hours.forEachIndexed { i, m ->
                            val share = m / max.toFloat()
                            val w = if (m == 0) thin else thin + (thick - thin) * share * grow.value
                            val col = if (m == 0) c.surfaceContainerHighest else if (i == best) c.primary else c.primary.copy(alpha = 0.3f + 0.5f * share)
                            drawArc(col, startAngle = -90f + i * 30f + gap / 2 + 4f, sweepAngle = 30f - gap - 8f, useCenter = false,
                                topLeft = Offset(inset, inset), size = arc, style = Stroke(w, cap = StrokeCap.Round))
                        }
                    }
                    Text("12 AM", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.align(Alignment.TopCenter).offset(y = (-6).dp))
                    Text("12 PM", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomCenter).offset(y = 6.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Best", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                        Text(bestText, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = c.onSurface, textAlign = TextAlign.Center)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Stat("Streak", if (streak == 1) "1 day" else "$streak days")
                    Stat("Longest", minText(longest))
                }
            }
        }
    }
}

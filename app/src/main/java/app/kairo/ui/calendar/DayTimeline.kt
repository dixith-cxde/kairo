package app.kairo.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.R
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.delay
import java.time.LocalTime

/** One hour on the timeline (canvas HH = 56). */
internal val HourHeight = 56.dp

/**
 * The day's all-day events and untimed tasks as plain names on one line, no chips (owner,
 * 2026-12-19, like the summary's text). Each has a small dot in its colour; open ones first, done
 * ones faded. Full titles: swipe the line sideways when it runs past the screen. Tap a name to open it.
 */
@Composable
internal fun AllDayRow(chips: List<Block>, onOpen: (Block) -> Unit) {
    if (chips.isEmpty()) return
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_today), "All day", Modifier.padding(start = 12.dp, end = 4.dp).size(16.dp), tint = c.onSurfaceVariant)
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            chips.sortedBy { it.done }.forEach { b ->
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpen(b) }.padding(horizontal = 8.dp, vertical = 8.dp).alpha(if (b.done) 0.5f else 1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).background(b.bg, CircleShape))
                    Text(b.title, style = MaterialTheme.typography.labelLarge, color = c.onSurface, maxLines = 1, softWrap = false,
                        textDecoration = if (b.done) TextDecoration.LineThrough else null, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/**
 * Canvas .ctl: the picked day's 24 hours in an item card. Hour lines with labels in a 52dp gutter,
 * blocks in lanes (12dp corners; under 44dp they go one line), and today's now line: the line sits
 * behind blocks, its dot on top. Owner, 2026-12-12: long-press a block and drag to move it, long-press
 * an event's bottom edge to resize it, long-press an empty slot to create an event there. Moves snap
 * to 15 minutes; [onMove] gets the new start and end in minutes.
 */
@Composable
internal fun DayTimeline(
    blocks: List<Block>, isToday: Boolean, onOpen: (Block) -> Unit,
    onMove: (Block, Int, Int) -> Unit = { _, _, _ -> }, onCreate: (Int) -> Unit = {},
) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val now by produceState(LocalTime.now()) { while (true) { delay(30_000); value = LocalTime.now() } }
    val density = LocalDensity.current
    val minPx = with(density) { HourHeight.toPx() } / 60f
    // The block being dragged: its key, move or resize, and how far (px) it has gone.
    var dragKey by remember { mutableStateOf<String?>(null) }
    var resizing by remember { mutableStateOf(false) }
    var dy by remember { mutableFloatStateOf(0f) }
    fun snap(m: Float) = ((m / 15f).roundToInt() * 15)
    // Latest start a block can move to: a task (no real length) up to 23:45, an event so it still ends by midnight.
    fun maxStart(b: Block) = if (b.task != null) 1425 else 1440 - (b.end - b.start)
    // Fresh callbacks for gesture coroutines that outlive a recomposition (the day or list may have changed).
    val move by rememberUpdatedState(onMove)
    val create by rememberUpdatedState(onCreate)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(k.item).padding(top = 14.dp, bottom = 14.dp, end = 8.dp)) {
        Box(Modifier.fillMaxWidth().height(HourHeight * 24)) {
            (0 until 24).forEach { h ->
                Row(Modifier.offset(y = HourHeight * h - 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (h == 0) "" else LocalTime.of(h, 0).format(HourFmt),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"), color = c.onSurfaceVariant,
                        modifier = Modifier.width(46.dp).padding(end = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    )
                    HorizontalDivider(color = c.outlineVariant)
                }
            }
            val placed = lanes(blocks)
            BoxWithConstraints(
                Modifier.padding(start = 56.dp).fillMaxWidth().height(HourHeight * 24).pointerInput(placed) {
                    // Long-press on empty time: a new event starting there (blocks handle their own presses).
                    detectTapGestures(onLongPress = { o ->
                        val m = o.y / minPx
                        if (placed.none { p -> m >= p.block.start && m < maxOf(p.block.end, p.block.start + MinBlock) }) create(((m / 15f).toInt() * 15).coerceIn(0, 1425)) // the 15-minute slot under the finger
                    })
                },
            ) {
                val nowTop = HourHeight * (now.toSecondOfDay() / 3600f)
                if (isToday) Box(Modifier.offset(y = nowTop - 1.dp).fillMaxWidth().height(2.dp).background(c.primary))
                val w = maxWidth
                placed.forEach { p ->
                    val b = p.block
                    val dragging = dragKey == b.key
                    val shift = if (dragging) dy / minPx else 0f
                    val start = if (dragging && !resizing) snap((b.start + shift).coerceIn(0f, maxStart(b).toFloat())).coerceIn(0, maxStart(b)).toFloat() else b.start.toFloat()
                    val end = if (dragging && resizing) snap((b.end + shift).coerceIn(b.start + 15f, 1440f)).coerceIn(b.start + 15, 1440).toFloat() else if (dragging) start + (b.end - b.start) else b.end.toFloat()
                    val top = HourHeight * (start / 60f) + 1.dp
                    val h = HourHeight * (maxOf(end - start, MinBlock.toFloat()) / 60f) - 2.dp
                    val short = h < 44.dp
                    val laneW = w / p.lanes
                    val sub = if (!dragging) b.sub else if (b.task != null) fmtMinutes(start.toInt(), null) else fmtMinutes(start.toInt(), end.toInt())
                    Column(
                        Modifier.offset(x = if (dragging) 0.dp else laneW * p.lane, y = top).width(if (dragging) w - 2.dp else laneW - 2.dp).height(h)
                            .zIndex(if (dragging) 1f else 0f).shadow(if (dragging) 6.dp else 0.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp)).background(b.bg)
                            .pointerInput(b.key, b.start, b.end) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { o ->
                                        dragKey = b.key; dy = 0f
                                        // Events resize from their bottom edge; tasks have no length, so they only move.
                                        resizing = b.event != null && o.y > size.height - 16.dp.toPx()
                                    },
                                    onDrag = { ch, amount -> ch.consume(); dy += amount.y },
                                    onDragEnd = {
                                        val d = dy / minPx
                                        // Snap, then clamp, so a snapped start never pushes the end past midnight.
                                        val ns = if (resizing) b.start else snap(b.start + d).coerceIn(0, maxStart(b))
                                        val ne = if (resizing) snap(b.end + d).coerceIn(b.start + 15, 1440) else ns + (b.end - b.start)
                                        dragKey = null; dy = 0f
                                        if (ns != b.start || ne != b.end) move(b, ns, ne)
                                    },
                                    onDragCancel = { dragKey = null; dy = 0f },
                                )
                            }
                            .clickable { onOpen(b) }
                            .alpha(if (b.done) 0.5f else 1f)
                            .semantics {
                                contentDescription = "${b.title}, ${b.sub}" + if (b.done) ", done" else ""
                                // TalkBack can do what the drag does, 15 minutes at a time.
                                val len = b.end - b.start
                                customActions = buildList {
                                    if (b.start >= 15) add(CustomAccessibilityAction("Move 15 minutes earlier") { move(b, b.start - 15, b.end - 15); true })
                                    if (b.start + 15 <= maxStart(b)) add(CustomAccessibilityAction("Move 15 minutes later") { move(b, b.start + 15, b.end + 15); true })
                                    if (b.event != null && b.end + 15 <= 1440) add(CustomAccessibilityAction("Make 15 minutes longer") { move(b, b.start, b.end + 15); true })
                                    if (b.event != null && len >= 30) add(CustomAccessibilityAction("Make 15 minutes shorter") { move(b, b.start, b.end - 15); true })
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = if (short) 0.dp else 6.dp),
                        verticalArrangement = if (short) Arrangement.Center else Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            b.title + if (short) "  " + sub else "", maxLines = 1, overflow = TextOverflow.Ellipsis, color = b.fg,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            textDecoration = if (b.done) TextDecoration.LineThrough else null,
                        )
                        if (!short) Text(sub, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = b.fg.copy(alpha = 0.85f), maxLines = 1)
                    }
                }
                if (isToday) Box(Modifier.offset(x = (-6).dp, y = nowTop - 6.dp).size(12.dp).background(k.item, CircleShape).padding(2.dp).background(c.primary, CircleShape))
            }
        }
    }
}

/** "9:15 AM – 10:00 AM" while dragging (a task shows just its start). */
private fun fmtMinutes(a: Int, b: Int?): String {
    fun t(m: Int) = if (m >= 1440) "12:00 AM" else LocalTime.of(m / 60, m % 60).format(Clock)
    return t(a) + (b?.let { " – " + t(it) } ?: "")
}

private val HourFmt = java.time.format.DateTimeFormatter.ofPattern("h a")

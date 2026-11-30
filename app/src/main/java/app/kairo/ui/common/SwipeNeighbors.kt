package app.kairo.ui.common

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

/**
 * The row being swiped right now (one at a time, app-wide) and how far it has moved. Rows of the
 * same group (the segmented rows touching it, 3dp apart; a section header breaks the group) get
 * pulled along and spring back with it: the M3 Expressive "surrounding elements react" motion.
 * They only follow while the swiped row is within the first 28% of its width, both ways and on the
 * way back, and only a little: subtle but noticeable (owner, 2026-11-30); past that they settle.
 */
@Stable
internal object SwipeField {
    /** Every swipeable row on screen and where it is (plain map: positions change on every scroll). */
    val rows = HashMap<Any, Rect>()
    var active by mutableStateOf<Any?>(null)
    /** Rows of the active row's group → how many rows away they are (1 = right next to it). */
    var ranks by mutableStateOf<Map<Any, Int>>(emptyMap())
    var offset by mutableFloatStateOf(0f)
    var width = 1f

    fun start(me: Any, joinPx: Float) {
        val a = rows[me] ?: return
        width = a.width.coerceAtLeast(1f)
        val found = HashMap<Any, Int>()
        // Walk up and down the chain of touching rows (same column).
        for (dir in listOf(-1, 1)) {
            var edge = a; var rank = 1
            while (rank <= 3) {
                val next = rows.entries.firstOrNull { (k, r) ->
                    k !== me && k !in found && r.left < edge.right && r.right > edge.left &&
                        (if (dir > 0) r.top - edge.bottom else edge.top - r.bottom) in -1f..joinPx
                } ?: break
                found[next.key] = rank; edge = next.value; rank++
            }
        }
        ranks = found; active = me
    }

    fun end(me: Any) { if (active === me) { offset = 0f; active = null; ranks = emptyMap() } }

    /** How far a row follows: 10% next to the swiped row, 4% one further, 1.5% after that; within 28%. */
    fun pull(me: Any): Float {
        val r = ranks[me] ?: return 0f
        val o = offset
        if (kotlin.math.abs(o) > width * 0.28f) return 0f
        return o * when (r) { 1 -> 0.10f; 2 -> 0.04f; else -> 0.015f }
    }
}

package app.kairo.ui.common

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

/**
 * The row being swiped right now (one at a time, app-wide) and how far it has moved. Rows close
 * above and below read this and get pulled along a little, then spring back: the M3 Expressive
 * "surrounding elements react" motion, as in Android 16's notification stack. Neighbours are found
 * by position on screen, so every list gets it without passing indexes around.
 */
@Stable
internal object SwipeField {
    var active by mutableStateOf<Any?>(null)
    var bounds by mutableStateOf(Rect.Zero)
    var offset by mutableFloatStateOf(0f)

    /** How much of the active row's travel a row at [mine] follows: 0.14 next to it, 0.05 one further. */
    fun pull(me: Any, mine: Rect, gapPx: Float): Float {
        val a = bounds
        if (active == null || active === me || offset == 0f || mine == Rect.Zero) return 0f
        if (mine.right < a.left + 1f || mine.left > a.right - 1f) return 0f // another tab / column
        val gap = when {
            mine.top >= a.bottom - 1f -> mine.top - a.bottom
            mine.bottom <= a.top + 1f -> a.top - mine.bottom
            else -> return 0f
        }
        return when {
            gap <= gapPx -> 0.14f
            gap <= gapPx * 2 + a.height -> 0.05f
            else -> 0f
        } * offset
    }
}

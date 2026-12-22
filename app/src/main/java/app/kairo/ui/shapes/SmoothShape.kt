package app.kairo.ui.shapes

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * A rounded rectangle with continuous ("squircle") corners: design-system shape.md §2. Each corner
 * starts curving earlier than a circular arc and eases into a shorter arc, so the edge never
 * shows a kink. [smoothing] 0 = a plain rounded corner, 0.6 = the design-system default.
 *
 * Kairo's own implementation of the corner-smoothing geometry Figma describes (a short circular
 * arc in the middle, a cubic on each side); no third-party library.
 */
@Immutable
class SmoothCornerShape(
    private val topStart: Dp, private val topEnd: Dp, private val bottomEnd: Dp, private val bottomStart: Dp,
    private val smoothing: Float = 0.6f,
) : Shape {
    constructor(radius: Dp, smoothing: Float = 0.6f) : this(radius, radius, radius, radius, smoothing)

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val ltr = layoutDirection == LayoutDirection.Ltr
        // Clockwise from the top-right: TR, BR, BL, TL.
        val tl = with(density) { (if (ltr) topStart else topEnd).toPx() }
        val tr = with(density) { (if (ltr) topEnd else topStart).toPx() }
        val br = with(density) { (if (ltr) bottomEnd else bottomStart).toPx() }
        val bl = with(density) { (if (ltr) bottomStart else bottomEnd).toPx() }
        val w = size.width; val h = size.height
        val path = Path()
        val corners = listOf(Offset(w, 0f) to tr, Offset(w, h) to br, Offset(0f, h) to bl, Offset(0f, 0f) to tl)
        corners.forEachIndexed { k, (pt, r) -> corner(path, pt, r, k, min(w, h) / 2f, first = k == 0) }
        path.close()
        return Outline.Generic(path)
    }

    /** One corner drawn in the top-right frame, then turned 90° clockwise k times around [pt]. */
    private fun corner(path: Path, pt: Offset, radius: Float, k: Int, limit: Float, first: Boolean) {
        fun map(dx: Float, dy: Float): Offset {
            var x = dx; var y = dy
            repeat(k) { val nx = -y; y = x; x = nx } // (x, y) → (−y, x): 90° clockwise on screen
            return Offset(pt.x + x, pt.y + y)
        }
        val r = radius.coerceIn(0f, limit)
        if (r <= 0.01f) {
            val o = map(0f, 0f)
            if (first) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            return
        }
        // Smoothing needs room along each edge: shrink it so the corner fits in half the side.
        val s = smoothing.coerceIn(0f, min(1f, limit / r - 1f).coerceAtLeast(0f))
        val p = (1 + s) * r
        val arcDeg = 90f * (1 - s)
        val arcLen = (sin(rad(arcDeg / 2)) * r * sqrt(2f)).toFloat()
        val alpha = (90f - arcDeg) / 2f
        val p3p4 = (r * tan(rad(alpha / 2))).toFloat()
        val beta = 45f * s
        val c = (p3p4 * kotlin.math.cos(rad(beta))).toFloat()
        val d = (c * tan(rad(beta))).toFloat()
        val b = (p - arcLen - c - d) / 3f
        val a = 2f * b

        val start = map(-p, 0f)
        if (first) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
        val c1 = map(-p + a, 0f); val c2 = map(-p + a + b, 0f); val e1 = map(-p + a + b + c, d)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, e1.x, e1.y)
        // The middle arc: centred on the corner's 45° line, [arcDeg] wide.
        val centre = map(-r, r)
        path.arcTo(Rect(centre, r), -45f - arcDeg / 2f + 90f * k, arcDeg, false)
        val ax = -p + a + b + c + arcLen; val ay = d + arcLen
        val c3 = map(ax + d, ay + c); val c4 = map(ax + d, ay + b + c); val e2 = map(0f, p)
        path.cubicTo(c3.x, c3.y, c4.x, c4.y, e2.x, e2.y)
    }

    private fun rad(deg: Float) = deg * PI / 180.0

    override fun equals(other: Any?) = other is SmoothCornerShape && other.topStart == topStart && other.topEnd == topEnd &&
        other.bottomEnd == bottomEnd && other.bottomStart == bottomStart && other.smoothing == smoothing
    override fun hashCode() = listOf(topStart, topEnd, bottomEnd, bottomStart, smoothing).hashCode()
}

/** Shared squircles for the radii the design-system uses (shape.md "Radius scale"). */
object Smooth {
    val r8 = SmoothCornerShape(8.dp)    // chips, small surfaces
    val r12 = SmoothCornerShape(12.dp)  // thumbnails, small cards
    val r16 = SmoothCornerShape(16.dp)  // grid cards
    val r20 = SmoothCornerShape(20.dp)  // larger cards
    val r24 = SmoothCornerShape(24.dp)  // groups, standalone rows
    val r28 = SmoothCornerShape(28.dp)
    val r32 = SmoothCornerShape(32.dp)  // sheets, hero cards, floating bars
    val pill = SmoothCornerShape(50.dp) // pill buttons, chips, search bar
    /** Bottom sheet: top corners only. */
    val sheet = SmoothCornerShape(32.dp, 32.dp, 0.dp, 0.dp)
}

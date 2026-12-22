package app.kairo.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * design-system/foundations/motion-and-haptics.md. Springs for touch and movement, short tweens
 * for colour and alpha, 450ms emphasized curves between screens. M3 components still read
 * MaterialTheme.motionScheme (expressive).
 */
object Motion {
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.2f, 0.85f, 0.7f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val M3EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EaseInQuart = CubicBezierEasing(0.5f, 0f, 0.75f, 0f)

    /** Sizes, offsets, placement: no overshoot. */
    fun <T> default() = spring<T>(stiffness = Spring.StiffnessMedium)
    /** Press scale, selection pop, toggles, FAB morph. */
    fun <T> bouncy() = spring<T>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
    /** Larger things appearing (cards, hero art). */
    fun <T> bouncySlow() = spring<T>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
    /** Sheet settle, scroll-linked snaps. */
    fun <T> settle() = spring<T>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
    /** Expandable sheets, drag release. */
    fun <T> sheet() = spring<T>(0.82f, Spring.StiffnessMediumLow)
    /** Play-button widen, fun bounces. */
    fun <T> playful() = spring<T>(0.45f, 380f)
    /** Slow follow: parallax, background blobs. */
    fun <T> lazy() = spring<T>(0.85f, 90f)

    const val NAV_MS = 450
    const val TAB_MS = 380

    /** Push a page: in from +50%, scale 0.92 → 1; the page below slides to −25% and fades. */
    fun push(): ContentTransform =
        (slideInHorizontally(tween(NAV_MS, easing = EmphasizedDecelerate)) { (it * 0.5f).toInt() } +
            scaleIn(tween(NAV_MS, easing = EmphasizedDecelerate), initialScale = 0.92f) +
            fadeIn(tween(NAV_MS, easing = EmphasizedAccelerate))) togetherWith
            (slideOutHorizontally(tween(NAV_MS, easing = EmphasizedAccelerate)) { -(it * 0.25f).toInt() } +
                fadeOut(tween(NAV_MS / 2, easing = EmphasizedAccelerate)))

    /** Back: the page below returns from −25% (scale 0.95 → 1); the top page leaves to +50%, 0.92. */
    fun pop(): ContentTransform =
        (slideInHorizontally(tween(NAV_MS, easing = EmphasizedDecelerate)) { -(it * 0.25f).toInt() } +
            scaleIn(tween(NAV_MS, easing = EmphasizedDecelerate), initialScale = 0.95f) +
            fadeIn(tween(NAV_MS / 2, easing = EmphasizedDecelerate))) togetherWith
            (slideOutHorizontally(tween(NAV_MS, easing = EmphasizedAccelerate)) { (it * 0.5f).toInt() } +
                scaleOut(tween(NAV_MS, easing = EmphasizedAccelerate), targetScale = 0.92f) +
                fadeOut(tween(NAV_MS / 2, easing = EmphasizedAccelerate)))

    /** Tab to tab: directional slide ±50% with a fade, no scale. [dir] 1 = to a later tab. */
    fun tab(dir: Int): ContentTransform =
        (slideInHorizontally(tween(TAB_MS, easing = Emphasized)) { (it * 0.5f * dir).toInt() } + fadeIn(tween(TAB_MS / 2))) togetherWith
            (slideOutHorizontally(tween(TAB_MS, easing = Emphasized)) { -(it * 0.5f * dir).toInt() } + fadeOut(tween(TAB_MS / 2)))
}

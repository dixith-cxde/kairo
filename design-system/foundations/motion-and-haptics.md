# Motion and haptics

Motion follows Material 3 **Expressive**: springy where something is touched or moves spatially, short tweens for color/opacity, and longer "emphasized" curves for screen changes. The theme sets `MaterialTheme(motionScheme = MotionScheme.expressive())`, so all M3 components (buttons, switches, sheets, loading indicators) get expressive springs automatically.

---

## 1. Easing curves

```kotlin
val Emphasized           = CubicBezierEasing(0.2f, 0f, 0f, 1f)
val EmphasizedDecelerate = CubicBezierEasing(0.2f, 0.85f, 0.7f, 1f)   // this app's tuned version (entering)
val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)   // exiting
// Standard M3 decelerate used for decorative morphs:
val M3EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
// Compose built-in used everywhere for small UI tweens:
FastOutSlowInEasing  // = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
```

## 2. Durations (tweens)

Most common in the code: 200ms (31×), 300ms (22×), 220ms (17×), 100ms (11×), 120ms (7×), 400ms FastOutSlowIn (7×), 250ms (10×), 180ms (9×), 500ms (5×), 280ms, 360ms.

| Token | ms | Use |
|---|---|---|
| instant | 100–120 | press feedback, icon tint, tiny fades |
| short | 180–220 | color changes, tab background, chip select, crossfades |
| medium | 250–300 | content swaps (`AnimatedContent`), expand/collapse, tab bounce |
| long | 360–450 | screen transitions, sheet content, hero changes |
| extra long | 500+ | palette (color scheme) crossfades, celebratory/story transitions |
| ambient | 2 000–16 000 | infinite decorative loops (morph blobs, shimmer, wave phase) |

## 3. Springs

Usage in code (single-line + multi-line): `StiffnessMedium` alone 18×, `MediumBouncy + StiffnessMedium` 11×, `MediumBouncy + StiffnessLow` 6×, `NoBouncy + StiffnessMediumLow` 4×, plus hand-tuned values.

| Token | Spec | Use |
|---|---|---|
| `springDefault` | `spring(stiffness = Spring.StiffnessMedium)` (damping 1.0) | sizes, offsets, list item placement, no overshoot |
| `springBouncy` | `spring(dampingRatio = Spring.DampingRatioMediumBouncy /*0.5*/, stiffness = Spring.StiffnessMedium /*1500*/)` | press scale, selection pop, toggles, FAB morph |
| `springBouncySlow` | `spring(MediumBouncy, Spring.StiffnessLow /*200*/)` | larger elements appearing (cards, hero art) |
| `springSettle` | `spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow /*400*/)` | sheet settle, scroll-linked snaps |
| `springSheet` | `spring(dampingRatio = 0.8f–0.86f, stiffness = Spring.StiffnessMediumLow or 300–400f)` | expandable sheets, drag release |
| `springPlayful` | `spring(dampingRatio = 0.3f–0.55f, stiffness = 300f–420f)` | play button widen on press, fun bounces |
| `springLazy` | `spring(dampingRatio = 0.85f, stiffness = 90f)` / `spring(0.9f, 120f)` | slow follow (parallax, background blobs) |

Also available from the theme: `MaterialTheme.motionScheme.defaultSpatialSpec<T>()`, `fastSpatialSpec()`, `defaultEffectsSpec()`, `fastEffectsSpec()`. Use *spatial* for position/size/scale (they bounce) and *effects* for color/alpha (no bounce).

---

## 4. Screen (navigation) transitions

All destinations use the same set (`TRANSITION_DURATION = 450`):

| Transition | Composition |
|---|---|
| **enter** (push) | slide in from **+50%** width (EmphasizedDecelerate, 450ms) + scale 0.92 → 1 (center, EmphasizedDecelerate, 450ms) + fade in (EmphasizedAccelerate, 450ms) |
| **exit** (pushed over) | slide out to **−25%** (EmphasizedAccelerate, 450ms) + fade out (225ms) |
| **pop enter** (back to it) | slide in from **−25%** (EmphasizedDecelerate, 450ms) + scale 0.95 → 1 (450ms) + fade in (225ms, EmphasizedDecelerate) |
| **pop exit** (leaving on back) | slide out to **+50%** (EmphasizedAccelerate, 450ms) + scale 1 → 0.92 + fade out (225ms) |

```kotlin
private val EmphDecel = CubicBezierEasing(0.2f, 0.85f, 0.7f, 1f)
private val EmphAccel = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
const val NAV_MS = 450

fun enterTransition() =
    slideInHorizontally(tween(NAV_MS, easing = EmphDecel)) { (it * 0.5f).toInt() } +
    scaleIn(tween(NAV_MS, easing = EmphDecel), initialScale = 0.92f) +
    fadeIn(tween(NAV_MS, easing = EmphAccel))

fun exitTransition() =
    slideOutHorizontally(tween(NAV_MS, easing = EmphAccel)) { -(it * 0.25f).toInt() } +
    fadeOut(tween(NAV_MS / 2, easing = EmphAccel))

fun popEnterTransition() =
    slideInHorizontally(tween(NAV_MS, easing = EmphDecel)) { -(it * 0.25f).toInt() } +
    scaleIn(tween(NAV_MS, easing = EmphDecel), initialScale = 0.95f) +
    fadeIn(tween(NAV_MS / 2, easing = EmphDecel))

fun popExitTransition() =
    slideOutHorizontally(tween(NAV_MS, easing = EmphAccel)) { (it * 0.5f).toInt() } +
    scaleOut(tween(NAV_MS, easing = EmphAccel), targetScale = 0.92f) +
    fadeOut(tween(NAV_MS / 2, easing = EmphAccel))

// NavHost(enterTransition = { enterTransition() }, exitTransition = { exitTransition() },
//         popEnterTransition = { popEnterTransition() }, popExitTransition = { popExitTransition() })
```

Top-level tabs (bottom navigation destinations) switch without the slide; see `components/navigation-and-chrome.md`. Predictive back is supported for the player sheet, queue and lyrics (progress-driven scale/translate), see `components/expandable-player-sheet.md`.

---

## 5. Recurring micro-interactions

| Pattern | Spec |
|---|---|
| **Press scale** on cards/buttons | scale to 0.92–0.96 while pressed, `springBouncy` back; read `interactionSource.collectIsPressedAsState()` |
| **Selection pop** (multi-select) | selected card scales to ~0.9–0.95 with `seamlessSelectionScale`, check badge fades/scales in with `springBouncy` |
| **Tab pill bounce** | selected tab: scale 1 → 1.05 → 1 (two tweens of 250ms FastOutSlowIn); its neighbours nudge ±12px and back; colors crossfade 200ms; haptic `TextHandleMove` |
| **Content swap** | `AnimatedContent` (56 uses) with `fadeIn(220) togetherWith fadeOut(90–150)`, often + `scaleIn(0.92)` or a vertical slide for counters |
| **Show/hide** | `AnimatedVisibility` (89 uses): `expandVertically + fadeIn` / `shrinkVertically + fadeOut` for rows and banners; `scaleIn + fadeIn` for badges/FABs |
| **Size changes** | `Modifier.animateContentSize(spring(stiffness = StiffnessMedium))` (22 uses) |
| **List items** | `Modifier.animateItem()` in LazyColumn for insert/remove/reorder (default specs, or `fadeInSpec = tween(220)`) |
| **Loading** | M3 Expressive `LoadingIndicator` (44 uses) / `ContainedLoadingIndicator` (20), `LinearWavyProgressIndicator` (13) instead of plain spinners |
| **Shimmer placeholder** | diagonal gradient sweep, 1 000–1 500ms linear infinite; see `components/lists-cards-and-media.md` |
| **Ambient loops** | `rememberInfiniteTransition` (11 uses) for wave phase, morphing blobs, equalizer bars |
| **Scroll-linked** | collapsing top bars and hero images read `LazyListState` in `graphicsLayer {}` (draw phase), never in composition |

### Press-scale recipe

```kotlin
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.94f): Modifier {
    val isPressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (isPressed) pressed else 1f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press"
    )
    return graphicsLayer { scaleX = s; scaleY = s }
}
```

### Performance rules the app follows

- Read animated values inside `graphicsLayer { }`, `drawBehind { }`, `Modifier.offset { }` (lambda versions) so only the draw/layout phase reruns.
- Pass progress as `() -> Float` lambdas into deep components.
- Use `CompositingStrategy.Offscreen` only while an effect (scale, alpha on stacked layers) is active.
- Cache shapes and paths; rewind and reuse a scratch `Path` in Canvas loops.

---

## 6. Haptics

All haptics go through an app-level switch:

```kotlin
data class AppHapticsConfig(val enabled: Boolean = true, val intensityScale: Float = 1f)
val LocalAppHapticsConfig = staticCompositionLocalOf { AppHapticsConfig() }
val NoOpHapticFeedback = object : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}
// At the root: provide LocalHapticFeedback = if (enabled) real else NoOpHapticFeedback
```

### Which haptic for what

Counts in code: LongPress 21, TextHandleMove 17, SegmentTick 3, ContextClick 3, GestureThresholdActivate 2, Confirm 2, VirtualKey 1, SegmentFrequentTick 1.

| Level | `HapticFeedbackType` | When |
|---|---|---|
| Strong | `Confirm` | the main action of a flow succeeds (save, apply, create) |
| Medium | `ContextClick` | open/close a sheet, choose a suggestion |
| Light | `VirtualKey` | secondary buttons (back, edit) |
| Tick | `SegmentTick` | pick one option among several (segmented buttons, chips) |
| Frequent tick | `SegmentFrequentTick` / `TextHandleMove` | sliders and scrubbing, every step; tab switches; drag-reorder slot changes |
| Threshold | `GestureThresholdActivate` | a drag crosses the point where letting go will act (swipe-to-dismiss, swipe-to-queue, sheet dismiss) |
| Long press | `LongPress` | entering selection mode, opening an item's context sheet, starting a drag |

Rule: **the weight of the haptic follows the weight of the action.** Fire threshold haptics once per crossing (track a boolean), not every frame.

Views outside Compose (widgets, overlay windows) use `View.performHapticFeedback(HapticFeedbackConstants.X)` guarded by the same config (`CLOCK_TICK`, `KEYBOARD_TAP`, `GESTURE_START/END`, `LONG_PRESS`).

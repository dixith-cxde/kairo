# Expandable player sheet and player controls

This file covers the "now playing" surface of the app. It starts as a 64dp floating mini bar above the navigation bar and grows into a full-screen player with one continuous gesture. It also covers everything that lives inside or on top of that surface: transport controls, wavy progress sliders, the toggle row, the queue bottom sheet, the lyrics view and the side panes used on foldables.

The patterns work for any "persistent object that can be peeked and opened", for example:

- a running timer or focus session in a to-do app
- an active call
- a delivery tracker
- a draft that is still being composed
- a workout in progress

Wherever this file says "track", read "the active item".

Stack: Jetpack Compose, Material 3 Expressive (`androidx.compose.material3` 1.5.0-beta02), `androidx.graphics:graphics-shapes`, and `MaterialTheme.motionScheme = MotionScheme.expressive()`.

Theme names used here are defined in the foundations files:

- `RoundedSans` (Google Sans Flex, ROND=100) and `ExpTitleTypography`: see `../foundations/typography.md`
- `AbsoluteSmoothCornerShape(radius, smoothnessAsPercent = 60)`, `ShapeCache` and `MaterialShapes`: see `../foundations/shape.md`
- The colours inside the sheet come from the artwork: see `../foundations/dynamic-color-from-content.md`

All source paths are relative to `app/src/main/java/com/lostf1sh/pixelplayeross/presentation/components/`, unless they start with `ui/` or `presentation/`.

---

## Table of contents

1. [Shared constants](#shared-constants)
2. [PlayerSheet host and state machine](#playersheet-host-and-state-machine)
3. [Vertical drag math](#vertical-drag-math)
4. [Visual interpolation: corners, padding, elevation, overshoot](#visual-interpolation-corners-padding-elevation-overshoot)
5. [Predictive back for the sheet](#predictive-back-for-the-sheet)
6. [Mini bar gestures: swipe to skip, swipe to dismiss, pull down to dismiss](#mini-bar-gestures)
7. [Layer stack: mini layer, full layer, scrim, queue](#layer-stack)
8. [Mini player content](#mini-player-content)
9. [Full player scaffold and top bar](#full-player-scaffold-and-top-bar)
10. [Full player layouts: portrait, compact landscape, two-pane foldable](#full-player-layouts)
11. [Staggered reveal (DelayedContent)](#staggered-reveal-delayedcontent)
12. [Song metadata block](#song-metadata-block)
13. [Hero playback controls](#hero-playback-controls)
14. [Compact playback controls row](#compact-playback-controls-row)
15. [Morphing play/pause icon](#morphing-playpause-icon)
16. [Wavy progress slider and time labels](#wavy-progress-slider-and-time-labels)
17. [Other wavy primitives: WavyMusicSlider, WavyArcSlider, SineWaveLine, PlayerSeekBar](#other-wavy-primitives)
18. [Bottom toggle row and ToggleSegmentButton](#bottom-toggle-row-and-togglesegmentbutton)
19. [Queue bottom sheet](#queue-bottom-sheet)
20. [Queue row with tension swipe-to-dismiss](#queue-row-with-tension-swipe-to-dismiss)
21. [Lyrics view](#lyrics-view)
22. [Embedded panes (foldable right pane)](#embedded-panes)
23. [Performance policies](#performance-policies)
24. [Porting checklist](#porting-checklist)

---

## Shared constants

**Source:** `UnifiedPlayerSheetShared.kt:59`

| Constant | Value | Meaning |
|---|---|---|
| `MiniPlayerHeight` | 64.dp | Height of the collapsed bar. It is also the lower bound of the content-height lerp. |
| `MiniPlayerBottomSpacer` | 8.dp | Gap between the mini bar and the navigation bar. |
| `ANIMATION_DURATION_MS` | 255 | Default expand/collapse tween, the predictive-back cancel tween, and the delay before modals open after a collapse. |
| Collapsed horizontal padding | 12.dp (default) | Inset of the mini bar from the screen edges. FULL_WIDTH nav style uses 14.dp. |
| Initial full-player offset | 24.dp | The full player slides up from 24dp below while it fades in. |
| Expanded Y | 0 | The top of the container. |
| Collapsed Y | `containerHeight - 64dp - bottomMargin - 8dp`, clamped to `[0, containerHeight - 64dp]` | `calculatePlayerSheetCollapsedTargetY` in `PlayerInternalNavigationBar.kt:49`. `bottomMargin` is the nav-bar height (or 0 when the nav bar is hidden), plus the system inset. |

---

## PlayerSheet host and state machine

**Source:** `UnifiedPlayerSheetV2.kt:118`, `scoped/SheetMotionController.kt:14`, `presentation/viewmodel/PlayerSheetState.kt:3`

**Use for:** a persistent bottom card that opens into a full-screen page with one continuous drag.

**Anatomy:**

```
 Collapsed (fraction 0)                       Expanded (fraction 1)
 +---------------------------------------+    +---------------------------------------+
 |               app content             |    | [v] Now Playing        [:] [bt] [B] [Q]|  <- top bar, alpha = f
 |                                       |    |                                       |
 |                                       |    |            hero artwork               |
 |  12dp                            12dp |    |        (edge to edge, weight 1)       |
 | +-----------------------------------+ |    |   Title (headlineSmall Bold)          |
 | |(o) Title               (<)(||)(>)| |    |   Artist (titleMedium 0.7)      [lyr] |
 | |    Artist                         | |    | ~~~~~~~~~~~~~~~~o-------------------- |  <- wavy slider
 | +-----------------------------------+ |    | 1:02                             3:41 |
 |            8dp spacer                 |    | [ <<  pill ] [ >>  pill ] (  ||  )   |  <- hero controls
 | [ nav bar ]                           |    | ( shuffle | repeat | favourite )      |  <- toggle row
 +---------------------------------------+    +---------------------------------------+
   card: primaryContainer, corners 32/10           corners 0, padding 0, no shadow
```

There are two logical states: `enum PlayerSheetState { COLLAPSED, EXPANDED }`. The visual state is continuous and comes from two `Animatable<Float>` values that always move together:

- `translationY`: pixels from the container top. It is 0 when expanded and `collapsedY` when collapsed.
- `expansionFraction`: 0..1. Every visual derives from this value.

**Specs:**

| Property | Value |
|---|---|
| Container | `BoxWithConstraints(fillMaxSize)`; the sheet card is drawn over the app content |
| Card background | `miniPlayerScheme.primaryContainer` (the artwork scheme, animated) |
| Card shape | `PlayerSheetDynamicShape`: a `RoundRect` with separate top and bottom radii. It becomes `AbsoluteSmoothCornerShape(r, 60)` only when it is at rest. |
| Card shadow | `(3 * miniReadyAlpha).dp` while collapsed. 0dp when the queue is open, while dragging, while the fraction is animating, or when fraction > 0.18. |
| Card width | `maxWidth - startPadding - endPadding`. The paddings lerp to 0 as it expands. |
| Card height | `lerp(64dp, containerHeight, effectiveFraction)` |
| Click | `clickable(indication = null)`: tapping the collapsed bar expands it. Tapping the expanded background collapses it only if the "tap background closes player" preference is on. |
| Semantics | `contentDescription` plus the test tags `player_sheet_collapsed` / `player_sheet_expanded` |
| Two-pane mode | `widthClass >= MEDIUM && !compactHeight && screenWidth >= 660dp`. The queue and lyrics move into a right pane instead of the bottom sheet. |

**States & motion:**

| Transition | Spec |
|---|---|
| Expand (tap, or a drag that resolves to expand) | `translationY` and `fraction` run in parallel under one `MutatorMutex`, both with `tween(255, FastOutSlowInEasing)` |
| Collapse after a drag | `spring(dampingRatio = lerp(1.0, 0.75, fraction), stiffness = Spring.StiffnessLow)` with the release velocity. A collapse from high up bounces a little; one from near the bottom does not. |
| Expand overshoot (state change) | `overshootScaleY` keyframes: `durationMillis = 50` with keys `1.0 at 0`, `1.05 at 125`, `1.0 at 250`. The keyframe times are past the duration, so the effect is a very short stretch. Copy it as written, or use 250ms if you want a visible stretch. |
| Collapse squash (state change from expanded) | snap `overshootScaleY` to 0.96, then `spring(DampingRatioMediumBouncy, StiffnessLow)` back to 1 |
| Collapse squash (drag release) | animate `overshootScaleY` to `lerp(1, 0.97, fraction)`, then `spring(MediumBouncy, StiffnessVeryLow)` back to 1 |
| `transformOrigin` for the scale | `(0.5, 1.0)`, so the card stretches up from its bottom edge |
| Haptics | none on expand or collapse. Gesture thresholds have their own haptics (see the gesture sections). |

`SheetMotionController` API, which is worth copying as is:

- `animateTo(targetExpanded, spec, initialVelocity)`: runs Y and fraction in parallel. The fraction velocity is `initialVelocity / (collapsedY - expandedY)`.
- `snapTo(fraction)`: snaps both values.
- `syncToExpansion(fraction)`: sets `Y = collapsedY + (expandedY - collapsedY) * fraction`. Use it when the collapsed Y changes, for example when the nav bar hides.

**Compose recipe:**

```kotlin
enum class SheetValue { Collapsed, Expanded }

@Stable
class ExpandableSheetState {
    val fraction = Animatable(0f)            // 0 = mini bar, 1 = full screen
    val translationY = Animatable(0f)        // px from container top
    val overshootY = Animatable(1f)          // vertical stretch/squash
    var collapsedY by mutableFloatStateOf(0f); private set
    var value by mutableStateOf(SheetValue.Collapsed); private set
    var isDragging by mutableStateOf(false); internal set
    private val mutex = MutatorMutex()

    suspend fun updateCollapsedY(y: Float) {
        collapsedY = y
        if (!isDragging) translationY.snapTo(y + (0f - y) * fraction.value)
    }

    suspend fun animateTo(
        target: SheetValue,
        yVelocity: Float = 0f,
        spec: AnimationSpec<Float> = tween(255, easing = FastOutSlowInEasing),
    ) = mutex.mutate {
        value = target
        val expand = target == SheetValue.Expanded
        val range = collapsedY.coerceAtLeast(1f)
        coroutineScope {
            launch { translationY.animateTo(if (expand) 0f else collapsedY, spec, yVelocity) }
            // Y going down means fraction going down.
            launch { fraction.animateTo(if (expand) 1f else 0f, spec, -yVelocity / range) }
        }
    }

    suspend fun dragTo(newY: Float, newFraction: Float) = mutex.mutate {
        translationY.snapTo(newY); fraction.snapTo(newFraction)
    }
}

@Composable
fun ExpandablePlayerSheet(
    state: ExpandableSheetState,
    bottomReserved: Dp,                       // nav bar height + system inset
    modifier: Modifier = Modifier,
    collapsedPadding: Dp = 12.dp,
    collapsedTopCorner: Dp = 32.dp,
    collapsedBottomCorner: Dp = 32.dp,
    miniContent: @Composable () -> Unit,
    fullContent: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val containerH = maxHeight
        val collapsedY = with(density) {
            (containerH - 64.dp - bottomReserved - 8.dp).toPx()
                .coerceIn(0f, (containerH - 64.dp).toPx())
        }
        LaunchedEffect(collapsedY) { state.updateCollapsedY(collapsedY) }

        val f = state.fraction.value
        val pad = lerp(collapsedPadding, 0.dp, f)
        val top = lerp(collapsedTopCorner, 0.dp, f)
        val bottom = lerp(collapsedBottomCorner, 0.dp, f)
        val shape = RoundedCornerShape(top, top, bottom, bottom)
        val shadow = if (state.isDragging || state.fraction.isRunning || f > 0.18f) 0.dp else 3.dp

        Box(
            Modifier
                .offset { IntOffset(0, state.translationY.value.roundToInt()) }
                .padding(horizontal = pad)
                .fillMaxWidth()
                .height(lerp(64.dp, containerH, f))
                .graphicsLayer {
                    scaleY = state.overshootY.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .shadow(shadow, shape)
                .background(MaterialTheme.colorScheme.primaryContainer, shape)
                .clip(shape)
                .sheetVerticalDrag(state, scope)           // see "Vertical drag math"
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = state.value == SheetValue.Collapsed,
                ) { scope.launch { state.animateTo(SheetValue.Expanded) } }
        ) {
            // Full layer: always measured at full height so it never re-lays out mid-drag.
            if (f > 0.015f) {
                Box(
                    Modifier
                        .requiredHeight(containerH)
                        .zIndex(if (f >= 0.5f) 1f else 0f)
                        .graphicsLayer {
                            val a = ((state.fraction.value - 0.25f).coerceIn(0f, 0.75f)) / 0.75f
                            alpha = a
                            translationY = lerp(24.dp.toPx(), 0f, a)
                        }
                ) { fullContent() }
            }
            // Mini layer: fades out over the first half of the travel.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .zIndex(if (f < 0.5f) 1f else 0f)
                    .graphicsLayer { alpha = (1f - 2f * state.fraction.value).coerceIn(0f, 1f) }
            ) { miniContent() }
        }
        BackHandler(enabled = state.value == SheetValue.Expanded) {
            scope.launch { state.animateTo(SheetValue.Collapsed) }
        }
    }
}
```

**Porting notes:**

- Keep the logical state, which is persisted and drives back handling, separate from the visual fraction. Everything visual reads only the fraction.
- In production, read `fraction.value` inside `graphicsLayer {}` or `Modifier.layout {}` lambdas, not in composition. The app does this through `*Provider: () -> Float` parameters, so a drag never recomposes the tree. The recipe reads it in composition for clarity.
- The app measures the inner content at the full sheet width (card width plus both paddings) and offsets it by `-startPadding` once fraction > 0 (`PlayerSheetHorizontalLayout.kt`). This stops text and art from reflowing while the padding shrinks. Do the same if your full content has width-dependent layout.
- Draw the nav bar after the sheet so it sits on top; otherwise the sheet's container steals its taps.

---

## Vertical drag math

**Source:** `scoped/SheetVerticalDragMath.kt`, `scoped/SheetVerticalDragGestureHandler.kt:37`, `scoped/SheetVerticalDragGestureHandler.kt:302` (`Modifier.playerSheetVerticalDragGesture`)

**Use for:** turning a finger drag on the card into Y and fraction, then deciding expand or collapse on release.

**Anatomy:**

```
 expandedY - 0.2*mini  ......  overscroll top (rubber room)
 expandedY = 0         ======  fully open
        |
        |  fraction = initialFraction + (initialY - newY) / (collapsedY - expandedY)
        |
 collapsedY            ======  mini bar
 collapsedY + 0.2*mini ......  overscroll bottom
```

**Specs:**

| Rule | Value |
|---|---|
| Y while dragging | `(Y + dy)` clamped to `[expandedY - 64dp*0.2, collapsedY + 64dp*0.2]` |
| Fraction while dragging | `initialFraction + (initialY - newY) / (collapsedY - expandedY)`, clamped to 0..1 |
| Velocity source | Velocity is tracked from the accumulated drag, not from pointer positions, because the card moves under the finger. |
| Release decision 1 | The sheet was expanded and the accumulated drag is <= 0 (upward, or none): stay EXPANDED. |
| Release decision 2 | `abs(accumulatedDrag) > 5dp`: the direction decides (down = collapse). |
| Release decision 3 | `abs(velocity) > 150 px/s`: the direction decides. |
| Release decision 4 | Otherwise expand if `fraction > 0.5`. |
| Expand animation | the default `tween(255, FastOutSlowIn)` |
| Collapse animation | `spring(lerp(1.0, 0.75, fraction), StiffnessLow)` with the release velocity, plus a squash to `lerp(1, 0.97, fraction)` that springs back with `(MediumBouncy, StiffnessVeryLow)` |
| Hand-off to the queue | When fully expanded (f >= 0.99), an upward drag of more than 4dp on the full player's Scaffold starts a queue-sheet drag instead. The bottom exclusion zone is `max(20dp, navInset + 8dp)`, to leave the system gesture area alone. A quick flick is `velocity < -520` with more than 8dp of travel. |

**States & motion:** see the table above. There is no haptic on the vertical drag itself.

**Compose recipe:**

```kotlin
fun Modifier.sheetVerticalDrag(
    state: ExpandableSheetState,
    scope: CoroutineScope,
    miniHeight: Dp = 64.dp,
): Modifier = pointerInput(state) {
    val tracker = VelocityTracker()
    var startY = 0f
    var startF = 0f
    var acc = 0f
    val overscroll = miniHeight.toPx() * 0.2f
    detectVerticalDragGestures(
        onDragStart = {
            tracker.resetTracking()
            startY = state.translationY.value
            startF = state.fraction.value
            acc = 0f
            state.isDragging = true
        },
        onVerticalDrag = { change, dy ->
            change.consume()
            acc += dy
            // Track the accumulated value: the card moves under the finger.
            tracker.addPosition(change.uptimeMillis, Offset(0f, acc))
            val range = (state.collapsedY - 0f).coerceAtLeast(1f)
            val newY = (startY + acc).coerceIn(-overscroll, state.collapsedY + overscroll)
            val newF = (startF + (startY - newY) / range).coerceIn(0f, 1f)
            scope.launch { state.dragTo(newY, newF) }
        },
        onDragEnd = {
            state.isDragging = false
            val v = tracker.calculateVelocity().y
            val f = state.fraction.value
            val expand = when {
                state.value == SheetValue.Expanded && acc <= 0f -> true
                abs(acc) > 5.dp.toPx() -> acc < 0f
                abs(v) > 150f -> v < 0f
                else -> f > 0.5f
            }
            scope.launch {
                if (expand) {
                    state.animateTo(SheetValue.Expanded, v)
                } else {
                    launch {
                        state.overshootY.animateTo(lerp(1f, 0.97f, f))
                        state.overshootY.animateTo(
                            1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessVeryLow)
                        )
                    }
                    state.animateTo(
                        SheetValue.Collapsed, v,
                        spring(lerp(Spring.DampingRatioNoBouncy, Spring.DampingRatioLowBouncy, f),
                            Spring.StiffnessLow),
                    )
                }
            }
        },
        onDragCancel = {
            state.isDragging = false
            scope.launch { state.animateTo(state.value) }
        },
    )
}
```

**Porting notes:**

- The 5dp distance rule runs before the velocity rule. A slow but deliberate drag therefore follows the drag direction, even below the 50% mark. This is what makes the sheet feel "obedient".
- If the full page contains scrollable content, attach this modifier only to non-scrolling regions (header, artwork, controls), or use a `NestedScrollConnection` as the queue sheet does.

---

## Visual interpolation: corners, padding, elevation, overshoot

**Source:** `scoped/SheetVisualState.kt`, `scoped/SheetInteractionState.kt:139` (`PlayerSheetDynamicShape`)

**Use for:** making the card morph from a floating pill into a full-bleed page.

**Anatomy:**

```
  f=0                          f=0.5                       f=1
  ( ===== 32/10 corners ===== )  [ === 16/5 corners === ]   [===== 0 corners ======]
   ^ 12dp inset each side         ^ 6dp inset              ^ edge to edge
```

**Specs:**

| Property | Formula |
|---|---|
| `effectiveFraction` | `fraction * (1 - predictiveBackProgress)` |
| Visual translationY | `Y * (1 - p) + collapsedY * p`, where `p` is predictive-back progress |
| Content height | `lerp(64dp, containerHeight, effectiveFraction)` |
| Top corner radius | `lerp(collapsedTop, 0dp, effectiveFraction)`. `collapsedTop` is 32dp when the nav bar is hidden, the nav bar's own corner radius for the DEFAULT nav style, and 32dp for FULL_WIDTH. |
| Bottom corner radius | `lerp(collapsedBottom, 0dp, effectiveFraction)`. `collapsedBottom` is 32dp when the nav bar is hidden, 10dp for DEFAULT (the bar "docks" onto the nav bar), and 32dp for FULL_WIDTH. |
| Bottom corner while dismiss-dragging | `lerp(10dp, navRadius, swipeDismissProgress)`, so the docked corner rounds out as you swipe the bar away |
| Horizontal padding | `lerp(collapsedPadding, 0dp, effectiveFraction)`; FULL_WIDTH forces 14dp |
| Shape type | A `RoundRect` path while dragging or animating. `AbsoluteSmoothCornerShape(r, 60)` only when smooth corners are enabled, nothing is moving, and both radii are > 1dp. Squircles are costly to rebuild every frame. |
| Shadow | See the host section: 3dp collapsed and at rest, otherwise 0 |

**States & motion:** every value is a pure function of the fraction, so the values have no animations of their own.

**Compose recipe:**

```kotlin
@Immutable
data class SheetVisuals(
    val topCorner: Dp,
    val bottomCorner: Dp,
    val horizontalPadding: Dp,
    val contentHeight: Dp,
    val translationY: Float,
)

fun resolveSheetVisuals(
    fraction: Float,
    predictiveBack: Float,          // 0..1
    y: Float,
    collapsedY: Float,
    containerHeight: Dp,
    collapsedTop: Dp = 32.dp,
    collapsedBottom: Dp = 10.dp,
    collapsedPadding: Dp = 12.dp,
    miniHeight: Dp = 64.dp,
): SheetVisuals {
    val e = fraction * (1f - predictiveBack)
    return SheetVisuals(
        topCorner = lerp(collapsedTop, 0.dp, e),
        bottomCorner = lerp(collapsedBottom, 0.dp, e),
        horizontalPadding = lerp(collapsedPadding, 0.dp, e),
        contentHeight = lerp(miniHeight, containerHeight, e),
        translationY = y * (1f - predictiveBack) + collapsedY * predictiveBack,
    )
}

/** Cheap shape while moving, squircle at rest. */
class DynamicSheetShape(
    private val top: () -> Float,       // px
    private val bottom: () -> Float,    // px
    private val atRest: () -> Boolean,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val t = top(); val b = bottom()
        if (atRest() && t > density.density && b > density.density) {
            return AbsoluteSmoothCornerShape(
                cornerRadiusTL = with(density) { t.toDp() }, smoothnessAsPercentTL = 60,
                cornerRadiusTR = with(density) { t.toDp() }, smoothnessAsPercentTR = 60,
                cornerRadiusBL = with(density) { b.toDp() }, smoothnessAsPercentBL = 60,
                cornerRadiusBR = with(density) { b.toDp() }, smoothnessAsPercentBR = 60,
            ).createOutline(size, layoutDirection, density)
        }
        return Outline.Rounded(
            RoundRect(
                Rect(Offset.Zero, size),
                topLeft = CornerRadius(t), topRight = CornerRadius(t),
                bottomLeft = CornerRadius(b), bottomRight = CornerRadius(b),
            )
        )
    }
}
```

**Porting notes:**

- Folding predictive-back progress into `effectiveFraction` means one formula serves both a drag and a back gesture.
- If your app has no bottom nav, use 32dp for both collapsed corners and a 16dp bottom margin.

---

## Predictive back for the sheet

**Source:** `scoped/PlayerSheetPredictiveBackHandler.kt:22`

**Use for:** letting the Android 14+ back gesture preview the collapse before it commits.

**Anatomy:** while the back gesture is in progress, the open page shrinks toward the mini-bar position: the corners grow back, the padding comes back, and the card slides down. All of this happens through `effectiveFraction`.

**Specs:**

| Item | Value |
|---|---|
| API | `PredictiveBackHandler` (activity-compose) on API 34+, plain `BackHandler` below that |
| Enabled when | there is content, the sheet is EXPANDED, no drag is active, and the queue is not open. On foldables it is enabled even with the queue open, because the queue is a pane there. |
| Progress mapping | `predictiveBackProgress.snapTo(event.progress)` on each event |
| Commit | snap `Y = lerp(expandedY, collapsedY, p)` and `fraction = 1 - p`, set progress to 1, call collapse, then reset progress to 0 |
| Cancel | `progress.animateTo(0f, tween(255))` |

**States & motion:** cancel uses `tween(255)`. The commit continues with the normal collapse animation from the previewed position, so nothing jumps.

**Compose recipe:**

```kotlin
@Composable
fun SheetPredictiveBack(
    state: ExpandableSheetState,
    backProgress: Animatable<Float, AnimationVector1D>,
    enabled: Boolean,
) {
    val scope = rememberCoroutineScope()
    if (Build.VERSION.SDK_INT >= 34) {
        PredictiveBackHandler(enabled = enabled) { events ->
            try {
                events.collect { e -> backProgress.snapTo(e.progress) }
                // Commit: bake the previewed position into the real state, then collapse.
                val p = backProgress.value
                state.dragTo(lerp(0f, state.collapsedY, p), 1f - p)
                backProgress.snapTo(0f)
                state.animateTo(SheetValue.Collapsed)
            } catch (e: CancellationException) {
                scope.launch { backProgress.animateTo(0f, tween(255)) }
                throw e
            }
        }
    } else {
        BackHandler(enabled) { scope.launch { state.animateTo(SheetValue.Collapsed) } }
    }
}
```

**Porting notes:** feed `backProgress.value` into `resolveSheetVisuals(predictiveBack = ...)`. The queue and lyrics have their own handlers. They shrink differently; see their sections.

---

## Mini bar gestures

There are three horizontal and vertical gestures on the collapsed bar. Which gestures are active depends on the "swipe to skip" preference:

| Preference | Horizontal gesture | Downward drag on the bar |
|---|---|---|
| swipe-to-skip ON | `MiniPlayerSkipGestureHandler`: a carousel-like swap to the next or previous item | pull down to dismiss (stop playback, with undo) |
| swipe-to-skip OFF | `MiniPlayerDismissGestureHandler`: a tension drag. A short swipe triggers previous/next; a long swipe flings the bar off screen to dismiss it. | none |

### MiniBarSwipeToSkip

**Source:** `scoped/MiniPlayerSkipGestureHandler.kt:56`

**Use for:** swiping a persistent card left or right to move to the next or previous item, with the new content sliding in from the other side.

**Anatomy:**

```
 1. drag (rubber band)      2. exit                          3. enter
 <---- [ Title A ]          [ Title A ] --> 0.34W, fades     [ Title B ] slides in from the
                            out in the swipe direction       opposite side (snap to -dir*0.26W,
                                                             spring to 0, fade in)
```

**Specs:**

| Property | Value |
|---|---|
| Visual offset while dragging | `travel * tanh(acc / travel)`, `travel = 0.5 * screenWidth` (soft rubber band) |
| Commit distance | `0.22 * screenWidth` |
| Fling commit | `abs(velocity) >= 620 px/s` and at least `0.05 * screenWidth` of travel in the same direction |
| Direction mapping | left = next, right = previous (it forces previous even past 3s, so it does not restart the track) |
| Haptic | `HapticFeedbackType.TextHandleMove` each time the commit distance is crossed, in either direction |
| Exit | `translationX -> dir * 0.34W` with `tween(130, FastOutLinearInEasing)`, in parallel with `alpha -> 0` using `tween(110, LinearEasing)` |
| Swap | call skip, then snap `translationX = -dir * 0.26W` |
| Enter | `translationX -> 0` with `spring(0.85f, StiffnessMediumLow)`, in parallel with `alpha -> 1` using `tween(190, LinearOutSlowInEasing)` |
| Cancel | `spring(DampingRatioMediumBouncy, StiffnessMedium)` back to 0 |
| Re-entrancy | drags are ignored while a swap is running |

**States & motion:** as in the table.

**Compose recipe:**

```kotlin
class SwipeToSkipState(private val scope: CoroutineScope, private val widthPx: Float) {
    val offsetX = Animatable(0f)
    val alpha = Animatable(1f)
    private var acc = 0f
    private var swapping = false
    private var pastCommit = false
    private val travel get() = widthPx * 0.5f

    fun onDrag(dx: Float, haptics: HapticFeedback) {
        if (swapping) return
        acc += dx
        val nowPast = abs(acc) >= widthPx * 0.22f
        if (nowPast != pastCommit) {
            pastCommit = nowPast
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        scope.launch { offsetX.snapTo(travel * tanh(acc / travel)) }
    }

    fun onRelease(velocityX: Float, onNext: () -> Unit, onPrevious: () -> Unit) {
        if (swapping) return
        val fling = abs(velocityX) >= 620f && abs(acc) >= widthPx * 0.05f &&
            sign(velocityX) == sign(acc)
        val commit = abs(acc) >= widthPx * 0.22f || fling
        val dir = sign(acc)                     // -1 = left = next
        acc = 0f; pastCommit = false
        if (!commit || dir == 0f) {
            scope.launch { offsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) }
            return
        }
        swapping = true
        scope.launch {
            coroutineScope {
                launch { offsetX.animateTo(dir * widthPx * 0.34f, tween(130, easing = FastOutLinearInEasing)) }
                launch { alpha.animateTo(0f, tween(110, easing = LinearEasing)) }
            }
            if (dir < 0f) onNext() else onPrevious()
            offsetX.snapTo(-dir * widthPx * 0.26f)
            coroutineScope {
                launch { offsetX.animateTo(0f, spring(0.85f, Spring.StiffnessMediumLow)) }
                launch { alpha.animateTo(1f, tween(190, easing = LinearOutSlowInEasing)) }
            }
            swapping = false
        }
    }
}

// Usage on the mini bar card (only while collapsed):
// Modifier
//   .graphicsLayer { translationX = skip.offsetX.value; alpha = skip.alpha.value }
//   .pointerInput(Unit) {
//       val vt = VelocityTracker(); var a = 0f
//       detectHorizontalDragGestures(
//           onDragStart = { vt.resetTracking(); a = 0f },
//           onHorizontalDrag = { c, dx -> c.consume(); a += dx
//               vt.addPosition(c.uptimeMillis, Offset(a, 0f)); skip.onDrag(dx, haptics) },
//           onDragEnd = { skip.onRelease(vt.calculateVelocity().x, onNext, onPrevious) },
//       )
//   }
```

**Porting notes:** in a to-do app, this pattern fits "swipe the active-task bar to move to the next task in today's list". The tanh rubber band keeps the bar on screen however far the finger goes.

### MiniBarTensionSwipe (transport or dismiss)

**Source:** `scoped/MiniPlayerDismissGestureHandler.kt:97`, `scoped/MiniPlayerDismissGestureHandler.kt:294`

**Use for:** a horizontal swipe that resists at first so it is not triggered by accident, then tracks the finger. A short swipe triggers an action; a long swipe flings the item away.

**Anatomy:**

```
 |<- 0..100dp: TENSION (bar moves at most 30dp) ->|<- SNAPPING ->|<- FREE_DRAG (1:1) ->|
       resist                                         haptic        follows finger
```

**Specs:**

| Phase | Behaviour |
|---|---|
| IDLE -> TENSION | on drag start |
| TENSION | while `abs(acc) < 100dp`: `offset = lerp(0, 30dp, abs(acc)/100dp) * sign(acc)` (snapTo) |
| SNAPPING | one `HapticFeedbackType.LongPress`, then `animateTo(acc, spring(0.8f, StiffnessLow))` |
| FREE_DRAG | `animateTo(acc, spring(DampingRatioNoBouncy, StiffnessHigh))` on every move |
| Release: dismiss | `abs(dx) > 0.4 * screenWidth`: `tween(200, FastOutSlowIn)` to `+-screenWidth`, then dismiss with an undo snackbar, then snap back to 0 |
| Release: none | `abs(dx) > 120dp` (but below the dismiss threshold): no action, spring back |
| Release: transport | `abs(dx) >= 56dp`, or `abs(dx) >= 24dp && abs(v) >= 900 dp/s`: right = previous, left = next (the same in LTR and RTL) |
| Rest animation | `spring(DampingRatioMediumBouncy, StiffnessMedium)` |

**States & motion:** in the table. `isInDismissZone` is exposed as Compose state, so the UI can tint itself when the release would dismiss.

**Compose recipe:** this is the same three-phase pattern as the queue row, which has a full recipe in [Queue row with tension swipe-to-dismiss](#queue-row-with-tension-swipe-to-dismiss). For the mini bar, change the constants as follows:

- tension zone 100dp
- maximum tension offset 30dp
- haptic `LongPress`
- outcomes resolved on release as in the table: transport vs none vs dismiss

**Porting notes:** the 56dp/24dp transport window sits below the 120dp "none" window on purpose. A medium swipe that the user regrets can be released in the dead zone to cancel.

### Pull down to dismiss (collapsed)

**Source:** `scoped/SheetVerticalDragGestureHandler.kt` (the collapsed branch)

**Specs:**

| Item | Value |
|---|---|
| Active when | swipe-to-skip is ON, the sheet is COLLAPSED, and `fraction < 0.01` |
| Travel | `containerHeight - collapsedY + 24dp`, at least 64dp |
| Offset | `dismissOffsetY = min(acc, travel)` for positive (downward) drags only |
| Commit | `acc > travel * 0.38`, or `velocity > 900 && acc > 12dp` |
| Commit animation | `tween(200, FastOutSlowIn)` to `travel`, then dismiss, then snap to 0 |
| Cancel | `spring(DampingRatioMediumBouncy, StiffnessMedium)` to 0 |
| Visual coupling | `swipeDismissProgress = max(abs(offsetX) / (0.4W), offsetY / travel)` feeds the bottom-corner lerp |

---

## Layer stack

**Source:** `UnifiedPlayerSheetLayers.kt`, `UnifiedPlayerOverlaysLayer.kt`, `scoped/SheetOverlayState.kt`

**Use for:** stacking the mini and full layouts inside one card, and placing a modal bottom sheet on top of the open page.

**Anatomy (z order, bottom to top):**

```
  0  app content (NavHost)
  1  player card (shadow, primaryContainer bg, dynamic shape)
       1a full layer   zIndex 1 when f >= 0.5   alpha (f-0.25)/0.75, ty lerp(24dp,0)
       1b mini layer   zIndex 1 when f <  0.5   alpha 1-2f, height 64dp
  2  nav bar (drawn after the sheet, so it gets taps)
  3  queue scrim    colorScheme.scrim * (visualOpen * 0.45)
  4  queue sheet    MaterialTheme(albumColorScheme) { QueueBottomSheet }
  5  modal overlays (save-as-playlist etc.)
```

**Specs:**

| Layer | Rules |
|---|---|
| Mini layer | at the top of the card, height 64dp, `alpha = (1 - 2f).coerceIn(0, 1)`, inset by the current horizontal padding while f > 0. The marquee text scrolls only when `f < 0.01` and playing. |
| Full layer | `requiredHeight(containerHeight)`. graphicsLayer alpha and translationY as above, `scale = lerp(1, 0.972, queueOpenFraction)` (it recedes while the queue is open). Parked at `offset(0, 10000)` when `f <= 0.01`, so it stays composed but cannot be hit or drawn. |
| Colours | The whole card is wrapped in a `CompositionLocalProvider(LocalMaterialTheme provides albumColorScheme)` (a `staticCompositionLocalOf<ColorScheme>`) and a `MaterialTheme(colorScheme = ...)`. Inner components read `MaterialTheme.colorScheme` as usual. |
| Scrim | `visualOpen = (1 - offset/hidden) * (1 - backProgress)`, `alpha = visualOpen * 0.45`, colour `colorScheme.scrim` |
| Occlusion | The queue counts as covering the player when `visualOpen >= 0.08`. The player then pauses its real-time updates (see Performance). |
| Modal sequencing | "Save queue as playlist": close the queue, collapse the player, `delay(255)`, then show the modal, so animations never overlap. |

**Compose recipe:**

```kotlin
@Composable
fun SheetOverlayHost(
    queueOffsetPx: () -> Float,        // 0 = open, hiddenPx = closed
    hiddenPx: () -> Float,
    backProgress: () -> Float,
    onScrimClick: () -> Unit,
    sheetScheme: ColorScheme,
    sheet: @Composable (Modifier) -> Unit,
) {
    val visualOpen by remember {
        derivedStateOf {
            val h = hiddenPx().coerceAtLeast(1f)
            ((1f - queueOffsetPx() / h).coerceIn(0f, 1f)) * (1f - backProgress())
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (visualOpen > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = visualOpen * 0.45f }
                    .background(MaterialTheme.colorScheme.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onScrimClick,
                    )
            )
        }
        MaterialTheme(colorScheme = sheetScheme) {
            sheet(
                Modifier
                    .align(Alignment.BottomCenter)
                    .offset { IntOffset(0, queueOffsetPx().roundToInt()) }
                    .graphicsLayer { alpha = if (visualOpen <= 0f) 0f else 1f }
            )
        }
    }
}
```

**Porting notes:** keep the full layer composed and parked off screen rather than removing it. Re-composing a heavy page at the start of every expand causes the first-frame hitch the app works hard to avoid (see Performance).

---

## Mini player content

**Source:** `UnifiedPlayerSheetShared.kt:70` (`MiniPlayerContentInternal`)

**Use for:** a compact 64dp row with a round thumbnail, two lines of text and three circular actions.

**Anatomy:**

```
 |10|( art 44 )|12| Title (15sp SemiBold)            |8| (<) 8 [||] 8 (>) |12|
 |  |  circle  |  | Artist (13sp, 0.7 alpha)          |  | 36   36   36     |  |
  ^ spinner overlay while connecting/preparing           ^ forced LTR
```

**Specs:**

| Element | Spec |
|---|---|
| Row | `height(64.dp)`, padding start 10dp, end 12dp, `verticalAlignment = CenterVertically` |
| Artwork | 44dp, `CircleShape`, crop |
| Connecting overlay | `LoadingIndicator`, 24dp, colour `onPrimaryContainer` (Expressive shape-morph loader) |
| Preparing overlay | `CircularWavyProgressIndicator`, 24dp |
| Gap | 12dp after the art, 8dp before the controls |
| Title | `titleSmall.copy(fontSize = 15.sp, fontWeight = SemiBold, letterSpacing = (-0.2).sp, fontFamily = RoundedSans)`, colour `onPrimaryContainer`, one line, `AutoScrollingText` (marquee with gradient edges in `primaryContainer`) |
| Artist | `bodySmall.copy(fontSize = 13.sp, letterSpacing = 0.sp, fontFamily = RoundedSans)`, `onPrimaryContainer.copy(alpha = 0.7f)` |
| Controls row | `CompositionLocalProvider(LocalLayoutDirection provides Ltr)`, `spacedBy(8.dp)` |
| Previous / next | 36dp `CircleShape`, background `onPrimary`, icon `Icons.Rounded.SkipPrevious` / `SkipNext` at 22dp tinted `primary` |
| Play / pause | 36dp, `RoundedCornerShape(corner)`, where corner animates to 10dp while playing and 18dp while paused using `MaterialTheme.motionScheme.defaultSpatialSpec()`. Background `primary`, `MorphingPlayPauseIcon` 22dp tinted `onPrimary`. |
| Ripple | `ripple(bounded = false)` |
| Haptics | `TextHandleMove` on previous and play/pause |

**States & motion:** the play button changes corner radius (a square-ish shape while playing reads as "stop-able") and the icon morphs. Appearing on the first item: `alpha 0 -> 1`, `scale 0.985 -> 1`, using `tween(260, FastOutSlowInEasing)`.

**Compose recipe:**

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniBarContent(
    title: String,
    subtitle: String,
    image: @Composable (Modifier) -> Unit,
    isActive: Boolean,                 // "playing"
    isLoading: Boolean,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Row(
        modifier.fillMaxWidth().height(64.dp).padding(start = 10.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            image(Modifier.matchParentSize().clip(CircleShape))
            if (isLoading) LoadingIndicator(Modifier.size(24.dp), color = cs.onPrimaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp, fontFamily = RoundedSans,
                ),
                color = cs.onPrimaryContainer,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp, letterSpacing = 0.sp, fontFamily = RoundedSans,
                ),
                color = cs.onPrimaryContainer.copy(alpha = 0.7f),
            )
        }
        Spacer(Modifier.width(8.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniCircleButton(Icons.Rounded.SkipPrevious, "Previous", cs.onPrimary, cs.primary) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onPrevious()
                }
                val corner by animateDpAsState(
                    if (isActive) 10.dp else 18.dp, MaterialTheme.motionScheme.defaultSpatialSpec(),
                )
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(corner)).background(cs.primary)
                        .clickable(indication = ripple(bounded = false),
                            interactionSource = remember { MutableInteractionSource() }) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle()
                        },
                    contentAlignment = Alignment.Center,
                ) { MorphingPlayPauseIcon(isPlaying = isActive, tint = cs.onPrimary, size = 22.dp) }
                MiniCircleButton(Icons.Rounded.SkipNext, "Next", cs.onPrimary, cs.primary, onNext)
            }
        }
    }
}

@Composable
private fun MiniCircleButton(icon: ImageVector, label: String, bg: Color, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(bg)
            .clickable(indication = ripple(bounded = false),
                interactionSource = remember { MutableInteractionSource() }, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(22.dp), tint = tint) }
}
```

**Porting notes:** for a to-do "active task" bar, use the task's cover or project colour as the circle (or `MaterialShapes.Cookie9Sided` clipped to a colour), with "previous task / complete / next task" as the three actions. Keep the controls row in forced LTR only if the actions are directional media controls.

---

## Full player scaffold and top bar

**Source:** `player/FullPlayerContent.kt:216` (`FullPlayerContent`), top bar at `player/FullPlayerContent.kt:735`

**Use for:** the header of an opened detail page that lives inside a coloured sheet: a collapse chevron on the left and round tonal action buttons on the right.

**Anatomy:**

```
 +-------------------------------------------------------------------+
 | [ (v) ]  Now Playing (cloud)              (:)  (bt)  (bm)  (Q)   |
 |  56x42 box, 42dp circle at end          42dp circles, 6dp gaps,  |
 |                                         14dp end padding         |
 +-------------------------------------------------------------------+
   transparent TopAppBar, alpha = expansion fraction
```

**Specs:**

| Element | Spec |
|---|---|
| Container | M3 `Scaffold` with `containerColor = Transparent` (the sheet card supplies `primaryContainer`) |
| Colour aliases | `playerOnBase = onPrimaryContainer`, `accent = primary`, `onAccent = onPrimary` |
| TopAppBar | `TopAppBarDefaults.topAppBarColors(containerColor = Transparent, titleContentColor = onPrimaryContainer)`; `graphicsLayer { alpha = fraction }` |
| Visibility | hidden when the window height is compact (landscape phones) |
| Title | the text "Now Playing", `labelLargeEmphasized`, `FontWeight.SemiBold`, `padding(start = 18.dp)`. An optional `Icons.Rounded.Cloud` at 16dp, `onPrimaryContainer` 0.6 alpha, start padding 8dp, marks remote streams. |
| Navigation slot | `Box(width 56, height 42, contentAlignment = CenterEnd)` containing a 42dp `CircleShape` with background `onPrimary.copy(alpha = 0.7f)` and the drawable icon `rounded_keyboard_arrow_down` (Material Symbols Rounded "keyboard_arrow_down") tinted `primary` |
| Actions | `Row(padding(end = 14.dp), spacedBy(6.dp))` of 42dp circles in the same style: `Icons.Rounded.MoreVert`, `Icons.Rounded.Bluetooth` or `Icons.Rounded.Speaker`, `Icons.Rounded.Bookmark`, and "queue_music" |
| Active action (two-pane queue open) | background `primary.copy(alpha = 0.9f)`, icon `onPrimary` |

**States & motion:**

| Transition | Spec |
|---|---|
| Top bar enter | `fadeIn(tween(350, FastOutSlowIn)) + slideInVertically({ -it / 2 }, tween(350, FastOutSlowIn))` |
| Top bar exit | `fadeOut(tween(220, FastOutSlowIn)) + slideOutVertically({ -it / 2 }, tween(220, FastOutSlowIn))` |
| Layout switch (portrait, landscape, two-pane) | content alpha `tween(380)` |
| Expansion | alpha tracks the fraction 1:1, with no animation of its own |

**Compose recipe:**

```kotlin
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SheetPageTopBar(
    title: String,
    fraction: () -> Float,
    onCollapse: () -> Unit,
    actions: List<Pair<ImageVector, String>>,
    onAction: (Int) -> Unit,
    activeActionIndex: Int? = null,
    visible: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(350, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(350, easing = FastOutSlowInEasing)) { -it / 2 },
        exit = fadeOut(tween(220, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 2 },
    ) {
        TopAppBar(
            modifier = Modifier.graphicsLayer { alpha = fraction().coerceIn(0f, 1f) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = cs.onPrimaryContainer,
            ),
            title = {
                Text(
                    title, Modifier.padding(start = 18.dp), maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            navigationIcon = {
                Box(Modifier.size(width = 56.dp, height = 42.dp), contentAlignment = Alignment.CenterEnd) {
                    TonalCircle(Icons.Rounded.KeyboardArrowDown, "Collapse", false, onCollapse)
                }
            },
            actions = {
                Row(
                    Modifier.padding(end = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions.forEachIndexed { i, (icon, label) ->
                        TonalCircle(icon, label, i == activeActionIndex) { onAction(i) }
                    }
                }
            },
        )
    }
}

@Composable
private fun TonalCircle(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(42.dp).clip(CircleShape)
            .background(if (active) cs.primary.copy(alpha = 0.9f) else cs.onPrimary.copy(alpha = 0.7f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (active) cs.onPrimary else cs.primary) }
}
```

**Porting notes:** `onPrimary` at 0.7 alpha over `primaryContainer` gives a light, airy chip in both light and dark schemes. Keep it rather than switching to `surfaceContainer`, which loses the artwork tint.

---

## Full player layouts

**Source:** `player/FullPlayerContent.kt:1486` (portrait), `player/FullPlayerContent.kt:1673` (two-pane foldable), compact landscape in the same file

**Use for:** a hero-image detail page with a bottom control deck, in three window classes.

### Portrait

**Anatomy:**

```
 +-----------------------------------------+
 |##### top scrim: primaryContainer 0.7 -> 0 (statusbar + 24dp)
 |                                         |
 |           ARTWORK (fillMaxSize,         |   Box weight(1f)
 |           edge to edge, crop)           |
 |                                         |
 |..... bottom scrim 45% height:           |
 |      0 -> transparent, 0.65 -> 0.85a,   |
 |      1 -> primaryContainer              |
 | 24 Title                         [lyr]  |   metadata: BottomStart, 24dp h-pad
 | 24 Artist                               |
 +-----------------------------------------+
 | 24  ~~~~~~~~~~~~o-----------------  24  |   progress (padding 24 horizontal)
 |     0:42                       3:12     |
 |     [ << ][ >> ](  ||  )                |   controls
 |     ( shuffle | repeat | heart )        |
 +-----------------------------------------+   bottom padding = scaffold inset
```

**Specs:**

| Element | Spec |
|---|---|
| Root | `Column(fillMaxSize, padding(bottom = scaffoldBottomInset), CenterHorizontally)` |
| Hero box | `fillMaxWidth().weight(1f)`. The artwork is a horizontal pager (see Album section below). |
| Top scrim | height `statusBarPadding + 24dp`, `Brush.verticalGradient(primaryContainer.copy(0.7f), Transparent)` |
| Bottom scrim | `fillMaxHeight(0.45f)`, `Brush.verticalGradient(0f to Transparent, 0.65f to primaryContainer.copy(0.85f), 1f to primaryContainer)` |
| Metadata | `Alignment.BottomStart`, `padding(horizontal = 24.dp)` |
| Deck | `Column(fillMaxWidth, padding(horizontal = 24.dp))`: progress section, then controls section |
| Controls section height | hero: `144dp + 94dp` (the hero row plus the toggle row); classic: `182dp` |
| Controls internals | controls, `Spacer(14.dp)`, then the toggle row at `heightIn(66.dp, 86.dp)`, horizontal padding 26dp, bottom padding 6dp |

**Album section (artwork pager):**

| Property | Value |
|---|---|
| `pageWidthFraction` | 1.0 for hero mode, a single item, or the NO_PEEK setting; 0.6 for TWO_PEEK; otherwise 0.8 (neighbours peek in) |
| Paused scale | 0.95 when not in hero mode, `tween(260)` |
| Placeholders | `onPrimaryContainer` at 0.1 alpha (block) and 0.2 alpha (lines) |

### Compact landscape

```
 +-------------------------------------------------------------+
 | 28 [ ARTWORK weight 1 ] 20 [ scrollable column, centered ]  28 |
 |                            Title / Artist      (spacing 8)  |
 |                            ~~~~~~o--------                  |
 |                            [<<][||][>>]       (spacing 12)  |
 +-------------------------------------------------------------+
```

`Row(padding(horizontal = 28.dp))`: the art at `weight(1f)`, a `Spacer(20.dp)`, then `Column(weight(1f), verticalScroll, padding(horizontal = 4, vertical = 8), spacedBy(12.dp), CenterVertically)`. Metadata and progress are grouped with `spacedBy(8.dp)`. There is no top bar.

### Two-pane foldable

**Anatomy:**

```
 closed:            |      [   player column, width min(520dp, max)   ]      |
 open:              | [ player column, half ] 20 [ right pane: queue/lyrics ] |
                      padding 24 / 24 / top 8 / bottom 16
```

| Property | Value |
|---|---|
| Activation | `widthSizeClass >= MEDIUM && !compactHeight && width >= 660dp` |
| Padding | start 24, end 24, top 8, bottom 16 |
| Gap | 20dp |
| Left pane width | lerp from `min(520dp, maxWidth)` (centred) to `(maxWidth - 20dp) / 2`, driven by `Modifier.layout` |
| Left pane x | `translationX = closedX * (1 - progress)` |
| Progress | `animateFloatAsState(tween(280, FastOutSlowInEasing))` |
| Right pane | fixed width (the half width), slides in from 36dp with a fade, clipped to `RoundedCornerShape(24.dp)`. It stays mounted while `progress > 0.005`. |
| Pane swap (queue <-> lyrics) | `AnimatedContent` with `fadeIn(tween(180))` / `fadeOut(tween(140))` |

**Compose recipe (portrait plus the two-pane wrapper):**

```kotlin
@Composable
fun HeroDetailPortrait(
    insets: PaddingValues,
    hero: @Composable (Modifier) -> Unit,
    headline: @Composable () -> Unit,
    deck: @Composable ColumnScope.() -> Unit,
) {
    val fade = MaterialTheme.colorScheme.primaryContainer
    Column(Modifier.fillMaxSize().padding(bottom = insets.calculateBottomPadding())) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            hero(Modifier.fillMaxSize())
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .height(insets.calculateTopPadding() + 24.dp)
                    .background(Brush.verticalGradient(listOf(fade.copy(alpha = 0.7f), Color.Transparent)))
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.45f)
                    .background(Brush.verticalGradient(
                        0f to Color.Transparent, 0.65f to fade.copy(alpha = 0.85f), 1f to fade,
                    ))
            )
            Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 24.dp)) { headline() }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), content = deck)
    }
}

@Composable
fun TwoPaneDetail(
    showSide: Boolean,
    main: @Composable () -> Unit,
    side: @Composable () -> Unit,
) {
    val p by animateFloatAsState(if (showSide) 1f else 0f, tween(280, easing = FastOutSlowInEasing))
    BoxWithConstraints(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)) {
        val d = LocalDensity.current
        val gap = 20.dp
        val open = ((maxWidth - gap) / 2).coerceAtLeast(0.dp)
        val closed = minOf(520.dp, maxWidth)
        val closedX = with(d) { ((maxWidth - closed) / 2).toPx() }
        Box(
            Modifier.fillMaxHeight()
                .layout { m, c ->
                    val w = with(d) { lerp(closed, open, p).roundToPx() }
                    val pl = m.measure(Constraints.fixed(w, c.maxHeight))
                    layout(w, pl.height) { pl.place(0, 0) }
                }
                .graphicsLayer { translationX = closedX * (1f - p) },
            contentAlignment = Alignment.Center,
        ) { main() }
        if (showSide || p > 0.005f) {
            Box(
                Modifier.width(open).fillMaxHeight()
                    .offset { IntOffset(with(d) { (open + gap).roundToPx() }, 0) }
                    .graphicsLayer {
                        alpha = p
                        translationX = (1f - p) * 36.dp.toPx()
                    }
                    .clip(RoundedCornerShape(24.dp))
            ) { side() }
        }
    }
}
```

**Porting notes:** for a task or project detail page, the "hero" can be a cover image, a large `MaterialShapes` badge on a gradient, or a big progress ring. Keep the two scrims: they are what makes white or dark text readable over arbitrary images.

---

## Staggered reveal (DelayedContent)

**Source:** `player/FullPlayerContent.kt:2347`

**Use for:** revealing the sections of a page one after another as the sheet opens, without extra timers.

**Specs:**

| Section | Start threshold |
|---|---|
| Album art | 0.08 |
| Progress | 0.08 |
| Metadata | 0.20 |
| Controls | 0.42 |
| Alpha formula | `((f - start) / (1 - start)).coerceIn(0, 1)` |
| Gate fade (content mounted) | in 260ms, out 140ms |
| Placeholder fade | in 360ms, out 140ms |

The metadata block also applies its own `graphicsLayer { alpha = f; translationY = (1 - f) * 24 }` (in px, not dp).

**Compose recipe:**

```kotlin
@Composable
fun RevealWithFraction(
    fraction: () -> Float,
    start: Float,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    // Mount the real content only once the sheet has opened past the threshold.
    val mounted by remember { derivedStateOf { fraction() > start } }
    Box(modifier.graphicsLayer {
        alpha = ((fraction() - start) / (1f - start)).coerceIn(0f, 1f)
    }) {
        AnimatedVisibility(mounted, enter = fadeIn(tween(260)), exit = fadeOut(tween(140))) { content() }
        AnimatedVisibility(!mounted, enter = fadeIn(tween(360)), exit = fadeOut(tween(140))) { placeholder() }
    }
}
```

**Porting notes:** use thresholds for the order (art first, then text, then controls) rather than `delay()`. The reveal then reverses correctly when the user drags back down.

---

## Song metadata block

**Source:** `player/FullPlayerContent.kt:1852` (`SongMetadataDisplaySection`)

**Use for:** a large title, a subtitle, a transient "busy" chip and one or two trailing actions.

**Anatomy:**

```
 portrait:  | Title (headlineSmall Bold, marquee)          (o busy)  [ lyrics ] |
            | Artist (titleMedium, 0.7)                              48x48     |
 landscape: | Title ...                                    [(lyr ][ que)]      |
                                                            50x42 split pair
```

**Specs:**

| Element | Spec |
|---|---|
| Row | `fillMaxWidth().heightIn(min = 70.dp)`, `spacedBy(12.dp)`, `CenterVertically` |
| Title | `headlineSmall`, Bold, `RoundedSans`, colour `onPrimaryContainer`, one line. `AutoScrollingTextOnDemand` starts its marquee only when `f > 0.99`. |
| Subtitle | `titleMedium`, `onPrimaryContainer.copy(alpha = 0.7f)`, clickable (opens the artist) |
| Busy chip | `Surface(CircleShape, color = onPrimary.copy(alpha = 0.8f), padding(end = 8.dp))`, inner `padding(10.dp)`, `LoadingIndicator(28.dp, color = primary)` |
| Single action | `FilledIconButton(48.dp)`, `containerColor = chip`, `contentColor = chipContent`. When active, the two colours swap. Icon "lyrics" (Material Symbols Rounded). |
| Split pair (landscape) | two `Box(width = 50.dp, height = 42.dp)`. Left: `RoundedCornerShape(topStart = 50, bottomStart = 50, topEnd = 6, bottomEnd = 6)`. Right: the mirror. 6dp gap. Icons "lyrics" and "queue_music". |

**States & motion:**

| Transition | Spec |
|---|---|
| Busy chip in | `scaleIn(0.85f, tween(400, delay 80, FastOutSlowIn)) + fadeIn(tween(300, delay 80))` |
| Busy chip out | `scaleOut(0.85f, tween(300, FastOutSlowIn)) + fadeOut(tween(200))` |
| Block reveal | `alpha = f`, `translationY = (1 - f) * 24px` |

**Compose recipe:**

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailHeadline(
    title: String,
    subtitle: String,
    isBusy: Boolean,
    actionIcon: ImageVector,
    actionActive: Boolean,
    onAction: () -> Unit,
    fraction: () -> Float = { 1f },
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val chip = cs.onPrimary.copy(alpha = 0.8f)
    val chipContent = cs.primary
    Row(
        modifier.fillMaxWidth().heightIn(min = 70.dp)
            .graphicsLayer { val f = fraction(); alpha = f; translationY = (1f - f) * 24f },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title, maxLines = 1, color = cs.onPrimaryContainer,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold, fontFamily = RoundedSans,
                ),
                modifier = Modifier.basicMarquee(),
            )
            Text(
                subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
                color = cs.onPrimaryContainer.copy(alpha = 0.7f),
            )
        }
        AnimatedVisibility(
            visible = isBusy,
            enter = scaleIn(tween(400, 80, FastOutSlowInEasing), initialScale = 0.85f) +
                fadeIn(tween(300, 80)),
            exit = scaleOut(tween(300, easing = FastOutSlowInEasing), targetScale = 0.85f) +
                fadeOut(tween(200)),
        ) {
            Surface(shape = CircleShape, color = chip, modifier = Modifier.padding(end = 8.dp)) {
                Box(Modifier.padding(10.dp)) { LoadingIndicator(Modifier.size(28.dp), color = chipContent) }
            }
        }
        FilledIconButton(
            onClick = onAction,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (actionActive) chipContent else chip,
                contentColor = if (actionActive) chip else chipContent,
            ),
        ) { Icon(actionIcon, null) }
    }
}
```

**Porting notes:** the 50/6 split-pair corners are a reusable "connected button group" look for any two related actions, for example "notes | subtasks".

---

## Hero playback controls

**Source:** `player/FullPlayerContent.kt:1553` (`HeroPlaybackControls`)

**Use for:** an Expressive "button group": one primary circular action and two secondary pills. The pressed button widens with a bounce and its neighbours give way.

**Anatomy:**

```
 |<------------------------------ W ---------------------------------->|
 [   <<   pill   ] 8 [   >>   pill   ] 8 (       ||  circle       )
   h = circle*0.82     h = circle*0.82      d = min(144dp, W*0.5)
   width = (W - circle - 16dp) / 2 each
```

The order is previous pill, next pill, then the play circle at the end.

**Specs:**

| Property | Value |
|---|---|
| Circle diameter | `min(144.dp, maxWidth * 0.5f)` |
| Gap | 8dp |
| Pill width | `(maxWidth - circle - 2 * gap) / 2` |
| Pill height | `circle * 0.82f` |
| Layout | `Row` with `Modifier.weight(w)`. The weights are the dp values of the widths, so they sum correctly. |
| Pressed growth | weight x1.28 (`HERO_PRESS_GROW`) |
| Skip corner | `RoundedCornerShape(percent = 50)` at rest, 30% while pressed |
| Play corner | 50% while playing (circle), 28% while paused (squircle-ish), 22% while pressed |
| Skip colours | `primary` container, `onPrimary` icon (the `transportSkipButtonColors` used in the full player) |
| Play colours | `tertiaryFixedDim` container, `onTertiaryFixed` icon |
| Icons | `Icons.Rounded.SkipPrevious` / `SkipNext` at 30dp; `MorphingPlayPauseIcon` at 36dp |
| Ripple | `ripple()` (bounded) |
| Haptic | `HapticFeedbackType.TextHandleMove` on every tap |

**States & motion:**

| Item | Spec |
|---|---|
| All weight and corner animations | `spring(dampingRatio = 0.5f, stiffness = 600f)` (`heroSpring`) |
| Press pulse | "pressed" stays true for 140ms after release, so a quick tap still shows the full bounce |
| Optimistic state | a tap flips the icon at once. The real state replaces it when it reports, or after 1000ms. |

**Compose recipe:**

```kotlin
private fun <T> heroSpring() = spring<T>(dampingRatio = 0.5f, stiffness = 600f)

@Composable
private fun rememberPulsePress(source: MutableInteractionSource): Boolean {
    val held by source.collectIsPressedAsState()
    var pulse by remember { mutableStateOf(false) }
    LaunchedEffect(held) {
        if (held) pulse = true else if (pulse) { delay(140); pulse = false }
    }
    return held || pulse
}

@Composable
fun HeroActionGroup(
    isOn: Boolean,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryContainer: Color = MaterialTheme.colorScheme.primary,
    secondaryContent: Color = MaterialTheme.colorScheme.onPrimary,
    primaryContainer: Color = MaterialTheme.colorScheme.tertiaryFixedDim,
    primaryContent: Color = MaterialTheme.colorScheme.onTertiaryFixed,
) {
    val haptics = LocalHapticFeedback.current
    var optimistic by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(isOn) { optimistic = null }
    LaunchedEffect(optimistic) { if (optimistic != null) { delay(1_000); optimistic = null } }
    val showOn = optimistic ?: isOn

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = 8.dp
        val circle = minOf(144.dp, maxWidth * 0.5f)
        val pillW = (maxWidth - circle - gap * 2) / 2
        val pillH = circle * 0.82f
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            listOf(
                Triple(Icons.Rounded.SkipPrevious, "Previous", onPrevious),
                Triple(Icons.Rounded.SkipNext, "Next", onNext),
            ).forEach { (icon, label, action) ->
                val src = remember { MutableInteractionSource() }
                val pressed = rememberPulsePress(src)
                val w by animateFloatAsState(pillW.value * if (pressed) 1.28f else 1f, heroSpring())
                val corner by animateIntAsState(if (pressed) 30 else 50, heroSpring())
                Box(
                    Modifier.weight(w).height(pillH)
                        .clip(RoundedCornerShape(percent = corner))
                        .background(secondaryContainer)
                        .clickable(src, ripple()) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); action()
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, label, Modifier.size(30.dp), tint = secondaryContent) }
            }
            val src = remember { MutableInteractionSource() }
            val pressed = rememberPulsePress(src)
            val w by animateFloatAsState(circle.value * if (pressed) 1.28f else 1f, heroSpring())
            val corner by animateIntAsState(
                when { pressed -> 22; showOn -> 50; else -> 28 }, heroSpring(),
            )
            Box(
                Modifier.weight(w).height(circle)
                    .clip(RoundedCornerShape(percent = corner))
                    .background(primaryContainer)
                    .clickable(src, ripple()) {
                        optimistic = !showOn
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggle()
                    },
                contentAlignment = Alignment.Center,
            ) { MorphingPlayPauseIcon(isPlaying = showOn, tint = primaryContent, size = 36.dp) }
        }
    }
}
```

**Porting notes:** in a focus-timer app this becomes "-5 min | +5 min | start/pause". The shape change between paused and playing doubles as a state indicator, so it still reads without colour.

---

## Compact playback controls row

**Source:** `player/AnimatedPlaybackControls.kt:50`

**Use for:** a three-button row in which the tapped button briefly widens and the others compress (the non-hero style, also used in landscape).

**Anatomy:**

```
 ( << )  6  [      ||      ]  6  ( >> )     height 80dp, padding 12/8
 circle      smooth-corner box     circle
 weight 1    weight 1               weight 1    (tapped -> 1.1, others -> 0.65)
```

**Specs:**

| Property | Value |
|---|---|
| Height | 80dp (the default is 90dp) |
| Padding | horizontal 12dp, vertical 8dp |
| Gap | 6dp (`ButtonGap`) |
| Weights | base 1.0, tapped 1.1, others 0.65 |
| Weight spring | the caller passes `pressAnimationSpec`; the full player uses its stable control spec (`tween(240)`) |
| Release | `lastClicked` resets after `releaseDelay = 220ms` |
| Layout | a custom `Layout` that splits the width by the cumulative weights, always LTR |
| Skip buttons | `CircleShape`; defaults are `secondaryContainer` / `onSecondaryContainer`. The full player passes `primary` / `onPrimary`. Icon 32dp. |
| Play button | `AbsoluteSmoothCornerShape(corner, 60)` set inside `graphicsLayer { clip = true; shape = ... }` so the morph does not recompose. Corner is 60dp when paused and 26dp when playing (the parameter names `playPauseCornerPlaying` / `...Paused` are swapped in the source; the visual result is what is listed here), `tween(220, FastOutSlowIn)`. Icon 36dp. |
| Play colours | default `primary` / `onPrimary`; the full player passes `tertiaryFixedDim` / `onTertiaryFixed` |
| Optimistic state | the tap flips the icon at once. After a skip, a "not playing" report is held back for 220ms so the icon does not flicker between tracks. If the player never follows, the real state is restored after 1000ms. |

**Compose recipe:**

```kotlin
@Composable
fun WeightedButtonRow(
    count: Int,
    pressedIndex: Int?,                        // set on tap, clear after 220ms
    modifier: Modifier = Modifier,
    gap: Dp = 6.dp,
    spec: AnimationSpec<Float> = tween(240),
    content: @Composable (index: Int) -> Unit,
) {
    val weights = List(count) { i ->
        animateFloatAsState(
            when (pressedIndex) { null -> 1f; i -> 1.1f; else -> 0.65f }, spec,
        )
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Layout(
            content = { repeat(count) { Box { content(it) } } },
            modifier = modifier,
        ) { measurables, constraints ->
            val gapPx = gap.roundToPx()
            val usable = constraints.maxWidth - gapPx * (count - 1)
            val ws = weights.map { it.value }
            val total = ws.sum()
            var x = 0
            val placed = measurables.mapIndexed { i, m ->
                val w = (usable * ws[i] / total).roundToInt()
                val p = m.measure(Constraints.fixed(w, constraints.maxHeight))
                (x to p).also { x += w + gapPx }
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                placed.forEach { (px, p) -> p.place(px, 0) }
            }
        }
    }
}
// Caller: var pressed by remember { mutableStateOf<Int?>(null) }
// LaunchedEffect(pressed) { if (pressed != null) { delay(220); pressed = null } }
// WeightedButtonRow(3, pressed, Modifier.height(80.dp).padding(12.dp, 8.dp)) { i -> ... }
```

---

## Morphing play/pause icon

**Source:** `player/MorphingPlayPauseIcon.kt:60`

**Use for:** any two-state glyph that should morph its geometry rather than cross-fade, for example play/pause or start/stop timer.

**Anatomy:** the glyph is two quads in a unit square. In "play" they form the two halves of a triangle that meet at a seam. In "pause" they are two bars.

```
 play:  |\          pause: | |  | |
        | \                | |  | |
        |  >               | |  | |
        | /                | |  | |
        |/                 | |  | |
```

**Specs:**

| Quad | Play vertices (x,y) | Pause vertices (x,y) | Rounding |
|---|---|---|---|
| Left | (0.333,0.208) (0.58,0.365) (0.58,0.635) (0.333,0.792) | (0.25,0.208) (0.417,0.208) (0.417,0.792) (0.25,0.792) | play: outer corners 0.07, seam corners unrounded; pause: all 0.07 |
| Right | (0.54,0.34) (0.792,0.485) (0.792,0.515) (0.54,0.66) | (0.583,0.208) (0.75,0.208) (0.75,0.792) (0.583,0.792) | play: seam corners unrounded, tip 0.07; pause: all 0.07 |
| Animation | `animateFloatAsState(if (isPlaying) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())` |
| Draw | `Morph.toPath(progress, androidPath)` for each quad. Combine them, then `scale(size.minDimension, pivot = Offset.Zero)` and `drawPath(tint)`. |
| Semantics | `contentDescription` "Pause" while playing, "Play" while paused |

**Compose recipe:**

```kotlin
private val Round = CornerRounding(0.07f)
private val Seam = CornerRounding.Unrounded
private fun quad(v: FloatArray, r: List<CornerRounding>) = RoundedPolygon(v, perVertexRounding = r)

private val LeftMorph = Morph(
    quad(floatArrayOf(0.333f, 0.208f, 0.58f, 0.365f, 0.58f, 0.635f, 0.333f, 0.792f),
        listOf(Round, Seam, Seam, Round)),
    quad(floatArrayOf(0.25f, 0.208f, 0.417f, 0.208f, 0.417f, 0.792f, 0.25f, 0.792f),
        listOf(Round, Round, Round, Round)),
)
private val RightMorph = Morph(
    quad(floatArrayOf(0.54f, 0.34f, 0.792f, 0.485f, 0.792f, 0.515f, 0.54f, 0.66f),
        listOf(Seam, Round, Round, Seam)),
    quad(floatArrayOf(0.583f, 0.208f, 0.75f, 0.208f, 0.75f, 0.792f, 0.583f, 0.792f),
        listOf(Round, Round, Round, Round)),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MorphingPlayPauseIcon(isPlaying: Boolean, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(
        if (isPlaying) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(),
    )
    val left = remember { android.graphics.Path() }
    val right = remember { android.graphics.Path() }
    val leftC = remember { left.asComposePath() }
    val rightC = remember { right.asComposePath() }
    val glyph = remember { Path() }
    val label = if (isPlaying) "Pause" else "Play"
    Canvas(modifier.size(size).semantics { contentDescription = label }) {
        val t = progress.coerceIn(0f, 1f)
        LeftMorph.toPath(t, left)
        RightMorph.toPath(t, right)
        glyph.reset(); glyph.addPath(leftC); glyph.addPath(rightC)
        scale(this.size.minDimension, pivot = Offset.Zero) { drawPath(glyph, tint) }
    }
}
```

**Porting notes:** this needs `androidx.graphics:graphics-shapes`. `Morph.toPath(progress, android.graphics.Path)` is the extension from `androidx.graphics.shapes`. Paths are reused between frames, so there is no allocation per frame.

---

## Wavy progress slider and time labels

**Source:** `WavySliderExpressive.kt:83`, progress section at `player/FullPlayerContent.kt:2031`

**Use for:** a progress or seek bar whose active track ripples while something is "live" (playing, recording, timer running) and lies flat while paused or dragged.

**Anatomy:**

```
  ~~~~~~~~~~~~~~~~~~~~~~ (o) ------------------------- .
  active: wavy, primary  thumb  inactive: onBase 0.2   stop dot 3dp
                       | gap |
  1:02                                           3:41      <- bodySmall 12sp SemiBold
                [ 24-bit . 96.0 kHz . FLAC ]               <- optional pill chip
```

**Specs:**

| Property | Value |
|---|---|
| Base | M3 Expressive `LinearWavyProgressIndicator` for the track, plus a `Canvas` thumb and custom pointer input |
| Stroke | 5dp, `StrokeCap.Round` (the same stroke for track and indicator) |
| Thumb | idle: a circle with 8dp radius. Dragging: a vertical line `stroke * 1.2` wide and 24dp tall. Morph `tween(250)`. |
| Gap around thumb | idle 6dp; dragging `halfWidth + 1.2dp`. Passed as `gapSize = 2 * gap * (1 + 0.1573 * amp^2)` to compensate for the wave. |
| Stop indicator | 3dp |
| Wavelength | `WavyProgressIndicatorDefaults.LinearDeterminateWavelength` |
| Wave speed | half the wavelength. Set to 0dp once the wave has flattened (1.5s after pausing), so a paused screen stops redrawing. |
| Amplitude | fraction 1 while `enabled && playing && !dragging`, otherwise 0. The indicator animates it itself; pass the target, not an animated value. |
| Container height | `max(LinearContainerHeight, max(thumbRadius*2, 24dp))` |
| Colours (full player) | active `primary`, inactive `onPrimaryContainer.copy(alpha = 0.2f)`, thumb `primary` |
| Padding | vertical 8dp |
| Direction | always LTR |
| Semantics | `progressBarRangeInfo` plus a `setProgress` action, step 0.01 |
| Haptic | the caller fires a tick each time the value crosses a 1/20 step while dragging |
| Rendered progress smoothing | each new position is tweened over `0.9 * interval since the last update` (interval clamped to 1..250ms). Jumps larger than 0.1 snap. |
| Position sampling | 180ms while expanded and playing, otherwise 500ms, and 800ms while paused |
| Seek hold | after a seek, the slider shows the seek target until playback is within 0.04 of it, or 5s have passed |
| Time labels | `bodySmall.copy(fontSize = 12.sp, fontWeight = SemiBold)`, colour `onPrimaryContainer`, `Row(SpaceBetween)`, forced LTR |
| Info chip | `CircleShape` pill, background `textColor.copy(alpha = 0.14f)`, `labelSmall` 11sp Medium, padding 10dp horizontal and 3dp vertical, kept 58dp clear of each time label |

**States & motion:** amplitude follows the M3 default (`ProgressIndicatorDefaults.ProgressAnimationSpec`). The thumb morph uses `tween(250)`. The gap is derived directly from the thumb morph fraction.

**Compose recipe:**

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WavySeekBar(
    progress: () -> Float,                 // 0..1
    onSeek: (Float) -> Unit,
    isLive: Boolean,
    modifier: Modifier = Modifier,
    active: Color = MaterialTheme.colorScheme.primary,
    inactive: Color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val shown = if (dragging) dragValue else progress()
    val thumbT by animateFloatAsState(if (dragging) 1f else 0f, tween(250))
    val haptics = LocalHapticFeedback.current
    val amp = if (isLive && !dragging) 1f else 0f
    // Stop the wave phase animation 1.5s after it goes flat.
    var frozen by remember { mutableStateOf(amp == 0f) }
    LaunchedEffect(amp) { if (amp > 0f) frozen = false else { delay(1_500); frozen = true } }
    val stroke = with(LocalDensity.current) { Stroke(5.dp.toPx(), cap = StrokeCap.Round) }
    val gap = lerp(6.dp, lerp(8.dp, 3.dp, thumbT) + 1.2.dp, thumbT)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier.fillMaxWidth().height(24.dp).padding(horizontal = 8.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true; dragValue = (it.x / size.width).coerceIn(0f, 1f) },
                        onHorizontalDrag = { c, _ ->
                            val v = (c.position.x / size.width).coerceIn(0f, 1f)
                            if ((v * 20).toInt() != (dragValue * 20).toInt())
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            dragValue = v
                        },
                        onDragEnd = { onSeek(dragValue); dragging = false },
                        onDragCancel = { dragging = false },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            LinearWavyProgressIndicator(
                progress = { shown },
                modifier = Modifier.fillMaxWidth(),
                color = active, trackColor = inactive,
                stroke = stroke, trackStroke = stroke,
                gapSize = gap * 2f,
                stopSize = 3.dp,
                amplitude = { p -> if (p > 0f) amp else 0f },
                waveSpeed = if (amp > 0f || !frozen)
                    WavyProgressIndicatorDefaults.LinearDeterminateWavelength / 2f else 0.dp,
            )
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width * shown
                val h = lerp(16.dp.toPx(), 24.dp.toPx(), thumbT)
                val w = lerp(16.dp.toPx(), 5.dp.toPx() * 1.2f, thumbT)
                drawRoundRect(
                    active, topLeft = Offset(x - w / 2, center.y - h / 2), size = Size(w, h),
                    cornerRadius = CornerRadius(w / 2),
                )
            }
        }
    }
}
```

**Porting notes:**

- For a task timer, `isLive = timer running`.
- For a plain progress display with no seeking, drop the pointer input and the thumb.
- Freeze the wave speed when the wave is idle, or a paused screen will redraw at the display refresh rate.

---

## Other wavy primitives

These are older or alternative primitives that remain in the codebase. Use them when the M3 wavy indicator does not fit.

| Component | Source | Spec summary |
|---|---|---|
| WavyMusicSlider | `WavyMusicSlider.kt:67` | Custom-drawn wave over an invisible M3 `Slider` that handles input. Track 6dp, thumb radius 8dp, wave amplitude 3dp, wavelength 80dp. The phase loops over 2000ms (`infiniteRepeatable(tween(2000, LinearEasing))`). Amplitude `tween(300)`. 4dp gap around the thumb. The path is built from quadratic segments, 20 samples per cycle. Haptic every 1/50. |
| WavyArcSlider | `WavyArcSlider.kt:45` | A circular dial: start angle 135 degrees, sweep 270 degrees, track 4dp, thumb 16dp that scales x1.2 while dragged. The active arc carries a radial wave, amplitude 2dp and wavelength 20dp. Haptic `CLOCK_TICK` every 1%. Good for timer or volume dials. |
| SineWaveLine | `subcomps/SineWaveLine.kt:33` | A decorative animated sine line: `rememberInfiniteTransition` phase 0..2pi over 2000ms, sampled at 400 points. |
| PlayerSeekBar | `subcomps/PlayerSeekBar.kt:43` | A pill container with 8dp shadow, padding 16dp and a wavelength of 30dp. |

The dependency `ir.mahozad.multiplatform:wavy-slider` is declared in `libs.versions.toml` but no Kotlin code uses it. Do not port it.

**Compose recipe (WavyArcSlider core, for a dial):**

```kotlin
@Composable
fun WavyArcDial(
    value: Float,                      // 0..1
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    active: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    val view = LocalView.current
    var dragging by remember { mutableStateOf(false) }
    val thumbScale by animateFloatAsState(if (dragging) 1.2f else 1f)
    Canvas(
        modifier.aspectRatio(1f).pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { dragging = true }, onDragEnd = { dragging = false },
            ) { change, _ ->
                val c = Offset(size.width / 2f, size.height / 2f)
                val d = change.position - c
                var deg = Math.toDegrees(atan2(d.y, d.x).toDouble()).toFloat()
                deg = (deg - 135f + 360f) % 360f
                if (deg <= 270f) {
                    val v = deg / 270f
                    if ((v * 100).toInt() != (value * 100).toInt())
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onValueChange(v)
                }
            }
        }
    ) {
        val strokePx = 4.dp.toPx()
        val r = size.minDimension / 2f - 16.dp.toPx()
        drawArc(track, 135f, 270f, false, topLeft = center - Offset(r, r), size = Size(r * 2, r * 2),
            style = Stroke(strokePx, cap = StrokeCap.Round))
        val wave = Path()
        val sweep = 270f * value
        val steps = (sweep * 2).toInt().coerceAtLeast(2)
        val amp = 2.dp.toPx(); val wl = 20.dp.toPx()
        for (i in 0..steps) {
            val a = Math.toRadians((135f + sweep * i / steps).toDouble())
            val arc = r * Math.toRadians((sweep * i / steps).toDouble()).toFloat()
            val rr = r + amp * sin(2 * PI * arc / wl).toFloat()
            val p = Offset(center.x + rr * cos(a).toFloat(), center.y + rr * sin(a).toFloat())
            if (i == 0) wave.moveTo(p.x, p.y) else wave.lineTo(p.x, p.y)
        }
        drawPath(wave, active, style = Stroke(strokePx, cap = StrokeCap.Round))
        val ta = Math.toRadians((135f + sweep).toDouble())
        drawCircle(active, 8.dp.toPx() * thumbScale,
            Offset(center.x + r * cos(ta).toFloat(), center.y + r * sin(ta).toFloat()))
    }
}
```

---

## Bottom toggle row and ToggleSegmentButton

**Source:** `player/FullPlayerContent.kt:2920` (the private variant used in the player), `player/BottomToggleRow.kt:20` (the public variant), `ToggleSegmentButton.kt:42`

**Use for:** a pill-shaped strip of equal-width on/off toggles. Each active toggle uses its own accent role and grows rounder.

**Anatomy:**

```
 ( [ shuffle ]  [ repeat ]  [ heart ] )     outer: surfaceContainerLowest 0.7, 60dp smooth
   ^ active: primaryFixed, 60dp corners       padding 6, spacing 6
     inactive: onSurface 0.07, 8dp corners    height 66..86dp
```

**Specs:**

| Property | Value |
|---|---|
| Outer | `background(surfaceContainerLowest.copy(alpha = 0.7f), AbsoluteSmoothCornerShape(60.dp, 60))` |
| Inner row | `padding(6.dp)`, clipped with the same shape, `spacedBy(6.dp)`, each segment `weight(1f)` |
| Height | `heightIn(min = 66.dp, max = 86.dp)`, horizontal padding 26dp, bottom padding 6dp (set by the caller) |
| Segment 1 | shuffle: active `primaryFixed` / `onPrimaryFixed`, drawable "shuffle". Disabled while a shuffle is in progress. |
| Segment 2 | repeat: active `secondaryFixed` / `onSecondaryFixed`, "repeat" or "repeat_one" |
| Segment 3 | favourite: active `tertiaryFixed` / `onTertiaryFixed`, a filled heart vs an outlined heart |
| Inactive | background `onSurface.copy(alpha = 0.07f)`, content `onSurface` |
| Segment shape | `RoundedCornerShape(corner)`: 8dp when off, `activeCornerRadius` (60dp) when on |
| Segment content | icon 24dp, `padding(horizontal = 10.dp)`. A text variant has an 18dp icon, 8dp gap and `bodyMedium` Bold. |
| Disabled | background alpha 0.5, content `graphicsLayer(alpha = 0.38f)` |
| Semantics | `stateDescription` "On" / "Off" |
| Public variant | padding 8, spacing 8, defaults `primary` / `secondary` / `tertiary` with a `surfaceContainer` background |

**States & motion:** colour `tween(250)`; corner `spring(stiffness = Spring.StiffnessLow)` (default damping, so it bounces softly).

**Compose recipe:**

```kotlin
@Composable
fun ToggleSegment(
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    activeColor: Color,
    activeContent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeCorner: Dp = 60.dp,
) {
    val cs = MaterialTheme.colorScheme
    val target = if (active) activeColor else cs.onSurface.copy(alpha = 0.07f)
    val bg by animateColorAsState(if (enabled) target else target.copy(alpha = target.alpha * 0.5f), tween(250))
    val corner by animateDpAsState(if (active) activeCorner else 8.dp, spring(stiffness = Spring.StiffnessLow))
    Box(
        modifier.fillMaxSize().clip(RoundedCornerShape(corner)).background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { stateDescription = if (active) "On" else "Off" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, label,
            tint = if (active) activeContent else cs.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp).size(24.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.38f },
        )
    }
}

@Composable
fun ToggleStrip(
    states: List<Boolean>,
    icons: List<ImageVector>,
    labels: List<String>,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val accents = listOf(
        cs.primaryFixed to cs.onPrimaryFixed,
        cs.secondaryFixed to cs.onSecondaryFixed,
        cs.tertiaryFixed to cs.onTertiaryFixed,
    )
    val shape = AbsoluteSmoothCornerShape(60.dp, 60)
    Row(
        modifier.fillMaxWidth().heightIn(min = 66.dp, max = 86.dp)
            .background(cs.surfaceContainerLowest.copy(alpha = 0.7f), shape)
            .padding(6.dp).clip(shape),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        states.forEachIndexed { i, on ->
            val (c, oc) = accents[i % accents.size]
            ToggleSegment(on, { onToggle(i) }, icons[i], labels[i], c, oc, Modifier.weight(1f))
        }
    }
}
```

**Porting notes:**

- The three "fixed" roles stay the same in light and dark mode. Each toggle therefore keeps its identity colour on either theme, and the three still read as one family because they come from the same seed.
- For a to-do app this strip fits "Today | Important | Done".

---

## Queue bottom sheet

**Source:** `QueueBottomSheet.kt:233` (UI), `scoped/QueueSheetController.kt:21` (motion), `scoped/QueuePredictiveBackHandler.kt:31`, `scoped/SheetOverlayState.kt`

**Use for:** a full-height list sheet that slides up over an already-open page. It can be dragged from its header, its toolbar, or from the list itself when the list is scrolled to the top. Typical uses are "up next", "subtasks" or "activity".

**Anatomy:**

```
 +--------------------------------------------------------------+  top corners 28dp
 |                         ----  (42x4 handle, onSurface 0.14)  |  surfaceContainer, tonal 10dp
 |  Next up                             [ (=) Source name ]     |  headlineLarge SemiBold RoundedSans
 |  12 tracks lined up                                          |  bodyMedium onSurfaceVariant
 |  +--------------------------------------------------------+  |
 |  | (inf) Autoplay  similar songs keep playing     [ o==]  |  |  20dp corners, secondaryContainer when on
 |  +--------------------------------------------------------+  |
 | +----------------------------------------------------------+ |  list: surfaceContainerHigh,
 | |  [=] [art] Title                       ~eq~   ( : )      | |  top corners 26dp (smooth at rest)
 | |  [=] [art] Title                              ( : )      | |  rows spaced 8dp
 | |                     ...                                  | |
 | +----------------------------------------------------------+ |
 |      ( (shuf) (rep) (timer) (speed) ]  [ ... ]               |  toolbar pill + FAB, height 70dp
 +--------------------------------------------------------------+
```

**Specs:**

| Element | Spec |
|---|---|
| Surface | `Surface(shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), tonalElevation = 10.dp, color = surfaceContainer)` inside `MaterialTheme(albumColorScheme)` |
| Header top padding | status bar inset + 10dp; bottom 12dp |
| Drag handle | `width 42dp, height 4dp, CircleShape, onSurface.copy(alpha = 0.14f)`, padding top 2dp and bottom 14dp |
| Header column | `padding(horizontal = 16.dp)`, `spacedBy(14.dp)` |
| Title | the text "Next up", `headlineLarge.copy(fontFamily = RoundedSans, fontWeight = SemiBold)`, `onSurface`. Tapping it scrolls to the current item (haptic `GESTURE_START`). |
| Subtitle | `bodyMedium`, `onSurfaceVariant`, plural "N tracks lined up" |
| Source badge | `Surface(CircleShape, surfaceContainerHighest.copy(alpha = 0.88f), widthIn(max = 190.dp))`, padding 12/8, `spacedBy(8.dp)`, icon `Icons.AutoMirrored.Rounded.QueueMusic` at 18dp, `labelLarge` Medium, `onSurfaceVariant`, one line with ellipsis |
| Switch row | `Surface(onClick, RoundedCornerShape(20.dp), color = if (on) secondaryContainer else surfaceContainerHigh)`, padding start 16, end 12, vertical 10, `spacedBy(12.dp)`. Icon `Icons.Rounded.AllInclusive`, then a title in `titleSmall` and a subtitle in `bodySmall` (two lines max), then an M3 `Switch`. |
| List container | `LazyColumn` clipped and filled with `surfaceContainerHigh`. Top corners are 26dp: `AbsoluteSmoothCornerShape(26, 60)` at rest, a plain `RoundedCornerShape` while scrolling, dragging or reordering. |
| List spacing | `spacedBy(8.dp)`, a 6dp top spacer, bottom padding `64dp + navInset + 32dp`, end padding animates to 26dp when the scrollbar shows |
| Scrollbar | `ExpressiveScrollBar` aligned CenterEnd, padding top 24, end 14, bottom navInset + 14 |
| Toolbar | `Row(BottomCenter, padding(bottom = 16dp + navInset), height(70.dp))`: the toolbar pill, a 4dp spacer, then the FAB |
| Toolbar pill | `Surface(surfaceContainerHighest)`, shape `AbsoluteSmoothCornerShape(TL 50, BL 50, TR 8, BR 8, 60%)`, four 48dp `FilledTonalIconButton`s: `Shuffle`, `Repeat` / `RepeatOne`, `Timer`, `Speed`. Active: `primary` / `onPrimary`. Inactive: `surfaceContainer` / `onSurfaceVariant`. The gap is `((maxWidth - 16dp - 4*48dp) / 5)` clamped to 0..12dp, and is also used as the horizontal padding. |
| FAB | `MediumFloatingActionButton(fillMaxHeight, aspectRatio 1)`, shape `AbsoluteSmoothCornerShape(TR 50, BR 50, TL 8, BL 8, 60%)` (it mirrors the pill, so the two read as one capsule), `tertiaryContainer` / `onTertiaryContainer`, elevation 0, `Icons.Rounded.MoreHoriz`. It rotates 45 degrees when open. |
| FAB menu scrim | `scrim.copy(alpha = 0.55f)` with `fadeIn()` / `fadeOut()`; the menu itself uses `fadeIn + slideInVertically({ it / 3 })` over a `Transparent -> surfaceContainerLowest` vertical gradient |

**States & motion:**

| Item | Spec |
|---|---|
| Hidden offset | the measured sheet height plus the bottom padding (`onGloballyPositioned`) |
| Open | `tween(220 + 120 * travelFraction, FastOutSlowIn)` |
| Close | `tween(190 + 110 * travelFraction, FastOutSlowIn)` |
| First open | snap to hidden, wait one frame (`withFrameNanos {}`), then animate, so the first frame is already composed |
| Drag | `offset = (base + dy).coerceIn(0, hidden)`. Snaps are batched to one per frame through a `withFrameNanos` loop. |
| Drag threshold | `hidden * 0.05`, clamped to 14..56dp; minimum fling travel 12dp |
| Release decision | fast up (`v < -520`) with travel past `0.35 * minFling`: open. Fast up with travel past `minFling`: open. Fast down (`v > 450`): close. Committed drag down: close. Committed drag up: open. Otherwise open if `offset < hidden * 0.5`. |
| Haptic | `LongPress` when the sheet reaches the top (`offset <= 0.5`) |
| Scrim | `visualOpen * 0.45` (see Layer stack) |
| Player behind | the full player scales to `lerp(1, 0.972, visualOpen)` |
| Predictive back | progress follows the gesture. The surface `scale = 1 - 0.1p` with pivot at the bottom centre, `translationY = 80dp * p`, top corners `lerp(28dp, 48dp, p)`. Commit: close, hold the progress until the sheet is hidden, then snap to 0. Cancel: `tween(255)` to 0. |
| List-to-sheet hand-off | a `NestedScrollConnection`. With the list at item 0 and offset 0, a downward pre-scroll drags the sheet instead of the list. While dragging, an upward move returns control to the list only once the sheet is fully open again (`offset <= 0.5`). Fling velocity is forwarded to the release decision. |
| Item animations | normal: `animateItem(fadeIn tween(140), fadeOut tween(120), placement tween(180))`. While reordering: `placement spring(NoBouncy, StiffnessMediumLow)`. |
| Dragged row | scale 1.015 with `spring(NoBouncy, StiffnessMediumLow)`; elevation 1dp -> 4dp |
| Reorder haptics | `GESTURE_START` when a handle drag starts, `GESTURE_END` when it stops |

**Compose recipe (controller and surface skeleton):**

```kotlin
class OverlaySheetController(
    private val scope: CoroutineScope,
    val offset: Animatable<Float, AnimationVector1D> = Animatable(Float.MAX_VALUE),
) {
    var hiddenPx by mutableFloatStateOf(0f)
    var isShown by mutableStateOf(false); private set
    private var cache: Float? = null
    private var pending: Float? = null
    private var loop: Job? = null

    fun animate(open: Boolean) = scope.launch {
        loop?.cancel(); pending = null; cache = null
        val hidden = hiddenPx
        if (hidden <= 0f) { isShown = open; return@launch }
        if (open && !isShown) { isShown = true; offset.snapTo(hidden); withFrameNanos { } }
        val target = if (open) 0f else hidden
        val travel = (abs(offset.value - target) / hidden).coerceIn(0f, 1f)
        val ms = if (open) 220 + (120 * travel).toInt() else 190 + (110 * travel).toInt()
        offset.animateTo(target, tween(ms, easing = FastOutSlowInEasing))
        isShown = open
    }

    fun beginDrag() { isShown = true; cache = offset.value; scope.launch { offset.stop() } }

    fun dragBy(dy: Float) {
        val next = ((cache ?: offset.value) + dy).coerceIn(0f, hiddenPx)
        cache = next; pending = next
        if (loop?.isActive == true) return
        loop = scope.launch {           // at most one snap per frame
            while (isActive) {
                val t = pending ?: break
                pending = null
                offset.snapTo(t)
                withFrameNanos { }
            }
        }
    }

    fun endDrag(totalDrag: Float, velocity: Float, density: Density) {
        val settled = pending ?: cache ?: offset.value
        val minFling = with(density) { 12.dp.toPx() }
        val threshold = (hiddenPx * 0.05f).coerceIn(with(density) { 14.dp.toPx() }, with(density) { 56.dp.toPx() })
        val fastUp = velocity < -520f
        val open = when {
            fastUp && totalDrag < -(minFling * 0.35f) -> true
            fastUp && totalDrag < -minFling -> true
            velocity > 450f -> false
            totalDrag > threshold -> false
            totalDrag < -threshold -> true
            else -> settled < hiddenPx * 0.5f
        }
        animate(open)
    }
}

@Composable
fun OverlayListSheet(
    controller: OverlaySheetController,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    list: LazyListScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val headerDrag = Modifier.pointerInput(Unit) {
        val vt = VelocityTracker(); var total = 0f
        detectVerticalDragGestures(
            onDragStart = { vt.resetTracking(); total = 0f; controller.beginDrag() },
            onVerticalDrag = { c, dy -> c.consume(); total += dy
                vt.addPosition(c.uptimeMillis, c.position); controller.dragBy(dy) },
            onDragEnd = { controller.endDrag(total, vt.calculateVelocity().y, density) },
        )
    }
    Surface(
        modifier.fillMaxSize()
            .onGloballyPositioned { controller.hiddenPx = it.size.height.toFloat() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = cs.surfaceContainer,
        tonalElevation = 10.dp,
    ) {
        Column {
            Column(
                headerDrag.fillMaxWidth()
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp, bottom = 12.dp)
            ) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 14.dp)
                        .size(42.dp, 4.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.14f))
                )
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = RoundedSans, fontWeight = FontWeight.SemiBold), color = cs.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(cs.surfaceContainerHigh),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 64.dp + 32.dp),
                content = list,
            )
        }
    }
}
```

**Porting notes:**

- To make the list itself drag the sheet, add the `NestedScrollConnection` described above.
- Always key list items with stable keys. The app keeps its own key map so that duplicate entries and reorders do not shuffle composition state.
- Reorder uses `sh.calvin.reorderable` (`rememberReorderableLazyListState`, `ReorderableItem`, `Modifier.draggableHandle`).

---

## Queue row with tension swipe-to-dismiss

**Source:** `QueueBottomSheet.kt:1971` (`QueuePlaylistSongItem`), `scoped/QueueItemDismissGestureHandler.kt`

**Use for:** a list row that can be reordered with a handle and removed with an end-to-start swipe that resists accidental triggers.

**Anatomy:**

```
   12  +----------------------------------------------------------+ 12
       | [=]  6 [art 42] 16  Title (bodyLarge)        ~eq~  ( : ) |   vertical padding 16
       |                     Artist (bodyMedium)             36dp |
       +----------------------------------------------------------+
   behind, revealed as the row slides left:          ( errorContainer pill  (x) )
```

**Specs:**

| Element | Spec |
|---|---|
| Row surface | `Surface(padding(horizontal = 12.dp), shape = RoundedCornerShape(r), color = surfaceContainerLowest)`. `r` animates to 60dp for the current item and 22dp otherwise. Tonal and shadow elevation 1dp, or 4dp while dragging. |
| Selected (multi-select) | `secondaryContainer` background with a `CheckCircle` icon in `onSecondaryContainer` |
| Content | `Row(padding(horizontal = 4.dp, vertical = 16.dp))`: drag handle (`IconButton` 40dp, `Icons.Rounded.DragIndicator`, `onSurfaceVariant`, `AnimatedVisibility`), a spacer of 6dp (12dp without a handle, animated), artwork 42dp (corner 60dp if current, else 8dp), a 16dp spacer, then the texts |
| Title | `bodyLarge`. Current: `primary` and Bold. Otherwise `onSurface` Normal. |
| Subtitle | `bodyMedium`. Current: `primary.copy(alpha = 0.8f)`. Otherwise `onSurfaceVariant`. |
| Now indicator | `PlayingEqIcon` 18x16dp in `secondary`, padding start 8dp (animated equaliser bars) |
| More button | `FilledIconButton(36.dp, padding(end = 8.dp))`. Current: `tertiaryContainer` / `onTertiaryContainer`. Otherwise `surfaceContainerHigh` / `onSurface`. `Icons.Rounded.MoreVert` at 24dp. |
| Dismiss backdrop | a `CircleShape` box aligned CenterEnd, padding end 12dp, as tall as the row and as wide as the revealed distance. Colour `errorContainer` (0.82 alpha before the commit zone, 1.0 inside it, `tween(150)`). Icon "close" in `onErrorContainer`, padding end 16dp; alpha `= revealProgress * (1 or 0.88)` and scale 1.08 or 0.95, both `tween(120)`. `revealProgress = reveal / 56dp`. |
| Click | disabled while the row is offset |

**States & motion:**

| Phase | Behaviour |
|---|---|
| Direction | only end-to-start (negative x). A positive drag snaps back to 0. |
| TENSION | while `abs(acc) < 60dp`: `offset = -20dp * abs(acc)/60dp` (snapTo) |
| SNAPPING | haptic `GESTURE_THRESHOLD_ACTIVATE`, then `spring(0.8f, StiffnessLow)` to `acc` |
| FREE_DRAG | `spring(NoBouncy, StiffnessHigh)` to `acc`. Entering or leaving the zone past `0.4 * itemWidth` fires `GESTURE_THRESHOLD_ACTIVATE` / `DEACTIVATE`. |
| Release past 40% | haptic `GESTURE_END`, then `tween(180, FastOutSlowIn)` to `-itemWidth`, then remove. If the item is still there after 1000ms, `spring(MediumBouncy, StiffnessMedium)` back. |
| Release before 40% | `spring(MediumBouncy, StiffnessMedium)` to 0 |
| Reorder | only items after the current one can be reordered or dismissed |

**Compose recipe (the reusable tension handler):**

```kotlin
class TensionSwipeHandler(
    private val scope: CoroutineScope,
    private val density: Density,
    private val view: View,
    val offset: Animatable<Float, AnimationVector1D>,
    private val widthPx: Float,
    private val onCommit: () -> Unit,
    private val tensionZone: Dp = 60.dp,      // mini bar: 100.dp
    private val maxTension: Dp = 20.dp,       // mini bar: 30.dp
    private val commitFraction: Float = 0.4f,
) {
    private enum class Phase { Idle, Tension, Snapping, Free }
    private var phase = Phase.Idle
    private var acc = 0f
    var inCommitZone by mutableStateOf(false); private set
    var committing by mutableStateOf(false); private set

    fun onStart() {
        if (committing) return
        phase = Phase.Tension; acc = 0f; inCommitZone = false
        scope.launch { offset.stop() }
    }

    fun onDrag(dx: Float) {
        if (committing) return
        acc += dx
        if (acc > 0f) { acc = 0f; scope.launch { offset.snapTo(0f) }; return }   // end-to-start only
        val zone = with(density) { tensionZone.toPx() }
        when (phase) {
            Phase.Tension -> if (abs(acc) < zone) {
                val t = with(density) { maxTension.toPx() } * (abs(acc) / zone)
                scope.launch { offset.snapTo(-t) }
            } else phase = Phase.Snapping
            Phase.Snapping -> {
                ViewCompat.performHapticFeedback(view, HapticFeedbackConstantsCompat.GESTURE_THRESHOLD_ACTIVATE)
                scope.launch { offset.animateTo(acc, spring(0.8f, Spring.StiffnessLow)) }
                phase = Phase.Free
            }
            Phase.Free -> {
                val now = abs(acc) > widthPx * commitFraction
                if (now != inCommitZone) {
                    inCommitZone = now
                    ViewCompat.performHapticFeedback(view,
                        if (now) HapticFeedbackConstantsCompat.GESTURE_THRESHOLD_ACTIVATE
                        else HapticFeedbackConstantsCompat.GESTURE_THRESHOLD_DEACTIVATE)
                }
                scope.launch { offset.animateTo(acc, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessHigh)) }
            }
            Phase.Idle -> Unit
        }
    }

    fun onEnd() {
        if (committing) return
        phase = Phase.Idle
        val back = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
        if (abs(acc) > widthPx * commitFraction) {
            committing = true
            ViewCompat.performHapticFeedback(view, HapticFeedbackConstantsCompat.GESTURE_END)
            scope.launch {
                offset.animateTo(-widthPx, tween(180, easing = FastOutSlowInEasing))
                onCommit()
                delay(1_000)                 // cancelled if the row leaves composition
                offset.animateTo(0f, back)
                committing = false; inCommitZone = false
            }
        } else {
            inCommitZone = false
            scope.launch { offset.animateTo(0f, back) }
        }
    }
}

// Row usage:
// Box(Modifier.fillMaxWidth().onSizeChanged { widthPx = it.width.toFloat() }) {
//     DismissBackdrop(reveal = -handler.offset.value, armed = handler.inCommitZone)
//     Surface(Modifier.graphicsLayer { translationX = handler.offset.value }
//         .pointerInput(handler) { detectHorizontalDragGestures(
//             onDragStart = { handler.onStart() },
//             onHorizontalDrag = { c, dx -> c.consume(); handler.onDrag(dx) },
//             onDragEnd = { handler.onEnd() }, onDragCancel = { handler.onEnd() }) }) { ... }
// }
```

**Porting notes:**

- This is the right default for to-do rows: swipe to complete or delete.
- The tension phase lets a vertical scroll that wobbles sideways pass without moving the row.
- The current-item styling (60dp corners, a circular art thumbnail, `primary` text) is a good way to mark "in progress" in a task list.

---

## Lyrics view

**Source:** `LyricsSheet.kt:257` (`LyricsSheet`), `LyricsSheet.kt:1275` (`SyncedLyricsList`), `LyricsSheet.kt:1519` (`LyricLineRow`), `LyricsWordHighlight.kt:204` (`SyncedWordFlow`), `scoped/LyricsPredictiveBackHandler.kt:15`

**Use for:** a full-screen, time-synced reading view. The current line is focused and the others are dimmed, scaled and blurred by their distance from it. Word-level highlighting sweeps across each word. It fits any "follow along" content: karaoke, a teleprompter, step-by-step recipe instructions, or a guided checklist.

**Anatomy:**

```
 +------------------------------------------------------+   container: primaryContainer
 | 130dp top fade (container -> transparent)            |
 |   past line          (alpha .6/.3, scale .97/.92, blur)|
 |   CURRENT LINE BOLD  (scale 1.07, accent colour)     |   lines: titleLarge, user font size
 |   next line                                          |   36dp inset on the non-aligned side
 | 80dp bottom fade                                     |
 | [  ||  ]  [ ======== seek bar ======== ]             |   78dp play box + 50dp-tall seek bar
 | ( floating toolbar: synced/plain, sync, ... )        |
 +------------------------------------------------------+
```

**Specs:**

| Element | Spec |
|---|---|
| Colours (`lyricsSheetColors`) | container `primaryContainer`; content `onPrimaryContainer`; accent `primary` / `onPrimary`; control `surfaceContainerLowest` / `onSurface`; play button `tertiaryFixedDim` / `onTertiaryFixed`; sync button `secondaryFixedDim` / `onSecondaryFixed` |
| Line highlight colour | `primary`, unless black or white contrasts better against the container (WCAG relative-luminance check). In that case `onPrimaryContainer` is used. |
| Line style | `MaterialTheme.typography.titleLarge` with a user font size (line height keeps its ratio) |
| Immersive mode | after inactivity, the controls hide (`shrinkVertically + fadeOut`) and the font scales x1.4 with `spring(StiffnessLow)`. The current line's scale then drops to 1.02. |
| List padding | top 130dp, bottom 100dp, horizontal 24dp |
| Fades | top 130dp `container -> Transparent`; bottom 80dp `Transparent -> container` |
| Line padding | vertical 16dp (animated mode) or 12dp; 36dp on the side opposite the alignment; `RoundedCornerShape(12.dp)` clip for the press ripple |
| Unsung colour | `LocalContentColor.copy(alpha = 0.45f)`; unsung words in the current line are dimmer still (x0.55) |
| Translation / romanisation | 0.75x size, Normal weight; alpha x0.55 / x0.85 of the line colour |
| Background vocals | 0.72x size; highlight alpha 0.8 |
| Play box | 78dp, `RoundedCornerShape(c)`, where c is 18dp while playing and 50dp while paused, `spring(StiffnessLow)`. Icons `Pause` / `PlayArrow` at 32dp through `AnimatedContent`. Haptic `TextHandleMove`. |
| Seek bar | `weight(1f).height(50.dp)` |

**States & motion:**

| Item | Spec |
|---|---|
| Line colour | `tween(90)` with decorative motion, otherwise `tween(160)`, both FastOutSlowIn |
| Line scale by distance | 0 -> 1.07 (1.02 immersive), 1 -> 0.97, 2 or more -> 0.92; `tween(160)` |
| Line alpha by distance | 0 -> 1.0, 1 -> 0.6, 2 or more -> 0.3; `tween(140)` |
| Line blur | `min(distance * strength, 10).dp`, strength default 2.5; `tween(180)`. Applied as a `RenderEffect` in `graphicsLayer` (API 31+), rounded to whole pixels and cached. |
| Transform origin | x = 0 / 0.5 / 1 for start / centre / end alignment, y = 0.5 |
| Auto-scroll | animated mode: `tween(nextLineTime - lineTime clamped to 250..2000ms, FastOutSlowIn)`; plain mode: `tween(450)`. During seek previews it uses `tween(110)`, or jumps instantly for more than 2 lines. |
| Word highlight styles | WIPE: a soft-edged horizontal gradient sweeps across each syllable; feather = 0.5 em (8dp fallback). FADE: each syllable fades from dim to lit. INSTANT. |
| Word emphasis | the active word pops by +0.08 scale and settles within 240ms (`graphicsLayer`, no layout change) |
| Swipe to skip | a horizontal drag past 100dp calls next or previous (`LongPress` haptic). An edge badge (100dp box, 48dp icon, accent colour, corners 360dp on the outer side and 8dp on the inner side) slides in with `scale = 0.8 + 0.2p`. It resets with `tween(200)`. |
| Enter / exit (overlay) | enter `slideInVertically({ it / 5 }, tween(220)) + fadeIn(tween(160))`; exit `slideOutVertically({ it / 6 }, tween(180)) + fadeOut(tween(120))` |
| Predictive back | `scale = lerp(1, 0.92, p)`, `translationY = 0.08 * height * p`, corner radius `32dp * p` (square at rest). Commit: animate to 1 over 175ms, then close. Cancel: `tween(350)` to 0. |
| Reduced motion | with `ValueAnimator.areAnimatorsEnabled() == false`: no scale, blur or alpha steps, and no word pop |

**Compose recipe (focus-by-distance line list):**

```kotlin
@Composable
fun FocusLine(
    text: String,
    distance: Int,              // 0 = current
    accent: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    blurStrength: Float = 2.5f,
    onClick: () -> Unit = {},
) {
    val motion = remember { ValueAnimator.areAnimatorsEnabled() }
    val base = LocalContentColor.current.copy(alpha = 0.45f)
    val color by animateColorAsState(
        if (distance == 0) accent else base, tween(if (motion) 90 else 160, easing = FastOutSlowInEasing),
    )
    val scale by animateFloatAsState(
        if (!motion) 1f else when (distance) { 0 -> 1.07f; 1 -> 0.97f; else -> 0.92f },
        tween(160, easing = FastOutSlowInEasing),
    )
    val alpha by animateFloatAsState(
        if (!motion) 1f else when (distance) { 0 -> 1f; 1 -> 0.6f; else -> 0.3f },
        tween(140, easing = FastOutSlowInEasing),
    )
    val blur by animateDpAsState(
        if (motion && distance > 0) (distance * blurStrength).coerceAtMost(10f).dp else 0.dp,
        tween(180, easing = FastOutSlowInEasing),
    )
    Text(
        text,
        style = style,
        color = color,
        fontWeight = if (distance == 0) FontWeight.Bold else FontWeight.Normal,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale; scaleY = scale; this.alpha = alpha
                transformOrigin = TransformOrigin(0f, 0.5f)
                if (Build.VERSION.SDK_INT >= 31) {
                    val r = blur.toPx().roundToInt().toFloat()
                    renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Decal) else null
                }
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 2.dp)
            .padding(end = 36.dp),
    )
}

@Composable
fun FollowAlongList(
    lines: List<String>,
    currentIndex: Int,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState()
    val container = MaterialTheme.colorScheme.primaryContainer
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) state.animateScrollToItem(currentIndex, scrollOffset = -200)
    }
    Box(modifier.background(container)) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer) {
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(top = 130.dp, bottom = 100.dp),
                modifier = Modifier.padding(horizontal = 24.dp),
            ) {
                itemsIndexed(lines) { i, line ->
                    FocusLine(line, abs(i - currentIndex), MaterialTheme.colorScheme.primary,
                        MaterialTheme.typography.titleLarge)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(130.dp)
            .background(Brush.verticalGradient(listOf(container, Color.Transparent))))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(80.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, container))))
    }
}
```

**Porting notes:**

- For a recipe or "steps" mode in a task app, `currentIndex` is the step being worked on.
- Keep line height stable and do all focus scaling in `graphicsLayer`, or the lazy list jumps.
- The word wipe is drawn as clipped `drawText` passes over a `TextLayoutResult` with a horizontal gradient brush (`Brush.horizontalGradient(color, color.copy(alpha = 0f), startX = edge - feather/2, endX = edge + feather/2)`).

---

## Embedded panes

**Source:** `player/EmbeddedQueuePane.kt:121`, `player/EmbeddedLyricsPane.kt:138`

**Use for:** showing a secondary list next to the main content on large screens, instead of as an overlay sheet.

**Specs:**

| Pane | Spec |
|---|---|
| Queue pane | `Surface(RoundedCornerShape(28.dp), surfaceContainer)`. Header padding 20dp horizontal, top 20, bottom 12. The list is clipped to `RoundedCornerShape(20.dp)` on `surfaceContainerHigh` with padding 12dp horizontal, list padding 8/8/10/96, rows spaced 8dp. The rows and toolbar are the same as in the sheet (toolbar 70dp tall, FAB mirrored). The undo bar is a `Surface(RoundedCornerShape(16.dp), tonal and shadow 6dp)`, 90dp from the bottom. |
| Lyrics pane | `Surface(surfaceContainer)` clipped to `RoundedCornerShape(24.dp)`. Header padding 8/12, with circular icon buttons on `surfaceContainerHigh` / `onSurface`. Toggle chips use `surfaceContainerHigh` / `onSurfaceVariant`, and `primaryContainer` / `onPrimaryContainer` when checked. The empty state uses an icon in `onSurfaceVariant` at 0.6 alpha and a 16dp-rounded action. |
| Host | the right pane of `TwoPaneDetail` (see Full player layouts), 24dp clip |
| Header close | `QueueHeader(onClose = ...)` adds a 36dp `IconButton` with `Icons.Rounded.Close` at 20dp in `onSurfaceVariant` |

**Compose recipe:**

```kotlin
@Composable
fun SidePane(
    title: String,
    subtitle: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier.fillMaxSize(), shape = RoundedCornerShape(28.dp), color = cs.surfaceContainer) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = RoundedSans, fontWeight = FontWeight.SemiBold))
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, "Close", Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                }
            }
            LazyColumn(
                Modifier.weight(1f).padding(horizontal = 12.dp).padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerHigh),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 96.dp),
                content = content,
            )
        }
    }
}
```

---

## Performance policies

**Source:** `scoped/FullPlayerVisualState.kt:17`, the composition, runtime and prewarm policies in `scoped/` and `UnifiedPlayerSheetV2.kt`

These rules are not visible as UI, but they are why the sheet feels instant. Port them along with the visuals.

| Policy | Rule |
|---|---|
| Compose the full page | when the sheet is EXPANDED, or `f > 0.015`, or it is being kept warm |
| Keep warm | for 650ms after collapsing, and as soon as `f > 0.12` |
| Park, do not remove | below `f <= 0.01` the full layer is offset to `(0, 10000)` rather than removed |
| Real-time updates | position polling, marquees and wave animation run only when expanded, `f >= 0.985`, layer alpha >= 0.95, and the queue does not cover the player |
| Prewarm | on item change, compose the full page once at alpha 0 for 32ms, so the next expand has no first-frame cost. Skipped on low-RAM devices. |
| Lambda providers | all fractions are passed as `() -> Float` and read inside `graphicsLayer`, `layout` or `drawBehind` |
| Shape cost | squircle shapes are used only at rest; plain `RoundRect` while moving |
| Marquee gating | the mini text scrolls only when `f < 0.01`; the full title only when `f > 0.99` |
| Wave freeze | wave speed is set to 0 once the wave has flattened |

---

## Porting checklist

1. Create `ExpandableSheetState` (fraction plus Y) and the host from this file. Use `MiniPlayerHeight = 64dp`, a 12dp side inset, an 8dp spacer above the nav bar, and 32dp/10dp corners.
2. Wrap the card in `MaterialTheme(colorScheme = contentScheme)`, where the scheme is generated from the item's image or a chosen seed. See `../foundations/dynamic-color-from-content.md`.
3. Use `primaryContainer` for the card and `onPrimaryContainer` for text. For accents use `primary` / `onPrimary`, `tertiaryFixedDim` for the hero action, and the three `*Fixed` roles for toggles.
4. Add the gestures: vertical drag (always), predictive back (API 34+), and either swipe-to-skip or tension swipe on the bar.
5. Build the full page from the portrait layout: hero, two scrims, headline, deck (progress, hero action group, toggle strip). Add `RevealWithFraction` thresholds 0.08 / 0.20 / 0.42.
6. If you need a secondary list, add the overlay list sheet with scrim 0.45, and recede the page to 0.972 scale. On windows >= 660dp, use a side pane instead.
7. Apply the performance policies before you tune any animation numbers.

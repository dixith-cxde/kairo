# Shape

Shape is the strongest part of this app's look. Three families are used:

1. **Smooth ("squircle") rounded rectangles** for almost every card, row, button and sheet: `AbsoluteSmoothCornerShape` with 60% smoothing. About 230 call sites.
2. **Segmented shapes** for grouped lists and grids: the group reads as one rounded block, with tight 8dp inner corners between items.
3. **Material 3 Expressive polygons** (`MaterialShapes.*`: cookie, clover, burst, sunny...) for avatars, icon badges, empty-state heroes, loading and decorative art. Some of them **morph** between each other.

Circles (`CircleShape`, about 370 uses) cover icon buttons, avatars, progress dots and the play button while playing.

Dependencies:
```kotlin
implementation("com.github.racra:smooth-corner-rect-android-compose:v1.0.0") // JitPack
implementation("androidx.graphics:graphics-shapes:1.1.0")                    // RoundedPolygon, Morph
implementation("androidx.compose.material3:material3:1.5.0-beta02")          // MaterialShapes (Expressive)
```

---

## 1. Base M3 `Shapes`

```kotlin
val Shapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)
```
(`extraSmall` and `extraLarge` keep M3 defaults: 4dp and 28dp.)

---

## 2. Smooth corner shapes

`AbsoluteSmoothCornerShape` draws corners as continuous curves (the iOS-style squircle) instead of circular arcs. Always use `smoothnessAsPercent = 60` (a few hero cards use 70; 0 gives a normal rounded corner).

```kotlin
// Uniform
AbsoluteSmoothCornerShape(cornerRadius = 16.dp, smoothnessAsPercent = 60)

// Per-corner (TL, TR, BL, BR)
AbsoluteSmoothCornerShape(
    cornerRadiusTL = 10.dp, smoothnessAsPercentTL = 70,
    cornerRadiusTR = 10.dp, smoothnessAsPercentTR = 70,
    cornerRadiusBL = 60.dp, smoothnessAsPercentBL = 70,
    cornerRadiusBR = 60.dp, smoothnessAsPercentBR = 70,
)
```

They are expensive to build, so common radii are cached singletons:

```kotlin
object ShapeCache {
    val smooth8  = AbsoluteSmoothCornerShape(cornerRadius = 8.dp,  smoothnessAsPercent = 60) // chips, small surfaces
    val smooth10 = AbsoluteSmoothCornerShape(cornerRadius = 10.dp, smoothnessAsPercent = 60)
    val smooth12 = AbsoluteSmoothCornerShape(cornerRadius = 12.dp, smoothnessAsPercent = 60) // list thumbnails, small cards
    val smooth14 = AbsoluteSmoothCornerShape(cornerRadius = 14.dp, smoothnessAsPercent = 60)
    val smooth16 = AbsoluteSmoothCornerShape(cornerRadius = 16.dp, smoothnessAsPercent = 60) // grid cards
    val smooth20 = AbsoluteSmoothCornerShape(cornerRadius = 20.dp, smoothnessAsPercent = 60) // larger cards
    val smooth24 = AbsoluteSmoothCornerShape(cornerRadius = 24.dp, smoothnessAsPercent = 60) // dialogs
    val smooth28 = AbsoluteSmoothCornerShape(cornerRadius = 28.dp, smoothnessAsPercent = 60)
    val smooth32 = AbsoluteSmoothCornerShape(cornerRadius = 32.dp, smoothnessAsPercent = 60) // sheets, floating panels
    val smoothPill = AbsoluteSmoothCornerShape(cornerRadius = 50.dp, smoothnessAsPercent = 60) // pill buttons/chips

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val expressiveAvatar: Shape = RoundedPolygonShape(MaterialShapes.Cookie9Sided) // people avatars
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val expressiveClover: Shape = RoundedPolygonShape(MaterialShapes.Clover8Leaf)   // folder/collection icons
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val expressiveHero: Shape = RoundedPolygonShape(MaterialShapes.SoftBurst)       // empty-state hero icon
}

/** A cacheable Shape from a normalized (0..1) RoundedPolygon. */
class RoundedPolygonShape(polygon: RoundedPolygon) : Shape {
    private val base = polygon.toPath().asComposePath()
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val m = Matrix().apply { scale(size.width, size.height) }
        return Outline.Generic(Path().apply { addPath(base); transform(m) })
    }
}
```

Inside composables you can also call `MaterialShapes.Cookie9Sided.toShape()` (M3 Expressive API), but it is `@Composable` and not cacheable; prefer the class above in lists.

### Radius scale (what to use where)

`RoundedCornerShape(n.dp)` counts in the code: 24 (47), 16 (42), 18 (33), 12 (29), 10 (23), 20 (21), 28 (19), 22 (15), 4 (13), 14 (12), 8 (11), 32 (10). Combined with the smooth shapes:

| Element | Radius | Shape |
|---|---|---|
| Thumbnail in a list row | 12dp (8–14) | smooth |
| List row (standalone) | 16–24dp | smooth or segmented |
| Grouped list container | 24dp outer / 8dp inner | segmented |
| Grid card (2-column) | 16–24dp | smooth (segmented in grouped grids) |
| Large hero card (home) | 24–32dp | smooth |
| Bottom sheet top corners | 24–32dp (top only) | smooth / rounded |
| Dialog | 24–28dp | smooth |
| Pill button, chip, search bar | 50% | `CircleShape` / `smoothPill` / `RoundedCornerShape(50)` |
| Toggle "connected" button groups | outer 50%, inner 4–8dp | see `components/controls-sheets-and-dialogs.md` |
| Floating mini player / bottom bar | 20–32dp, user-adjustable | smooth |
| Icon button / small FAB | circle, morphs to 12–16dp rounded square on state change | |

Rule of thumb: **outer radius = inner radius + padding** when nesting (e.g. a 12dp thumbnail inside a row with 8dp padding gets a 20dp row).

---

## 3. Segmented shapes (grouped lists and grids)

Items in a group sit with a small gap (2–4dp) and share one silhouette: outer corners 24dp (lists) or 16dp (cards), inner corners 8dp.

```
 ╭────────────────────╮  first:  top 24, bottom 8
 │  Item 1            │
 ╰────────────────────╯
 ╭────────────────────╮  middle: all 8
 │  Item 2            │
 ╰────────────────────╯
 ╭────────────────────╮  last:   top 8, bottom 24
 │  Item 3            │
 ╰────────────────────╯
```

```kotlin
object SegmentedItemShapeDefaults {
    val InnerCornerRadius = 8.dp
    val LibraryOuterCornerRadius = 24.dp     // lists
    val CardOuterCornerRadius = 16.dp        // card groups
}

fun getSegmentedItemShape(
    index: Int, count: Int,
    outerRadius: Dp = 24.dp, innerRadius: Dp = 8.dp,
): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(outerRadius)
    index == 0 -> RoundedCornerShape(outerRadius, outerRadius, innerRadius, innerRadius)
    index == count - 1 -> RoundedCornerShape(innerRadius, innerRadius, outerRadius, outerRadius)
    else -> RoundedCornerShape(innerRadius)
}

/** Grid version: only the grid's four outer corners are rounded by outerRadius.
 *  The bottom edge is per column, so a partial last row still closes each column. */
fun getSegmentedGridItemShape(
    index: Int, count: Int, columns: Int, outerRadius: Dp, innerRadius: Dp = 8.dp,
): RoundedCornerShape {
    if (count <= 1 || columns <= 0) return RoundedCornerShape(outerRadius)
    val col = index % columns
    val top = index < columns
    val bottom = index + columns >= count
    val left = col == 0
    val right = col == columns - 1
    return RoundedCornerShape(
        topStart = if (top && left) outerRadius else innerRadius,
        topEnd = if (top && right) outerRadius else innerRadius,
        bottomStart = if (bottom && left) outerRadius else innerRadius,
        bottomEnd = if (bottom && right) outerRadius else innerRadius,
    )
}
```

Cache the default-radius results (single/top/middle/bottom) as shared instances; lists call this for every row.

**Clipping fallback:** before Android 13, a RenderNode can't clip a non-uniform rounded outline, so the corners of first/last rows show square. Fix by clipping the canvas with the shape path only on API < 33:

```kotlin
fun Modifier.clipCardCornersFallback(shape: Shape): Modifier =
    if (Build.VERSION.SDK_INT >= 33) this else drawWithCache {
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        onDrawWithContent { clipPath(path) { this@onDrawWithContent.drawContent() } }
    }
```

---

## 4. Material Expressive polygons

`MaterialShapes` usage counts: Cookie9Sided 12, Cookie12Sided 6, Circle 6, Sunny 5, PuffyDiamond 5, Cookie4Sided 4, SoftBurst 3, Puffy 3, Flower 3, Cookie7Sided 3, Cookie6Sided 3, Clover8Leaf 3, Clover4Leaf 3, then one-offs (Oval, Heart, Gem, ClamShell, Arch, VerySunny, Triangle, Square, Slanted, SemiCircle, PixelTriangle, PixelCircle, Pill, Pentagon, Ghostish, Fan, Diamond, Bun, Boom, Arrow).

| Purpose | Shape |
|---|---|
| Person/artist avatar | Cookie9Sided |
| Folder / collection icon container | Clover8Leaf |
| Empty-state hero icon | SoftBurst |
| Settings category icon badges | rotate through Cookie/Clover/Sunny/PuffyDiamond per category |
| Collage tiles on mix/playlist covers | mixed (Circle, Cookie, Sunny, Gem, Flower...) |
| Story/recap decorative blobs | Cookie7 → Cookie12 → Clover8 → Cookie9, morphing |
| Splash logo | morph sequence |
| Loading | M3 `LoadingIndicator` / `ContainedLoadingIndicator` (morphing shape spinner) |

### Morphing blob (decorative)

A large shape that slowly rotates and morphs through a list, drawn on one Canvas with the animation read only in the draw phase (no recomposition per frame):

```kotlin
@Composable
fun MorphBlob(color: Color, active: Boolean, modifier: Modifier = Modifier,
              shapes: List<RoundedPolygon> = listOf(MaterialShapes.Cookie7Sided,
                  MaterialShapes.Cookie12Sided, MaterialShapes.Clover8Leaf, MaterialShapes.Cookie9Sided),
              periodMillis: Int = 16_000) {
    val morphs = remember(shapes) { (shapes + shapes.first()).zipWithNext { a, b -> Morph(a, b) } }
    val scratch = remember { android.graphics.Path() }
    val spin = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) while (true) {
            spin.animateTo(spin.value + 360f, tween(periodMillis, easing = LinearEasing))
        }
    }
    val easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f) // emphasized decelerate
    Canvas(modifier.clearAndSetSemantics { }) {
        val turn = (spin.value % 360f) / 360f * morphs.size
        val i = turn.toInt().coerceIn(0, morphs.lastIndex)
        val f = easing.transform((turn - i).coerceIn(0f, 1f))
        scratch.rewind(); morphs[i].toPath(f, scratch)
        val d = size.minDimension
        withTransform({
            translate(center.x, center.y); rotate(spin.value * 0.5f, Offset.Zero)
            scale(d, d, Offset.Zero); translate(-0.5f, -0.5f)
        }) { drawPath(scratch.asComposePath(), color) }
    }
}
```

The play/pause icon also morphs (two bars ↔ triangle halves): see `components/expandable-player-sheet.md`.

---

## 5. Shape animation

Shapes change with state rather than swapping instantly:

- **Play button:** circle while playing, rounded square (~16–24dp) while paused; the corner radius animates with a spring. Pressing widens the button.
- **Selected cards:** scale down to ~0.9–0.95 and their corner radius grows. Use `Modifier.seamlessSelectionScale(scale)` (offscreen compositing only while scaled) to avoid seams between stacked layers:

```kotlin
fun Modifier.seamlessSelectionScale(scale: Float) = graphicsLayer {
    scaleX = scale; scaleY = scale
    compositingStrategy = if (scale != 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}
```

- **Mini player ↔ full player:** corner radius interpolates from the floating-card radius to 0 as the sheet expands.
- **Toggle buttons:** pressed/checked buttons change from pill to a smaller-radius square (M3 Expressive "shape morph" on press).

Animate a corner radius with `animateDpAsState(target, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))` and rebuild the `RoundedCornerShape` from it, or use M3 Expressive's `ButtonDefaults.shapes()` / `IconButtonDefaults.shapes()` which do this for you.

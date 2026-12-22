# Lists, cards and media

This file covers every repeating "content" component in the app: list rows, cards and grid tiles, covers and collages, image loading and placeholders, shimmer skeletons, swipe actions, marquee and auto-size text, the selection UI, and empty states. Each entry gives you enough detail to rebuild the component in another app (a task app, a notes app, a shop) without opening the original source.

**Stack:** Jetpack Compose, Material 3 Expressive (`androidx.compose.material3` 1.5.0-beta, `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`), coil 2.7 (`io.coil-kt:coil-compose`) and smooth corners from `com.github.racra:smooth-corner-rect-android-compose` (`AbsoluteSmoothCornerShape`).

**Source paths** are relative to `app/src/main/java/com/lostf1sh/pixelplayeross/presentation/` unless they start with `app/`.

**Other docs referenced by name, not repeated here:**
- `foundations/color.md`: colour roles and per-item dynamic colour schemes.
- `foundations/typography.md`: `RoundedSans` (Google Sans Flex with ROND=100) and `GenreTypography`.
- `foundations/shape.md`: `ShapeCache`, `AbsoluteSmoothCornerShape(r, 60)`, `getSegmentedItemShape`, `getSegmentedGridItemShape`, `MaterialShapes`, `seamlessSelectionScale`.
- `foundations/motion-and-haptics.md`: `MotionScheme.expressive()` spec names (`fastSpatialSpec`, `defaultSpatialSpec`, `defaultEffectsSpec`, `fastEffectsSpec`) and haptic types.
- `patterns/collection-and-detail-screens.md`: how these pieces are arranged into full screens.
- Components documented elsewhere: `ExpressiveScrollBar`, `SineWaveLine`, `ToggleSegmentButton`, `LibrarySortBottomSheet`, `ExpressiveDropdownMenu`, `CollapsibleCommonTopBar`, `MultiSelectionBottomSheet`.

---

## Table of contents

0. [Shared constants and helpers](#0-shared-constants-and-helpers)
1. List rows
   - [EnhancedSongListItem (primary selectable row)](#enhancedsonglistitem)
   - [ExpressiveSongListItem (compact flat row)](#expressivesonglistitem)
   - [PlayingEqIcon](#playingeqicon)
   - [SwipeToQueueBox (swipe action)](#swipetoqueuebox)
   - [PlaylistItem (list card)](#playlistitem)
   - [ArtistListItem (avatar row)](#artistlistitem)
   - [AlbumListItem (art-and-colour band row)](#albumlistitem)
   - [FolderListItem and FolderPlaylistItem](#folderlistitem-and-folderplaylistitem)
   - [CollapsibleAlbumSectionHeader (expandable group header)](#collapsiblealbumsectionheader)
2. Cards and grid tiles
   - [AlbumGridItemRedesigned (colour-tinted media card)](#albumgriditemredesigned)
   - [PlaylistGridItem (cover tile)](#playlistgriditem)
   - [LibraryTabGridItem (navigation tile)](#librarytabgriditem)
3. Covers, collages and carousels
   - [PlaylistCover (shaped cover)](#playlistcover)
   - [RoundedStarShape](#roundedstarshape)
   - [PlaylistArtCollage (1 to 4 circles)](#playlistartcollage)
   - [AlbumArtCollage and CollagePatterns (6-tile hero collage)](#albumartcollage-and-collagepatterns)
   - [StaggeredPillRows](#staggeredpillrows)
   - [ParallaxAlbumPager and AlbumCarouselSelection](#parallaxalbumpager-and-albumcarouselselection)
   - [MusicIconPattern (no-image header fill)](#musiciconpattern)
4. Image loading
   - [SmartImage](#smartimage)
   - [OptimizedAlbumArt](#optimizedalbumart)
5. Loading skeletons
   - [ShimmerBox](#shimmerbox)
   - [Skeleton recipes](#skeleton-recipes)
6. Text helpers
   - [AutoScrollingText and albumTitleMarquee](#autoscrollingtext-and-albumtitlemarquee)
   - [AutoSizingTextToFill](#autosizingtexttofill)
   - [TightWrapText](#tightwraptext)
7. Selection UI
   - [Selection model (summary)](#selection-model-summary)
   - [Selection badge (numbered check)](#selection-badge)
   - [SelectionCountPill](#selectioncountpill)
   - [SelectionActionRow](#selectionactionrow)
   - [SelectionHeader and StackedCoverArts](#selectionheader-and-stackedcoverarts)
   - [DetailSongSelectionControls](#detailsongselectioncontrols)
   - [dragToSelect (drag-range selection with auto-scroll)](#dragtoselect)
8. Action rows
   - [LibraryActionRow (main action + trailing segmented icons)](#libraryactionrow)
   - [Breadcrumbs](#breadcrumbs)
9. Empty, loading and error states
   - [LibraryExpressiveEmptyState](#libraryexpressiveemptystate)
   - [PlaylistContainer empty state (wave + icon)](#playlist-empty-state)
   - [Loading and error blocks](#loading-and-error-blocks)
   - [CreatePlaylistDialogRedesigned (create-item dialog)](#createplaylistdialogredesigned)

---

## 0. Shared constants and helpers

| Name | Value | Source |
|---|---|---|
| `MiniPlayerHeight` | 64.dp | `components/UnifiedPlayerSheetShared.kt:59` |
| `ListExtraBottomGap` | 30.dp (extra space under the last item) | library screens |
| `PlayerSheetCollapsedCornerRadius` | 32.dp | player sheet |
| `SegmentedItemShapeDefaults.InnerCornerRadius` | 8.dp | shape helpers |
| `SegmentedItemShapeDefaults.LibraryOuterCornerRadius` | 24.dp | |
| `SegmentedItemShapeDefaults.SongOuterCornerRadius` | 24.dp | |
| `SegmentedItemShapeDefaults.CardOuterCornerRadius` | 16.dp | |
| `LibraryContainerShape` | `RoundedCornerShape(24.dp)`, used to clip whole lists and grids | |
| `SmartImageListTargetSize` | 128 px | `components/SmartImage.kt` |
| `SmartImageCompactListTargetSize` | 96 px | `components/SmartImage.kt` |
| `DetailSongSelectionControlsHeight` | 112.dp | `components/DetailSongSelectionControls.kt` |

**Helpers:**
- `animatedScrollbarInset(visible, shown = 22.dp, hidden = 12.dp)` is an `animateDpAsState`. List end padding grows when the scrollbar is visible, so rows never sit under the thumb.
- `Modifier.clipCardCornersFallback(shape)` clips with a path only below API 33. On API 33 and later it does nothing, because `Card` clips correctly there. Use it on cards that hold images with a gradient on top.
- `Modifier.seamlessSelectionScale(scale)` is a `graphicsLayer { scaleX = scale; scaleY = scale }` that switches to `CompositingStrategy.Offscreen` only while scale != 1, which avoids seams at the corners of a scaled clipped card.
- `lerpDp(a, b, t)` is `a + (b - a) * t`. `lerp(Color, Color, t)` comes from `androidx.compose.ui.graphics.lerp`.

**Segmented groups.** Consecutive rows in one list form a single segmented group. The first item gets 24dp top corners and 8dp bottom corners, middle items get 8dp all round, and the last gets 8dp top and 24dp bottom. A single item gets 24dp all round. Items are spaced 4dp apart. See `getSegmentedItemShape(index, count, outerRadius)` in `foundations/shape.md`. Grids use `getSegmentedGridItemShape(index, count, columns, outer = 24.dp, inner = 8.dp)`, so only the four corners of the whole grid are round.

---

## 1. List rows

<a id="enhancedsonglistitem"></a>
### EnhancedSongListItem

**Source:** `components/subcomps/EnhancedSongListItem.kt:126` (wrapped by `screens/LibraryPlaybackAwareSongItem.kt:28`, which only maps player state to `isCurrentSong` and `isPlaying`)

**Use for:** the main selectable list row of any collection (songs, tasks, notes, files). It covers four states: normal, current/highlighted, selected and loading.

**Anatomy:**
```
 SwipeToQueueBox (drag right -> action icon revealed behind)
 +--------------------------------------------------------------------------+
 | 13dp  ( art 50dp )  14dp  Title  ........................  [eq] 12  (:) |
 |       ( circle   )        Subtitle (70% alpha)                      36dp |
 +--------------------------------------------------------------------------+
   ^ container: segmented shape from the list, morphs toward a pill when highlighted
   art overlay while selecting: primary @0.7 with "3" or check_circle
```

**Specs:**

| Part | Value |
|---|---|
| Default container | `surfaceContainerLow`, or `containerColorOverride` |
| Highlighted container (current item) | `primaryContainer` |
| Selected container | `secondaryContainer` |
| Content colour | `onSurface`, then `onPrimaryContainer` (highlighted), then `onSecondaryContainer` (selected) |
| Shape | `customShape` (segmented) or `RoundedCornerShape(lerpDp(24.dp, 50.dp, highlight))`. A custom shape is wrapped in `HighlightMorphShape`, which moves every corner toward `minDimension / 2` by the highlight progress |
| Selection border | `BorderStroke(lerpDp(0.dp, 2.5.dp, selVisual), primary)` |
| Selection scale | `lerp(1f, 0.98f, selScale)` |
| Row padding | horizontal 13.dp, vertical 12.dp |
| Art | 50.dp (`albumArtSize`) circle. Corner radius is `lerp(10, 50, highlight)` percent, so a soft square becomes a circle when highlighted. Background `surfaceVariant`. `SmartImage` targetSize = art px |
| Art selection overlay | `primary.copy(alpha = 0.7f * selVisual)`. Content is the 1-based `selectionIndex` in `titleMedium` Bold `onPrimary`, or `Icons.Rounded.CheckCircle` at 28.dp `onPrimary` |
| Gap after art | 14.dp (without art, a 4.dp spacer) |
| Title | `bodyLarge`, `FontWeight.SemiBold`, 1 line, ellipsis. When highlighted and not selecting, `AutoScrollingText` with `gradientEdgeColor = container` |
| Title to subtitle | 4.dp |
| Subtitle | `bodyMedium`, `contentColor.copy(alpha = 0.7f)`, 1 line, ellipsis |
| Playing indicator | `PlayingEqIcon` 18 x 16 dp, start padding 8.dp, colour `contentColor`, then a 12.dp spacer |
| More button | `FilledIconButton` 36.dp with end padding 4.dp, `Icons.Rounded.MoreVert` 24.dp. Container lerps `surfaceContainerHigh` to `onPrimaryContainer` and content lerps `onSurface` to `primaryContainer` by highlight, so the button inverts on the current row |
| Semantics | `Role.Button`, `selected = isSelected`, `onClick` and `onLongClick` labels |

**States & motion:**
- One `updateTransition(targetState = RowVisualState(highlighted, selected))` drives three floats:
  - `highlightProgress`: `tween(400)`.
  - `selectionVisualProgress` (border, overlay, colours): `tween(250)`.
  - `selectionScaleProgress`: `spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)`.
- Gestures use `pointerInput { detectTapGestures(onTap, onLongPress) }`. In selection mode a tap calls `onLongPress` (toggle) instead of `onClick`.
- In selection mode, `SwipeToQueueBox` is disabled.
- `isLoading = true` renders the skeleton (see [Skeleton recipes](#skeleton-recipes)).

**Compose recipe:**
```kotlin
@Composable
fun SelectableRow(
    title: String,
    subtitle: String,
    imageModel: Any?,
    isCurrent: Boolean,
    isActive: Boolean,               // e.g. playing / timer running
    isSelected: Boolean,
    selectionIndex: Int?,
    isSelectionMode: Boolean,
    shape: CornerBasedShape?,        // from getSegmentedItemShape(i, count)
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    artSize: Dp = 50.dp,
) {
    val cs = MaterialTheme.colorScheme
    val t = updateTransition(isCurrent to isSelected, label = "row")
    val hi by t.animateFloat({ tween(400) }, label = "hi") { if (it.first) 1f else 0f }
    val sel by t.animateFloat({ tween(250) }, label = "sel") { if (it.second) 1f else 0f }
    val selScale by t.animateFloat(
        { spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow) }, label = "scale"
    ) { if (it.second) 1f else 0f }

    val container = lerp(lerp(cs.surfaceContainerLow, cs.primaryContainer, hi), cs.secondaryContainer, sel)
    val content = lerp(lerp(cs.onSurface, cs.onPrimaryContainer, hi), cs.onSecondaryContainer, sel)
    val rowShape = shape?.let { HighlightMorphShape(it, hi) }
        ?: RoundedCornerShape(lerpDp(24.dp, 50.dp, hi))

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .seamlessSelectionScale(lerp(1f, 0.98f, selScale))
            .semantics { role = Role.Button; selected = isSelected }
            .pointerInput(isSelectionMode) {
                detectTapGestures(
                    onTap = { if (isSelectionMode) onLongPress() else onClick() },
                    onLongPress = { onLongPress() },
                )
            },
        shape = rowShape,
        color = container,
        contentColor = content,
        border = if (sel > 0f) BorderStroke(lerpDp(0.dp, 2.5.dp, sel), cs.primary) else null,
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(artSize)
                    .clip(RoundedCornerShape(percent = lerp(10f, 50f, hi).toInt()))
                    .background(cs.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                SmartImage(model = imageModel, contentDescription = null, modifier = Modifier.fillMaxSize())
                if (sel > 0f) {
                    Box(Modifier.matchParentSize().background(cs.primary.copy(alpha = 0.7f * sel)), contentAlignment = Alignment.Center) {
                        if (selectionIndex != null) Text("${selectionIndex + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.onPrimary)
                        else Icon(Icons.Rounded.CheckCircle, null, Modifier.size(28.dp), tint = cs.onPrimary)
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (isCurrent && !isSelectionMode) {
                    AutoScrollingText(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), gradientEdgeColor = container)
                } else {
                    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = content.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (isCurrent) {
                PlayingEqIcon(isActive, Modifier.padding(start = 8.dp).size(18.dp, 16.dp), color = content)
                Spacer(Modifier.width(12.dp))
            }
            FilledIconButton(
                onClick = onMore,
                modifier = Modifier.padding(end = 4.dp).size(36.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = lerp(cs.surfaceContainerHigh, cs.onPrimaryContainer, hi),
                    contentColor = lerp(cs.onSurface, cs.primaryContainer, hi),
                ),
            ) { Icon(Icons.Rounded.MoreVert, "More", Modifier.size(24.dp)) }
        }
    }
}

/** Moves each corner of [base] toward a full pill by [progress]. */
class HighlightMorphShape(private val base: CornerBasedShape, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val full = size.minDimension / 2f
        fun c(cs: CornerSize) = CornerSize(androidx.compose.ui.util.lerp(cs.toPx(size, density), full, progress))
        return RoundedCornerShape(c(base.topStart), c(base.topEnd), c(base.bottomEnd), c(base.bottomStart))
            .createOutline(size, layoutDirection, density)
    }
}
```

**Porting notes:**
- **Task row:** art becomes a status circle or project avatar. Title is the task name, subtitle is "due date - project". "Current" means the task in focus or with a timer running, and `PlayingEqIcon` becomes a running-timer indicator.
- Keep the "tap toggles in selection mode" rule. It is what makes multi-select feel natural.
- Swipe-to-queue becomes swipe-to-complete or swipe-to-snooze (see `SwipeToQueueBox`).
- For a row with no image, pass `showAlbumArt = false`. The app does this on album detail pages, where every row shares one cover.

---

<a id="expressivesonglistitem"></a>
### ExpressiveSongListItem

**Source:** `components/subcomps/ExpressiveSongListItem.kt:40`

**Use for:** a compact, flat, borderless row inside sheets, search results or pickers, where segmented cards would be too heavy.

**Anatomy:**
```
 16 [art 56 r12] 16  Title (Bold primary if playing)          8 [graphic_eq | 3:45] 8
                     artist . album  (onSurfaceVariant)
```

**Specs:**

| Part | Value |
|---|---|
| Container | `Surface(onClick, color = Color.Transparent)` |
| Row padding | horizontal 16.dp, vertical 8.dp |
| Art | 56.dp, `AbsoluteSmoothCornerShape(12.dp, 60)`, `SmartImageListTargetSize` |
| Gap | 16.dp after art, 8.dp before trailing |
| Title | `titleMedium`. Playing: `FontWeight.Bold` + `primary`. Otherwise `FontWeight.Medium` + `onSurface`. 1 line, ellipsis |
| Subtitle | "artist • album", `bodyMedium`, `onSurfaceVariant`, 1 line, 4.dp above |
| Trailing (playing) | `Icons.Rounded.GraphicEq` 24.dp `primary` |
| Trailing (idle) | duration in `labelMedium` `onSurfaceVariant.copy(alpha = 0.7f)`, end padding 8.dp |

**States & motion:** none animated. The Surface ripple is the only feedback.

**Compose recipe:**
```kotlin
@Composable
fun CompactRow(title: String, subtitle: String, trailing: String, image: Any?, isActive: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SmartImage(
                model = image, contentDescription = null, targetSize = Size(128, 128),
                modifier = Modifier.size(56.dp).clip(AbsoluteSmoothCornerShape(12.dp, 60)),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title, style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) cs.primary else cs.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            if (isActive) Icon(Icons.Rounded.GraphicEq, null, tint = cs.primary, modifier = Modifier.size(24.dp))
            else Text(trailing, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.padding(end = 8.dp))
        }
    }
}
```

**Porting notes:** for a task, the trailing text becomes the due time. The active state marks the task currently in focus.

---

<a id="playingeqicon"></a>
### PlayingEqIcon

**Source:** `components/subcomps/PlayingEqIcon.kt:24`

**Use for:** a small "live" activity glyph: playing, recording, syncing or a running timer. When inactive it settles into three dots.

**Anatomy:**
```
 |  |     |     active: three rounded bars wander in height
 |  | |   |     inactive: three dots (height == bar width)
```

**Specs:**

| Param | Default |
|---|---|
| `bars` | 3 |
| `minHeightFraction` | 0.28 |
| `maxHeightFraction` | 1.0 |
| `phaseDurationMillis` | 3600 |
| `wanderDurationMillis` | 12000 |
| `gapFraction` | 0.30 (gap = barW x (1 + gapFraction)) |
| Size used in rows | 18 x 16 dp |
| Colour | caller passes `contentColor` (or `primary`) |

**States & motion:**
- Two `Animatable(0f)` loops animate to 2π with `tween(duration, easing = LinearEasing)` and snap back, forever. One is the phase (3600ms) and one is the wander (12000ms).
- `activity`: `animateFloatAsState(if (isPlaying) 1f else 0f, tween(240, easing = FastOutSlowInEasing))`. It blends bar height between dot and wave, and also drives alpha.

**Compose recipe:**
```kotlin
@Composable
fun PlayingEqIcon(
    isPlaying: Boolean, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary,
    bars: Int = 3, minHeightFraction: Float = 0.28f, maxHeightFraction: Float = 1f,
    phaseDurationMillis: Int = 3600, wanderDurationMillis: Int = 12000, gapFraction: Float = 0.30f,
) {
    val twoPi = (2 * PI).toFloat()
    val phase = remember { Animatable(0f) }
    val wander = remember { Animatable(0f) }
    LaunchedEffect(Unit) { while (true) { phase.animateTo(twoPi, tween(phaseDurationMillis, easing = LinearEasing)); phase.snapTo(0f) } }
    LaunchedEffect(Unit) { while (true) { wander.animateTo(twoPi, tween(wanderDurationMillis, easing = LinearEasing)); wander.snapTo(0f) } }
    val activity by animateFloatAsState(if (isPlaying) 1f else 0f, tween(240, easing = FastOutSlowInEasing), label = "eq")

    Canvas(modifier) {
        val barW = size.width / (bars + (bars - 1) * (1 + gapFraction))
        val gap = barW * (1 + gapFraction)
        for (i in 0 until bars) {
            val speed = (i + 1).toFloat()
            val shift = i * 0.9f
            val slowShift = 0.6f * sin(wander.value + i * 0.4f)
            val slowAmp = 0.85f + 0.15f * sin(wander.value * 0.5f + 1.1f + i * 0.3f)
            var v = ((sin(phase.value * speed + shift + slowShift) * slowAmp) + 1f) / 2f
            v = v * v * (3 - 2 * v) // smoothstep
            val waveH = size.height * androidx.compose.ui.util.lerp(minHeightFraction, maxHeightFraction, v)
            val h = androidx.compose.ui.util.lerp(barW, waveH, activity)
            val x = i * (barW + gap)
            drawRoundRect(
                color = color.copy(alpha = color.alpha * (0.6f + 0.4f * activity)),
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f),
            )
        }
    }
}
```
The source ties alpha to `activity`. The 0.6 floor above is a safe reading; set it to taste.

**Porting notes:** use it for "timer running" on a task row or "syncing" on a list header. Keep the dot state so the row does not jump in width when activity stops.

---

<a id="swipetoqueuebox"></a>
### SwipeToQueueBox

**Source:** `components/SwipeToQueueBox.kt:50`

**Use for:** a single-direction swipe action on a row (add to queue, complete, snooze, archive). The row springs back after the action fires; it is never dismissed.

**Anatomy:**
```
 [queue_music icon]  <- revealed behind, alpha/scale = progress
 |=====> row content slides toward end edge (max 1.5 x 72dp)
```

**Specs:**

| Part | Value |
|---|---|
| Threshold | 72.dp |
| Max drag | 1.5 x threshold (108.dp) |
| Direction | toward the end edge (right in LTR; the sign flips in RTL) |
| Background icon | `R.drawable.queue_music` (or `Icons.Rounded.QueueMusic`), tint `primary`, start padding 20.dp, `Alignment.CenterStart` |
| Icon alpha | `progress = (offset / threshold).coerceIn(0f, 1f)` |
| Icon scale | `0.6f + 0.4f * progress` |
| Haptic | `HapticFeedbackType.GestureThresholdActivate` once, when the threshold is first crossed in a drag |

**States & motion:**
- `Animatable(0f)` follows `detectHorizontalDragGestures` and is clamped to 0..maxDrag (`snapTo`).
- On drag end, if offset >= threshold, call `onSwipe()`. Then always `animateTo(0f)` with the default spring.
- On drag cancel, `animateTo(0f)`.
- `enabled = false` (for example in selection mode) disables `pointerInput` entirely.

**Compose recipe:**
```kotlin
@Composable
fun SwipeActionBox(
    onSwipe: (() -> Unit)?,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.QueueMusic,
    threshold: Dp = 72.dp,
    content: @Composable (Modifier) -> Unit,
) {
    if (onSwipe == null) { content(modifier); return }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val thresholdPx = with(density) { threshold.toPx() }
    val maxPx = thresholdPx * 1.5f
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var armed by remember { mutableStateOf(false) }
    val progress = (offset.value / thresholdPx).coerceIn(0f, 1f)

    Box(modifier) {
        Icon(
            icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp)
                .graphicsLayer { alpha = progress; val s = 0.6f + 0.4f * progress; scaleX = s; scaleY = s },
        )
        content(
            Modifier
                .offset { IntOffset((if (rtl) -offset.value else offset.value).roundToInt(), 0) }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { armed = false },
                        onDragEnd = {
                            scope.launch {
                                if (offset.value >= thresholdPx) onSwipe()
                                offset.animateTo(0f)
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    ) { change, drag ->
                        change.consume()
                        val d = if (rtl) -drag else drag
                        scope.launch { offset.snapTo((offset.value + d).coerceIn(0f, maxPx)) }
                        if (!armed && offset.value >= thresholdPx) {
                            armed = true
                            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        }
                    }
                }
        )
    }
}
```

**Porting notes:** for tasks, use `Icons.Rounded.CheckCircle` and `onSwipe = complete`. For a two-way swipe, mirror the box with a second icon at `CenterEnd` and allow a negative offset.

---

<a id="playlistitem"></a>
### PlaylistItem

**Source:** `components/PlaylistContainer.kt:554`

**Use for:** a list card for a named collection (playlist, project, folder, tag). It has a cover, a name with an optional source badge, and a count. It doubles as a checkbox row in "add to..." pickers.

**Anatomy:**
```
 +------------------------------------------------------------+
 | 12 [cover 48] 16  Name (Bold)  [badge 18]        [ ] / (1) |
 |                   12 songs                                  |
 +------------------------------------------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Container | `Card`, shape `customShape` (segmented) or `RoundedCornerShape(12.dp)` |
| Colour | adding mode `surfaceContainerHigh`; selected `secondaryContainer`; else `surfaceContainerLow`. `animateColorAsState(tween(300))` |
| Selection scale | 0.98, `spring(MediumBouncy, StiffnessLow)` |
| Border | `animateDpAsState(0 -> 2.5.dp, tween(250))`, `primary` |
| Row padding | 12.dp |
| Cover | `PlaylistCover` or `PlaylistArtCollage`, 48.dp |
| Gap | 16.dp |
| Name | `titleMedium`, `RoundedSans`, Bold, 1 line, ellipsis; optional 18.dp source badge icon after it |
| Count | `bodySmall` `onSurfaceVariant` |
| Trailing (adding mode) | M3 `Checkbox`; the whole row is `toggleable(role = Role.Checkbox)` |
| Trailing (selection) | 26.dp badge (see [Selection badge](#selection-badge)) |
| Gestures (normal) | `combinedClickable(onClick, onLongClick)` |

**States & motion:** as in the table. The checkbox uses default M3 animation.

**Compose recipe:**
```kotlin
@Composable
fun CollectionListCard(
    name: String, count: String, cover: @Composable () -> Unit,
    shape: Shape = RoundedCornerShape(12.dp), isSelected: Boolean = false, selectionIndex: Int? = null,
    isAddingMode: Boolean = false, isChecked: Boolean = false, onCheckedChange: (Boolean) -> Unit = {},
    onClick: () -> Unit = {}, onLongClick: () -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val container by animateColorAsState(
        when { isAddingMode -> cs.surfaceContainerHigh; isSelected -> cs.secondaryContainer; else -> cs.surfaceContainerLow },
        tween(300), label = "c",
    )
    val scale by animateFloatAsState(if (isSelected) 0.98f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "s")
    val border by animateDpAsState(if (isSelected) 2.5.dp else 0.dp, tween(250), label = "b")
    val interaction = if (isAddingMode)
        Modifier.toggleable(isChecked, role = Role.Checkbox, onValueChange = onCheckedChange)
    else Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)

    Card(
        modifier = Modifier.fillMaxWidth().seamlessSelectionScale(scale).clip(shape).then(interaction),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = container),
        border = if (border > 0.dp) BorderStroke(border, cs.primary) else null,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp)) { cover() }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium.copy(fontFamily = RoundedSans), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(count, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            when {
                isAddingMode -> Checkbox(checked = isChecked, onCheckedChange = null)
                isSelected -> SelectionBadge(selectionIndex, size = 26.dp)
            }
        }
    }
}
```

**Porting notes:** a project row in a task app: the cover is a coloured `PlaylistCover` (colour plus icon), and the count is "8 open tasks". Adding mode is the "Move to project" picker.

---

<a id="artistlistitem"></a>
### ArtistListItem

**Source:** `screens/LibraryScreen.kt:3659`

**Use for:** a person or entity row with an organic avatar shape (artists, contacts, assignees).

**Anatomy:**
```
 +--------------------------------------------------------+
 | 12 [clover avatar 48] 16  Name (Bold)            (1)  14|
 |                           24 songs                      |
 +--------------------------------------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Shape | `customShape` (segmented) or `RoundedCornerShape(18.dp)` |
| Container | `surfaceContainerLow` (selected: `secondaryContainer`) |
| Selection | scale 0.99, border 2.dp `primary`, both `tween(200)` |
| Padding | 12.dp; end padding becomes 54.dp when selected, to make room for the badge |
| Avatar | 48.dp, clipped to `ShapeCache.expressiveAvatar` (`MaterialShapes` organic shape, see shape doc), background `primaryContainer`. Image, or `R.drawable.ic_artist` / `Icons.Rounded.Person` tinted `onPrimaryContainer` |
| Gap | 16.dp |
| Name | `titleMedium` Bold, 1 line |
| Count | `bodySmall` `onSurfaceVariant` |
| Badge | 28.dp, `Alignment.CenterEnd`, end padding 14.dp |

**States & motion:** scale and border use `tween(200)`. The colour change uses `animateColorAsState` with the default spec.

**Compose recipe:**
```kotlin
@Composable
fun PersonRow(name: String, meta: String, image: Any?, shape: Shape, isSelected: Boolean, selectionIndex: Int?, onClick: () -> Unit, onLongClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val scale by animateFloatAsState(if (isSelected) 0.99f else 1f, tween(200), label = "s")
    val border by animateDpAsState(if (isSelected) 2.dp else 0.dp, tween(200), label = "b")
    val container by animateColorAsState(if (isSelected) cs.secondaryContainer else cs.surfaceContainerLow, label = "c")
    Box(
        Modifier.fillMaxWidth().seamlessSelectionScale(scale).clip(shape).background(container)
            .border(border, cs.primary, shape).combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = if (isSelected) 54.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(ShapeCache.expressiveAvatar).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                if (image != null) SmartImage(model = image, contentDescription = null, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Rounded.Person, null, tint = cs.onPrimaryContainer)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        if (isSelected) SelectionBadge(selectionIndex, Modifier.align(Alignment.CenterEnd).padding(end = 14.dp), size = 28.dp)
    }
}
```

**Porting notes:** assignees or contacts. If `ShapeCache` is not available, use `MaterialShapes.Cookie9Sided.toShape()` or `MaterialShapes.Clover4Leaf.toShape()`.

---

<a id="albumlistitem"></a>
### AlbumListItem

**Source:** `screens/LibraryScreen.kt:3802`

**Use for:** a list row for a visual item, where the art bleeds into a band of colour taken from that art (albums, photo albums, boards).

**Anatomy:**
```
 +-----------+------------------------------------------+
 | square    |> gradient > Title (genre font, 22sp)   (1)|
 | art 88    |             Artist                        |
 |           |             12 songs                      |
 +-----------+------------------------------------------+
   height 88dp, base colour = item's primaryContainer
```

**Specs:**

| Part | Value |
|---|---|
| Height | 88.dp (skeleton 80.dp) |
| Shape | `customShape` or `RoundedCornerShape(16.dp)` |
| Colour | a per-item `ColorScheme` (light/dark pair taken from the art, see `foundations/color.md`). Base = `primaryContainer`, text = `onPrimaryContainer` |
| Art | square, `fillMaxHeight().aspectRatio(1f)`, start-aligned. Over its right edge a `Brush.horizontalGradient(Transparent -> base)` |
| Text panel | background base, padding horizontal 12.dp, vertical 10.dp |
| Title | `GenreTypography.getGenreStyle(id, title)` at 22.sp (each item gets its own variable-font style), 1 line, marquee when on screen |
| Artist / count | `bodySmall`, alpha 0.85 / 0.7 |
| Badge | 24.dp, `Alignment.TopEnd`, padding 8.dp, `labelSmall` number |

**States & motion:** selection works like the grid card: scale 0.985 and a 2.dp border, `tween(220)`.

**Compose recipe:**
```kotlin
@Composable
fun TintedMediaRow(title: String, line2: String, line3: String, image: Any?, scheme: ColorScheme, titleStyle: TextStyle, shape: Shape = RoundedCornerShape(16.dp), onClick: () -> Unit) {
    val base = scheme.primaryContainer
    val on = scheme.onPrimaryContainer
    Row(Modifier.fillMaxWidth().height(88.dp).clip(shape).background(base).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxHeight().aspectRatio(1f)) {
            SmartImage(model = image, contentDescription = null, targetSize = Size(256, 256), modifier = Modifier.fillMaxSize())
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0.5f to Color.Transparent, 1f to base)))
        }
        Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) {
            Text(title, style = titleStyle.copy(fontSize = 22.sp), color = on, maxLines = 1, modifier = Modifier.albumTitleMarquee())
            Text(line2, style = MaterialTheme.typography.bodySmall, color = on.copy(alpha = 0.85f), maxLines = 1)
            Text(line3, style = MaterialTheme.typography.bodySmall, color = on.copy(alpha = 0.7f), maxLines = 1)
        }
    }
}
```
The exact gradient start point is not fixed in the source. A gradient across the full art width (`Transparent -> base`) also works.

**Porting notes:** a board or notebook row with a cover image. Without images, use a solid tonal colour per item and drop the gradient.

---

<a id="folderlistitem-and-folderplaylistitem"></a>
### FolderListItem and FolderPlaylistItem

**Source:** `screens/LibraryScreen.kt` (`FolderListItem`, `FolderPlaylistItem`, `FolderPlaylistGrid` near the folders tab at line 2898)

**Use for:** folder and file-tree rows, and folder "collections" shown as a list or grid.

**Specs:**

| Component | Spec |
|---|---|
| `FolderListItem` icon | 48.dp box, background `primaryContainer`, clipped to `ShapeCache.expressiveClover`, inner padding 8.dp, folder icon `onPrimaryContainer` |
| `FolderPlaylistItem` | `Card` in `CardSingleShape` (a 24dp single segmented card) or a custom segmented shape, `surfaceContainerLow`, padding 12.dp, `PlaylistArtCollage` 48.dp, 16.dp gap, name `titleMedium` RoundedSans Bold, count `bodySmall` |
| `FolderPlaylistGrid` | `LazyVerticalGrid(GridCells.Adaptive(150.dp))`, spacing 10.dp; item padding 10.dp; collage `aspectRatio(1f)` |
| Navigation | `Breadcrumbs` in the action row (see [Breadcrumbs](#breadcrumbs)) |

**Compose recipe:**
```kotlin
@Composable
fun FolderRow(name: String, meta: String, shape: Shape, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = shape, colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(ShapeCache.expressiveClover).background(cs.primaryContainer).padding(8.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Folder, null, tint = cs.onPrimaryContainer)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium.copy(fontFamily = RoundedSans), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}
```

**Porting notes:** this maps directly to folder or area navigation in any app.

---

<a id="collapsiblealbumsectionheader"></a>
### CollapsibleAlbumSectionHeader

**Source:** `screens/ArtistDetailScreen.kt:851` (rows: `ArtistAlbumSectionSongItem` at 976; group corners at 818)

**Use for:** an expandable group inside a detail page (albums of an artist, sections of a project, days of a week). The header and its children form one continuous card.

**Anatomy:**
```
 +--------------------------------------------------------------+  top = 24 if first section else 8
 | 14 [art 52 r10] 12  Album title (marquee)  [play] [v]       14|
 |                     2021 . 12 songs . Rock                    |
 +--------------------------------------------------------------+  bottom = 0 when expanded
 |  10dp spacer band (same tint)                                 |
 |  8 [ segmented row ]  8                                       |
 |  8 [ segmented row ]  8                                       |
 |  8dp tail                                                     |  bottom = 24 if last section else 8
 +--------------------------------------------------------------+
   4dp gap to next section, 24dp after the last
```

**Specs:**

| Part | Value |
|---|---|
| Tint | `surfaceContainerLow.copy(alpha = 0.5f)` for the header, spacer band and every child wrapper |
| Corners | `SectionOuterCorner = 24.dp`, `SectionInnerCorner = 8.dp`, all `AbsoluteSmoothCornerShape` smoothing 60. Header top: 24 if first, else 8. Header bottom: 0 if expanded, 24 if last, else 8. The last child's wrapper gets the bottom corners |
| Header padding | 14.dp all round, spacing 12.dp |
| Art | 52.dp, `RoundedCornerShape(10.dp)`, `SmartImageCompactListTargetSize`, clickable (opens the item) |
| Title | `titleMedium` SemiBold `onSurface`, `albumTitleMarquee()`, `softWrap = false` |
| Subtitle | "year • N songs • genre" (genre last so it is the part that ellipsizes), `bodySmall` `onSurfaceVariant`, 4.dp above |
| Play | `FilledTonalIconButton`, `tertiaryContainer` / `onTertiaryContainer`, `PlayArrow` |
| Chevron | `Icons.Rounded.ExpandMore`, `onSurfaceVariant`, `rotationZ` 0 -> 180 with `tween(260)` |
| Children | wrapper padding horizontal 8.dp, 4.dp spacer between rows, rows use `getSegmentedItemShape(i, n, outerRadius = 16.dp)`, `showAlbumArt = false` |
| Child item animation | `Modifier.animateItem(fadeInSpec = tween(180), fadeOutSpec = tween(120), placementSpec = tween(200))`; spacer band uses 160/120/180 |
| Expand all | `TextButton` at `ButtonDefaults.ExtraSmallContainerHeight`, `UnfoldLess` / `UnfoldMore` icon, `ButtonDefaults.textStyleFor(height)` |

**Compose recipe:**
```kotlin
private val Outer = 24.dp
private val Inner = 8.dp
private fun smooth(top: Dp, bottom: Dp) = AbsoluteSmoothCornerShape(
    cornerRadiusTL = top, smoothnessAsPercentTL = 60, cornerRadiusTR = top, smoothnessAsPercentTR = 60,
    cornerRadiusBL = bottom, smoothnessAsPercentBL = 60, cornerRadiusBR = bottom, smoothnessAsPercentBR = 60,
)

fun LazyListScope.expandableSection(
    key: String, title: String, subtitle: String, image: Any?, items: List<Item>,
    isFirst: Boolean, isLast: Boolean, expanded: Boolean, onToggle: () -> Unit, onPlay: () -> Unit,
    row: @Composable (Item, Shape) -> Unit,
) {
    item(key = "${key}_header") {
        val cs = MaterialTheme.colorScheme
        val tint = cs.surfaceContainerLow.copy(alpha = 0.5f)
        val shape = smooth(if (isFirst) Outer else Inner, when { expanded -> 0.dp; isLast -> Outer; else -> Inner })
        val rot by animateFloatAsState(if (expanded) 180f else 0f, tween(260), label = "chev")
        Row(
            Modifier.fillMaxWidth().background(tint, shape).clip(shape).clickable(onClick = onToggle).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmartImage(model = image, contentDescription = null, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, modifier = Modifier.albumTitleMarquee())
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalIconButton(onClick = onPlay, colors = IconButtonDefaults.filledTonalIconButtonColors(cs.tertiaryContainer, cs.onTertiaryContainer)) { Icon(Icons.Rounded.PlayArrow, null) }
            Icon(Icons.Rounded.ExpandMore, null, tint = cs.onSurfaceVariant, modifier = Modifier.graphicsLayer { rotationZ = rot })
        }
    }
    if (expanded) {
        item(key = "${key}_band") {
            Box(Modifier.animateItem(tween(160), tween(180), tween(120)).fillMaxWidth().height(10.dp).background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f)))
        }
        itemsIndexed(items, key = { i, it -> "${key}_${it.id}_$i" }) { i, it ->
            val last = i == items.lastIndex
            val wrap = if (last) smooth(0.dp, if (isLast) Outer else Inner) else RectangleShape
            Box(Modifier.animateItem(tween(180), tween(200), tween(120)).fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f), wrap).padding(horizontal = 8.dp)) {
                Column {
                    if (i > 0) Spacer(Modifier.height(4.dp))
                    row(it, getSegmentedItemShape(i, items.size, outerRadius = 16.dp))
                    if (last) Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
    item(key = "${key}_footer") { Spacer(Modifier.height(if (isLast) 24.dp else 4.dp)) }
}
```
`animateItem` takes its parameters in the order `fadeInSpec, placementSpec, fadeOutSpec`. Name them if you are unsure.

**Porting notes:** in a task app this is a project section: the header shows the project with "N tasks" and a "start focus" button, and the children are task rows. Use it for any "group by" view.

---

## 2. Cards and grid tiles

<a id="albumgriditemredesigned"></a>
### AlbumGridItemRedesigned

**Source:** `screens/LibraryScreen.kt:3453`

**Use for:** a grid card for a visual item, with a 3:2 image fading into a colour panel taken from the image. This is the app's signature card.

**Anatomy:**
```
 +--------------------------+
 |                      (1) |  badge 28dp, TopEnd, padding 10
 |     image 3:2            |
 |                          |
 |~~~~ gradient -> base ~~~~|
 | Title (Bold, marquee)    |  text block 84dp, padding 12
 | Artist (0.85)            |
 | 12 songs (0.7)           |
 +--------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Card shape | `customShape` from `getSegmentedGridItemShape(index, count, columns, 24.dp, 8.dp)`, or `RoundedCornerShape(20.dp)` |
| Card colour | `surfaceVariant.copy(alpha = 0.3f)`, `clipCardCornersFallback(shape)` |
| Per-item scheme | light/dark pair from the art; base = `primaryContainer`, text = `onPrimaryContainer` |
| Image | `aspectRatio(3f / 2f)`, `ContentScale.Crop`, targetSize 512 px; `ShimmerBox` while loading |
| Image gradient | `Brush.verticalGradient(Transparent, base)` over the image |
| Text block | height 84.dp, background base, padding 12.dp |
| Title | `titleMedium` Bold `onPrimaryContainer`, 1 line; `albumTitleMarquee()` only when the pager page is active |
| Line 2 | `bodySmall`, alpha 0.85 |
| Line 3 | `bodySmall`, alpha 0.7 |
| Selection | scale 0.985 and border 2.dp `primary`, both `tween(220)` |
| Badge | 28.dp `primary` circle, `TopEnd`, padding 10.dp; number (index + 1) in `labelMedium` Bold `onPrimary`, or a check mark |

**States & motion:** the shimmer shows until the coil state is Success. Selection uses tween 220. The colour scheme arrives asynchronously, so the card first renders in the base theme and then shows the item colours (no animation).

**Compose recipe:**
```kotlin
@Composable
fun TintedGridCard(
    title: String, line2: String, line3: String, image: Any?, scheme: ColorScheme,
    shape: Shape = RoundedCornerShape(20.dp), isSelected: Boolean = false, selectionIndex: Int? = null,
    marquee: Boolean = true, onClick: () -> Unit, onLongClick: () -> Unit,
) {
    val base = scheme.primaryContainer
    val on = scheme.onPrimaryContainer
    val scale by animateFloatAsState(if (isSelected) 0.985f else 1f, tween(220), label = "s")
    val border by animateDpAsState(if (isSelected) 2.dp else 0.dp, tween(220), label = "b")
    var loading by remember(image) { mutableStateOf(true) }

    Card(
        modifier = Modifier.fillMaxWidth().seamlessSelectionScale(scale).clipCardCornersFallback(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
        border = if (border > 0.dp) BorderStroke(border, MaterialTheme.colorScheme.primary) else null,
    ) {
        Box {
            Column {
                Box(Modifier.fillMaxWidth().aspectRatio(3f / 2f)) {
                    SmartImage(
                        model = image, contentDescription = title, targetSize = Size(512, 512),
                        onState = { loading = it !is AsyncImagePainter.State.Success },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (loading) ShimmerBox(Modifier.matchParentSize())
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, base))))
                }
                Column(Modifier.fillMaxWidth().height(84.dp).background(base).padding(12.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = on, maxLines = 1,
                        modifier = if (marquee) Modifier.albumTitleMarquee() else Modifier)
                    Text(line2, style = MaterialTheme.typography.bodySmall, color = on.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(line3, style = MaterialTheme.typography.bodySmall, color = on.copy(alpha = 0.7f), maxLines = 1)
                }
            }
            if (isSelected) SelectionBadge(selectionIndex, Modifier.align(Alignment.TopEnd).padding(10.dp), size = 28.dp)
        }
    }
}
```

**Porting notes:** a board or collection card, a recipe card, a product card. With no images, use a `PlaylistCover`-style colour and icon block at 3:2 and keep the colour panel.

---

<a id="playlistgriditem"></a>
### PlaylistGridItem

**Source:** `components/PlaylistContainer.kt` (`PlaylistGridItem`, inside `PlaylistGridItems`)

**Use for:** a square-cover grid tile for named collections.

**Anatomy:**
```
 +------------------+
 | 10           (1) |  badge 28dp TopEnd, padding 16
 |  [ cover 1:1  ]  |
 |                  |
 |  Name (Bold)     |  10dp above
 |  12 songs        |
 +------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Grid | `LazyVerticalGrid(GridCells.Adaptive(150.dp))` (130.dp in "add to" mode), spacing 10.dp both ways |
| Card | `LibraryContainerShape` (24.dp) |
| Colour | `surfaceContainerLow` -> `secondaryContainer` on select, `tween(300)` |
| Scale | 0.97, `spring(MediumBouncy, StiffnessLow)` |
| Border | 2.5.dp `primary` when selected |
| Padding | 10.dp |
| Cover | `fillMaxWidth().aspectRatio(1f)` (`PlaylistCover` or `PlaylistArtCollage`) |
| Name | 10.dp gap, `titleMedium` RoundedSans Bold, padding horizontal 4.dp, 1 line |
| Count | `bodySmall` `onSurfaceVariant`, padding horizontal 4.dp |
| Badge | 28.dp `primary` circle, `TopEnd`, padding 16.dp, number in `labelMedium` Bold or `CheckCircle` 16.dp |

**Compose recipe:**
```kotlin
@Composable
fun CoverGridTile(name: String, count: String, cover: @Composable () -> Unit, isSelected: Boolean, selectionIndex: Int?, onClick: () -> Unit, onLongClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val scale by animateFloatAsState(if (isSelected) 0.97f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "s")
    val container by animateColorAsState(if (isSelected) cs.secondaryContainer else cs.surfaceContainerLow, tween(300), label = "c")
    Card(
        modifier = Modifier.seamlessSelectionScale(scale).clip(RoundedCornerShape(24.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = if (isSelected) BorderStroke(2.5.dp, cs.primary) else null,
    ) {
        Box {
            Column(Modifier.padding(10.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f)) { cover() }
                Spacer(Modifier.height(10.dp))
                Text(name, style = MaterialTheme.typography.titleMedium.copy(fontFamily = RoundedSans), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
                Text(count, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
            }
            if (isSelected) SelectionBadge(selectionIndex, Modifier.align(Alignment.TopEnd).padding(16.dp), size = 28.dp)
        }
    }
}
```

**Porting notes:** a project grid with coloured icon covers.

---

<a id="librarytabgriditem"></a>
### LibraryTabGridItem

**Source:** `screens/LibraryScreen.kt` (`LibraryTabSwitcherSheet` and `LibraryTabGridItem`)

**Use for:** a navigation tile inside a "jump to section" bottom sheet.

**Specs:**

| Part | Value |
|---|---|
| Sheet | `ModalBottomSheet`, content padding horizontal 18.dp, vertical 10.dp, spacing 12.dp. Title `headlineSmall` RoundedSans; subtitle `bodyMedium` `onSurfaceVariant` |
| Grid | `GridCells.Adaptive(150.dp)`, spacing 12.dp |
| Tile | `Surface(shape = RoundedCornerShape(20.dp))`. Selected: `primaryContainer`, tonalElevation 6.dp. Otherwise: `surfaceContainerHigh`, tonalElevation 2.dp |
| Tile content | padding horizontal 14.dp, vertical 12.dp, spacing 12.dp |
| Icon circle | 52.dp; selected `primary` with `onPrimary` icon; else `secondaryContainer.copy(alpha = 0.92f)` with `onSecondaryContainer` icon |
| Label | `titleMedium` |
| Reorder button | `FilledTonalButton(shape = CircleShape)`, `tertiaryContainer` |

**Compose recipe:**
```kotlin
@Composable
fun NavTile(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, shape = RoundedCornerShape(20.dp),
        color = if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
        tonalElevation = if (selected) 6.dp else 2.dp,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(if (selected) cs.primary else cs.secondaryContainer.copy(alpha = 0.92f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = if (selected) cs.onPrimary else cs.onSecondaryContainer)
            }
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
}
```

**Porting notes:** a "Today / Upcoming / Projects / Tags" switcher in a task app.

---

## 3. Covers, collages and carousels

<a id="playlistcover"></a>
### PlaylistCover

**Source:** `components/PlaylistCover.kt:38`

**Use for:** a user-customisable cover for a named collection. It shows an image, or a colour plus icon in one of several shapes, or falls back to a collage of the items' art.

**Anatomy:**
```
  Circle        SmoothRect       RotatedPill (45deg)     Star (5 sides)
   (  o  )      [  o  ]           //o//                  *  o  *
  icon at size/2, tinted for contrast against the colour
```

**Specs:**

| Shape type | Shape built | Params (`detail1..4`) |
|---|---|---|
| `Circle` | `CircleShape` | none |
| `SmoothRect` | `AbsoluteSmoothCornerShape(r, smoothing)` with `r = detail1 (default 20) * size / 200` dp and `smoothing = detail2 (default 60)` | radius on a 200dp reference, smoothing % |
| `RotatedPill` | pill of width 0.75 x size, rotated 45 deg; the icon is counter-rotated -45 deg so it stays upright | none |
| `Star` | `RoundedStarShape(sides = detail4 (5), curve = detail1 (0.15), rotation = detail2)`, then scaled by `detail3` | sides, curve, rotation, scale |
| default | `RoundedCornerShape(8.dp)` | none |

| Content priority | Spec |
|---|---|
| 1. Image URI | `SmartImage` cropped to the shape |
| 2. Colour + icon | background = chosen colour; icon size = size / 2; tint from `resolvePlaylistCoverContentColor(color)`, which picks a dark or light tint by luminance |
| 3. Fallback | `PlaylistArtCollage` of the first item covers |

Icon set (stored by name): `MusicNote`, `Headphones`, `Album`, `MicExternalOn`, `Speaker`, `Favorite`, `Piano`, `QueueMusic` (all `Icons.Rounded`).

**States & motion:** static.

**Compose recipe:**
```kotlin
enum class CoverShape { Circle, SmoothRect, RotatedPill, Star }

@Composable
fun ShapedCover(
    size: Dp, shapeType: CoverShape, color: Color?, icon: ImageVector?, imageUri: String?,
    d1: Float? = null, d2: Float? = null, d3: Float? = null, d4: Int? = null,
    fallback: @Composable () -> Unit,
) {
    val shape: Shape = when (shapeType) {
        CoverShape.Circle -> CircleShape
        CoverShape.SmoothRect -> AbsoluteSmoothCornerShape((d1 ?: 20f).times(size.value / 200f).dp, (d2 ?: 60f).toInt())
        CoverShape.RotatedPill -> RoundedCornerShape(percent = 50)
        CoverShape.Star -> RoundedStarShape(sides = d4 ?: 5, curve = (d1 ?: 0.15f).toDouble(), rotation = d2 ?: 0f)
    }
    val rot = if (shapeType == CoverShape.RotatedPill) 45f else 0f
    val scale = if (shapeType == CoverShape.Star) (d3 ?: 1f) else 1f
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .then(if (shapeType == CoverShape.RotatedPill) Modifier.size(size * 0.75f, size) else Modifier.fillMaxSize())
                .graphicsLayer { rotationZ = rot; scaleX = scale; scaleY = scale }
                .clip(shape)
                .background(color ?: Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            when {
                imageUri != null -> SmartImage(model = imageUri, contentDescription = null, modifier = Modifier.fillMaxSize())
                color != null && icon != null -> Icon(
                    icon, null, modifier = Modifier.size(size / 2).graphicsLayer { rotationZ = -rot },
                    tint = if (color.luminance() > 0.5f) Color.Black.copy(alpha = 0.8f) else Color.White,
                )
                else -> fallback()
            }
        }
    }
}
```

**Porting notes:** project or list covers in a task app ("Work" as a blue clover with a briefcase icon). Store `shapeType`, `color`, `iconName` and `detail1..4` on the entity.

---

<a id="roundedstarshape"></a>
### RoundedStarShape

**Source:** `app/src/main/java/com/lostf1sh/pixelplayeross/utils/shapes/RoundedStarShape.kt`

**Use for:** a soft "flower" or star outline with any number of lobes, for covers, badges or decorative tiles.

**Specs:** a polar curve sampled in 360 steps around the centre.
- `r = minDimension * 0.4 * map(curve)`. `map` scales so larger curves still fit inside the bounds.
- `x(t) = cx + r * cos(t - rot) * (1 + curve * cos(sides * t))`
- `y(t) = cy + r * sin(t - rot) * (1 + curve * cos(sides * t))`
- Typical values: `curve` 0.05 to 0.15; `sides` 5 to 9; `rotation` in degrees.

**Compose recipe:**
```kotlin
class RoundedStarShape(private val sides: Int, private val curve: Double = 0.09, private val rotation: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cx = size.width / 2f; val cy = size.height / 2f
        val r = size.minDimension * 0.4f / (1f + curve.toFloat()) * 1.25f // keep lobes inside bounds
        val rot = Math.toRadians(rotation.toDouble())
        val path = Path()
        for (i in 0..360) {
            val t = Math.toRadians(i.toDouble())
            val k = 1 + curve * cos(sides * t)
            val x = cx + (r * cos(t - rot) * k).toFloat()
            val y = cy + (r * sin(t - rot) * k).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}
```
The source uses its own `map(curve)` factor. The `/(1+curve) * 1.25` here is an equivalent "fit inside" normalisation, not a copy of it.

**Porting notes:** M3 1.5 `MaterialShapes` (`Cookie9Sided`, `Flower`, `SoftBurst`) are the built-in alternative.

---

<a id="playlistartcollage"></a>
### PlaylistArtCollage

**Source:** `components/PlaylistArtCollage.kt:35`

**Use for:** an automatic cover made from 1 to 4 item images, all circles.

**Anatomy:**
```
 0: (queue icon)   1: (  O  )   2: ( o )    3:   ( o )     4+: (o)(o)
                                   ( o )      (o)   (o)        (o)(o)
```

**Specs:**

| Count | Layout |
|---|---|
| 0 | circle in `secondaryContainer`, `Icons.Rounded.QueueMusic` with padding 12.dp, tint `onSecondaryContainer` |
| 1 | one circle filling the box, targetSize 256 px |
| 2 | vertical stack of two circles, 2.dp gap |
| 3 | triangle: `sep = 2.dp`, `item = floor(W * 2 / (2 + sqrt(3)) - sep)`, `L = item + sep`, `h = L * sqrt(3) / 2`. Top circle centred at y = 0; the two bottom circles at y = h, x = centre +/- L/2 |
| 4+ | 2 x 2 grid of circles, 2.dp gaps |
| Image target | 128 px (256 px for a single image) |

**Compose recipe:**
```kotlin
@Composable
fun CircleCollage(images: List<Any?>, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val sep = 2.dp
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val w = maxWidth
        @Composable fun Dot(m: Any?, mod: Modifier) =
            SmartImage(model = m, contentDescription = null, shape = CircleShape, targetSize = Size(128, 128), modifier = mod)
        when (images.size) {
            0 -> Box(Modifier.fillMaxSize().clip(CircleShape).background(cs.secondaryContainer).padding(12.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.QueueMusic, null, tint = cs.onSecondaryContainer, modifier = Modifier.fillMaxSize())
            }
            1 -> SmartImage(model = images[0], contentDescription = null, shape = CircleShape, targetSize = Size(256, 256), modifier = Modifier.fillMaxSize())
            2 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(sep), horizontalAlignment = Alignment.CenterHorizontally) {
                images.take(2).forEach { Dot(it, Modifier.weight(1f).aspectRatio(1f)) }
            }
            3 -> {
                val item = (w * 2 / (2 + sqrt(3f)) - sep).value.let { floor(it) }.dp
                val l = item + sep
                val h = l * sqrt(3f) / 2
                val cx = (w - item) / 2
                Dot(images[0], Modifier.size(item).offset(x = cx, y = 0.dp))
                Dot(images[1], Modifier.size(item).offset(x = cx - l / 2, y = h))
                Dot(images[2], Modifier.size(item).offset(x = cx + l / 2, y = h))
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(sep)) {
                images.take(4).chunked(2).forEach { row ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(sep)) {
                        row.forEach { Dot(it, Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
            }
        }
    }
}
```

**Porting notes:** a group of assignee avatars on a project, or a folder thumbnail built from its first four files.

---

<a id="albumartcollage-and-collagepatterns"></a>
### AlbumArtCollage and CollagePatterns

**Source:** `components/AlbumArtCollage.kt:45`, `components/CollagePatterns.kt` (`buildCollageConfigs` at line 29, `MaterialPolygonShape` at 48)

**Use for:** a decorative hero made of up to 6 images in playful shapes (pills, circles, stars, Material polygons), for "daily mix" or "your week" style headers.

**Anatomy:**
```
 +--------------------------------------+  height 400dp (default)
 |   o        //pill//       [sq -20deg]|  top box = 0.6 x height (configs 0..2)
 |             //45deg//                 |
 |--------------------------------------|
 |   o                       * star *   |  bottom box = 0.4 x height (configs 3..5)
 +--------------------------------------+
```

**Specs:**
- `data class Config(size, width, height, align: Alignment, rot: Float, shape: Shape, offsetX: Dp, offsetY: Dp)`.
- `min = min(300.dp, height)`. All sizes are fractions of `min`; offsets use `300.dp * f` horizontally and `boxMaxHeight * f` vertically.
- Each tile: `Modifier.size(width, height).align(align).offset(offsetX, offsetY).graphicsLayer { rotationZ = rot }.clip(shape).combinedClickable(indication = null)`. Top-box tiles get a `surfaceContainerHigh` background.
- Empty state: a 100.dp music-note icon in `onSurface.copy(alpha = 0.3f)`, centred.
- `MaterialPolygonShape(RoundedPolygon)`: fits the polygon into the tile with uniform scale and centres it, so wide tiles do not stretch it.
- Ten patterns: `COSMIC_SWIRL`, `HONEYCOMB_GROOVE`, `VINYL_STACK`, `PIXEL_MOSAIC`, `STARDUST_SCATTER`, `SOFT_ORBIT` (Material shapes Puffy, Bun, Ghostish, Pill, PuffyDiamond, Oval), `ARROW_FANFARE`, `SUNNY_BLOOM`, `PIXEL_COOKIE`, `HEART_GARDEN`.

`COSMIC_SWIRL` (the original, exact values):

| # | w x h | align | rot | shape | offset |
|---|---|---|---|---|---|
| 0 | 0.48 x 0.8 min | Center | 45 | pill (50%) | 0, 0 |
| 1 | 0.24 x 0.24 | TopStart | 0 | Circle | 15dp, 0.05 H |
| 2 | 0.24 x 0.24 | BottomEnd | 0 | Circle | -15dp, -0.05 H |
| 3 | 0.35 x 0.35 | TopStart | -20 | Rounded 20dp | 30dp, 0.1 H |
| 4 | 0.9 x 0.9 | BottomEnd | 0 | `RoundedStarShape(6, 0.09, 45f)` | 42dp, 0 |

**Compose recipe:**
```kotlin
data class Tile(val w: Dp, val h: Dp, val align: Alignment, val rot: Float, val shape: Shape, val dx: Dp, val dy: Dp)

@Composable
fun ShapeCollage(images: List<Any?>, modifier: Modifier = Modifier, height: Dp = 400.dp, onClick: (Int) -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    if (images.isEmpty()) {
        Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, null, Modifier.size(100.dp), tint = cs.onSurface.copy(alpha = 0.3f))
        }
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth().height(height)) {
        val min = minOf(300.dp, maxHeight)
        val topH = maxHeight * 0.6f
        val botH = maxHeight * 0.4f
        val tiles = listOf(
            Tile(min * 0.48f, min * 0.8f, Alignment.Center, 45f, RoundedCornerShape(50), 0.dp, 0.dp),
            Tile(min * 0.24f, min * 0.24f, Alignment.TopStart, 0f, CircleShape, 15.dp, topH * 0.05f),
            Tile(min * 0.24f, min * 0.24f, Alignment.BottomEnd, 0f, CircleShape, (-15).dp, -topH * 0.05f),
            Tile(min * 0.35f, min * 0.35f, Alignment.TopStart, -20f, RoundedCornerShape(20.dp), 30.dp, botH * 0.1f),
            Tile(min * 0.9f, min * 0.9f, Alignment.BottomEnd, 0f, RoundedStarShape(6, 0.09, 45f), 42.dp, 0.dp),
        )
        Column {
            listOf(0..2 to topH, 3..5 to botH).forEach { (range, h) ->
                Box(Modifier.fillMaxWidth().height(h)) {
                    range.filter { it < tiles.size && it < images.size }.forEach { i ->
                        val t = tiles[i]
                        SmartImage(
                            model = images[i], contentDescription = null,
                            modifier = Modifier.size(t.w, t.h).align(t.align).offset(t.dx, t.dy)
                                .graphicsLayer { rotationZ = t.rot }.clip(t.shape)
                                .then(if (i < 3) Modifier.background(cs.surfaceContainerHigh) else Modifier)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick(i) },
                        )
                    }
                }
            }
        }
    }
}
```

**Porting notes:** a "this week" hero in a habit app, built from photos or category icons. Use `MaterialShapes.*.toShape()` for the polygon tiles.

---

<a id="staggeredpillrows"></a>
### StaggeredPillRows

**Source:** `components/StaggeredPillRows.kt:24`

**Use for:** several rows of pills (genres, tags, filters) that all scroll together horizontally, each row offset a little, like a staggered brick wall.

**Specs:**

| Param | Default |
|---|---|
| `rowHeight` | 58.dp |
| spacing between pills and between rows | 8.dp |
| `contentPadding` | 8.dp horizontal |
| `rowOffsets` | per-row start offset (for example 0, 24, 12 dp) |
| fixed-width mode | every row is padded to the widest row so the scroll ends evenly |

Scrolling: one `rememberScrollState()` applied by `horizontalScroll` to the outer `Column`.

**Compose recipe:**
```kotlin
@Composable
fun <T> StaggeredPillRows(rows: List<List<T>>, rowOffsets: List<Dp>, pill: @Composable (T) -> Unit, rowHeight: Dp = 58.dp) {
    Column(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEachIndexed { i, row ->
            Row(Modifier.height(rowHeight).padding(start = rowOffsets.getOrElse(i) { 0.dp }), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { pill(it) }
            }
        }
    }
}
```

**Porting notes:** tag clouds or quick filters in a task app.

---

<a id="parallaxalbumpager-and-albumcarouselselection"></a>
### ParallaxAlbumPager and AlbumCarouselSelection

**Source:** `components/ParallaxAlbumPager.kt:42`, `components/AlbumCarouselSelection.kt:35`

**Use for:** a swipeable image carousel with parallax inside each page and optional peeking neighbours (cover art, a photo gallery, an onboarding hero).

**Specs:**

| Part | Value |
|---|---|
| Page layouts | `NO_PEEK`: page fills the width. `ONE_PEEK`: page = 80% width. `TWO_PEEK`: page = 60% width with 20% content padding on each side |
| Fling | `PagerDefaults.flingBehavior(state, pagerSnapDistance = PagerSnapDistance.atMost(1))` |
| `beyondViewportPageCount` | 1 |
| Item spacing | 8.dp |
| Corner | 24.dp; 0 for a hero that fills the area (`heroFill`) |
| Parallax | `Modifier.carouselParallaxScrollEffect(CarouselParallaxScrollEffectItemInfo(...))` (M3 1.5). The mask follows the visible edge. Parallax distance = page size x intensity: 1/4 for tall pages, 1/3 at 1:1, 1/2 at 16:9 or wider |
| Haptic | `HapticFeedbackType.LongPress` when a user-started scroll settles on a different page |

**Compose recipe (portable parallax, no M3-only API):**
```kotlin
@Composable
fun ParallaxPager(images: List<Any?>, modifier: Modifier = Modifier, peek: Float = 0.2f, corner: Dp = 24.dp, onPageSettled: (Int) -> Unit = {}) {
    val state = rememberPagerState { images.size }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state) {
        var last = state.currentPage
        snapshotFlow { state.isScrollInProgress to state.settledPage }.collect { (scrolling, page) ->
            if (!scrolling && page != last) { last = page; haptic.performHapticFeedback(HapticFeedbackType.LongPress); onPageSettled(page) }
        }
    }
    BoxWithConstraints(modifier) {
        val side = maxWidth * peek
        HorizontalPager(
            state = state,
            contentPadding = PaddingValues(horizontal = side),
            pageSpacing = 8.dp,
            beyondViewportPageCount = 1,
            flingBehavior = PagerDefaults.flingBehavior(state, pagerSnapDistance = PagerSnapDistance.atMost(1)),
        ) { page ->
            val offset = (state.currentPage - page) + state.currentPageOffsetFraction
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(corner))) {
                SmartImage(
                    model = images[page], contentDescription = null,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        translationX = offset * size.width / 3f // 1/3 intensity for 1:1
                        scaleX = 1.33f; scaleY = 1.33f      // overscan so edges never show
                    },
                )
            }
        }
    }
}
```

**Porting notes:** onboarding cards or a featured-items strip. With M3 1.5 available, prefer `HorizontalMultiBrowseCarousel` plus `carouselParallaxScrollEffect`.

---

<a id="musiciconpattern"></a>
### MusicIconPattern

**Source:** `screens/ArtistDetailScreen.kt:1414`

**Use for:** a fallback fill for a header when the item has no image: a `primaryContainer` panel with large, rotated, faint icons.

**Specs:** background `primaryContainer`. Icon tints: `onPrimaryContainer` at alpha 0.1 (c1) and `primary` at alpha 0.15 (c2).

| Icon | Align | Offset (x, y) | Size | Rot | Tint |
|---|---|---|---|---|---|
| MusicNote | TopStart | 76, 72 | 60 | -12 | c1 |
| GraphicEq | CenterStart | 4, 78 | 50 | 18 | c1 |
| Album | CenterEnd | 4, -70 | 70 | 12 | c2 |
| Mic | BottomCenter | 14, -6 | 60 | 14 | c1 |
| SurroundSound | TopCenter | -24, 32 | 80 | 10 | c2 |
| MusicNote | BottomEnd | -18, -138 | 45 | -18 | c1 |
| Headphones | Center | 72, 34 | 45 | -8 | c2 |

**Compose recipe:**
```kotlin
@Composable
fun IconPatternFill(icons: List<Triple<ImageVector, Alignment, DpOffset>>, sizes: List<Dp>, rotations: List<Float>, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val c1 = cs.onPrimaryContainer.copy(alpha = 0.1f)
    val c2 = cs.primary.copy(alpha = 0.15f)
    Box(modifier.background(cs.primaryContainer)) {
        icons.forEachIndexed { i, (icon, align, off) ->
            Icon(icon, null, tint = if (i % 2 == 0) c1 else c2,
                modifier = Modifier.align(align).offset(off.x, off.y).size(sizes[i]).graphicsLayer { rotationZ = rotations[i] })
        }
    }
}
```

**Porting notes:** use the icons of your domain (check, calendar, flag, star) for an empty project header.

---

## 4. Image loading

<a id="smartimage"></a>
### SmartImage

**Source:** `components/SmartImage.kt:47`

**Use for:** every image in the app. It is a single wrapper over coil that sets sizing, caching, the placeholder, the error state and the crossfade.

**Specs:**

| Param | Default |
|---|---|
| `placeholderResId` / `errorResId` | `R.drawable.ic_music_placeholder` |
| `shape` | `RectangleShape` (applied with `modifier.clip(shape)`) |
| `contentScale` | `ContentScale.Crop` |
| `crossfadeDurationMillis` | 300 (headers pass 0) |
| caches | disk + memory enabled |
| `allowHardware` | false (true for large headers) |
| `targetSize` | `Size(300, 300)`; lists use 128 (`SmartImageListTargetSize`) or 96 (`SmartImageCompactListTargetSize`) |
| `alpha` | 1f |
| Placeholder look | `surfaceContainerHigh` box with the placeholder icon 32.dp tinted `onSurfaceVariant`, centred |
| Direct models | `ImageVector`, `Painter` and `Bitmap` skip coil and render through `Image` |
| Path | `SubcomposeAsyncImage` when `onState` or `placeholderModel` is set (needed for state callbacks); otherwise `AsyncImage` with placeholder and error painters (cheaper) |

**States & motion:** crossfade on load. `onState(AsyncImagePainter.State)` reports Loading, Success and Error; cards use it to hide the shimmer, and headers use it to start colour extraction.

**Compose recipe:**
```kotlin
@Composable
fun SmartImage(
    model: Any?, contentDescription: String?, modifier: Modifier = Modifier,
    shape: Shape = RectangleShape, contentScale: ContentScale = ContentScale.Crop,
    targetSize: coil.size.Size = coil.size.Size(300, 300), crossfadeDurationMillis: Int = 300,
    allowHardware: Boolean = false, alpha: Float = 1f,
    @DrawableRes placeholderResId: Int = R.drawable.ic_placeholder,
    onState: ((AsyncImagePainter.State) -> Unit)? = null,
) {
    val clipped = modifier.clip(shape)
    when (model) {
        is ImageVector -> { Image(model, contentDescription, clipped, contentScale = contentScale, alpha = alpha); return }
        is Painter -> { Image(model, contentDescription, clipped, contentScale = contentScale, alpha = alpha); return }
        is Bitmap -> { Image(model.asImageBitmap(), contentDescription, clipped, contentScale = contentScale, alpha = alpha); return }
    }
    val ctx = LocalContext.current
    val request = remember(model, targetSize, allowHardware, crossfadeDurationMillis) {
        ImageRequest.Builder(ctx).data(model).size(targetSize)
            .crossfade(crossfadeDurationMillis).allowHardware(allowHardware)
            .diskCachePolicy(CachePolicy.ENABLED).memoryCachePolicy(CachePolicy.ENABLED).build()
    }
    val placeholder: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(painterResource(placeholderResId), null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (onState != null) {
        SubcomposeAsyncImage(
            model = request, contentDescription = contentDescription, modifier = clipped,
            contentScale = contentScale, alpha = alpha, onState = onState,
            loading = { placeholder() }, error = { placeholder() },
        )
    } else {
        AsyncImage(
            model = request, contentDescription = contentDescription, modifier = clipped,
            contentScale = contentScale, alpha = alpha,
            placeholder = painterResource(placeholderResId), error = painterResource(placeholderResId),
        )
    }
}
```

**Porting notes:** always pass a `targetSize` that matches the rendered px size. Most of the app's scroll performance comes from that. Swap the placeholder drawable for your domain (`ic_task_placeholder`).

---

<a id="optimizedalbumart"></a>
### OptimizedAlbumArt

**Source:** `components/OptimizedAlbumArt.kt:44`

**Use for:** large hero images that change often (the now-playing artwork). It does not flash the placeholder between images.

**Specs:**
- Target size is clamped to at most 2048 px per side.
- Crossfade 350ms.
- Memory cache key `"${uri}_${w}x${h}"`.
- Keeps `lastSuccessPainter` in state. While a new request loads, the previous image is drawn, so there is no placeholder flash.
- Placeholder: `surfaceContainerHigh` with a 96.dp icon.

**Compose recipe:**
```kotlin
@Composable
fun StickyHeroImage(uri: String?, w: Int, h: Int, modifier: Modifier = Modifier) {
    var last by remember { mutableStateOf<Painter?>(null) }
    val ctx = LocalContext.current
    val req = remember(uri, w, h) {
        ImageRequest.Builder(ctx).data(uri).size(w.coerceAtMost(2048), h.coerceAtMost(2048))
            .memoryCacheKey("${uri}_${w}x$h").crossfade(350).build()
    }
    Box(modifier) {
        last?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            ?: Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, null, Modifier.size(96.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        SubcomposeAsyncImage(model = req, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            onSuccess = { last = it.painter })
    }
}
```

**Porting notes:** use it for any big header image that changes in place (a project banner after editing).

---

## 5. Loading skeletons

<a id="shimmerbox"></a>
### ShimmerBox

**Source:** `components/ShimmerBox.kt`

**Use for:** the placeholder fill for every skeleton bar, circle and image.

**Specs:**
- `Brush.linearGradient(listOf(surfaceContainerHigh, surfaceContainerHighest, surfaceContainerHigh), start = Offset.Zero, end = Offset(t, t))`.
- `t` comes from `rememberInfiniteTransition().animateFloat(0f, 1000f, infiniteRepeatable(tween(1000, delayMillis = 200)))`.

**Compose recipe:**
```kotlin
@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val t by rememberInfiniteTransition(label = "shimmer").animateFloat(
        0f, 1000f, infiniteRepeatable(tween(1000, delayMillis = 200)), label = "t",
    )
    val brush = Brush.linearGradient(
        listOf(cs.surfaceContainerHigh, cs.surfaceContainerHighest, cs.surfaceContainerHigh),
        start = Offset.Zero, end = Offset(t, t),
    )
    Box(modifier.background(brush))
}
```

**Porting notes:** wrap with `.clip(shape)` at the call site.

---

<a id="skeleton-recipes"></a>
### Skeleton recipes

**Source:** `components/subcomps/EnhancedSongListItem.kt` (loading branch), `screens/LibraryScreen.kt` (album and grid skeletons), `screens/LibraryMediaTabs.kt`, `screens/LibrarySongsTab.kt`

**Use for:** first-load placeholders that keep the final layout, so nothing jumps when data arrives.

| Skeleton | Spec |
|---|---|
| Row (song) | same container and padding as the real row; art circle `ShimmerBox` at art size; bars 70% x 20.dp, 4.dp gap, 50% x 16.dp, 2.dp gap, 30% x 16.dp, all `RoundedCornerShape(4.dp)`; trailing 36.dp circle |
| Album grid card | 3:2 shimmer, then bars at 80% / 60% / 40% width inside the 84.dp text block |
| Album list row | height 80.dp |
| Counts | songs: 12 rows (padding start 12, end 24); albums: 8 items; artists: 10 rows |

**Compose recipe:**
```kotlin
@Composable
fun RowSkeleton(shape: Shape, artSize: Dp = 50.dp) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(Modifier.size(artSize).clip(CircleShape))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                ShimmerBox(Modifier.fillMaxWidth(0.7f).height(20.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(4.dp))
                ShimmerBox(Modifier.fillMaxWidth(0.5f).height(16.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(2.dp))
                ShimmerBox(Modifier.fillMaxWidth(0.3f).height(16.dp).clip(RoundedCornerShape(4.dp)))
            }
            ShimmerBox(Modifier.size(36.dp).clip(CircleShape))
        }
    }
}
```

**Porting notes:** render N skeletons with the same segmented shapes as the real list, so the transition is seamless.

---

## 6. Text helpers

<a id="autoscrollingtext-and-albumtitlemarquee"></a>
### AutoScrollingText and albumTitleMarquee

**Source:** `components/MarqueeText.kt`

**Use for:** single-line titles that may overflow. Scroll them only when they overflow, with soft faded edges.

**Specs:**

| Helper | Spec |
|---|---|
| `Modifier.albumTitleMarquee()` | `basicMarquee(iterations = 1, velocity = 36.dp)`: scrolls once, then rests |
| `AutoScrollingText` | `SubcomposeLayout` measures the text unconstrained to detect overflow |
| Overflow + scrolling allowed | `graphicsLayer { compositingStrategy = Offscreen }` box. Draw fades with `BlendMode.DstIn`, each 24.dp wide. Right fade always; left fade animates from opaque edge to transparent (`tween(500)`) after scrolling starts at 2000ms |
| Marquee params | `basicMarquee(iterations = Int.MAX_VALUE, spacing = MarqueeSpacing(24.dp + 6.dp), velocity = 25.dp, initialDelayMillis = 2000)` |
| Overflow, no scrolling | right fade only |
| No overflow | plain `Text` |
| `AutoScrollingTextOnDemand` | same, but scrolling starts only when `expansionFraction > 0.99f` (for example, once a sheet is fully open) |

**Compose recipe:**
```kotlin
@Composable
fun AutoScrollingText(text: String, style: TextStyle, modifier: Modifier = Modifier, fade: Dp = 24.dp, canScroll: Boolean = true) {
    SubcomposeLayout(modifier.clipToBounds()) { constraints ->
        val full = subcompose("m") { Text(text, style = style, maxLines = 1, softWrap = false) }[0]
            .measure(constraints.copy(maxWidth = Constraints.Infinity))
        val overflow = full.width > constraints.maxWidth
        val p = subcompose("c") {
            if (!overflow) Text(text, style = style, maxLines = 1)
            else {
                var started by remember { mutableStateOf(false) }
                LaunchedEffect(canScroll) { if (canScroll) { delay(2000); started = true } }
                val leftAlpha by animateFloatAsState(if (started) 1f else 0f, tween(500), label = "l")
                Box(
                    Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                        drawContent()
                        val f = fade.toPx()
                        drawRect(
                            Brush.horizontalGradient(0f to Color.Black, (1f - f / size.width) to Color.Black, 1f to Color.Transparent),
                            blendMode = BlendMode.DstIn,
                        )
                        if (leftAlpha > 0f) drawRect(
                            Brush.horizontalGradient(0f to Color.Black.copy(alpha = 1f - leftAlpha), (f / size.width) to Color.Black),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                ) {
                    Text(text, style = style, maxLines = 1, softWrap = false,
                        modifier = if (canScroll) Modifier.basicMarquee(Int.MAX_VALUE, initialDelayMillis = 2000, spacing = MarqueeSpacing(fade + 6.dp), velocity = 25.dp) else Modifier)
                }
            }
        }[0].measure(constraints)
        layout(p.width, p.height) { p.place(0, 0) }
    }
}
```
The source fades toward `gradientEdgeColor` (the container colour) instead of masking. The `DstIn` mask above gives the same look on any background.

**Porting notes:** long task titles in the focused row, or a long project name in a collapsed top bar.

---

<a id="autosizingtexttofill"></a>
### AutoSizingTextToFill

**Source:** `components/subcomps/AutoSizingText.kt:29` (Glance variant: `AutoSizingTextGlance.kt`, which binary-searches with `StaticLayout` in 0.1sp steps and renders to a Bitmap for widgets)

**Use for:** text that should be as large as possible while still fitting a box (widget titles, big counters, poster headings).

**Specs:**
- Defaults: `minFontSize = 8.sp`, `maxFontSize = 100.sp`, `lineHeightRatio = 1.2f`.
- Binary search for at most 15 iterations, stopping at 0.1sp precision, inside `LaunchedEffect(text, constraints)`.
- Measures with `rememberTextMeasurer()` using the final font family and weight, against `BoxWithConstraints` max width and height.
- The text is not drawn until the size is resolved, which avoids a visible size jump.

**Compose recipe:**
```kotlin
@Composable
fun AutoSizingTextToFill(text: String, style: TextStyle, modifier: Modifier = Modifier, min: TextUnit = 8.sp, max: TextUnit = 100.sp, lineHeightRatio: Float = 1.2f) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val c = constraints
        var size by remember(text) { mutableStateOf<TextUnit?>(null) }
        LaunchedEffect(text, c) {
            var lo = min.value; var hi = max.value; var best = lo; var i = 0
            while (i++ < 15 && hi - lo > 0.1f) {
                val mid = (lo + hi) / 2
                val r = measurer.measure(text, style.copy(fontSize = mid.sp, lineHeight = (mid * lineHeightRatio).sp), constraints = Constraints(maxWidth = c.maxWidth))
                if (r.size.height <= c.maxHeight && !r.hasVisualOverflow) { best = mid; lo = mid } else hi = mid
            }
            size = best.sp
        }
        size?.let { Text(text, style = style.copy(fontSize = it, lineHeight = (it.value * lineHeightRatio).sp)) }
    }
}
```

**Porting notes:** a "3 tasks left" home-screen widget headline.

---

<a id="tightwraptext"></a>
### TightWrapText

**Source:** `components/subcomps/TightWrapText.kt:36`

**Use for:** multi-line text whose box hugs the longest visible line, instead of taking the full max width. Use it when a pill or bubble sits behind wrapped text.

**Specs:** a `Layout` that measures with `TextMeasurer`. Width = `ceil(max(lineRight) - min(lineLeft))`. Draws the result in `drawBehind` translated by `-minX`. Sets `semantics { text = AnnotatedString(text) }`.

**Compose recipe:**
```kotlin
@Composable
fun TightWrapText(text: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    val measurer = rememberTextMeasurer()
    var result by remember { mutableStateOf<TextLayoutResult?>(null) }
    var minX by remember { mutableFloatStateOf(0f) }
    Layout(
        modifier = modifier.semantics { this.text = AnnotatedString(text) }.drawBehind {
            result?.let { translate(-minX, 0f) { drawText(it) } }
        },
        content = {},
    ) { _, c ->
        val r = measurer.measure(text, style, maxLines = maxLines, constraints = Constraints(maxWidth = c.maxWidth))
        val left = (0 until r.lineCount).minOf { r.getLineLeft(it) }
        val right = (0 until r.lineCount).maxOf { r.getLineRight(it) }
        result = r; minX = left
        layout(ceil(right - left).toInt(), r.size.height) {}
    }
}
```

**Porting notes:** chat bubbles and wrapped chips.

---

## 7. Selection UI

<a id="selection-model-summary"></a>
### Selection model (summary)

**Source:** `selection/DetailSongSelection.kt:16`, `selection/LibrarySelectionUtils.kt:12` (`toggleOrderedSelection`)

**Use for:** the state behind every multi-select surface.

**Rules used everywhere:**
1. A long press on any row enters selection mode and selects that row (haptic `HapticFeedbackType.LongPress`).
2. While selection mode is on, a tap toggles instead of opening.
3. Selection order is kept. The badge shows the 1-based position (`selectionIndex + 1`), so "play selected" follows the order the user picked.
4. Back (`BackHandler(enabled = isSelectionMode)`) clears the selection. Switching tab clears it too.
5. Swipe actions are disabled in selection mode.
6. `keepVisible(visibleKeys)` drops selected keys that are no longer in the list (after a filter or delete).
7. `completionCallback()` snapshots the selection. A batch action clears it only if the selection has not changed since the action started.

**Compose recipe:**
```kotlin
@Stable
class OrderedSelection<K> {
    var keys by mutableStateOf<List<K>>(emptyList()); private set
    val isActive by derivedStateOf { keys.isNotEmpty() }
    fun indexOf(key: K): Int? = keys.indexOf(key).takeIf { it >= 0 }
    fun toggle(key: K) { keys = if (key in keys) keys - key else keys + key }
    fun clear() { keys = emptyList() }
    fun selectAll(visible: List<K>) { keys = visible }
    fun keepVisible(visible: Set<K>) { if (!visible.containsAll(keys)) keys = keys.filter { it in visible } }
    fun completionCallback(): () -> Unit { val snap = keys; return { if (keys === snap) clear() } }
}
```

---

<a id="selection-badge"></a>
### Selection badge

**Source:** inline in `PlaylistGridItem`, `PlaylistItem`, `ArtistListItem`, `AlbumGridItemRedesigned`, `AlbumListItem` (there is no single shared composable; `SelectionBadge` is the name used in this doc's recipes)

**Use for:** the round marker on a selected card that shows its pick order.

**Specs:**

| Host | Size | Position | Text |
|---|---|---|---|
| Grid tile (`PlaylistGridItem`) | 28.dp | TopEnd, padding 16.dp | `labelMedium` Bold, or `CheckCircle` 16.dp |
| Album grid card | 28.dp | TopEnd, padding 10.dp | `labelMedium` Bold, or a check mark |
| Playlist list card | 26.dp | trailing in the row | `labelMedium` Bold |
| Artist row | 28.dp | CenterEnd, end padding 14.dp | `labelMedium` Bold |
| Album list row | 24.dp | TopEnd, padding 8.dp | `labelSmall` |
| Colours | circle `primary`, content `onPrimary` | | |

**Compose recipe:**
```kotlin
@Composable
fun SelectionBadge(index: Int?, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Box(modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
        if (index != null) Text("${index + 1}", style = if (size < 26.dp) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
        else Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
    }
}
```

---

<a id="selectioncountpill"></a>
### SelectionCountPill

**Source:** `components/subcomps/SelectionActionRow.kt:184`

**Use for:** a floating "3 selected" pill that drops in at the top of a list while selecting.

**Anatomy:**
```
        ( (v) 3 selected )      primaryContainer, shadow 6dp
```

**Specs:**

| Part | Value |
|---|---|
| Container | `Surface`, `AbsoluteSmoothCornerShape(20.dp, 60)`, `primaryContainer`, `shadowElevation = 6.dp`, `tonalElevation = 2.dp` |
| Outer padding | 8.dp |
| Inner padding | horizontal 14.dp, vertical 8.dp |
| Icon | `Icons.Rounded.CheckCircle` 18.dp `onPrimaryContainer` |
| Gap | 6.dp |
| Text | localised "N selected", `labelLarge` SemiBold |
| Placement | collection screens: `Alignment.TopCenter`, `zIndex(1f)` over the pager; detail screens: above the bottom action bar |

**States & motion:** `AnimatedVisibility(visible)`:
- enter = `slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { -it } + fadeIn() + scaleIn(initialScale = 0.8f)`
- exit = `slideOutVertically { -it } + fadeOut() + scaleOut(targetScale = 0.8f)`

**Compose recipe:**
```kotlin
@Composable
fun SelectionCountPill(count: Int, visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = slideInVertically(spring(Spring.DampingRatioMediumBouncy)) { -it } + fadeIn() + scaleIn(initialScale = 0.8f),
        exit = slideOutVertically { -it } + fadeOut() + scaleOut(targetScale = 0.8f),
    ) {
        Surface(
            modifier = Modifier.padding(8.dp),
            shape = AbsoluteSmoothCornerShape(20.dp, 60),
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 6.dp, tonalElevation = 2.dp,
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("$count selected", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
```

**Porting notes:** unchanged for any app.

---

<a id="selectionactionrow"></a>
### SelectionActionRow

**Source:** `components/subcomps/SelectionActionRow.kt`

**Use for:** the row that replaces the normal action row while selecting: Select all, Deselect, and an Options button that opens the batch-actions sheet.

**Anatomy:**
```
 ( [select_all] Select all )|( [deselect] Deselect )            ( : )
   outer 26 / inner 8, 3dp segment gap, height 44                36w
```

**Specs:**

| Part | Value |
|---|---|
| Height | 44.dp (`buttonHeight`) |
| Corners | outer 26.dp, inner 8.dp, all `AbsoluteSmoothCornerShape` smoothing 60; segment gap 3.dp |
| Row | padding horizontal 4.dp, `Arrangement.SpaceBetween` |
| Select all | `FilledTonalButton`, `secondaryContainer` / `onSecondaryContainer`, `Icons.Rounded.SelectAll` 18.dp, 6.dp gap, `labelLarge` Medium RoundedSans, content padding horizontal 14.dp. Shape: start 26, end 8 |
| Deselect | `FilledTonalButton`, `secondary` / `onSecondary`, `Icons.Rounded.Deselect`. Shape: start 8, end 26 |
| Options | `FilledTonalButton` width 36.dp, content padding 2.dp, `primaryContainer`, `Icons.Rounded.MoreVert` 20.dp, all corners 26.dp. Opens `MultiSelectionBottomSheet` |

**States & motion:** swapped in for the normal action row by `AnimatedContent`: entering = `slideInHorizontally { -it } + fadeIn()`, exiting = `slideOutHorizontally { it } + fadeOut()` (see the collection-screen pattern).

**Compose recipe:**
```kotlin
@Composable
fun SelectionActionRow(onSelectAll: () -> Unit, onDeselect: () -> Unit, onOptions: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    fun seg(start: Dp, end: Dp) = AbsoluteSmoothCornerShape(
        cornerRadiusTL = start, smoothnessAsPercentTL = 60, cornerRadiusBL = start, smoothnessAsPercentBL = 60,
        cornerRadiusTR = end, smoothnessAsPercentTR = 60, cornerRadiusBR = end, smoothnessAsPercentBR = 60,
    )
    val label = MaterialTheme.typography.labelLarge.copy(fontFamily = RoundedSans, fontWeight = FontWeight.Medium)
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            FilledTonalButton(onSelectAll, Modifier.height(44.dp), shape = seg(26.dp, 8.dp),
                colors = ButtonDefaults.filledTonalButtonColors(cs.secondaryContainer, cs.onSecondaryContainer),
                contentPadding = PaddingValues(horizontal = 14.dp)) {
                Icon(Icons.Rounded.SelectAll, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Select all", style = label)
            }
            FilledTonalButton(onDeselect, Modifier.height(44.dp), shape = seg(8.dp, 26.dp),
                colors = ButtonDefaults.filledTonalButtonColors(cs.secondary, cs.onSecondary),
                contentPadding = PaddingValues(horizontal = 14.dp)) {
                Icon(Icons.Rounded.Deselect, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Deselect", style = label)
            }
        }
        FilledTonalButton(onOptions, Modifier.height(44.dp).width(36.dp), shape = seg(26.dp, 26.dp),
            colors = ButtonDefaults.filledTonalButtonColors(cs.primaryContainer, cs.onPrimaryContainer),
            contentPadding = PaddingValues(2.dp)) { Icon(Icons.Rounded.MoreVert, "Options", Modifier.size(20.dp)) }
    }
}
```

**Porting notes:** the batch sheet for tasks would hold Complete, Move to project, Set due date, Add label and Delete.

---

<a id="selectionheader-and-stackedcoverarts"></a>
### SelectionHeader and StackedCoverArts

**Source:** `components/subcomps/SelectionHeader.kt:72`

**Use for:** a rich selection header: overlapping thumbnails of the picked items, a big animated count, and quick actions (share, like, play).

**Anatomy:**
```
 (o)(o)(o)(o)(o)(+3)  16   12          (share) (fav) ( > Play )
                           selected
```

**Specs:**

| Part | Value |
|---|---|
| Row | padding horizontal 16.dp, vertical 12.dp, `SpaceBetween` |
| Stack | up to 5 images, 48.dp each, overlap 20.dp (step 28.dp); `zIndex` decreases left to right |
| Each image | `shadow(2.dp, CircleShape)`, `border(2.dp, surface, CircleShape)`, background `surfaceVariant`, targetSize 144 px |
| Overflow chip | "+N", 48.dp circle `tertiaryContainer`, `labelLarge` Bold `onTertiaryContainer` |
| Gap | 16.dp |
| Count | `AnimatedContent`: when increasing, `scaleIn(spring(MediumBouncy)) + fadeIn() togetherWith fadeOut()`. Style `headlineMedium` Bold RoundedSans |
| Label | `bodyMedium` `onSurfaceVariant` |
| Actions | spaced 8.dp. Share: `FilledTonalIconButton` 48.dp `surfaceContainerHigh` / `onSurface`, icon 22.dp. Like: `FilledIconButton` 48.dp `errorContainer` / `onErrorContainer`, `Favorite`. Play: `MediumExtendedFloatingActionButton` height 48.dp, `primaryContainer`, `PlayArrow` 24.dp, 6.dp gap, `labelLarge` SemiBold RoundedSans |

**Compose recipe:**
```kotlin
@Composable
fun StackedThumbs(images: List<Any?>, max: Int = 5, size: Dp = 48.dp, overlap: Dp = 20.dp) {
    val cs = MaterialTheme.colorScheme
    val shown = images.take(max)
    val extra = images.size - shown.size
    Box(Modifier.height(size).width(size + (size - overlap) * (shown.size - 1 + if (extra > 0) 1 else 0))) {
        shown.forEachIndexed { i, m ->
            SmartImage(
                model = m, contentDescription = null, targetSize = Size(144, 144),
                modifier = Modifier.offset(x = (size - overlap) * i).zIndex((max - i).toFloat()).size(size)
                    .shadow(2.dp, CircleShape).border(2.dp, cs.surface, CircleShape).clip(CircleShape).background(cs.surfaceVariant),
            )
        }
        if (extra > 0) Box(
            Modifier.offset(x = (size - overlap) * shown.size).size(size).clip(CircleShape).background(cs.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) { Text("+$extra", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.onTertiaryContainer) }
    }
}

@Composable
fun AnimatedCount(count: Int) {
    AnimatedContent(count, transitionSpec = {
        if (targetState > initialState) (scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith fadeOut()
        else fadeIn() togetherWith fadeOut()
    }, label = "count") {
        Text("$it", style = MaterialTheme.typography.headlineMedium.copy(fontFamily = RoundedSans), fontWeight = FontWeight.Bold)
    }
}
```

**Porting notes:** in a task app the thumbnails become project-colour dots and the Play FAB becomes "Complete".

---

<a id="detailsongselectioncontrols"></a>
### DetailSongSelectionControls

**Source:** `components/DetailSongSelectionControls.kt`

**Use for:** the floating selection dock at the bottom of a detail screen.

**Anatomy:**
```
              ( (v) 3 selected )
  +--------------------------------------------------+
  | ( Select all )|( Deselect )               ( : )  |   Surface CircleShape,
  +--------------------------------------------------+   surfaceContainerLowest, shadow 8dp
```

**Specs:**
- Reserved height: `DetailSongSelectionControlsHeight = 112.dp`. Add it to the list's bottom content padding while selecting.
- `Column(padding horizontal 16.dp, horizontalAlignment = CenterHorizontally)`: `SelectionCountPill`, then `Surface(shape = CircleShape, color = surfaceContainerLowest, shadowElevation = 8.dp)` holding `SelectionActionRow` with 8.dp padding.
- Options open `MultiSelectionBottomSheet` (play all, add to queue, play next, add to playlist, like, share, download, delete, batch edit, select everything between the first and last pick).

**Compose recipe:**
```kotlin
@Composable
fun BoxScope.DetailSelectionDock(count: Int, visible: Boolean, bottomInset: Dp, onSelectAll: () -> Unit, onDeselect: () -> Unit, onOptions: () -> Unit) {
    AnimatedVisibility(visible, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset),
        enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SelectionCountPill(count, visible = true)
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 8.dp) {
                SelectionActionRow(onSelectAll, onDeselect, onOptions, Modifier.padding(8.dp))
            }
        }
    }
}
```
The enter and exit transitions of the dock itself are a reasonable default; the source's own wrapper is not documented here.

---

<a id="dragtoselect"></a>
### dragToSelect

**Source:** `selection/DragToSelect.kt:106` (state at 55), `selection/DragToSelectGeometry.kt`, `selection/DragSelectionTracker.kt:33`

**Use for:** Google Photos-style "long press, then drag across rows to select a range", with auto-scroll at the edges.

**Specs and behaviour:**

| Rule | Detail |
|---|---|
| API | `Modifier.dragToSelect(state, listState, itemAt: (Int) -> T?, itemKey: (T) -> Any, selectedKeys: () -> Set<Any>, onSelectionChange: (select, deselect) -> Unit, topInset, bottomInset)`. The list must not use `reverseLayout` |
| Arming | the row's long press calls `state.onItemLongPressed(item)`. It arms only if a finger is still down |
| Pointer pass | handled on `PointerEventPass.Initial`; once armed, events are consumed so the list and any pager freeze |
| Range | anchored on the long-pressed row; opens only after touch slop (`DragRangeGate`). Rows entered take the anchor's new state; rows left are restored to their state before the drag. Selection order follows the finger |
| Haptic | `HapticFeedbackType.SegmentFrequentTick` on each step |
| Auto-scroll zone | `edgeZone = min(56.dp, band / 4)` inside the band between `topInset` and `height - bottomInset` |
| Auto-scroll speed | depth into zone (0..1) x 1000.dp/s; minimum 0.15 of max once inside a zone; full speed past the band edge (over the mini player) |
| Edge gate | an edge only starts scrolling after the finger has been outside it, or moved toward it by more than slop (`AutoScrollEdgeGate`). This stops the start row, if it is inside a zone, from scrolling immediately |
| Nested scroll | the scroll is offered to nested-scroll parents first (so a collapsing header collapses); what is left is dropped |
| Early end | the drag ends if rows move under the finger or the selection changes elsewhere (`selectedKeys()` no longer equals the set the last step left) |
| Insets | top = collapsing bar height; bottom = nav bar + mini player |

**Compose recipe (core geometry; wire into your own `pointerInput`):**
```kotlin
fun autoScrollVelocity(y: Float, bandTop: Float, bandBottom: Float, edgeZone: Float, maxVelocity: Float): Float {
    val band = bandBottom - bandTop
    if (band <= 0f || edgeZone <= 0f) return 0f
    val zone = minOf(edgeZone, band / 4f)
    val depth = when {
        y < bandTop + zone -> -(bandTop + zone - y) / zone
        y > bandBottom - zone -> (y - (bandBottom - zone)) / zone
        else -> return 0f
    }.coerceIn(-1f, 1f)
    return maxVelocity * if (depth < 0f) minOf(depth, -0.15f) else maxOf(depth, 0.15f)
}

class EdgeGate(private val startY: Float, private val slop: Float) {
    private var topOpen = false; private var bottomOpen = false
    fun filter(v: Float, y: Float): Float {
        if (v >= 0f || y < startY - slop) topOpen = true
        if (v <= 0f || y > startY + slop) bottomOpen = true
        return when { v < 0f && topOpen -> v; v > 0f && bottomOpen -> v; else -> 0f }
    }
}

fun itemIndexAtY(list: LazyListState, y: Float): Int? =
    list.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size }?.index

/** Applies the range [anchor..current]: entered rows get [target], rows that left the range go back to [before]. */
fun <K> applyRange(order: List<K>, anchor: Int, prev: Int, cur: Int, target: Boolean, before: Set<K>, set: MutableList<K>) {
    val oldR = minOf(anchor, prev)..maxOf(anchor, prev)
    val newR = minOf(anchor, cur)..maxOf(anchor, cur)
    (oldR - newR.toSet()).forEach { i -> val k = order[i]; if (k in before) { if (k !in set) set += k } else set -= k }
    val walk = if (cur >= anchor) newR else newR.reversed()
    walk.forEach { i -> val k = order[i]; if (target) { if (k !in set) set += k } else set -= k }
}
```
Run auto-scroll in a coroutine loop: `listState.scrollBy(velocity * frameSeconds)` each frame while armed, then re-hit-test the finger.

**Porting notes:** this is the most reusable piece for a task app with long lists. Grids need a 2D `itemIndexAt(x, y)`; the rest is the same.

---

## 8. Action rows

<a id="libraryactionrow"></a>
### LibraryActionRow

**Source:** `components/subcomps/LibraryActionRow.kt:125`

**Use for:** the strip above a collection: a big primary action on the left (Shuffle or New), an optional secondary action, and a segmented group of small icon buttons on the right (locate current, filter, sort). In folder mode it turns into breadcrumbs.

**Anatomy:**
```
 4 ( [shuffle] Shuffle  )( Import )            ( loc )( filter )( sort )
    tertiaryContainer      secondaryContainer   42dp segmented icon group
    start 26 / end 26->8   start 8 / end 26     26 | 8 ... 8 | 26
```

**Specs:**

| Part | Value |
|---|---|
| Container | `AnimatedContent(mode)` where mode is SHUFFLE, PLAYLIST or BREADCRUMBS; height 48.dp |
| Row | height 48.dp, padding start 4.dp, `SpaceBetween` |
| Main button | `FilledTonalButton` height 42.dp; `tertiaryContainer` / `onTertiaryContainer`; elevation 4.dp default, 6.dp pressed; content padding horizontal 16.dp, vertical 10.dp |
| Main shape | start corners 26.dp; end corners animate 26 -> 8.dp when the secondary button is shown |
| Main icon | `Icons.Rounded.Shuffle` or `Icons.AutoMirrored.Rounded.PlaylistAdd`, 20.dp, `rotationZ = iconRotation` (0 or 360, `tween(300, FastOutSlowInEasing)`), 8.dp gap |
| Main label | `labelLarge` Medium, `Modifier.animateContentSize()` |
| Secondary (Import) | 8.dp spacer; `secondaryContainer`; start 8.dp, end 26.dp; padding 14 x 10 |
| Icon group | buttons 42.dp; gaps animate 0 <-> 4.dp |
| Locate | `Icons.Rounded.MyLocation`, shape start 26 / end 8; enters with `slideInHorizontally { it / 2 } + fadeIn()` |
| Filter | wrapped in `TooltipBox(positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above), tooltip = { PlainTooltip { Text(...) } })`. Icons: `Dataset` (all), `Cloud`, `PhoneAndroid`. Container `secondaryContainer` -> `tertiaryContainer` while filtering (`defaultEffectsSpec`) |
| Filter press | scale 0.88 and corners morph to 21.dp (fully round at 42.dp), `fastSpatialSpec` |
| Filter icon swap | `AnimatedContent`: `scaleIn(fastSpatial, 0.4f) + fadeIn() togetherWith scaleOut(targetScale = 0.4f) + fadeOut()`; the new icon spins from -90 to 0 deg with `defaultSpatialSpec` |
| Sort | `Icons.AutoMirrored.Rounded.Sort`; start corner 8.dp if a button precedes it, else 26.dp; end 26.dp. Opens `LibrarySortBottomSheet` |

**States & motion:**
- Mode change: `(slideInVertically(tween(240, easing = FastOutSlowInEasing)) { dir * it / 2 } + fadeIn(tween(180))) togetherWith (slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { -dir * it / 2 } + fadeOut(tween(120))) using SizeTransform(clip = false)`. `dir` is +1 when going "deeper" (to breadcrumbs).
- Secondary button: enter `fadeIn() + expandHorizontally(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), expandFrom = Alignment.Start)`, exit `fadeOut() + shrinkHorizontally(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium))`.

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollectionActionRow(
    mainLabel: String, mainIcon: ImageVector, onMain: () -> Unit,
    showSecondary: Boolean, secondaryLabel: String, onSecondary: () -> Unit,
    showLocate: Boolean, onLocate: () -> Unit,
    filterActive: Boolean, filterIcon: ImageVector, onFilter: () -> Unit,
    onSort: () -> Unit, mainIconRotation: Float = 0f,
) {
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val mainEnd by animateDpAsState(if (showSecondary) 8.dp else 26.dp, label = "mainEnd")
    Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(
                onClick = onMain, modifier = Modifier.height(42.dp),
                shape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = mainEnd, bottomEnd = mainEnd),
                colors = ButtonDefaults.filledTonalButtonColors(cs.tertiaryContainer, cs.onTertiaryContainer),
                elevation = ButtonDefaults.filledTonalButtonElevation(defaultElevation = 4.dp, pressedElevation = 6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Icon(mainIcon, null, Modifier.size(20.dp).graphicsLayer { rotationZ = mainIconRotation })
                Spacer(Modifier.width(8.dp))
                Text(mainLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, modifier = Modifier.animateContentSize())
            }
            AnimatedVisibility(
                showSecondary,
                enter = fadeIn() + expandHorizontally(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), expandFrom = Alignment.Start),
                exit = fadeOut() + shrinkHorizontally(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium)),
            ) {
                Row { Spacer(Modifier.width(8.dp))
                    FilledTonalButton(onSecondary, Modifier.height(42.dp),
                        shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 26.dp, bottomEnd = 26.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(cs.secondaryContainer, cs.onSecondaryContainer),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) { Text(secondaryLabel) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val gap by animateDpAsState(if (showLocate) 4.dp else 0.dp, label = "gap")
            AnimatedVisibility(showLocate, enter = slideInHorizontally { it / 2 } + fadeIn(), exit = slideOutHorizontally { it / 2 } + fadeOut()) {
                FilledTonalIconButton(onLocate, Modifier.size(42.dp), shape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 8.dp, bottomEnd = 8.dp)) {
                    Icon(Icons.Rounded.MyLocation, "Locate")
                }
            }
            Spacer(Modifier.width(gap))
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.88f else 1f, motion.fastSpatialSpec(), label = "fs")
            // Inner corners are 8dp (26dp at the outer start when nothing precedes); a press rounds all of them to 21dp.
            val startR by animateDpAsState(if (pressed) 21.dp else if (showLocate) 8.dp else 26.dp, motion.fastSpatialSpec(), label = "fs0")
            val endR by animateDpAsState(if (pressed) 21.dp else 8.dp, motion.fastSpatialSpec(), label = "fe0")
            val container by animateColorAsState(if (filterActive) cs.tertiaryContainer else cs.secondaryContainer, motion.defaultEffectsSpec(), label = "fc")
            FilledTonalIconButton(onFilter, Modifier.size(42.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                shape = RoundedCornerShape(topStart = startR, bottomStart = startR, topEnd = endR, bottomEnd = endR),
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = container), interactionSource = interaction) {
                AnimatedContent(filterIcon, transitionSpec = { (scaleIn(motion.fastSpatialSpec(), 0.4f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.4f) + fadeOut()) }, label = "fi") { icon ->
                    val spin = remember { Animatable(-90f) }
                    LaunchedEffect(icon) { spin.animateTo(0f, motion.defaultSpatialSpec()) }
                    Icon(icon, "Filter", Modifier.graphicsLayer { rotationZ = spin.value })
                }
            }
            Spacer(Modifier.width(4.dp))
            FilledTonalIconButton(onSort, Modifier.size(42.dp), shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 26.dp, bottomEnd = 26.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Sort, "Sort")
            }
        }
    }
}
```

**Porting notes:** task app: main = "New task" (Add icon), secondary = "Import", locate = "Jump to today", filter = All / Mine / Shared, sort = due date / priority. Keep the rule that the corners between neighbours are 8.dp and outside corners are 26.dp.

---

<a id="breadcrumbs"></a>
### Breadcrumbs

**Source:** `components/subcomps/LibraryActionRow.kt:532`

**Use for:** a path bar for nested folders or projects.

**Anatomy:**
```
 (<-)  8  |fade| Music > Albums > 2021 > **Live** |fade|
  36dp tonal        LazyRow, auto-scrolls to end
```

**Specs:**

| Part | Value |
|---|---|
| Back | `FilledTonalIconButton` 36.dp. At the root it shows `Icons.Rounded.Home` and is disabled; otherwise `Icons.AutoMirrored.Rounded.ArrowBack`. 8.dp gap after |
| Path | `LazyRow` with 12.dp start and end spacers; `LaunchedEffect(path) { animateScrollToItem(lastIndex) }` |
| Edge fades | 24.dp `DstIn` fades, shown only on a side that can scroll (`canScrollBackward` / `canScrollForward`) |
| Segment | `titleSmall` RoundedSans. Last: Bold `primary`. Others: Normal `onSurfaceVariant`. `clip(CircleShape).clickable().padding(horizontal = 8.dp, vertical = 4.dp)` |
| Separator | `Icons.AutoMirrored.Rounded.KeyboardArrowRight` (chevron) 20.dp, `onSurfaceVariant.copy(alpha = 0.6f)` |

**Compose recipe:**
```kotlin
@Composable
fun Breadcrumbs(path: List<String>, isRoot: Boolean, onBack: () -> Unit, onSegment: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val list = rememberLazyListState()
    LaunchedEffect(path) { if (path.isNotEmpty()) list.animateScrollToItem(path.lastIndex * 2 + 1) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onBack, Modifier.size(36.dp), enabled = !isRoot) {
            Icon(if (isRoot) Icons.Rounded.Home else Icons.AutoMirrored.Rounded.ArrowBack, null)
        }
        Spacer(Modifier.width(8.dp))
        val fadeStart = list.canScrollBackward; val fadeEnd = list.canScrollForward
        LazyRow(
            state = list, verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                val f = 24.dp.toPx() / size.width
                drawRect(Brush.horizontalGradient(
                    0f to if (fadeStart) Color.Transparent else Color.Black, f to Color.Black,
                    1f - f to Color.Black, 1f to if (fadeEnd) Color.Transparent else Color.Black,
                ), blendMode = BlendMode.DstIn)
            },
        ) {
            item { Spacer(Modifier.width(12.dp)) }
            path.forEachIndexed { i, name ->
                item {
                    val last = i == path.lastIndex
                    Text(name, style = MaterialTheme.typography.titleSmall.copy(fontFamily = RoundedSans),
                        fontWeight = if (last) FontWeight.Bold else FontWeight.Normal,
                        color = if (last) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.clip(CircleShape).clickable { onSegment(i) }.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                if (i != path.lastIndex) item { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant.copy(alpha = 0.6f)) }
            }
            item { Spacer(Modifier.width(12.dp)) }
        }
    }
}
```

**Porting notes:** nested projects or sub-folders in any app.

---

## 9. Empty, loading and error states

<a id="libraryexpressiveemptystate"></a>
### LibraryExpressiveEmptyState

**Source:** `screens/LibraryEmptyState.kt:135`

**Use for:** a quiet, small empty state inside a tab. It is deliberately understated: a small icon and two lines of text.

**Specs:**

| Part | Value |
|---|---|
| Container | `Column(fillMaxSize, padding start/end 28.dp, bottom = navBar + miniPlayer + 24.dp)`, centred both ways, `spacedBy(4.dp)` |
| Icon | 20.dp, `onSurfaceVariant.copy(alpha = 0.7f)` |
| Title | `titleSmall` `onSurfaceVariant`, `TextAlign.Center` |
| Body | `bodySmall` `onSurfaceVariant.copy(alpha = 0.7f)`, `TextAlign.Center` |
| Icons per tab | songs `music_off`, albums `album`, artists `artist`, favourites `favorite`, folders `folder`, playlists `playlist_play`, genres `category` |

**Compose recipe:**
```kotlin
@Composable
fun QuietEmptyState(icon: ImageVector, title: String, body: String, bottomInset: Dp) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, bottom = bottomInset + 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant.copy(alpha = 0.7f))
        Text(title, style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant.copy(alpha = 0.7f), textAlign = TextAlign.Center)
    }
}
```

**Porting notes:** "No tasks here" with `task_alt`, and "Add one with the + button" as the body.

---

<a id="playlist-empty-state"></a>
### PlaylistContainer empty state

**Source:** `components/PlaylistContainer.kt`

**Use for:** a slightly richer empty state with a decorative wave, for creatable collections.

**Specs:** top padding 28.dp, then:
1. `SineWaveLine`, height 32.dp, colour `primaryContainer.copy(alpha = 0.8f)`, stroke 3.dp, amplitude 4.dp, waves 7.6.
2. 16.dp gap, `Icons.AutoMirrored.Rounded.PlaylistPlay` 48.dp `onSurfaceVariant`.
3. 8.dp gap, title `titleMedium`.
4. 6.dp gap, hint `bodySmall` `onSurfaceVariant`.

**Compose recipe:**
```kotlin
@Composable
fun WaveEmptyState(icon: ImageVector, title: String, hint: String) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SineWaveLine(
            modifier = Modifier.fillMaxWidth().height(32.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
            strokeWidth = 3.dp, amplitude = 4.dp, waves = 7.6f,
        )
        Spacer(Modifier.height(16.dp))
        Icon(icon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
```
Check the parameter names of `SineWaveLine` against its own doc.

---

<a id="loading-and-error-blocks"></a>
### Loading and error blocks

**Source:** `components/PlaylistContainer.kt`, `screens/LibraryMediaTabs.kt`, `screens/AlbumDetailScreen.kt:192`, `screens/LibraryScreen.kt` (`LibrarySyncOverlay`, `LibraryInlineSyncIndicator`)

| State | Spec |
|---|---|
| Full-screen loading (detail) | `Box(fillMaxSize, Center) { ContainedLoadingIndicator() }` |
| Tab loading | skeleton list (see [Skeleton recipes](#skeleton-recipes)) |
| Pull to refresh | `PullToRefreshBox(isRefreshing, onRefresh, state, indicator = { PullToRefreshDefaults.LoadingIndicator(state, isRefreshing, Modifier.align(TopCenter)) })` |
| Inline sync | `AnimatedVisibility(enter = expandVertically(tween(220)) + fadeIn(), exit = shrinkVertically(tween(200)) + fadeOut())`, padding 16 x 6. Label `labelSmall`, 4.dp gap, `LinearWavyProgressIndicator(Modifier.fillMaxWidth().height(4.dp), color = primary, trackColor = surfaceContainerHighest)` |
| Blocking sync overlay | scrim `Color.Black.copy(alpha = 0.5f)` over everything, `LoadingIndicator(Modifier.size(64.dp))` centred |
| Tab error | centred column: `titleMedium` title, `bodySmall` message, `Button("Retry")` |
| Detail error | `Column(spacedBy 12.dp)`: message in `bodyLarge` `error`, then `FilledTonalButton("Retry")`, padding 16.dp |

---

<a id="createplaylistdialogredesigned"></a>
### CreatePlaylistDialogRedesigned

**Source:** `components/PlaylistContainer.kt` (`CreatePlaylistDialogRedesigned`)

**Use for:** a "name a new item" dialog (new playlist, project, list).

**Specs:**

| Part | Value |
|---|---|
| Dialog | `BasicAlertDialog` hosting a `Surface(shape = RoundedCornerShape(32.dp), color = surfaceContainerHigh, tonalElevation = 6.dp)` |
| Padding | 24.dp |
| Title | `headlineSmall` Bold RoundedSans |
| Field | `OutlinedTextField`, `RoundedCornerShape(16.dp)`, single line; focus requested after one frame (`LaunchedEffect(Unit) { awaitFrame(); focusRequester.requestFocus() }`) |
| Buttons | `Row(spacedBy(8.dp))`: `TextButton` (Cancel) and `Button` (Create), each `weight(1f)`, `RoundedCornerShape(16.dp)`; Create is disabled while the name is blank |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NameDialog(title: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { awaitFrame(); focus.requestFocus() }
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 6.dp) {
            Column(Modifier.padding(24.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = RoundedSans), fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(name, { name = it }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().focusRequester(focus))
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onDismiss, Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) { Text("Cancel") }
                    Button({ onConfirm(name.trim()) }, Modifier.weight(1f), enabled = name.isNotBlank(), shape = RoundedCornerShape(16.dp)) { Text(confirm) }
                }
            }
        }
    }
}
```
The 16.dp and 24.dp spacers between the title, field and buttons are a reasonable reading of the source, not exact values.

**Porting notes:** "New project" or "New list" in a task app.

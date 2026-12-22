# Data visualization and decorative components

This file covers the reusable pieces behind the app's dashboard, search, insights and recap screens: section headers, carousels, stat tiles, charts, selectors, progress bars, category tiles, info cards, and the decorative layer (collages, stars, morphing blobs, mesh gradients). With this file and the `foundations/` docs you can rebuild each piece without the source code.

The screens that put these pieces together are in `../patterns/home-search-and-insights.md`.

**Conventions used below**

- `P/` means `app/src/main/java/com/lostf1sh/pixelplayeross/presentation/`. `U/` means `app/src/main/java/com/lostf1sh/pixelplayeross/` (for `utils/` and `ui/theme/`).
- Colors are `MaterialTheme.colorScheme` roles, written as `role @ alpha` (for example `primary @ 0.72`). See `../foundations/color.md`.
- `SmoothShape(r)` means `AbsoluteSmoothCornerShape(r, 60)` from `com.github.racra:smooth-corner-rect-android-compose`. See `../foundations/shape.md`.
- `rememberFlexFont(weight, width, rond = 100f)` is the Google Sans Flex variable-font helper from `../foundations/typography.md` §5. "flex 700/118" means `rememberFlexFont(700, 118f)`.
- `MaterialShapes.X.toShape()` is the M3 Expressive polygon API (material3 1.5.0-beta). `RoundedStarShape` is defined in [§9.1](#91-roundedstarshape-parametric-star).
- Images use Coil 2.7 (`coil.compose.AsyncImage`). The app wraps this in `SmartImage(model, shape, targetSize)`. Recipes use `AsyncImage` + `clip(shape)` instead.
- Recipes are self-contained and use generic names (`Item`, `title`, `value`), so they port to any app (for example a to-do app).

---

## Table of contents

1. [Shared helpers](#1-shared-helpers)
2. [Section headers](#2-section-headers)
   - 2.1 Home section header with action button
   - 2.2 Insights section header
   - 2.3 Compact list section header
3. [Carousels and rows](#3-carousels-and-rows)
   - 3.1 Media card carousel
   - 3.2 Staggered pill rows (3-row scroller)
   - 3.3 Overlapping thumbnail stack
4. [Stat tiles](#4-stat-tiles)
   - 4.1 Hero vital card
   - 4.2 Bento habit grid
   - 4.3 Metric pill
   - 4.4 Story stat tile
   - 4.5 Highlight row
   - 4.6 Hero metric tile and info tile
5. [Selectors](#5-selectors)
   - 5.1 Range chip row (expanding icon)
   - 5.2 Bouncing pill tabs
   - 5.3 Connected segmented tab selector
   - 5.4 Metric toggle chips and metric badge
   - 5.5 Search filter chip
6. [Charts](#6-charts)
   - 6.1 Vertical bar chart (scrolling)
   - 6.2 Horizontal bar chart
   - 6.3 Mini timeline (card-sized bars)
   - 6.4 Canvas month bars
   - 6.5 Radial clock chart (ring)
   - 6.6 Capsule share bar (stacked proportion)
   - 6.7 Rank row with meter
   - 6.8 Spotlight (leader) card
   - 6.9 Segmented score meter
   - 6.10 Count-up number
7. [Progress](#7-progress)
   - 7.1 Story progress bar
   - 7.2 Sync progress card
   - 7.3 Labeled progress readout
8. [Category tile](#8-category-tile)
9. [Decorative shapes and drawing](#9-decorative-shapes-and-drawing)
   - 9.1 RoundedStarShape (parametric star)
   - 9.2 Polygon fit shape
   - 9.3 Shape collage (10 patterns)
   - 9.4 Icon collage (permission / onboarding)
   - 9.5 Morphing blob
   - 9.6 Rotating backdrop shape
   - 9.7 Vinyl disc
   - 9.8 Persona emblem (orbiting shapes)
   - 9.9 Mesh gradient painter
   - 9.10 Timestamp divider
   - 9.11 Sticker, chip and monogram
10. [Info cards](#10-info-cards)
    - 10.1 Capability card with status icon
    - 10.2 Finding row (tone-colored)
    - 10.3 Tonal chip and chip row
11. [Empty and loading states](#11-empty-and-loading-states)

---

## 1. Shared helpers

**Source:** `P/screens/StatsScreen.kt:497` (`rememberStatsFlexFont`), `:542` (`animatedPressScale`), `:559` (`animatedFraction`), `:578` (`segmentedItemShape`)

These four helpers come up again and again below. Define them once.

```kotlin
/** Card-level press feedback: scale to [pressedScale] with a bouncy spring. */
@Composable
fun animatedPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "pressScale",
    )
}

/** Grows from 0 to [target] when first shown, and follows [target] after that. */
@Composable
fun animatedFraction(target: Float): State<Float> {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.animateTo(target, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow))
    }
    return anim.asState()
}

/** Grouped rows on the insights screen: 22dp outer corners, 8dp inner corners. */
fun insightsSegmentShape(index: Int, count: Int): Shape =
    getSegmentedItemShape(index, count, outerRadius = 22.dp, innerRadius = 8.dp)

/** Smooth-corner shorthand used everywhere. */
fun SmoothShape(radius: Dp, smoothness: Int = 60) = AbsoluteSmoothCornerShape(radius, smoothness)
```

Use the press scale through `graphicsLayer { scaleX = s.value; scaleY = s.value }` so scrolling does not recompose.

---

## 2. Section headers

### 2.1 Home section header with action button

**Source:** `P/components/RecentlyAddedSection.kt:50`, `P/components/RecentlyPlayedSection.kt:74`

**Use for:** a dashboard section title with one round action (play all, see all).

**Anatomy**
```
|<-14->  Title (titleLarge SemiBold)                [  >  ]  <-14->|
         ^ +6 start padding                          64x40 pill
```

**Specs**

| Part | Value |
|---|---|
| Row | `fillMaxWidth`, padding horizontal 14dp, `SpaceBetween`, center vertically |
| Title | `titleLarge`, `FontWeight.SemiBold`, `onSurface`, start padding 6dp |
| Button | `FilledIconButton`, size 64 x 40dp, container `surfaceContainerHigh`, content `secondary` |
| Icon | `PlayArrow` 20dp (play all) or `AutoMirrored.ArrowForward` 18dp (see all) |
| Gap to content | Column `spacedBy(12.dp)` |

**States & motion:** none. The button uses the default ripple.

**Compose recipe**
```kotlin
@Composable
fun HomeSectionHeader(
    title: String,
    icon: ImageVector,
    iconSize: Dp = 20.dp,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp),
        )
        FilledIconButton(
            onClick = onAction,
            modifier = Modifier.size(width = 64.dp, height = 40.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.secondary,
            ),
        ) { Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize)) }
    }
}
```

**Porting notes:** For a to-do dashboard, use "Today" with a `PlayArrow`-style action ("start focus") or "Upcoming" with `ArrowForward`. The default `FilledIconButton` shape is a full pill, so 64 x 40 reads as a stadium.

### 2.2 Insights section header

**Source:** `P/screens/StatsScreen.kt:513`

**Use for:** a title with a subtitle above an insights block (charts, bento grids).

**Specs**

| Part | Value |
|---|---|
| Column | padding horizontal 4dp, `spacedBy(2.dp)` |
| Title | `titleLarge` with font flex 700/118, `onSurface` |
| Subtitle | `bodyMedium`, `onSurfaceVariant` |

A larger variant titles the timeline section. It uses its own style: gflex wght 570, 24sp, line height 28sp, letter spacing -0.2sp.

```kotlin
@Composable
fun InsightsSectionHeader(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge,
            fontFamily = rememberFlexFont(700, 118f), color = MaterialTheme.colorScheme.onSurface)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
```

### 2.3 Compact list section header

**Source:** `P/screens/SearchScreen.kt:1052`, `P/youtube/YouTubeComponents.kt:173`

| Variant | Style | Padding |
|---|---|---|
| Search results section ("Songs", "Albums") | `titleMedium` Bold, `onSurface` | vertical 8, horizontal 4 |
| Remote / secondary feed header | `titleLarge` SemiBold | start 20, end 16, vertical 8 |
| Source divider ("From the web") | `headlineSmall`, `primary` | start 16, end 16, top 24, bottom 4 |

```kotlin
@Composable
fun ListSectionHeader(title: String) = Text(
    title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
)
```

---

## 3. Carousels and rows

### 3.1 Media card carousel

**Source:** `P/components/RecentlyAddedSection.kt:129` (`HomeSongCard`)

**Use for:** a horizontal row of square-art cards (recent items, projects, templates).

**Anatomy**
```
 ╭──────────────╮ 136 wide, corner 18, padding 8
 │ ╭──────────╮ │
 │ │  art     │ │ 120 x 120, corner 12 (or circle)
 │ ╰──────────╯ │
 │ Title        │ titleSmall SemiBold, 1 line
 │ Subtitle     │ bodySmall, 1 line (always present)
 ╰──────────────╯
```

**Specs**

| Part | Normal | Current / active |
|---|---|---|
| Card | width 136dp, `RoundedCornerShape(18.dp)`, `surfaceContainerLow` | `secondaryContainer` + border 1.5dp `primary` |
| Padding | 8dp all sides | same |
| Art | 120dp (136 - 2 x 8), `RoundedCornerShape(12.dp)` or `CircleShape` for people | same |
| Title | spacer 8, `titleSmall` SemiBold, `onSurface`, 1 line, ellipsis | `onSecondaryContainer` |
| Subtitle | spacer 2, `bodySmall`, `onSurfaceVariant`, 1 line | `onSecondaryContainer @ 0.78` |
| Row | `LazyRow`, `spacedBy(12.dp)`, contentPadding start 16, end 24 | |
| Item cap | 20 items | |
| Coil size | request 320 x 320 px | |

The subtitle line is always drawn (as an empty string when there is no subtitle), so every card in the row has the same height.

**States & motion:** `combinedClickable` (tap opens, long-press shows options). No animation on the current-state swap.

**Compose recipe**
```kotlin
@Composable
fun MediaCard(
    imageUrl: Any?,
    title: String,
    subtitle: String?,
    isCurrent: Boolean,
    circularArt: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val cardWidth = 136.dp
    val artSize = cardWidth - 16.dp
    Column(
        modifier = Modifier
            .width(cardWidth)
            .clip(shape)
            .background(if (isCurrent) scheme.secondaryContainer else scheme.surfaceContainerLow)
            .then(if (isCurrent) Modifier.border(1.5.dp, scheme.primary, shape) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(imageUrl).size(320, 320).crossfade(true).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(artSize)
                .clip(if (circularArt) CircleShape else RoundedCornerShape(12.dp))
                .background(scheme.surfaceContainerHigh),
        )
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            color = if (isCurrent) scheme.onSecondaryContainer else scheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(subtitle.orEmpty(), style = MaterialTheme.typography.bodySmall,
            color = if (isCurrent) scheme.onSecondaryContainer.copy(alpha = 0.78f) else scheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun <T> MediaCarousel(items: List<T>, key: (T) -> Any, card: @Composable (T) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) { items(items.take(20), key = key) { card(it) } }
}
```

**Porting notes:** In a to-do app, use this for project cards (art = project cover or color block with an icon) and use the "current" state for the project now in focus.

### 3.2 Staggered pill rows (3-row scroller)

**Source:** `P/components/RecentlyPlayedSection.kt:74` (section), `:246` (`RecentlyPlayedPill`)

**Use for:** a dense, glanceable history. Three horizontal rows of pills of different widths scroll together as one block.

**Anatomy**
```
[(o) Title long....]  [(o) Short]  [(o) Medium title]   ->
[(o) Medium]  [(o) A much longer title...]  [(o) T]     ->
[(o) Short]  [(o) Medium title]                         ->
 ^ 38dp circle art, pill 58dp tall, one shared horizontal scroll
```

**Specs**

| Part | Value |
|---|---|
| Pill height | 58dp |
| Gap | 8dp between pills and between rows |
| Block height | 58 x 3 + 8 x 2 = 190dp |
| Rows | 3; show the section only when there are at least 4 items; at most 10 items |
| Art | 38dp `CircleShape` |
| Row padding inside pill | start (58 - 38) / 2 = 10dp, end 12dp, `spacedBy(10.dp)` |
| Title | `titleSmall`, `onPrimaryContainer`, 1 line |
| Subtitle | `bodySmall`, `onPrimaryContainer @ 0.80`, 1 line |
| Container | the item's own `primaryContainer` (from album art) or the theme `primaryContainer` |
| Shape | `RoundedCornerShape(29.dp)` (full pill) normally; `14.dp` when it is the current item |
| Scroll padding | start 8, end 24 |

**Width steps.** Compute `weighted = title.length + subtitle.length * 0.55`:

| weighted | width |
|---|---|
| < 18 | 148dp |
| < 28 | 166dp |
| < 40 | 184dp |
| < 54 | 202dp |
| otherwise | 220dp |

**Row distribution.** With `n` items: `base = n / 3`, `rem = n % 3`, so the row targets are `[base + (rem > 0), base + (rem > 1), base]`. Fill the rows column by column: item 0 goes to row 0, item 1 to row 1, item 2 to row 2, item 3 to row 0, and so on. Skip any row that has reached its target.

**States & motion:** corner radius and colors both animate with `tween(280)`. Long-press opens options.

**Compose recipe**
```kotlin
private val PillHeight = 58.dp
private val PillArt = 38.dp

fun pillWidthFor(title: String, subtitle: String): Dp {
    val w = title.length + subtitle.length * 0.55f
    return when { w < 18 -> 148.dp; w < 28 -> 166.dp; w < 40 -> 184.dp; w < 54 -> 202.dp; else -> 220.dp }
}

fun <T> distributeIntoRows(items: List<T>, rows: Int = 3): List<List<T>> {
    val base = items.size / rows
    val rem = items.size % rows
    val targets = IntArray(rows) { base + if (it < rem) 1 else 0 }
    val out = List(rows) { mutableListOf<T>() }
    var row = 0
    for (item in items) {
        while (out[row].size >= targets[row]) row = (row + 1) % rows
        out[row] += item
        row = (row + 1) % rows
    }
    return out
}

@Composable
fun StaggeredPillRows(items: List<PillItem>, onClick: (PillItem) -> Unit) {
    if (items.size < 4) return
    val rows = remember(items) { distributeIntoRows(items.take(10)) }
    Box(
        Modifier.fillMaxWidth().height(PillHeight * 3 + 8.dp * 2)
            .horizontalScroll(rememberScrollState())
            .padding(start = 8.dp, end = 24.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { Pill(it, onClick = { onClick(it) }) }
                }
            }
        }
    }
}

@Composable
private fun Pill(item: PillItem, onClick: () -> Unit) {
    val container = item.containerColor ?: MaterialTheme.colorScheme.primaryContainer
    val content = item.contentColor ?: MaterialTheme.colorScheme.onPrimaryContainer
    val radius by animateDpAsState(if (item.isCurrent) 14.dp else PillHeight / 2, tween(280), label = "r")
    val bg by animateColorAsState(container, tween(280), label = "bg")
    val fg by animateColorAsState(content, tween(280), label = "fg")
    Row(
        Modifier.width(pillWidthFor(item.title, item.subtitle)).height(PillHeight)
            .clip(RoundedCornerShape(radius)).background(bg)
            .combinedClickable(onClick = onClick, onLongClick = {})
            .padding(start = (PillHeight - PillArt) / 2, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AsyncImage(item.imageUrl, null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(PillArt).clip(CircleShape))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.80f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

data class PillItem(val title: String, val subtitle: String, val imageUrl: Any?, val isCurrent: Boolean,
    val containerColor: Color? = null, val contentColor: Color? = null)
```

**Porting notes:** For a to-do app this works well for "recently completed" or "recent tags". Replace the art with a 38dp circle in the tag's color holding a 20dp icon.

### 3.3 Overlapping thumbnail stack

**Source:** `P/components/DailyMixSection.kt:73` (header thumbnails)

**Use for:** a small, playful preview of three items on a gradient header.

**Specs**

| Index | Size | Extra padding | Shape |
|---|---|---|---|
| 0 | 50dp | top 4dp | `RoundedStarShape(sides = 6, rotation = 10f)` (curve 0.09) |
| 1 | 44dp | bottom 4dp | `CircleShape` |
| 2 | 48dp | none | `SmoothShape(16.dp)` |

Each thumbnail has a 2dp border in `surface`, drawn with the same shape. The Row uses `spacedBy((-16).dp)` so the thumbnails overlap.

```kotlin
@Composable
fun ThumbnailStack(images: List<Any?>) {
    val specs = listOf(
        Triple(50.dp, Modifier.padding(top = 4.dp), RoundedStarShape(6, rotation = 10f)),
        Triple(44.dp, Modifier.padding(bottom = 4.dp), CircleShape),
        Triple(48.dp, Modifier, SmoothShape(16.dp)),
    )
    Row(horizontalArrangement = Arrangement.spacedBy((-16).dp), verticalAlignment = Alignment.CenterVertically) {
        images.take(3).forEachIndexed { i, img ->
            val (size, pad, shape) = specs[i]
            AsyncImage(img, null, contentScale = ContentScale.Crop,
                modifier = pad.size(size).border(2.dp, MaterialTheme.colorScheme.surface, shape).clip(shape))
        }
    }
}
```

---

## 4. Stat tiles

### 4.1 Hero vital card

**Source:** `P/screens/StatsScreen.kt:594` (`StatsHeroSection`), `:643` (`HeroVitalCard`)

**Use for:** the one or two big numbers at the top of an insights screen (total time, total count).

**Anatomy**
```
╭───────────────────────╮  SmoothShape(26dp, smoothness 80)
│ [*] Listening         │  30dp shaped icon chip + labelLarge @0.86
│                       │  spacer 18
│ 12h 40m               │  46dp-tall slot, 40sp auto-sized value
│                       │  spacer 12
│ ( 3h more than avg )  │  footer pill, surfaceContainerLowest
╰───────────────────────╯
```

**Specs**

| Part | Card A ("time") | Card B ("count") |
|---|---|---|
| Container / content | `primaryContainer` / `onPrimaryContainer` | `tertiaryContainer` / `onTertiaryContainer` |
| Icon chip shape | `RoundedStarShape(sides = 8, curve = 0.1)` | `MaterialShapes.Cookie9Sided` |
| Icon | `Headphones` | `MusicNote` |

| Part | Value |
|---|---|
| Layout | `Row(spacedBy(12.dp))`, each card `weight(1f)` |
| Shape | `AbsoluteSmoothCornerShape(26.dp, 80)` |
| Padding | start 16, end 16, top 16, bottom 14 |
| Icon chip | 30dp, background = accent (`primary` for A, `tertiary` for B), icon 16dp in `onPrimary` / `onTertiary` |
| Label | `labelLarge`, flex 620/108, content @ 0.86; chip and label in a Row `spacedBy(8.dp)` |
| Value slot | `height(46.dp)`, `contentAlignment = BottomStart` |
| Value | `BasicText`, 40sp, lineHeight 44sp, letterSpacing -0.5sp, flex 760/118, `autoSize = TextAutoSize.StepBased(22.sp, 40.sp, 1.sp)`, maxLines 1 |
| Footer pill | `CircleShape`, `surfaceContainerLowest`, padding h10 v5, `labelMedium` flex 600/104, `onSurface` |

**States & motion:** static. The value auto-sizes so "1,284" and "12h 40m" fit the same slot.

**Compose recipe**
```kotlin
@Composable
fun HeroVitalCard(
    label: String,
    value: String,
    footer: String?,
    icon: ImageVector,
    iconShape: Shape,
    container: Color,
    content: Color,
    accent: Color,
    onAccent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.clip(AbsoluteSmoothCornerShape(26.dp, 80)).background(container)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(iconShape).background(accent), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = onAccent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontFamily = rememberFlexFont(620, 108f),
                color = content.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(46.dp), contentAlignment = Alignment.BottomStart) {
            BasicText(
                text = value,
                style = TextStyle(fontFamily = rememberFlexFont(760, 118f), fontSize = 40.sp,
                    lineHeight = 44.sp, letterSpacing = (-0.5).sp, color = content),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 40.sp, stepSize = 1.sp),
            )
        }
        if (footer != null) {
            Spacer(Modifier.height(12.dp))
            Text(footer, modifier = Modifier.clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium, fontFamily = rememberFlexFont(600, 104f),
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

// Usage: two side by side
Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    val c = MaterialTheme.colorScheme
    HeroVitalCard("Focus time", "12h 40m", "This week", Icons.Rounded.Timer,
        RoundedStarShape(8, curve = 0.1), c.primaryContainer, c.onPrimaryContainer, c.primary, c.onPrimary, Modifier.weight(1f))
    HeroVitalCard("Tasks done", "184", "+12 vs last week", Icons.Rounded.CheckCircle,
        MaterialShapes.Cookie9Sided.toShape(), c.tertiaryContainer, c.onTertiaryContainer, c.tertiary, c.onTertiary, Modifier.weight(1f))
}
```

**Porting notes:** `TextAutoSize` needs Compose UI 1.8 or newer. For to-do insights, show "Focus time" and "Tasks completed".

### 4.2 Bento habit grid

**Source:** `P/screens/StatsScreen.kt:846` (`bentoShape`), `:858` (`ListeningHabitsGrid`), `:967` (`HabitTile`)

**Use for:** four secondary metrics in a 2 x 2 grid that reads as one rounded block.

**Anatomy**
```
╭─────────────┐ ┌─────────────╮   outer corner 26 on one corner per tile
│ (o)         │ │ (*)         │   inner corners 8
│ 34m         │ │ 12 days     │   gap 6
│ Avg session │ │ Streak      │
└─────────────┘ └─────────────┘
┌─────────────┐ ┌─────────────┐
│ ...         │ │ ...         │
╰─────────────┘ └─────────────╯
```

**Specs**

| Part | Value |
|---|---|
| Rows | 2 rows of 2, `Row(Modifier.height(IntrinsicSize.Min), spacedBy(6.dp))`, Column `spacedBy(6.dp)` |
| Tile shape | index 0: TL 26 / others 8; index 1: TR 26; index 2: BL 26; index 3: BR 26 |
| Tile | `surfaceContainer`, padding 16dp, `fillMaxHeight` |
| Icon container | 40dp; shapes by index: `CircleShape`, `MaterialShapes.Cookie9Sided`, `RoundedStarShape(8, 0.1)`, `RoundedCornerShape(12.dp)`; colors by index: `primaryContainer`, `secondaryContainer`, `tertiaryContainer`, `primaryContainer` with matching `on*` icon tint |
| Icon | 22dp |
| Spacer | `weight(1f)` with `heightIn(min = 18.dp)` |
| Value | `headlineSmall`, flex 750/110, `onSurface` |
| Label | `labelLarge`, flex 560/102, `onSurfaceVariant` |
| Supporting | `bodySmall`, `onSurfaceVariant @ 0.8`, top padding 2 |

The tiles in the app, in order: `Outlined.Hearing` (average session; circle, `primaryContainer`), `Outlined.CalendarMonth` (streak or most active day; Cookie9Sided, `secondaryContainer`), `Outlined.Bolt` (longest session; star 8/0.1, `tertiaryContainer`) and `Outlined.AutoGraph` (sessions per day; rounded 12dp, `primaryContainer`).

**Compose recipe**
```kotlin
fun bentoShape(index: Int, outer: Dp = 26.dp, inner: Dp = 8.dp) = RoundedCornerShape(
    topStart = if (index == 0) outer else inner,
    topEnd = if (index == 1) outer else inner,
    bottomStart = if (index == 2) outer else inner,
    bottomEnd = if (index == 3) outer else inner,
)

data class BentoMetric(val icon: ImageVector, val value: String, val label: String, val supporting: String?)

@Composable
fun BentoGrid(metrics: List<BentoMetric>) {
    val c = MaterialTheme.colorScheme
    val iconShapes = listOf(CircleShape, MaterialShapes.Cookie9Sided.toShape(),
        RoundedStarShape(8, curve = 0.1), RoundedCornerShape(12.dp))
    val iconColors = listOf(c.primaryContainer to c.onPrimaryContainer, c.secondaryContainer to c.onSecondaryContainer,
        c.tertiaryContainer to c.onTertiaryContainer, c.primaryContainer to c.onPrimaryContainer)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        metrics.take(4).chunked(2).forEachIndexed { rowIndex, pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEachIndexed { col, m ->
                    val i = rowIndex * 2 + col
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(bentoShape(i))
                            .background(c.surfaceContainer).padding(16.dp),
                    ) {
                        Box(Modifier.size(40.dp).clip(iconShapes[i]).background(iconColors[i].first),
                            contentAlignment = Alignment.Center) {
                            Icon(m.icon, null, tint = iconColors[i].second, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.weight(1f).heightIn(min = 18.dp))
                        Text(m.value, style = MaterialTheme.typography.headlineSmall, fontFamily = rememberFlexFont(750, 110f))
                        Text(m.label, style = MaterialTheme.typography.labelLarge, fontFamily = rememberFlexFont(560, 102f),
                            color = c.onSurfaceVariant)
                        m.supporting?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }
    }
}
```

**Porting notes:** With an odd count, add a `Spacer(Modifier.weight(1f))` in the last row and recompute which tile owns the bottom corners.

### 4.3 Metric pill

**Source:** `P/screens/StatsScreen.kt:2519` (`VarietyMetricPill`)

**Use for:** a pair of supporting numbers under a chart.

| Part | Value |
|---|---|
| Shape | `RoundedCornerShape(20.dp)` |
| Padding | h14 v12, `spacedBy(2.dp)` |
| Value | `headlineSmall`, flex 760/112, content color, 1 line |
| Label | `labelMedium`, content @ 0.8, 2 lines |
| Pair layout | `Row(Modifier.height(IntrinsicSize.Min), spacedBy(8.dp))`, each `weight(1f).fillMaxHeight()` |
| Colors | left `primaryContainer`, right `tertiaryContainer` |

```kotlin
@Composable
fun MetricPill(value: String, label: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(container)
        .padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontFamily = rememberFlexFont(760, 112f), color = content, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.8f), maxLines = 2)
    }
}
```

### 4.4 Story stat tile

**Source:** `P/recap/RecapComponents.kt:454` (`RecapStatTile`)

**Use for:** a labeled figure on a full-bleed colored page (year-in-review, weekly recap).

| Part | Value |
|---|---|
| Shape | `RoundedCornerShape(24.dp)` |
| Background | content color @ 0.1 (the page ink, not a scheme role) |
| Padding | h16 v14, `spacedBy(4.dp)` |
| Label | `labelLarge`, flex 600/104, ink @ 0.78, 2 lines |
| Value | `BasicText` flex 800/112, 24sp / 28sp, `StepBased(14.sp, 24.sp, 1.sp)`, 1 line |
| Detail | optional `bodyMedium`, ink @ 0.78, 1 line |

```kotlin
@Composable
fun StoryStatTile(label: String, value: String, ink: Color, modifier: Modifier = Modifier, detail: String? = null) {
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(ink.copy(alpha = 0.1f))
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontFamily = rememberFlexFont(600, 104f),
            color = ink.copy(alpha = 0.78f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        BasicText(value, style = TextStyle(fontFamily = rememberFlexFont(800, 112f), fontSize = 24.sp,
            lineHeight = 28.sp, color = ink), maxLines = 1,
            autoSize = TextAutoSize.StepBased(14.sp, 24.sp, 1.sp))
        detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.78f), maxLines = 1) }
    }
}
```

### 4.5 Highlight row

**Source:** `P/screens/StatsScreen.kt:1035` (`HighlightRow`)

| Part | Value |
|---|---|
| Row | `spacedBy(16.dp)`, center vertically |
| Icon disc | 40dp `CircleShape`, `primary @ 0.12`, icon tinted `primary` |
| Text column | `labelMedium` (onSurfaceVariant) / `titleMedium` Medium / `bodySmall` (onSurfaceVariant) |

```kotlin
@Composable
fun HighlightRow(icon: ImageVector, label: String, value: String, supporting: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            supporting?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
```

### 4.6 Hero metric tile and info tile

**Source:** `P/screens/DeviceCapabilitiesScreen.kt:1014` (`HeroMetricTile`), `:1054` (`InfoTile`)

**Use for:** a diagnostic or settings summary grid (status of sync, storage, account).

| Part | HeroMetricTile | InfoTile |
|---|---|---|
| Shape | `SmoothShape(18.dp)` | `SmoothShape(18.dp)` |
| Color | given container (tonal) | `surfaceContainerLow` |
| Min height | 82dp, `fillMaxHeight` | 86dp, `fillMaxHeight` |
| Padding | h12 v10, `spacedBy(2.dp)` | h12 v10, `spacedBy(2.dp)` |
| Alignment | centered horizontally | start |
| First line | value `titleLarge` Bold | optional icon 16dp (onSurfaceVariant) + label `labelMedium` onSurfaceVariant, row `spacedBy(6.dp)` |
| Second line | label `labelSmall` @ 0.76, centered, 2 lines | value `titleMedium` SemiBold `onSurface`, 2 lines |
| Third line | none | supporting `bodySmall` onSurfaceVariant, 2 lines |

Place them in a `Row(Modifier.height(IntrinsicSize.Min), spacedBy(8.dp))` so neighbors share a height.

---

## 5. Selectors

### 5.1 Range chip row (expanding icon)

**Source:** `P/components/RecentlyPlayedRangeSelector.kt:50`

**Use for:** picking a time range (Today / Week / Month / Year / All). The selected chip fills and grows a leading icon.

**Anatomy**
```
 ( (H) Today )  ( Week to Date )  ( Month to Date ) ...
   ^ filled tertiary, icon slides in    ^ 2dp tertiary outline
```

**Specs**

| Part | Value |
|---|---|
| Row | `LazyRow`, `spacedBy(8.dp)`, contentPadding h16, `Modifier.animateItem(placementSpec = MotionScheme.fastSpatialSpec())` |
| Chip | `Surface(shape = CircleShape, border = BorderStroke(2.dp, tertiary))`, height 44dp, padding h16, `role = Role.Tab` |
| Container | selected `tertiary`, else `Transparent`; `animateColorAsState(defaultEffectsSpec)` |
| Content | selected `onTertiary`, else `tertiary`; `fastEffectsSpec` |
| Icon slot width | 0 to `FilterChipDefaults.IconSize + 8.dp` (18 + 8 = 26dp); `defaultSpatialSpec` |
| Icon alpha | 0 to 1, `fastEffectsSpec` |
| Icon scale | 0.82 to 1, `defaultSpatialSpec` |
| Icon | `Icons.Outlined.History`, 18dp |
| Label | `labelLarge` |
| Labels | "Today", "Week to Date", "Month to Date", "Year to Date", "All Time" |

**Compose recipe**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> RangeChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val motion = MaterialTheme.motionScheme
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
        items(options, key = { it.toString() }) { option ->
            val isSelected = option == selected
            val c = MaterialTheme.colorScheme
            val container by animateColorAsState(if (isSelected) c.tertiary else Color.Transparent, motion.defaultEffectsSpec(), label = "")
            val content by animateColorAsState(if (isSelected) c.onTertiary else c.tertiary, motion.fastEffectsSpec(), label = "")
            val iconSlot by animateDpAsState(if (isSelected) FilterChipDefaults.IconSize + 8.dp else 0.dp, motion.defaultSpatialSpec(), label = "")
            val iconAlpha by animateFloatAsState(if (isSelected) 1f else 0f, motion.fastEffectsSpec(), label = "")
            val iconScale by animateFloatAsState(if (isSelected) 1f else 0.82f, motion.defaultSpatialSpec(), label = "")
            Surface(
                onClick = { onSelect(option) },
                shape = CircleShape,
                color = container,
                contentColor = content,
                border = BorderStroke(2.dp, c.tertiary),
                modifier = Modifier.animateItem(placementSpec = motion.fastSpatialSpec()).height(44.dp)
                    .semantics { role = Role.Tab; this.selected = isSelected },
            ) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(iconSlot).clipToBounds(), contentAlignment = Alignment.CenterStart) {
                        Icon(Icons.Outlined.History, null, modifier = Modifier.size(FilterChipDefaults.IconSize)
                            .graphicsLayer { alpha = iconAlpha; scaleX = iconScale; scaleY = iconScale })
                    }
                    Text(label(option), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
```

**Porting notes:** For a to-do app, use "Today / This week / This month / All". Swap the history icon for `Event` or `CalendarToday`.

### 5.2 Bouncing pill tabs

**Source:** `P/screens/TabAnimation.kt:33` (`TabAnimation`), used by `P/screens/StatsScreen.kt:788` (`RangeTabsHeader`)

**Use for:** a scrollable tab row where every tab is its own pill. The selected pill bounces and its neighbors get nudged.

**Specs**

| Part | Value |
|---|---|
| Row | `PrimaryScrollableTabRow(edgePadding = 12.dp, divider = {}, indicator = {})`, transparent container, height 62dp |
| Tab | `Tab` with padding 5dp, then `graphicsLayer`, `clip(CircleShape)`, background with `RoundedCornerShape(50)` |
| Colors (insights use) | selected `primary` / `onPrimary`; unselected `surfaceContainerLowest` / `onSurfaceVariant` |
| Colors (defaults) | selected `primary` / `onPrimary`; unselected `surface` / `onSurface @ 0.9` |
| Color change | `tween(200)` |
| Label | `labelLarge`, Bold when selected, Medium otherwise |
| Haptic | `TextHandleMove` on click |

**Motion (on selection change, skipped on first composition)**

- Selected tab: `scale 1 -> 1.05 -> 1`, each leg `tween(250, FastOutSlowInEasing)`.
- Direct neighbors (distance 1): `translationX 0 -> ±12px -> 0` (sign = direction away from the selected tab), same tween.
- All other tabs snap to scale 1 and offset 0.

**Compose recipe**
```kotlin
@Composable
fun BouncingPillTab(
    index: Int, selectedIndex: Int, title: String, onClick: () -> Unit,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    onSelectedColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    onUnselectedColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val haptics = LocalHapticFeedback.current
    val isSelected = index == selectedIndex
    val scale = remember { Animatable(1f) }
    val offsetX = remember { Animatable(0f) }
    var primed by remember { mutableStateOf(false) }
    val spec = tween<Float>(250, easing = FastOutSlowInEasing)
    val bg by animateColorAsState(if (isSelected) selectedColor else unselectedColor, tween(200), label = "")
    val fg by animateColorAsState(if (isSelected) onSelectedColor else onUnselectedColor, tween(200), label = "")
    LaunchedEffect(selectedIndex) {
        if (!primed) { primed = true; return@LaunchedEffect }
        if (isSelected) launch { scale.animateTo(1.05f, spec); scale.animateTo(1f, spec) } else scale.snapTo(1f)
        val distance = index - selectedIndex
        if (!isSelected && abs(distance) == 1) launch {
            offsetX.animateTo(12f * sign(distance.toFloat()), spec); offsetX.animateTo(0f, spec)
        } else offsetX.snapTo(0f)
    }
    Tab(
        selected = isSelected,
        onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
        modifier = Modifier.padding(5.dp)
            .graphicsLayer { scaleX = scale.value; translationX = offsetX.value }
            .clip(CircleShape).background(bg, RoundedCornerShape(50)),
        selectedContentColor = fg, unselectedContentColor = fg,
        text = { Text(title, style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BouncingPillTabRow(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    PrimaryScrollableTabRow(selectedTabIndex = selected, edgePadding = 12.dp, containerColor = Color.Transparent,
        divider = {}, indicator = {}, modifier = Modifier.height(62.dp)) {
        titles.forEachIndexed { i, t -> BouncingPillTab(i, selected, t, { onSelect(i) }) }
    }
}
```

### 5.3 Connected segmented tab selector

**Source:** `P/screens/StatsScreen.kt:1966` (`RotationTabSelector`)

**Use for:** switching the dimension of a ranking (Tracks / Artists / Albums / Genres; in a to-do app, Projects / Tags / Priorities).

**Anatomy**
```
╭──────────┐┌───────────────┐┌──────────┐┌─────────╮
│  Tracks  ││   ARTISTS     ││  Albums  ││ Genres  │  52dp tall
╰──────────┘└───────────────┘└──────────┘└─────────╯
             ^ checked: primary, 1.15x weight, wider/heavier font
```

**Specs**

| Part | Value |
|---|---|
| Buttons | M3 Expressive `ToggleButton`, height 52dp, `elevation = null`, contentPadding h10 |
| Shapes | `ButtonGroupDefaults.connectedLeadingButtonShapes()` / `connectedMiddleButtonShapes()` / `connectedTrailingButtonShapes()` |
| Gap | `ButtonGroupDefaults.ConnectedSpaceBetween` |
| Colors | `ToggleButtonDefaults.colors(containerColor = surfaceContainerLow, contentColor = onSurface, checkedContainerColor = primary, checkedContentColor = onPrimary)` |
| Label | `labelLarge`; selected flex 720/122 ROND 92; unselected flex 560/104 ROND 100; 1 line, no wrap |
| Semantics | `role = Role.Tab` |
| Haptic | `SegmentTick` on change |

**Width logic (custom `Layout`).** Measure each label's natural width with `maxIntrinsicWidth`. `total = max(sum(natural) + gaps, viewportWidth)`. The equal split uses weights of 1 with 1.15 for the selected tab. If every equal share is at least its natural width, use the equal split. Otherwise use `natural + spare / count`. The row scrolls horizontally, and `BringIntoViewRequester` brings the selected tab into view.

**Compose recipe**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectedTabSelector(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    val requesters = remember(tabs.size) { List(tabs.size) { BringIntoViewRequester() } }
    LaunchedEffect(selected) { requesters.getOrNull(selected)?.bringIntoView() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val viewport = maxWidth
        val density = LocalDensity.current
        val gapPx = with(density) { ButtonGroupDefaults.ConnectedSpaceBetween.roundToPx() }
        val heightPx = with(density) { 52.dp.roundToPx() }
        Layout(
            modifier = Modifier.horizontalScroll(scroll).widthIn(min = viewport),
            content = {
                tabs.forEachIndexed { i, label ->
                    val on = i == selected
                    ToggleButton(
                        checked = on,
                        onCheckedChange = { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(i) },
                        modifier = Modifier.bringIntoViewRequester(requesters[i]).height(52.dp).semantics { role = Role.Tab },
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        elevation = null,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
                            fontFamily = rememberFlexFont(if (on) 720 else 560, if (on) 122f else 104f, if (on) 92f else 100f))
                    }
                }
            },
        ) { measurables, constraints ->
            val n = measurables.size
            if (n == 0) return@Layout layout(constraints.minWidth, 0) {}
            val gaps = gapPx * (n - 1)
            val natural = measurables.map { it.maxIntrinsicWidth(heightPx) }
            val naturalTotal = natural.sum() + gaps
            val total = maxOf(naturalTotal, constraints.minWidth)
            val weights = List(n) { if (it == selected) 1.15f else 1f }
            val equal = weights.map { ((total - gaps) * it / weights.sum()).toInt() }
            val widths = if (equal.indices.all { equal[it] >= natural[it] }) equal
                else natural.map { it + (total - naturalTotal) / n }
            val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(widths[i], heightPx)) }
            layout(total, heightPx) {
                var x = 0
                placeables.forEach { it.placeRelative(x, 0); x += it.width + gapPx }
            }
        }
    }
}
```

**Porting notes:** The colors factory is `ToggleButtonDefaults.colors(...)` in material3 1.5.0-beta; older alphas may name it differently. Content under the selector swaps with `AnimatedContent`: enter = `fadeIn(tween(220, delayMillis = 60)) + scaleIn(initialScale = 0.96f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))`, exit = `fadeOut(tween(90))`.

### 5.4 Metric toggle chips and metric badge

**Source:** `P/screens/StatsScreen.kt:1200` (`ListeningTimelineSection`), `:1347` (`TimelineMetricBadge`)

**Use for:** picking which metric a chart shows (time, count, average).

| Part | Value |
|---|---|
| Layout | `FlowRow(horizontalArrangement = spacedBy(8.dp))` |
| Chip | `ToggleButton` per metric; checked `primary` / `onPrimary`, unchecked `surfaceContainer` / `onSurface` |
| Badge (in chart card header) | pill, padding h12 v6, `labelMedium` SemiBold; container by metric: time `primary`, count `secondary`, average `tertiaryContainer`, each with its `on*` color |

```kotlin
@Composable
fun MetricBadge(text: String, container: Color, content: Color) = Text(
    text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = content,
    modifier = Modifier.clip(CircleShape).background(container).padding(horizontal = 12.dp, vertical = 6.dp),
)
```

### 5.5 Search filter chip

**Source:** `P/screens/SearchScreen.kt:1845` (`SearchFilterChip`)

**Use for:** filtering a result list (All, Songs, Albums...; in a to-do app: All, Tasks, Notes, Projects).

| Part | Off | On |
|---|---|---|
| Control | `ToggleButton` | same |
| Colors | `secondaryContainer` / `onSecondaryContainer` | `primary` / `onPrimary` |
| Leading | none | `check_circle` icon 18dp + `Spacer(8.dp)` |
| Row | `Row(horizontalScroll, padding(vertical = 8.dp, horizontal = 8.dp), spacedBy(8.dp))` | |

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilterToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    ToggleButton(
        checked = selected, onCheckedChange = { onClick() },
        colors = ToggleButtonDefaults.colors(
            containerColor = c.secondaryContainer, contentColor = c.onSecondaryContainer,
            checkedContainerColor = c.primary, checkedContentColor = c.onPrimary),
    ) {
        if (selected) { Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(label)
    }
}
```

---

## 6. Charts

All charts follow the same visual rules:

- **Rounded everything.** Tracks and fills are `CircleShape` (or `CornerRadius(height / 2)` in Canvas).
- **Track** = `onSurface @ 0.10` (scheme charts) or ink @ 0.06 to 0.14 (story charts).
- **Peak highlight.** The largest value (within 1% of the max) uses the full highlight color; other bars use the same color @ 0.72 (scheme) or ink @ 0.4 to 0.55 (story).
- **Range color.** DAY / WEEK use `primary`, MONTH / YEAR use `secondary`, ALL uses `tertiary`.
- **No axes or grid lines.** Value labels sit above bars, category labels below.

### 6.1 Vertical bar chart (scrolling)

**Source:** `P/screens/StatsScreen.kt:1407` (`VerticalTimelineBarChart`), `:1691` (`timelineChartSpecFor`), `:1152` (axis style), `:1178` (value style)

**Use for:** a time series (hours of a day, days of a week, months).

**Anatomy**
```
  12m   34m   1h2   8m    0m        <- value text (10sp, 1 line)
 ┌──┐  ┌──┐  ┌──┐  ┌──┐  ┌──┐
 │  │  │  │  │██│  │  │  │  │       <- track onSurface@0.10, pill
 │  │  │██│  │██│  │  │  │  │
 │██│  │██│  │██│  │██│  │  │       <- fill highlight@0.72, peak = highlight
 └──┘  └──┘  └──┘  └──┘  └──┘
  Mon   Tue   Wed   Thu   Fri       <- axis label (10-11sp)
```

**Specs**

| Part | Value |
|---|---|
| Container | `LazyRow`, height = spec.chartHeight, `spacedBy(10.dp)`, `verticalAlignment = Bottom`, contentPadding h = spec.padding, `userScrollEnabled` only when scrolling is needed |
| Column | width = itemWidth, `spacedBy(8.dp)`, centered |
| Value text | metric style: variable font wght 650, wdth 95, GRAD 30, 10sp / 12sp line, `onSurfaceVariant`, 1 line |
| Track | `fillMaxWidth().weight(1f)`, `CircleShape`, `onSurface @ 0.10`, content aligned `BottomCenter` |
| Fill | `fillMaxHeight(progress)`, `CircleShape`, highlight (peak) or highlight @ 0.72 |
| Axis label | gflex wght 520, 10sp (DAY / WEEK / YEAR) or 11sp (MONTH / ALL), line height 11sp (12sp for YEAR), `onSurfaceVariant`, centered, maxLines = spec.labelLines |

**Spec table**

| Range | item width min-max | max visible | chart height | label lines | edge padding |
|---|---|---|---|---|---|
| DAY | 52-72dp | 5 | 224dp | 1 | 20dp |
| WEEK | 50-68dp | 6 | 224dp | 1 | 20dp |
| MONTH | 62-82dp | 4 | 232dp | 2 | 16dp |
| YEAR | 56-68dp | 5 | 236dp | 2 | 16dp |
| ALL, 4 or fewer entries | 62-78dp | 4 | 228dp | 1 | 16dp |
| ALL, more entries | 56-66dp | 6 | 228dp | 1 | 16dp |

**Width logic.** `inner = maxWidth - 2 * padding`. `minChart = minItem * n + 10dp * (n - 1)`. Scrolling is needed if `minChart > inner` or `n > maxVisible`. Then `itemWidth = minItem`; otherwise `itemWidth = ((inner - gaps) / n).coerceIn(minItem, maxItem)`.

**States & motion:** the source does not animate the bars (the parent card crossfades between ranges). To add growth, multiply progress by `animatedFraction(1f)`.

**Compose recipe**
```kotlin
data class BarSpec(val minItem: Dp, val maxItem: Dp, val maxVisible: Int, val height: Dp, val labelLines: Int, val padding: Dp)

data class BarEntry(val label: String, val value: Double, val valueText: String)

@OptIn(ExperimentalTextApi::class)
@Composable
fun VerticalBarChart(entries: List<BarEntry>, spec: BarSpec, highlight: Color, modifier: Modifier = Modifier) {
    if (entries.isEmpty()) return
    val max = entries.maxOf { it.value }.coerceAtLeast(0.0)
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val valueStyle = TextStyle(fontFamily = rememberFlexFont(650, 95f), fontSize = 10.sp, lineHeight = 12.sp)
    val axisStyle = TextStyle(fontFamily = rememberFlexFont(520, 100f), fontSize = 10.sp, lineHeight = 11.sp)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = 10.dp
        val n = entries.size
        val inner = (maxWidth - spec.padding * 2).coerceAtLeast(0.dp)
        val gaps = gap * (n - 1).coerceAtLeast(0)
        val scrolls = spec.minItem * n + gaps > inner || n > spec.maxVisible
        val itemWidth = if (scrolls) spec.minItem else ((inner - gaps) / n).coerceIn(spec.minItem, spec.maxItem)
        LazyRow(
            modifier = Modifier.fillMaxWidth().height(spec.height),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.Bottom,
            userScrollEnabled = scrolls,
            contentPadding = PaddingValues(horizontal = spec.padding),
        ) {
            itemsIndexed(entries, key = { i, e -> "${e.label}-$i" }) { _, e ->
                val progress = if (max > 0) (e.value / max).toFloat().coerceIn(0f, 1f) else 0f
                val isPeak = max > 0 && (max - e.value) <= max * 0.01
                Column(Modifier.width(itemWidth), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(e.valueText, style = valueStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.fillMaxWidth().weight(1f).clip(CircleShape).background(track),
                        contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(progress).clip(CircleShape)
                            .background(if (isPeak) highlight else highlight.copy(alpha = 0.72f)))
                    }
                    Text(e.label, style = axisStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = spec.labelLines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
```

**Chart card wrapper** (`ListeningTimelineSection`):

| Part | Value |
|---|---|
| Card | `RoundedCornerShape(28.dp)`; color by range: DAY / WEEK `primaryContainer @ 0.45`, MONTH / YEAR `secondaryContainer @ 0.42`, ALL `tertiaryContainer @ 0.40` |
| Card padding | vertical 20dp (the chart adds its own horizontal padding) |
| Header | padding h20, bottom 6; title `titleSmall` SemiBold + grouping text `bodySmall` on the left, metric badge (§5.4) on the right |

**Porting notes:** In a to-do app, use tasks completed per day (WEEK spec) or focus minutes per hour (DAY spec). In the source all ranges use this vertical layout. The horizontal chart (§6.2) exists but no range selects it.

### 6.2 Horizontal bar chart

**Source:** `P/screens/StatsScreen.kt:1507` (`HorizontalTimelineBarChart`)

**Use for:** ranked or long-label categories (projects, tags).

| Part | Value |
|---|---|
| Rows | Column `spacedBy(10.dp)`; each row has edge spacers = spec padding |
| Inner row | `spacedBy(12.dp)` |
| Label | `widthIn(72.dp, 96.dp)`, axis style, `onSurface`, 2 lines |
| Track | `weight(1f)`, height 26dp, `CircleShape`, `onSurface @ 0.10`, `CenterStart` |
| Fill | `fillMaxWidth(progress)`, `CircleShape`, highlight or highlight @ 0.72 |
| Value | `widthIn(min = 58.dp)`, value style, `onSurfaceVariant`, end-aligned |

```kotlin
@Composable
fun HorizontalBarChart(entries: List<BarEntry>, highlight: Color, edge: Dp = 16.dp) {
    val max = entries.maxOfOrNull { it.value } ?: 0.0
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.forEach { e ->
            val p = if (max > 0) (e.value / max).toFloat() else 0f
            val peak = max > 0 && (max - e.value) <= max * 0.01
            Row(Modifier.fillMaxWidth().padding(horizontal = edge),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(e.label, Modifier.widthIn(72.dp, 96.dp), style = MaterialTheme.typography.labelSmall, maxLines = 2)
                Box(Modifier.weight(1f).height(26.dp).clip(CircleShape).background(track), contentAlignment = Alignment.CenterStart) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(p).clip(CircleShape)
                        .background(if (peak) highlight else highlight.copy(alpha = 0.72f)))
                }
                Text(e.valueText, Modifier.widthIn(min = 58.dp), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1)
            }
        }
    }
}
```

### 6.3 Mini timeline (card-sized bars)

**Source:** `P/components/StatsOverviewCard.kt:288` (`MiniListeningTimeline`)

**Use for:** a 7-bar sparkline inside a summary card.

| Variant | Value |
|---|---|
| Vertical (week) | Row height 96dp, `spacedBy(12.dp)`, `Alignment.Bottom`; last 7 entries (5 empty placeholders when there is no data); bar = `max(70dp * fraction, 10dp)` tall, fills the column width, `CircleShape`, `primary`; fraction defaults to 0.1; spacer 8; label `labelSmall` |
| Horizontal (month) | Column height 108dp, `spacedBy(8.dp)`; rows `weight(1f)`, `spacedBy(12.dp)`; label `widthIn(56.dp, 88.dp)`; track 12dp tall `surfaceVariant @ 0.45` circle; fill `primary` with minimum fraction 0.06 |

```kotlin
@Composable
fun MiniBarTimeline(values: List<Float?>, labels: List<String>, color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier) {
    val max = values.filterNotNull().maxOrNull()?.takeIf { it > 0f } ?: 1f
    Row(modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { i, v ->
            val fraction = v?.div(max) ?: 0.1f
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(maxOf(70.dp * fraction, 10.dp)).clip(CircleShape).background(color))
                Spacer(Modifier.height(8.dp))
                Text(labels.getOrElse(i) { "" }, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}
```

In the empty state, draw it at `Modifier.alpha(0.5f)` with fake fractions as a faded preview.

### 6.4 Canvas month bars

**Source:** `P/recap/RecapSlides.kt:425` (`MonthBars`)

**Use for:** 12 bars drawn in one Canvas that grow in a stagger during a reveal.

**Path math**
```
slot      = width / count
barWidth  = slot * 0.62
left_i    = slot * position_i + (slot - barWidth) / 2        (position mirrors in RTL)
radius    = barWidth / 2
track     = roundRect(left, 0, barWidth, height), ink @ 0.08
grow_i    = revealFraction(progress, order = 3 + i * 0.35)   (see §6.10)
height_i  = max(height * value / max * grow, value > 0 ? barWidth * grow : 0)
fill      = roundRect(left, height - h, barWidth, h), peak ? ink : ink @ 0.4
```

```kotlin
@Composable
fun CanvasMonthBars(values: List<Long>, peakIndex: Int, ink: Color, reveal: () -> Float, modifier: Modifier = Modifier) {
    val max = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Canvas(modifier) {
        val n = values.size; if (n == 0) return@Canvas
        val slot = size.width / n
        val barW = slot * 0.62f
        val radius = CornerRadius(barW / 2f)
        val rtl = layoutDirection == LayoutDirection.Rtl
        val p = reveal()
        values.forEachIndexed { i, v ->
            val pos = if (rtl) n - 1 - i else i
            val left = slot * pos + (slot - barW) / 2f
            drawRoundRect(ink.copy(alpha = 0.08f), Offset(left, 0f), Size(barW, size.height), radius)
            val grow = revealFraction(p, 3f + i * 0.35f)
            val h = (size.height * v / max * grow).coerceAtLeast(if (v > 0) barW * grow else 0f)
            if (h > 0f) drawRoundRect(if (i == peakIndex) ink else ink.copy(alpha = 0.4f),
                Offset(left, size.height - h), Size(barW, h), radius)
        }
    }
}
```

Read `reveal()` only inside the draw lambda, so the reveal animation redraws without recomposing.

### 6.5 Radial clock chart (ring)

**Source:** `P/recap/RecapSlides.kt:580` (`ListeningClock`)

**Use for:** a 24-hour (or 7-day) distribution drawn as rays around a ring. This is the app's only circular chart; it has no donut or pie chart.

**Anatomy**
```
        |
    \   |   /        rays start at the inner ring (36% radius)
  --  (   )  --      and extend toward the outer edge by value
    /   |   \        hour 0 at 12 o'clock, clockwise
        |
```

**Path math**
```
outer   = min(width, height) / 2
inner   = outer * 0.36
stroke  = (2π * inner / count) * 0.62           ray thickness, round caps
angle_h = h / count * 2π - π/2                   (12 o'clock start)
dir     = (cos angle, sin angle)
start   = center + dir * (inner + stroke/2)
trackEnd= center + dir * (outer - stroke/2)      track: ink @ 0.06
grow    = revealFraction(progress, 2 + h * 0.12)
length  = (outer - inner - stroke) * value/max * grow
fill    = line(start, start + dir * length), value == max ? ink : ink @ 0.55
```

```kotlin
@Composable
fun RadialClockChart(values: List<Long>, ink: Color, reveal: () -> Float, modifier: Modifier = Modifier) {
    val max = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Canvas(modifier.aspectRatio(1f)) {
        val outer = size.minDimension / 2f
        val inner = outer * 0.36f
        val stroke = (2f * PI.toFloat() * inner / values.size) * 0.62f
        val p = reveal()
        values.forEachIndexed { h, v ->
            val a = h / values.size.toFloat() * 2f * PI.toFloat() - PI.toFloat() / 2f
            val dir = Offset(cos(a), sin(a))
            val start = center + dir * (inner + stroke / 2f)
            drawLine(ink.copy(alpha = 0.06f), start, center + dir * (outer - stroke / 2f), stroke, StrokeCap.Round)
            val grow = revealFraction(p, 2f + h * 0.12f)
            val len = (outer - inner - stroke) * (v.toFloat() / max) * grow
            if (v > 0 && grow > 0f) drawLine(if (v == max) ink else ink.copy(alpha = 0.55f),
                start, start + dir * len, stroke, StrokeCap.Round)
        }
    }
}
```

**Porting notes:** For a to-do app, use it as "when do you complete tasks" with 24 hourly buckets. Use 7 buckets for weekdays; the same math gives thicker rays.

### 6.6 Capsule share bar (stacked proportion)

**Source:** `P/screens/StatsScreen.kt:2478` (`VarietyCapsuleBar`), `:2376` (`ListeningVarietyCard`)

**Use for:** showing how a total splits into 2 to 4 parts (the top item vs the next two vs the rest; done vs overdue vs open).

**Anatomy**
```
╭──────────────────┐ ┌───────┐ ┌──────────╮   22dp tall, 4dp gaps
│ primary          │ │tertiary│ │secondary │   outer corners 11, inner 4
╰──────────────────┘ └───────┘ └──────────╯
 o Top 1 ............................ 4h 2m
 o Top 2-3 .......................... 1h 10m
 o Others ........................... 3h 30m
 [ 54% top 3 share ] [ 2.4 avg plays ]
```

**Specs**

| Part | Value |
|---|---|
| Bar | `Row(height 22dp, spacedBy(4.dp))` |
| Segment shape | first: start corners 11dp; last: end corners 11dp; elsewhere 4dp |
| Colors | `primary`, `tertiary`, `secondary` (in that order) |
| Weight | `even + (max(share, 0.03) - even) * reveal`, at least 0.01; `even = 1 / count`; reveal = `animatedFraction(1f)` |
| Legend row | `spacedBy(10.dp)`: 10dp color dot, label `bodyMedium` weight 1, value `labelLarge` flex 620/104 `onSurfaceVariant`; rows `spacedBy(10.dp)` |
| Card | `SmoothShape(28.dp)`, `surfaceContainerLow`, padding 18, `spacedBy(16.dp)` |
| Footer | two metric pills (§4.3), `primaryContainer` and `tertiaryContainer` |

**Motion:** the segments open from equal thirds into their real proportions with a low-bouncy spring (`animatedFraction`). The 0.03 floor keeps a tiny slice visible.

```kotlin
@Composable
fun CapsuleShareBar(shares: List<Float>, colors: List<Color>, modifier: Modifier = Modifier) {
    val reveal by animatedFraction(1f)
    val even = 1f / shares.size
    Row(modifier.fillMaxWidth().height(22.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shares.forEachIndexed { i, share ->
            val first = i == 0; val last = i == shares.lastIndex
            val o = 11.dp; val n = 4.dp
            val w = (even + (share.coerceAtLeast(0.03f) - even) * reveal.coerceIn(0f, 1f)).coerceAtLeast(0.01f)
            Box(Modifier.weight(w).fillMaxHeight()
                .clip(RoundedCornerShape(topStart = if (first) o else n, bottomStart = if (first) o else n,
                    topEnd = if (last) o else n, bottomEnd = if (last) o else n))
                .background(colors[i]))
        }
    }
}
```

### 6.7 Rank row with meter

**Source:** `P/screens/StatsScreen.kt:2183` (`RotationRankRow`)

**Use for:** positions 2 to 5 of a leaderboard, each with a thin meter relative to the leader.

**Anatomy**
```
╭──────────────────────────────────────────────╮
│ 2  [art]  Title                     3h 12m   │
│           Subtitle                  42 plays │
│           ▬▬▬▬▬▬▬▬▬▬▬▬▬────────              │ 5dp meter
╰──────────────────────────────────────────────╯
```

**Specs**

| Part | Value |
|---|---|
| Row | `fillMaxWidth`, segmented shape (`insightsSegmentShape`), `surfaceContainer`, padding h14 v12, `spacedBy(12.dp)` |
| Press | `animatedPressScale(pressedScale = 0.97f)` via `graphicsLayer`, ripple, haptic `ContextClick` |
| Rank | width 20dp, `titleMedium` flex 740/108, `primary`, centered |
| Art | 48dp, `RoundedCornerShape(12.dp)` (circle for people; monogram fallback §9.11) |
| Title | `titleSmall` flex 640/104, `onSurface`, 1 line |
| Subtitle | `bodySmall`, `onSurfaceVariant`, 1 line |
| Meter | top padding 6, height 5dp, `drawBehind`: track `primary @ 0.14` full round rect; fill `primary`, width = `max(width * fraction, height)` |
| Meter animation | `animatedFraction(fractionOfLeader)` |
| Trailing column | end-aligned: value `labelLarge` flex 700/106 `onSurface`; count `labelSmall` `onSurfaceVariant` |
| List | Column `spacedBy(4.dp)` or similar; at most 5 entries including the leader |

```kotlin
@Composable
fun RankRow(rank: Int, image: Any?, title: String, subtitle: String?, value: String, count: String,
    fractionOfLeader: Float, shape: Shape, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val press = animatedPressScale(source, 0.97f)
    val meter = animatedFraction(fractionOfLeader)
    val meterColor = MaterialTheme.colorScheme.primary
    val meterTrack = meterColor.copy(alpha = 0.14f)
    Row(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = press.value; scaleY = press.value }
            .clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(interactionSource = source, indication = ripple()) {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick); onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$rank", Modifier.width(20.dp), style = MaterialTheme.typography.titleMedium,
            fontFamily = rememberFlexFont(740, 108f), color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
        AsyncImage(image, null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontFamily = rememberFlexFont(640, 104f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(5.dp).drawBehind {
                val r = CornerRadius(size.height / 2f)
                drawRoundRect(meterTrack, cornerRadius = r)
                val w = size.width * meter.value.coerceIn(0f, 1f)
                if (w > 0f) drawRoundRect(meterColor, size = Size(w.coerceAtLeast(size.height), size.height), cornerRadius = r)
            })
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(value, style = MaterialTheme.typography.labelLarge, fontFamily = rememberFlexFont(700, 106f), maxLines = 1)
            Text(count, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
```

### 6.8 Spotlight (leader) card

**Source:** `P/screens/StatsScreen.kt:2062` (`RotationSpotlightCard`), `:2168` (`SpotlightStatChip`)

**Use for:** position 1 of a leaderboard, shown larger above the rank rows.

**Anatomy**
```
╭──────────────────────────────────────────╮ secondaryContainer, SmoothShape 28
│ ╭──╮                                     │
│ │1 │╭────────╮  TOP PICK                 │
│ ╰──╯│  art   │  Title in titleLarge      │
│     │  98dp  │  Supporting               │
│     ╰────────╯  (3h 12m) (42 plays)      │
╰──────────────────────────────────────────╯
```

| Part | Value |
|---|---|
| Card | `secondaryContainer`, `AbsoluteSmoothCornerShape(28.dp, 60)`, padding 14, Row `spacedBy(16.dp)`, press scale + `ContextClick` haptic, ripple in `onSecondaryContainer` |
| Art box | 106dp; art 98dp aligned `BottomEnd`, corner 22 (circle for people) |
| Rank badge | 40dp at `TopStart`: clip badge shape, background = card color, padding 3dp (a "cut-out" ring), clip again, background `tertiary`; number `titleMedium` flex 800/110 `onTertiary` |
| Kicker | `labelMedium` flex 650/110, content @ 0.76 |
| Title | `titleLarge` flex 720/110, 2 lines |
| Supporting | `bodyMedium` content @ 0.8, 1 line |
| Chips | spacer 6, `FlowRow(spacedBy(6.dp))` of stat chips: `CircleShape`, content @ 0.10, padding h10 v4, `labelMedium` flex 650/104 |

The badge's ring is the card's own color, so the badge looks punched out of the artwork corner.

```kotlin
@Composable
fun RankBadge(number: Int, cardColor: Color, shape: Shape = CircleShape) {
    Box(Modifier.size(40.dp).clip(shape).background(cardColor).padding(3.dp).clip(shape)
        .background(MaterialTheme.colorScheme.tertiary), contentAlignment = Alignment.Center) {
        Text("$number", style = MaterialTheme.typography.titleMedium, fontFamily = rememberFlexFont(800, 110f),
            color = MaterialTheme.colorScheme.onTertiary)
    }
}

@Composable
fun StatChip(text: String, content: Color) = Text(
    text, maxLines = 1, color = content,
    style = MaterialTheme.typography.labelMedium, fontFamily = rememberFlexFont(650, 104f),
    modifier = Modifier.clip(CircleShape).background(content.copy(alpha = 0.10f)).padding(horizontal = 10.dp, vertical = 4.dp),
)
```

### 6.9 Segmented score meter

**Source:** `P/recap/RecapQuiz.kt:370` (`VarietyMeter`)

**Use for:** a 0 to 100 score shown as 10 pills.

| Part | Value |
|---|---|
| Row | `spacedBy(6.dp)`, 10 pills `weight(1f)` x 18dp, `CircleShape` |
| Track | ink @ 0.14 |
| Filled | `filled = (score + 5) / 10` (rounded to the nearest tenth); fill = accent |
| Reveal | each filled pill: `alpha = scaleY = revealFraction(progress, 4 + i * 0.35)` |

```kotlin
@Composable
fun SegmentedScoreMeter(score: Int, track: Color, fill: Color, reveal: () -> Float) {
    val filled = (score + 5) / 10
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(10) { i ->
            Box(Modifier.weight(1f).height(18.dp).clip(CircleShape).background(track)) {
                if (i < filled) Box(Modifier.fillMaxSize().graphicsLayer {
                    val g = revealFraction(reveal(), 4f + i * 0.35f); alpha = g; scaleY = g
                }.clip(CircleShape).background(fill))
            }
        }
    }
}
```

### 6.10 Count-up number

**Source:** `P/recap/RecapComponents.kt:374` (`RecapCountUpText`), `:417` (`largestFittingFontSize`), `:204` (`revealFraction`)

**Use for:** a hero number that counts from 0 to its value while a page reveals.

| Part | Value |
|---|---|
| Font | flex 940/122, letterSpacing -1.5sp, lineHeight = fontSize |
| Size | chosen once for the final value: from 96sp down to 40sp in 2sp steps until it fits on one line |
| Text | `NumberFormat.getIntegerInstance(locale).format(round(target * progress))`, via `derivedStateOf` so only this text recomposes |
| Progress | `revealSpan(reveal, start = 0.08, length = 0.9)` |

**Reveal math (shared by every story element)**
```
EmphasizedDecelerate = CubicBezierEasing(0.05, 0.7, 0.1, 1.0)
REVEAL_STAGGER = 0.08, REVEAL_WINDOW = 0.42, page reveal = 1500ms linear
revealFraction(p, order) = ease(clamp((p - order * 0.08) / 0.42, 0, 1))
revealSpan(p, start, len) = ease(clamp((p - start) / len, 0, 1))
Modifier.reveal(order, distance = 32dp): alpha = f, translationY = (1 - f) * distance
```

```kotlin
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
fun revealFraction(progress: Float, order: Float): Float =
    EmphasizedDecelerate.transform(((progress - order * 0.08f) / 0.42f).coerceIn(0f, 1f))
fun revealSpan(progress: Float, start: Float, length: Float): Float =
    EmphasizedDecelerate.transform(((progress - start) / length).coerceIn(0f, 1f))
fun Modifier.reveal(progress: () -> Float, order: Int, distance: Dp = 32.dp) = graphicsLayer {
    val f = revealFraction(progress(), order.toFloat()); alpha = f; translationY = (1f - f) * distance.toPx()
}

@Composable
fun CountUpText(target: Long, progress: () -> Float, color: Color, modifier: Modifier = Modifier,
    maxSize: TextUnit = 96.sp, minSize: TextUnit = 40.sp) {
    val locale = LocalConfiguration.current.locales[0]
    val fmt = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val base = TextStyle(fontFamily = rememberFlexFont(940, 122f), fontSize = maxSize, lineHeight = maxSize,
        letterSpacing = (-1.5).sp, color = color)
    val measurer = rememberTextMeasurer(cacheSize = 0)
    BoxWithConstraints(modifier, propagateMinConstraints = true) {
        val style = remember(target, constraints.maxWidth) {
            var s = maxSize.value
            while (s > minSize.value) {
                val w = measurer.measure(fmt.format(target), base.copy(fontSize = s.sp, lineHeight = s.sp),
                    softWrap = false, maxLines = 1).size.width
                if (w <= constraints.maxWidth) break
                s -= 2f
            }
            base.copy(fontSize = s.coerceAtLeast(minSize.value).sp, lineHeight = s.coerceAtLeast(minSize.value).sp)
        }
        val text by remember(target) { derivedStateOf { fmt.format((target * progress().coerceIn(0f, 1f)).roundToLong()) } }
        BasicText(text, style = style, maxLines = 1, softWrap = false)
    }
}
```

---

## 7. Progress

### 7.1 Story progress bar

**Source:** `P/recap/RecapComponents.kt:665` (`RecapProgressBar`), placed by `P/recap/RecapScreen.kt:450` (`RecapChrome`)

**Use for:** segmented progress at the top of a story or onboarding flow.

**Anatomy**
```
████████ ████████ █████─── ──────── ────────     4dp tall, 4dp gaps
 done     done     current  later    later
```

**Path math**
```
gap = 4dp
segW = (width - gap * (count - 1)) / count
radius = height / 2
left_i = slot_i * (segW + gap)          slot_i = RTL ? count-1-i : i
track: roundRect(left, 0, segW, h), tint @ 0.3
fill_i = i < page ? 1 : i == page ? progress : 0
fill: roundRect(RTL ? left + segW - w : left, 0, w = segW * fill_i, h), tint
```

| Part | Value |
|---|---|
| Height | 4dp, `fillMaxWidth`, end padding 8 |
| Tint | page content color, `animateColorAsState` as pages change |
| Container | Column with padding start 16, end 8, top 8 below the safe-drawing top inset |
| Controls row | top padding 6, `Arrangement.End`: `IconButton`s Share, Pause/Play (only when auto-advance is on), Close, all tinted with the same color |
| Semantics | content description "Slide X of N" |

```kotlin
@Composable
fun StoryProgressBar(count: Int, currentPage: () -> Int, progress: () -> Float, color: () -> Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        if (count <= 0) return@Canvas
        val gap = 4.dp.toPx()
        val segW = (size.width - gap * (count - 1)) / count
        val r = CornerRadius(size.height / 2f)
        val tint = color(); val page = currentPage(); val cur = progress().coerceIn(0f, 1f)
        val rtl = layoutDirection == LayoutDirection.Rtl
        for (i in 0 until count) {
            val slot = if (rtl) count - 1 - i else i
            val left = slot * (segW + gap)
            drawRoundRect(tint.copy(alpha = 0.3f), Offset(left, 0f), Size(segW, size.height), r)
            val fill = when { i < page -> 1f; i == page -> cur; else -> 0f }
            if (fill > 0f) {
                val w = segW * fill
                drawRoundRect(tint, Offset(if (rtl) left + segW - w else left, 0f), Size(w, size.height), r)
            }
        }
    }
}
```

### 7.2 Sync progress card

**Source:** `P/components/SyncProgressBar.kt` (`SyncProgressBar`, `CompactSyncProgressIndicator`)

**Use for:** long-running background work (sync, import, backup).

**Anatomy**
```
╭───────────────────────────────────────╮ surfaceContainerLow, shapes.medium (16)
│ Processing files               64%    │ titleMedium SemiBold / Bold primary
│ ∿∿∿∿∿∿∿∿∿∿∿∿∿∿∿∿∿──────────────       │ LinearWavyProgressIndicator
│ 640 of 1000 files               (o)   │ bodyMedium / 16dp LoadingIndicator
│                               Cancel  │ labelLarge error (optional)
╰───────────────────────────────────────╯
```

| Part | Value |
|---|---|
| Surface | `surfaceContainerLow`, `MaterialTheme.shapes.medium`, padding 16 |
| Header | `SpaceBetween`; phase text `titleMedium` RoundedSans SemiBold `onSurface`; percent `titleMedium` Bold `primary` |
| Bar | spacer 12, `LinearWavyProgressIndicator(progress, color = primary, trackColor = primaryContainer)`, spacer 12 |
| Footer | `bodyMedium onSurfaceVariant` count text; trailing `LoadingIndicator` 16dp `primary` while running, or "Complete" `bodyMedium` Medium `tertiary` when done |
| Cancel | spacer 8, end-aligned "Cancel" `labelLarge` `error`, padding 4 |
| Progress animation | `animateFloatAsState(tween(300))` |
| Phase text | completed: "Complete"; running and total 0: "Scanning"; running with progress: "Processing"; running otherwise: "In progress"; idle: "Pending" |
| Compact variant | Row: wavy bar `weight(1f)`, spacer 8, percent `labelMedium onSurfaceVariant` |

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WorkProgressCard(phase: String, progress: Float, countText: String, running: Boolean, done: Boolean, onCancel: (() -> Unit)? = null) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(300), label = "p")
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(phase, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${(p * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            LinearWavyProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.primaryContainer)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(countText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when {
                    running -> LoadingIndicator(Modifier.size(16.dp), color = MaterialTheme.colorScheme.primary)
                    done -> Text("Complete", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.tertiary)
                }
            }
            if (onCancel != null && running) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.clickable(onClick = onCancel).padding(4.dp))
                }
            }
        }
    }
}
```

**Porting notes:** In the source, the "Cancel" text has no click handler (`onCancel` is unused). The recipe wires it up.

### 7.3 Labeled progress readout

**Source:** `P/screens/DeviceCapabilitiesScreen.kt:1196` (`ProgressReadout`)

| Part | Value |
|---|---|
| Header | `SpaceBetween`: label `labelLarge onSurface`, value `labelLarge` SemiBold |
| Bar | spacer 6; `LinearProgressIndicator`, height 8dp, `clip(CircleShape)`, color `primary` (or a given color), track `surfaceContainerHighest` |
| Visible minimum | small non-zero values are bumped so a sliver shows (`visibleProgress()`) |

---

## 8. Category tile

**Source:** `P/screens/search/components/GenreCategoriesGrid.kt:79` (grid), `:198` (`GenreCard`); `GenreTypography.kt:49`; `GenreTitleAutoSize.kt:38`; `GenreiconProvider.kt`; `U/ui/theme/GenreColors.kt:16`

**Use for:** a browse grid of categories, each with its own color, typeface variation and corner illustration. In a to-do app: projects, lists or areas.

**Anatomy**
```
╭────────────────────────╮  RoundedCornerShape(20), aspect 1.2 (grid) / 100dp tall (list)
│ Electronic             │  title: per-category variable font, auto-sized, ≤2 lines
│ 128 songs              │  labelLarge @0.8 (optional)
│                  ╭─────┤
│                  │ icon│  90dp illustration, BottomEnd, offset (16,16), alpha 0.55,
╰──────────────────┴─────╯  tinted onContainer (bleeds off the corner)
```

**Grid specs**

| Part | Value |
|---|---|
| Columns | grid view: 2 (compact width), 3 (medium), 4 (expanded); list view: 1 (compact), 2 (medium+) |
| Grid | `LazyVerticalGrid`, padding h18, clip top corners `AbsoluteSmoothCornerShape(24.dp, 70)` (top only), spacing 12 both ways, contentPadding top 8 and bottom 28 + navigation bar + mini player |
| Header item (full span) | padding start 6, vertical 6; "Browse by ..." `titleLarge`; view toggle `FilledIconButton` `secondaryContainer`, its corner animates 12dp (list) to 50% (grid); icon `ViewList` / `GridView` |

**Tile specs**

| Part | Value |
|---|---|
| Shape | `RoundedCornerShape(20.dp)`, `Card` elevation 0 |
| Container / content | from the category palette (below) |
| Title padding | start 14, top 14, end 14 (grid) or 96 (list, leaves room for the art) |
| Title | style from `GenreTypography`, color = onContainer, `autoSize = GenreTitleAutoSize(...)`, ellipsis |
| Count | `labelLarge`, onContainer @ 0.8, top padding 4 |
| Illustration | 90dp box, `BottomEnd`, `offset(16.dp, 16.dp)`, image `alpha(0.55f)`, `ColorFilter.tint(onContainer)` |
| Selected | `scale 0.98` + border 2.5dp `primary` (both `tween(200)`); overlay `primary @ 0.4` with the selection index (`titleMedium` Bold `onPrimary`) or `CheckCircle` 28dp |
| Input | `combinedClickable`: tap opens (or toggles in selection mode), long-press starts selection |

**Category palette (20 pairs, picked by `abs(id.hashCode()) % 20`)**

| # | Dark container / on | Light container / on |
|---|---|---|
| 0 | `#004A77` / `#C2E7FF` | `#D7E3FF` / `#005AC1` |
| 1 | `#7D5260` / `#FFD8E4` | `#FFD8E4` / `#631835` |
| 2 | `#633B48` / `#FFD8EC` | `#FFD8EC` / `#631B4B` |
| 3 | `#004F58` / `#88FAFF` | `#CCE8EA` / `#004F58` |
| 4 | `#324F34` / `#CBEFD0` | `#CBEFD0` / `#042106` |
| 5 | `#6E4E13` / `#FFDEAC` | `#FFDEAC` / `#281900` |
| 6 | `#3F474D` / `#DEE3EB` | `#EFF1F7` / `#44474F` |
| 7 | `#4A4458` / `#E8DEF8` | `#E8DEF8` / `#1D192B` |
| 8 | `#7D2B2B` / `#FFB4AB` | `#FFB4AB` / `#690005` |
| 9 | `#5B6300` / `#DDF669` | `#DDF669` / `#2F3300` |
| 10 | `#005047` / `#8CF4E6` | `#8CF4E6` / `#00201C` |
| 11 | `#4F378B` / `#EADDFF` | `#EADDFF` / `#21005D` |
| 12 | `#8B4A62` / `#FFD9E2` | `#FFD9E2` / `#3B071D` |
| 13 | `#725C00` / `#FFE084` | `#FFE084` / `#231B00` |
| 14 | `#00213B` / `#99CBFF` | `#99CBFF` / `#003258` |
| 15 | `#23507D` / `#D1E4FF` | `#D1E4FF` / `#051C36` |
| 16 | `#93000A` / `#FFDAD6` | `#FFDAD6` / `#410002` |
| 17 | `#45464F` / `#C4C6D0` | `#E2E2E9` / `#191C20` |
| 18 | `#5D3F75` / `#E8B6FF` | `#F2DAFF` / `#2C004F` |
| 19 | `#7A5900` / `#FFDEA5` | `#FFDEA5` / `#261900` |
| unknown | `#3A3B42` / `#F2F1F6` | `#E5E5EA` / `#1B1B20` |

If a category has its own seed color, use it as the container. The content color is then the seed lerped 0.9 toward white (when `0.299r + 0.587g + 0.114b <= 0.5`) or toward black.

**Title typography (deterministic per id)**

1. **Profile** of the trimmed name: `compact` = chars ≤ 8 and words ≤ 2 and longest word ≤ 8. `dense` = chars ≥ 14 or words ≥ 3 or longest ≥ 10. `veryDense` = chars ≥ 18 or words ≥ 4 or longest ≥ 13.
2. **Base size.** Grid: 24 (veryDense), 26 (dense), 30 (compact), else 28. List: 24, 27, else 30.
3. **Jitter.** `h = abs(id.hashCode())`; `jitter(div, span) = (((h / div) % 1000) / 999 - 0.5) * span`; `slant(div, options) = options[(h / div) % size]`.
4. **Axes.**
   - `heavyW = 650 + j(13, 180)`, `medW = 610 + j(17, 150)`, `compW = 580 + j(19, 120)`
   - `expWidth = {compact 146, dense 126, else 136} + j(5, 32)`
   - `balWidth = {veryDense 104, dense 114, else 124} + j(7, 24)`
   - `compWidth = {longest ≥ 14: 84, veryDense 90, else 98} + j(11, 18)`
   - slants from {0,-4,-8,-12} (div 23), {0,-3,-6,-9} (29), {0,-2,-4,-6} (31)
   - ROND: `58 + j(37, 72)`, `44 + j(41, 54)`, `36 + j(43, 44)`
   - GRAD: `j(47, 120)`, `j(53, 90)`, `j(59, 70)`
   - `XTRA = 510 + j(61, 42)`, `YOPQ = 88 + j(67, 22)`, `YTLC = 500 + j(71, 34)`
5. **Six candidates** (size, weight, width, slant, grade, rond, xtra, yopq, ytlc):

   | # | size | weight | width | slant | GRAD | ROND | XTRA / YOPQ / YTLC offsets |
   |---|---|---|---|---|---|---|---|
   | 0 | base + (compact 1.5 else 0.5) | heavyW 560..820 | expWidth 102..166 | exp | gE -60..120 | rE 18..120 | +10 / +4 / +8 |
   | 1 | base | medW 540..780 | balWidth+10 96..152 | exp | gE/2 | rE+12 | +4 / +2 / 0 |
   | 2 | base - 0.5 | heavyW | balWidth 92..144 | bal | gB | rB | 0 / 0 / 0 |
   | 3 | base - 1.5 | medW | balWidth-10 88..136 | bal | gB/2 | rB+10 | -4 / 0 / -4 |
   | 4 | base - 2.5 | compW 520..740 | compWidth 78..120 | comp | gC | rC | -8 / -4 / -8 |
   | 5 | base - 4 | compW-30 500..700 | compWidth-12 72..108 | comp | gC/2 | rC+8 | -12 / -6 / -10 |

   Clamp XTRA to 490..560, YOPQ to 76..110 and YTLC to 474..528.
6. **Pick.** Index 5 if veryDense, 1 if dense, else 0.
7. **Spacing.** lineHeight 0.92em. letterSpacing -0.7sp (width ≥ 136), -0.45sp (≥ 118), else -0.18sp, converted to em (`ls / fontSize`). `LineBreak.Simple`, `Hyphens.None`.
8. **Lines.** In the grid, 2 lines if the name has a line-break opportunity (`BreakIterator.getLineInstance()`); otherwise 1 line.
9. **Auto-size bounds.** max = style size; min = `max(size * 0.6, 14sp)`; single-line min = `size * 0.8`.

**Auto-size strategy (`GenreTitleAutoSize`, step 0.5sp).** The stock `TextAutoSize.StepBased` accepts layouts that break inside a word ("Alternativ / e"). This strategy classifies each layout as SingleLine, Wrapped or Overflow. Overflow means it overflows, ellipsizes, or ends a line at an offset that `BreakIterator` does not allow. It then picks:

1. the max size if it fits on one line;
2. otherwise the largest size down to the single-line minimum that fits on one line (binary search over the steps);
3. otherwise the max size if it wraps legally;
4. otherwise the largest legal wrapped size down to the minimum, or the minimum (which ellipsizes).

Results per step are cached, so each search costs only a few layouts.

```kotlin
data class SmartTitleAutoSize(val max: Float, val min: Float, val singleLineMin: Float, val step: Float = 0.5f) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val breaks = BreakIterator.getLineInstance().apply { setText(text.text) }
        fun fit(sp: Float): Int { // 0 single, 1 wrapped, 2 overflow
            val r = performLayout(constraints, text, sp.sp)
            if (r.didOverflowWidth || r.didOverflowHeight || (r.lineCount > 0 && r.isLineEllipsized(r.lineCount - 1))) return 2
            for (l in 0 until r.lineCount - 1) if (!breaks.isBoundary(r.getLineEnd(l))) return 2
            return if (r.lineCount <= 1) 0 else 1
        }
        val lowest = min.coerceAtMost(max)
        val total = floor((max - lowest) / step + 1e-3f).toInt()
        val singleSteps = floor((max - singleLineMin.coerceIn(lowest, max)) / step + 1e-3f).toInt()
        val cache = arrayOfNulls<Int>(total + 1)
        fun at(s: Int) = cache[s] ?: fit(max - s * step).also { cache[s] = it }
        fun search(to: Int, ok: (Int) -> Boolean): Int? {
            var lo = 1; var hi = to; var found: Int? = null
            while (lo <= hi) { val mid = (lo + hi) ushr 1; if (ok(mid)) { found = mid; hi = mid - 1 } else lo = mid + 1 }
            return found
        }
        val atMax = at(0)
        if (atMax == 0) return max.sp
        search(singleSteps) { at(it) == 0 }?.let { return (max - it * step).sp }
        if (atMax == 1) return max.sp
        return (max - (search(total) { at(it) != 2 } ?: total) * step).sp
    }
}
```

**Illustration lookup.** Normalize the name: lowercase, strip diacritics, unify "&". Match it against keywords that map to drawables: pop -> mic, metal -> guitar, punk, rock, rap / hip hop -> rapper, synth -> synth piano, electronic -> sound wave, jazz -> sax, classical -> piano, country / folk -> banjo, accordion, blues -> harmonica, latin -> maracas, star, conga, bongos, drum. Some keywords map to Material rounded icons: tv (soundtrack), touch_app, alarm, celebration, edit. Fall back to `library_music`.

**Porting notes:** For a to-do app, hash the project id into the palette, pick an icon per project type (work = briefcase, home = house, health = heart), and keep the 90dp corner illustration at 0.55 alpha. The per-id typeface jitter makes each tile feel hand-set; keep it.

---

## 9. Decorative shapes and drawing

### 9.1 RoundedStarShape (parametric star)

**Source:** `U/utils/shapes/RoundedStarShape.kt:24`

**Use for:** soft star or scalloped badges (icon chips, empty-state heroes, FAB shapes).

**Path math**
```
r      = min(w, h) * 0.4 * mapRange(1.0, 0.0, 0.5, 1.0, curve)
         mapRange(a, b, c, d, x) = (x - a) / (b - a) * (d - c) + c       => r = min*0.4*(1 - 0.5*curve)
rot    = rotationDegrees * π / 180
for t in 0 ..< 2π step 2π / min(iterations, 360):
   k = 1 + curve * cos(sides * t)
   x = r * cos(t - rot) * k + w/2
   y = r * sin(t - rot) * k + h/2
moveTo first point, lineTo the rest, close
```

The star always draws inside `min(w, h)`, so it never stretches. Common settings: `(sides 6, curve 0.09)` hex flower, `(8, 0.1)` scalloped badge, `(8, 0.05)` subtle FAB, `(5, 0.12)` playful star, `(4, 0.18)` four-point.

```kotlin
class RoundedStarShape(
    private val sides: Int,
    private val curve: Double = 0.09,
    private val rotation: Float = 0f,
    iterations: Int = 360,
) : Shape {
    private val step = 2 * PI / min(iterations, 360)
    private val rot = PI / 180 * rotation
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(Path().apply {
        val r = min(size.width, size.height) * 0.4 * ((curve - 1.0) / (0.0 - 1.0) * (1.0 - 0.5) + 0.5)
        val cx = size.width / 2f; val cy = size.height / 2f
        fun pt(t: Double): Offset {
            val k = 1 + curve * cos(sides * t)
            return Offset((r * cos(t - rot) * k + cx).toFloat(), (r * sin(t - rot) * k + cy).toFloat())
        }
        pt(0.0).let { moveTo(it.x, it.y) }
        var t = step
        while (t < 2 * PI) { pt(t).let { lineTo(it.x, it.y) }; t += step }
        close()
    })
}
```

### 9.2 Polygon fit shape

**Source:** `P/components/CollagePatterns.kt:48` (`MaterialPolygonShape`); compare `P/components/NeuralMixDesign.kt` (`MixPolygonShape`)

There are two ways to turn a `RoundedPolygon` into a `Shape`:

| Shape | Fit | Use |
|---|---|---|
| `PolygonFitShape` (fit-center) | uniform scale = `min(w/bw, h/bh)`, translate by `-bounds.left/top`, then center | collage tiles that are wider than tall; keeps the polygon's proportions |
| `PolygonFillShape` (fill) | `Matrix.setRectToRect(bounds, 0..w x 0..h, FILL)` | icon containers and buttons that should fill their box |

```kotlin
class PolygonFitShape(polygon: RoundedPolygon) : Shape {
    private val base = polygon.toPath()                    // android.graphics.Path
    private val b = RectF().also { base.computeBounds(it, true) }
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = android.graphics.Path(base)
        if (b.width() > 0f && b.height() > 0f) {
            val s = minOf(size.width / b.width(), size.height / b.height())
            p.transform(Matrix().apply {
                postTranslate(-b.left, -b.top); postScale(s, s)
                postTranslate((size.width - b.width() * s) / 2f, (size.height - b.height() * s) / 2f)
            })
        }
        return Outline.Generic(p.asComposePath())
    }
}
```

### 9.3 Shape collage (10 patterns)

**Source:** `P/components/AlbumArtCollage.kt:45`, `P/components/CollagePatterns.kt`

**Use for:** a hero area made of up to 6 images clipped to playful shapes (featured items, onboarding, a "your week" header).

**Anatomy**
```
┌──────────────────────────────── height H ─┐
│  top box: 0.6 H, configs 0..2             │
│     ( )      ◇pill◇        ▢              │
├───────────────────────────────────────────┤
│  bottom box: 0.4 H, configs 3..5          │
│      ▢            ✿                       │
└───────────────────────────────────────────┘
min = minOf(300dp, H)   (sizes are fractions of min; offsets use 300dp or H)
```

**Specs**

| Part | Value |
|---|---|
| Container | `BoxWithConstraints`, `fillMaxWidth`, `height(H)`, `padding(p)`; home uses H = 400 / p = 14 (phone) and H = 290 / p = 12 (wide) |
| Split | Column: top Box `0.6 * maxHeight`, bottom Box `0.4 * maxHeight` |
| Modifier order | `size(w, h)` -> `align` -> `offset(x, y)` -> `graphicsLayer { rotationZ }` -> `combinedClickable(indication = null)` -> `background(surfaceContainerHigh, shape)` (top group only) -> `clip(shape)` |
| Image | `ContentScale.Crop`, crossfade, placeholder drawable on error |
| Empty | music-note icon 100dp, `onSurface @ 0.3`, centered |
| Config compute | `produceState` on `Dispatchers.Default` |

**Pattern tables.** `m` = min; `W` = 300dp (fixed reference width); `H` = box max height. Each row is width x height, alignment, rotation, shape, offset (x, y). Rows 0 to 2 go in the top box and rows 3 to 5 in the bottom box.

**COSMIC_SWIRL** (the default)

| # | w x h | align | rot | shape | offset |
|---|---|---|---|---|---|
| 0 | 0.48m x 0.8m | Center | 45 | `RoundedCornerShape(50%)` | 0, 0 |
| 1 | 0.24m x 0.24m | TopStart | 0 | Circle | 0.05W, 0.05H |
| 2 | 0.24m x 0.24m | BottomEnd | 0 | Circle | -0.05W, -0.05H |
| 3 | 0.35m x 0.35m | TopStart | -20 | `RoundedCornerShape(20.dp)` | 0.1W, 0.1H |
| 4 | 0.9m x 0.9m | BottomEnd | 0 | `RoundedStarShape(6, 0.09, 45)` | 42dp, 0 |

**HONEYCOMB_GROOVE**

| # | w x h | align | rot | shape | offset |
|---|---|---|---|---|---|
| 0 | 0.7m x 0.7m | Center | 0 | Star(6, 0.05, 0) | 0, 0 |
| 1 | 0.22m x 0.22m | TopEnd | 15 | Rounded 16dp | -0.03W, 0.04H |
| 2 | 0.18m x 0.18m | BottomStart | 0 | Circle | 0.04W, -0.04H |
| 3 | 0.55m x 0.55m | BottomStart | -10 | Star(6, 0.05, 30) | 0.02W, -0.02H |
| 4 | 0.42m x 0.55m | TopEnd | 30 | Rounded 50% | -0.06W, 0.03H |

**VINYL_STACK**

| # | w x h | align | rot | shape | offset |
|---|---|---|---|---|---|
| 0 | 0.55m | CenterStart | 0 | Circle | 0.02W, 0 |
| 1 | 0.38m | CenterEnd | 0 | Circle | -0.04W, -0.08H |
| 2 | 0.15m | TopEnd | -45 | Rounded 50% | -0.02W, 0.43H |
| 3 | 0.5m | Center | 0 | Circle | 70dp, -0.02H |
| 4 | 0.35m | BottomStart | 0 | Star(8, 0.06, 22) | 0.05W, -0.03H |

**PIXEL_MOSAIC**

| # | w x h | align | rot | shape | offset |
|---|---|---|---|---|---|
| 0 | 0.42m x 0.65m | TopStart | 0 | Rounded 24dp | 0.03W, 0.02H |
| 1 | 0.52m x 0.42m | TopEnd | 8 | Rounded 20dp | -0.04W, 0.06H |
| 2 | 0.52m x 0.12m | BottomEnd | -5 | Rounded 12dp | -0.06W, -0.05H |
| 3 | 0.42m x 0.52m | BottomEnd | -12 | Rounded 28dp | -0.02W, -0.02H |
| 4 | 0.50m x 0.48m | TopStart | 5 | Rounded 16dp | 0.04W, 0.04H |

**STARDUST_SCATTER**

| # | w x h | align | rot | shape | offset |
|---|---|---|---|---|---|
| 0 | 0.65m | Center | 10 | Star(5, 0.12, 0) | 0, 0 |
| 1 | 0.22m | TopStart | 0 | Circle | 0.04W, 0.03H |
| 2 | 0.26m | BottomEnd | 0 | Star(4, 0.18, 45) | -0.06W, 0 |
| 3 | 0.5m | CenterEnd | -15 | Star(8, 0.04, 0) | -0.04W, 0 |
| 4 | 0.5m x 0.42m | BottomStart | 25 | Rounded 50% | 0.06W, -0.03H |

The next five patterns use `MaterialShapes` through `PolygonFitShape`. All have rotation 0.

| Pattern | #0 | #1 | #2 | #3 | #4 | #5 |
|---|---|---|---|---|---|---|
| **SOFT_ORBIT** | Puffy 0.34m, TopStart (10, 4) | Bun 0.46 x 0.28m, TopEnd (-10, 10) | Ghostish 0.42m, BottomCenter (0, -6) | Pill 0.50 x 0.20m, TopStart (8, 4) | PuffyDiamond 0.32m, TopEnd (-12, 0) | Oval 0.54 x 0.18m, BottomCenter (0, -2) |
| **ARROW_FANFARE** | Arrow 0.44 x 0.32m, TopStart (8, 6) | Fan 0.36m, TopEnd (-12, 4) | Slanted 0.54 x 0.20m, BottomCenter (0, -8) | Gem 0.32m, CenterStart | Arch 0.32 x 0.22m, CenterEnd | Triangle 0.32m, Center |
| **SUNNY_BLOOM** | Sunny 0.34m, TopStart (8, 2) | Flower 0.32m, TopEnd (-12, 6) | SoftBurst 0.44m, BottomCenter | Clover4Leaf 0.32m, TopStart (8, 0) | Boom 0.32m, TopEnd (-8, 0) | ClamShell 0.50 x 0.18m, BottomCenter (0, -2) |
| **PIXEL_COOKIE** | PixelCircle 0.36m, TopStart (8, 4) | Cookie4Sided 0.34m, TopEnd (-10, 8) | PixelTriangle 0.40m, BottomCenter | Cookie7Sided 0.32m, CenterStart | Cookie12Sided 0.32m, CenterEnd | Cookie6Sided 0.32m, Center |
| **HEART_GARDEN** | Heart 0.36 x 0.34m, TopStart (8, 4) | Clover8Leaf 0.34m, TopEnd (-10, 4) | SemiCircle 0.54 x 0.20m, BottomCenter (0, -2) | ClamShell 0.30 x 0.24m, CenterStart | Oval 0.30 x 0.18m, CenterEnd | Diamond 0.30m, Center |

Offsets in this table are in dp.

**Compose recipe**
```kotlin
data class CollageSlot(val w: Dp, val h: Dp, val align: Alignment, val rot: Float, val shape: Shape, val dx: Dp, val dy: Dp)

fun cosmicSwirl(m: Dp, H: Dp): List<CollageSlot> {
    val W = 300.dp
    return listOf(
        CollageSlot(m * 0.48f, m * 0.8f, Alignment.Center, 45f, RoundedCornerShape(50), 0.dp, 0.dp),
        CollageSlot(m * 0.24f, m * 0.24f, Alignment.TopStart, 0f, CircleShape, W * 0.05f, H * 0.05f),
        CollageSlot(m * 0.24f, m * 0.24f, Alignment.BottomEnd, 0f, CircleShape, -(W * 0.05f), -(H * 0.05f)),
        CollageSlot(m * 0.35f, m * 0.35f, Alignment.TopStart, -20f, RoundedCornerShape(20.dp), W * 0.1f, H * 0.1f),
        CollageSlot(m * 0.9f, m * 0.9f, Alignment.BottomEnd, 0f, RoundedStarShape(6, 0.09, 45f), 42.dp, 0.dp),
    )
}

@Composable
fun ShapeCollage(images: List<Any?>, height: Dp = 400.dp, padding: Dp = 14.dp,
    pattern: (Dp, Dp) -> List<CollageSlot> = ::cosmicSwirl, onClick: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(height).padding(padding)) {
        val H = maxHeight
        val slots = remember(H) { pattern(minOf(300.dp, height), H) }
        @Composable
        fun BoxScope.Tile(i: Int, slot: CollageSlot, withBg: Boolean) {
            val img = images.getOrNull(i) ?: return
            AsyncImage(img, null, contentScale = ContentScale.Crop, modifier = Modifier
                .size(slot.w, slot.h).align(slot.align).offset(slot.dx, slot.dy)
                .graphicsLayer { rotationZ = slot.rot }
                .clickable(remember { MutableInteractionSource() }, indication = null) { onClick(i) }
                .then(if (withBg) Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, slot.shape) else Modifier)
                .clip(slot.shape))
        }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(H * 0.6f)) { slots.take(3).forEachIndexed { i, s -> Tile(i, s, true) } }
            Box(Modifier.fillMaxWidth().height(H * 0.4f)) { slots.drop(3).forEachIndexed { j, s -> Tile(j + 3, s, false) } }
        }
        if (images.isEmpty()) Icon(Icons.Rounded.MusicNote, null, Modifier.size(100.dp).align(Alignment.Center),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
    }
}
```

**Porting notes:** The modifier order matters. Because `offset` and `rotationZ` come before `clip`, the rotated shape clips the image, not the layout box. The offsets use a fixed 300dp reference, not the real width, so on wide screens the shapes cluster toward their alignment edges. That is intended. For a to-do app, fill the slots with project covers or color blocks with icons.

### 9.4 Icon collage (permission / onboarding)

**Source:** `P/components/PermissionIconCollage.kt`

**Use for:** a hero made of up to 5 icons in tinted, rotated shapes (onboarding, permission requests).

| # | size | tint | align | rot | shape | offset |
|---|---|---|---|---|---|---|
| 0 | 0.8m | `secondary` | Center | -15 | Rounded 20dp | 0, 0 |
| 1 | 0.4m | `onSurface @ 0.8` | TopStart | 15 | Circle | 0.05W, 0.05H |
| 2 | 0.4m | `primary` | BottomEnd | 5 | Circle | -0.05W, -0.05H |
| 3 | 0.5m | `onSurface @ 0.5` | TopEnd | -20 | Rounded 20dp | -0.1W, 0.1H |
| 4 | 0.35m | `tertiary` | BottomStart | 10 | Star(8, 0.1) | 0.1W, -0.1H |

`m = minOf(200dp, height)` (default height 200), `W = 300dp`, `H` = box height. Each icon: `size` -> `align` -> `offset` -> `rotationZ` -> `background(surfaceContainerHigh, shape)` -> `clip(shape)` -> `padding(16.dp)`, then the icon is drawn tinted inside.

```kotlin
@Composable
fun IconCollage(@DrawableRes icons: List<Int>, height: Dp = 200.dp) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
        val H = maxHeight; val m = minOf(200.dp, height); val W = 300.dp
        val c = MaterialTheme.colorScheme
        val cfg = listOf(
            Triple(m * 0.8f, c.secondary, Triple(Alignment.Center, -15f, RoundedCornerShape(20.dp))) to DpOffset(0.dp, 0.dp),
            Triple(m * 0.4f, c.onSurface.copy(alpha = 0.8f), Triple(Alignment.TopStart, 15f, CircleShape)) to DpOffset(W * 0.05f, H * 0.05f),
            Triple(m * 0.4f, c.primary, Triple(Alignment.BottomEnd, 5f, CircleShape)) to DpOffset(-(W * 0.05f), -(H * 0.05f)),
            Triple(m * 0.5f, c.onSurface.copy(alpha = 0.5f), Triple(Alignment.TopEnd, -20f, RoundedCornerShape(20.dp))) to DpOffset(-(W * 0.1f), H * 0.1f),
            Triple(m * 0.35f, c.tertiary, Triple(Alignment.BottomStart, 10f, RoundedStarShape(8, 0.1))) to DpOffset(W * 0.1f, -(H * 0.1f)),
        )
        icons.take(5).forEachIndexed { i, res ->
            val (spec, off) = cfg[i]; val (size, tint, place) = spec; val (align, rot, shape) = place
            Icon(painterResource(res), null, tint = tint, modifier = Modifier.size(size).align(align)
                .offset(off.x, off.y).graphicsLayer { rotationZ = rot }
                .background(c.surfaceContainerHigh, shape).clip(shape).padding(16.dp))
        }
    }
}
```

### 9.5 Morphing blob

**Source:** `P/recap/RecapComponents.kt:624` (`RecapMorphBlob`), `:261` (`rememberSpin`)

**Use for:** a large, slowly rotating shape that morphs behind a hero number or title.

**Math**
```
shapes   = [Cookie7Sided, Cookie12Sided, Clover8Leaf, Cookie9Sided] (default)
morphs   = zipWithNext(shapes + shapes[0])          -> closes the loop
spin     = 0..360 linear over periodMillis (16000 default), repeats while active
turn     = (spin % 360) / 360 * morphs.size
index    = floor(turn), fraction = EmphasizedDecelerate(turn - index)
path     = morphs[index].toPath(fraction)
transform: translate(center) · rotate(spin * 0.5) · scale(minDim) · translate(-0.5, -0.5)
```

Material shapes are normalized to the unit square around (0.5, 0.5). That is why the transform scales by the diameter and shifts by -0.5.

```kotlin
@Composable
fun rememberSpin(active: Boolean, periodMillis: Int): State<Float> {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(active, periodMillis) {
        if (!active) return@LaunchedEffect
        while (isActive) {
            angle.snapTo(angle.value % 360f)
            angle.animateTo(angle.value + 360f, tween(periodMillis, easing = LinearEasing))
        }
    }
    return angle.asState()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MorphBlob(color: Color, active: Boolean, modifier: Modifier = Modifier,
    shapes: List<RoundedPolygon> = listOf(MaterialShapes.Cookie7Sided, MaterialShapes.Cookie12Sided,
        MaterialShapes.Clover8Leaf, MaterialShapes.Cookie9Sided), periodMillis: Int = 16_000) {
    val morphs = remember(shapes) { (shapes + shapes.first()).zipWithNext { a, b -> Morph(a, b) } }
    val scratch = remember { android.graphics.Path() }
    val spin = rememberSpin(active, periodMillis)
    val ease = remember { CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f) }
    Canvas(modifier.clearAndSetSemantics { }) {
        val turn = (spin.value % 360f) / 360f * morphs.size
        val i = turn.toInt().coerceIn(0, morphs.lastIndex)
        scratch.rewind()
        morphs[i].toPath(ease.transform((turn - i).coerceIn(0f, 1f)), scratch)
        val d = size.minDimension
        withTransform({
            translate(center.x, center.y); rotate(spin.value * 0.5f, Offset.Zero)
            scale(d, d, Offset.Zero); translate(-0.5f, -0.5f)
        }) { drawPath(scratch.asComposePath(), color) }
    }
}
```

**Porting notes:** Pass `active = false` when animations are off (animator duration scale 0) or the page is not visible. The loop then stops ticking.

### 9.6 Rotating backdrop shape

**Source:** `P/recap/RecapComponents.kt:710` (`RecapBackdropShape`)

**Use for:** a huge shape bleeding off a card or page corner, rotating very slowly.

| Use | Shape | Color | Size | Placement | Period |
|---|---|---|---|---|---|
| Story page | `MaterialShapes.Cookie12Sided` | accent @ 0.18 | 340dp | `BottomEnd`, offset (120, 100) | 40000ms |
| Home promo card | `MaterialShapes.Cookie12Sided` | onPrimary @ 0.12 | 220dp | `BottomEnd`, offset (70, 70) | 40000ms |

```kotlin
@Composable
fun RotatingBackdrop(shape: Shape, color: Color, active: Boolean, modifier: Modifier = Modifier,
    size: Dp = 340.dp, periodMillis: Int = 40_000) {
    val spin = rememberSpin(active, periodMillis)
    Box(modifier.size(size).clearAndSetSemantics { }.graphicsLayer { rotationZ = spin.value }.clip(shape).background(color))
}
```

The parent must clip (for example a card with `clip(shape)`), so the overflow is cut at the card edge.

### 9.7 Vinyl disc

**Source:** `P/recap/RecapSlides.kt:1247` (`VinylDisc`)

```
R = minDim / 2
disc:    circle R, lerp(#121212, accent, 0.14)
grooves: for s in 1..5: stroke 1dp circle at R * (0.48 + s * 0.09), white @ 0.1
label:   circle R * 0.34, accent
mark:    circle R * 0.07 at center + (0.18R, -0.12R), onAccent @ 0.7   (off-center so the spin shows)
hole:    circle R * 0.05, page background
```

On the "top item" slide the disc (180dp) sits at `CenterEnd` of a 250 x 200 box behind a 200dp cover (`RoundedCornerShape(26.dp)`, `CenterStart`). It slides out toward the sleeve by `60dp * (1 - reveal)` and spins with `rememberSpin(period 6000)`.

```kotlin
@Composable
fun VinylDisc(accent: Color, onAccent: Color, background: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        drawCircle(lerp(Color(0xFF121212), accent, 0.14f), r)
        for (s in 1..5) drawCircle(Color.White.copy(alpha = 0.1f), r * (0.48f + s * 0.09f), style = Stroke(1.dp.toPx()))
        drawCircle(accent, r * 0.34f)
        drawCircle(onAccent.copy(alpha = 0.7f), r * 0.07f, center + Offset(r * 0.18f, -r * 0.12f))
        drawCircle(background, r * 0.05f)
    }
}
```

### 9.8 Persona emblem (orbiting shapes)

**Source:** `P/recap/RecapPersona.kt:129` (`RecapPersonaEmblem`)

**Use for:** a generated badge that encodes three traits: the main shape, the core shape, and the orbit count and shape.

| Layer | Size | Shape | Motion (spin period 48000ms) |
|---|---|---|---|
| Main | 74% of the box | trait A: Heart / Flower / Puffy, or a `MorphBlob` cycling Cookie9 -> Clover4 -> Puffy -> Cookie6 (period 18000) | `rotationZ = spin * 0.25` (Heart stays still) |
| Core | 30% | trait B: Sunny / Circle / Arch / Gem | `rotationZ = -spin * 0.5` |
| Orbiters | 10% each, count 3 / 5 / 8 | trait C: Square / PuffyDiamond / Circle, color @ 0.9 | position on a radius of 44% of the box, at angle `spin + i * 360 / count`; own `rotationZ = spin * 2` |

```kotlin
@Composable
fun OrbitEmblem(main: Shape, core: Shape, orbit: Shape, orbitCount: Int,
    mainColor: Color, coreColor: Color, orbitColor: Color, active: Boolean, modifier: Modifier = Modifier) {
    val spin = rememberSpin(active, 48_000)
    BoxWithConstraints(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        val d = maxWidth
        Box(Modifier.fillMaxSize(0.74f).graphicsLayer { rotationZ = spin.value * 0.25f }.clip(main).background(mainColor))
        Box(Modifier.fillMaxSize(0.3f).graphicsLayer { rotationZ = -spin.value * 0.5f }.clip(core).background(coreColor))
        repeat(orbitCount) { i ->
            Box(Modifier.offset {
                val r = (d * 0.44f).toPx()
                val a = Math.toRadians((spin.value + i * 360f / orbitCount).toDouble())
                IntOffset((cos(a) * r).roundToInt(), (sin(a) * r).roundToInt())
            }.size(d * 0.1f).graphicsLayer { rotationZ = spin.value * 2f }.clip(orbit).background(orbitColor.copy(alpha = 0.9f)))
        }
    }
}
```

**Porting notes:** For a to-do app, use it as a "productivity type" badge: main shape = planning style, core = time of day, orbit count = streak band.

### 9.9 Mesh gradient painter

**Source:** `P/components/NeuralMixDesign.kt:143` (`mixPhase`), `:170` (`NeuralMixMeshPainter`), `:232` (`NeuralMixAtmosphere`)

**Use for:** a soft, animated, theme-derived color field (an "AI" or "smart" feature button, a card footer glow).

**Palette**
```
dark  = surface.luminance < 0.2
light(c, tone) = HCT(hue(c), min(chroma(c) * 1.8, 70), tone)
lights = [light(primary,65), light(tertiary,60), light(secondary,70), light(primary,78)]
foreground = argmax over {onPrimary, onSurface, surface} of min contrast vs every light
```

**Mesh (3 rows x 4 columns)**
```
t = phase (0..2π)        flow = colorFlow / 2π * 4      lightAt(i) = lerp(lights[floor(i+flow)%4], next, frac)
color(r,c):
  dim:   r0 alpha 0; r1 alpha dark?.20:.12; r2 alpha dark?.28:.16   (all lightAt((c+r)%4))
  else:  r0 = lerp(lightAt((c+r)%4), surface, .66) if shaded
         r1 = lightAt((c+1)%4)
         r2 = lightAt((c+3)%4)
stop x(r,c) = c/3 + (r==1 && c in 1..2 ? sin(t+c) * .09 * sway : 0)
middle = clamp(.5 + Σ_c cos(t + 1.7c) * .14 * sway / 4, .2, .8)
row weights (vertical gradients, sum = 1 at every y):
  r0: Black@0 -> Transparent@middle
  r1: Transparent@0 -> Black@middle -> Transparent@1
  r2: Transparent@middle -> Black@1
draw: saveLayer(all) { for r: saveLayer(Plus) { rect(horizontalGradient(stops)); rect(weight, DstIn) } }
```

**Clock (`mixPhase`):** an infinite transition from 0 to 2π. Ambient: 16000ms `FastOutSlowInEasing`, `Reverse`. Working: 2600ms `Linear`, `Restart`. A custom period runs `Linear`, `Restart`. It pauses (returns null) when the lifecycle is below STARTED.

**Uses**

| Use | Setup |
|---|---|
| Atmosphere (card footer) | `dim = true`, drawn only in the bottom 32% of the height |
| Smart button | min height 60dp, pill, padding h24 v16; mesh with sway 1.3, phase period 11000ms, colorFlow period 32000ms; a glass overlay vertical gradient `surface @ 0.20` to transparent at 72% of the height; base panel `surfaceContainerHigh`; press scale 0.97 via `fastSpatialSpec` |

```kotlin
class MeshPainter(private val lights: List<Color>, private val surface: Color, private val dark: Boolean,
    private val phase: () -> Float, private val dim: Boolean = false, private val sway: Float = 1f,
    private val colorFlow: () -> Float = { 0f }) : Painter() {
    private val layer = Paint(); private val add = Paint().apply { blendMode = BlendMode.Plus }
    override val intrinsicSize = Size.Unspecified
    override fun DrawScope.onDraw() {
        val t = phase(); val flow = colorFlow() / (2 * PI.toFloat()) * lights.size
        fun lightAt(i: Int): Color { val p = i + flow; val b = floor(p).toInt()
            return lerp(lights[b % lights.size], lights[(b + 1) % lights.size], p - b) }
        fun colorAt(r: Int, c: Int): Color { val l = lightAt((c + r) % 4); return when {
            dim && r == 0 -> l.copy(alpha = 0f); dim && r == 1 -> l.copy(alpha = if (dark) .20f else .12f)
            dim -> l.copy(alpha = if (dark) .28f else .16f); r == 0 -> lerp(l, surface, .66f)
            r == 1 -> l; else -> lightAt((c + 3) % 4) } }
        var rise = 0f; for (c in 0..3) rise += cos(t + c * 1.7f) * .14f * sway
        val mid = (.5f + rise / 4f).coerceIn(.2f, .8f)
        val bounds = Rect(Offset.Zero, size)
        drawIntoCanvas { canvas ->
            canvas.saveLayer(bounds, layer)
            for (r in 0..2) {
                val stops = Array(4) { c -> (c / 3f + if (r == 1 && c in 1..2) sin(t + c) * .09f * sway else 0f).coerceIn(0f, 1f) to colorAt(r, c) }
                val w = when (r) {
                    0 -> Brush.verticalGradient(0f to Color.Black, mid to Color.Transparent, endY = size.height)
                    1 -> Brush.verticalGradient(0f to Color.Transparent, mid to Color.Black, 1f to Color.Transparent, endY = size.height)
                    else -> Brush.verticalGradient(mid to Color.Transparent, 1f to Color.Black, endY = size.height)
                }
                canvas.saveLayer(bounds, add)
                drawRect(Brush.horizontalGradient(*stops, endX = size.width))
                drawRect(w, blendMode = BlendMode.DstIn)
                canvas.restore()
            }
            canvas.restore()
        }
    }
}
```

**Porting notes:** HCT comes from `com.google.android.material.color.utilities.Hct` (Material Components). Keep the `foreground` contrast pick, because the lights change with dynamic color. Keep the in-row stop math exactly: row 1 uses `lightAt((c + 1) % 4)` because `(c + r) % 4` with r = 1.

### 9.10 Timestamp divider

**Source:** `P/screens/RecentlyPlayedScreen.kt:528` (`RecentlyPlayedTimestampDivider`)

**Use for:** grouping a chronological list by hour or day ("09:00", "Yesterday", "Mon, Mar 3").

**Anatomy**
```
 ░░░░▒▒▒▓▓▓  ( • Yesterday )  ▓▓▓▒▒▒░░░░
 8dp gradient rail  chip     mirrored rail
```

| Part | Hour bucket | Day bucket |
|---|---|---|
| Rail color | `primary` | `secondary` |
| Chip container | `primaryContainer @ 0.78` | `secondaryContainer @ 0.78` |
| Chip content | `onPrimaryContainer` | `onSecondaryContainer` |

| Part | Value |
|---|---|
| Row | `fillMaxWidth`, padding top 4 / bottom 2, `spacedBy(10.dp)` |
| Rails | `weight(1f)`, height 8dp, `RoundedCornerShape(50)`, horizontal gradient rail @ 0 -> @ 0.5 (left) and @ 0.5 -> @ 0 (right) |
| Chip | `Surface(shape = SmoothShape(22.dp))`, padding h12 v6, `spacedBy(6.dp)`: 6dp dot in rail color + `labelMedium` SemiBold |

**Bucket labels:** the DAY range groups by hour ("HH:mm" or "h a" by the 24-hour setting). Other ranges group by day: "Today", "Yesterday", then "MMM d, yyyy" (YEAR / ALL) or "EEE, MMM d".

```kotlin
@Composable
fun TimestampDivider(label: String, hourBucket: Boolean) {
    val c = MaterialTheme.colorScheme
    val rail = if (hourBucket) c.primary else c.secondary
    val chip = (if (hourBucket) c.primaryContainer else c.secondaryContainer).copy(alpha = 0.78f)
    val ink = if (hourBucket) c.onPrimaryContainer else c.onSecondaryContainer
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(rail.copy(alpha = 0f), rail.copy(alpha = 0.5f)))))
        Surface(color = chip, shape = SmoothShape(22.dp)) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(rail))
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ink)
            }
        }
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(rail.copy(alpha = 0.5f), rail.copy(alpha = 0f)))))
    }
}
```

**Porting notes:** For a to-do app, use it to group completed tasks or the activity log by day.

### 9.11 Sticker, chip and monogram

**Source:** `P/recap/RecapQuiz.kt:428` (`RecapSticker`), `P/recap/RecapComponents.kt:438` (`RecapChip`), `:501` (`rememberMonogram`), `P/screens/StatsScreen.kt:2322` (`MonogramArtwork`)

| Piece | Spec |
|---|---|
| Sticker | text uppercased, `rotate(-3f)`, `RoundedCornerShape(12.dp)`, accent background, padding h14 v6, `labelLarge` flex 860/118, letterSpacing 1.2sp, onAccent, 1 line, centered |
| Story chip | `CircleShape`, ink @ 0.12, padding h14 v7, `labelLarge` flex 650/106 |
| Monogram | the first letter of up to 2 words, uppercased; a placeholder if blank. Insights: `tertiaryContainer` box, `headlineMedium` (large) or `titleMedium` flex 760/112, `onTertiaryContainer`. Category entries use `RoundedStarShape(8, 0.1)`; people use `CircleShape`. Story: accent box, `BasicText` flex 860/116, 64sp auto-sized 12..64 step 2, padding 8 |

```kotlin
fun monogram(name: String, placeholder: String = "?") = name.split(" ").filter { it.isNotBlank() }.take(2)
    .joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { placeholder }

@Composable
fun Sticker(text: String, bg: Color, fg: Color) = Text(
    text.uppercase(), color = fg, letterSpacing = 1.2.sp, textAlign = TextAlign.Center, maxLines = 1,
    style = MaterialTheme.typography.labelLarge, fontFamily = rememberFlexFont(860, 118f),
    modifier = Modifier.rotate(-3f).clip(RoundedCornerShape(12.dp)).background(bg).padding(horizontal = 14.dp, vertical = 6.dp),
)
```

---

## 10. Info cards

### 10.1 Capability card with status icon

**Source:** `P/screens/DeviceCapabilitiesScreen.kt:941` (`CapabilityCard`), `:991` (`StatusIcon`), `:1421` (`SectionLabel`)

**Use for:** a settings or diagnostics section ("Storage", "Sync", "Notifications") made of tiles, readouts and chips.

**Anatomy**
```
╭──────────────────────────────────────────╮ SmoothShape 28, surfaceContainer
│ (ic)  Title (titleLarge SemiBold)        │ 44dp circle secondaryContainer
│                                          │ spacing 10 (configurable)
│ [tile][tile]                             │
│ Label ........................... Value  │
│ ████████████──────────────               │
╰──────────────────────────────────────────╯ padding 14
```

| Part | Value |
|---|---|
| Card | `Surface(shape = SmoothShape(28.dp), color = surfaceContainer, tonalElevation = 0.dp)` |
| Body | Column padding 14, `spacedBy(10.dp)` (configurable) |
| Header | Row `spacedBy(12.dp)`: status icon + title `titleLarge` SemiBold `onSurface` `weight(1f)`, `semantics { heading() }` |
| Status icon | 44dp `CircleShape`, `secondaryContainer`, icon 24dp `onSecondaryContainer` |
| Optional top spacer | 12dp |
| Section label | `titleSmall` SemiBold `onSurface`, heading semantics |

```kotlin
@Composable
fun InfoSectionCard(title: String, icon: ImageVector, modifier: Modifier = Modifier, spacing: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = SmoothShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(spacing)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(44.dp), shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
                    }
                }
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { heading() })
            }
            content()
        }
    }
}
```

### 10.2 Finding row (tone-colored)

**Source:** `P/screens/DeviceCapabilitiesScreen.kt:1296` (`FindingRow`)

| Tone | Container / content |
|---|---|
| Success | `primaryContainer` / `onPrimaryContainer` |
| Warning | `tertiaryContainer` / `onTertiaryContainer` |
| Error | `errorContainer` / `onErrorContainer` |
| Info | `secondaryContainer` / `onSecondaryContainer` |

| Part | Value |
|---|---|
| Surface | `SmoothShape(18.dp)`, `fillMaxWidth` |
| Row | padding 12, `spacedBy(10.dp)`, `Alignment.Top` |
| Icon | 22dp, content color |
| Text | title `titleSmall` SemiBold; body `bodySmall` content @ 0.78; `spacedBy(2.dp)` |

```kotlin
enum class Tone { Success, Warning, Error, Info }

@Composable
fun FindingRow(icon: ImageVector, title: String, body: String, tone: Tone) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (tone) {
        Tone.Success -> c.primaryContainer to c.onPrimaryContainer
        Tone.Warning -> c.tertiaryContainer to c.onTertiaryContainer
        Tone.Error -> c.errorContainer to c.onErrorContainer
        Tone.Info -> c.secondaryContainer to c.onSecondaryContainer
    }
    Surface(Modifier.fillMaxWidth(), shape = SmoothShape(18.dp), color = bg) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = fg)
                Text(body, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.78f))
            }
        }
    }
}
```

**Porting notes:** Good for to-do warnings ("3 tasks overdue" = Warning, "Sync failed" = Error).

### 10.3 Tonal chip and chip row

**Source:** `P/screens/DeviceCapabilitiesScreen.kt:1350` (`TonalChip`), `:1392` (`ChipRow`)

| Part | Regular | Compact |
|---|---|---|
| Surface | `CircleShape`, default `surfaceContainerHighest` | same |
| Padding | h10 v7 | h8 v5 |
| Icon | 16dp | 14dp |
| Text | `labelMedium` Medium | `labelSmall` Medium |
| Content | default `onSurfaceVariant` | same |
| Row | `spacedBy(5.dp)` inside | |

The chip row shows at most 3 chips plus a "+N" chip. When the list is empty it shows a `bodyMedium onSurfaceVariant` placeholder.

---

## 11. Empty and loading states

**Source:** `P/screens/StatsScreen.kt:733` (`StatsEmptyState`), `P/screens/SearchScreen.kt:1148` (`EmptySearchResults`), `P/components/StatsOverviewCard.kt` (placeholder), `P/screens/HomeScreen.kt:872` (`YourMixLoadingPlaceholder`)

| State | Spec |
|---|---|
| Card empty state | `RoundedCornerShape(28.dp)`, `surfaceContainer`, padding 32, `spacedBy(16.dp)`, centered; 72dp `RoundedStarShape(8, 0.1)` in `primaryContainer` with a 32dp `primary` icon; title `titleMedium` SemiBold; subtitle `bodyMedium onSurfaceVariant`, centered |
| Search empty | Column vertical padding 32, centered: `Search` icon 80dp `primary @ 0.6` (bottom padding 16), `titleLarge` Bold centered, spacer 8, `bodyLarge onBackground @ 0.7` centered |
| Small card empty | 48dp circle `secondaryContainer` with `Rounded.BarChart`; `titleMedium` + `bodyMedium`; faded sample chart at alpha 0.5 |
| Skeleton lines | height 18dp, `RoundedCornerShape(8.dp)`, `surfaceVariant @ 0.4`, widths 140 / 60 / 60 / 120dp, `spacedBy(12.dp)` |
| Hero loading | `LoadingIndicator` 128dp centered in a 256dp-tall box with padding 16, shown for at least 1200ms |
| Section loading | `CircularProgressIndicator`, or error text + `TextButton("Retry")`, padding 24 |

```kotlin
@Composable
fun EmptyStateCard(icon: ImageVector, title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
        .padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(72.dp).clip(RoundedStarShape(8, 0.1)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary) }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
```

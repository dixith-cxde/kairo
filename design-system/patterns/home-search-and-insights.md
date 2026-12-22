# Home, search and insights patterns

This file describes how the app lays out its five content-heavy screens:

- the **Home dashboard**,
- the **Search** screen (browse mode and results mode),
- the **Insights** (stats) screen,
- the **Recap story** (full-screen, auto-advancing slides),
- the **animated splash**.

Each section gives a layout spec (order, spacing, insets, scroll behavior) and a Compose skeleton you can fill with your own data. The building blocks (charts, tiles, selectors, decorative shapes) are specified in `../components/data-viz-and-decorative.md`, referred to below as **DV §n**. Colors, type, shapes and motion tokens are in `../foundations/`.

**Conventions**

- `P/` = `app/src/main/java/com/lostf1sh/pixelplayeross/presentation/`.
- Colors are `MaterialTheme.colorScheme` roles; `role @ a` means `.copy(alpha = a)`.
- `SmoothShape(r)` = `AbsoluteSmoothCornerShape(r, 60)`; `rememberFlexFont(w, wdth, rond)` is from `../foundations/typography.md` §5.
- "MiniPlayerHeight" is the height of the app's floating mini player. Any bottom chrome you add plays the same role. In a to-do app, use the height of a floating "quick add" bar or 0.
- Each recipe ends with a short note on mapping it to a to-do / task app.

---

## Table of contents

1. [Home dashboard](#1-home-dashboard)
   - 1.1 Screen skeleton (phone and wide)
   - 1.2 Gradient top bar
   - 1.3 Hero header with extended FAB
   - 1.4 Loading and empty hero
   - 1.5 Seasonal promo card
   - 1.6 Featured list card (gradient header + list)
   - 1.7 Summary stats card
   - 1.8 Bottom fade overlay and scroll restore
   - 1.9 Smart-generate sheet (visual parts)
   - 1.10 Detail screen with parallax header (featured list)
   - 1.11 History screen (range chips + grouped list)
2. [Search](#2-search)
   - 2.1 Screen skeleton
   - 2.2 Search bar row
   - 2.3 Browse and results transition
   - 2.4 Recent-search chips
   - 2.5 Results list and result cards
   - 2.6 Multi-select on results and tiles
   - 2.7 History row and empty results
   - 2.8 Pill search top bar (alternative)
3. [Insights (stats) screen](#3-insights-stats-screen)
   - 3.1 Screen skeleton with collapsing header
   - 3.2 Section order and spacing
   - 3.3 Timeline section
   - 3.4 Leaderboard section
   - 3.5 Variety section
4. [Recap story](#4-recap-story)
   - 4.1 Story container
   - 4.2 Page palettes
   - 4.3 Reveal choreography
   - 4.4 Slide catalog
   - 4.5 Summary (share) card
   - 4.6 Entry points
5. [Animated splash](#5-animated-splash)
6. [Porting map: to-do app](#6-porting-map-to-do-app)

---

## 1. Home dashboard

### 1.1 Screen skeleton (phone and wide)

**Source:** `P/screens/HomeScreen.kt:148`

**Use for:** a scrolling dashboard of mixed sections: a hero, a promo, a featured list, history, carousels and a stats summary.

**Layout (phone)**
```
┌──────────────────────────────────────────┐
│ [≡] (Build)                 [☁][📰][⚙]  │  HomeGradientTopBar (transparent -> solid)
├──────────────────────────────────────────┤
│  Your                                    │
│  Mix          (title 64sp, bottom-left)  │  1. Hero header, 256dp
│                              [ ⤮ FAB ]   │
│  ◇  ○   ▢   ✿    (shape collage 400dp)   │     + collage, padding 14
│ ╭ Recap promo ─────────────────────────╮ │  2. Seasonal promo (optional)
│ ╭ Featured list (gradient header) ─────╮ │  3. Featured list card
│ Recently played            [ → ]         │  4. Staggered pill rows
│ Recently added             [ ▶ ]         │  5. Media card carousel
│ From the web               [ ⟳ ]         │  6. Secondary feed
│ ╭ Stats summary card ──────────────────╮ │  7. Summary stats
│░░░░░░░░░░ bottom fade ░░░░░░░░░░░░░░░░░░░│
└──────────────────────────────────────────┘
```

**Specs**

| Part | Value |
|---|---|
| Root | `Scaffold(topBar = HomeGradientTopBar)`, container `surfaceContainerLowest` (the app surface) |
| List | `LazyColumn`, `verticalArrangement = spacedBy(24.dp)` |
| contentPadding | top = Scaffold inner top padding; bottom = parent bottom inset + 38dp + MiniPlayerHeight (only while something is playing) |
| Top-bar trigger | the bar becomes opaque once the list scrolls past 180dp (first visible item > 0, or offset > 180dp) |
| Pill rows | contentPadding start 8, end 24 (DV §3.2) |
| Carousel | contentPadding start 16, end 24 (DV §3.1) |
| Other cards | horizontal padding 16 inside each card component |

**Layout (wide, `screenWidthDp >= 600` / navigation rail)**

| Row | Content |
|---|---|
| 1 | `Row`, horizontal padding 8: hero header `weight(0.46f)` + collage `weight(0.54f)` (height 290, padding 12) |
| 2 | Recently played pill rows |
| 3 | `Row`: featured list card `weight(1f)` + stats summary card `weight(1f)` |
| 4 | Recently added carousel |

**Compose skeleton**
```kotlin
@Composable
fun DashboardScreen(state: DashboardState, isWide: Boolean, bottomChrome: Dp) {
    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 180 /*px of 180dp*/ }
    }
    Scaffold(
        topBar = { GradientTopBar(scrolled = scrolled) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) { inner ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(24.dp),
                contentPadding = PaddingValues(
                    top = inner.calculateTopPadding(),
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 38.dp + bottomChrome,
                ),
            ) {
                if (isWide) {
                    item(key = "hero") {
                        Row(Modifier.padding(horizontal = 8.dp)) {
                            HeroHeader(state.hero, Modifier.weight(0.46f))
                            ShapeCollage(state.heroImages, height = 290.dp, padding = 12.dp,
                                modifier = Modifier.weight(0.54f), onClick = {})
                        }
                    }
                } else {
                    item(key = "hero") {
                        Column {
                            HeroHeader(state.hero)
                            ShapeCollage(state.heroImages, height = 400.dp, padding = 14.dp, onClick = {})
                        }
                    }
                }
                state.promo?.let { item(key = "promo") { PromoCard(it) } }
                item(key = "featured") { FeaturedListCard(state.featured) }
                item(key = "history") { HistorySection(state.history) }     // DV §2.1 + §3.2
                item(key = "recent") { RecentSection(state.recent) }         // DV §2.1 + §3.1
                item(key = "stats") { SummaryStatsCard(state.stats) }
            }
            BottomFade(Modifier.align(Alignment.BottomCenter))
        }
    }
}
```

**Porting notes:** The order works as-is for a to-do dashboard. Use "Today" as the hero with a start-focus FAB, a weekly-review promo, "Up next" as the featured list, "Recently completed" as the pill rows, "Projects" as the carousel, and "This week" as the stats card.

### 1.2 Gradient top bar

**Source:** `P/components/GradientTopBar.kt:103` (`HomeGradientTopBar`)

**Anatomy**
```
[≡] ( Beta )                         [☁] [▤] [⚙]
 ^ FilledIconButton   ^ tonal pill     FilledIconButtons, surfaceContainerHigh
```

| Part | Value |
|---|---|
| Bar | `TopAppBar` with transparent colors; `Modifier.background(surfaceContainerHighest.copy(alpha = animatedAlpha))` |
| Alpha | 0 to 1 when scrolled, `tween(300)` |
| Navigation slot | `Row(spacedBy(4.dp))`, start padding 12: `FilledIconButton` (Menu), colors `surfaceContainerHigh` / `onSurface`; `FilledTonalButton` pill with the build-channel text, `titleSmall` SemiBold, contentPadding h14 v10, `surfaceContainerHigh` |
| Actions | `Row`, end padding 14: `FilledIconButton`s (cloud, changelog, settings), `surfaceContainerHigh` |

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradientTopBar(scrolled: Boolean, title: String = "Beta", onMenu: () -> Unit = {}, actions: List<Pair<ImageVector, () -> Unit>> = emptyList()) {
    val alpha by animateFloatAsState(if (scrolled) 1f else 0f, tween(300), label = "barAlpha")
    val chip = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurface)
    TopAppBar(
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha)),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
        title = {},
        navigationIcon = {
            Row(Modifier.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(onClick = onMenu, colors = chip) { Icon(Icons.Rounded.Menu, null) }
                FilledTonalButton(onClick = {}, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        actions = {
            Row(Modifier.padding(end = 14.dp)) {
                actions.forEach { (icon, onClick) -> FilledIconButton(onClick = onClick, colors = chip) { Icon(icon, null) } }
            }
        },
    )
}
```

### 1.3 Hero header with extended FAB

**Source:** `P/screens/HomeScreen.kt:912` (`YourMixHeader`)

**Anatomy**
```
┌──────────────────────────────────────┐ 256dp tall, padding 16
│                                      │
│   Your                               │ title column: TopStart, padding top 48, start 12
│   Mix                                │ 64sp / 62sp line, heavy expressive flex
│     Fresh picks for today            │ bodyMedium @0.7, start padding 8
│                        ╭──────────╮  │
│                        │    ⤮     │  │ LargeExtendedFAB, BottomEnd, end padding 12
│                        ╰──────────╯  │ SmoothShape(68dp, 60)
└──────────────────────────────────────┘
```

| Part | Value |
|---|---|
| Box | `fillMaxWidth().height(256.dp).padding(16.dp)` |
| Title font | gflex axes: wght 636, wdth 152, ROND 50, XTRA 520, YOPQ 90, YTLC 505; `fontWeight = FontWeight(760)`; 64sp; lineHeight 62sp; `onSurface` |
| Subtitle | `bodyMedium`, `onSurface @ 0.7`, start padding 8 |
| FAB | `LargeExtendedFloatingActionButton`, shape `AbsoluteSmoothCornerShape(68.dp, 60)`; colors `tertiaryContainer` / `onTertiaryContainer`, or `primary` / `onPrimary` when the toggle is on; icon 36dp |

```kotlin
@OptIn(ExperimentalTextApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HeroHeader(title: String, subtitle: String, toggled: Boolean, onFab: () -> Unit, modifier: Modifier = Modifier) {
    val titleFont = remember {
        FontFamily(Font(R.font.gflex_variable, weight = FontWeight(760), variationSettings = FontVariation.Settings(
            FontVariation.weight(636), FontVariation.width(152f), FontVariation.Setting("ROND", 50f),
            FontVariation.Setting("XTRA", 520f), FontVariation.Setting("YOPQ", 90f), FontVariation.Setting("YTLC", 505f))))
    }
    Box(modifier.fillMaxWidth().height(256.dp).padding(16.dp)) {
        Column(Modifier.align(Alignment.TopStart).padding(top = 48.dp, start = 12.dp)) {
            Text(title, fontFamily = titleFont, fontWeight = FontWeight(760), fontSize = 64.sp, lineHeight = 62.sp,
                color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        }
        LargeExtendedFloatingActionButton(
            onClick = onFab,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp),
            shape = AbsoluteSmoothCornerShape(68.dp, 60),
            containerColor = if (toggled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = if (toggled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiaryContainer,
        ) { Icon(Icons.Rounded.Shuffle, null, Modifier.size(36.dp)) }
    }
}
```

**Porting notes:** Use the title for "Today" plus a date subtitle, and the FAB for "Start focus" (`toggled` = a focus session is running). Keep the very wide (wdth 152) heavy title; it is the signature of the screen.

### 1.4 Loading and empty hero

**Source:** `P/screens/HomeScreen.kt:872` (`YourMixLoadingPlaceholder`), `:888` (`YourMixEmptyPlaceholder`)

| State | Spec |
|---|---|
| Loading | `Box(fillMaxWidth, height 256, padding 16)` with a centered `LoadingIndicator(Modifier.size(128.dp))` (M3 Expressive). Shown for **at least 1200ms**, so it does not flash. |
| Empty | `Row`, padding h24 v8: message `bodyMedium onSurfaceVariant` `weight(1f)` + `TextButton("Refresh")` |

```kotlin
@Composable
fun rememberMinimumVisible(loading: Boolean, minMs: Long = 1200): Boolean {
    var show by remember { mutableStateOf(loading) }
    LaunchedEffect(loading) { if (loading) show = true else { delay(minMs); show = false } }
    return show
}
```

(The helper above is a simplified version: it always holds the indicator for `minMs` after loading ends. The source measures how long the indicator has already been visible.)

### 1.5 Seasonal promo card

**Source:** `P/recap/RecapEntryCards.kt:145` (`RecapHomeCard`)

**Anatomy**
```
╭──────────────────────────────────────────╮ primary, SmoothShape 28, h-padding 16
│ YOUR YEAR IN MUSIC                   [x] │ labelLarge @0.82 (flex 660/110)
│ Your 2026 recap is here                  │ headlineSmall (flex 840/116)
│ Tap through your top songs...            │ bodyMedium @0.86
│ ( ✦ Open recap )                     ✺   │ Button primaryContainer; rotating cookie
╰──────────────────────────────────────────╯ backdrop bleeding off BottomEnd
```

| Part | Value |
|---|---|
| Outer | `padding(horizontal = 16.dp)`, `clip(SmoothShape(28.dp))`, `background(primary)`, `clickable` |
| Backdrop | DV §9.6: Cookie12Sided, `onPrimary @ 0.12`, 220dp, `BottomEnd`, offset (70, 70), 40s rotation, only when animations are on |
| Column | padding start 24, end 24, top 22, bottom 20 |
| Kicker | `labelLarge` flex 660/110, `onPrimary @ 0.82`, end padding 40 (clears the close button) |
| Title | spacer 6, `headlineSmall` flex 840/116, `onPrimary`, end padding 40 |
| Body | spacer 6, `bodyMedium`, `onPrimary @ 0.86` |
| Button | spacer 16, `Button(primaryContainer / onPrimaryContainer)`: icon `AutoAwesome` 18dp + spacer 8 + label |
| Dismiss | `IconButton(Close)` at `TopEnd`, padding 6, content `onPrimary` |

**Porting notes:** For a to-do app, use this as a "Weekly review is ready" or "Monthly recap" card. Keep the rotating cookie backdrop.

### 1.6 Featured list card (gradient header + list)

**Source:** `P/components/DailyMixSection.kt:73`

**Anatomy**
```
╭──────────────────────────────────────────╮ SmoothShape(30), surfaceContainer
│▓▓▓▓▓▓▓▓▓▓ primary -> tertiary ▓▓▓▓▓▓▓▓▓▓▓│ header 80dp
│ Daily Mix                   ✿ ○ ▢        │ title 20sp flex; overlapping thumbs
│ Based on your listening                  │ bodyMedium onPrimary @0.8
├──────────────────────────────────────────┤
│ ╭ item ───────────────────────────────╮  │ items: surfaceContainerLow, corner 10,
│ ╭ item ───────────────────────────────╮  │ spacedBy 3, list clipped corner 24
│ ╭ item ───────────────────────────────╮  │
│                         ( See all  → )   │ transparent tonal button
╰──────────────────────────────────────────╯
```

| Part | Value |
|---|---|
| Wrapper | `Column(padding(horizontal = 16.dp))`, optional top spacer 16 |
| Card | `Card(shape = SmoothShape(30.dp), containerColor = surfaceContainer, elevation 0)` |
| Header | height 80dp, `Brush.horizontalGradient(primary, tertiary)`, Row padding start 22 / end 16, `SpaceBetween` |
| Title | gflex wght 630, wdth 136, GRAD 40, ROND 100, XTRA 520, YOPQ 90, YTLC 505; 20sp; lineHeight 22sp; letterSpacing -0.35sp; `onPrimary` |
| Subtitle | `bodyMedium`, `onPrimary @ 0.8`, start padding 1 |
| Thumbnails | DV §3.3 |
| List | padding top 8, horizontal 8; `clip(RoundedCornerShape(24.dp))`; `spacedBy(3.dp)`; rows use `surfaceContainerLow` with `RoundedCornerShape(10.dp)` and no artwork |
| See all | `FilledTonalButton`, transparent container; shape TL/TR 10dp, BL/BR 60dp, smoothness 70 (`AbsoluteSmoothCornerShape` per corner); contentPadding h10 v6; `bodyLarge` Medium + ArrowForward 20dp |

**List row** (`SongListItemFavs`, `P/screens/HomeScreen.kt:976`), used where a row has artwork:

| Part | Value |
|---|---|
| Card | `RoundedCornerShape(12.dp)`; container `primaryContainer @ 0.46` when current, else `surfaceContainer`; padding 12 |
| Art | 48dp, corner 8; spacer 16 |
| Text | title `titleMedium` (Bold when current); subtitle `bodyMedium @ 0.7` |
| Trailing | animated equalizer icon 18 x 16dp when current |

```kotlin
@OptIn(ExperimentalTextApi::class)
@Composable
fun FeaturedListCard(title: String, subtitle: String, thumbs: List<Any?>, rows: List<String>, onSeeAll: () -> Unit) {
    val titleFont = remember { FontFamily(Font(R.font.gflex_variable, variationSettings = FontVariation.Settings(
        FontVariation.weight(630), FontVariation.width(136f), FontVariation.grade(40), FontVariation.Setting("ROND", 100f),
        FontVariation.Setting("XTRA", 520f), FontVariation.Setting("YOPQ", 90f), FontVariation.Setting("YTLC", 505f)))) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp)) {
        Card(shape = SmoothShape(30.dp), colors = CardDefaults.cardColors(containerColor = c.surfaceContainer),
            elevation = CardDefaults.cardElevation(0.dp)) {
            Row(Modifier.fillMaxWidth().height(80.dp).background(Brush.horizontalGradient(listOf(c.primary, c.tertiary)))
                .padding(start = 22.dp, end = 16.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(title, fontFamily = titleFont, fontSize = 20.sp, lineHeight = 22.sp, letterSpacing = (-0.35).sp, color = c.onPrimary)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.onPrimary.copy(alpha = 0.8f),
                        modifier = Modifier.padding(start = 1.dp))
                }
                ThumbnailStack(thumbs)                                      // DV §3.3
            }
            Column(Modifier.padding(top = 8.dp, start = 8.dp, end = 8.dp).clip(RoundedCornerShape(24.dp)),
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                rows.forEach { row ->
                    Text(row, Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.surfaceContainerLow)
                        .padding(horizontal = 16.dp, vertical = 14.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.CenterEnd) {
                FilledTonalButton(onClick = onSeeAll,
                    shape = AbsoluteSmoothCornerShape(cornerRadiusTL = 10.dp, smoothnessAsPercentTL = 70,
                        cornerRadiusTR = 10.dp, smoothnessAsPercentTR = 70, cornerRadiusBL = 60.dp, smoothnessAsPercentBL = 70,
                        cornerRadiusBR = 60.dp, smoothnessAsPercentBR = 70),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("See all", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(20.dp))
                }
            }
        }
    }
}
```

The inner row padding (h16 v14) in the recipe is a reasonable default. The source rows are the app's standard song row with the artwork turned off.

### 1.7 Summary stats card

**Source:** `P/components/StatsOverviewCard.kt:61`

**Anatomy**
```
╭──────────────────────────────────────────╮ SmoothShape 28, surfaceContainerHigh
│░░ header strip: surfaceContainer ░░░░░░░░│ (inner Box tinted primary @0.07)
│ Listening stats                    (→)   │ titleMedium + bodyMedium range; 40dp circle
│ This week                                │
│                                          │
│ 12h 40m                                  │ headlineLarge Bold
│ Total plays      Avg per day             │ labelLarge onSurfaceVariant
│ 284              1h 48m                  │ titleLarge Medium
│ Top track                                │
│ Song name / Artist                       │
│ ▌ ▌ █ ▌ ▌ ▌ ▌  (mini timeline)            │ DV §6.3
╰──────────────────────────────────────────╯
```

| Part | Value |
|---|---|
| Card | `padding(horizontal = 16.dp)`; `Card(onClick, shape = SmoothShape(28.dp), containerColor = surfaceContainerHigh, elevation 0)` |
| Inner tint | `Box(background(primary @ 0.07))`; Column `spacedBy(20.dp)` |
| Header | `Row(background(surfaceContainer))`; left Column padding start 24, top 24, bottom 24: title `titleMedium` + range label `bodyMedium onSurfaceVariant`; right 40dp `CircleShape` `primaryContainer` with `ArrowForward` `onPrimaryContainer`, end padding 24 |
| Body | `Crossfade(targetState = Loading / Empty / Ready)`, padding start 24, end 24, bottom 24 |
| Ready | Column `spacedBy(16.dp)`: total `headlineLarge` Bold; Row `spacedBy(24.dp)` of label/value pairs (`labelLarge onSurfaceVariant` / `titleLarge` Medium); top item (`labelLarge` / `titleMedium` / `bodySmall`, `spacedBy(4.dp)`); mini timeline (week bars; month horizontal bars) |
| Loading | skeleton lines (DV §11) |
| Empty | DV §11 "small card empty" |

**Porting notes:** For a to-do app, show "This week: 3h 20m focused", "Tasks done 42 / Avg per day 6", "Top project", and a 7-day completion sparkline.

### 1.8 Bottom fade overlay and scroll restore

**Source:** `P/screens/HomeScreen.kt:148`

- **Bottom fade:** a Box at `BottomCenter`, `fillMaxWidth`, height = the app's main-screen bottom gradient height (it covers the navigation bar and mini player area). Brush: `Brush.verticalGradient(0f to Transparent, 0.2f to Transparent, 0.8f to surfaceContainerLowest, 1f to surfaceContainerLowest)`. Content fades out under the floating bottom chrome.
- **Scroll restore:** the list position is saved when leaving and restored on return. A 1500ms grace window ignores the list's own early scroll events (when items arrive late) so they do not overwrite the saved position.

```kotlin
@Composable
fun BottomFade(modifier: Modifier = Modifier, height: Dp = 140.dp) {
    val end = MaterialTheme.colorScheme.surfaceContainerLowest
    Box(modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(
        0f to Color.Transparent, 0.2f to Color.Transparent, 0.8f to end, 1f to end)))
}
```

The 140dp default is a placeholder. Size it to your bottom chrome plus the navigation bar inset.

### 1.9 Smart-generate sheet (visual parts)

**Source:** `P/components/MixComposerSheet.kt`, `P/components/NeuralMixDesign.kt:433`-`:500`, `P/components/SmartMixHost.kt`

**Use for:** a bottom sheet where the user types a prompt and the app generates a list (AI or "smart" features). In a to-do app: "Plan my day".

| Part | Spec |
|---|---|
| Emblem | 40dp `MaterialShapes.PuffyDiamond`, `primaryContainer`, icon 22dp |
| Prompt field | `TextField`, min height 112dp, shape TL/BL 26dp and TR/BR 8dp (rounded on the leading side). The font size auto-fits from `titleMedium` up to 30sp (binary search, 7 iterations, 0.5sp steps, animated). |
| Send button | width 68dp, beside the field; its inner and outer corners animate from 8/26dp to 34dp (a full pill) while pressed or generating |
| Suggestion chip | pill, height 48, padding 6, `spacedBy(10.dp)`: 36dp polygon icon container (`surfaceContainerHighest`, or `secondary` when selected) with a 20dp icon + `labelLarge` |
| Choice chip | `FilterChip`, corner 16dp when selected vs 28dp; `surfaceContainerHigh` / `secondaryContainer` |
| Refine row | 44dp `Cookie4Sided` in `tertiaryContainer` with a `Tune` icon; value pills `secondaryContainer`, 14dp icons, `labelMedium` |
| Preview rows | segmented corners (outer 24, inner 8), `surfaceContainer`, padding 12, art 52dp corner 14 |
| Thinking state | DV §9.9 mesh plus morphing bubbles (shapes spring with damping 0.6 / stiffness 200; turns with 0.9 / 120; stagger 220ms·i + random 0..160ms) over a 10dp dot lattice (radius 0.65dp, light @ 0.15) |
| Primary action | the smart button (DV §9.9 "Smart button") |
| Action bar | 64dp pill, `secondaryContainer`, shadow 6dp: 48dp edit button, "Save" button `secondary`, and an 80dp FAB whose corner goes 20 to 40dp when pressed, with a 10dp glow shadow in the mesh light colors |
| Card expansion | `MaterialTheme.motionScheme.slowSpatialSpec()` |
| After save | snackbar "Updated" with an "Undo" action, `SnackbarDuration.Long` |

### 1.10 Detail screen with parallax header (featured list)

**Source:** `P/screens/DailyMixScreen.kt:105`, `:398` (`ExpressiveDailyMixHeader`)

**Anatomy**
```
[←]                                      back: FilledIconButton surface/onSurface
     ╱▢╲   ▢   ╱▢╲                       3 arts 180/220/180, rot -15/0/15, overlap -80dp
                                         gradient fades into surface
 Daily Mix                        [ ✺ ]  title 44sp; LargeExtendedFAB star(8, 0.05)
 25 songs • 1h 32m
 [ ▶ Play          ][      ⤮ Shuffle ]   76dp row, corners 60 outer / 14 inner
 ╭ row ─────────────────────────────╮    segmented list, padding h16, spacedBy 4
```

| Part | Value |
|---|---|
| Background | `Brush.verticalGradient(primary @ 0.25, surface @ 0.5, surface, endY = 1200f)` |
| Header | height 340dp; `graphicsLayer { translationY = scrollOffset * 0.5f; alpha = 1 - scrollOffset / 600f }` (parallax) |
| Art fan | `Row(spacedBy((-80).dp))`: sizes 180 / 220 / 180dp, `rotationZ` -15 / 0 / 15, each clipped to a varied shape with base corner 30dp |
| Overlay | `Brush.verticalGradient(surface @ 0.1, Transparent, surface @ 0.5, surface @ 0.9, surface, endY = 900f)` |
| Bottom row | padding h22; title gflex wght 436, wdth 102, ROND 100, `FontWeight(760)`, 44sp; caption "N items • duration" `bodyMedium @ 0.8`; `LargeExtendedFloatingActionButton(shape = RoundedStarShape(8, 0.05))` with a 20dp icon |
| Play row | height 76dp, padding h20 v8, `spacedBy(8.dp)`; `Button` (Play) shape start corners 60dp, end corners 14dp; `FilledTonalButton` (Shuffle) mirrored; each `weight(1f)` |
| List | `getSegmentedItemShape(index, count)` rows, padding h16, `spacedBy(4.dp)` |
| Back | `FilledIconButton(surface / onSurface)`, `statusBarsPadding()`, start 10, top 8 |
| Edge fades | bottom 80dp: Transparent -> `surfaceContainerLowest @ 0.5` -> `surfaceContainerLowest`; top 50dp: `surfaceContainerLowest @ 0.5` -> Transparent |

```kotlin
@Composable
fun ParallaxHeader(scrollOffsetPx: () -> Float, images: List<Any?>, title: String, caption: String, onFab: () -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth().height(340.dp).graphicsLayer {
        val o = scrollOffsetPx(); translationY = o * 0.5f; alpha = (1f - o / 600f).coerceIn(0f, 1f)
    }) {
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy((-80).dp),
            verticalAlignment = Alignment.CenterVertically) {
            listOf(180.dp to -15f, 220.dp to 0f, 180.dp to 15f).forEachIndexed { i, (size, rot) ->
                images.getOrNull(i)?.let {
                    AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size)
                        .graphicsLayer { rotationZ = rot }.clip(RoundedCornerShape(30.dp)))
                }
            }
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            listOf(surface.copy(alpha = 0.1f), Color.Transparent, surface.copy(alpha = 0.5f), surface.copy(alpha = 0.9f), surface),
            endY = 900f)))
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 44.sp, fontWeight = FontWeight(760), fontFamily = rememberFlexFont(436, 102f))
                Text(caption, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f))
            }
            LargeExtendedFloatingActionButton(onClick = onFab, shape = RoundedStarShape(8, 0.05)) {
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun SplitActionRow(onPrimary: () -> Unit, onSecondary: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(76.dp).padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onPrimary, Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(
            topStart = 60.dp, bottomStart = 60.dp, topEnd = 14.dp, bottomEnd = 14.dp)) {
            Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Play")
        }
        FilledTonalButton(onSecondary, Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(
            topStart = 14.dp, bottomStart = 14.dp, topEnd = 60.dp, bottomEnd = 60.dp)) {
            Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(8.dp)); Text("Shuffle")
        }
    }
}
```

**Porting notes:** For a to-do app this is the project detail screen. Use cover images or tinted shapes in the fan, "Start" and "Sort" in the split row, and the segmented list for tasks.

### 1.11 History screen (range chips + grouped list)

**Source:** `P/screens/RecentlyPlayedScreen.kt:105`, `:378` (header), `:471` (actions), `:528` (divider), `:613` (empty)

| Part | Value |
|---|---|
| Background | `verticalGradient(secondary @ 0.24, surface @ 0.55, surface, endY = 1200f)` |
| Header | height 190dp; parallax factor 0.36; alpha `1 - offset / 520`; gradient `secondary @ 0.24, primary @ 0.10, surface @ 0.95, surface` (endY 780); title gflex wght 560, wdth 122, GRAD 40, ROND 100; 34sp / 38sp; letterSpacing -0.4sp; aligned to the bottom, padding h16 v10 |
| Range chips | DV §5.1, directly under the header |
| Actions row | height 52dp; two buttons with mirrored corners 52 / 14 (as in §1.10) |
| Groups | DV §9.10 timestamp dividers between groups |
| Empty | `SmoothShape(26.dp)`, `surfaceContainerLow`, padding 20; title `titleMedium` SemiBold + `bodyMedium` |

**Porting notes:** For a to-do app this is the "Completed" or "Activity log" screen.

---

## 2. Search

### 2.1 Screen skeleton

**Source:** `P/screens/SearchScreen.kt:180`

**Layout**
```
┌──────────────────────────────────────────┐
│ ╭ 🔍 Search...                 (x) ╮ [⚙] │ search row: padding start/end 24, top = status + 12
├──────────────────────────────────────────┤
│ BROWSE MODE (query blank)                │
│  (⟲ jazz x) (⟲ lofi x) ...               │ recent-search chips
│  Browse by genre              [▦]        │ category grid header
│  ╭ tile ╮ ╭ tile ╮                       │ DV §8, 2/3/4 columns
├──────────── or ──────────────────────────┤
│ RESULTS MODE                             │
│  [✓ All] [Songs] [Albums] [Artists] ...  │ filter chips
│  Songs                                   │ section header
│  ╭ result card ╮                         │
└──────────────────────────────────────────┘
```

| Part | Value |
|---|---|
| Root | Column `fillMaxSize`, background `surfaceContainerLowest` |
| Search row | `Row`, padding start 24, top = status bar + 12, end 24, `spacedBy(12.dp)`, center vertically |
| Mode switch | `AnimatedContent(targetState = query.isBlank())` (§2.3) |
| Browse mode | recent chips (top padding 8) -> optional selection action row -> category grid (top padding 12); selection count pill floats at `TopCenter`, top padding 16 |
| Results mode | `Column(padding(horizontal = 16.dp))`: recent chips (no horizontal padding) -> a header that holds either the filter chips or the selection actions (a custom `Layout` reserves the taller of the two, so the list does not jump) -> `Crossfade(190ms)` between the empty state and the results list |

```kotlin
@Composable
fun SearchScreen(state: SearchState, onQuery: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
        SearchBarRow(state.query, onQuery)                                   // §2.2
        AnimatedContent(
            targetState = state.query.isBlank(),
            transitionSpec = { searchModeTransition(isBrowse = targetState) }, // §2.3
            label = "searchMode",
        ) { browse ->
            if (browse) {
                Column {
                    RecentSearchChips(state.recents, Modifier.padding(top = 8.dp))
                    CategoryGrid(state.categories, Modifier.padding(top = 12.dp))   // DV §8
                }
            } else {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    RecentSearchChips(state.matchingRecents)
                    FilterChipRow(state.filters, state.selectedFilter)              // DV §5.5
                    Crossfade(state.results.isEmpty(), animationSpec = tween(190), label = "") { empty ->
                        if (empty) EmptyResults(state.query) else ResultsList(state.results)
                    }
                }
            }
        }
    }
}
```

### 2.2 Search bar row

**Source:** `P/screens/SearchScreen.kt:180`

| Part | Value |
|---|---|
| Bar | M3 `DockedSearchBar`, `clip(RoundedCornerShape(28.dp))`, `weight(1f)` |
| Bar colors | container `primaryContainer @ 0.3`; divider `primary @ 0.2` |
| Input colors | text `onSurface` (unfocused `onSurface @ 0.8`); transparent containers; cursor `primary` |
| Placeholder | `bodyLarge`, `primary` |
| Leading | `Search` icon 24dp `primary` |
| Trailing clear | 48dp `CircleShape` button, `primaryContainer @ 0.2` background, `Close` icon `primary`; only when the query is not empty |
| Side button | `FilledIconButton` (settings), `primaryContainer`, bottom padding 2 |

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchBarRow(query: String, onQuery: (String) -> Unit, onSettings: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp,
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        DockedSearchBar(
            inputField = {
                SearchBarDefaults.InputField(
                    query = query, onQueryChange = onQuery, onSearch = {}, expanded = false, onExpandedChange = {},
                    placeholder = { Text("Search", style = MaterialTheme.typography.bodyLarge, color = c.primary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(24.dp), tint = c.primary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { onQuery("") },
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(c.primaryContainer.copy(alpha = 0.2f))) {
                            Icon(Icons.Rounded.Close, null, tint = c.primary)
                        }
                    },
                    colors = SearchBarDefaults.inputFieldColors(focusedTextColor = c.onSurface,
                        unfocusedTextColor = c.onSurface.copy(alpha = 0.8f), cursorColor = c.primary),
                )
            },
            expanded = false, onExpandedChange = {},
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(28.dp)),
            colors = SearchBarDefaults.colors(containerColor = c.primaryContainer.copy(alpha = 0.3f),
                dividerColor = c.primary.copy(alpha = 0.2f)),
        ) {}
        FilledIconButton(onClick = onSettings, modifier = Modifier.padding(bottom = 2.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = c.primaryContainer)) {
            Icon(Icons.Rounded.Tune, null)
        }
    }
}
```

### 2.3 Browse and results transition

| Direction | Enter | Exit |
|---|---|---|
| Any | `fadeIn(tween(320, delayMillis = 70)) + slideInVertically(tween(320)) { ∓ h / 10 }` | `fadeOut(tween(220)) + slideOutVertically(tween(220)) { ± h / 12 }` |
| Size | `SizeTransform(clip = false)` | |

The new content slides in from one tenth of its height, and the old content leaves by one twelfth in the opposite direction. Going to results slides down; going back to browse slides up.

```kotlin
fun AnimatedContentTransitionScope<Boolean>.searchModeTransition(isBrowse: Boolean): ContentTransform {
    val sign = if (isBrowse) -1 else 1
    return (fadeIn(tween(320, delayMillis = 70)) + slideInVertically(tween(320)) { sign * it / 10 }) togetherWith
        (fadeOut(tween(220)) + slideOutVertically(tween(220)) { -sign * it / 12 }) using SizeTransform(clip = false)
}
```

### 2.4 Recent-search chips

**Source:** `P/youtube/YouTubeComponents.kt:279` (`YtRecentSearches`)

| Part | Value |
|---|---|
| Row | `LazyRow(spacedBy(8.dp))`, contentPadding h16 v6 |
| Chip | `InputChip(shape = CircleShape)`: leading `History` 18dp, label = the query, trailing `Close` 18dp (removes it from history) |
| Count | the 10 most recent when the query is empty; up to 6 prefix matches while typing |

### 2.5 Results list and result cards

**Source:** `P/screens/SearchScreen.kt:180` (list); result-card composables in the same file

| Part | Value |
|---|---|
| List | `LazyColumn`, `clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))`; contentPadding top 8, bottom = MiniPlayerHeight + system bar + 94dp (or the IME height while the keyboard is open) |
| Section order | Songs, Albums, Artists, Playlists (only non-empty ones); headers per DV §2.3 |
| Item spacing | every item has bottom padding 12 |
| Filters | All, Songs, Albums, Artists, Playlists, Lyrics, Web (DV §5.5) |

**Result card (album / person / collection)**
```
╭──────────────────────────────────────────╮ SmoothShape 26, surfaceContainerLow, padding 12
│ [56dp art]  Title (titleMedium Bold)  (▶) │ 40dp circle play button
│             Subtitle (bodySmall)          │
╰──────────────────────────────────────────╯
```

| Part | Value |
|---|---|
| Card | `SmoothShape(26.dp)`, `surfaceContainerLow`, padding 12, Row center |
| Art | 56dp: album = clipped to the card shape; person = an expressive polygon avatar shape; collection = a cover collage; spacer 12 |
| Text | title `titleMedium` Bold, 1 line; subtitle `bodySmall onSurfaceVariant`, 1 line |
| Play | `FilledIconButton`, 40dp `CircleShape`, icon 24dp; container `secondary @ 0.8` (album), `tertiary @ 0.8` (person), `primary @ 0.8` (collection) |

**Plain row (song)**: `YtSongRow` style (`P/youtube/YouTubeComponents.kt:184`). `clip(RoundedCornerShape(16.dp))`, padding h16 v8, thumb 52dp corner 12. Title `bodyLarge` (`primary` when current), subtitle `bodyMedium onSurfaceVariant` "artist • album", trailing `MoreVert` button.

```kotlin
@Composable
fun ResultCard(image: Any?, imageShape: Shape, title: String, subtitle: String, playContainer: Color,
    selected: Boolean = false, badge: String? = null, onClick: () -> Unit, onPlay: () -> Unit) {
    val shape = SmoothShape(26.dp)
    val scale by animateFloatAsState(if (selected) 0.98f else 1f, tween(200), label = "")
    val border by animateDpAsState(if (selected) 2.dp else 0.dp, tween(200), label = "")
    Box(Modifier.padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().scale(scale)
            .then(if (selected) Modifier.border(border, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLow).clickable(onClick = onClick).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(image, null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp).clip(imageShape))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            FilledIconButton(onClick = onPlay, modifier = Modifier.size(40.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = playContainer.copy(alpha = 0.8f))) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(24.dp))
            }
        }
        if (badge != null) {
            Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Text(badge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}
```

### 2.6 Multi-select on results and tiles

| Element | Selected state |
|---|---|
| Result card | scale 0.98 + 2dp `primary` border (`tween(200)`); badge 24dp `primary` circle at `TopEnd` (padding 8) holding the selection order number or a check, `labelSmall` Bold `onPrimary` |
| Category tile | scale 0.98 + 2.5dp border; full overlay `primary @ 0.4` with the order number (`titleMedium` Bold) or a `CheckCircle` 28dp (DV §8) |
| Count pill | floats at `TopCenter` with top padding 16 while selecting |
| Action row | replaces the filter chips in the results header (same reserved height) |

Long-press starts selection. In selection mode, a tap toggles the item instead of opening it.

### 2.7 History row and empty results

**Source:** `P/screens/SearchScreen.kt:1108` (`SearchHistoryListItem`), `:1148` (`EmptySearchResults`)

| Part | Value |
|---|---|
| History row | Row padding h8 v12: `History` 20dp, spacer 12, query `bodyLarge` `weight(1f)`, `DeleteForever` icon `onSurfaceVariant @ 0.7` |
| Empty results | DV §11 "Search empty" |

### 2.8 Pill search top bar (alternative)

**Source:** `P/screens/AudioBookmarksScreen.kt:1104` (`BookmarkKeepSearchTopBar`)

**Use for:** a notes-style list (in a to-do app, the tasks list) with search always visible in the top bar.

| Part | Value (lerped by `f` = how far the list has scrolled, 0..1) |
|---|---|
| Bar surface | color `lerp(background @ 0.82, surfaceContainerHigh, f)`; tonalElevation 0 -> 4dp; shadowElevation 0 -> 2dp |
| Row | padding start 14, top = status bar, end 14, bottom 10, `spacedBy(8.dp)` |
| Back | `FilledIconButton` 42dp, `surfaceContainerLow` |
| Pill | `Surface(weight 1, height 56dp, shape = SmoothShape(28.dp), color = lerp(surfaceContainerLow @ 0.82, surfaceContainerHighest, f))`, padding h16, `spacedBy(8.dp)`: `Search` 22dp `onSurfaceVariant` + `BasicTextField` (`bodyLarge`, lineHeight 20sp, cursor `primary`, IME action Search clears focus) |

---

## 3. Insights (stats) screen

### 3.1 Screen skeleton with collapsing header

**Source:** `P/screens/StatsScreen.kt:186`, `P/components/CollapsibleCommonTopBar.kt:32`, `P/screens/StatsScreen.kt:788` (`RangeTabsHeader`)

**Layout**
```
┌──────────────────────────────────────────┐
│ [←]                               [⟳]    │ collapsible header: 176dp -> 62dp + status bar
│ Listening stats                          │ (title scales 1.2 -> 0.8)
│ (Today) (Week) (Month) (Year) (All)      │ pill tabs, 62dp (DV §5.2)
├──────────────────────────────────────────┤
│ ╭ recap entry card ╮                     │ 20dp gutter, 20dp spacing
│ ╭ hero ╮ ╭ hero ╮                        │ DV §4.1
│ Timeline  ...                            │ §3.3
│ Heavy rotation ...                       │ §3.4
│ Habits (bento)                           │ DV §4.2
│ Variety                                  │ §3.5
└──────────────────────────────────────────┘
```

| Part | Value |
|---|---|
| Header height | min `62dp + status bar`, max 176dp; driven by a `NestedScrollConnection` |
| Settle | when scrolling stops, animate with `spring(stiffness = Spring.StiffnessMedium)` to fully open or fully collapsed (threshold = the midpoint) |
| Header background | `surfaceContainerHigh` at alpha `clamp(collapse * 2, 0, 1)`; the status bar color follows it |
| Back button | `FilledIconButton(surfaceContainerLow / onSurface)`, `TopStart`, padding start 12, top 4 |
| Title | `headlineMedium`; scales from 1.2 (expanded) to 0.8 (collapsed); start padding 20 -> 68dp; container height 88 -> 56dp |
| Action | `FilledIconButton` (Refresh), `surfaceContainerLow`, end padding 12 |
| Tabs | DV §5.2 below the header, height 62dp |
| List | `LazyColumn`, contentPadding top = header height + 62dp + 20dp; `spacedBy(20.dp)`; horizontal gutter 20dp |
| Pull to refresh | `PullToRefreshBox` with `PullToRefreshDefaults.LoadingIndicator`, placed below the tabs; refreshing lasts **at least 3500ms** |

```kotlin
@Composable
fun rememberCollapsingHeader(minPx: Float, maxPx: Float): Pair<MutableFloatState, NestedScrollConnection> {
    val height = remember { mutableFloatStateOf(maxPx) }
    val conn = remember(minPx, maxPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0) return Offset.Zero                    // only collapse on scroll up here
                val new = (height.floatValue + available.y).coerceIn(minPx, maxPx)
                val used = new - height.floatValue; height.floatValue = new
                return Offset(0f, used)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0) return Offset.Zero                    // expand only after the list hits the top
                val new = (height.floatValue + available.y).coerceIn(minPx, maxPx)
                val used = new - height.floatValue; height.floatValue = new
                return Offset(0f, used)
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val target = if (height.floatValue < (minPx + maxPx) / 2) minPx else maxPx
                animate(height.floatValue, target, animationSpec = spring(stiffness = Spring.StiffnessMedium)) { v, _ -> height.floatValue = v }
                return super.onPostFling(consumed, available)
            }
        }
    }
    return height to conn
}

@Composable
fun InsightsScreen(sections: LazyListScope.() -> Unit, onBack: () -> Unit, onRefresh: () -> Unit) {
    val density = LocalDensity.current
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val minPx = with(density) { (62.dp + status).toPx() }; val maxPx = with(density) { 176.dp.toPx() }
    val (height, conn) = rememberCollapsingHeader(minPx, maxPx)
    val collapse = ((maxPx - height.floatValue) / (maxPx - minPx)).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize().nestedScroll(conn)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp,
                top = with(density) { height.floatValue.toDp() } + 62.dp + 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = sections,
        )
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = (collapse * 2).coerceIn(0f, 1f)))) {
            Box(Modifier.fillMaxWidth().height(with(density) { height.floatValue.toDp() })) {
                FilledIconButton(onBack, Modifier.statusBarsPadding().padding(start = 12.dp, top = 4.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                }
                Text("Insights", style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.align(Alignment.BottomStart)
                        .padding(start = lerp(20.dp, 68.dp, collapse), bottom = 12.dp)
                        .graphicsLayer { val s = lerp(1.2f, 0.8f, collapse); scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 1f) })
            }
            BouncingPillTabRow(listOf("Today", "Week", "Month", "Year", "All"), 1, {})   // DV §5.2
        }
    }
}
```

The `NestedScrollConnection` above is a simplified version (collapse first on scroll up; expand only once the list is at the top), and the title positioning is approximate. The real top bar also compresses the title's font width (`wdth` 100 -> 78) when the title is long; see `../foundations/typography.md` §5.

### 3.2 Section order and spacing

| # | Section | Component |
|---|---|---|
| 1 | Recap entry card (seasonal) | §4.6 |
| 2 | Empty state (no data for the range) or the hero row | DV §11 card empty state / DV §4.1 x 2 |
| 3 | Timeline | §3.3 |
| 4 | Heavy rotation (leaderboard) | §3.4 |
| 5 | Habits | DV §2.2 header + DV §4.2 bento |
| 6 | Variety | §3.5 |

Each section is a `Column(spacedBy(12-16.dp))` that starts with an insights section header (DV §2.2). Sections are 20dp apart.

### 3.3 Timeline section

**Source:** `P/screens/StatsScreen.kt:1200` (`ListeningTimelineSection`)

```
Listening timeline                         <- 24sp gflex 570 title
(Time) (Plays) (Avg session)               <- metric toggles (DV §5.4)
╭──────────────────────────────────────────╮ corner 28, range-tinted container
│ Weekly rhythm                 [ Time ]   │ titleSmall SemiBold / bodySmall; badge
│  ▂   ▅   █   ▃   ▁   ▆   ▄               │ DV §6.1, spec by range
│ Mon Tue Wed Thu Fri Sat Sun              │
╰──────────────────────────────────────────╯
```

The card padding, colors and chart spec table are in DV §6.1. When the range changes, the card content crossfades.

### 3.4 Leaderboard section

**Source:** `P/screens/StatsScreen.kt:1885` (`HeavyRotationSection`)

```
Heavy rotation                              <- DV §2.2
[ Tracks ][ ARTISTS ][ Albums ][ Genres ]   <- DV §5.3
╭ #1 spotlight card ──────────────────────╮ <- DV §6.8
╭ 2  row with meter ──────────────────────╮ <- DV §6.7, segmented shapes
╭ 3  ...                                  │
╰ 5  ...                                  ╯
```

| Part | Value |
|---|---|
| Column | `spacedBy(14.dp)` |
| Swap | `AnimatedContent(dimension)`: `fadeIn(tween(220, 60)) + scaleIn(0.96f, spring(stiffness = MediumLow))` togetherWith `fadeOut(tween(90))` |
| Entries | at most 5: the leader in the spotlight card, the rest as rank rows with `fractionOfLeader = entry.value / leader.value` |
| Tab icons | Tracks `MusicNote`, Artists `Person`, Albums `Album`, Genres `Category` (outlined) |

### 3.5 Variety section

**Source:** `P/screens/StatsScreen.kt:2376` (`ListeningVarietyCard`)

The split is computed as `top1 = durations[0]`, `top2_3 = durations[1] + durations[2]`, `others = total - top1 - top2_3`. Slices with zero duration are dropped. The legend and capsule bar are in DV §6.6. The two metric pills show "top-3 share %" (`primaryContainer`) and "average per item" (`tertiaryContainer`, one decimal).

**Porting notes:** For a to-do app: "Top project vs next two vs everything else" share of completed tasks.

---

## 4. Recap story

### 4.1 Story container

**Source:** `P/recap/RecapScreen.kt:141` (`RecapScreen`), `:207` (`RecapStory`), `:450` (`RecapChrome`)

**Use for:** a full-screen, auto-advancing set of slides (year in review, onboarding tour, weekly summary).

**Layout**
```
┌──────────────────────────────────────────┐ page background = palette.background
│ ████ ████ ██── ──── ──── ────            │ progress (DV §7.1), start 16 / end 8 / top 8
│                          [⇪] [❚❚] [x]    │ IconButtons tinted palette.content
│                                          │
│        (slide content, centered,         │ RecapSlideColumn: max width 560dp,
│         28dp gutters, scrollable         │ gutter 28dp, top = safe top + 72dp,
│         when it does not fit)            │ bottom = safe bottom + 24dp
│                                          │
│ <- tap 30%  |     tap 70% ->             │ tap zones
└──────────────────────────────────────────┘
```

| Behavior | Spec |
|---|---|
| Pager | `HorizontalPager`, key = slide key, `beyondViewportPageCount = 0` |
| Background | drawn behind the pager: `lerp(bg(from), bg(to), position - from)` where `position = currentPage + offsetFraction`, so colors blend while swiping |
| Auto-advance | each slide lasts 7000ms (`tween(remaining, LinearEasing)`, run with motion scale 1 so the system animation scale does not change it); at the end it calls `animateScrollToPage(page + 1)` |
| Pauses when | a finger is down (hold), the user paused, the lifecycle is below RESUMED, the pager or the slide is scrolling, or a quiz slide is unanswered |
| Disabled when | the animator duration scale is 0, or touch exploration (TalkBack) is on. Progress then snaps to full and the pause button is hidden. |
| Taps | `detectTapGestures`: press = hold; tap in the start 30% = previous, otherwise next (mirrored in RTL); haptic `SegmentTick` |
| Accessibility | custom actions "Next slide" and "Previous slide" on the pager |
| Chrome tint | `animateColorAsState(palette.content)`; system bar icons switch to dark when `background.luminance() > 0.5` |
| Share a card | each page records into a `GraphicsLayer` (`drawWithContent { layer.record { drawContent() }; drawLayer(layer) }`), so the current page can be exported as a bitmap. The exported card gets a brand line (15dp text at gutter 28dp, baseline at safe top + 40dp) in the page ink color. |
| Quiz answer | haptic `Confirm` |

```kotlin
@Composable
fun StoryPager(slides: List<Slide>, palettes: List<StoryPalette>, onClose: () -> Unit) {
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var held by remember { mutableStateOf(false) }
    var paused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collectLatest { page ->
            progress.snapTo(0f)
            snapshotFlow { held || paused || pager.isScrollInProgress }.distinctUntilChanged().collectLatest { blocked ->
                if (blocked) return@collectLatest
                val remaining = ((1f - progress.value) * 7000).roundToInt()
                if (remaining > 0) progress.animateTo(1f, tween(remaining, easing = LinearEasing))
                if (page < slides.lastIndex) scope.launch { pager.animateScrollToPage(page + 1) }
            }
        }
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(Modifier.fillMaxSize().drawBehind {
        val pos = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, slides.lastIndex.toFloat())
        val from = pos.toInt(); val to = (from + 1).coerceAtMost(slides.lastIndex)
        drawRect(lerp(palettes[from % palettes.size].background, palettes[to % palettes.size].background, pos - from))
    }) {
        HorizontalPager(pager, Modifier.fillMaxSize().pointerInput(rtl) {
            detectTapGestures(
                onPress = { held = true; tryAwaitRelease(); held = false },
                onTap = { o ->
                    val start = if (rtl) o.x > size.width * 0.7f else o.x < size.width * 0.3f
                    val target = pager.targetPage + if (start) -1 else 1
                    if (target in slides.indices) scope.launch { pager.animateScrollToPage(target) }
                },
            )
        }) { page ->
            val reveal = remember { Animatable(0f) }
            LaunchedEffect(pager.currentPage == page) {
                if (pager.currentPage == page) reveal.animateTo(1f, tween(1500, easing = LinearEasing))
            }
            SlideContent(slides[page], palettes[page % palettes.size], reveal = { reveal.value })
        }
        val tint by animateColorAsState(palettes[pager.currentPage % palettes.size].content, label = "")
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp)) {
            StoryProgressBar(slides.size, { pager.settledPage }, { progress.value }, { tint },
                Modifier.padding(end = 8.dp))                                  // DV §7.1
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                val colors = IconButtonDefaults.iconButtonColors(contentColor = tint)
                IconButton({ paused = !paused }, colors = colors) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null)
                }
                IconButton(onClose, colors = colors) { Icon(Icons.Rounded.Close, null) }
            }
        }
    }
}
```

### 4.2 Page palettes

**Source:** `P/recap/RecapComponents.kt:121`-`:181`, `P/recap/RecapPersona.kt:285`

Story pages use a **fixed loud palette**, not the theme. A shared card then looks the same on every phone, like a printed poster. Each palette has `background`, `content` (ink), `accent` (hero element) and `onAccent`.

Base colors: Ink `#14101C`, Paper `#FFFFFF`, ElectricViolet `#5B2EFF`, Lime `#C8FF3D`, HotPink `#FF4FA3`, Sunshine `#FFE14D`, Tangerine `#FF7A1A`, Mint `#2EE6B0`, Sky `#3DB8FF`, Midnight `#16112B`.

| # | Background | Content | Accent | On accent |
|---|---|---|---|---|
| 0 | ElectricViolet | Paper | Lime | Ink |
| 1 | Lime | Ink | Ink | Lime |
| 2 | HotPink | Ink | Ink | HotPink |
| 3 | Midnight | Paper | Mint | Ink |
| 4 | Tangerine | Ink | Ink | Tangerine |
| 5 | Mint | Ink | Midnight | Mint |
| 6 | Sunshine | Ink | Ink | Sunshine |
| 7 | Sky | Ink | Midnight | Sky |
| Summary | Ink | Paper | HotPink | Ink |

Pages cycle through 0 to 7 in order. Two exceptions: the closing summary page always uses the Summary row, and the persona page uses a time-of-day palette:

| Time | Background | Content | Accent | On accent |
|---|---|---|---|---|
| Early bird | `#FFF0D6` | `#2A1A08` | `#FF8A3D` | `#2A1A08` |
| Daytime | `#D8ECFF` | `#0B1B33` | `#2F6BFF` | `#FFFFFF` |
| Evening | `#2B1433` | `#FFEDE6` | `#FF7E6B` | `#2B1433` |
| Night owl | `#100C24` | `#F1ECFF` | `#A48BFF` | `#100C24` |

No page mixes two loud colors that fight; each loud page pairs with ink or white and one pop color.

### 4.3 Reveal choreography

**Source:** `P/recap/RecapComponents.kt:98`-`:227`

When a page becomes current, a `reveal` value animates from 0 to 1 over **1500ms linear**. Each element uses `Modifier.reveal(progress, order)` (DV §6.10): it fades in and rises 32dp, starting at `order * 0.08` and taking 0.42 of the progress, eased with emphasized-decelerate `(0.05, 0.7, 0.1, 1)`. The reveal value is only read in `graphicsLayer` or draw lambdas, so a revealing page never recomposes.

Typical orders: kicker 0, hero 1, unit or subtitle 2 to 3, body 3, stat row 4, extra 5 to 6.

**Story typography**

| Role | Spec |
|---|---|
| Kicker | `titleMedium`, flex 640/112, ink @ 0.82 |
| Headline | `BasicText`, flex 820/116 (weight configurable 820 to 950), 44sp max / 24sp min, lineHeight 1.08x, letterSpacing -0.4sp, `StepBased(min, max, 2.sp)`, 2 lines |
| Body | `titleMedium`, flex 480/104, ink @ 0.9 |
| Count-up | DV §6.10 (flex 940/122, 96 -> 40sp) |
| Unit under a number | `headlineMedium`, flex 720/114 |

### 4.4 Slide catalog

**Source:** `P/recap/RecapSlides.kt`, `P/recap/RecapQuiz.kt`, `P/recap/RecapPersona.kt:49`

| Slide | Layout (top to bottom) |
|---|---|
| Intro (`:149`) | centered: kicker; box `fillMaxWidth(0.86).widthIn(max 340).aspectRatio(1)` holding a morph blob (DV §9.5, accent) with the year as a headline in onAccent (104 -> 48sp, weight 950, 1 line); the box scales 0.6 -> 1 while revealing; spacer 28; headline; spacer 12; body; spacer 36; hint pill (`CircleShape`, ink @ 0.12, padding h16 v8: `labelLarge` flex 620/106 + ArrowForward 18dp) |
| Total minutes (`:233`) | rotating backdrop (DV §9.6, Cookie12, accent @ 0.18, BottomEnd offset 120/100); kicker; spacer 8; count-up (full width); unit text; spacer 24; equivalent body ("That's 3 days"); spacer 28; Row of two stat tiles `spacedBy(12.dp)` (DV §4.4); optional full-width source-split tile |
| Months (`:342`) | kicker, headline, Canvas month bars (DV §6.4) with labels, peak called out |
| Clock (`:467`) | radial clock (DV §6.5) with the personality title and description |
| Dedication / genres / decade / albums / artists | kicker; hero artwork; headline; chips; ranked list |
| Top song (`:1146`) | kicker; 250 x 200 box: vinyl disc 180dp `CenterEnd` (slides out toward the sleeve, spins 6s) + cover 200dp `RoundedCornerShape(26.dp)` `CenterStart`; spacer 24; headline (40sp, weight 860); artist body; spacer 10; `FlowRow` of story chips; ranked list; spacer 16; body "N unique songs" |
| Ranked list (`:1281`) | spacer 22; Column `spacedBy(6.dp)` of rank rows: `RoundedCornerShape(18.dp)`, ink @ 0.08, padding h12 v8, `spacedBy(12.dp)`; rank `titleMedium` flex 820/110 `widthIn(min 18)`; 40dp art; title `titleSmall` flex 660/104; subtitle `bodySmall @ 0.75`; trailing `labelLarge` flex 680/104 @ 0.85 |
| Quiz (`RecapQuiz.kt:63`) | question headline; option rows: `RoundedCornerShape(24.dp)`, padding h12 v10, `spacedBy(12.dp)`, 48dp art (circle for people, corner 12 otherwise; none for number questions), `titleMedium` flex 760/108 + `bodySmall @ 0.75`. States: open (ink @ 0.1), right (accent, onAccent ink, scale 1.05 with `spring(HighBouncy, MediumLow)`, Check icon), wrong pick (ink @ 0.28, Close icon), other (alpha 0.45). Auto-advance waits for an answer. |
| Taste (`RecapQuiz.kt:263`) | sticker (DV §9.11), headline, description, segmented score meter (DV §6.9) |
| Persona (`RecapPersona.kt:49`) | orbit emblem (DV §9.8), persona name, "N of M" type number, trait chips |
| Summary (`RecapSummary.kt:54`) | §4.5 |

### 4.5 Summary (share) card

**Source:** `P/recap/RecapSummary.kt:54` (slide), `:148` (card), `:330` (cell)

```
SUMMARY KICKER (centered)
┌─ page-colored frame, padding 12 (this is what gets exported) ─┐
│╭──────────────────────────────────────────────────────╮       │
││ ✺ YOUR YEAR IN MUSIC                                 │ accent card, corner 32, padding 20
││ My 2026 recap                                        │ headline 30 -> 20sp, weight 880
││ Minutes listened                                     │ labelLarge @0.78
││ 48,213                                               │ headline 52 -> 28sp, weight 950
││ ╭cell╮ ╭cell╮                                        │ 2 x 2 cells, spacedBy 10
││ ╭cell╮ ╭cell╮                                        │
││ ╭ persona strip (ink) ─────────────── 3 of 16 ╮      │
│╰──────────────────────────────────────────────────────╯       │
└───────────────────────────────────────────────────────────────┘
[        ⇪ Share         ]  52dp Button accent / onAccent
[      ▶ Play top songs   ]  52dp FilledTonalButton ink @ 0.14
          ⟲ Replay           TextButton
```

| Part | Value |
|---|---|
| Card | `RoundedCornerShape(32.dp)`, accent, padding 20, `spacedBy(14.dp)`; ink = onAccent |
| Brand row | 28dp `Cookie9Sided` in ink, spacer 10, kicker `labelLarge` flex 680/110 ink @ 0.85 |
| Cell | `RoundedCornerShape(18.dp)`, ink @ 0.1, padding 10, `spacedBy(10.dp)`: optional 40dp art (circle for people, corner 10 otherwise), label `labelMedium @ 0.75` + value `titleSmall` flex 740/104, 2 lines |
| Cells | up to 4 of: top person, top item, top category, top album, style; `chunked(2)`, `weight(1f)` each (a lone cell gets a spacer partner) |
| Persona strip | `RoundedCornerShape(18.dp)`, background ink, padding h12 v10: 52dp emblem (static), label `labelMedium` accent @ 0.8, name `titleMedium` flex 860/110 in accent, trailing "N of M" `labelMedium` flex 760/104 |
| Buttons | Column padding h12, `spacedBy(8.dp)`, each `fillMaxWidth().height(52.dp)`, icon 20dp + spacer 8 |

### 4.6 Entry points

**Source:** `P/recap/RecapEntryCards.kt:55` (`RecapStatsCard`), `:145` (`RecapHomeCard`, see §1.5)

**Insights entry card**

| Part | Value |
|---|---|
| Card | `clip(SmoothShape(28.dp))`, `primaryContainer` |
| Row | clickable, padding start 16, end 16, top 16, bottom 16 (or 8 if a second link follows), `spacedBy(14.dp)` |
| Icon | 56dp expressive hero shape (a Material polygon), `primary`, `AutoAwesome` 26dp `onPrimary` |
| Text | title `titleLarge` flex 760/114, 2 lines; subtitle `bodyMedium @ 0.8` |
| Trailing | 40dp `CircleShape` `primary` with ArrowForward `onPrimary` |
| Secondary link | `TextButton` (content `onPrimaryContainer`), start padding 74dp (lines up with the title), bottom 8: label + spacer 6 + ArrowForward 16dp |

---

## 5. Animated splash

**Source:** `P/splash/PixelPlayerSplash.kt`

**Use for:** a branded launch animation that continues seamlessly from the Android 12+ system splash and then reveals the app through a growing hole.

**Sequence (all in one Canvas with `CompositingStrategy.Offscreen`)**

```
t=0      static: system-splash colors, mark drawn at 288dp (same as the system frame)
         wait until the system splash view is gone (timeout 700ms)
0-420    blend: background splash_bg -> surface; mark color splash_glyph -> onPrimaryContainer (FastOutSlowIn)
0-~600   enter: container blooms in, spring(damping 0.55, stiffness 300) (overshoots)
         settle: mark shrinks to 0.6x, spring(0.8, 320)
170      note beat: the note path lifts and tilts: tween 130 up, then spring(0.3, 380) back
500      emblem beat: whole emblem scales +7%: tween 110, then spring(0.4, 420) back
0-700    morph 0 -> 2 through SoftBurst -> Cookie9 -> Cookie12 (FastOutSlowIn)
700-1180 morph 2 -> 3 (to Circle) + REVEAL: a hole of the container's shape grows from
         0.45x container to 1.05x screen diagonal (BlendMode.Clear), easing (0.3, 0, 0.8, 0.15);
         the emblem swells by 1 + 0.6r and fades over the first 60% of the reveal
end      onFinished()
```

| Layer | Spec |
|---|---|
| Background | `lerp(splashBackground, surface, blend)` |
| Hole | container morph chain, diameter `start + (end - start) * r` (start = 0.45 x container, end = 1.05 x hypot(w, h)), rotation = container rotation, `BlendMode.Clear` |
| Halo | morph chain Cookie12 -> SoftBurst -> Cookie9 -> Circle; diameter = container x 1.24 x enter x emblemScale; rotation `40 - 130 * spin`; color `tertiary @ 0.22 * emblemAlpha * blend` |
| Container | chain SoftBurst -> Cookie9 -> Cookie12 -> Circle; diameter = glyphExtent x unit x 0.6 x 1.85 x enter x emblemScale; rotation `-70 + 160 * spin`; color `primaryContainer @ emblemAlpha` |
| Spin | 0 to 1 over 1180ms, `LinearOutSlowInEasing` |
| Mark | the vector split into body and note paths (group transforms flattened); scale = `(1 + (0.6 - 1) * settle) * emblemScale` about the viewport center; the note gets an extra transform: translate up `noteLift * beat` (12% of the note height), rotate `-12° * beat` and scale `1 + 0.22 * beat` about the note's bottom center |
| emblemScale | `(1 + 0.07 * emblemBeat) * (1 + 0.6 * reveal)` |
| emblemAlpha | `clamp(1 - reveal / 0.6, 0, 1)` |
| Input | consumes all pointer events (the app under it is already live) |

**Morph drawing (shared helper)**
```kotlin
fun DrawScope.drawMorph(chain: List<Morph>, progress: Float, scratch: android.graphics.Path,
    diameter: Float, rotation: Float, color: Color, blendMode: BlendMode = BlendMode.SrcOver) {
    if (diameter <= 0f) return
    val i = progress.toInt().coerceIn(0, chain.lastIndex)
    scratch.rewind(); chain[i].toPath((progress - i).coerceIn(0f, 1f), scratch)
    withTransform({
        translate(center.x, center.y); rotate(rotation, Offset.Zero)
        scale(diameter, diameter, Offset.Zero); translate(-0.5f, -0.5f)
    }) { drawPath(scratch.asComposePath(), color, blendMode = blendMode) }
}
fun morphChain(vararg s: RoundedPolygon) = s.toList().zipWithNext { a, b -> Morph(a, b) }
```

**Skeleton**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MorphRevealSplash(systemSplashGone: Boolean, startBg: Color, onFinished: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val container = remember { morphChain(MaterialShapes.SoftBurst, MaterialShapes.Cookie9Sided, MaterialShapes.Cookie12Sided, MaterialShapes.Circle) }
    val halo = remember { morphChain(MaterialShapes.Cookie12Sided, MaterialShapes.SoftBurst, MaterialShapes.Cookie9Sided, MaterialShapes.Circle) }
    val scratch = remember { android.graphics.Path() }
    val blend = remember { Animatable(0f) }; val enter = remember { Animatable(0f) }
    val spin = remember { Animatable(0f) }; val morph = remember { Animatable(0f) }; val reveal = remember { Animatable(0f) }
    val gone by rememberUpdatedState(systemSplashGone)
    LaunchedEffect(Unit) {
        withTimeoutOrNull(700) { snapshotFlow { gone }.first { it } }
        coroutineScope {
            launch { blend.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
            launch { enter.animateTo(1f, spring(0.55f, 300f)) }
            launch { spin.animateTo(1f, tween(1180, easing = LinearOutSlowInEasing)) }
            launch { morph.animateTo(2f, tween(700, easing = FastOutSlowInEasing)); morph.animateTo(3f, tween(480, easing = FastOutSlowInEasing)) }
            delay(700)
            reveal.animateTo(1f, tween(480, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)))
        }
        onFinished()
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val r = reveal.value; val t = blend.value
        val d = 160.dp.toPx()                                 // container diameter; derive from your mark size
        val emblemAlpha = (1f - r / 0.6f).coerceIn(0f, 1f); val emblemScale = 1f + 0.6f * r
        val rot = -70f + 160f * spin.value
        drawRect(lerp(startBg, scheme.surface, t))
        if (r > 0f) drawMorph(container, morph.value, scratch, d * 0.45f + (hypot(size.width, size.height) * 1.05f - d * 0.45f) * r,
            rot, Color.Black, BlendMode.Clear)
        if (emblemAlpha <= 0f) return@Canvas
        drawMorph(halo, morph.value, scratch, d * 1.24f * enter.value * emblemScale, 40f - 130f * spin.value,
            scheme.tertiary.copy(alpha = 0.22f * emblemAlpha * t))
        drawMorph(container, morph.value, scratch, d * enter.value * emblemScale, rot, scheme.primaryContainer.copy(alpha = emblemAlpha))
        // draw your logo paths here, scaled by emblemScale, tinted lerp(startGlyph, onPrimaryContainer, t) @ emblemAlpha
    }
}
```

**Porting notes:** The `Clear` hole only works in an offscreen layer. Keep `CompositingStrategy.Offscreen`. To match the system splash frame exactly, draw the icon at 288dp (the 108dp adaptive canvas scaled by the system with no icon background). For a to-do app, split a checkmark logo into "box" and "tick" paths; the tick plays the note's beat.

---

## 6. Porting map: to-do app

| App screen | Source pattern | Components |
|---|---|---|
| Today dashboard | §1.1 Home | hero §1.3 ("Today" + Start focus FAB), promo §1.5 (weekly review), featured card §1.6 ("Up next"), pill rows DV §3.2 ("Recently completed"), carousel DV §3.1 ("Projects"), summary §1.7 |
| Project detail | §1.10 | parallax header, split action row, segmented task list |
| Activity log | §1.11 | range chips DV §5.1, timestamp dividers DV §9.10 |
| Search | §2 | search bar §2.2, recent chips §2.4, filter chips DV §5.5 (All / Tasks / Notes / Projects), result cards §2.5, project tiles DV §8 |
| Insights | §3 | hero vitals DV §4.1 (focus time / tasks done), bar chart DV §6.1 (completions per day), leaderboard §3.4 (Projects / Tags / Priorities), bento DV §4.2 (streak, avg session, longest focus, tasks per day), share bar DV §6.6 |
| Year / week in review | §4 | story pager, palettes, count-up, radial clock ("when you get things done"), summary share card |
| Settings / diagnostics | DV §10 | capability cards, finding rows, readouts |
| Launch | §5 | morph-reveal splash |

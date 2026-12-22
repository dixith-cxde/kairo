# Collection screens and detail screens

Almost every screen in the app is one of two kinds:

- **Collection screen.** A tabbed overview of many items of several kinds, with list/grid switching, sort, filter, multi-select and pull-to-refresh. In the app this is the Library (songs, albums, artists, playlists, folders, genres, favourites). In a task app it is the home screen (Today, Upcoming, Projects, Labels).
- **Detail screen.** One item with its children. There is a large image header that collapses, a hero title that "docks" into the top bar, an action button group that pins under the bar, and a segmented list of children. In the app these are album, artist, playlist and genre pages. In a task app it is a project page.

This file gives the layout specs, the scroll and collapse maths, and a Compose skeleton for each. Individual components are in `components/lists-cards-and-media.md`. Colours, type, shapes and motion are in `foundations/*.md`.

**Source paths** are relative to `app/src/main/java/com/lostf1sh/pixelplayeross/presentation/`.

---

## Table of contents

1. [Shared layout rules](#1-shared-layout-rules)
2. [Collection screen](#2-collection-screen)
   - [2.1 Anatomy](#21-anatomy)
   - [2.2 Background and header](#22-background-and-header)
   - [2.3 Tabs (pill tabs and compact title)](#23-tabs)
   - [2.4 Content sheet](#24-content-sheet)
   - [2.5 Action row and selection swap](#25-action-row-and-selection-swap)
   - [2.6 Pager and per-tab content](#26-pager-and-per-tab-content)
   - [2.7 List vs grid](#27-list-vs-grid)
   - [2.8 Sort, filter and scroll reset](#28-sort-filter-and-scroll-reset)
   - [2.9 Locate-current and scrollbar](#29-locate-current-and-scrollbar)
   - [2.10 States](#210-states)
   - [2.11 Compose skeleton](#211-compose-skeleton)
3. [Detail screen](#3-detail-screen)
   - [3.1 Anatomy](#31-anatomy)
   - [3.2 Collapsing header maths](#32-collapsing-header-maths)
   - [3.3 Backdrop](#33-backdrop)
   - [3.4 Top bar](#34-top-bar)
   - [3.5 Hero (MediaDetailHero)](#35-hero)
   - [3.6 Title docking and pinned actions](#36-title-docking-and-pinned-actions)
   - [3.7 Child list](#37-child-list)
   - [3.8 Selection on detail screens](#38-selection-on-detail-screens)
   - [3.9 States](#39-states)
   - [3.10 Compose skeleton](#310-compose-skeleton)
4. [Porting checklist (task app)](#4-porting-checklist)

---

## 1. Shared layout rules

| Rule | Value |
|---|---|
| Bottom clearance for lists | `navBarHeight + MiniPlayerHeight (64.dp, only when the mini player is showing) + ListExtraBottomGap (30.dp)` |
| List horizontal padding | collections: start 12.dp, end `animatedScrollbarInset(22.dp shown / 12.dp hidden)`; detail: 16.dp both sides |
| Item spacing | 4.dp in lists, 6 to 10.dp in grids |
| Group shape | every run of rows is one segmented group (`getSegmentedItemShape`): 24.dp outer and 8.dp inner corners |
| List clip | lists and grids are clipped to `LibraryContainerShape = RoundedCornerShape(24.dp)` so scrolled content disappears under a rounded edge |
| Per-item dynamic colour | detail pages and album cards wrap their content in `MaterialTheme(colorScheme = itemScheme)` built from the artwork (light/dark pair). See `foundations/color.md` |
| Status bar | screens set the status bar colour to whatever is drawn under it (`PixelPlayerStatusBarStyle(color)`) |
| Back | `BackHandler(enabled = isSelectionMode) { clearSelection() }` comes before navigation back |

---

## 2. Collection screen

**Source:** `screens/LibraryScreen.kt` (screen), `screens/TabAnimation.kt:33` (tab pill), `screens/LibrarySongsTab.kt:69`, `screens/LibraryMediaTabs.kt`, `screens/LibraryGenresTab.kt`, `screens/LibraryEmptyState.kt`, `screens/LibrarySortScrollReset.kt:32`, `components/subcomps/LibraryActionRow.kt`, `components/subcomps/SelectionActionRow.kt`, `components/PlaylistContainer.kt`

### 2.1 Anatomy

```
 +------------------------------------------------------------+  status bar
 |  vertical gradient: primaryContainer @0.5 -> transparent   |
 | +--------------------------------------------------------+ |
 | | Library (40sp ExtraBold primary)        [bm] [gear] 14 | |  TopAppBar, header bg primaryContainer @0.4
 | | (SONGS) (ALBUMS) (ARTISTS) (PLAYLISTS) ... [edit]       | |  PrimaryScrollableTabRow, pill tabs
 | +--------------------------------------------------------+ |
 | ╭────────────────────────────────────────────────────────╮ |  content sheet: surface, top corners 34dp
 | │ ( Shuffle )               ( loc )( filter )( sort )    │ |  action row (or selection row)
 | │ syncing...  ~~~~~~~~~~~~~~~~~~~~~                      │ |  inline sync indicator (optional)
 | │        ( (v) 3 selected )                               │ |  count pill, TopCenter, zIndex 1
 | │ ╭──────────────────────────────────────────────╮  ▌    │ |
 | │ │ row (segmented group, 4dp gaps)              │  ▌    │ |  HorizontalPager page = one tab
 | │ │ row                                          │  ▌    │ |  ExpressiveScrollBar at CenterEnd
 | │ │ row                                          │       │ |
 | │ ╰──────────────────────────────────────────────╯       │ |
 | │ ░░░░░░░ bottom gradient to surfaceContainerLowest ░░░░  │ |
 | ╰────────────────────────────────────────────────────────╯ |
 |  [ mini player 64dp ]                                      |
 |  [ navigation bar ]                                        |
 +------------------------------------------------------------+
```

### 2.2 Background and header

| Part | Spec |
|---|---|
| Scaffold background | `Brush.verticalGradient` over the full screen. Dark: `primaryContainer.copy(alpha = 0.5f) -> Transparent`. Light: `onPrimaryContainer.copy(alpha = 0.2f) -> Transparent` |
| Header container | `Column` with background `primaryContainer.copy(alpha = 0.4f)` (`headerContainerColor`), holding the top bar and tabs |
| Top bar | `TopAppBar(colors = topAppBarColors(containerColor = Transparent, scrolledContainerColor = Transparent))` |
| Title | "Library" in `RoundedSans`, `FontWeight.ExtraBold`, 40.sp, `letterSpacing = 1.sp`, colour `primary`, start padding 8.dp |
| Actions | two `FilledIconButton`s with `primaryContainer` / `onPrimaryContainer`: `Icons.Rounded.Bookmark` (or similar) and `Icons.Rounded.Settings`; the last one has end padding 14.dp |

### 2.3 Tabs

**Pill tabs (default).** `PrimaryScrollableTabRow(selectedTabIndex, containerColor = Transparent, edgePadding = 12.dp, indicator = {}, divider = {})`. Each tab is a `TabAnimation`:

| Part | Spec |
|---|---|
| Pill | padding 5.dp around, `clip(RoundedCornerShape(50))` |
| Colours | selected: background `primary`, content `onPrimary`. Unselected: background `surface`, content `onSurface.copy(alpha = 0.9f)`. `animateColorAsState(tween(200))` |
| Label | UPPERCASE `labelLarge`; Bold when selected, Medium otherwise |
| Select motion | the pill scales 1 -> 1.05 -> 1 (two `tween(250, easing = FastOutSlowInEasing)` steps); the neighbours on each side nudge 12 px outward and back |
| Haptic | `HapticFeedbackType.TextHandleMove` on select |
| Last tab | an Edit icon (`Icons.Rounded.Edit`) that opens the tab reorder sheet |

**Compact mode (optional setting).** The tab row is replaced by:
- `LibraryNavigationCompactTitle`: the current tab name in a `primaryContainer` `CircleShape` pill (padding 8 x 2). It uses Google Sans Flex variable axes (weight 800, width 100, slant -10, ROND 46, XTRA 520, YOPQ 90, YTLC 505) at 40.sp and compresses to fit in this order: width axis, then weight 800 -> 200, then size 40 -> 14.sp, then `scaleX` 1 -> 0.5 with letter spacing.
- Title change: `AnimatedContent` with a horizontal slide plus `fadeIn/fadeOut(tween(220))`.
- Tap opens `LibraryTabSwitcherSheet` (a grid of `LibraryTabGridItem`). A horizontal swipe of 50.dp changes tab.
- Page dots below: height 4.dp, width 22.dp (selected) or 10.dp, alpha 1 or 0.35, horizontal padding 3.dp, colour `primary`. The pager in this mode is "infinite": it starts at a large midpoint and the page index is taken modulo the tab count.

**Tab change rules:** changing tab clears every selection, and each tab keeps its own list state.

### 2.4 Content sheet

| Part | Spec |
|---|---|
| Container | `Surface(color = surface, shape = AbsoluteSmoothCornerShape(cornerRadiusTL = 34.dp, cornerRadiusTR = 34.dp, smoothness 60, bottom corners 0))`, filling the rest of the screen, drawn on the `headerContainerColor` background so the header colour shows around its top corners |
| Inside | `Column`: action row, inline sync indicator, then a `Box` with the pager and overlays |
| Bottom gradient | a full-width overlay at the bottom: `Brush.verticalGradient(0f to Transparent, 0.2f to Transparent, 0.8f to surfaceContainerLowest, 1f to surfaceContainerLowest)`. It sits behind the mini player and nav bar so the list fades into them |

### 2.5 Action row and selection swap

`AnimatedContent(targetState = isSelectionMode)` swaps the two rows:
- Normal: `LibraryActionRow` (main action, optional secondary, locate / filter / sort). See the component doc.
- Selecting: `SelectionActionRow` (Select all, Deselect, Options).
- Transition: `(slideInHorizontally { -it } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())`.
- Row container: padding top 6.dp, start and end 10.dp, `heightIn(min = 56.dp)`.
- The main action icon rotates `0f` (playlists tab, where it reads "New playlist") or `360f` (other tabs, "Shuffle") with `tween(300, easing = FastOutSlowInEasing)`. This is the screen's FAB: there is no floating action button.

`SelectionCountPill` is drawn in the pager `Box` at `Alignment.TopCenter` with `zIndex(1f)`.

### 2.6 Pager and per-tab content

- `HorizontalPager(state, modifier = Modifier.padding(top = 8.dp), beyondViewportPageCount = 1, key = { tabs[it].id })`.
- Each page is one tab composable. All of them share the same scaffolding:

```
LazyColumn / LazyVerticalGrid
  .padding(start = 12.dp, end = animatedScrollbarInset(22/12), bottom = 6.dp)
  .clip(LibraryContainerShape)                      // 24dp rounded window
  .dragToSelect(...)                                // lists only
  contentPadding = PaddingValues(bottom = navBar + mini + 30.dp)
  verticalArrangement = spacedBy(4.dp)
+ ExpressiveScrollBar(align CenterEnd, padding end 4, top 16, bottom = navBar(+mini) + 16)
```

- Wrap with `PullToRefreshBox` (indicator `PullToRefreshDefaults.LoadingIndicator`) where refresh makes sense, and with a 10.dp top fade (`surface -> Transparent`) over the list for the playlists tab.
- Paged data uses `LazyPagingItems`: `items(count = paging.itemCount, key = paging.itemKey { it.id })`; `null` items render as skeleton rows.
- Image prefetch for grids: after a 150ms debounce on scroll, enqueue coil requests (256 px) for the next 4 items past the last visible one.

### 2.7 List vs grid

| Mode | Layout |
|---|---|
| Rows (songs, artists, folders) | `LazyColumn`, `spacedBy(4.dp)`, `getSegmentedItemShape(index, count)` per row |
| Album grid | `LazyVerticalGrid(GridCells.Fixed(cols))`: cols = 2, or 3 at width >= 600.dp, or 4 at >= 840.dp. Spacing 6.dp. Shape `getSegmentedGridItemShape(index, count, cols, outer = 24.dp, inner = 8.dp)`. Padding start/end 14.dp (end animates 24/14 with the scrollbar), bottom 6.dp; content bottom padding adds 4.dp more |
| Album list | `LazyColumn`, `spacedBy(4.dp)`, `AlbumListItem` with segmented shapes |
| Playlist grid | `GridCells.Adaptive(150.dp)` (130.dp in "add to" mode), spacing 10.dp |
| Folder playlist grid | `GridCells.Adaptive(150.dp)`, spacing 10.dp |
| Switch | per-tab toggle stored in settings, set from `LibrarySortBottomSheet` via `ToggleSegmentButton` rows (48.dp high, spacing 8.dp, `activeCornerRadius = 32.dp`) |

### 2.8 Sort, filter and scroll reset

- Sort opens `LibrarySortBottomSheet` (sort options, list/grid toggles, and a "cloud only" toggle card).
- The filter button cycles through All / Cloud / Device and changes its icon and container colour (see `LibraryActionRow`).
- `ResetScrollOnSortChange(listState, sortKey)`: when the sort option changes, the list scrolls back to item 0, so the user sees the new order from the top.

### 2.9 Locate-current and scrollbar

- **Locate button** (in the action row) is shown only while the current item exists in this tab and is *not fully visible* (`isItemFullyVisibleInViewport`). Tapping it scrolls to the item: if the jump is more than 20 items it uses `scrollToItem` (snap), otherwise `animateScrollToItem`.
- **Scrollbar:** `ExpressiveScrollBar(listState)` with a fast-scroll label on the songs tab (for example the first letter). End padding of the list animates from 12.dp to 22.dp while the scrollbar is shown, so rows never sit under the thumb.

### 2.10 States

| State | What shows |
|---|---|
| First load | skeletons in the same layout: 12 rows (songs), 8 cards (albums), 10 rows (artists) |
| Empty | `LibraryExpressiveEmptyState` (20.dp icon, `titleSmall`, `bodySmall`), bottom padding = nav + mini + 24.dp |
| Error | centred `titleMedium` title, `bodySmall` message, `Button("Retry")` |
| Background sync | `LibraryInlineSyncIndicator` under the action row (wavy linear progress) |
| Blocking sync | `LibrarySyncOverlay`: black scrim at alpha 0.5 and a 64.dp `LoadingIndicator` |
| Selecting | selection row, count pill, swipe disabled, back clears |

### 2.11 Compose skeleton

```kotlin
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollectionScreen(
    tabs: List<TabSpec>,                        // id, label, icon
    bottomInset: Dp,                            // nav bar + mini player (if showing)
    pageContent: @Composable (tab: TabSpec, listBottomPadding: Dp, selection: OrderedSelection<Any>) -> Unit,
    onSettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    val selection = remember { OrderedSelection<Any>() }
    val haptic = LocalHapticFeedback.current
    var showSort by remember { mutableStateOf(false) }

    BackHandler(enabled = selection.isActive) { selection.clear() }
    LaunchedEffect(pager.currentPage) { selection.clear() }

    val bg = Brush.verticalGradient(
        listOf(if (dark) cs.primaryContainer.copy(alpha = 0.5f) else cs.onPrimaryContainer.copy(alpha = 0.2f), Color.Transparent)
    )
    val headerColor = cs.primaryContainer.copy(alpha = 0.4f)

    Scaffold(
        modifier = Modifier.background(bg),
        containerColor = Color.Transparent,
        topBar = {
            Column(Modifier.background(headerColor)) {
                TopAppBar(
                    title = {
                        Text("Library", fontFamily = RoundedSans, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp,
                            letterSpacing = 1.sp, color = cs.primary, modifier = Modifier.padding(start = 8.dp))
                    },
                    actions = {
                        FilledIconButton(onClick = {}, colors = IconButtonDefaults.filledIconButtonColors(cs.primaryContainer, cs.onPrimaryContainer)) { Icon(Icons.Rounded.Bookmark, null) }
                        FilledIconButton(onClick = onSettings, modifier = Modifier.padding(end = 14.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(cs.primaryContainer, cs.onPrimaryContainer)) { Icon(Icons.Rounded.Settings, null) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
                )
                PrimaryScrollableTabRow(
                    selectedTabIndex = pager.currentPage, containerColor = Color.Transparent,
                    edgePadding = 12.dp, indicator = {}, divider = {},
                ) {
                    tabs.forEachIndexed { i, tab ->
                        PillTab(tab.label, selected = pager.currentPage == i) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { pager.animateScrollToPage(i) }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize().background(headerColor)) {
            Surface(
                color = cs.surface,
                shape = AbsoluteSmoothCornerShape(cornerRadiusTL = 34.dp, smoothnessAsPercentTL = 60, cornerRadiusTR = 34.dp, smoothnessAsPercentTR = 60),
                modifier = Modifier.fillMaxSize(),
            ) {
                Column {
                    AnimatedContent(
                        targetState = selection.isActive,
                        transitionSpec = { (slideInHorizontally { -it } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut()) },
                        modifier = Modifier.padding(top = 6.dp, start = 10.dp, end = 10.dp).heightIn(min = 56.dp),
                        label = "actionRow",
                    ) { selecting ->
                        if (selecting) SelectionActionRow(onSelectAll = { /* select visible */ }, onDeselect = selection::clear, onOptions = { /* batch sheet */ })
                        else CollectionActionRow(
                            mainLabel = "Shuffle", mainIcon = Icons.Rounded.Shuffle, onMain = {},
                            showSecondary = false, secondaryLabel = "", onSecondary = {},
                            showLocate = false, onLocate = {}, filterActive = false, filterIcon = Icons.Rounded.Dataset, onFilter = {},
                            onSort = { showSort = true },
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        HorizontalPager(state = pager, beyondViewportPageCount = 1, modifier = Modifier.padding(top = 8.dp), key = { tabs[it].id }) { page ->
                            pageContent(tabs[page], bottomInset + 30.dp, selection)
                        }
                        SelectionCountPill(selection.keys.size, selection.isActive, Modifier.align(Alignment.TopCenter).zIndex(1f))
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottomInset + 24.dp).background(
                                Brush.verticalGradient(0f to Color.Transparent, 0.2f to Color.Transparent, 0.8f to cs.surfaceContainerLowest, 1f to cs.surfaceContainerLowest)
                            )
                        )
                    }
                }
            }
        }
    }
    if (showSort) { /* LibrarySortBottomSheet(onDismiss = { showSort = false }, ...) */ }
}

@Composable
fun PillTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) cs.primary else cs.surface, tween(200), label = "bg")
    val fg by animateColorAsState(if (selected) cs.onPrimary else cs.onSurface.copy(alpha = 0.9f), tween(200), label = "fg")
    val scale = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected) { scale.animateTo(1.05f, tween(250, easing = FastOutSlowInEasing)); scale.animateTo(1f, tween(250, easing = FastOutSlowInEasing)) }
    }
    Box(
        Modifier.padding(5.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = fg)
    }
}

/** One tab's list: the standard scaffolding every page shares. */
@Composable
fun <T : Any> CollectionListPage(
    items: List<T>, key: (T) -> Any, listBottomPadding: Dp, scrollbarBottom: Dp,
    row: @Composable (item: T, shape: Shape) -> Unit,
) {
    val list = rememberLazyListState()
    val showBar = list.canScrollForward || list.canScrollBackward
    val endPad = animatedScrollbarInset(showBar, shown = 22.dp, hidden = 12.dp)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            modifier = Modifier.padding(start = 12.dp, end = endPad, bottom = 6.dp).clip(RoundedCornerShape(24.dp)),
            contentPadding = PaddingValues(bottom = listBottomPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(items, key = { _, it -> key(it) }) { i, it -> row(it, getSegmentedItemShape(i, items.size)) }
        }
        if (showBar) ExpressiveScrollBar(listState = list, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp, top = 16.dp, bottom = scrollbarBottom + 16.dp))
    }
}
```
The pill tab's inner padding (16 x 8) is a reasonable value; the source sizes it through `Tab` defaults.

---

## 3. Detail screen

**Source:** `screens/AlbumDetailScreen.kt:134` (reference implementation), `screens/ArtistDetailScreen.kt`, `screens/PlaylistDetailScreen.kt:178`, `screens/GenreDetailScreen.kt`, `components/MediaDetailHero.kt` (hero, dock, floating layer), `components/CollapsibleCommonTopBar.kt:32`, `components/DetailSongSelectionControls.kt`

### 3.1 Anatomy

Expanded (at the top):
```
 +------------------------------------------------------------+
 | (<-)                                              (cloud)  |  top bar: transparent, back + actions
 |                                                            |
 |                 header artwork (Crop)                       |  height 300dp
 |                                                            |
 |  ~~~~ gradient: transparent -> surface 0.22 -> 0.82 -> 1 ~~|
 |                    Album Title Here                         |  hero rides 120dp up over the art
 |               ( (o) Artist name )                           |  chip
 |                   Rock . 2021                               |  meta line
 |        ( shuffle )(    > Play    )( + )                     |  ButtonGroup, 60dp, 86% width
 |  12 songs . 48 min                                          |  DetailSongsSummary
 |  ╭────────────────────────────────────────────────────╮    |
 |  │ row (segmented, no art)                       (:)  │    |
 |  │ row                                                │    |
 +------------------------------------------------------------+
```
Collapsed (scrolled):
```
 +------------------------------------------------------------+
 | (<-)  Album Title Here                            (cloud)  |  56dp bar + status bar, surface
 |       Artist . 12 songs                                     |  bar subtitle fades in
 | ( shuffle )(    > Play    )( + )                            |  pinned action band (76dp)
 | ░░░░ 12dp fade ░░░░                                          |
 |  │ row                                                │     |
```

### 3.2 Collapsing header maths

| Name | Value |
|---|---|
| `minTopBarHeight` | `64.dp + statusBarHeight` |
| `maxTopBarHeight` | 300.dp |
| `topBarHeight` | `Animatable(maxPx)` |
| `collapseFraction` | `1 - ((topBarHeight - min) / (max - min)).coerceIn(0, 1)` |
| `HeroHeaderOverlap` | 120.dp (how far the hero rides up over the bottom of the artwork) |
| `listTopPadding` | `minTopBarHeight + 8.dp` |
| `listOffsetPx` | `(topBarHeight - minPx - heroOverlapPx * (1 - collapseFraction)).coerceAtLeast(0)`, applied as `Modifier.offset { IntOffset(0, listOffsetPx) }` to the `LazyColumn` |

**Nested scroll (`onPreScroll`):**
1. `delta = available.y`. Remember the direction (`lastScrollTowardsTop = delta > 0`).
2. If scrolling up (delta > 0) and the list is not at its very top, return `Offset.Zero` (the list scrolls first).
3. Otherwise `newHeight = (height + delta).coerceIn(min, max)`, `snapTo(newHeight)` and consume `newHeight - height`. When scrolling down and already at min, consume nothing.

**Settle when scrolling stops** (`LaunchedEffect(listState.isScrollInProgress)`): if the list is at its top and (`lastScrollTowardsTop` or the height is past the midpoint), expand to max, otherwise collapse to min. Animate with `spring(stiffness = Spring.StiffnessMedium)`. A gesture that ends while heading to the top always leaves the header fully open.

**Inset change:** when the status-bar inset changes (system bars hidden or shown), `snapTo(height.coerceIn(min, max))`.

### 3.3 Backdrop

Drawn *behind* the list (so the hero can ride over it):

| Part | Spec |
|---|---|
| Box | `fillMaxWidth().height(currentTopBarHeight).clipToBounds()` |
| Image | `SmartImage(ContentScale.Crop, targetSize = screenWidthPx x maxHeightPx, allowHardware = true, crossfadeDurationMillis = 0, alpha = expandedAlpha)` |
| `expandedAlpha` | `1 - (collapseFraction * 2).coerceIn(0, 1)`; the backdrop is skipped entirely below 0.01 |
| Gradient | `verticalGradient(Transparent, surface @ 0.22*a, surface @ 0.82*a, surface)` (artist page: 0.24 / 0.84) |
| No image | `MusicIconPattern` (a `primaryContainer` fill with faint rotated icons) at the same alpha |
| Colour extraction | when the image reaches Success, request the item colour scheme; the whole screen is wrapped in `MaterialTheme(colorScheme = itemScheme)` |

### 3.4 Top bar

`CollapsibleCommonTopBar` (documented elsewhere) drawn *above* the list:

| Param | Detail value |
|---|---|
| `containerColor` | `surface.copy(alpha = containerAlpha * solidAlpha)`. `solidAlpha = (collapse * 2).coerceIn(0, 1)`. `containerAlpha = max(barScrim, dock.barContainerAlpha)`, where `barScrim` ramps from 0 to 1 over the first 24.dp of list scroll (1 once past item 0). The bar stays transparent until something actually slides under it |
| Status-bar scrim | an 80.dp `verticalGradient(statusColor, Transparent)` at the top: dark `Black @ 0.6`, light `White @ 0.4` |
| Back | `FilledIconButton`, `surfaceContainerLow` / `onSurface`, padding start 12.dp, top 4.dp, `Icons.AutoMirrored.Rounded.ArrowBack` |
| Actions | e.g. a download `FilledIconButton` (`surfaceContainerLow`, `CloudDownload` / `CloudDone`), padding end 12.dp, top 4.dp |
| Title paddings | collapsed start 68.dp; expanded start 24.dp; end 24.dp (88.dp when there is an action) |
| Height range | `112.dp to 56.dp` |
| Title style | `headlineMedium` RoundedSans SemiBold, `scaleX = 1.08` (`TextGeometricTransform`), size 30 -> 18.sp, 1 line, marquee when collapsed |
| Title / subtitle colour | `onSurface @ dock.barTitleAlpha`, `onSurfaceVariant @ dock.barSubtitleAlpha` (the hero title docks into this slot; the bar's own title shows only when the hero title cannot dock) |
| Subtitle | "artist • N songs", `fadeSubtitleOnCollapse = false` |

### 3.5 Hero

`MediaDetailHero` is the first `LazyColumn` item. See also `DetailHeroArtistChip` and `HeroActionGroup` in `components/MediaDetailHero.kt`.

| Part | Spec |
|---|---|
| Column | padding top 8.dp, bottom 12.dp, `CenterHorizontally` |
| Title | `headlineMedium` RoundedSans Bold (album pages use the per-item `GenreTypography` style), `TextAlign.Center`, max 3 lines, padding horizontal 8.dp. In the list a same-sized placeholder is drawn; the visible title lives in the floating layer |
| Chip | `DetailHeroArtistChip`: `Surface(CircleShape, secondaryContainer)`, padding start 4, end 14, vertical 4, spacing 10; avatar 30.dp `secondary` circle (image, or initial in `labelLarge` Bold `onSecondary`); name `titleMedium` RoundedSans, max width 260.dp. 4.dp spacer above |
| Meta line | e.g. "Rock · 2021", `labelLarge` SemiBold `onSurfaceVariant`; 8.dp below the chip (10.dp when there is no chip) |
| Gap | 20.dp |
| Actions | `HeroActionGroup`: `fillMaxWidth(0.86f).widthIn(max = 380.dp).height(60.dp)` |

**HeroActionGroup** (M3 Expressive `ButtonGroup` with `ButtonGroupDefaults.ConnectedSpaceBetween`):

| Segment | Weight | Colours | Content |
|---|---|---|---|
| Shuffle | 1 | `surfaceContainerHighest` / `onSurface` | `Icons.Rounded.Shuffle` |
| Play | 2 | idle/paused: `inverseSurface` / `inverseOnSurface`; playing: `primary` / `onPrimary` (`defaultEffectsSpec`) | `HeroPlayLabel` (icon + "Play" / "Pause" / "Resume") |
| Add | 1 | `surfaceContainerHighest` | `Icons.Rounded.Add`, rotates 45 deg while its `ExpressiveDropdownMenu` is open (`fastSpatialSpec`) |

`HeroSegment` shape: height 60.dp. Outer corners 30.dp, moving to 18.dp on press. Inner corners 8.dp, moving to 18.dp on press. The Play segment's inner corners go fully round (30.dp) while it is active. All use `fastSpatialSpec`. Each segment uses `Modifier.animateWidth(interactionSource)`, so the pressed one grows and pushes its neighbours. Row padding horizontal 12.dp.

Play label: `AnimatedContent` with `fadeIn + scaleIn(0.7f) togetherWith fadeOut + scaleOut(0.7f) using SizeTransform(clip = false)`. It is optically centred: the glyph's built-in insets (Play: start 8, end 5.9; Pause: 6 and 6, on a 24 viewport) are subtracted, and the icon is aligned to the text cap height (0.7 of font size). Gap 8.dp, text `titleMedium` SemiBold.

Under the hero: `DetailSongsSummary`, "N songs · X min" in `titleSmall` RoundedSans SemiBold `onSurfaceVariant`, padding start 8.dp, top 4.dp, bottom 8.dp. The artist page puts an "Expand all / Collapse all" `TextButton` on the same row.

Menu actions under Add (`rememberSongCollectionMenuActions`): Add to playlist (`PlaylistAdd`), Play next (`SkipNext`), Add to queue (`QueueMusic`).

### 3.6 Title docking and pinned actions

`rememberDetailHeroDock(heroTopPx, dockStartHeroTopPx = listTopPaddingPx, heroStartPadding = 16.dp, collapsedBarBottom = minTopBarHeight, hasBarSubtitle = true, collapsedTitleEndPadding, titleStyle)` computes:

| Output | Rule |
|---|---|
| Bar slot | title start 68.dp, end 24.dp (88 with an action), bar height 56.dp, bar title font 18.sp, line height 1.1 x font |
| `dockScale` | `18.sp / heroTitleFontSize` |
| `titleProgress` | `(dockStart - heroTop) / span`, clamped 0..1. Docking starts only after the header is collapsed and the list itself scrolls, so a short list never leaves the title half-way |
| Docking | if the title is one line and fits the bar slot, it docks permanently: the floating title moves into the bar and stays. Otherwise the floating title fades out over progress 0.75 to 1 and the bar's own (marquee) title fades in |
| `barSubtitleAlpha` | ramps over progress 0.9 to 1 |
| `barContainerAlpha` | ramps over progress 0.85 to 1 |

`DetailHeroFloatingLayer` (drawn above everything):
- The title is placed by interpolating its pivot (left edge, centre of the first line) from the centred hero position to the bar slot, with scale `1 + (dockScale - 1) * t`.
- The chip and meta line slide up with the hero and fade as they pass under the bar.
- **Pinned actions:** once the hero's action group would scroll under the bar, a copy is pinned below it in a band of `DetailHeroPinnedActionsHeight = 76.dp` (4.dp top gap + 60.dp group + 12.dp bottom gap). The band is a `surface` fill plus a 12.dp `surface -> Transparent` fade below it. Its alpha ramps over the first 12 px of overlap.
- Floating layers forward vertical drags to the list (`Modifier.scrollable(listState, Orientation.Vertical)`), so touching the title or the pinned band still scrolls.
- The scrollbar starts below the band: `padding(top = minTopBarHeight + 76.dp + 4.dp)`, and is shown only when `collapseFraction > 0.95` and the list can scroll.

### 3.7 Child list

| Part | Spec |
|---|---|
| `LazyColumn` | `fillMaxSize().offset { listOffsetPx }`, contentPadding top = `listTopPadding`, start/end 16.dp, bottom = `fabBottomPadding + 80.dp` (+112.dp while selecting) |
| `fabBottomPadding` | `animateDpAsState(if (miniPlayerVisible) MiniPlayerHeight + 16.dp else 16.dp)` |
| Spacing | `spacedBy(4.dp)` |
| Items | hero, summary, then children as one segmented group (`getSegmentedItemShape(index, count)`). Rows hide the art (`showAlbumArt = false`) when all children share the parent image |
| Scrollbar room | only the child rows get `Modifier.padding(end = scrollbarInset)` (`animateDpAsState(if (showScrollBar) 8.dp else 0.dp)`), so the hero never shifts |
| Sub-groups | album: a "Disc N" header (`labelLarge` Bold `primary`, padding top 16, bottom 8, start 8) restarts the segmented group. Artist: `CollapsibleAlbumSectionHeader` groups (see component doc) |
| Keys | stable keys with prefixes (`"album_song_${id}"`) and `contentType` for each kind |

### 3.8 Selection on detail screens

- Long press selects (haptic `LongPress`); the list gets `dragToSelect` with `topInset = minTopBarHeight + 76.dp` and `bottomInset = navBar + mini`.
- `DetailSongSelectionControls` floats at the bottom (count pill plus a `CircleShape` dock with `SelectionActionRow`, `surfaceContainerLowest`, shadow 8.dp). The list adds `DetailSongSelectionControlsHeight` (112.dp) to its bottom padding while selecting.
- `BackHandler` clears the selection. `selection.keepVisible(...)` runs when the visible children change.

### 3.9 States

| State | What shows |
|---|---|
| Loading with no data | `Box(fillMaxSize, Center) { ContainedLoadingIndicator() }` |
| Error with no data | message in `bodyLarge` `error` and a `FilledTonalButton("Retry")`, spacing 12.dp, padding 16.dp |
| Data | full layout above; the hero buttons are disabled when there are no children |

### 3.10 Compose skeleton

```kotlin
private val HeroOverlap = 120.dp
private val PinnedActionsHeight = 76.dp

@Composable
fun DetailScreen(
    title: String,
    subtitle: String,
    imageModel: Any?,
    children: List<ChildItem>,
    bottomInset: Dp,                       // nav bar
    miniPlayerVisible: Boolean,
    onBack: () -> Unit,
    hero: @Composable (Modifier) -> Unit,  // MediaDetailHero: title, chip, meta, HeroActionGroup
    row: @Composable (ChildItem, Shape, Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val minH = 64.dp + statusBar
    val maxH = 300.dp
    val minPx = with(density) { minH.toPx() }
    val maxPx = with(density) { maxH.toPx() }
    val overlapPx = with(density) { HeroOverlap.toPx() }
    val height = remember { Animatable(maxPx) }
    LaunchedEffect(minPx, maxPx) { height.snapTo(height.value.coerceIn(minPx, maxPx)) }
    val collapse by remember { derivedStateOf { 1f - ((height.value - minPx) / (maxPx - minPx)).coerceIn(0f, 1f) } }
    val listTop = minH + 8.dp
    val listOffset = { (height.value - minPx - overlapPx * (1f - collapse)).roundToInt().coerceAtLeast(0) }

    var towardsTop by remember { mutableStateOf(true) }
    val nested = remember(minPx, maxPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val d = available.y
                if (d != 0f) towardsTop = d > 0f
                if (d > 0f && (list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)) return Offset.Zero
                val old = height.value
                val new = (old + d).coerceIn(minPx, maxPx)
                if ((new - old).roundToInt() != 0) scope.launch { height.snapTo(new) }
                return if (d < 0f && new == minPx) Offset.Zero else Offset(0f, new - old)
            }
        }
    }
    LaunchedEffect(list.isScrollInProgress) {
        if (!list.isScrollInProgress) {
            val atTop = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
            val expand = atTop && (towardsTop || height.value > (minPx + maxPx) / 2)
            val target = if (expand) maxPx else minPx
            if (height.value != target) height.animateTo(target, spring(stiffness = Spring.StiffnessMedium))
        }
    }
    val barScrimPx = with(density) { 24.dp.toPx() }
    val barAlpha by remember { derivedStateOf { if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / barScrimPx).coerceIn(0f, 1f) } }
    val fabPad by animateDpAsState(if (miniPlayerVisible) MiniPlayerHeight + 16.dp else 16.dp, label = "fab")
    val showBar = collapse > 0.95f && (list.canScrollForward || list.canScrollBackward)
    val barInset by animateDpAsState(if (showBar) 8.dp else 0.dp, label = "inset")

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).nestedScroll(nested)) {
        // 1. Backdrop (behind the list)
        val a = 1f - (collapse * 2f).coerceIn(0f, 1f)
        if (a > 0.01f) {
            val s = MaterialTheme.colorScheme.surface
            Box(Modifier.fillMaxWidth().height(with(density) { height.value.toDp() }).clipToBounds()) {
                SmartImage(model = imageModel, contentDescription = null, alpha = a, crossfadeDurationMillis = 0, allowHardware = true, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, s.copy(alpha = 0.22f * a), s.copy(alpha = 0.82f * a), s))))
            }
        }
        // 2. List (rides down with the header)
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().offset { IntOffset(0, listOffset()) },
            contentPadding = PaddingValues(top = listTop, start = 16.dp, end = 16.dp, bottom = fabPad + 80.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "hero", contentType = "hero") { hero(Modifier) }
            item(key = "summary", contentType = "summary") {
                Text("${children.size} items", style = MaterialTheme.typography.titleSmall.copy(fontFamily = RoundedSans), fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 8.dp))
            }
            itemsIndexed(children, key = { _, c -> "child_${c.id}" }, contentType = { _, _ -> "child" }) { i, c ->
                row(c, getSegmentedItemShape(i, children.size), Modifier.padding(end = barInset))
            }
        }
        if (showBar) ExpressiveScrollBar(listState = list, modifier = Modifier.align(Alignment.CenterEnd)
            .padding(top = minH + PinnedActionsHeight + 4.dp, bottom = fabPad + 80.dp))
        // 3. Bar (above the list)
        Box(Modifier.fillMaxWidth().height(80.dp).background(Brush.verticalGradient(listOf(
            if (isSystemInDarkTheme()) Color.Black.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.4f), Color.Transparent))))
        CollapsibleCommonTopBar(
            title = title, subtitle = subtitle, collapseFraction = collapse,
            headerHeight = with(density) { height.value.toDp() }, onBackClick = onBack,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = barAlpha * (collapse * 2f).coerceIn(0f, 1f)),
            collapsedTitleStartPadding = 68.dp, expandedTitleStartPadding = 24.dp,
            containerHeightRange = 112.dp to 56.dp, titleFontSizeRange = 30.sp to 18.sp,
            titleScaleRange = 1f to 1f, fadeSubtitleOnCollapse = false, marqueeCollapsedTitle = true,
            syncStatusBarWithContainer = false,
        )
        // 4. Floating layer: docking title + pinned 76dp action band (DetailHeroFloatingLayer)
    }
}
```
Without the floating layer this skeleton is already a complete, simpler detail page: the hero scrolls away and the bar title takes over. Add `rememberDetailHeroDock` and `DetailHeroFloatingLayer` from `components/MediaDetailHero.kt` for the docking title and pinned actions.

---

## 4. Porting checklist

Mapping for a task or to-do app:

| Music app | Task app |
|---|---|
| Library tabs: Songs, Albums, Artists, Playlists, Folders, Genres, Favourites | Today, Upcoming, Projects, Labels, Completed |
| Main action "Shuffle" (rotating icon) | "New task" (playlists-tab variant: rotation 0) |
| Locate current song | Jump to today / the running task |
| Filter: All / Cloud / Device | All / Mine / Shared |
| Sort sheet with list/grid toggle | Sort by due date / priority / created; list or board |
| Album grid card (art colour) | Project card (project colour, cover or icon) |
| `EnhancedSongListItem` | Task row (status circle, title, due date, more) |
| Swipe to queue | Swipe to complete |
| Album / artist / playlist detail | Project detail |
| Hero: title, artist chip, meta | Project name, owner chip, "12 open · due Fri" |
| Shuffle / Play / Add group | Focus / Start / Add (add task, add section, share) |
| Disc headers, artist album sections | Project sections (`CollapsibleAlbumSectionHeader`) |
| Multi-select batch sheet | Complete, move, reschedule, label, delete |

Keep these rules when porting:
1. One segmented group per run of rows (24/8 corners, 4.dp gaps).
2. Clip lists to a 24.dp rounded window inside a 34.dp-topped sheet.
3. Bottom padding is always nav + mini/bottom-sheet peek + 30.dp.
4. The selection row replaces the action row; it never stacks with it.
5. The detail header collapses through nested scroll, then the list scrolls; settle with `spring(StiffnessMedium)`.
6. Per-item colour schemes are optional, but if used, wrap the whole detail screen in `MaterialTheme(colorScheme = itemScheme)`.

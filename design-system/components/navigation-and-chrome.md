# Navigation and App Chrome

This file covers everything that frames a screen: the app shell (scaffold, z-order, insets), the floating bottom navigation bar, the navigation rail for wide windows, the side drawer, screen transitions, the top bars (collapsible, gradient, the large-title header with pill tabs), the fast scrollbar, the floating bottom card (a modal dialog), the undo bar and the offline components.

You only need this folder to rebuild them. Values come from the source, not from M3 defaults, unless a row says "M3 default". Foundations live next door:

- Colors: `../foundations/color.md`. Roles are written as `colorScheme.<role>`, and alpha as `@0.4`.
- Typography: `../foundations/typography.md`. **RoundedSans** is the Google Sans Flex variable font with `ROND=100`.
- Shapes: `../foundations/shape.md`. **Smooth(r)** means `AbsoluteSmoothCornerShape(r, smoothnessAsPercent = 60)` from `com.github.racra:smooth-corner-rect-android-compose`. Per-corner forms are written `Smooth(TL,TR,BR,BL)`.

Stack: Jetpack Compose, Material 3 Expressive (`androidx.compose.material3` 1.5.0-beta), Navigation-Compose, `material3-adaptive` (`currentWindowAdaptiveInfo()`).

Notation:
- `tween(ms, Easing)` uses these easings. `FOSI` = `FastOutSlowInEasing` (0.4,0,0.2,1). `LOSI` = `LinearOutSlowInEasing` (0,0,0.2,1).
- `spring(d, s)` is dampingRatio d and stiffness s. The named constants are: `DampingRatioNoBouncy` = 1.0, `DampingRatioMediumBouncy` = 0.5, `StiffnessLow` = 200, `StiffnessMediumLow` = 400, `StiffnessMedium` = 1500.
- `MotionScheme.expressive()` / `.standard()` springs follow the M3 motion tokens (values from the M3 spec; confirm against your material3 version if exact numbers matter):

  | Spec | Expressive (damping / stiffness) | Standard (damping / stiffness) |
  |---|---|---|
  | fastSpatial | 0.6 / 800 | 0.9 / 1400 |
  | defaultSpatial | 0.8 / 380 | 0.9 / 700 |
  | slowSpatial | 0.8 / 200 | 0.9 / 300 |
  | fast / default / slow Effects | 1.0 / 3800, 1600, 800 | same |

---

## Table of contents

1. [App shell](#1-app-shell)
   - 1.1 Shell diagram
   - 1.2 Z-order
   - 1.3 Shell constants and inset math
   - 1.4 Nav-bar visibility rules
   - 1.5 Edge-to-edge and status-bar styling
   - 1.6 Routes (generic)
   - 1.7 Navigation helpers
   - 1.8 Screen transitions
   - 1.9 Bottom fade scrim on root screens
   - 1.10 Shell recipe
2. [ScreenSurface (depth wrapper)](#screensurface-depth-wrapper)
3. [FloatingNavBarContainer](#floatingnavbarcontainer)
4. [BottomNavItemsRow](#bottomnavitemsrow-playerinternalnavigationbar)
5. [CustomNavigationBarItem](#customnavigationbaritem)
6. [AppNavigationRail](#appnavigationrail-playernavigationrail)
7. [AppSidebarDrawer](#appsidebardrawer)
8. [ExpressiveTopBarContent](#expressivetopbarcontent)
9. [CollapsibleCommonTopBar + collapse controller](#collapsiblecommontopbar)
10. [HomeGradientTopBar (transparent root top bar)](#homegradienttopbar)
11. [GenreGradientTopBar (gradient large top bar)](#genregradienttopbar)
12. [Library header: large title + pill tab row](#library-header-large-title--pill-tab-row)
13. [TabAnimation (pill tab)](#tabanimation-pill-tab)
14. [CompactPagerIndicator](#compactpagerindicator)
15. [CompactPillTitle (auto-fitting variable-font title)](#compactpilltitle)
16. [TabSwitcherSheet](#tabswitchersheet)
17. [ExpressiveScrollBar](#expressivescrollbar)
18. [BottomFloatingCard](#bottomfloatingcard)
19. [DismissUndoBar](#dismissundobar)
20. [NoInternetDialog / NoInternetScreen](#nointernetdialog--nointernetscreen)
21. [Corner-radius settings screen with a live preview](#corner-radius-settings-screen-navbarcornerradiusscreen)
22. [Porting checklist](#porting-checklist)

---

## 1. App shell

**Source:** `app/src/main/java/com/lostf1sh/pixelplayeross/MainActivity.kt:708-1230` (`MainUI`), `presentation/navigation/AppNavigation.kt`, `presentation/components/PlayerInternalNavigationBar.kt:38-95`, `presentation/components/UnifiedPlayerSheetShared.kt:59-61`

The activity is edge to edge. The tree, from outside in:

1. **`ModalNavigationDrawer`** (`AppSidebarDrawer`). It wraps everything, so the drawer opens over the whole app.
2. **`BoxWithConstraints(fillMaxSize)`**, the shell root. It measures the window for the bottom sheet.
3. **`Row(fillMaxSize, background = colorScheme.surfaceContainer)`**. It holds:
   - the **NavigationRail**, only when the window width is ≥ 600dp (`WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND`), and
   - the **`Scaffold(weight 1f)`**. Its `bottomBar` slot is only a **transparent `Spacer`** as tall as the nav bar, so `innerPadding.bottom` reserves the bar's height. The real bar is drawn later, above the player sheet. In rail mode the Scaffold is clipped with `RoundedCornerShape(topStart = R, bottomStart = R)`, where R is the user's nav-bar corner radius, so the content looks like a card next to the rail.
4. Inside the Scaffold's content `Box`:
   - the `NavHost` (`AppNavigation`, which gets `innerPadding`). Every destination is wrapped in **ScreenSurface**.
   - the **DismissUndoBar** slot (bottom-center) and a second floating host (bottom-center, `bottom = innerPadding.bottom + MiniPlayerHeight`).
5. **Expanded-player scrim.** It is full window, drawn above the rail and Scaffold, and only shown while the player sheet is more than 1% expanded.
6. **Player bottom sheet** (mini player when collapsed, full screen when expanded). It is positioned by `sheetCollapsedTargetY`.
7. **Floating bottom nav bar** (phones only), drawn last so it sits above the sheet's container and still receives taps.

### 1.1 Shell diagram

```
 Phone (width < 600dp)                          Tablet / unfolded (width >= 600dp)
+------------------------------------------+    +----+-------------------------------------+
| status bar (transparent, content behind)  |    |    | status bar                          |
|+----------------------------------------+|    |    |╭------------------------------------+|
|| Screen top bar (per screen; collapsible||    | R  |│ Screen (ScreenSurface)             ||
||  or transparent; pads statusBars)      ||    | A  |│  Scaffold clipped topStart/        ||
||----------------------------------------||    | I  |│  bottomStart = navBarCornerRadius  ||
||                                        ||    | L  |│                                    ||
||   NavHost destination                  ||    |    |│                                    ||
||   (ScreenSurface → screen content)     ||    | 80 |│                                    ||
||                                        ||    | dp |│     ╭───── mini player ─────╮      ||
||   list contentPadding.bottom =         ||    |    |│     │ max 460dp, centred in │      ||
||   innerPadding.bottom + 64 (mini)      ||    |    |│     ╰───────────────────────╯      ||
||   + extra (16..38dp)                   ||    |    |│        8dp spacer                  ||
||                                        ||    |    |╰------------------------------------+|
||░░░░ bottom fade scrim (root screens) ░░||    |    | nav bar inset                       |
||  ╭──────── mini player (64dp) ───────╮ ||    +----+-------------------------------------+
||  │                                   │ ||       Row background = surfaceContainer
||  ╰───────────────────────────────────╯ ||       (shows as the rail colour)
||           8dp MiniPlayerBottomSpacer   ||
||  ╭─ top corners 10dp when mini shown ─╮||  <- floating nav bar Surface
||  │  [Home]     [Search]     [Library] │||     height 90dp (64dp compact)
||  ╰── bottom corners = navBarRadius ───╯||     side gutters = 14dp or nav inset
||        system nav inset (gutter)       ||     bottom gutter = system nav inset
|+----------------------------------------+|
+------------------------------------------+

 FULL_WIDTH style variant of the nav bar:
||╭──────────── top corners = R ──────────╮||
||│  [Home]     [Search]     [Library]    │||  height = 90dp + nav inset, no gutters,
||│  (row bottom padding = nav inset)     │||  bottom corners 0
|+-----------------------------------------+|
```

### 1.2 Z-order (bottom to top)

| # | Layer | Notes |
|---|---|---|
| 0 | Row background `surfaceContainer` | Visible behind the rail and the rounded Scaffold edge |
| 1 | NavigationRail (wide only) | 80dp, transparent surface |
| 2 | Scaffold → NavHost → ScreenSurface → screen | Each screen draws its own top bar (zIndex 5 inside the screen) |
| 3 | DismissUndoBar / floating action host | Inside the Scaffold content Box, bottom-center |
| 4 | Player-expanded scrim | `surfaceContainerLowest@0.35` (API 31+) or `@0.6` (older). Fades in/out with `tween(350)`. A tap collapses the player |
| 5 | Player bottom sheet (mini player when collapsed) | Collapsed top Y = `containerH − 64dp − bottomMargin − 8dp` |
| 6 | Floating bottom nav bar (phones) | Drawn last, so it sits on top of the sheet's transparent container |
| 7 | ModalNavigationDrawer sheet + scrim | Above everything |

### 1.3 Shell constants and inset math

| Name | Value | Meaning |
|---|---|---|
| `MiniPlayerHeight` | 64dp | Collapsed player height |
| `MiniPlayerBottomSpacer` | 8dp | Gap between the mini player and the nav bar |
| `NavBarContentHeight` | 90dp | Nav bar content height (with labels) |
| `NavBarCompactContentHeight` | 64dp | Compact mode (icons only, no labels) |
| `MaxNavigationBarBottomInset` | 96dp | The system nav inset is clamped to 0..96dp, and NaN becomes 0 |
| Rail width | 80dp | |
| Rail breakpoint | window width ≥ 600dp | `isWidthAtLeastBreakpoint(WIDTH_DP_MEDIUM_LOWER_BOUND)` |
| Nav bar corner radius `R` | user setting 0..60dp, stored default 32dp | |
| Nav bar shadow elevation | 3dp | Set via `graphicsLayer.shadowElevation` |
| Mini player max width (rail mode) | 460dp | Centred, with at least 12dp side padding |

Formulas, with `inset = sanitize(WindowInsets.navigationBars.bottom)` and `content = 90dp (or 64dp compact)`:

```
navBarOccupiedHeight  = rail ? 0 : content + inset           // the Scaffold bottomBar Spacer height
navBarSurfaceHeight   = FULL_WIDTH ? content + inset : content
horizontalGutter      = DEFAULT ? (inset > 30dp ? 14dp : inset) : 0dp   // nav bar AND mini player side padding
bottomBarPadding      = animateDp(FULL_WIDTH ? 0 : inset, tween(400))   // gap under the floating bar
innerRowBottomPadding = max(0, inset - bottomBarPadding)                 // = inset only in FULL_WIDTH
visibility            = animateFloat(hidden ? 0 : 1, tween(220, LOSI))
visibleOccupied       = navBarOccupiedHeight * visibility
miniPlayerBottomMargin= rail ? inset : max(visibleOccupied, inset)
sheetCollapsedTargetY = clamp(containerH - miniH - miniPlayerBottomMargin - 8dp, 0, containerH - miniH)
                        // miniH = 64dp if something is loaded and the route allows it, else 0
```

What content padding a screen must add:

| Screen kind | Bottom padding for its scrolling list |
|---|---|
| Root tab (Home) | `innerPadding.bottom + 38dp + (miniPlayerVisible ? 64dp : 0)` |
| Root tab list (Library songs) | scrollbar `bottom = navOccupied + 64dp (if mini) + 16dp` |
| Pushed detail/settings screen (nav bar hidden) | `64dp + WindowInsets.navigationBars.bottom + 16dp` |

### 1.4 Nav-bar visibility rules

- The bar is hidden on every pushed route (settings, details, stats, editors, and so on). Only the three root tabs show it.
- It is also hidden on the Search tab while the search field is active.
- To match a route pattern that contains `{`, the code compares the current route with `startsWith(pattern.substringBefore("{"))`. Plain patterns use exact equality.
- Hiding animates `visibility` 1→0 with `tween(220, LOSI)`. The bar stays composed while `visibility > 0.01`.
- The hide moves the bar down: `translationY = (barHeightPx + 3dp*8 + bottomBarPaddingPx) * hideFraction`, where `hideFraction = max(1 − visibility, playerExpansionFraction (only if something is loaded))`. The bar therefore also slides away as the player sheet expands.
- The mini player is hidden on two routes: the corner-radius preview screen and the full-screen story (Recap) route.
- Rail mode: the rail uses `AnimatedVisibility`. Enter is `expandHorizontally(tween(240, FOSI)) + fadeIn(tween(180))`. Exit is `shrinkHorizontally(tween(200, FOSI)) + fadeOut(tween(140))`. The content's left corner radius animates R↔0 and the mini player's left offset animates 80↔0dp, both with `tween(240, FOSI)`.

### 1.5 Edge-to-edge and status-bar styling

- `enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT), navigationBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT))` and `window.isNavigationBarContrastEnforced = false` (API 29+).
- No Scaffold consumes the status-bar inset for the app. **Each top bar pads `statusBarsPadding()` itself** and paints its own colour behind the status bar.
- `PixelPlayerStatusBarStyle(color)` is a theme helper that top bars call on every composition. It does this in a `SideEffect`:
  ```kotlin
  window.statusBarColor = TRANSPARENT; window.isStatusBarContrastEnforced = false
  WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
      ColorUtils.calculateLuminance(color.toArgb()) > 0.55   // dark icons on light bars
  // optional navigationColor param does the same for the nav bar
  ```
- Haptics are gated app-wide. When the user turns haptics off, `LocalHapticFeedback` is replaced with a no-op, and `rootView.isHapticFeedbackEnabled` is set to match.

### 1.6 Routes (generic)

`sealed class Screen(val route: String)`. Each route with arguments has a `createRoute(...)` builder. Optional arguments are added as `?key=value` only when they are non-null.

| Group | Routes (pattern) | Nav bar |
|---|---|---|
| Root tabs (index order 0,1,2) | `home`, `search`, `library` | shown |
| Settings root | `settings` | hidden |
| Settings subpages (deep-linkable to one row) | `settings_category/{categoryId}?highlightKey={highlightKey}`, `<page>?highlightKey={highlightKey}` (accounts, palette, experimental, lyrics, nav-bar radius, artist settings, equalizer, device capabilities, duplicates) | hidden |
| Detail pages | `playlist_detail/{id}`, `album_detail/{id}`, `artist_detail/{id}`, `genre_detail/{id}`, remote album/artist `.../{browseId}` (Uri-encoded) | hidden |
| Feature pages | `daily_mix`, `recently_played`, `stats`, `recap/{year}`, `dj_space`, `edit_transition?playlistId=`, `about`, `licenses`, `easter_egg`, `updates`, `cloud_downloads`, dashboards, `audio_bookmarks`, `audio_bookmarks/{songId}` | hidden |
| Config editors | `delimiter_config`, `word_delimiter_config`, `excluded_directories` | hidden |

The start destination is read once from preferences (the "launch tab": home, search or library). Nothing is composed until it is known (`startDestination?.let { NavHost(...) }`).

`highlightKey` pattern: settings search deep-links to a page and passes the key of the row to flash or scroll to. The NavHost wraps such pages in `ProvideSettingsHighlight`.

### 1.7 Navigation helpers

```kotlin
// Ignore taps while the current entry is mid-transition (not yet STARTED): prevents double pushes.
private fun NavController.isReadyForNavigation() = runCatching {
    currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true
}.getOrDefault(false)

fun NavController.navigateSafely(route: String, builder: NavOptionsBuilder.() -> Unit = {}): Boolean {
    if (!isReadyForNavigation()) return false
    navigate(route) { launchSingleTop = true; builder() }; return true
}

// Replace the top of a flow (e.g. detail -> detail) instead of stacking
fun NavController.navigateSafelyReplacing(route: String, patternToPop: String) =
    isReadyForNavigation().also { if (it) navigate(route) { launchSingleTop = false; popUpTo(patternToPop) { inclusive = true } } }

// Bottom-bar / rail tabs: keep one copy of each tab, save and restore per-tab state
fun NavController.navigateToTopLevelSafely(route: String): Boolean {
    val start = runCatching { graph.startDestinationId }.getOrNull() ?: return false
    navigate(route) { popUpTo(start) { saveState = true }; launchSingleTop = true; restoreState = true }
    return true
}
```

### 1.8 Screen transitions

**Source:** `presentation/navigation/Transitions.kt`, `AppNavigation.kt:778-847`

Pushed screens use the same four transitions. `TRANSITION_DURATION = 450ms`.

| Easing name | Cubic bezier |
|---|---|
| Emphasized | (0.2, 0, 0, 1) (declared, not used by these four) |
| EmphasizedDecelerate (custom) | (0.2, 0.85, 0.7, 1) |
| EmphasizedAccelerate | (0.3, 0, 0.8, 0.15) |

| Transition | Composition |
|---|---|
| `enter` (new screen pushed in) | slideInHorizontally from **+50% width**, tween 450 Decel; **+** scaleIn from **0.92** (origin centre), tween 450 Decel; **+** fadeIn tween 450 **Accel** |
| `exit` (old screen under a push) | slideOutHorizontally to **−25% width**, tween 450 Accel; **+** fadeOut tween **225** Accel |
| `popEnter` (screen revealed by back) | slideInHorizontally from **−25%**, tween 450 Decel; **+** scaleIn from **0.95**, tween 450 Decel; **+** fadeIn tween 225 Decel |
| `popExit` (screen leaving on back) | slideOutHorizontally to **+50%**, tween 450 Accel; **+** scaleOut to **0.92** (origin centre), tween 450 Accel; **+** fadeOut tween 225 Accel |

Root tab ↔ root tab (bottom-bar switches) is directional and has no scale. Duration 380ms, easing (0.2,0,0,1):

| Direction (by tab index) | Enter | Exit |
|---|---|---|
| Forward (to a higher index) | slideIn from **+50%** (tween 380) + fadeIn (tween 190) | slideOut to **−50%** + fadeOut (190) |
| Backward | slideIn from **−50%** + fadeIn | slideOut to **+50%** + fadeOut |
| One side is not a root tab | falls back to the standard four above | |

ScreenSurface (below) adds depth during these transitions: the covered screen gets rounded corners and a dim.

### 1.9 Bottom fade scrim on root screens

Root screens draw a gradient at the bottom so list content fades out under the floating mini player and nav bar:

```kotlin
val gradientHeight = if (rail) 64.dp + 8.dp + 24.dp            // 96dp
                     else navContentHeight + 64.dp + 8.dp + 8.dp // 170dp (146dp compact)
Box(Modifier.fillMaxWidth().align(Alignment.BottomCenter).height(gradientHeight).background(
    Brush.verticalGradient(colorStops = arrayOf(
        0.0f to Color.Transparent, 0.2f to Color.Transparent,
        0.8f to MaterialTheme.colorScheme.surfaceContainerLowest,
        1.0f to MaterialTheme.colorScheme.surfaceContainerLowest))))
```

### 1.10 Shell recipe

```kotlin
val MiniPlayerHeight = 64.dp; val MiniPlayerBottomSpacer = 8.dp
val NavContentHeight = 90.dp; val NavCompactHeight = 64.dp

data class TopLevelDest(val route: String, val label: String, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int)

@Composable
fun AppShell(
    navController: NavHostController,
    destinations: List<TopLevelDest>,
    hiddenBarRoutes: Set<String>,          // route patterns that hide the bar
    navBarRadius: Dp = 32.dp,
    fullWidthBar: Boolean = false,
    compact: Boolean = false,
    miniPlayer: (@Composable (Modifier) -> Unit)? = null,  // pass null when nothing to show
    navHost: @Composable (PaddingValues) -> Unit,
) {
    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    val rail = currentWindowAdaptiveInfo().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val hide = route != null && hiddenBarRoutes.any { p ->
        if ("{" in p) route.startsWith(p.substringBefore("{")) else route == p }
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().coerceIn(0.dp, 96.dp)
    val content = if (compact) NavCompactHeight else NavContentHeight
    val occupied = if (rail) 0.dp else content + inset
    val gutter = if (!fullWidthBar) (if (inset > 30.dp) 14.dp else inset) else 0.dp
    val bottomGap by animateDpAsState(if (fullWidthBar) 0.dp else inset, tween(400))
    val vis by animateFloatAsState(if (hide) 0f else 1f, tween(220, easing = LinearOutSlowInEasing))
    val miniBottom = if (rail) inset else maxOf(occupied * vis, inset)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
            if (rail) AnimatedVisibility(!hide,
                enter = expandHorizontally(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                exit = shrinkHorizontally(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(140))) {
                AppNavigationRail(navController, destinations, route)
            }
            val railRadius by animateDpAsState(if (rail && !hide) navBarRadius else 0.dp, tween(240, easing = FastOutSlowInEasing))
            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .then(if (rail) Modifier.clip(RoundedCornerShape(topStart = railRadius, bottomStart = railRadius)) else Modifier),
                bottomBar = { if (!rail && (vis > 0.01f)) Spacer(Modifier.fillMaxWidth().height(occupied)) },
            ) { inner -> Box(Modifier.fillMaxSize()) { navHost(inner) } }
        }
        miniPlayer?.invoke(
            Modifier.align(Alignment.BottomCenter)
                .padding(horizontal = gutter)
                .padding(bottom = miniBottom + MiniPlayerBottomSpacer)
                .height(MiniPlayerHeight)
        )
        if (!rail && vis > 0.01f) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(occupied).clipToBounds()) {
                FloatingNavBarContainer(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    visibility = { vis }, bottomGap = bottomGap, gutter = gutter,
                    height = if (fullWidthBar) content + inset else content,
                    topRadius = if (fullWidthBar) navBarRadius else if (miniPlayer != null) 10.dp else navBarRadius,
                    bottomRadius = if (fullWidthBar) 0.dp else navBarRadius,
                ) {
                    BottomNavItemsRow(navController, destinations, route, compact,
                        fullWidth = fullWidthBar, innerBottomPadding = (inset - bottomGap).coerceAtLeast(0.dp))
                }
            }
        }
    }
}
```

**Porting notes:** keep the "spacer in `bottomBar`, real bar drawn on top" trick whenever a bottom sheet or overlay shares the bottom strip. Without it the bar stops receiving taps. Every new pushed route must go into `hiddenBarRoutes`. Root screens must add the mini-player height themselves, because only the nav bar is in `innerPadding`.

---

## ScreenSurface (depth wrapper)

**Source:** `presentation/components/ScreenWrapper.kt:22-132`
**Use for:** wrap every NavHost destination so the screen underneath a push or a back gesture gets rounded corners and a dim, which makes the stack look like layered cards.

**Anatomy:**
```
┌ Box(fillMaxSize, graphicsLayer{shape=Rounded(r), clip}, bg=background) ┐
│  content()                                                            │
│  Box(fillMaxSize, alpha=dim, bg=Black)   ← dim overlay on top        │
└───────────────────────────────────────────────────────────────────────┘
```

**Specs:**

| Property | Value |
|---|---|
| Background | `colorScheme.background` |
| Corner radius when the entry is not RESUMED | **32dp** (`RoundedCornerShape`, not smooth) |
| Dim colour | `Color.Black` at alpha **0.4** |
| Animation (both) | `tween(400, FastOutSlowInEasing)` |
| Compositing | `CompositingStrategy.Offscreen` while depth effects are active, else `Auto` |
| Clip | only when the radius is > 0.5dp |

**States & motion:**
- `isResumed` follows the entry's lifecycle (ON_RESUME → true, ON_PAUSE → false). During any transition both screens are paused, so both round to 32dp, then settle back to 0.
- `shouldDim`: this entry is `navController.previousBackStackEntry`, that is, the screen under the top one. This also works during a predictive back gesture. Read `currentBackStackEntryAsState()` in the same scope so the value recomputes.
- Depth effects are **skipped** when this is a root tab and no non-root entry is visible. Tab switches therefore don't round or dim.

**Compose recipe:**
```kotlin
@Composable
fun ScreenSurface(navController: NavController, isRootRoute: (String?) -> Boolean, content: @Composable () -> Unit) {
    val owner = LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) resumed = true else if (e == Lifecycle.Event.ON_PAUSE) resumed = false }
        owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val entry = owner as? NavBackStackEntry
    val visible by navController.visibleEntries.collectAsStateWithLifecycle()
    val current by navController.currentBackStackEntryAsState()
    val depth = !isRootRoute(entry?.destination?.route) || visible.any { !isRootRoute(it.destination.route) }
    val prevId = navController.previousBackStackEntry?.id.also { current }   // re-read on stack change
    val dimTarget = if (depth && entry != null && prevId == entry.id) 0.4f else 0f
    val radius by animateFloatAsState(if (depth && !resumed) 32f else 0f, tween(400, easing = FastOutSlowInEasing))
    val dim by animateFloatAsState(dimTarget, tween(400, easing = FastOutSlowInEasing))
    Box(Modifier.fillMaxSize().graphicsLayer {
        compositingStrategy = if (depth) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        if (depth && radius > 0.5f) { shape = RoundedCornerShape(radius.dp); clip = true } else clip = false
    }.background(MaterialTheme.colorScheme.background)) {
        content()
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }.background(Color.Black))
    }
}
```

**Porting notes:** works as-is with any Navigation-Compose graph. Pass your own "root route" predicate. Use it together with the transitions in §1.8. The scale (0.92/0.95) plus the 32dp corners plus the dim is what gives the "stacked card" depth.

---

## FloatingNavBarContainer

**Source:** `MainActivity.kt:1123-1225` (container), `MainActivity.kt:1320-1411` (`NavBarShapeCache`, `DynamicSmoothCornerShape`)
**Use for:** a floating, rounded bottom navigation bar that pairs visually with a mini player above it, and slides away when hidden or when an overlay expands.

**Anatomy:**
```
 Box(fillMaxWidth, height = occupied, clipToBounds)       ← clips the slide-down
 └ Surface(align BottomCenter, padding(bottom = bottomGap), height = barH,
           padding(horizontal = gutter), shape = Smooth(top,top,bottom,bottom),
           color = surfaceContainer, shadow 3dp)
     └ BottomNavItemsRow
```

**Specs:**

| Property | DEFAULT style | FULL_WIDTH style |
|---|---|---|
| Height | 90dp (64dp compact) | 90dp (64) + system nav inset |
| Side gutter | 14dp if the nav inset is > 30dp (3-button nav), else equal to the inset (gesture nav) | 0 |
| Bottom gap | system nav inset (`animateDp tween(400)` when the style changes) | 0 |
| Top corners | **10dp** while the mini player is showing and not being dismissed; else `R`. `animateDp tween(400)` | `lerp(R, 26dp, playerExpansionFraction)` |
| Bottom corners | `R` (`animateDp tween(400)`) | 0 |
| Shape | Smooth per corner, smoothness 60. Plain `RoundedCornerShape` if the "smooth corners" setting is off | same |
| Colour | `NavigationBarDefaults.containerColor` (= `colorScheme.surfaceContainer`) | same |
| Elevation | `shadowElevation = 3dp` (graphicsLayer), no tonal elevation | same |
| `R` | user value 0..60dp, default 32dp | same |

**States & motion:**
- Hide: `translationY = (measuredHeight + 3dp×8 + bottomGap) × hideFraction`, with `hideFraction = max(1 − visibility, playerExpansion)`. `visibility` uses `tween(220, LOSI)`. Player expansion follows the sheet drag frame by frame.
- Shape caching: the shape object is only rebuilt when the top or bottom radius changes by ≥ 0.5px, so a per-frame `graphicsLayer` doesn't re-allocate outlines. The outline is cached per (size, layoutDirection).
- An unreachable third branch exists in the source (`lerp(R, 26dp, fraction/0.2)`); it only applies to a style that is neither DEFAULT nor FULL_WIDTH.

**Compose recipe:**
```kotlin
@Composable
fun FloatingNavBarContainer(
    modifier: Modifier, visibility: () -> Float, bottomGap: Dp, gutter: Dp, height: Dp,
    topRadius: Dp, bottomRadius: Dp, overlayExpansion: () -> Float = { 0f },
    smooth: Boolean = true, content: @Composable () -> Unit,
) {
    val top by animateDpAsState(topRadius, tween(400))
    val bottom by animateDpAsState(bottomRadius, tween(400))
    var hPx by remember { mutableIntStateOf(0) }
    Surface(
        modifier = modifier.fillMaxWidth()
            .padding(bottom = bottomGap)
            .onSizeChanged { hPx = it.height }
            .graphicsLayer {
                val hide = maxOf(1f - visibility(), overlayExpansion().coerceIn(0f, 1f))
                translationY = (hPx + (3.dp * 8).toPx() + bottomGap.toPx()) * hide
            }
            .height(height)
            .padding(horizontal = gutter)
            .graphicsLayer {
                shape = if (smooth) AbsoluteSmoothCornerShape(
                    cornerRadiusTL = top, smoothnessAsPercentTL = 60, cornerRadiusTR = top, smoothnessAsPercentTR = 60,
                    cornerRadiusBL = bottom, smoothnessAsPercentBL = 60, cornerRadiusBR = bottom, smoothnessAsPercentBR = 60)
                else RoundedCornerShape(top, top, bottom, bottom)
                clip = true
                shadowElevation = 3.dp.toPx()
            },
        color = NavigationBarDefaults.containerColor,
    ) { content() }
}
```

**Porting notes:** if your app has no persistent mini player, use `topRadius = R` all the time. A 10dp top radius only makes sense when another floating card sits 8dp above the bar. For FULL_WIDTH, pass `bottomGap = 0`, `gutter = 0`, and include the inset in the height.

---

## BottomNavItemsRow (`PlayerInternalNavigationBar`)

**Source:** `presentation/components/PlayerInternalNavigationBar.kt:97-252`
**Use for:** the row of top-level destination items inside the floating bar, including tap-to-switch tabs and "double-tap the search tab to focus the search field".

**Anatomy:**
```
Row(fillMaxWidth, SpaceAround, CenterVertically, padding(start/end 10dp, bottom = innerBottom))
  [Item weight 1] [Item weight 1] [Item weight 1]
```

**Specs:**

| Property | Value |
|---|---|
| Horizontal padding | 10dp (DEFAULT), 12dp (FULL_WIDTH) |
| Bottom padding | `max(0, navInset − bottomGap)`, which is the nav inset in FULL_WIDTH and 0 in DEFAULT |
| Arrangement | `SpaceAround`. Each item is `weight(1f)` |
| Selected colour (icon + label) | `colorScheme.primary` |
| Unselected colour | `colorScheme.onSurfaceVariant` |
| Indicator | `colorScheme.secondaryContainer` |
| Icons | outlined drawable when unselected, filled variant when selected (Home: `rounded_home_24` → `home_24_rounded_filled`; Library: `rounded_library_music_24` → `round_library_music_24`; Search uses the same icon for both) |
| Label | shown unless compact mode (`alwaysShowLabel = true`) |
| Enabled | only when `currentRoute != null` |

**States & motion:**
- Tap on an unselected item calls `navigateToTopLevelSafely(route)`. Tap on the selected item does nothing (no scroll-to-top in the source).
- Search tab double tap: two taps within **350ms** (`SystemClock.elapsedRealtime`) fire `onSearchDoubleTap`. If the tab wasn't selected, the app navigates first and fires the callback after a **160ms** delay, so the screen exists by then.

**Compose recipe:**
```kotlin
@Composable
fun BottomNavItemsRow(
    navController: NavController, items: List<TopLevelDest>, currentRoute: String?, compact: Boolean,
    fullWidth: Boolean, innerBottomPadding: Dp, doubleTapRoute: String? = null, onDoubleTap: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var lastTap by remember { mutableLongStateOf(0L) }
    Row(
        Modifier.fillMaxSize().padding(start = if (fullWidth) 12.dp else 10.dp, end = if (fullWidth) 12.dp else 10.dp,
            bottom = innerBottomPadding),
        horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { d ->
            val selected = currentRoute == d.route
            CustomNavigationBarItem(
                selected = selected, enabled = currentRoute != null, compactMode = compact,
                onClick = {
                    val isDouble = d.route == doubleTapRoute && SystemClock.elapsedRealtime() - lastTap <= 350L
                    lastTap = if (d.route == doubleTapRoute && !isDouble) SystemClock.elapsedRealtime() else 0L
                    if (!selected) navController.navigateToTopLevelSafely(d.route)
                    if (isDouble) { if (selected) onDoubleTap() else scope.launch { delay(160); onDoubleTap() } }
                },
                icon = { Icon(painterResource(d.icon), d.label) },
                selectedIcon = { Icon(painterResource(d.selectedIcon), d.label) },
                label = if (compact) null else ({ Text(d.label) }),
                contentDescription = d.label,
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
            )
        }
    }
}
```

**Porting notes:** for a to-do app, the destinations might be Today / Search / Projects. The double-tap hook works for any tab that has a primary text field.

---

## CustomNavigationBarItem

**Source:** `presentation/components/scoped/CustomNavigationBarItem.kt:49-194`
**Use for:** a custom M3-style nav item with a bouncy pill indicator, an icon pop on selection, no ripple, and an optional label.

**Anatomy:**
```
Column(weight 1, fillMaxHeight, Center)        ← clickable(Role.Tab, indication = null)
 ├ Box 64×32 (Center)
 │   ├ AnimatedVisibility(selected): pill 56×32 (64 − 2×4dp padding), radius 16dp, indicatorColor
 │   └ Box 48×24, clip radius 12dp, scale 1.0→1.1  → icon (24dp)
 └ AnimatedVisibility(showLabel): Box(padding top 4dp) → label (labelMedium 13sp)
```

**Specs:**

| Property | Value |
|---|---|
| Indicator box | 64×32dp. The pill inside has 4dp horizontal padding, so it is **56×32dp**, `RoundedCornerShape(16dp)` |
| Icon box | 48×24dp, `RoundedCornerShape(12dp)` clip |
| Label gap | 4dp (top padding) |
| Label style | `typography.labelMedium` with `fontSize = 13.sp`. Weight `Medium` when selected, `Normal` otherwise |
| Default colours | selected icon `onSecondaryContainer`, unselected icon `onSurfaceVariant`, selected text `onSurface`, unselected text `onSurfaceVariant`, indicator `secondaryContainer` (the app bar overrides the selected ones to `primary`) |
| Ripple | none (`indication = null`) |
| Semantics | `Role.Tab`, contentDescription = label |

**States & motion:**

| What | Spec |
|---|---|
| Icon/text colour | `animateColorAsState(tween(150))` |
| Icon scale 1.0 → **1.1** when selected | `spring(0.5 MediumBouncy, 1500 Medium)` |
| Indicator enter | `fadeIn(tween(100)) + scaleIn(spring(0.5, 200 Low))` (bouncy grow from the centre) |
| Indicator exit | `fadeOut(tween(100)) + scaleOut(tween(100, EaseInQuart = (0.5, 0, 0.75, 0)))` |
| Label enter / exit | `fadeIn(tween(200, delay 50))` / `fadeOut(tween(100))` |
| Disabled | not clickable; no visual change |

**Compose recipe:**
```kotlin
private val EaseInQuart = CubicBezierEasing(0.5f, 0f, 0.75f, 0f)

@Composable
fun RowScope.CustomNavigationBarItem(
    selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit, selectedIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true, compactMode: Boolean = false,
    label: (@Composable () -> Unit)? = null, contentDescription: String? = null,
    selectedIconColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    unselectedIconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedTextColor: Color = MaterialTheme.colorScheme.onSurface,
    unselectedTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    indicatorColor: Color = MaterialTheme.colorScheme.secondaryContainer,
) {
    val iconColor by animateColorAsState(if (selected) selectedIconColor else unselectedIconColor, tween(150))
    val textColor by animateColorAsState(if (selected) selectedTextColor else unselectedTextColor, tween(150))
    val scale by animateFloatAsState(if (selected) 1.1f else 1f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    Column(
        modifier.weight(1f).fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled,
                role = Role.Tab, onClick = onClick)
            .semantics { contentDescription?.let { this.contentDescription = it } },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(64.dp, 32.dp), contentAlignment = Alignment.Center) {
            AnimatedVisibility(selected,
                enter = fadeIn(tween(100)) + scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)),
                exit = fadeOut(tween(100)) + scaleOut(tween(100, easing = EaseInQuart))) {
                Box(Modifier.fillMaxSize().padding(horizontal = 4.dp).background(indicatorColor, RoundedCornerShape(16.dp)))
            }
            Box(Modifier.size(48.dp, 24.dp).clip(RoundedCornerShape(12.dp)).graphicsLayer { scaleX = scale; scaleY = scale },
                contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalContentColor provides iconColor) {
                    Box(Modifier.clearAndSetSemantics { }) { if (selected) selectedIcon() else icon() }
                }
            }
        }
        AnimatedVisibility(label != null && !compactMode,
            enter = fadeIn(tween(200, delayMillis = 50)), exit = fadeOut(tween(100))) {
            Box(Modifier.padding(top = 4.dp)) {
                ProvideTextStyle(MaterialTheme.typography.labelMedium.copy(color = textColor, fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal)) { label?.invoke() }
            }
        }
    }
}
```

**Porting notes:** use it in place of `NavigationBarItem` whenever the bar is a custom Surface. It needs `RowScope`. The source applies `weight(1f)` both in the caller and inside the item; once is enough.

---

## AppNavigationRail (`PlayerNavigationRail`)

**Source:** `presentation/components/PlayerNavigationRail.kt:53-170`
**Use for:** replacing the bottom bar on windows that are 600dp or wider, with the same destinations and double-tap behaviour.

**Anatomy:**
```
Surface(width 80dp, fillMaxHeight, transparent, RectangleShape)
 └ Column(padding top = statusBar, bottom = navBar; CenterHorizontally;
          spacedBy(16dp, CenterVertically))      ← items vertically centred
     NavigationRailItem × N
```

**Specs:**

| Property | Value |
|---|---|
| Width | 80dp |
| Container | `Color.Transparent`. The shell Row's `surfaceContainer` shows through. No elevation |
| Item spacing | 16dp, group centred vertically |
| Icon | 24dp, filled drawable when selected |
| Label | `labelMedium` at 12sp, `SemiBold` when selected, `Medium` otherwise. Always shown |
| Colours | selected icon `onSecondaryContainer`, selected text `primary`, unselected icon and text `onSurfaceVariant`, indicator `secondaryContainer` |
| Item | stock M3 `NavigationRailItem` (M3 indicator pill and motion) |

**States & motion:** shown and hidden with `expandHorizontally` / `shrinkHorizontally` (see §1.4). Click logic is identical to BottomNavItemsRow (350ms double tap, 160ms delay).

**Compose recipe:**
```kotlin
@Composable
fun AppNavigationRail(navController: NavController, items: List<TopLevelDest>, currentRoute: String?) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Surface(Modifier.fillMaxHeight().width(80.dp), color = Color.Transparent) {
        Column(Modifier.fillMaxHeight().padding(top = top, bottom = bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            items.forEach { d ->
                val sel = currentRoute == d.route
                NavigationRailItem(
                    selected = sel, enabled = currentRoute != null,
                    onClick = { if (!sel) navController.navigateToTopLevelSafely(d.route) },
                    icon = { Icon(painterResource(if (sel) d.selectedIcon else d.icon), d.label, Modifier.size(24.dp)) },
                    label = { Text(d.label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium)) },
                    alwaysShowLabel = true,
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer))
            }
        }
    }
}
```

**Porting notes:** put the rail in a `Row` whose background is `surfaceContainer`, and clip the content next to it on its start side (start corners = R). That gives the "content card next to the rail" look.

---

## AppSidebarDrawer

**Source:** `presentation/components/AppSidebarDrawer.kt:71-426`
**Use for:** a modal side drawer of shortcuts, opened from a menu button (not from an edge swipe), with an M3-style predictive-back shrink and a dialog to pick which shortcuts show.

**Anatomy:**
```
ModalDrawerSheet 300dp, surfaceContainerLow
 └ Column(statusBarsPadding, padding h16)
    ├ Row(padding v24 h8): [Title headlineMedium Bold / tagline bodyMedium]  (✎ 36dp circle)
    ├ Divider (outlineVariant@0.5, padding v8)
    ├ Spacer 8
    ├ DrawerItem × enabled shortcuts (Home, Stats, Equalizer, Bookmarks)
    ├ Spacer(weight 1)
    ├ Divider
    ├ DrawerItem Settings
    └ Spacer 24
```

**Specs:**

| Property | Value |
|---|---|
| Sheet width | 300dp, fillMaxHeight |
| Sheet colour | `colorScheme.surfaceContainerLow`. Shape: M3 default `ModalDrawerSheet` (end corners rounded) |
| Bleed | `drawBehind` paints a 60dp rect of the sheet colour **off-screen** (left of the sheet in LTR). Its purpose is to hide the gap when the sheet scales or springs during predictive back |
| Title | `headlineMedium`, `Bold`, `onSurface`. Tagline `bodyMedium`, `onSurfaceVariant`, 4dp gap |
| Edit button | `IconButton` 36dp, `CircleShape`, bg `surfaceContainerHighest@0.5`, `Icons.Rounded.Edit` 18dp tinted `primary` |
| Divider | `HorizontalDivider`, `outlineVariant@0.5`, vertical padding 8dp |
| Item | `NavigationDrawerItem`, shape `RoundedCornerShape(16dp)`, vertical padding 4dp, label `labelLarge` |
| Item colours | selected container `primaryContainer`, selected icon and text `onPrimaryContainer`; unselected container transparent, unselected icon and text `onSurfaceVariant` |
| Icons | `Icons.Rounded.Home`, `.BarChart`, `.GraphicEq`, `.Bookmark`, settings drawable |
| Config dialog | `AlertDialog`, shape 28dp, container `surfaceContainerHigh`. Rows: `Checkbox` + `bodyLarge` text, row clip 8dp, padding v8 h4, spacing 12dp, list spacing 8dp. Buttons: "Save" (TextButton, Bold) and "Cancel" |

**States & motion:**

| What | Spec |
|---|---|
| Open / close (programmatic) | `drawerState.animateTo(target, spring(1.0 NoBouncy, 400 MediumLow))` |
| Gestures | `gesturesEnabled = drawerState.isOpen`: swipe or scrim tap can close it, but an edge swipe never opens it (that would conflict with system back) |
| Predictive back (API 34+) | progress p ∈ 0..1: `scale = 1 − 0.08p`, pivot at the screen-edge side (x = 0 in LTR, 1 in RTL; y = 0.5), `translationX = −16dp·p` (LTR; +16dp RTL), `alpha = 1 − 0.15p` |
| Back commit | animate p → 1 with `MotionScheme.expressive().fastSpatialSpec()`, then `drawerState.close()`, then snap p to 0 |
| Back cancel | animate p → 0 with the same spec |
| Below API 34 | plain `BackHandler` closes the drawer |
| Selecting a destination | close the drawer (spring above) and navigate at the same time. Home uses `popUpTo(home){inclusive}` |

**Compose recipe:**
```kotlin
@Composable
fun AppSidebarDrawer(
    drawerState: DrawerState, header: @Composable () -> Unit,
    items: @Composable ColumnScope.() -> Unit, footer: @Composable ColumnScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    var p by remember { mutableFloatStateOf(0f) }
    val dir = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f
    ModalNavigationDrawer(
        drawerState = drawerState, gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            val bg = MaterialTheme.colorScheme.surfaceContainerLow
            ModalDrawerSheet(
                Modifier.width(300.dp).fillMaxHeight()
                    .graphicsLayer {
                        val s = 1f - p * 0.08f; scaleX = s; scaleY = s
                        transformOrigin = TransformOrigin(if (dir < 0) 0f else 1f, 0.5f)
                        translationX = dir * p * 16.dp.toPx(); alpha = 1f - p * 0.15f
                    }
                    .drawBehind {
                        val bleed = 60.dp.toPx()
                        drawRect(bg, topLeft = Offset(if (dir < 0) -bleed else size.width, 0f), size = Size(bleed, size.height))
                    },
                drawerContainerColor = bg,
            ) {
                Column(Modifier.fillMaxHeight().statusBarsPadding().padding(horizontal = 16.dp)) {
                    header()
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                    Spacer(Modifier.height(8.dp)); items(); Spacer(Modifier.weight(1f))
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                    footer(); Spacer(Modifier.height(24.dp))
                }
            }
        }, content = content)

    val scope = rememberCoroutineScope(); val anim = remember { Animatable(0f) }
    val spec = remember { MotionScheme.expressive().fastSpatialSpec<Float>() }
    if (Build.VERSION.SDK_INT >= 34) PredictiveBackHandler(enabled = drawerState.isOpen) { flow ->
        try {
            flow.collect { anim.snapTo(it.progress); p = it.progress }
            scope.launch { anim.animateTo(1f, spec) { p = value }; drawerState.close(); anim.snapTo(0f); p = 0f }
        } catch (_: CancellationException) { scope.launch { anim.animateTo(0f, spec) { p = value } } }
    } else BackHandler(drawerState.isOpen) { scope.launch { drawerState.close() } }
}

@Composable
fun DrawerItem(icon: Painter, label: String, selected: Boolean, onClick: () -> Unit) = NavigationDrawerItem(
    icon = { Icon(icon, label) }, label = { Text(label, style = MaterialTheme.typography.labelLarge) },
    selected = selected, onClick = onClick, modifier = Modifier.padding(vertical = 4.dp),
    shape = RoundedCornerShape(16.dp),
    colors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
        unselectedContainerColor = Color.Transparent,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant))
```

**Porting notes:** the drawer wraps the whole shell (outermost). Open it from a `Menu` FilledIconButton in the root top bar. Store the enabled shortcut keys as a `Set<String>` preference.

---

## ExpressiveTopBarContent

**Source:** `presentation/components/ExpressiveTopBarContent.kt:39-204`
**Use for:** the title block of a collapsing header. A big bold title sits at the bottom-left when expanded and shrinks into the toolbar row when collapsed, with optional subtitle and supporting content that fade out. Long titles are narrowed with the variable font's width axis instead of being truncated.

**Anatomy:**
```
BoxWithConstraints(fillMaxSize)
 └ Box(align = BiasAlignment(-1, lerp(+1 → collapsedBias(-1), f)),
       height = lerp(88dp → 56dp, f), padding(start lerp 16→56, end lerp 24→24))
     └ Column(align CenterStart)
         ├ Title  (scale lerp 1.2→0.8, Bold, width-axis compressed)
         ├ Subtitle labelLarge, alpha 1−f
         └ supportingContent, alpha 1−f
```

**Specs:**

| Param | Default | Notes |
|---|---|---|
| `collapseFraction` f | 0 = expanded, 1 = collapsed | clamped |
| Title start padding | 16dp → 56dp (CollapsibleCommonTopBar uses 20 → 68) | `lerp` |
| Title end padding | 24dp → 24dp | |
| Title container height | 88dp → 56dp | |
| Vertical bias | +1 (bottom) → `collapsedTitleVerticalBias` (−1, top) | |
| Title style | `typography.headlineMedium`, **Bold**, `lineHeight = 1.1 × fontSize` | |
| Title font size | `(titleFontSizeRange?.lerp ?: style.fontSize) × lerp(1.2, 0.8, f)` | |
| Title font | Google Sans Flex variable: `wght = 700`, `wdth` = resolved, **ROND 100, XTRA 520, YOPQ 90, YTLC 505** | falls back to the system font when "use system font" is on |
| Width compression | `wdth = clamp(100 × availableWidth / naturalWidth, minAxis, 100)`, rounded to an integer. `minAxis = 78` by default. Can be enabled separately for the expanded and collapsed states (lerped). Optional `titleWidthCompressionThreshold` caps the target width | text measured with `rememberTextMeasurer`, single line |
| Max lines | 2 (CollapsibleCommonTopBar passes 1). Ellipsis overflow | |
| Subtitle | `labelLarge`, `onSurfaceVariant`. Max lines switch from expanded to collapsed value at f = 0.5 | |
| Marquee | when `marqueeCollapsedTitle && maxLines == 1 && f == 1`: `basicMarquee(iterations = 1, velocity = 36.dp)` with Clip overflow | |
| Title transform origin | (0, 0.5) | |

**Compose recipe:**
```kotlin
@Composable
fun ExpressiveTopBarContent(
    title: String, collapseFraction: Float, modifier: Modifier = Modifier, subtitle: String? = null,
    startPadding: Pair<Dp, Dp> = 16.dp to 56.dp, endPadding: Pair<Dp, Dp> = 24.dp to 24.dp,
    heightRange: Pair<Dp, Dp> = 88.dp to 56.dp, titleStyle: TextStyle = MaterialTheme.typography.headlineMedium,
    scaleRange: Pair<Float, Float> = 1.2f to 0.8f, maxLines: Int = 2, minWidthAxis: Float = 78f,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    supportingContent: (@Composable () -> Unit)? = null,
) {
    val f = collapseFraction.coerceIn(0f, 1f)
    val start = lerp(startPadding.first, startPadding.second, f)
    val end = lerp(endPadding.first, endPadding.second, f)
    val size = titleStyle.fontSize * lerp(scaleRange.first, scaleRange.second, f)
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val availPx = with(density) { (maxWidth - start - end).coerceAtLeast(0.dp).roundToPx() }
        val base = titleStyle.copy(fontSize = size, lineHeight = size * 1.1f, fontWeight = FontWeight.Bold,
            fontFamily = flexFamily(FontWeight.Bold, 100f))
        val natural = remember(title, base) { measurer.measure(AnnotatedString(title), base, maxLines = 1, softWrap = false).size.width }
        val axis = if (availPx > 0 && natural > availPx)
            (100f * availPx / natural).coerceIn(minWidthAxis, 100f).roundToInt().toFloat() else 100f
        Box(Modifier.align(BiasAlignment(-1f, lerp(1f, -1f, f))).height(lerp(heightRange.first, heightRange.second, f))
            .fillMaxWidth().padding(start = start, end = end)) {
            Column(Modifier.align(Alignment.CenterStart)) {
                Text(title, style = base.copy(fontFamily = flexFamily(FontWeight.Bold, axis)), color = contentColor,
                    maxLines = maxLines, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrEmpty()) Text(subtitle, style = MaterialTheme.typography.labelLarge,
                    color = subtitleColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(1f - f))
                supportingContent?.let { Box(Modifier.alpha(1f - f)) { it() } }
            }
        }
    }
}

@OptIn(ExperimentalTextApi::class)
@Composable
fun flexFamily(weight: FontWeight, widthAxis: Float) = remember(weight, widthAxis) {
    FontFamily(Font(R.font.gflex_variable, weight = weight, variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight), FontVariation.width(widthAxis.coerceIn(1f, 100f)),
        FontVariation.Setting("ROND", 100f), FontVariation.Setting("XTRA", 520f),
        FontVariation.Setting("YOPQ", 90f), FontVariation.Setting("YTLC", 505f))))
}
```

**Porting notes:** this needs the Google Sans Flex variable font (`gflex_variable.ttf`) in `res/font`. Without it the width axis does nothing and the title just ellipsizes. Feed `collapseFraction` from the controller in the next section.

---

## CollapsibleCommonTopBar

**Source:** `presentation/components/CollapsibleCommonTopBar.kt:31-138`. Collapse controller pattern: `presentation/screens/AccountsScreen.kt:133-307` (the same pattern is copied into about 10 settings and detail screens)
**Use for:** the standard header of every pushed screen (settings pages, details). It is a tall title header that collapses into a 64dp toolbar with a back button.

**Anatomy:**
```
Box(fillMaxWidth, height = headerHeight (animated), bg = surfaceContainerHigh@clamp(2f), zIndex 5)
 └ Box(fillMaxSize, statusBarsPadding)
    ├ (←) FilledIconButton TopStart, padding(start 12, top 4), surfaceContainerLow / onSurface
    ├ actions Row  TopEnd, padding(top 4)
    └ ExpressiveTopBarContent (start 20→68dp, end 24, height 88→56, scale 1.2→0.8, maxLines 1)

Expanded (f=0): height 180dp            Collapsed (f=1): height 64dp + statusBar
┌──────────────────────────┐            ┌──────────────────────────┐
│ (←)                  [⋮] │            │ (←)  Title           [⋮] │
│                          │            └──────────────────────────┘
│ Big Title                │
└──────────────────────────┘
```

**Specs:**

| Property | Value |
|---|---|
| Max height | **180dp** (includes the status bar area) |
| Min height | **64dp + status-bar inset** |
| Background | `containerColor` if given, else `surfaceContainerHigh` at alpha `clamp(f × 2, 0, 1)`, so it is fully opaque by half collapse |
| Status bar | `PixelPlayerStatusBarStyle(background composited over surface)` |
| Back button | `FilledIconButton` (40dp M3 default), container `surfaceContainerLow`, content `onSurface`, `Icons.AutoMirrored.Rounded.ArrowBack` |
| Title | see ExpressiveTopBarContent. Start padding 20 → **68dp** so the collapsed title clears the back button |
| Content padding the screen uses | list `contentPadding.top = currentHeaderHeight + 8dp`, horizontal 16dp, items `spacedBy(14dp)`, bottom `64dp + navInset + 16dp` |

**States & motion (collapse controller):**
- `collapseFraction = 1 − clamp((height − min) / (max − min))`
- A `NestedScrollConnection.onPreScroll` is attached to the parent Box:
  - When scrolling up (finger down) while the list is not at its top, it consumes nothing, so the list scrolls first.
  - Otherwise `newH = clamp(h + dy, min, max)`, then `snapTo(newH)`, and it consumes `newH − h`. Exception: it consumes nothing when scrolling down and already at the minimum.
- When the scroll stops (`isScrollInProgress` becomes false), it snaps to the closer end. It expands only if `h > (min+max)/2` and the list is at item 0 offset 0; otherwise it collapses. Animation: `spring(stiffness = StiffnessMedium 1500)`, default damping 1.0.

**Compose recipe:**
```kotlin
@Composable
fun rememberCollapsingHeader(listState: LazyListState, max: Dp = 180.dp): CollapsingHeader {
    val density = LocalDensity.current
    val min = 64.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val minPx = with(density) { min.toPx() }; val maxPx = with(density) { max.toPx() }
    val height = remember { Animatable(maxPx) }; val scope = rememberCoroutineScope()
    val connection = remember(minPx, maxPx) { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y; val down = dy < 0
            if (!down && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) return Offset.Zero
            val prev = height.value; val next = (prev + dy).coerceIn(minPx, maxPx)
            if ((next - prev).roundToInt() != 0) scope.launch { height.snapTo(next) }
            return if (down && next == minPx) Offset.Zero else Offset(0f, next - prev)
        }
    } }
    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress) {
            val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            val target = if (height.value > (minPx + maxPx) / 2 && atTop) maxPx else minPx
            if (height.value != target) height.animateTo(target, spring(stiffness = Spring.StiffnessMedium))
        }
    }
    val fraction = 1f - ((height.value - minPx) / (maxPx - minPx)).coerceIn(0f, 1f)
    return CollapsingHeader(with(density) { height.value.toDp() }, fraction, connection)
}
data class CollapsingHeader(val height: Dp, val fraction: Float, val connection: NestedScrollConnection)

@Composable
fun CollapsibleCommonTopBar(
    title: String, collapseFraction: Float, headerHeight: Dp, onBackClick: () -> Unit,
    subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {},
) {
    val bg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = (collapseFraction * 2f).coerceIn(0f, 1f))
    PixelPlayerStatusBarStyle(bg.compositeOver(MaterialTheme.colorScheme.surface))
    Box(Modifier.fillMaxWidth().height(headerHeight).background(bg).zIndex(5f)) {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            FilledIconButton(onBackClick, Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 4.dp).zIndex(1f),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
            }
            Row(Modifier.align(Alignment.TopEnd).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
            ExpressiveTopBarContent(title, collapseFraction, Modifier.fillMaxSize(), subtitle,
                startPadding = 20.dp to 68.dp, maxLines = 1)
        }
    }
}

// Usage
val list = rememberLazyListState(); val h = rememberCollapsingHeader(list)
Box(Modifier.nestedScroll(h.connection).fillMaxSize()) {
    LazyColumn(state = list, contentPadding = PaddingValues(top = h.height + 8.dp, start = 16.dp, end = 16.dp,
        bottom = 64.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) { /* rows */ }
    CollapsibleCommonTopBar("Settings", h.fraction, h.height, onBackClick = { /* pop */ })
}
```

**Porting notes:** the bar overlays the list, which has top padding equal to the live header height, rather than sitting in a Scaffold slot. That is what lets the list scroll under the transparent expanded header. Detail screens can pass `supportingContent` (chips, stats) that fades with `1 − f`.

---

## HomeGradientTopBar

**Source:** `presentation/components/GradientTopBar.kt:239-351`
**Use for:** the root screen's transparent top bar. It holds a menu button and a status pill on the left and round action buttons on the right, and it fills in with a solid colour once the user scrolls.

**Anatomy:**
```
TopAppBar(title empty, transparent; bg = surfaceContainerHighest@alpha)
 ├ navigationIcon: Row(start 12dp, spacedBy 4dp) [(≡)] [( Stable )]
 └ actions:        Row(end 14dp)                [(☁)] [(📰)] [(⚙)]
```

**Specs:**

| Property | Value |
|---|---|
| Base | M3 `TopAppBar` (64dp), `containerColor = Transparent` |
| Background | `surfaceContainerHighest` with alpha animated 0 ↔ 1, `tween(300)` |
| Scrolled trigger | `firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 180dp` |
| Status bar | `PixelPlayerStatusBarStyle(surfaceContainerHighest)`, always |
| Round buttons | `FilledIconButton`, container `surfaceContainerHigh`, content `onSurface`. Icons: `Icons.Rounded.Menu`, `Icons.Rounded.Cloud`, a newspaper drawable, a settings drawable |
| Pill | `FilledTonalButton`, `CircleShape`, padding h14 v10, container `surfaceContainerHigh`, text `titleSmall` SemiBold (the build channel, e.g. "Stable"/"Alpha"/"Debug") |
| Spacing | 4dp between the left items. No explicit spacing between the actions (the 48dp touch targets around 40dp buttons give about 8dp of visual gap) |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootTopBar(isScrolled: Boolean, onMenu: () -> Unit, pillText: String, onPill: () -> Unit,
               actions: List<Pair<ImageVector, () -> Unit>>) {
    val bg = MaterialTheme.colorScheme.surfaceContainerHighest
    PixelPlayerStatusBarStyle(bg)
    val a by animateFloatAsState(if (isScrolled) 1f else 0f, tween(300))
    val btn = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurface)
    TopAppBar(
        modifier = Modifier.background(bg.copy(alpha = a)), title = {},
        navigationIcon = { Row(Modifier.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(onMenu, colors = btn) { Icon(Icons.Rounded.Menu, "Open menu") }
            FilledTonalButton(onPill, shape = CircleShape, contentPadding = PaddingValues(14.dp, 10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface)) {
                Text(pillText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
        } },
        actions = { Row(Modifier.padding(end = 14.dp)) {
            actions.forEach { (icon, click) -> FilledIconButton(click, colors = btn) { Icon(icon, null) } } } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent))
}
// isScrolled = derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 180.dp.toPx() }
```

**Porting notes:** put it in the root screen's own `Scaffold(topBar = …)`. The list uses `contentPadding.top = innerPadding.top`, `spacedBy(24dp)`, and the bottom padding from §1.3.

---

## GenreGradientTopBar

**Source:** `presentation/components/GradientTopBar.kt:186-236`
**Use for:** a category or collection page whose header carries that item's colour as a vertical gradient, with a large collapsing title.

**Specs:**

| Property | Value |
|---|---|
| Base | M3 `LargeTopAppBar(scrollBehavior)`, `expandedHeight = 160dp` |
| Background | `Brush.verticalGradient(listOf(startColor, endColor))` applied on the bar's modifier. Bar colours: container and scrolledContainer `Transparent` |
| Title | `Text(padding start 6dp, color = contentColor, fontFamily = RoundedSans)` |
| Nav icon | `IconButton(padding start 10dp)` whose **container = contentColor** and icon `ArrowBack` tinted **startColor**, so it reads as an inverted chip |
| Status bar | `PixelPlayerStatusBarStyle(startColor)` |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradientLargeTopBar(title: String, start: Color, end: Color, content: Color,
                        scrollBehavior: TopAppBarScrollBehavior, onBack: () -> Unit) {
    val brush = remember(start, end) { Brush.verticalGradient(listOf(start, end)) }
    PixelPlayerStatusBarStyle(start)
    LargeTopAppBar(
        scrollBehavior = scrollBehavior, expandedHeight = 160.dp, modifier = Modifier.background(brush),
        title = { Text(title, Modifier.padding(start = 6.dp), color = content, fontFamily = RoundedSans) },
        navigationIcon = { IconButton(onBack, Modifier.padding(start = 10.dp),
            colors = IconButtonDefaults.iconButtonColors(containerColor = content)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = start) } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent))
}
```

**Porting notes:** good for tag or label pages in a to-do app (label colour → `start`, `surface` → `end`).

---

## Library header: large title + pill tab row

**Source:** `presentation/screens/LibraryScreen.kt:800-1030` (header and content sheet), `:1531` (pager), `:1796-1812` (bottom scrim)
**Use for:** a root screen with several categories. It has a tinted header, a big wordmark title, round actions, a scrollable row of pill tabs, and below them a rounded "sheet" that holds a `HorizontalPager` of tab contents.

**Anatomy:**
```
Scaffold(bg = verticalGradient(tint → transparent))
├ topBar: Column(bg = primaryContainer@0.4)
│   ├ TopAppBar: "Library" (RoundedSans ExtraBold 40sp primary)   [(🔖)] [(⚙)]  end 14dp
│   └ PrimaryScrollableTabRow(edgePadding 12, no indicator, no divider)
│        (SONGS) ( ALBUMS ) ( ARTISTS ) ( PLAYLISTS ) ... (✎)     ← TabAnimation pills
└ content: Column(bg = primaryContainer@0.4)
    └ Surface(surface, shape = Smooth(TL 34, TR 34, BR 0, BL 0))   ← rounded sheet
        ├ sort/filter row ...
        └ HorizontalPager(padding top 8dp, beyondViewportPageCount = 1)
  + bottom fade scrim (§1.9) over everything
```
In "compact pill" navigation mode, the TopAppBar title becomes a **CompactPillTitle**, the tab row is replaced with **CompactPagerIndicator** (padding top 8 bottom 10), and the pager becomes infinite (wraps around).

**Specs:**

| Property | Value |
|---|---|
| Screen bg gradient | dark theme: `primaryContainer@0.5 → Transparent`; light: `onPrimaryContainer@0.2 → Transparent` (vertical) |
| Header container | `primaryContainer@0.4` (top bar Column and the content Column behind the sheet) |
| Wordmark | `RoundedSans`, `ExtraBold`, 40sp, letterSpacing 1sp, `primary`, padding start 8dp |
| Action buttons | `FilledIconButton`, `primaryContainer` / `onPrimaryContainer`, `Icons.Rounded.Bookmark` + settings drawable. The last one has end padding 14dp |
| TopAppBar colours | container and scrolledContainer `Transparent` |
| Tab row | `PrimaryScrollableTabRow(containerColor = Transparent, edgePadding = 12dp, indicator = {} (hidden; a 3dp primary PrimaryIndicator exists behind a false flag), divider = {})` |
| Tab label | uppercased, `labelLarge`, `Bold` when selected, `Medium` otherwise |
| Trailing tab | "edit tabs" pill (index −1, never selected) with `Icons.Default.Edit` tinted `onSurface@0.9`; opens a reorder sheet |
| Content sheet | `Surface(color = surface)`, `Smooth(34dp)` top corners, square bottom |
| Pager | `HorizontalPager(pageSpacing 0, beyondViewportPageCount 1, key = page)`, top padding 8dp |
| Tab click | `pagerState.animateScrollToPage(target)`. In infinite mode the target is the nearest equivalent page (current base ±tabCount) |
| Infinite pager start | `Int.MAX_VALUE/2 − (Int.MAX_VALUE/2 mod n) + selectedIndex`; `tabIndex = page mod n` |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabbedRootScreen(title: String, tabs: List<String>, actions: @Composable RowScope.() -> Unit,
                     page: @Composable (Int) -> Unit) {
    val pager = rememberPagerState { tabs.size }; val scope = rememberCoroutineScope()
    val dark = isSystemInDarkTheme()
    val tint = if (dark) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .5f)
               else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .2f)
    val header = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .4f)
    Scaffold(
        modifier = Modifier.background(Brush.verticalGradient(listOf(tint, Color.Transparent))),
        topBar = { Column(Modifier.background(header)) {
            TopAppBar(
                title = { Text(title, Modifier.padding(start = 8.dp), fontFamily = RoundedSans, fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary, fontSize = 40.sp, letterSpacing = 1.sp) },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent))
            PrimaryScrollableTabRow(selectedTabIndex = pager.currentPage, containerColor = Color.Transparent,
                edgePadding = 12.dp, indicator = {}, divider = {}) {
                tabs.forEachIndexed { i, t ->
                    TabAnimation(index = i, selectedIndex = pager.currentPage, title = t,
                        onClick = { scope.launch { pager.animateScrollToPage(i) } }) {
                        Text(t.uppercase(), style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (pager.currentPage == i) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        } },
    ) { inner ->
        Column(Modifier.padding(top = inner.calculateTopPadding()).fillMaxSize().background(header)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface,
                shape = AbsoluteSmoothCornerShape(cornerRadiusTL = 34.dp, smoothnessAsPercentTL = 60,
                    cornerRadiusTR = 34.dp, smoothnessAsPercentTR = 60, cornerRadiusBR = 0.dp, smoothnessAsPercentBR = 60,
                    cornerRadiusBL = 0.dp, smoothnessAsPercentBL = 60)) {
                HorizontalPager(pager, Modifier.fillMaxSize().padding(top = 8.dp), beyondViewportPageCount = 1) { page(it) }
            }
        }
    }
}
```

**Porting notes:** for a to-do app the tabs could be Today / Upcoming / Done / Projects. Keep the 34dp rounded sheet under the tinted header; that is the signature look. Add the bottom scrim (§1.9) over the whole screen.

---

## TabAnimation (pill tab)

**Source:** `presentation/screens/TabAnimation.kt:32-121`
**Use for:** a pill-shaped tab for scrollable tab rows. When selected it fills with the accent colour and does a small horizontal "pop", and its direct neighbours nudge away from it.

**Anatomy:** `Tab(modifier = padding(5dp) → graphicsLayer(scaleX, translationX) → clip(Circle) → background(pill))` with `text = content`.

**Specs:**

| Property | Value |
|---|---|
| Outer padding | 5dp all sides |
| Shape | `CircleShape` clip + `RoundedCornerShape(50)` background (pill) |
| Selected | bg `primary`, content `onPrimary` |
| Unselected | bg `surface`, content `onSurface@0.9` |
| Colour animation | `animateColorAsState(tween(200))` |
| Tab content height | M3 `Tab` with text: 48dp min |
| Haptic | `HapticFeedbackType.TextHandleMove` on click |

**States & motion** (run on each `selectedIndex` change, never on first composition):

| Who | Animation (each leg `tween(250, FOSI)`) |
|---|---|
| Newly selected tab | `scaleX` 1 → **1.05** → 1. Only X; Y is untouched |
| Neighbour (index distance exactly 1) | `translationX` 0 → **12px × direction** → 0, where direction = sign(index − selected), so it moves away from the selected tab. **Pixels, not dp** |
| Other tabs | snap to scale 1, offset 0 |

**Compose recipe:**
```kotlin
@Composable
fun TabAnimation(
    index: Int, selectedIndex: Int, title: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    selectedColor: Color = MaterialTheme.colorScheme.primary, onSelectedColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedColor: Color = MaterialTheme.colorScheme.surface,
    onUnselectedColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val selected = index == selectedIndex
    val scale = remember { Animatable(1f) }; val dx = remember { Animatable(0f) }
    var primed by remember { mutableStateOf(false) }
    val spec = tween<Float>(250, easing = FastOutSlowInEasing)
    val bg by animateColorAsState(if (selected) selectedColor else unselectedColor, tween(200))
    val fg by animateColorAsState(if (selected) onSelectedColor else onUnselectedColor, tween(200))
    LaunchedEffect(selectedIndex) {
        if (!primed) { primed = true; return@LaunchedEffect }
        if (selected) launch { scale.animateTo(1.05f, spec); scale.animateTo(1f, spec) } else scale.snapTo(1f)
        val d = index - selectedIndex
        if (!selected && abs(d) == 1) launch { dx.animateTo(12f * sign(d.toFloat()), spec); dx.animateTo(0f, spec) }
        else dx.snapTo(0f)
    }
    Tab(
        selected = selected, text = content,
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
        selectedContentColor = fg, unselectedContentColor = fg,
        modifier = modifier.padding(5.dp)
            .graphicsLayer { scaleX = scale.value; translationX = dx.value }
            .clip(CircleShape).background(bg, RoundedCornerShape(50)),
    )
}
```

**Porting notes:** use it inside `PrimaryScrollableTabRow(indicator = {}, divider = {})`. It also works as a filter-chip row.

---

## CompactPagerIndicator

**Source:** `presentation/screens/LibraryScreen.kt:2245-2281`
**Use for:** a small dot or pill pager indicator under a compact header.

**Specs:** a centred Row. Each dot is `height 4dp`, `width 22dp` when selected and `10dp` otherwise, horizontal padding 3dp, `CircleShape`, colour `primary` at alpha 1 (selected) or 0.35. Width and alpha use the default `animateDpAsState` / `animateFloatAsState` springs. Hidden when there are 1 or fewer pages. The index wraps with a positive modulo.

```kotlin
@Composable
fun CompactPagerIndicator(current: Int, count: Int, modifier: Modifier = Modifier) {
    if (count <= 1) return
    val safe = ((current % count) + count) % count
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val w by animateDpAsState(if (i == safe) 22.dp else 10.dp)
            val a by animateFloatAsState(if (i == safe) 1f else 0.35f)
            Box(Modifier.padding(horizontal = 3.dp).height(4.dp).width(w).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = a)))
        }
    }
}
```

---

## CompactPillTitle

**Source:** `presentation/screens/LibraryScreen.kt:2399-2648` (`LibraryNavigationCompactTitle`)
**Use for:** a single large section title in a pill that you tap to open a switcher and swipe to change pages. It squeezes itself to fit with variable-font axes instead of ellipsizing.

**Anatomy:** `Box(fillMaxWidth; tap → onClick; horizontal drag > 50dp → prev/next)` → `Surface(primaryContainer, CircleShape, offset y 2dp)` → `Box(padding h8 v2)` → `AnimatedContent(title)` → `Text(padding h6)`.

**Specs:**

| Property | Value |
|---|---|
| Pill | `primaryContainer`, `CircleShape`, inner padding h8 v2 + text padding h6, offset y +2dp (aligns with the action buttons) |
| Font (fits) | Google Sans Flex: `wght 800`, `wdth 100`, **slnt −10**, **ROND 46**, XTRA 520, YOPQ 90, YTLC 505; 40sp, lineHeight 40sp, letterSpacing −0.2sp, `includeFontPadding = false`, LineHeightStyle Center/None |
| Colour | `onPrimaryContainer` |
| Fit ratio | `r = clamp((availableWidth − 24dp) / idealWidth, 0, 1) × 0.9` (10% safety margin) |
| Width axis | `r ≥ 0.3 → 1 + 99 × (r − 0.3)/0.7`, else 1. Animated with the default spring |
| Weight | `r < 0.3 → 200 + 600 × (r/0.3)`, else 800 |
| Font size | `r < 0.4 → 14 + 26 × (r/0.4)` sp, else 40sp |
| scaleX | `r < 0.3 → 0.5 + 0.5 × (r/0.3)`, else 1 (default spring), origin (0, 0.5) |
| Letter spacing | `−0.2 − 1.3 × (1 − r)` sp |
| Title change | `AnimatedContent`: slide by **full width** in the page direction (+1 forward, −1 back; jumps are clamped to ±1) plus `fadeIn/Out(tween(220))` |
| Swipe | `detectHorizontalDragGestures`. Total drag > +50dp means previous page; < −50dp means next |

**Porting notes:** good for a "current list" switcher in a to-do app. Tapping opens the TabSwitcherSheet. If you don't ship the variable font, keep only the font-size and scaleX steps.

---

## TabSwitcherSheet

**Source:** `presentation/screens/LibraryScreen.kt:2652-2786`
**Use for:** a bottom sheet with a grid of all sections (icon tile + name) and a "reorder" action.

**Specs:**

| Part | Value |
|---|---|
| Sheet | `ModalBottomSheet(skipPartiallyExpanded = true, containerColor = surface)` |
| Column | padding h18 v10, `spacedBy(12dp)` |
| Title / subtitle | `headlineSmall` RoundedSans / `bodyMedium onSurfaceVariant` |
| Grid | `LazyVerticalGrid(GridCells.Adaptive(150dp))`, 12dp spacing both ways, contentPadding top 8 bottom 24 |
| Tile | `Surface(RoundedCornerShape(20dp))`. Selected: `primaryContainer`, tonal 6dp. Otherwise `surfaceContainerHigh`, tonal 2dp. Column padding v14 h12, spacing 12, centred |
| Tile icon | 52dp circle, `primary` (selected) / `secondaryContainer` (other) at alpha 0.92. Icon tint `onPrimary` / `onSecondaryContainer` |
| Tile label | `titleMedium`, `Bold` / `Medium`. Colour `onPrimaryContainer` / `onSurface` |
| Reorder action | full-span item, height 46–60dp; `FilledTonalButton(CircleShape, tertiaryContainer/onTertiaryContainer)` aligned to the end; `Icons.Rounded.Edit` + 10dp + label |

```kotlin
@Composable
fun SectionTile(icon: Painter, label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp); val cs = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick), shape = shape,
        color = if (selected) cs.primaryContainer else cs.surfaceContainerHigh, tonalElevation = if (selected) 6.dp else 2.dp) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background((if (selected) cs.primary else cs.secondaryContainer).copy(alpha = .92f)),
                contentAlignment = Alignment.Center) {
                Icon(icon, label, tint = if (selected) cs.onPrimary else cs.onSecondaryContainer)
            }
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) cs.onPrimaryContainer else cs.onSurface)
        }
    }
}
```

---

## ExpressiveScrollBar

**Source:** `presentation/components/ExpressiveScrollBar.kt:213-756`, `ExpressiveScrollBarMetrics.kt`, `ExpressiveScrollBarLabelResolvers.kt`
**Use for:** a draggable fast scrollbar for long `LazyColumn` or `LazyVerticalGrid` lists. The thin track splits around a pill handle. The handle widens into a grip while touched, and an optional bubble shows the first letter of the target row.

**Anatomy:**
```
                 ┃  ← track line (8dp, secondaryContainer, round caps)
                 ┃
                    8dp gap
   ╭──╮      ╭────╮
   │ M│ 10dp │ ⇕  │ ← handle 48dp tall: 8dp wide idle → 28dp wide while touched
   ╰──╯      ╰────╯   left corners = width/2, right corners 6dp, primary
  40dp bubble         icon UnfoldMore 24dp onPrimary (fades/scales in)
  (drag label)      8dp gap
                 ┃
                 ┃  4dp paddingEnd to the right edge
```

**Specs:**

| Param | Default |
|---|---|
| `minHeight` (handle height) | 48dp |
| `thickness` (track and idle handle width) | 8dp |
| Expanded handle width | `indicatorExpandedWidth 24dp + boost 4dp` = **28dp** |
| Handle right corner radius | 6dp (clamped to ≤ min(w/2, h/2)); left corners = w/2 |
| `paddingEnd` | 4dp |
| `trackGap` (track ↔ handle) | 8dp |
| Component width | `28dp + 4dp` = 32dp when the list can scroll, **0dp** otherwise (no slot is reserved) |
| Track colour | `secondaryContainer`, stroke 8dp, `StrokeCap.Round` |
| Handle colour | `primary` |
| Grip icon | `Icons.Rounded.UnfoldMore`, 24dp, `onPrimary`, centred on the handle |
| Drag label | 40dp `CircleShape` Surface, `secondaryContainer` / `onSecondaryContainer`, tonal 6dp, shadow 2dp, text `titleLarge` Bold, placed `10dp` left of the handle and vertically centred on it |
| Global switch | `LocalShowScrollbar` (user setting). When false the scrollbar isn't composed |
| Placement used | `Modifier.align(CenterEnd).padding(end = 4.dp, top = 16.dp, bottom = navOccupied + 64dp(if mini) + 16dp)` over the list |

**States & motion:**

| What | Spec |
|---|---|
| Handle width 8 ↔ 28dp while pressed or dragging | `animateDpAsState(tween(200))` |
| Grip icon alpha and scale 0 ↔ 1 | `tween(200)` |
| Drag label alpha 0↔1, scale 0.82↔1, slide 8dp↔0 (from the right) | `tween(180, FOSI)`. The last label is kept while fading out |
| Handle follows scrolling | snaps while the list is scrolling. When the list moves without a scroll gesture (e.g. a jump), the step is coarse (≥ 16dp per item) and the delta is ≥ 10dp, it animates `tween(70, FOSI)` |
| Drag start on the handle | keeps the grab offset (no jump) |
| Drag start on the track | handle centres under the finger (`grabOffset = handleH/2`) |
| Drag | `progress = clamp((touchY − grab) / (trackH − handleH))`; `scrollToItem(resolveIndex(progress))` via `collectLatest` |
| Index | `progress ≥ 1 → last`; else `(progress × maxScrollIndex).toInt()`, clamped. `maxScrollIndex ≈ total − visibleCount` (grids: rows × span) |
| Progress (display) | at top → 0, at end → 1, else `scrolledPx / (contentPx − viewportPx)` capped at 0.999 |

Scroll estimation (source behaviour): an `AxisObservationTracker` records each item's or row's real size and stride (offset delta to the next item) as it is laid out, keeps a running average stride, and estimates `distanceBeforeIndex(i) = i × avgStride + Σ(observedStride − avgStride for observed j < i)`. Content padding before and after is added to the total. This keeps the handle stable when items have mixed heights. Fallbacks use the median of the visible strides.

Label glyph: `extractFastScrollGlyph(s)` takes the first letter or digit of the trimmed string, uppercased; a digit becomes `#`; no letter or digit gives no label. The label only shows when the list is sorted by that field (e.g. title A–Z).

**Compose recipe** (visuals and interaction exact; progress simplified to an index fraction):
```kotlin
@Composable
fun ExpressiveScrollBar(
    listState: LazyListState, modifier: Modifier = Modifier, handleHeight: Dp = 48.dp, thickness: Dp = 8.dp,
    expandedWidth: Dp = 28.dp, rightRadius: Dp = 6.dp, paddingEnd: Dp = 4.dp, trackGap: Dp = 8.dp,
    label: ((Int) -> String?)? = null,
) {
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    BoxWithConstraints(modifier.fillMaxHeight().width(if (canScroll) expandedWidth + paddingEnd else 0.dp)) {
        if (!canScroll) return@BoxWithConstraints
        val d = LocalDensity.current; val trackH = with(d) { maxHeight.toPx() - handleHeight.toPx() }.coerceAtLeast(1f)
        var pressed by remember { mutableStateOf(false) }; var dragging by remember { mutableStateOf(false) }
        var dragP by remember { mutableFloatStateOf(-1f) }; var target by remember { mutableIntStateOf(-1) }
        val w by animateDpAsState(if (pressed || dragging) expandedWidth else thickness, tween(200))
        val iconA by animateFloatAsState(if (pressed || dragging) 1f else 0f, tween(200))
        val total = listState.layoutInfo.totalItemsCount
        val visible = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
        val maxIdx = (total - visible).coerceAtLeast(1)
        val p = when { dragging && dragP >= 0f -> dragP; !listState.canScrollForward -> 1f; !listState.canScrollBackward -> 0f
            else -> (listState.firstVisibleItemIndex.toFloat() / maxIdx).coerceIn(0f, .999f) }
        LaunchedEffect(listState) { snapshotFlow { target }.distinctUntilChanged().collectLatest { if (it >= 0) listState.scrollToItem(it) } }
        fun update(y: Float, grab: Float) { dragP = ((y - grab) / trackH).coerceIn(0f, 1f)
            target = if (dragP >= 1f) total - 1 else (dragP * maxIdx).toInt().coerceIn(0, total - 1) }
        val cs = MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onPress = { pressed = true; try { awaitRelease() } finally { pressed = false } }) }
            .pointerInput(Unit) { var grab = 0f; detectDragGestures(
                onDragStart = { o -> dragging = true; val hy = p * trackH; val hh = handleHeight.toPx()
                    if (o.y in hy..(hy + hh)) { grab = o.y - hy; dragP = p } else { grab = hh / 2; update(o.y, grab) } },
                onDragEnd = { dragging = false; dragP = -1f; target = -1 }, onDragCancel = { dragging = false; dragP = -1f; target = -1 },
                onDrag = { c, _ -> c.consume(); update(c.position.y, grab) }) }) {
            Canvas(Modifier.fillMaxSize()) {
                val right = size.width - paddingEnd.toPx(); val x = right - thickness.toPx() / 2
                val hy = p * trackH; val hh = handleHeight.toPx(); val gap = trackGap.toPx(); val wp = w.toPx()
                if (hy > gap) drawLine(cs.secondaryContainer, Offset(x, 0f), Offset(x, hy - gap), thickness.toPx(), StrokeCap.Round)
                if (hy + hh + gap < size.height) drawLine(cs.secondaryContainer, Offset(x, hy + hh + gap), Offset(x, size.height), thickness.toPx(), StrokeCap.Round)
                val rr = rightRadius.toPx().coerceIn(0f, minOf(wp / 2, hh / 2))
                drawPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(right - wp, hy), Size(wp, hh)),
                    CornerRadius(wp / 2), CornerRadius(rr), CornerRadius(rr), CornerRadius(wp / 2))) }, cs.primary)
            }
            if (iconA > 0f) Icon(Icons.Rounded.UnfoldMore, null, tint = cs.onPrimary, modifier = Modifier
                .offset { IntOffset((constraints.maxWidth - paddingEnd.toPx() - w.toPx() / 2 - 12.dp.toPx()).toInt(),
                    (p * trackH + handleHeight.toPx() / 2 - 12.dp.toPx()).toInt()) }
                .size(24.dp).graphicsLayer { alpha = iconA; scaleX = iconA; scaleY = iconA })
            val text = if (dragging) label?.invoke(if (target >= 0) target else listState.firstVisibleItemIndex) else null
            val show = !text.isNullOrBlank()
            val a by animateFloatAsState(if (show) 1f else 0f, tween(180, easing = FastOutSlowInEasing))
            val s by animateFloatAsState(if (show) 1f else .82f, tween(180, easing = FastOutSlowInEasing))
            val slide by animateDpAsState(if (show) 0.dp else 8.dp, tween(180, easing = FastOutSlowInEasing))
            var kept by remember { mutableStateOf<String?>(null) }; if (show) kept = text
            if (a > 0f && kept != null) Surface(
                Modifier.offset { IntOffset((constraints.maxWidth - paddingEnd.toPx() - w.toPx() - 40.dp.toPx() - 10.dp.toPx() - slide.toPx()).toInt(),
                    (p * trackH + handleHeight.toPx() / 2 - 20.dp.toPx()).toInt()) }
                    .size(40.dp).graphicsLayer { alpha = a; scaleX = s; scaleY = s },
                shape = CircleShape, color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer,
                tonalElevation = 6.dp, shadowElevation = 2.dp) {
                Box(contentAlignment = Alignment.Center) { Text(kept!!, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

fun fastScrollGlyph(s: String?): String? = s.orEmpty().trim().firstOrNull { it.isLetterOrDigit() }
    ?.let { if (it.isDigit()) "#" else it.uppercaseChar().toString() }
```

**Porting notes:** overlay it on the list with `Box { LazyColumn(...); ExpressiveScrollBar(Modifier.align(CenterEnd).padding(...)) }`. The source also has `animatedScrollbarInset(visible, shown)`, which animates the list's end padding when the bar appears so rows slide instead of jumping. If items vary a lot in height, port the stride tracker described above.

---

## BottomFloatingCard

**Source:** `presentation/components/BottomFloatingCard.kt:96-465`, haptics in `presentation/components/MixHaptics.kt`
**Use for:** a modal "floating sheet": a rounded card with gutters on all sides, anchored to the bottom of the window. It hosts a multi-page flow with predictive back between pages, swipe-down to dismiss, and an optional full-screen expansion. Good for wizards, quick-add forms and pickers.

**Anatomy:**
```
Dialog (full window, no platform dim, no window animation, edge-to-edge)
├ scrim: scrim@0.32 × fade × (1 − 0.35·back) × dragFade     (tap → close)
└ Box(safeDrawing horizontal insets; gutters × (1 − expansion))
    side = clamp(navInset, 8..16dp), top = safeDrawing.top, bottom = max(navInset, ime+12dp, 8dp)
    └ Surface(surface, BottomCenter, shape Rounded(26dp × keep), shadow 6dp × keep)
        └ AnimatedContent(pages)  slide ±¼ width + fade, SizeTransform
            page content(page, onBack, onClose)
               header uses LocalBottomFloatingCardDragModifier (drag handle area)
```

**Specs:**

| Property | Value |
|---|---|
| Card colour | `colorScheme.surface` |
| Corner radius | `RoundedCornerShape(26dp × (1 − expansion))` (plain rounded, not smooth) |
| Shadow | `6dp × (1 − expansion)` |
| Scrim | `colorScheme.scrim` at alpha `0.32 × fade × (1 − 0.35 × backProgress) × dragFade` |
| Gutters | side `clamp(navInset, 8dp, 16dp)`, top `safeDrawing.top`, bottom `max(navInset, ime > 0 ? ime + 12dp : 0, 8dp)`. All scaled by `1 − expansion`. The host window's insets are used as a floor on the first frame |
| Expansion | height `lerp(restingHeight, windowHeight, e)`; content gets this as a fixed height constraint |
| Window | `decorFitsSystemWindows = false`, `SOFT_INPUT_ADJUST_RESIZE`, dim 0, no window animations, transparent bars, light/dark bar icons set from the theme |
| Semantics | `paneTitle = title`; `dismiss` action |

**States & motion:**

| What | Formula / spec |
|---|---|
| Open | waits for the dialog's first pre-draw (≤ 250ms) plus one frame, then `reveal 0→1` with **`MotionScheme.standard().slowSpatialSpec`** (damping 0.9, no overshoot for a large surface) and `fade 0→1` with expressive `defaultEffectsSpec`. Haptic Medium |
| Card transform | origin (0.5, 1). `scale = 0.94 + 0.06·reveal − 0.08·back`. `translationY = h × (0.4·(1 − reveal) + 0.12·back) + swipeY`. `translationX = ±20dp × back` (sign from the swipe edge). `alpha = fade × dragFade` |
| Close (scrim, back, close button) | `fade → 0` (expressive `slowEffectsSpec`) and `reveal → 0` (standard slowSpatial), then `onDismissRequest`. Haptic Medium |
| Swipe down | drag on the header (via `LocalBottomFloatingCardDragModifier`) or overscroll at the top of the content (`NestedScrollConnection.onPostScroll` takes leftover downward user scroll). `dragFade = 1 − swipeY / 320dp`. Starting a swipe hides the keyboard and clears focus |
| Threshold haptic | crossing **96dp** fires `GestureThresholdActivate` (once per crossing) |
| Release | dismiss if `swipeY > 96dp` or velocity > **700dp/s**: animate swipeY `+350dp` with `tween(200, FOSI)`, fade out, then dismiss. If the dismiss is refused, after 400ms it springs back. Otherwise spring back with expressive `defaultSpatialSpec` |
| Scroll up while displaced | `onPreScroll` returns the card first, then the content scrolls |
| Page change | `SeekableTransitionState`. Forward: new page slides in from +¼ width, old page slides out to −¼, plus fade, plus `SizeTransform` (card height animates). Backward is mirrored. Specs: expressive `defaultSpatialSpec` / `defaultEffectsSpec` |
| Predictive back with a parent page | `pages.seekTo(progress, parent)` (scrubs the page transition with `tween(350, FOSI)` so it doesn't overshoot), commit → `animateTo(parent)` + `onNavigateBack` |
| Predictive back on the root page | `backProgress` drives scale/shift/scrim. Commit → close. Cancel → spring back |
| Page state | `rememberSaveableStateHolder` per page, so field values survive going back |

Haptic levels: Strong = `Confirm`, Medium = `ContextClick`, Light = `VirtualKey`, Tick = `SegmentTick`, Threshold = `GestureThresholdActivate`. All respect the app-wide haptics switch.

**Compose recipe** (single page plus swipe; add `SeekableTransitionState` for multiple pages as described):
```kotlin
val LocalCardDragModifier = compositionLocalOf<Modifier> { Modifier }

@Composable
fun BottomFloatingCard(title: String, onDismissRequest: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val expressive = remember { MotionScheme.expressive() }
    val container = remember { MotionScheme.standard().slowSpatialSpec<Float>() }
    val reveal = remember { Animatable(0f) }; val fade = remember { Animatable(0f) }; val back = remember { Animatable(0f) }
    var swipeY by remember { mutableFloatStateOf(0f) }; var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope(); val density = LocalDensity.current; val haptic = LocalHapticFeedback.current
    val fadeDist = with(density) { 320.dp.toPx() }; val thr = with(density) { 96.dp.toPx() }
    fun dragFade() = (1f - swipeY / fadeDist).coerceIn(0f, 1f)
    val close: () -> Unit = { if (!closing) { closing = true; haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        scope.launch { launch { fade.animateTo(0f, expressive.slowEffectsSpec()) }; reveal.animateTo(0f, container); onDismissRequest() } } }
    fun settle(v: Float) = scope.launch {
        if (swipeY > thr || v > with(density) { 700.dp.toPx() }) { closing = true
            launch { fade.animateTo(0f, expressive.slowEffectsSpec()) }
            animate(swipeY, swipeY + with(density) { 350.dp.toPx() }, animationSpec = tween(200, easing = FastOutSlowInEasing)) { x, _ -> swipeY = x }
            onDismissRequest()
        } else animate(swipeY, 0f, animationSpec = expressive.defaultSpatialSpec()) { x, _ -> swipeY = x }
    }
    val drag = Modifier.draggable(rememberDraggableState { swipeY = (swipeY + it).coerceAtLeast(0f) },
        Orientation.Vertical, enabled = !closing, onDragStopped = { settle(it) })
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
        dismissOnBackPress = false, dismissOnClickOutside = false)) {
        (LocalView.current.parent as? DialogWindowProvider)?.window?.let { w ->
            SideEffect { w.setDimAmount(0f); w.setWindowAnimations(0) } }
        LaunchedEffect(Unit) { withFrameNanos { }; launch { fade.animateTo(1f, expressive.defaultEffectsSpec()) }; reveal.animateTo(1f, container) }
        PredictiveBackHandler { flow ->
            try { flow.collect { back.snapTo(it.progress) }; close() }
            catch (_: CancellationException) { withContext(NonCancellable) { back.animateTo(0f, expressive.defaultSpatialSpec()) } }
        }
        val nav = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
        val ime = with(density) { WindowInsets.ime.getBottom(this).toDp() }
        val top = with(density) { WindowInsets.safeDrawing.getTop(this).toDp() }
        val scrim = MaterialTheme.colorScheme.scrim
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().drawBehind { drawRect(scrim.copy(alpha = .32f * fade.value * (1f - back.value * .35f) * dragFade())) }
                .clickable(remember { MutableInteractionSource() }, null, onClick = close))
            Box(Modifier.fillMaxSize().padding(start = nav.coerceIn(8.dp, 16.dp), end = nav.coerceIn(8.dp, 16.dp), top = top,
                bottom = maxOf(nav, if (ime > 0.dp) ime + 12.dp else 0.dp, 8.dp)), contentAlignment = Alignment.BottomCenter) {
                Surface(Modifier.fillMaxWidth().graphicsLayer {
                    transformOrigin = TransformOrigin(.5f, 1f)
                    scaleX = .94f + .06f * reveal.value - .08f * back.value; scaleY = scaleX
                    translationY = size.height * (.4f * (1f - reveal.value) + .12f * back.value) + swipeY
                    translationX = 20.dp.toPx() * back.value
                    alpha = fade.value * dragFade(); shape = RoundedCornerShape(26.dp); clip = true; shadowElevation = 6.dp.toPx()
                }.semantics { paneTitle = title }, color = MaterialTheme.colorScheme.surface) {
                    CompositionLocalProvider(LocalCardDragModifier provides drag) { content(close) }
                }
            }
        }
    }
}
```

**Porting notes:** a to-do "quick add" can be a 2-page card (title → details) with `pageOrder` giving the slide direction. Put `Modifier.then(LocalCardDragModifier.current)` on the header row (handle + title) so only the header starts a swipe. Pass `swipeDismissEnabled = false` for full-screen (expanded) cards.

---

## DismissUndoBar

**Source:** `presentation/components/DismissUndoBar.kt:38-127`; placement in `MainActivity.kt:1037-1051`
**Use for:** a floating "Item removed · Undo · ✕" pill that sits where the mini player would be and drains a countdown fill.

**Anatomy:**
```
Surface(CircleShape, surfaceContainerHigh, shadow 4dp, height 64dp)
├ progress fill (BottomStart, width = progress × 100%, primary@0.22, Smooth(12dp))
└ Row(padding h8, SpaceBetween)
   "Playlist dismissed" (titleSmall RoundedSans, padding start 10)   [ Undo ] (✕)
```

**Specs:**

| Property | Value |
|---|---|
| Container | `Surface(shape = CircleShape, color = surfaceContainerHigh, shadowElevation = 4dp)` |
| Size (as placed) | fillMaxWidth, height **64dp** (= mini player), inner horizontal padding 14dp, outer gutters = the shell's `horizontalGutter` |
| Position | bottom-center, `bottom = innerPadding.bottom + 8dp` |
| Message | `titleSmall` with `fontFamily = RoundedSans`, `onSurface`, start padding 10dp |
| Undo | `Button`, container `surfaceContainerLow`, text colour `primary`, 1 line |
| Close | `FilledIconButton`, container `surfaceContainerLow`, `Icons.Rounded.Close` tinted `onSurface@0.7` |
| Countdown fill | `primary@0.22`, `Smooth(12dp)`, full height, clipped by the pill |
| Duration | `durationMillis` from settings (default 4000ms) |

**States & motion:** the fill animates 1 → 0 over `durationMillis` with `LinearEasing` (restarts when `onUndo` changes). Enter: `slideInVertically { it } + fadeIn()` (rises from below). Exit: `slideOutVertically { -it } + fadeOut()` (leaves upward). Both use default specs. The caller hides it on timeout.

**Compose recipe:**
```kotlin
@Composable
fun DismissUndoBar(message: String, onUndo: () -> Unit, onClose: () -> Unit, durationMillis: Long, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(onUndo) { progress.snapTo(1f); progress.animateTo(0f, tween(durationMillis.toInt(), easing = LinearEasing)) }
    val cs = MaterialTheme.colorScheme
    Surface(modifier, shape = CircleShape, color = cs.surfaceContainerHigh, shadowElevation = 4.dp) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress.value.coerceIn(0f, 1f)).fillMaxHeight()
                .background(cs.primary.copy(alpha = .22f), AbsoluteSmoothCornerShape(12.dp, 60)))
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(message, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleSmall.copy(fontFamily = RoundedSans), color = cs.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onUndo, colors = ButtonDefaults.buttonColors(containerColor = cs.surfaceContainerLow, contentColor = cs.onSurface)) {
                        Text("Undo", color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    FilledIconButton(onClose, colors = IconButtonDefaults.filledIconButtonColors(containerColor = cs.surfaceContainerLow, contentColor = cs.onSurface)) {
                        Icon(Icons.Rounded.Close, "Close", tint = cs.onSurface.copy(alpha = .7f)) }
                }
            }
        }
    }
}
// Host: AnimatedVisibility(visible, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut(),
//   modifier = Modifier.align(BottomCenter).padding(bottom = innerPadding.calculateBottomPadding() + 8.dp).padding(horizontal = gutter))
//   { DismissUndoBar(..., Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp)) }
```

**Porting notes:** this is the to-do app's "Task deleted · Undo" pattern. Pass the message as a parameter; the source hard-codes a string resource.

---

## NoInternetDialog / NoInternetScreen

**Source:** `presentation/components/NoInternetComponents.kt:31-116`
**Use for:** an offline alert, and a full-screen empty state with a retry button.

**Specs:**

| Part | Value |
|---|---|
| Dialog | stock `AlertDialog`. Icon `Icons.Rounded.WifiOff` 24dp; title `headlineSmall` centred; text `bodyMedium` centred; confirm = `TextButton("OK")` |
| Screen | `Surface(background)`. Column fillMaxSize, padding 24dp, centred |
| Screen icon | `WifiOff`, size 64dp with 16dp bottom padding inside that box (the visible glyph is smaller), tint `primary` |
| Screen title | `headlineMedium`, `onBackground`, centred |
| Gap | 8dp, then body `bodyLarge onSurfaceVariant` centred, then 32dp |
| Retry | `Button` at `fillMaxWidth(0.5f)`, 1 line |

```kotlin
@Composable
fun EmptyStateScreen(icon: ImageVector, title: String, body: String, action: String, onAction: () -> Unit) =
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(64.dp).padding(bottom = 16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            Button(onAction, Modifier.fillMaxWidth(0.5f)) { Text(action, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
```

**Porting notes:** this is a generic empty or error state. Swap the icon (e.g. `Icons.Rounded.TaskAlt` for "all done").

---

## Corner-radius settings screen (`NavBarCornerRadiusScreen`)

**Source:** `presentation/screens/NavBarCornerRadiusScreen.kt:76-356`
**Use for:** a "tune a value with a live preview of the real chrome" settings page: a headline, a slider card and a mock nav bar pinned at the bottom. The real nav bar and mini player are hidden on this route.

**Anatomy:**
```
Scaffold
├ TopAppBar(bg = background): (←) FilledIconButton surfaceContainerLow    [✓ Done] primaryContainer
└ Box(padding top = topBar, bottom = navInset unless full-width)
   ├ Column(padding h24): 24dp · "Adjust nav bar" displaySmall Bold centred · 16dp · subtitle bodyLarge onSurfaceVariant
   └ Column(BottomCenter)
       ├ Card(surfaceContainerLow, 24dp, padding h12 + bottom 32; inner padding 14)
       │   Row: "Corner radius" titleMedium            [⟳ Reset] (tertiaryContainer, h32)
       │   16dp
       │   Row(spacedBy 16): ⌜ icon | Slider (track 36dp tall, corner 14dp) | "32dp" (w46, labelLarge)
       └ Preview Surface(color = onBackground, height = real bar height,
                          padding h = navInset (DEFAULT) / 0 (FULL_WIDTH),
                          shape = DEFAULT: Smooth(TL 10, TR 10, BR r, BL r)
                                  FULL : Smooth(TL r, TR r, BR 0, BL 0))
```

**Specs:**

| Property | Value |
|---|---|
| Range | 0..60dp (integer when saved) |
| Reset value | **28dp** (`DEFAULT_NAV_BAR_CORNER_RADIUS` in this screen). Note: the stored preference default is **32dp**, so the two disagree in the source |
| Reset button | `FilledTonalButton`, `tertiaryContainer` / `onTertiaryContainer`, height 32dp, padding h12 v8, `Icons.Rounded.Refresh` 14dp + 6dp + `labelMedium` text. Only shown when the value ≠ 28 |
| Done button | `Button` `primaryContainer` / `onPrimaryContainer`, end padding 16dp, `Icons.Rounded.Check` 18dp + 8dp + text. Saves, then pops |
| Slider | colours: thumb `primary`, active track `primary`, inactive track `surfaceContainerHighest`. Custom track `SliderDefaults.Track(trackCornerSize = 14dp, Modifier.height(36dp))` |
| Leading icon | `Icons.Rounded.RoundedCorner`, `onSurfaceVariant` |
| Preview colour | `onBackground` (maximum contrast against the page) |

**States & motion / haptics:** `TextHandleMove` haptic each time the integer value changes while sliding; `LongPress` haptic on reset. The preview reshapes live, with no animation.

```kotlin
@Composable
fun ValueSliderCard(label: String, value: Float, range: ClosedFloatingPointRange<Float>, default: Float,
                    leading: ImageVector, format: (Int) -> String, onChange: (Float) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                if (value != default) FilledTonalButton({ onChange(default); haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    Modifier.height(32.dp), contentPadding = PaddingValues(12.dp, 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer)) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(14.dp)); Spacer(Modifier.size(6.dp))
                    Text("Reset", style = MaterialTheme.typography.labelMedium) }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(leading, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(value, { if (it.toInt() != value.toInt()) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onChange(it) },
                    Modifier.weight(1f), valueRange = range,
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    track = { SliderDefaults.Track(sliderState = it, trackCornerSize = 14.dp, modifier = Modifier.height(36.dp)) })
                Text(format(value.toInt()), Modifier.width(46.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
```

**Porting notes:** reuse it for any appearance setting (card radius, density, font scale) with a preview drawn in `onBackground`. The source wraps `SliderState` in `rememberSyncedSliderState(value, range)`, which is `remember { SliderState(...) }` plus `SideEffect { state.value = value }`, so an outside reset moves the thumb.

---

## Porting checklist

1. Call `enableEdgeToEdge` with transparent bars, and turn off nav-bar contrast enforcement.
2. Add the theme helper `PixelPlayerStatusBarStyle(color)` (luminance > 0.55 → dark icons). Call it from every top bar.
3. Build the shell (§1.10). Keep the `Spacer` in `bottomBar` and draw the floating bar last. Add the hidden-route set and the rail breakpoint at 600dp.
4. Wrap every destination in `ScreenSurface`. Use the 450ms push/pop transitions and the 380ms directional tab transitions.
5. Root screens get their own top bar: transparent `RootTopBar` with a scroll fill, or the tinted Library-style header with `TabAnimation` pills and a rounded 34dp sheet. Add the bottom fade scrim and the mini-player padding.
6. Pushed screens get `CollapsibleCommonTopBar` with the nested-scroll collapse controller (180dp → 64dp + status bar).
7. Long lists get an `ExpressiveScrollBar` placed above the nav bar and mini player.
8. Transient flows use `BottomFloatingCard`. Destructive actions use `DismissUndoBar`. Global shortcuts go in `AppSidebarDrawer`, opened from the root top bar's menu button.
9. Gate all haptics behind one app setting by providing a no-op `LocalHapticFeedback` when it is off.

# Expressive Compose design system (from PixelPlayer)

A complete, self-contained description of the UI of this app (an Android music player in Jetpack Compose, Material 3 **Expressive**), written so the same look and feel can be rebuilt in **any** app (a to-do app, notes, fitness, finance...) without the original source.

Every component doc gives: where it came from, what it's for in general terms, an ASCII anatomy, exact specs (dp, color roles, type styles, shapes), every state and animation with exact springs and tweens, a condensed Compose recipe, and porting notes.

About 20 000 lines across 17 files.

---

## How to use this folder

**Building a new app with this look:**
1. [recipes/project-setup.md](recipes/project-setup.md): dependencies, fonts, a ready `Theme.kt`, the activity.
2. Read the five `foundations/` files once. They are short and every component depends on them.
3. [recipes/porting-guide.md](recipes/porting-guide.md): map your app's concepts to this kit's components (music → task/notes/fitness/finance).
4. Pick screen patterns from `patterns/`, then the components they reference from `components/`.
5. For things the music app never had (checkboxes, line/donut charts, calendars, quick-add), use [recipes/extensions-for-other-apps.md](recipes/extensions-for-other-apps.md).

**Recreating one component:** look it up in the index below, copy the recipe, rename the parameters, and keep the specs table values.

**Reading order for an AI agent:** this README → `foundations/*` → `recipes/project-setup.md` → `recipes/porting-guide.md` → then only the component/pattern sections you need (each file has its own table of contents).

---

## Folder map

```
design-system/
├── README.md                                  ← you are here
├── foundations/
│   ├── color.md                               roles, static/dynamic/AMOLED schemes, role usage rules, scheme animation
│   ├── typography.md                          Google Sans Flex (rounded), type scale, expressive stretched titles, variable-axis fonts
│   ├── shape.md                               smooth (squircle) corners, segmented list/grid shapes, MaterialShapes polygons, morphing
│   ├── motion-and-haptics.md                  easing, durations, spring tokens, nav transitions, micro-interactions, haptic levels
│   ├── spacing-layout-and-elevation.md        spacing scale, sizes, insets/edge-to-edge, responsive rules, tonal elevation
│   └── dynamic-color-from-content.md          color scheme from an image or seed, palette styles, applying per screen / app-wide
├── components/
│   ├── navigation-and-chrome.md               app shell, floating bottom nav, rail, drawer, collapsing top bars, tabs, scrollbar, undo bar
│   ├── lists-cards-and-media.md               list rows, swipe actions, grid cards, covers/collages, images, shimmer, text helpers, selection, empty states
│   ├── controls-sheets-and-dialogs.md         buttons, toggles, chips, switches, sliders, menus, bottom sheets, dialogs, text fields, reorder, feedback
│   ├── expandable-player-sheet.md             persistent mini bar ↔ full-screen panel, gestures, hero controls, morphing play/pause, wavy progress, queue, synced text
│   └── data-viz-and-decorative.md             section headers, carousels, stat tiles, selectors, bar/radial charts, progress, category tiles, decorative shapes
├── patterns/
│   ├── collection-and-detail-screens.md       tabbed collection screen (list/grid) and collapsing-hero detail screen
│   ├── home-search-and-insights.md            dashboard, search + browse grid, stats screen, story-style recap, animated splash
│   └── settings-and-onboarding.md             settings list/pages/row types/search, about, onboarding pager with permission pages
└── recipes/
    ├── project-setup.md                       gradle, fonts, Theme.kt, MainActivity, expected settings
    ├── porting-guide.md                       concept map to other app types, worked to-do example, consistency rules
    └── extensions-for-other-apps.md           new in-style parts: checkbox, task row, quick-add, week strip, line/area chart, ring, badges
```

---

## The look in ten lines

1. **Material 3 Expressive** (material3 1.5.0-beta02), `MotionScheme.expressive()`, wallpaper dynamic color on Android 12+, optional AMOLED black.
2. **Tonal layering, no borders, few shadows:** surfaces step through `surfaceContainerLow → … → Highest`; accents are `primary/secondary/tertiaryContainer` pairs.
3. **Squircles everywhere:** `AbsoluteSmoothCornerShape(r, 60%)`, radii 12/16/24/32, pills for buttons.
4. **Segmented groups:** list items 2–4dp apart sharing one silhouette (24dp outer, 8dp inner corners).
5. **Playful polygons:** `MaterialShapes` cookie/clover/burst/sunny for avatars, icon badges, empty states, morphing decorative blobs.
6. **Rounded Google Sans Flex** for all UI text, bold titles, plain secondary text in `onSurfaceVariant`; stretched/wide variable-axis titles and numbers for hero moments.
7. **Springy touch:** press scale ~0.94 with a medium-bouncy spring, shapes that morph on press or state (circle ↔ rounded square).
8. **Emphasized navigation:** 450ms slide + scale + fade between screens.
9. **Floating bottom chrome:** rounded floating nav bar + 64dp mini bar that expands into a full-screen panel; content pads to clear them.
10. **Content-colored UI:** the active item's image can recolor its panel or the whole app with a generated scheme, animated.

### Token cheat sheet

| Category | Values |
|---|---|
| Spacing | 2 · 4 · 6 · 8 · 10 · 12 · 14 · **16 (screen margin)** · 20 · **24 (sections)** · 32 |
| Radii | 8 · 12 (thumbnails) · 16 (cards) · 24 (groups, dialogs) · 32 (sheets, heroes) · 50% pills |
| Icons | 16 · 18 · 20 · **24** · 28–32 · 36–48 (heroes) |
| Heights | row 64–72 · chip 32–40 · button 40–56 · mini bar 64 · nav bar 90 · top bar 64 collapsed |
| Type | titleMedium SemiBold (row titles) · bodyMedium (subtitles) · headlineSmall Bold (sections) · labelLarge (buttons) |
| Durations | 100–120 · 200–220 · 250–300 · 450 (nav) · 500+ (palette) |
| Springs | `StiffnessMedium` (no bounce) · `MediumBouncy+Medium` (press/select) · `MediumBouncy+Low` (appear) · `0.8/400` (sheets) |
| Haptics | Confirm · ContextClick · VirtualKey · SegmentTick · TextHandleMove · GestureThresholdActivate · LongPress |

---

## Component index (I need… → go to)

| Need | Doc → section |
|---|---|
| App shell / z-order / inset math | navigation-and-chrome → 1. App shell |
| Floating bottom navigation bar | navigation-and-chrome → FloatingNavBarContainer, BottomNavItemsRow, CustomNavigationBarItem |
| Side rail (landscape/tablet) | navigation-and-chrome → AppNavigationRail |
| Navigation drawer | navigation-and-chrome → AppSidebarDrawer |
| Collapsing large-title top bar | navigation-and-chrome → ExpressiveTopBarContent, CollapsibleCommonTopBar |
| Gradient top bar | navigation-and-chrome → HomeGradientTopBar, GenreGradientTopBar |
| Pill tabs | navigation-and-chrome → TabAnimation, Library header; controls → PillTabBar, ScrollablePillTabRow |
| Fast-scroll scrollbar with label | navigation-and-chrome → ExpressiveScrollBar |
| Undo snackbar-like bar | navigation-and-chrome → DismissUndoBar |
| Floating card that slides in | navigation-and-chrome → BottomFloatingCard |
| Offline state | navigation-and-chrome → NoInternetDialog / NoInternetScreen |
| Main list row (select, highlight, more) | lists-cards-and-media → EnhancedSongListItem |
| Compact row for sheets/search | lists-cards-and-media → ExpressiveSongListItem |
| Swipe a row to act | lists-cards-and-media → SwipeToQueueBox; player-sheet → Queue row with tension swipe-to-dismiss |
| Grid card | lists-cards-and-media → AlbumGridItemRedesigned, PlaylistGridItem |
| Collection cover from several images/shapes | lists-cards-and-media → PlaylistCover, PlaylistArtCollage, AlbumArtCollage; data-viz → 9.3 Shape collage |
| Avatar row / person | lists-cards-and-media → ArtistListItem |
| Image loading + placeholders | lists-cards-and-media → SmartImage, OptimizedAlbumArt, ShimmerBox |
| Marquee / auto-size / tight text | lists-cards-and-media → 6. Text helpers |
| Multi-select (badges, header, action row, drag-to-select) | lists-cards-and-media → 7. Selection UI |
| Filter/sort action row, breadcrumbs | lists-cards-and-media → LibraryActionRow, Breadcrumbs |
| Empty state | lists-cards-and-media → LibraryExpressiveEmptyState; controls → EmptyState |
| Buttons of every kind | controls → 1. Buttons |
| Segmented / connected toggles, chips, switches | controls → 2. Toggles |
| Sliders | controls → 3. Sliders; player-sheet → Wavy progress slider |
| Dropdown menu | controls → ExpressiveDropdownMenu |
| Bottom sheets | controls → 5. Bottom sheets |
| Dialogs | controls → 6. Dialogs |
| Text fields / search field | controls → 7. Text fields |
| Drag to reorder | controls → 8. Drag-to-reorder list |
| Loading indicators, toasts | controls → 9. Feedback |
| Persistent bar that expands to full screen | expandable-player-sheet (whole file) |
| Big play/pause, morphing icon | expandable-player-sheet → Hero playback controls, Morphing play/pause icon |
| Time-synced highlighted text | expandable-player-sheet → Lyrics view |
| Section header with action | data-viz → 2. Section headers |
| Horizontal carousel | data-viz → 3.1; home pattern → 1.x |
| Stat tiles / bento grid | data-viz → 4. Stat tiles |
| Range selector (Day/Week/Month) | data-viz → 5.1, 5.3 |
| Bar charts, radial ring, proportion bar, rank meter, count-up | data-viz → 6. Charts |
| Line/area chart, donut/progress ring | extensions-for-other-apps → 5, 6 |
| Story progress bar / sync progress | data-viz → 7. Progress |
| Colored category tile grid | data-viz → 8. Category tile; home pattern → 2. Search |
| Decorative shapes (star, blob, emblem, mesh gradient) | data-viz → 9 |
| Info / capability cards | data-viz → 10 |
| Tabbed list/grid screen | patterns/collection-and-detail-screens → 2 |
| Detail screen with collapsing hero | patterns/collection-and-detail-screens → 3; home pattern → 1.10 |
| Dashboard | patterns/home-search-and-insights → 1 |
| Search + browse | patterns/home-search-and-insights → 2 |
| Stats screen | patterns/home-search-and-insights → 3 |
| Weekly/yearly recap stories | patterns/home-search-and-insights → 4 |
| Animated splash | patterns/home-search-and-insights → 5 |
| Settings (list, pages, rows, search, about) | patterns/settings-and-onboarding → 1–7 |
| Onboarding pager with permissions | patterns/settings-and-onboarding → 8 |
| Create/edit form screen, theme picker | patterns/settings-and-onboarding → 9, 10 |
| Per-item color theme | foundations/dynamic-color-from-content |
| Checkbox, task row, quick-add, week strip, badges, editor | extensions-for-other-apps |

---

## Conventions used in the docs

- Colors are `MaterialTheme.colorScheme` **role names** (`primaryContainer`, `onSurfaceVariant`…), with alpha written as `@0.7` or `.copy(alpha = 0.7f)`.
- `Smooth(r)` / `ShapeCache.smoothN` = `AbsoluteSmoothCornerShape(r, 60%)`.
- `spring(d, s)` = dampingRatio, stiffness. Named constants: NoBouncy 1.0, LowBouncy 0.75, MediumBouncy 0.5, HighBouncy 0.2; StiffnessVeryLow 50, Low 200, MediumLow 400, Medium 1500, High 10 000.
- `tween(ms, easing)`; `FOSI` = FastOutSlowInEasing (0.4, 0, 0.2, 1).
- **Source** lines point into `app/src/main/java/com/lostf1sh/pixelplayeross/presentation/` of this repo, so a maintainer can check the original. You don't need them to use the recipes.
- Names like `EnhancedSongListItem` are the original names; the recipes use generic names (`SelectableRow`). A few helper names were invented for clarity and are marked as such.

## Caveats

- **Recipes are condensed and have not been compiled.** They keep the visual logic and math exactly; imports and view-model wiring are left out. Expect small fixes (imports, `@OptIn`) when pasting.
- Some Expressive APIs (`MaterialShapes`, `LoadingIndicator`, `ButtonGroup`, `ToggleButton` icon slots, `TextAutoSize`) need a recent material3 (1.4+; the source uses 1.5.0-beta02). The docs give fallbacks where it matters.
- Where the source has quirks (swapped parameter names, unused flags, inconsistent defaults), the docs describe what the code actually does and flag it.
- Music-only features (audio engine, equalizer internals, mini-game) are described only as far as their UI is reusable.
- **License:** the source app is GPLv3. The theme values and design rules are free to reuse; code recipes adapted closely from the source carry GPLv3 obligations if you ship them in a closed-source app. Recipes in `extensions-for-other-apps.md` are new.

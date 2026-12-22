# Controls, Sheets and Dialogs

This file covers every interactive control in the app: buttons, toggles, chips, switches, sliders, menus, bottom sheets, dialogs, text fields, reorderable lists, and transient feedback (toasts and snackbars). Each entry gives exact numbers, so you can rebuild the component in any Jetpack Compose app (a to-do app, a notes app, a fitness tracker) without the original source.

Stack: Jetpack Compose with Material 3 Expressive (`androidx.compose.material3` 1.5.0-beta, with `@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)`).

These are documented in the foundations files, so they are only referred to here by name:

| Name used here | Meaning |
|---|---|
| `RoundedSans` | The rounded display font family (Google Sans Flex, ROND = 100). Used for sheet titles, dialog titles, big headers. |
| `smooth(r)` | `AbsoluteSmoothCornerShape(r, smoothnessAsPercent = 60)` from `com.github.racra:smooth-corner-rect-android-compose`. Every "smooth N dp" below means this. The per-corner form is `AbsoluteSmoothCornerShape(cornerRadiusTL, smoothnessAsPercentTL, cornerRadiusTR, ..., cornerRadiusBL, ..., cornerRadiusBR, ...)`. |
| `ShapeCache.smooth12`, `ShapeCache.smoothPill` | Cached `smooth(12.dp)` and a fully rounded smooth pill. |
| `getSegmentedItemShape(index, count)` | Grouped-list item shape: outer corners 24 dp, inner corners 8 dp. |
| Colors / typography | All colors are `MaterialTheme.colorScheme.<role>`; all text styles are `MaterialTheme.typography.<style>`. `ExpTitleTypography` is the expressive display scale from the typography file. |

## Table of contents

- [0. Shared helpers](#0-shared-helpers)
- [1. Buttons](#1-buttons)
  - [Button shape catalogue](#button-shape-catalogue)
  - [PrimaryActionButton](#primaryactionbutton)
  - [ActionButtonGrid](#actionbuttongrid)
  - [MorphingFavoriteIconButton](#morphingfavoriteiconbutton)
  - [SplitPillButtonPair](#splitpillbuttonpair)
  - [Icon button variants](#icon-button-variants)
  - [Floating action buttons](#floating-action-buttons)
  - [FloatingDoneToolbar](#floatingdonetoolbar)
  - [Text, outlined and destructive buttons](#text-outlined-and-destructive-buttons)
- [2. Toggles, segmented controls and chips](#2-toggles-segmented-controls-and-chips)
  - [ToggleSegmentButton](#togglesegmentbutton)
  - [ConnectedToggleButtonRow](#connectedtogglebuttonrow)
  - [AnimatedButtonGroupSwitcher](#animatedbuttongroupswitcher)
  - [PillTab (TabAnimation)](#pilltab-tabanimation)
  - [PillTabBar](#pilltabbar)
  - [ScrollablePillTabRow](#scrollablepilltabrow)
  - [SmoothFilterChip](#smoothfilterchip)
  - [Switch styles](#switch-styles)
  - [ToggleCard](#togglecard)
  - [SegmentedRadioList](#segmentedradiolist)
  - [IconOptionCard](#iconoptioncard)
  - [DirectionToggleCard](#directiontogglecard)
- [3. Sliders](#3-sliders)
  - [ThickTrackSlider](#thicktrackslider)
  - [StepperSlider](#stepperslider)
  - [ExactValueInputDialog](#exactvalueinputdialog)
  - [VerticalLevelSlider](#verticallevelslider)
- [4. Dropdown menus](#4-dropdown-menus)
  - [ExpressiveDropdownMenu](#expressivedropdownmenu)
- [5. Bottom sheets](#5-bottom-sheets)
  - [Sheet configuration catalogue](#sheet-configuration-catalogue)
  - [OptionsSheet](#optionssheet)
  - [ActionSheet](#actionsheet)
  - [FullHeightPickerSheet](#fullheightpickersheet)
  - [InfoFeedSheet](#infofeedsheet)
  - [TimerSheet](#timersheet)
  - [ProviderListSheet](#providerlistsheet)
  - [PagedSheetWithBottomTabs](#pagedsheetwithbottomtabs)
- [6. Dialogs](#6-dialogs)
  - [ConfirmDialog](#confirmdialog)
  - [TextInputDialog](#textinputdialog)
  - [IconHeaderChoiceDialog](#iconheaderchoicedialog)
  - [OptionCardDialog](#optioncarddialog)
  - [FullScreenDialog](#fullscreendialog)
  - [ProgressDialog](#progressdialog)
  - [ErrorReportDialog](#errorreportdialog)
  - [TimePickerDialog](#timepickerdialog)
  - [Loading and result list dialogs](#loading-and-result-list-dialogs)
- [7. Text fields](#7-text-fields)
  - [PillSearchField](#pillsearchfield)
  - [LabeledFormField](#labeledformfield)
  - [Classic outlined field](#classic-outlined-field)
- [8. Drag-to-reorder list](#8-drag-to-reorder-list)
- [9. Feedback: toasts, snackbars, loading and empty states](#9-feedback-toasts-snackbars-loading-and-empty-states)
- [10. Expandable info card](#10-expandable-info-card)

---

## 0. Shared helpers

Many recipes below use these four helpers. Copy them once into your project.

```kotlin
// 1. Smooth shape shorthand (foundation shape, see foundations docs)
fun smooth(r: Dp) = AbsoluteSmoothCornerShape(r, 60)

// 2. Haptics, gated by a user setting. The app routes every haptic through this.
val LocalHapticsEnabled = staticCompositionLocalOf { true }

fun performHaptic(view: View, enabled: Boolean, constant: Int) {
    if (!enabled) return
    ViewCompat.performHapticFeedback(view, constant)   // e.g. HapticFeedbackConstantsCompat.CLOCK_TICK
}

// 3. Modal sheet state with explicit allowed values (replaces rememberModalBottomSheetState)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberModalSheetState(
    skipPartiallyExpanded: Boolean = false,
    confirmValueChange: (SheetValue) -> Boolean = { true },
): SheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = if (skipPartiallyExpanded) setOf(SheetValue.Hidden, SheetValue.Expanded)
                    else setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded),
    confirmValueChange = confirmValueChange,
)

// 4. Slider state that follows an external value (state survives recomposition,
//    value is pushed in on every recomposition)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberSyncedSliderState(
    value: Float, steps: Int = 0, valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
): SliderState {
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    SideEffect { state.value = value }
    return state
}
```

Haptic constants used across the app:

| Moment | Constant |
|---|---|
| Slider step change | `CLOCK_TICK` |
| Switch toggled / drag started | `GESTURE_START` |
| Drag ended | `GESTURE_END` |
| Reorder move (item swaps) | source passes `HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING` as the constant, which is a flag, not a feedback type; use `HapticFeedbackConstantsCompat.SEGMENT_TICK` when porting |
| Tab selected | Compose `HapticFeedbackType.TextHandleMove` |
| Long-press easter egg | Compose `HapticFeedbackType.LongPress` |

---

## 1. Buttons

### Button shape catalogue

**Source:** many files; collected here.
**Use for:** picking the right shape for a button by role.

| Role | Component | Shape | Container / content | Min height |
|---|---|---|---|---|
| Primary sheet action ("Shuffle all") | `Button` | smooth 16 dp | primary / onPrimary | 56 dp |
| Big tile action ("Play all") | `FilledTonalButton` | smooth 26 dp | primaryContainer / onPrimaryContainer | 80 dp |
| Secondary actions in action sheets | `FilledTonalButton` | `CircleShape` | role-coloured containers (see ActionButtonGrid) | 66 dp |
| Dialog confirm | `Button` | `RoundedCornerShape(16.dp)` | primary / onPrimary | default 40 dp |
| Dialog cancel | `TextButton` | default (full pill) | transparent / primary | default |
| Paired bottom buttons | `Button` | `RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 8.dp, bottomEnd = 8.dp)` and its mirror | primary, errorContainer | 68 dp |
| Sheet save | `Button` | `CircleShape` | primary | 56 dp |
| Card buttons inside info cards | `Button` / `FilledTonalButton` | smooth 14 dp | primary or surfaceContainerHigh | default |
| Toolbar cancel / save | `FilledTonalButton` / `Button` | default pill | secondaryContainer / primary | 48 dp |
| Extended FAB in sheets | `MediumExtendedFloatingActionButton` | smooth 16 dp or `CircleShape` | tertiaryContainer | M3 medium |
| Settings action rows | `FilledTonalButton` full width + `OutlinedButton` (error) | default pill | secondaryContainer; error border | default |

Icon + label spacing inside any button: icon 18 dp, then 8 dp spacer (6 dp inside the compact action grid). Labels in big buttons use `titleMedium` Bold, `maxLines = 2`, `lineHeight = 22.sp`.

---

### PrimaryActionButton

**Source:** `presentation/components/GenreSortBottomSheet.kt` (shuffle button)
**Use for:** the single most important action at the top of a sheet or screen ("Start focus session", "Add task").

**Anatomy:**
```
+------------------------------------------------+
|   [icon]  Label text that can wrap to 2 lines   |   smooth 16 dp, min 56 dp tall
+------------------------------------------------+
```

**Specs:**

| Property | Value |
|---|---|
| Component | `Button` |
| Width | `weight(1f)` in a Row (or `fillMaxWidth()`) |
| Height | `heightIn(min = 56.dp)` |
| Shape | smooth 16 dp |
| Colors | containerColor `primary`, contentColor `onPrimary` |
| Icon | 24 dp default size (`Icons.Rounded.Shuffle` in source) |
| Gap | 8 dp spacer |
| Text | `titleMedium`, `FontWeight.Bold`, `maxLines = 2`, `lineHeight = 22.sp` |

**States & motion:** default M3 ripple and pressed state. No custom animation.

**Compose recipe:**
```kotlin
@Composable
fun PrimaryActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = smooth(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            lineHeight = 22.sp,
        )
    }
}
```

**Porting notes:** Keep it as the only filled `primary` button on the surface; everything else around it is tonal.

---

### ActionButtonGrid

**Source:** `presentation/components/MultiSelectionBottomSheet.kt`, also page 0 of `SongInfoBottomSheet.kt`
**Use for:** a block of 5 to 8 actions on one or more selected items (complete, snooze, move, share, delete).

**Anatomy:**
```
Row 1 (IntrinsicSize.Min, all same height, min 80 dp)
+------------------------+ +----------+ +----------+
| [>]  Play all          | |   [<3]   | |  [share] |
| smooth 26, w 0.5       | | morph,.25| | circle,.25|
+------------------------+ +----------+ +----------+
Row 2  (pill, full width, min 66)
( [dl]  Download                                    )
Row 3
( [q]  Add to queue           ) ( [>|] Play next    )   0.6 / 0.4
Row 4
( [+]  Add to playlist   ) ( [bin]  Delete          )   0.5 / 0.5
```

**Specs:**

| Property | Value |
|---|---|
| Container | `LazyColumn`, `contentPadding = PaddingValues(bottom = 32.dp)`, `verticalArrangement = spacedBy(10.dp)` |
| Row gap | each Row `horizontalArrangement = spacedBy(10.dp)` (matches the column gap) |
| Row 1 height | `Row(Modifier.height(IntrinsicSize.Min))`, children `fillMaxHeight()` |
| Big tile | `FilledTonalButton`, `weight(0.5f)`, `heightIn(min = 80.dp)`, smooth 26 dp, `containerColor primaryContainer`, `contentColor onPrimaryContainer`, `contentPadding = PaddingValues(horizontal = 10.dp)` |
| Big tile text | `titleMediumEmphasized`, `lineHeight = 22.sp` |
| Favorite | see MorphingFavoriteIconButton, `weight(0.25f)`, `fillMaxHeight()` |
| Share | `FilledTonalIconButton`, `weight(0.25f)`, `fillMaxHeight()`, `CircleShape`, container `secondary`, content `onSecondary` |
| Pill rows | `FilledTonalButton`, `CircleShape`, `heightIn(min = 66.dp)` |
| Download pill | full width, primaryContainer / onPrimaryContainer |
| Queue pill | `weight(0.6f)`, tertiaryContainer / onTertiaryContainer |
| Play next pill | `weight(0.4f)`, tertiary / onTertiary |
| Playlist pill | `weight(0.5f)`, secondaryContainer / onSecondaryContainer |
| Delete pill | `weight(0.5f)`, errorContainer / onErrorContainer |
| Pill content | Icon (default 24 dp), 6 dp spacer, `Text(maxLines = 2, lineHeight = 20.sp)` |

**States & motion:** the host column uses `animateContentSize(tween(200))` so rows appearing/disappearing (for example "Delete" only when allowed) resize smoothly.

**Compose recipe:**
```kotlin
data class GridAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun PillAction(
    action: GridAction, container: Color, content: Color, modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = action.onClick,
        modifier = modifier.heightIn(min = 66.dp),
        shape = CircleShape,
        colors = ButtonDefaults.filledTonalButtonColors(container, content),
    ) {
        Icon(action.icon, null)
        Spacer(Modifier.width(6.dp))
        Text(action.label, maxLines = 2, lineHeight = 20.sp)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActionButtonGrid(
    primary: GridAction, isFavorite: Boolean, onToggleFavorite: () -> Unit,
    share: GridAction, wide: GridAction,
    pairA: Pair<GridAction, GridAction>, pairB: Pair<GridAction, GridAction>,
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.animateContentSize(tween(200)),
    ) {
        item {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = primary.onClick,
                    modifier = Modifier.weight(0.5f).heightIn(min = 80.dp),
                    shape = smooth(26.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(cs.primaryContainer, cs.onPrimaryContainer),
                ) {
                    Icon(primary.icon, null)
                    Spacer(Modifier.width(6.dp))
                    Text(primary.label, style = MaterialTheme.typography.titleMediumEmphasized, lineHeight = 22.sp)
                }
                MorphingFavoriteIconButton(isFavorite, onToggleFavorite,
                    Modifier.weight(0.25f).fillMaxHeight())
                FilledTonalIconButton(
                    onClick = share.onClick,
                    modifier = Modifier.weight(0.25f).fillMaxHeight(),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(cs.secondary, cs.onSecondary),
                ) { Icon(share.icon, share.label) }
            }
        }
        item { PillAction(wide, cs.primaryContainer, cs.onPrimaryContainer, Modifier.fillMaxWidth()) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillAction(pairA.first, cs.tertiaryContainer, cs.onTertiaryContainer, Modifier.weight(0.6f))
                PillAction(pairA.second, cs.tertiary, cs.onTertiary, Modifier.weight(0.4f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillAction(pairB.first, cs.secondaryContainer, cs.onSecondaryContainer, Modifier.weight(0.5f))
                PillAction(pairB.second, cs.errorContainer, cs.onErrorContainer, Modifier.weight(0.5f))
            }
        }
    }
}
```

**Porting notes:** The colour rotation is deliberate: each row uses a different tonal family so the grid reads as distinct buttons without borders. Keep the destructive action last and in `errorContainer`. `titleMediumEmphasized` is the M3 Expressive emphasized style; if unavailable use `titleMedium` + `FontWeight.Bold`.

---

### MorphingFavoriteIconButton

**Source:** `presentation/components/MultiSelectionBottomSheet.kt` (like button)
**Use for:** any on/off icon action that should feel physical (star, pin, favourite).

**Anatomy:**
```
 off:  ( [heart-outline] )   radius 60 dp (pill/circle), surfaceVariant
 on :  [ [heart-broken]  ]   radius 26 dp (squircle),    primary
```

**Specs:**

| Property | Value |
|---|---|
| Component | `FilledIconButton` |
| Shape | `RoundedCornerShape(animatedRadius)` (source uses `AbsoluteSmoothCornerShape(animatedRadius, 60)`) |
| Radius | 26 dp when active, 60 dp when inactive; `animateDpAsState(tween(300))` |
| Container | `primary` active, `surfaceVariant` inactive; `animateColorAsState(tween(300))` |
| Content | `onPrimary` active, `onSurfaceVariant` inactive; tween 300 |
| Icon | active `Icons.Rounded.HeartBroken` (tap removes), inactive `Icons.Rounded.FavoriteBorder` |
| Icon size | `FloatingActionButtonDefaults.LargeIconSize` (36 dp) |

**States & motion:** shape, container and content colour all tween 300 ms together.

**Compose recipe:**
```kotlin
@Composable
fun MorphingFavoriteIconButton(
    active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val radius by animateDpAsState(if (active) 26.dp else 60.dp, tween(300), label = "radius")
    val container by animateColorAsState(if (active) cs.primary else cs.surfaceVariant, tween(300), label = "c")
    val content by animateColorAsState(if (active) cs.onPrimary else cs.onSurfaceVariant, tween(300), label = "cc")
    FilledIconButton(
        onClick = onClick,
        modifier = modifier,
        shape = AbsoluteSmoothCornerShape(radius, 60),
        colors = IconButtonDefaults.filledIconButtonColors(container, content),
    ) {
        Icon(
            imageVector = if (active) Icons.Rounded.HeartBroken else Icons.Rounded.FavoriteBorder,
            contentDescription = null,
            modifier = Modifier.size(FloatingActionButtonDefaults.LargeIconSize),
        )
    }
}
```

**Porting notes:** For a to-do app use `Icons.Rounded.PushPin` / `Icons.Outlined.PushPin`. Showing the "undo" glyph in the active state (heart-broken) tells the user what a tap will do.

---

### SplitPillButtonPair

**Source:** `presentation/components/TimerOptionsBottomSheet.kt` (bottom buttons)
**Use for:** two equal-weight bottom actions that should look like one split control (Custom / Cancel, Edit / Delete).

**Anatomy:**
```
(  Custom time      ][  Cancel timer   )
 start 50 / end 8      start 8 / end 50     8 dp radius at the seam, 6 dp gap
```

**Specs:**

| Property | Value |
|---|---|
| Row | `fillMaxWidth()`, `padding(vertical = 16.dp, horizontal = 6.dp)`, `spacedBy(6.dp)`, `height(68.dp)` |
| Left | `Button`, `weight(1f)`, `fillMaxHeight()`, `RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 8.dp, bottomEnd = 8.dp)`, default primary colours |
| Right | `Button`, `weight(1f)`, `RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 50.dp, bottomEnd = 50.dp)`, container `errorContainer`, content `onErrorContainer` |
| Text | default button label |

**Compose recipe:**
```kotlin
@Composable
fun SplitPillButtonPair(
    leftText: String, onLeft: () -> Unit,
    rightText: String, onRight: () -> Unit,
    rightIsDestructive: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 6.dp).height(68.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Button(
            onClick = onLeft,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 8.dp, bottomEnd = 8.dp),
        ) { Text(leftText) }
        Button(
            onClick = onRight,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 50.dp, bottomEnd = 50.dp),
            colors = if (rightIsDestructive)
                ButtonDefaults.buttonColors(cs.errorContainer, cs.onErrorContainer)
            else ButtonDefaults.buttonColors(),
        ) { Text(rightText) }
    }
}
```

**Porting notes:** This is a hand-made version of the M3 "connected button group" look. Use `ButtonGroupDefaults.connectedLeadingButtonShapes()` if you want the official morphing variant.

---

### Icon button variants

**Source:** `CollapsibleCommonTopBar.kt`, `FileExplorerBottomSheet.kt`, `MultiSelectionBottomSheet.kt`, `PlaylistBottomSheet.kt`, `SongInfoBottomSheet.kt`
**Use for:** every icon-only action.

| Variant | Where | Component | Colors | Size / shape | Icon |
|---|---|---|---|---|---|
| Back (top bar) | collapsing header | `FilledIconButton` | surfaceContainerLow / onSurface | 40 dp default, circle; `padding(start = 12.dp, top = 4.dp)` | `Icons.AutoMirrored.Rounded.ArrowBack` |
| Close (full-screen dialog) | top bar navigation | `FilledIconButton` | surfaceContainerLowest / onSurface | default; `padding(start = 6.dp)` | `Icons.Rounded.Close` |
| Refresh (full-screen dialog) | top bar action | `FilledIconButton` | secondaryContainer / onSecondaryContainer | default; `padding(end = 6.dp)` | `Icons.Rounded.Refresh` |
| Close (sheet header) | sheet title row | `IconButton` | transparent | default | `Icons.Rounded.Close` |
| View toggle | next to search | `FilledTonalIconButton` | default tonal | default | `Icons.Rounded.GridView` / `Icons.AutoMirrored.Rounded.ViewList` |
| Tall edit | sheet header | `FilledTonalIconButton` | surfaceBright / onSurface | `height(74.dp)` (or `fillMaxHeight()` with `padding(vertical = 6.dp)`), icon `padding(horizontal = 8.dp)` | `Icons.Rounded.Edit` |
| Info (top bar action) | edit screen | `FilledTonalIconButton` | default tonal | `CircleShape`, `padding(end = 10.dp)` | `Icons.Rounded.Info` |
| Drag handle | reorder rows | `FilledIconButton` | surfaceContainerHigh / onSurfaceVariant | `size(44.dp)` | `Icons.Rounded.DragIndicator` |
| Row add / remove | reorder rows | `FilledIconButton` | secondaryContainer; or surfaceContainerLowest (disabled: surfaceContainerHighest at 0.38) | default | `Icons.Rounded.Add` / `Icons.Rounded.Remove` |
| Confirm square | picker bottom bar | `FilledIconButton` | tertiaryContainer / onTertiaryContainer | `size(56.dp)`, `RoundedCornerShape(16.dp)`; icon 28 dp | `Icons.Rounded.Check` |
| Stepper -/+ | slider sides | `FilledTonalIconButton` | default tonal | default | `Icons.Rounded.Remove` / `Icons.Rounded.Add` |
| Social link | list row trailing | `IconButton` | tint primary | `size(40.dp)` | brand drawable |

**Compose recipe (top-bar pair):**
```kotlin
@Composable
fun TopBarCloseButton(onClick: () -> Unit) = FilledIconButton(
    onClick = onClick,
    modifier = Modifier.padding(start = 6.dp),
    colors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ),
) { Icon(Icons.Rounded.Close, contentDescription = "Close") }

@Composable
fun TopBarAccentAction(icon: ImageVector, label: String, onClick: () -> Unit) = FilledIconButton(
    onClick = onClick,
    modifier = Modifier.padding(end = 6.dp),
    colors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ),
) { Icon(icon, contentDescription = label) }
```

**Porting notes:** Icon buttons are almost never transparent. The app prefers a filled circle in a surface tone a step away from the background, so the touch target is visible.

---

### Floating action buttons

**Source:** `ChangelogBottomSheet.kt`, `BetaInfoBottomSheet.kt`, `FileExplorerBottomSheet.kt`, `SongPickerBottomSheet.kt`, `SettingsCategoryScreen.kt` (backup dialog)
**Use for:** the confirm or primary action floating over a long sheet or full-screen dialog.

| Variant | Component | Shape | Colors | Placement | Content |
|---|---|---|---|---|---|
| Sheet close/ack | `MediumExtendedFloatingActionButton` | smooth 16 dp | tertiaryContainer / onTertiaryContainer | `Alignment.BottomEnd`, `padding(24.dp)` | icon + text |
| Info sheet CTA | `ExtendedFloatingActionButton` | smooth 18 dp | primaryContainer / onPrimaryContainer | BottomEnd, padding 24 | icon + text |
| Full-screen dialog done | `MediumExtendedFloatingActionButton` (Scaffold `floatingActionButton`) | `CircleShape` | tertiaryContainer | Scaffold default (end) | `Icons.Rounded.Done` + 10 dp + text |
| Picker confirm (large) | `LargeExtendedFloatingActionButton` | `RoundedCornerShape(20.dp)` | tertiaryContainer | bottom bar | `Icons.Rounded.Check` 28 dp + 10 dp + `titleMedium` Bold RoundedSans |
| Bottom-app-bar CTA | `ExtendedFloatingActionButton` | `RoundedCornerShape(16.dp)`, `height(48.dp)` | tertiaryContainer (or primaryContainer) | inside `BottomAppBar` | text, or `LoadingIndicator` while busy |

**States & motion:** all use `FloatingActionButtonDefaults.elevation(0.dp)` or default; none animate except the onboarding pager FAB (see the settings-and-onboarding file, `MorphingNextFab`).

Long sheets with a floating button always add:
- a bottom spacer of 104 to 120 dp at the end of the list so the last item can scroll above the FAB;
- a 30 dp bottom gradient fade (see InfoFeedSheet).

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxScope.SheetFab(text: String, icon: ImageVector, onClick: () -> Unit) {
    MediumExtendedFloatingActionButton(
        onClick = onClick,
        modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
        shape = smooth(16.dp),
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        icon = { Icon(icon, null) },
        text = { Text(text) },
    )
}
```

---

### FloatingDoneToolbar

**Source:** `presentation/components/ReorderTabsSheet.kt` (`FloatingToolBar`)
**Use for:** a floating "Reset / Done" control centred at the bottom of an editing sheet.

**Anatomy:**
```
      +-------------------------------+   smooth 22, surfaceContainerHigh
      |  (reset)   ( [check] Done )   |   padding 12, gap 10
      +-------------------------------+
```

**Specs:**

| Property | Value |
|---|---|
| Outer | `Box(Modifier.padding(8.dp).clip(smooth(22.dp)).background(surfaceContainerHigh))` |
| Row | `padding(12.dp)`, `spacedBy(10.dp)`, `CenterVertically` |
| Reset | `IconButton`, icon restart (outline_restart_alt drawable; `Icons.Rounded.RestartAlt`), tint onSurfaceVariant |
| Done | `MediumExtendedFloatingActionButton`, `CircleShape`, icon `Icons.Rounded.Check`, text "Done" |
| Placement | Scaffold `floatingActionButton`, `floatingActionButtonPosition = FabPosition.Center` |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingDoneToolbar(onReset: () -> Unit, onDone: () -> Unit) {
    Box(
        Modifier.padding(8.dp)
            .clip(smooth(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onReset) {
                Icon(Icons.Rounded.RestartAlt, "Reset", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MediumExtendedFloatingActionButton(
                onClick = onDone,
                shape = CircleShape,
                icon = { Icon(Icons.Rounded.Check, null) },
                text = { Text("Done") },
            )
        }
    }
}
```

**Porting notes:** Reset opens a confirmation `AlertDialog` first (see ConfirmDialog). Saving shows a `ContainedLoadingIndicator` with text and waits 700 ms before dismissing, so the user sees the save happen.

---

### Text, outlined and destructive buttons

**Source:** `SettingsComponents.kt` (`RefreshLibraryItem`, `ActionSettingsItem`), `EditSongSheet.kt`, `DeletePlaylistsConfirmationDialog.kt`
**Use for:** secondary and destructive actions in lists and dialogs.

| Variant | Spec |
|---|---|
| Full-width tonal action | `FilledTonalButton(Modifier.fillMaxWidth())`, icon 18 dp + 8 dp + label |
| Destructive outlined | `OutlinedButton(Modifier.fillMaxWidth())`, `border = BorderStroke(1.dp, error.copy(alpha = 0.5f))`, `contentColor = error`, icon `Icons.Rounded.DeleteForever` 18 dp + 8 dp |
| Destructive text (dialog) | `TextButton` whose `Text` has `color = error` |
| Inline delete | `TextButton`, aligned End, icon 18 dp + 6 dp + "Delete" |
| Add row | `OutlinedButton`, icon `Icons.Rounded.Add` 18 dp + 8 dp; disabled when a limit is reached (24 items in source) |
| Every button label | `maxLines = 1`, `overflow = TextOverflow.Ellipsis` (dialog buttons) |

```kotlin
@Composable
fun DestructiveOutlinedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val error = MaterialTheme.colorScheme.error
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, error.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = error),
    ) {
        Icon(Icons.Rounded.DeleteForever, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
```

---

## 2. Toggles, segmented controls and chips

### ToggleSegmentButton

**Source:** `presentation/components/ToggleSegmentButton.kt:194`
**Use for:** a 2 to 4 option switcher where the active option morphs its corners (List / Board, Today / Week).

**Anatomy:**
```
Row(height 48, gap 8)
+==================+  +------------------+
||  [icon] Songs  ||  |     Albums       |     active: radius animates to activeCornerRadius
+==================+  +------------------+     inactive: radius 8 dp
```

**Specs:**

| Property | Value |
|---|---|
| Host row | `Row(Modifier.fillMaxWidth().height(48.dp), spacedBy(8.dp))`, each button `weight(1f)` |
| Container | `Box(fillMaxSize().clip(RoundedCornerShape(radius)).background(bg).clickable{})` |
| Semantics | `stateDescription = "on" / "off"` |
| Active colors | background `primary` (caller-set `activeColor`), content `onPrimary` |
| Inactive colors | background `surfaceVariant` (default param `Color.Gray`; always pass a role), content `onSurfaceVariant` (text-only overload defaults to `primary`) |
| Disabled | background `copy(alpha = 0.5f)`; inner content `graphicsLayer { alpha = 0.38f }` |
| Inner padding | `padding(horizontal = 10.dp)`, centred |
| Icon only | 24 dp |
| Icon + text | icon 18 dp, 8 dp spacer, Row `padding(horizontal = 8.dp)` |
| Text | `bodyMedium`, `FontWeight.Bold` |
| Corner radius | active = `activeCornerRadius` (default 8 dp, sort sheet uses 32 dp), inactive = 8 dp |

**States & motion:**
- background colour: `animateColorAsState(tween(250))`
- corner radius: `animateDpAsState(spring(stiffness = Spring.StiffnessLow))` (default damping 1.0, so it eases without overshoot)

**Compose recipe:**
```kotlin
@Composable
fun ToggleSegmentButton(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    activeCornerRadius: Dp = 32.dp,
) {
    val cs = MaterialTheme.colorScheme
    val bgTarget = if (active) cs.primary else cs.surfaceVariant
    val bg by animateColorAsState(
        if (enabled) bgTarget else bgTarget.copy(alpha = 0.5f), tween(250), label = "bg")
    val radius by animateDpAsState(
        if (active) activeCornerRadius else 8.dp, spring(stiffness = Spring.StiffnessLow), label = "r")
    val content = if (active) cs.onPrimary else cs.onSurfaceVariant
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(radius))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { stateDescription = if (active) "on" else "off" },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.38f }.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = content, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = content, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
    }
}

// Usage
Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    ToggleSegmentButton("Tasks", sel == 0, { sel = 0 }, Modifier.weight(1f))
    ToggleSegmentButton("Projects", sel == 1, { sel = 1 }, Modifier.weight(1f))
}
```

**Porting notes:** The buttons are separate (8 dp gap), unlike the connected row below. Use this one when the options are big targets in a sheet; use ConnectedToggleButtonRow inside settings rows.

---

### ConnectedToggleButtonRow

**Source:** `presentation/components/ConnectedToggleButtonRow.kt`
**Use for:** single-choice options in a settings row or form (Low / Medium / High priority).

**Anatomy:**
```
( [v] Low  )( Medium )( High  )      leading/middle/trailing connected shapes,
                                     2 dp gap (ConnectedSpaceBetween), 48 dp tall
```

**Specs:**

| Property | Value |
|---|---|
| Row | `horizontalArrangement = spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)` |
| Button | M3 `ToggleButton`, `weight(1f)`, `height(48.dp)`, `semantics { role = Role.RadioButton }`, `elevation = null` |
| Shapes | first `ButtonGroupDefaults.connectedLeadingButtonShapes()`, last `connectedTrailingButtonShapes()`, others `connectedMiddleButtonShapes()` |
| Colors | `ToggleButtonDefaults.colors(containerColor = surfaceContainerHigh, contentColor = onSurface, checkedContainerColor = primary, checkedContentColor = onPrimary)` |
| Check icon | when selected: `Icons.Rounded.Check`, 18 dp, passed as the `icon` slot |
| Label | `labelLarge`, Bold when selected else Medium, `maxLines = 1`, Ellipsis |

**States & motion:** the M3 ToggleButton morphs its shape on press and on check (built-in). No extra animation.

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectedToggleButtonRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            ToggleButton(
                checked = selected,
                onCheckedChange = { onSelect(index) },
                modifier = Modifier.weight(1f).height(48.dp).semantics { role = Role.RadioButton },
                icon = if (selected) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }
                } else null,
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                elevation = null,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
```

**Porting notes:** In material3 1.5 the `ToggleButton` overload with an `icon` slot may not exist in your version; if not, put the icon in the content lambda followed by `Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))`.

---

### AnimatedButtonGroupSwitcher

**Source:** `presentation/components/FileExplorerBottomSheet.kt:528` (`FileExplorerModeSwitcher`)
**Use for:** a two-mode switch where the selected half grows (Active / Archived).

**Anatomy:**
```
(  Folders (wider, 1.15)   )( All subfolders (1.0) )     height 52, connected
```

**Specs:**

| Property | Value |
|---|---|
| Container | `ButtonGroup(overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) })`, `fillMaxWidth().height(52.dp)`, `spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)` |
| Item | `customItem(buttonGroupContent = { ToggleButton(...) }, menuContent = { SelectableDropdownMenuItem(...) })` |
| Weight | `weight(if (selected) 1.15f else 1f)` plus `animateWidth(interactionSource)` |
| Shapes | connected leading / trailing |
| Colors | container `surfaceContainer` / onSurface, checked `primary` / onPrimary |
| Padding | `contentPadding = PaddingValues(horizontal = 10.dp)` |
| Text | `labelLarge`, `fontFamily = RoundedSans`, Bold if selected else Medium |
| Semantics | `role = Role.Tab` |
| Overflow menu item | `SelectableDropdownMenuItem(selected, shapes = MenuDefaults.itemShape(index, count), selectedLeadingIcon = Check)` |

**States & motion:** `animateWidth` widens a pressed button (M3 Expressive spring). Weight change is instant; the ToggleButton's internal shape morph covers it.

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnimatedButtonGroupSwitcher(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    ButtonGroup(
        overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        labels.forEachIndexed { index, label ->
            customItem(
                buttonGroupContent = {
                    val isSel = index == selected
                    val source = remember(index) { MutableInteractionSource() }
                    ToggleButton(
                        checked = isSel,
                        onCheckedChange = { onSelect(index) },
                        modifier = Modifier.weight(if (isSel) 1.15f else 1f)
                            .animateWidth(source).height(52.dp)
                            .semantics { role = Role.Tab },
                        shapes = if (index == 0) ButtonGroupDefaults.connectedLeadingButtonShapes()
                                 else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary),
                        elevation = null,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        interactionSource = source,
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, fontFamily = RoundedSans,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                menuContent = { menuState ->
                    SelectableDropdownMenuItem(
                        selected = index == selected,
                        onClick = { onSelect(index); menuState.dismiss() },
                        text = { Text(label) },
                        shapes = MenuDefaults.itemShape(index, labels.size),
                        selectedLeadingIcon = { Icon(Icons.Rounded.Check, null) },
                    )
                },
            )
        }
    }
}
```

---

### PillTab (TabAnimation)

**Source:** `presentation/screens/TabAnimation.kt:33`
**Use for:** each tab inside a pill tab bar; selection bounces and pushes its neighbour.

**Anatomy:**
```
 ( Tab A )  (( Tab B ))  ( Tab C )
             selected: primary pill, scales 1 -> 1.05 -> 1
 neighbour nudges 12 px away and back
```

**Specs:**

| Property | Value |
|---|---|
| Base | M3 `Tab(selected, onClick, text = content, selectedContentColor = c, unselectedContentColor = c)` |
| Modifier chain | `padding(5.dp)` then `graphicsLayer { scaleX; translationX; transformOrigin }` then `clip(CircleShape)` then `background(color, RoundedCornerShape(50))` |
| Selected colors | background `primary`, content `onPrimary` |
| Unselected colors | background `surface` (callers pass `surfaceContainerLowest` or transparent), content `onSurface` at 0.9 |
| Transform origin | default centre; the first and last tabs of a bar use `TransformOrigin(0f, 0.5f)` and `TransformOrigin(1f, 0.5f)` so they grow inwards |
| Haptic | `HapticFeedbackType.TextHandleMove` on click |

**States & motion:**
- colours: `animateColorAsState(tween(200))`
- on a selection change (skipped on first composition):
  - selected tab: `scale` 1 -> 1.05 -> 1, each leg `tween(250, FastOutSlowInEasing)`
  - tab at distance 1 from the new selection: `translationX` 0 -> +/-12 px (away from the selected tab) -> 0, same tween
  - all other tabs snap to scale 1, offset 0

**Compose recipe:**
```kotlin
@Composable
fun PillTab(
    index: Int,
    selectedIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    onSelectedColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedColor: Color = MaterialTheme.colorScheme.surface,
    onUnselectedColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
    transformOrigin: TransformOrigin = TransformOrigin.Center,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val isSelected = index == selectedIndex
    val scale = remember { Animatable(1f) }
    val offsetX = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    val spec = tween<Float>(250, easing = FastOutSlowInEasing)
    val bg by animateColorAsState(if (isSelected) selectedColor else unselectedColor, tween(200), label = "bg")
    val fg by animateColorAsState(if (isSelected) onSelectedColor else onUnselectedColor, tween(200), label = "fg")

    LaunchedEffect(selectedIndex) {
        if (first) { first = false; return@LaunchedEffect }
        if (isSelected) {
            launch { scale.animateTo(1.05f, spec); scale.animateTo(1f, spec) }
            offsetX.snapTo(0f)
        } else {
            scale.snapTo(1f)
            val d = index - selectedIndex
            if (abs(d) == 1) launch {
                offsetX.animateTo(12f * d.sign, spec); offsetX.animateTo(0f, spec)
            } else offsetX.snapTo(0f)
        }
    }

    Tab(
        modifier = modifier
            .padding(5.dp)
            .graphicsLayer {
                scaleX = scale.value
                translationX = offsetX.value
                this.transformOrigin = transformOrigin
            }
            .clip(CircleShape)
            .background(bg, RoundedCornerShape(50)),
        selected = isSelected,
        onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
        text = content,
        selectedContentColor = fg,
        unselectedContentColor = fg,
    )
}
```

---

### PillTabBar

**Source:** `SongInfoBottomSheet.kt` (bottom tabs), `SongPickerBottomSheet.kt`, `FileExplorerBottomSheet.kt` (storage tabs)
**Use for:** 2 or 3 tabs in a capsule, either floating at the bottom of a sheet or under a header.

**Anatomy:**
```
 .-----------------------------------------.   surfaceContainerHigh capsule, inner padding 5
 | (( [i] Actions )) (   [i] Details     ) |
 '-----------------------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Component | `PrimaryTabRow(selectedTabIndex, containerColor = Color.Transparent, divider = {}, indicator = {})` |
| Modifier (floating) | `align(BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp).clip(CircleShape).background(surfaceContainerHigh).padding(5.dp)` |
| Modifier (in bottom bar row) | `weight(1f).clip(CircleShape).background(surfaceContainerHigh).padding(5.dp)` |
| Tabs | `PillTab`; first tab `transformOrigin = TransformOrigin(0f, 0.5f)`, last tab `TransformOrigin(1f, 0.5f)` |
| Tab content | `Row { Icon(Modifier.padding(horizontal = 4.dp) or size(18.dp)); Spacer(4 to 8 dp); Text(fontFamily = RoundedSans, fontWeight = Bold) }` |
| Header variant (FileExplorer) | same `PrimaryTabRow` with transparent indicator, no capsule background |

**Compose recipe:**
```kotlin
@Composable
fun PillTabBar(
    tabs: List<Pair<String, ImageVector>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    PrimaryTabRow(
        selectedTabIndex = selected,
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(5.dp),
        containerColor = Color.Transparent,
        divider = {},
        indicator = {},
    ) {
        tabs.forEachIndexed { i, (label, icon) ->
            PillTab(
                index = i, selectedIndex = selected, onClick = { onSelect(i) },
                transformOrigin = when (i) {
                    0 -> TransformOrigin(0f, 0.5f)
                    tabs.lastIndex -> TransformOrigin(1f, 0.5f)
                    else -> TransformOrigin.Center
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(label, fontFamily = RoundedSans, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
```

**Porting notes:** The capsule floats over content, so the content above it needs bottom padding of about 80 dp.

---

### ScrollablePillTabRow

**Source:** `presentation/screens/EqualizerScreen.kt:435` (`PresetTabsRow`)
**Use for:** many presets or filters in one horizontally scrolling row (tags, saved filters).

**Specs:**

| Property | Value |
|---|---|
| Component | `PrimaryScrollableTabRow(selectedTabIndex, edgePadding = 12.dp, containerColor = Color.Transparent, divider = {}, indicator = {})` |
| Size | `fillMaxWidth().height(56.dp)` |
| Tabs | `PillTab(unselectedColor = surfaceContainerLowest)` |
| Label | `labelLarge`, Bold when selected else Medium |
| Pinned marker | after the label: 4 dp spacer + `Icons.Filled.Star` 10 dp, tint onPrimary when selected else primary |
| Trailing "edit" tab | a final `PillTab(index = -1)` whose content is `Icons.Rounded.Edit` 18 dp; it is never selected and its click opens the editor |

```kotlin
PrimaryScrollableTabRow(
    selectedTabIndex = selected, edgePadding = 12.dp,
    containerColor = Color.Transparent, divider = {}, indicator = {},
    modifier = Modifier.fillMaxWidth().height(56.dp),
) {
    filters.forEachIndexed { i, f ->
        PillTab(i, selected, { onSelect(i) },
            unselectedColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Text(f.name, style = MaterialTheme.typography.labelLarge,
                fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium)
        }
    }
    PillTab(-1, selected, onEdit, unselectedColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Icon(Icons.Rounded.Edit, "Edit", Modifier.size(18.dp))
    }
}
```

---

### SmoothFilterChip

**Source:** `presentation/components/SongPickerBottomSheet.kt`, `PlaybackSpeedControls.kt`, `EditSongSheet.kt`
**Use for:** filter toggles above a list and quick-value presets.

**Anatomy:**
```
 ( [<3] Favorites )   unselected: smooth pill, surfaceContainerHigh
 [ [<3] Favorites ]   selected:   smooth 12,   primaryContainer
```

**Specs (picker filter):**

| Property | Value |
|---|---|
| Component | `FilterChip(selected, onClick, label, leadingIcon)` |
| Shape | `ShapeCache.smooth12` when selected, `ShapeCache.smoothPill` when not (shape swap, not animated) |
| Border | `FilterChipDefaults.filterChipBorder(enabled = true, selected, borderColor = Color.Transparent, selectedBorderColor = Color.Transparent, borderWidth = 0.dp, selectedBorderWidth = 0.dp)` |
| Colors | containerColor surfaceContainerHigh, labelColor onSurfaceVariant, iconColor onSurfaceVariant, selectedContainerColor primaryContainer, selectedLabelColor onPrimaryContainer, selectedLeadingIconColor onPrimaryContainer |
| Leading icon | `Modifier.size(FilterChipDefaults.IconSize)` (18 dp) |
| Placement | `Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp))` |

**Specs (preset chips):** `FlowRow(horizontalArrangement = spacedBy(8.dp))` of default `FilterChip`s, label is the value ("1.25x"), selected when the current value matches. Rating chips: horizontally scrolling `Row(spacedBy(8.dp))` of default `FilterChip`s.

**Compose recipe:**
```kotlin
@Composable
fun SmoothFilterChip(label: String, icon: ImageVector?, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(FilterChipDefaults.IconSize)) } },
        shape = if (selected) smooth(12.dp) else CircleShape,
        border = FilterChipDefaults.filterChipBorder(
            enabled = true, selected = selected,
            borderColor = Color.Transparent, selectedBorderColor = Color.Transparent,
            borderWidth = 0.dp, selectedBorderWidth = 0.dp,
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = cs.surfaceContainerHigh,
            labelColor = cs.onSurfaceVariant,
            iconColor = cs.onSurfaceVariant,
            selectedContainerColor = cs.primaryContainer,
            selectedLabelColor = cs.onPrimaryContainer,
            selectedLeadingIconColor = cs.onPrimaryContainer,
        ),
    )
}
```

---

### Switch styles

**Source:** `SettingsComponents.kt` (`SwitchSettingItem`), `LibrarySortBottomSheet.kt` (`LibrarySheetToggleCard`), `TimerOptionsBottomSheet.kt`, `SettingsCategoryScreen.kt` (backup cards)
**Use for:** every on/off control. Three colour sets exist; pick by the surface the switch sits on.

| Set | Used on | checkedThumb | checkedTrack | checkedBorder | checkedIcon | uncheckedThumb | uncheckedTrack | uncheckedIcon |
|---|---|---|---|---|---|---|---|---|
| A. Settings (default) | surfaceContainer rows | onPrimary | primary | (default) | primary | onSurface | surfaceVariant | surfaceVariant |
| B. Tertiary card | card that turns `tertiary` when on | tertiary | onTertiary | onTertiary | onTertiary | onSurfaceVariant | surfaceVariant | (default) |
| C. Tertiary container | card that turns `tertiary` when on (timer sheet) | tertiary | tertiaryContainer | (default) | icon tinted tertiaryContainer | default | default | default |
| D. Backup card | selectable cards | as A | as A | | as A | onSurfaceVariant | surfaceVariant | surfaceVariant |

Thumb content:
- Settings rows (set A): `AnimatedContent(checked, transitionSpec = { fadeIn(tween(100)) togetherWith fadeOut(tween(100)) })` showing `Icons.Rounded.Check` when on and `Icons.Rounded.Close` when off, size `SwitchDefaults.IconSize` (16 dp).
- Cards (B, C): `Icons.Rounded.Check` only when checked, `null` otherwise.
- Plain switches in onboarding and the equalizer: default colours; equalizer effect cards use `Modifier.scale(0.8f)`.

Haptic: `GESTURE_START` on every toggle.

**Compose recipe (set A):**
```kotlin
@Composable
fun SettingsSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val hapticsOn = LocalHapticsEnabled.current
    Switch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = {
            performHaptic(view, hapticsOn, HapticFeedbackConstantsCompat.GESTURE_START)
            onCheckedChange(it)
        },
        thumbContent = {
            AnimatedContent(checked, transitionSpec = {
                fadeIn(tween(100)) togetherWith fadeOut(tween(100))
            }, label = "thumb") { on ->
                Icon(if (on) Icons.Rounded.Check else Icons.Rounded.Close, null,
                    Modifier.size(SwitchDefaults.IconSize))
            }
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary, checkedIconColor = cs.primary,
            uncheckedThumbColor = cs.onSurface, uncheckedTrackColor = cs.surfaceVariant,
            uncheckedIconColor = cs.surfaceVariant,
        ),
    )
}
```

---

### ToggleCard

**Source:** `presentation/components/LibrarySortBottomSheet.kt:520` (`LibrarySheetToggleCard`), same pattern in `TimerOptionsBottomSheet.kt`
**Use for:** a single on/off option inside a sheet that deserves more weight than a list row ("Show completed tasks").

**Anatomy:**
```
 off: (  Show completed                              [ o   ] )   radius 50 dp pill, surfaceContainerLow
 on : [  Show completed                              [   v ] ]   radius 18 dp, tertiary background
```

**Specs:**

| Property | Value |
|---|---|
| Shape | smooth with animated radius: 18 dp checked, 50 dp unchecked (`animateDpAsState`, default spring). A fixed 20 dp variant exists for the advanced-sort card. |
| Background | `tertiary` checked, `surfaceContainerLow` unchecked (timer sheet: `surfaceContainerHigh`), `animateColorAsState` |
| Click | whole card `clickable { onCheckedChange(!checked) }` |
| Row | `fillMaxWidth().padding(vertical = 8.dp, horizontal = 16.dp)`, CenterVertically |
| Text | `bodyLarge`, `weight(1f)`, `padding(start = 6.dp, end = 8.dp)`, colour onTertiary checked / onSurface unchecked |
| Switch | colour set B (or C in timer sheet), thumb Check when checked |
| Haptic | GESTURE_START (timer variant) |

**Compose recipe:**
```kotlin
@Composable
fun ToggleCard(text: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val radius by animateDpAsState(if (checked) 18.dp else 50.dp, label = "r")
    val bg by animateColorAsState(if (checked) cs.tertiary else cs.surfaceContainerLow, label = "bg")
    Box(
        Modifier.fillMaxWidth()
            .clip(AbsoluteSmoothCornerShape(radius, 60))
            .background(bg)
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge,
                color = if (checked) cs.onTertiary else cs.onSurface,
                modifier = Modifier.weight(1f).padding(start = 6.dp, end = 8.dp))
            Switch(
                checked = checked, onCheckedChange = onCheckedChange,
                thumbContent = if (checked) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
                } else null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = cs.tertiary, checkedTrackColor = cs.onTertiary,
                    checkedBorderColor = cs.onTertiary, checkedIconColor = cs.onTertiary,
                    uncheckedThumbColor = cs.onSurfaceVariant, uncheckedTrackColor = cs.surfaceVariant,
                ),
            )
        }
    }
}
```

**Porting notes:** The pill-to-squircle morph is the main expressive cue: an option that is "on" gets a firmer shape.

---

### SegmentedRadioList

**Source:** `presentation/components/LibrarySortBottomSheet.kt` (sort options)
**Use for:** single choice from 3 to 10 text options in a sheet (Sort by, Group by).

**Anatomy:**
```
 .--------------------------------------------.  outer clip 20 dp, 4 dp gaps
 |  Title A-Z                           (o)   |  selected: secondaryContainer
 |--------------------------------------------|
 |  Date added                          ( )   |  unselected: surfaceContainerLow
 |--------------------------------------------|
 |  Duration                            ( )   |  each item clip 8 dp
 '--------------------------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Group | `Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)), verticalArrangement = spacedBy(4.dp))` |
| Item | `Surface(color, Modifier.clip(RoundedCornerShape(8.dp)).selectable(selected, role = Role.RadioButton, onClick))` |
| Item color | secondaryContainer selected, surfaceContainerLow otherwise |
| Item row | `padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)`, `SpaceBetween`, CenterVertically |
| Text | `bodyLarge`, onSecondaryContainer selected / onSurface otherwise |
| Trailing | `RadioButton(selected = selected, onClick = null)` |
| Parent | the sheet column carries `selectableGroup()` |

**Compose recipe:**
```kotlin
@Composable
fun SegmentedRadioList(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val isSel = i == selected
            Surface(
                color = if (isSel) cs.secondaryContainer else cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .selectable(selected = isSel, role = Role.RadioButton, onClick = { onSelect(i) }),
            ) {
                Row(
                    Modifier.padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.bodyLarge,
                        color = if (isSel) cs.onSecondaryContainer else cs.onSurface,
                        modifier = Modifier.weight(1f))
                    RadioButton(selected = isSel, onClick = null)
                }
            }
        }
    }
}
```

**Porting notes:** The "outer 20, inner 8, gap 4" rule is the segmented-list idiom of the whole app. `getSegmentedItemShape` is the per-item version of the same idea (outer 24, inner 8).

---

### IconOptionCard

**Source:** `presentation/components/GenreSortBottomSheet.kt` (`SortOptionCard`)
**Use for:** a short list of choices that each have an icon.

**Specs:**

| Property | Value |
|---|---|
| Component | `Surface(onClick, shape = smooth(16.dp), color)`, `fillMaxWidth().height(64.dp)` |
| Color | secondaryContainer selected, surfaceContainerHigh otherwise |
| Row | `padding(horizontal = 20.dp)`, CenterVertically |
| Icon | 24 dp |
| Gap | 16 dp |
| Text | `titleMedium`, SemiBold, `weight(1f)` |
| Trailing | `Icons.Rounded.Check` when selected |
| List | `Column(spacedBy(12.dp))` |

```kotlin
@Composable
fun IconOptionCard(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, shape = smooth(16.dp),
        color = if (selected) cs.secondaryContainer else cs.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().height(64.dp),
    ) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, null)
        }
    }
}
```

---

### DirectionToggleCard

**Source:** `presentation/components/LibrarySortBottomSheet.kt` (`SortDirectionCard`)
**Use for:** a two-state value with a big, animated glyph (Ascending / Descending, Newest / Oldest).

**Anatomy:**
```
 .--------------------------------------------.  smooth 18, primaryContainer (asc)
 | ( v )   Sort order                          |  or tertiaryContainer (desc)
 |  44dp   Descending                          |
 '--------------------------------------------'
   arrow rotates 0 -> 180 and scales 1 -> 1.08
```

**Specs:**

| Property | Value |
|---|---|
| Container | `Box(clip(smooth(18.dp)).background(container).clickable)`, `alpha(0.72f)` when disabled |
| Container color | disabled surfaceContainerLow, descending tertiaryContainer, ascending primaryContainer; `spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)` |
| Content color | matching onX roles (disabled onSurfaceVariant); `spring(0.86f, StiffnessMediumLow)` |
| Row | `padding(14.dp)`, `spacedBy(14.dp)` |
| Icon disc | 44 dp `CircleShape`, colour = content colour at alpha 0.16 (0.1 when disabled), `animateColorAsState` |
| Icon | `Icons.Rounded.ArrowDownward` 24 dp; rotation 0 deg (desc) / 180 deg (asc) with `spring(0.7f, StiffnessLow)`; scale 1 / 1.08 with `spring(0.62f, StiffnessMediumLow)` |
| Overline | `labelLarge`, content colour at 0.82 |
| Value | `titleMedium`, SemiBold |

**Compose recipe:**
```kotlin
@Composable
fun DirectionToggleCard(ascending: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val t = updateTransition(ascending, label = "dir")
    val container by t.animateColor({ spring(0.82f, Spring.StiffnessMediumLow) }, label = "c") { asc ->
        when { !enabled -> cs.surfaceContainerLow; asc -> cs.primaryContainer; else -> cs.tertiaryContainer }
    }
    val content by t.animateColor({ spring(0.86f, Spring.StiffnessMediumLow) }, label = "cc") { asc ->
        when { !enabled -> cs.onSurfaceVariant; asc -> cs.onPrimaryContainer; else -> cs.onTertiaryContainer }
    }
    val rotation by t.animateFloat({ spring(0.7f, Spring.StiffnessLow) }, label = "rot") { if (it) 180f else 0f }
    val scale by t.animateFloat({ spring(0.62f, Spring.StiffnessMediumLow) }, label = "s") { if (it) 1.08f else 1f }
    val disc by animateColorAsState(content.copy(alpha = if (enabled) 0.16f else 0.1f), label = "disc")

    Box(
        Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.72f)
            .clip(smooth(18.dp)).background(container)
            .clickable(enabled = enabled, onClick = onToggle)
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(disc), Alignment.Center) {
                Icon(Icons.Rounded.ArrowDownward, null, tint = content,
                    modifier = Modifier.size(24.dp).graphicsLayer {
                        rotationZ = rotation; scaleX = scale; scaleY = scale
                    })
            }
            Column {
                Text("Sort order", style = MaterialTheme.typography.labelLarge, color = content.copy(alpha = 0.82f))
                Text(if (ascending) "Ascending" else "Descending",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = content)
            }
        }
    }
}
```

---

## 3. Sliders

### ThickTrackSlider

**Source:** `presentation/components/TimerOptionsBottomSheet.kt`
**Use for:** picking from a short list of discrete values (5, 10, 15, 30, 60 minutes; 1 to 10 repeats).

**Anatomy:**
```
  Duration: 15 min                           <- labelMedium onSurfaceVariant, start 16
 .--------------------------------------------.
 | [=========O                       ]        |  surfaceContainerHigh, 18 dp corners
 '--------------------------------------------'  track min height 32 dp
```

**Specs:**

| Property | Value |
|---|---|
| Label | `labelMedium`, onSurfaceVariant, `padding(start = 16.dp, bottom = 8.dp)` |
| Container | `Box(fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(surfaceContainerHigh))` |
| Slider | `Slider(state, Modifier.padding(horizontal = 14.dp, vertical = 12.dp), track = { SliderDefaults.Track(it, Modifier.heightIn(min = 32.dp)) })` |
| Value mapping | index slider: `valueRange = 0f..(values.size - 1)`, `steps = values.size - 2`; source values `[0, 5, 10, 15, 20, 30, 45, 60]` |
| Counter variant | `valueRange = 1f..10f`, `steps = 8` |
| Haptic | `CLOCK_TICK` whenever the rounded index changes |
| Commit | in `onValueChangeFinished` (drag updates only a local draft) |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThickTrackSlider(
    values: List<Int>, selected: Int, label: (Int) -> String, onCommit: (Int) -> Unit,
) {
    val view = LocalView.current
    val hapticsOn = LocalHapticsEnabled.current
    var draft by remember(selected) { mutableIntStateOf(values.indexOf(selected).coerceAtLeast(0)) }
    val state = rememberSyncedSliderState(draft.toFloat(), values.size - 2, 0f..(values.size - 1).toFloat())
    state.onValueChange = { v ->
        val i = v.roundToInt()
        if (i != draft) performHaptic(view, hapticsOn, HapticFeedbackConstantsCompat.CLOCK_TICK)
        draft = i
    }
    state.onValueChangeFinished = { onCommit(values[draft]) }

    Text(label(values[draft]), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Slider(
            state = state,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            track = { SliderDefaults.Track(sliderState = it, modifier = Modifier.heightIn(min = 32.dp)) },
        )
    }
}
```

**Porting notes:** Other thick tracks: equalizer effect rows use `SliderDefaults.Track(..., Modifier.height(36.dp))` with a header row (24 dp icon tinted primary when enabled, 12 dp, `titleMedium`) and a Switch, 8 dp above the slider.

---

### StepperSlider

**Source:** `presentation/components/PlaybackSpeedControls.kt`
**Use for:** a continuous value with fine steps, +/- nudge buttons, presets and an exact-entry dialog (reminder offset, daily goal).

**Anatomy:**
```
 Playback speed                          [edit 1.25x]   <- TextButton opens exact-value dialog
 (-)  [==========O=================]  (+)
 Presets
 (0.75x) (1x) [1.25x] (1.5x) (1.75x) (2x)               <- FlowRow of FilterChips
 Description text in bodyMedium onSurfaceVariant
```

**Specs:**

| Property | Value |
|---|---|
| Column | `spacedBy(8.dp)` |
| Title row | title Text (`hyphens = Hyphens.Auto`, `semantics { heading() }`, weight 1) + `TextButton`: `Icons.Rounded.Edit` 16 dp, 6 dp, value in `titleMedium` Bold |
| Slider row | `Row(spacedBy(8.dp), CenterVertically)`: `FilledTonalIconButton(Remove)`, `Slider(weight(1f))`, `FilledTonalIconButton(Add)` |
| Track | `SliderDefaults.Track(state, drawTick = { _, _ -> })` (ticks hidden even though steps exist) |
| Range | 0.25..3.0, `steps = 54` (one per 0.05) |
| +/- | step 0.05, clamped to range, commit immediately |
| Presets | `Text("Presets", labelLarge)`, `FlowRow(spacedBy(8.dp))` of `FilterChip` |
| Commit | drag updates a local value; commit in `onValueChangeFinished`. A "pending echo" guard ignores the old upstream value that arrives while the commit is in flight. |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StepperSlider(
    title: String, value: Float, onCommit: (Float) -> Unit, onEditExact: () -> Unit,
    range: ClosedFloatingPointRange<Float> = 0.25f..3f, step: Float = 0.05f,
    presets: List<Float> = listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f),
    format: (Float) -> String = { "%.2fx".format(it) },
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    val steps = ((range.endInclusive - range.start) / step).roundToInt() - 1
    val state = rememberSyncedSliderState(local, steps, range)
    state.onValueChange = { local = it }
    state.onValueChangeFinished = { onCommit(local) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(hyphens = Hyphens.Auto))
            TextButton(onClick = onEditExact) {
                Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(format(local), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { onCommit((local - step).coerceIn(range)) }) {
                Icon(Icons.Rounded.Remove, "Decrease")
            }
            Slider(state = state, modifier = Modifier.weight(1f),
                track = { SliderDefaults.Track(sliderState = it, drawTick = { _, _ -> }) })
            FilledTonalIconButton(onClick = { onCommit((local + step).coerceIn(range)) }) {
                Icon(Icons.Rounded.Add, "Increase")
            }
        }
        Text("Presets", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { p ->
                FilterChip(selected = abs(local - p) < 0.001f, onClick = { onCommit(p) },
                    label = { Text(format(p)) })
            }
        }
    }
}
```

---

### ExactValueInputDialog

**Source:** `presentation/components/PlaybackSpeedControls.kt` (`PlaybackSpeedInputDialog`)
**Use for:** typing an exact number for a slider.

**Specs:**

| Property | Value |
|---|---|
| Component | `AlertDialog` (default shape and colours) |
| Field | `OutlinedTextField(TextFieldValue(text, selection = TextRange(0, text.length)))` so the whole value is pre-selected |
| Suffix | `suffix = { Text("x") }` (source uses the multiplication sign) |
| Supporting text | helper text normally ("Between 0.25 and 3.0"); switches to the error message and `isError = true` when invalid |
| Keyboard | `KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)`; `KeyboardActions(onDone = { if valid confirm() })` |
| Focus | `FocusRequester`; `LaunchedEffect(Unit) { withFrameNanos {}; focusRequester.requestFocus() }` |
| Confirm | `TextButton("OK", enabled = parsed != null)` |
| Dismiss | `TextButton("Cancel")` |

```kotlin
@Composable
fun ExactValueInputDialog(
    initial: Float, range: ClosedFloatingPointRange<Float>, onConfirm: (Float) -> Unit, onDismiss: () -> Unit,
) {
    val initialText = initial.toString()
    var field by remember { mutableStateOf(TextFieldValue(initialText, TextRange(0, initialText.length))) }
    val parsed = field.text.replace(',', '.').toFloatOrNull()?.takeIf { it in range }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exact value") },
        text = {
            OutlinedTextField(
                value = field, onValueChange = { field = it },
                modifier = Modifier.focusRequester(focus), singleLine = true,
                suffix = { Text("x") },
                isError = field.text.isNotEmpty() && parsed == null,
                supportingText = {
                    Text(if (field.text.isNotEmpty() && parsed == null)
                        "Enter a value from ${range.start} to ${range.endInclusive}"
                    else "From ${range.start} to ${range.endInclusive}")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { parsed?.let(onConfirm) }),
            )
        },
        confirmButton = { TextButton(onClick = { parsed?.let(onConfirm) }, enabled = parsed != null) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
```

---

### VerticalLevelSlider

**Source:** `presentation/screens/EqualizerScreen.kt:876` (`VerticalBandSlider`) and `:956` (`CustomVerticalSlider`)
**Use for:** a row of vertical faders (per-day targets, mixer channels, weekly budget bars).

**Anatomy:**
```
   ( +3 )        <- 38 dp circle, primaryContainer, labelSmall 11 sp
     |
   .---.         <- track: full width 40 dp, pill, surfaceContainerHighest
   |   |
   | * |         <- thumb: 8-point rounded star 24 dp, onPrimary, rotates with value
   |###|         <- active fill from bottom, primary, round bottom caps
   '---'
   1 kHz         <- labelSmall onSurfaceVariant
  column width 56 dp, 8 dp gaps
```

**Specs:**

| Property | Value |
|---|---|
| Column | `width(56.dp).fillMaxHeight()`, centred |
| Value badge | `Box(size(38.dp).clip(CircleShape).background(primaryContainer))`, text `"+N"` / `"-N"`, `labelSmall`, `fontSize = 11.sp`, onPrimaryContainer. Disabled: surfaceContainerHighest / onSurfaceVariant |
| Gaps | 8 dp above and below the slider |
| Slider | `weight(1f).width(40.dp)`, range -15..15 in source |
| Track | `drawRoundRect` full width, corner = width/2, colour surfaceContainerHighest; Canvas clipped `RoundedCornerShape(50)` |
| Active fill | from the thumb centre down to the bottom: a circle of radius width/2 at the thumb plus a rect with rounded bottom corners. Colour primary (disabled: `primary.copy(alpha = 0.3f).compositeOver(inactive)`; the colour must be opaque so the overlap does not darken) |
| Thumb | `RoundedStarShape(sides = 8, curve = 0.1)` 24 dp, colour onPrimary (disabled onSurfaceVariant), rotated `normalizedValue * 360` deg |
| Vertical padding | 4 dp inside the track |
| Gesture | `awaitEachGesture`: on down, `view.parent.requestDisallowInterceptTouchEvent(true)`, jump to the touch, then follow drag; release re-allows intercept |
| Haptic | `HapticFeedbackType.TextHandleMove` on down and each time the rounded integer value changes |

**Compose recipe:**
```kotlin
@Composable
fun VerticalLevelSlider(
    value: Float, onValueChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>,
    enabled: Boolean, modifier: Modifier = Modifier,
    active: Color = MaterialTheme.colorScheme.primary,
    inactive: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    thumbColor: Color = MaterialTheme.colorScheme.onPrimary,
    thumbSize: Dp = 24.dp,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val thumbPx = with(density) { thumbSize.toPx() }
    val padPx = with(density) { 4.dp.toPx() }
    val norm = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    var lastInt by remember { mutableIntStateOf(value.roundToInt()) }
    val shape = remember { RoundedStarShape(sides = 8, curve = 0.1) }   // or CircleShape
    val thumbPath = remember(thumbPx) {
        (shape.createOutline(Size(thumbPx, thumbPx), LayoutDirection.Ltr, density) as Outline.Generic).path
    }
    val fill = if (enabled) active else active.copy(alpha = 0.3f).compositeOver(inactive)
    val thumb = if (enabled) thumbColor else MaterialTheme.colorScheme.onSurfaceVariant

    BoxWithConstraints(modifier) {
        val h = with(density) { maxHeight.toPx() }
        val track = (h - thumbPx - padPx * 2).coerceAtLeast(1f)
        val thumbY = h - padPx - thumbPx / 2 - norm * track
        Canvas(
            Modifier.fillMaxSize().clip(RoundedCornerShape(50)).pointerInput(enabled, track) {
                if (!enabled) return@pointerInput
                fun dispatch(y: Float, force: Boolean = false) {
                    val rel = (y - (padPx + thumbPx / 2)).coerceIn(0f, track)
                    val v = range.start + (1f - rel / track) * (range.endInclusive - range.start)
                    onValueChange(v)
                    if (force || v.roundToInt() != lastInt) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); lastInt = v.roundToInt()
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    down.consume(); dispatch(down.position.y, force = true)
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        if (ch.positionChanged()) { ch.consume(); dispatch(ch.position.y) }
                    }
                    view.parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
        ) {
            val w = size.width; val cx = w / 2
            drawRoundRect(inactive, size = size, cornerRadius = CornerRadius(w / 2))
            drawCircle(fill, radius = w / 2, center = Offset(cx, thumbY))
            drawPath(Path().apply {
                addRoundRect(RoundRect(Rect(0f, thumbY, w, size.height),
                    bottomLeft = CornerRadius(w / 2), bottomRight = CornerRadius(w / 2)))
            }, fill)
            translate(cx - thumbPx / 2, thumbY - thumbPx / 2) {
                rotate(norm * 360f, pivot = Offset(thumbPx / 2, thumbPx / 2)) { drawPath(thumbPath, thumb) }
            }
        }
    }
}
```

**Porting notes:** `RoundedStarShape(sides, curve)` is a polar-curve shape: radius `r = min(w, h) * 0.4 * map(curve)`, point at angle t is `r * (cos t, sin t) * (1 + curve * cos(sides * t))`, sampled 360 times. Any M3 `MaterialShapes` cookie (see foundations) is an acceptable substitute.

---

## 4. Dropdown menus

### ExpressiveDropdownMenu

**Source:** `presentation/components/ExpressiveDropdownMenu.kt`
**Use for:** every overflow menu (three-dot menu on a row or header).

**Anatomy:**
```
 .------------------------.   one rounded group (MenuDefaults.groupShape(0, 1))
 | [i] Edit               |   first item: large top corners
 | [i] Duplicate          |   middle items: small corners
 | [i] Delete             |   last item: large bottom corners
 '------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Popup | `DropdownMenuPopup(expanded, onDismissRequest)` |
| Group | `DropdownMenuGroup(shapes = MenuDefaults.groupShape(index = 0, count = 1), containerColor = MenuDefaults.groupStandardContainerColor)`; vibrant variant `MenuDefaults.groupVibrantContainerColor` (tertiary-based) for menus over prominent coloured UI |
| Item | `DropdownMenuItem(text, onClick, shape = MenuDefaults.itemShape(index, count).shape, leadingIcon = { Icon(icon) }, colors = MenuDefaults.itemColors())`; vibrant: `MenuDefaults.itemVibrantColors()` |
| Click order | dismiss first, then run the action |

**Compose recipe:**
```kotlin
data class MenuAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveDropdownMenu(
    expanded: Boolean, onDismiss: () -> Unit, actions: List<MenuAction>, vibrant: Boolean = false,
) {
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = 1),
            containerColor = if (vibrant) MenuDefaults.groupVibrantContainerColor
                             else MenuDefaults.groupStandardContainerColor,
        ) {
            actions.forEachIndexed { i, a ->
                DropdownMenuItem(
                    text = { Text(a.label) },
                    onClick = { onDismiss(); a.onClick() },
                    shape = MenuDefaults.itemShape(i, actions.size).shape,
                    leadingIcon = { Icon(a.icon, null) },
                    colors = if (vibrant) MenuDefaults.itemVibrantColors() else MenuDefaults.itemColors(),
                )
            }
        }
    }
}

// Anchor: put the menu in the same Box as its trigger button
Box {
    IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "More") }
    ExpressiveDropdownMenu(open, { open = false }, actions)
}
```

**Porting notes:** For choice menus (single selection) use `SelectableDropdownMenuItem(selected, ..., selectedLeadingIcon = { Icon(Icons.Rounded.Check, null) })`. For several groups, add more `DropdownMenuGroup`s with `groupShape(index, count)`; M3 puts a gap between them.

---

## 5. Bottom sheets

All sheets are `ModalBottomSheet` from material3. Sheet state comes from `rememberModalSheetState(skipPartiallyExpanded = true)` (see Shared helpers) unless stated. A sheet is shown with `if (show) { ModalBottomSheet(onDismissRequest = { show = false }, ...) }`. To close it from a button, animate first: `scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }`.

### Sheet configuration catalogue

**Use for:** choosing the base configuration for a new sheet.

| Sheet type | skipPartiallyExpanded | dragHandle | containerColor | contentColor | shape | tonalElevation | insets / other |
|---|---|---|---|---|---|---|---|
| Options sheet (sort, filter) | true | `BottomSheetDefaults.DragHandle()` | surfaceContainerHigh | default | default (28 dp top) | 8 dp | default |
| Choice sheet (genre-style) | true | default | surfaceContainer | onSurface | `RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)` | default | content bottom padding 48 |
| Value sheet (playback speed) | true | `DragHandle(color = onSurfaceVariant.copy(alpha = 0.4f))` | surfaceContainerHigh | default | default | 8 dp | default |
| Provider/list sheet | true | `DragHandle()` | surfaceContainerLow | default | top 28 dp | default | default |
| Action sheet (selection) | default | default | default (surfaceContainerLow) | default | default | default | host `animateContentSize(tween(200))` |
| Info sheet (details + pager) | true | default | default | default | default | default | `LocalOverscrollFactory provides null` |
| Timer sheet | true | default | default | default | default | default | default |
| Full-height picker | true | default | surface | default | default | default | `Modifier.fillMaxSize()`, inner `Scaffold` |
| Editor sheet (reorder) | true | default | surface | default | default | default | inner `Scaffold` with FAB |
| Locked editor (playlist form) | true | `null` | default | default | default | default | `sheetGesturesEnabled = false`, `contentWindowInsets = { BottomSheetDefaults.modalWindowInsets }` |
| Option selection (settings) | default | default | surface | default | default | default | list `heightIn(max = 400.dp)` |
| Changelog / feed | default | default | default | default | default | default | FAB + bottom fade |

Common header styles:

| Header | Style |
|---|---|
| Big sheet title (options) | `headlineMedium`, `RoundedSans`, Bold, `padding(start = 2.dp, bottom = 16.dp)` |
| Section title inside sheet | `headlineSmall`, `RoundedSans`, Bold, `padding(start = 2.dp, top = 8.dp, bottom = 8.dp)` |
| Editor/picker title | `displaySmall`, `RoundedSans`, in a Row `padding(horizontal = 26.dp, vertical = 8.dp)` |
| Choice sheet title | `headlineMedium`, Bold, `padding(bottom = 24.dp)` |
| Small label above a group | `titleSmall`, onSurfaceVariant, Bold, `padding(bottom = 12.dp)` |
| Centred title + subtitle | `headlineSmall` RoundedSans Bold, 6 dp, `bodyMedium` centred onSurfaceVariant, 18 dp |
| Title pill (timer) | text `headlineMedium` RoundedSans primary, in `Box(background(surfaceContainerLowest, CircleShape))` with text padding h16 v8 |

---

### OptionsSheet

**Source:** `presentation/components/LibrarySortBottomSheet.kt:83`
**Use for:** sort / filter / view options for a list.

**Anatomy:**
```
            ----                         drag handle
 Sort by                                 headlineMedium RoundedSans Bold
 [ Tasks ][ Projects ]                   ToggleSegmentButton row (h48, gap 8), optional
 Order                                   headlineSmall section title
 | Title A-Z                    (o) |    SegmentedRadioList
 | Due date                     ( ) |
 12 dp
 [ (v) Sort order / Descending      ]    DirectionToggleCard
 12 dp
 ( Show completed            [  o] )     ToggleCard
 16 dp
```

**Specs:**

| Property | Value |
|---|---|
| Sheet | see catalogue row "Options sheet" |
| Content column | `fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).selectableGroup()`, `verticalArrangement = spacedBy(2.dp)` |
| Section spacing | 12 dp spacers between sections, 16 dp at the end |
| Target switch | changing the top segment swaps the option list with `AnimatedContent(transitionSpec = { fadeIn(tween(220, delayMillis = 90)) togetherWith fadeOut(tween(90)) })` |
| Segment buttons | active primary / onPrimary, inactive surfaceVariant / onSurfaceVariant, `activeCornerRadius = 32.dp` |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsSheet(
    title: String,
    options: List<String>, selected: Int, onSelect: (Int) -> Unit,
    ascending: Boolean, onToggleDirection: () -> Unit,
    showDone: Boolean, onShowDone: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalSheetState(skipPartiallyExpanded = true),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 8.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontFamily = RoundedSans,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 2.dp, bottom = 16.dp))
            SegmentedRadioList(options, selected, onSelect)
            Spacer(Modifier.height(12.dp))
            DirectionToggleCard(ascending, enabled = true, onToggle = onToggleDirection)
            Spacer(Modifier.height(12.dp))
            ToggleCard("Show completed", showDone, onShowDone)
            Spacer(Modifier.height(16.dp))
        }
    }
}
```

---

### ActionSheet

**Source:** `presentation/components/MultiSelectionBottomSheet.kt`, header of `SongInfoBottomSheet.kt`
**Use for:** actions on one or more selected items, with a visual header of what is selected.

**Anatomy:**
```
 (A)(B)(C)   3 tasks                    [ edit ]   header: stacked 66 dp circles,
  overlap    Selected                   [  74  ]   AutoSize title, tall tonal button
 ----------------------------------------------
 ActionButtonGrid ...
```

**Specs:**

| Property | Value |
|---|---|
| Host | `Box(Modifier.animateContentSize(tween(200)))`, Column `padding(horizontal = 16.dp)` |
| Stacked avatars | up to N circles of 66 dp, each `offset(x = index * 33.dp)` (50 % overlap), `border(3.dp, surfaceContainerLow, CircleShape)`, `zIndex(count - index)` so the first is on top |
| Title | auto-sizing text: `headlineSmall` Bold RoundedSans, from 24 sp down to 16 sp, `maxLines = 2` |
| Subtitle | `bodyLarge`, onSurfaceVariant ("Selected") |
| Header button | `FilledTonalIconButton(Modifier.height(74.dp))`, colours surfaceBright / onSurface, `Icons.Rounded.Edit` with `padding(horizontal = 8.dp)` |
| Single-item header variant | `Row(height(80.dp), spacedBy(14.dp))`: 80 dp image clipped smooth 26 dp, title (auto-size, `FontWeight.Light`), tall edit button `fillMaxHeight()` with `padding(vertical = 6.dp)` |
| Body | ActionButtonGrid |

**Compose recipe (header):**
```kotlin
@Composable
fun SelectionHeader(images: List<Painter>, title: String, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val shown = images.take(3)
        Box(Modifier.width(66.dp + 33.dp * (shown.size - 1).coerceAtLeast(0)).height(66.dp)) {
            shown.forEachIndexed { i, img ->
                Image(img, null, contentScale = ContentScale.Crop,
                    modifier = Modifier.offset(x = 33.dp * i).size(66.dp).zIndex((shown.size - i).toFloat())
                        .border(3.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
                        .clip(CircleShape))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontFamily = RoundedSans,
                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 24.sp))
            Text("Selected", style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalIconButton(
            onClick = onEdit, modifier = Modifier.height(74.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                MaterialTheme.colorScheme.surfaceBright, MaterialTheme.colorScheme.onSurface),
        ) { Icon(Icons.Rounded.Edit, "Edit", Modifier.padding(horizontal = 8.dp)) }
    }
}
```

**Porting notes:** The source uses its own `AutoSizingTextToFill`; Compose `Text(autoSize = TextAutoSize.StepBased(...))` (foundation 1.8+) does the same.

---

### FullHeightPickerSheet

**Source:** `presentation/components/SongPickerBottomSheet.kt`, `ReorderTabsSheet.kt`
**Use for:** pick many items from a long searchable list (assign tasks to a project, pick tags).

**Anatomy:**
```
 Add tasks                                    displaySmall RoundedSans, padding h26 v8
 ( [q] Search                         (x) )   PillSearchField, padding h16 v8
 ( [<3] Starred )                             SmoothFilterChip row
 ( [ ] (img) Title / subtitle             )   pill rows, surfaceContainerLowest
 ( [v] (img) Title / subtitle             )
 ...
 [ (( All )) (  Recent ) ]   [ v ]            bottom bar: PillTabBar + 56 dp confirm
```

**Specs:**

| Property | Value |
|---|---|
| Sheet | `skipPartiallyExpanded`, `containerColor = surface`, `Modifier.fillMaxSize()` |
| Inner | `Scaffold(containerColor = Color.Transparent, topBar = title row, bottomBar = bar)` |
| Bottom bar | `Row(Modifier.navigationBarsPadding().padding(16.dp), spacedBy(12.dp), CenterVertically)` holding `PillTabBar(Modifier.weight(1f))` and a confirm `FilledIconButton` (56 dp, `RoundedCornerShape(16.dp)`, tertiaryContainer, `Icons.Rounded.Check` 28 dp). Alternative confirm: `LargeExtendedFloatingActionButton` (20 dp shape, tertiaryContainer) |
| Row item | `Row(fillMaxWidth().clip(CircleShape).background(surfaceContainerLowest).clickable{}.padding(horizontal = 10.dp, vertical = 8.dp))`: `Checkbox`, 36 dp image (circle or 8 dp), 16 dp gap, Column(title `bodyLarge`, subtitle `bodySmall` onSurfaceVariant) |
| Row gap | `spacedBy(8.dp)` (reorder list) / 4 to 8 dp |
| Empty state | see Feedback section, "EmptyState" |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullHeightPickerSheet(
    title: String, items: List<Pair<String, String>>, checked: Set<Int>, onToggle: (Int) -> Unit,
    onConfirm: () -> Unit, onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize(),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Text(title, style = MaterialTheme.typography.displaySmall, fontFamily = RoundedSans,
                    modifier = Modifier.padding(horizontal = 26.dp, vertical = 8.dp))
            },
            bottomBar = {
                Row(Modifier.navigationBarsPadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    PillTabBar(listOf("All" to Icons.Rounded.List, "Recent" to Icons.Rounded.History),
                        tab, { tab = it }, Modifier.weight(1f))
                    FilledIconButton(
                        onClick = onConfirm, modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer),
                    ) { Icon(Icons.Rounded.Check, "Confirm", Modifier.size(28.dp)) }
                }
            },
        ) { pad ->
            Column(Modifier.padding(pad)) {
                PillSearchField(query, { query = it }, "Search",
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(items.filter { it.first.contains(query, true) }) { i, (t, s) ->
                        Row(
                            Modifier.fillMaxWidth().clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                .clickable { onToggle(i) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = i in checked, onCheckedChange = { onToggle(i) })
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(t, style = MaterialTheme.typography.bodyLarge)
                                Text(s, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
```

---

### InfoFeedSheet

**Source:** `presentation/components/ChangelogBottomSheet.kt`, `BetaInfoBottomSheet.kt`
**Use for:** release notes, tips, help pages, "what's new".

**Anatomy:**
```
              What's new                     displaySmall (expressive) RoundedSans
          ~~~~~~~~~~~~~~~~~~~~~~             animated sine wave line, primary 0.75
 ( v1.4.0 )  Mar 3                           version pill + date
 .--------------------------------------.    category card: 22 dp, surfaceContainerHigh
 | New                                   |   titleMedium primary
 | o  Item text                          |   8 dp dot bullets
 | ------------------------------------  |   divider outlineVariant 0.35
 | o  Item text                          |
 '--------------------------------------'
                          [ Got it  ]       FAB bottom-end, over a 30 dp fade
```

**Specs:**

| Property | Value |
|---|---|
| Column | `padding(horizontal = 24.dp)`, centred |
| Title | `ExpTitleTypography.displaySmall` with `fontFamily = RoundedSans` |
| Wave | 16 dp below title; `SineWaveLine(Modifier.fillMaxWidth().height(32.dp).padding(horizontal = 8.dp).padding(bottom = 4.dp), animate = true, color = primary, alpha = 0.75f, strokeWidth = 4.dp, amplitude = 4.dp, waves = 7.6f)` (beta sheet: 26 dp, tertiary). If you do not have this component, a `HorizontalDivider` in primary works. |
| List | `LazyColumn(Modifier.padding(top = 16.dp), verticalArrangement = spacedBy(24.dp))`, last item a 120 dp spacer (104 dp in beta sheet) |
| Version pill | `Box(background(primaryContainer, CircleShape)).padding(vertical = 6.dp, horizontal = 12.dp)`, `labelLarge` Bold onPrimaryContainer |
| Date | `labelLarge` onSurfaceVariant |
| Category card | `Surface(shape = RoundedCornerShape(22.dp), color = surfaceContainerHigh, tonalElevation = 6.dp)`, Column `padding(horizontal = 20.dp, vertical = 18.dp)`, `spacedBy(12.dp)` |
| Card title | `titleMedium`, primary |
| Bullet | `Row(spacedBy(12.dp))`: `Box(Modifier.padding(top = 6.dp).size(8.dp).background(primary, CircleShape))` + `bodyLarge` text. Beta-sheet bullets: 5 dp dots, `padding(top = 8.dp)`, `spacedBy(10.dp)`, `bodyMedium` |
| Divider | `HorizontalDivider(Modifier.padding(vertical = 10.dp), color = outlineVariant.copy(alpha = 0.35f))` |
| Links | `@handle` substrings become `LinkAnnotation.Url` in an `AnnotatedString` |
| FAB | `MediumExtendedFloatingActionButton`, smooth 16 dp, tertiaryContainer, `align(BottomEnd).padding(24.dp)` |
| Bottom fade | `Box(align(BottomCenter).fillMaxWidth().height(30.dp).background(Brush.verticalGradient(listOf(Color.Transparent, surfaceContainerLow))))` |

**Compose recipe:**
```kotlin
@Composable
fun InfoFeedSheetContent(title: String, sections: List<Pair<String, List<String>>>, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
        LazyColumn(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                Text(title, style = MaterialTheme.typography.displaySmall, fontFamily = RoundedSans)
            }
            items(sections) { (heading, bullets) ->
                Surface(shape = RoundedCornerShape(22.dp), color = cs.surfaceContainerHigh, tonalElevation = 6.dp) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(heading, style = MaterialTheme.typography.titleMedium, color = cs.primary)
                        bullets.forEachIndexed { i, b ->
                            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp),
                                color = cs.outlineVariant.copy(alpha = 0.35f))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.padding(top = 6.dp).size(8.dp).background(cs.primary, CircleShape))
                                Text(b, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(120.dp)) }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(30.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, cs.surfaceContainerLow))))
        SheetFab("Got it", Icons.Rounded.Check, onClose)
    }
}
```

**Porting notes:** The fade colour must equal the sheet container colour (default sheet = surfaceContainerLow).

---

### TimerSheet

**Source:** `presentation/components/TimerOptionsBottomSheet.kt`
**Use for:** a compact value-picking sheet (focus timer, reminder delay, snooze).

**Anatomy:**
```
              ( Sleep timer )                title pill, surfaceContainerLowest
  24 dp
  Duration: 15 min                           ThickTrackSlider
  [ =====O=========== ]
  ( Stop at end of item       [  o] )        ToggleCard (surfaceContainerHigh base)
  (  Custom time  ][  Cancel timer  )        SplitPillButtonPair, 68 dp
```

**Specs:**

| Property | Value |
|---|---|
| Sheet | default container, `skipPartiallyExpanded = true` |
| Column | `fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)`, centred |
| Title pill | `Box(background(surfaceContainerLowest, CircleShape))`, Text `headlineMedium` RoundedSans primary `padding(horizontal = 16.dp, vertical = 8.dp)`; 24 dp below |
| Toggle card | ToggleCard with base surfaceContainerHigh and switch set C; haptic GESTURE_START |
| Bottom pair | SplitPillButtonPair; "Custom" opens TimePickerDialog |

```kotlin
@Composable
fun TitlePill(text: String) {
    Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)) {
        Text(text, style = MaterialTheme.typography.headlineMedium, fontFamily = RoundedSans,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}
```

---

### ProviderListSheet

**Source:** `presentation/components/StreamingProviderSheet.kt`
**Use for:** choosing an account / integration / destination from a short list with status.

**Anatomy:**
```
            ----
        Connect a service                     headlineSmall RoundedSans Bold
   Pick where your tasks sync.                bodyMedium centred
 .--------------------------------------.     segmented container: padding 4, clip 20, gap 4
 | [G]  Google Tasks           ( > )    |     row: 8 dp shape, ListItem transparent
 |      Connected                        |     connected: surfaceContainerHighest,
 |--------------------------------------|     subtitle primary, chevron on primaryContainer
 | [T]  Todoist                ( > )    |
 '--------------------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Sheet | shape top 28 dp, `containerColor = surfaceContainerLow`, `DragHandle()` |
| Column | `padding(start = 24.dp, end = 24.dp, bottom = 28.dp)`, centred |
| Group | `Column(Modifier.padding(4.dp).clip(RoundedCornerShape(20.dp)), spacedBy(4.dp))` |
| Row surface | `Surface(onClick, enabled, shape = RoundedCornerShape(8.dp), color)`: connected surfaceContainerHighest, normal surfaceContainerHigh, disabled surfaceContainerLowest with `alpha(0.62f)` |
| Row content | `ListItem(colors = ListItemDefaults.colors(containerColor = Color.Transparent))` |
| Headline | `bodyLarge`, RoundedSans, Medium |
| Supporting | `bodySmall`; primary when connected, onSurfaceVariant otherwise |
| Leading | 42 dp tile, `RoundedCornerShape(14.dp)`, background = brand/tint at 0.14, icon 22 dp in the tint |
| Trailing | `Surface(shape = CircleShape, color = primaryContainer if connected else surfaceBright)` with `Icons.AutoMirrored.Rounded.KeyboardArrowRight` 26 dp, `padding(6.dp)` |

**Compose recipe (row):**
```kotlin
@Composable
fun ProviderRow(
    title: String, subtitle: String, icon: ImageVector, tint: Color,
    connected: Boolean, enabled: Boolean = true, onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(8.dp),
        color = when { !enabled -> cs.surfaceContainerLowest; connected -> cs.surfaceContainerHighest
                       else -> cs.surfaceContainerHigh },
        modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.62f),
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge,
                fontFamily = RoundedSans, fontWeight = FontWeight.Medium) },
            supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = if (connected) cs.primary else cs.onSurfaceVariant) },
            leadingContent = {
                Box(Modifier.size(42.dp).background(tint.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                    Alignment.Center) { Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp)) }
            },
            trailingContent = {
                Surface(shape = CircleShape, color = if (connected) cs.primaryContainer else cs.surfaceBright) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                        Modifier.padding(6.dp).size(26.dp))
                }
            },
        )
    }
}
```

---

### PagedSheetWithBottomTabs

**Source:** `presentation/components/SongInfoBottomSheet.kt`
**Use for:** an item detail sheet with two views (Actions / Details) switched by a floating pill tab bar.

**Specs:**

| Property | Value |
|---|---|
| Sheet | default, `skipPartiallyExpanded = true`; wrap content in `CompositionLocalProvider(LocalOverscrollFactory provides null)` to stop stretch overscroll fighting the sheet drag |
| Header | single-item ActionSheet header (80 dp row) |
| Pager | 16 dp spacer, then `HorizontalPager(rememberPagerState { 2 })` inside `Box(heightIn(min = 280.dp, max = screenHeight - systemInsets - 180.dp))` |
| Size animation | `animateContentSize(tween(280))`, but snapped (no animation) for the first two frames so the sheet opens at full size |
| Page 0 | ActionButtonGrid |
| Page 1 | segmented detail list: `Column(clip(RoundedCornerShape(20.dp)), spacedBy(4.dp))`; each item `Surface(shape = RoundedCornerShape(8.dp), color = surfaceContainerHigh) { ListItem(transparent, leadingContent = icon, headline = label, supporting = value) }`, then an 80 dp spacer for the tab bar |
| Tab bar | PillTabBar floating: `align(BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)` |
| Sync | tab click `scope.launch { pagerState.animateScrollToPage(i) }`; selected index = `pagerState.currentPage` |

```kotlin
@Composable
fun DetailRow(icon: ImageVector, label: String, value: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { Icon(icon, null) },
            headlineContent = { Text(label) },
            supportingContent = { Text(value) },
        )
    }
}
```

---

## 6. Dialogs

### ConfirmDialog

**Source:** `presentation/components/DeletePlaylistsConfirmationDialog.kt`, reset dialogs in `ReorderTabsSheet.kt`
**Use for:** "Delete 3 tasks?" style confirmations.

**Specs:**

| Property | Value |
|---|---|
| Component | plain `AlertDialog` (default 28 dp shape, surfaceContainerHigh) |
| Title | default `headlineSmall` |
| Text | default `bodyMedium` |
| Confirm | `TextButton`, label coloured `error` for destructive actions |
| Dismiss | `TextButton("Cancel")` |
| Labels | `maxLines = 1`, Ellipsis |

```kotlin
@Composable
fun ConfirmDialog(
    title: String, message: String, confirmText: String, destructive: Boolean,
    onConfirm: () -> Unit, onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirmText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (destructive) MaterialTheme.colorScheme.error else Color.Unspecified)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
    )
}
```

---

### TextInputDialog

**Source:** `presentation/components/PlaylistContainer.kt:716` (`CreatePlaylistDialogRedesigned`); simpler variant `SavePresetDialog.kt`
**Use for:** create / rename with one text field ("New list", "Rename project").

**Anatomy:**
```
 .------------------------------------.   Surface 32 dp, surfaceContainerHigh, tonal 6
 |  New list                          |   headlineSmall Bold RoundedSans
 |  .------------------------------.  |
 |  | Name                         |  |   OutlinedTextField, 16 dp shape
 |  '------------------------------'  |
 |  (  Cancel  )   [   Create   ]     |   equal-width TextButton + Button(16 dp)
 '------------------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Component | `BasicAlertDialog(onDismissRequest)` |
| Surface | `shape = RoundedCornerShape(32.dp)`, `color = surfaceContainerHigh`, `tonalElevation = 6.dp`, `Modifier.padding(16.dp)` |
| Column | `padding(24.dp)` |
| Title | `headlineSmall`, Bold, RoundedSans, `padding(bottom = 16.dp)` |
| Field | `OutlinedTextField(label, placeholder, singleLine = true, shape = RoundedCornerShape(16.dp), Modifier.fillMaxWidth().padding(bottom = 24.dp).focusRequester(fr))` |
| Field colors | `focusedBorderColor = primary`, `unfocusedBorderColor = outline` |
| Keyboard | `KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done)`; Done submits when valid |
| Autofocus | `LaunchedEffect(Unit) { withFrameNanos { }; fr.requestFocus() }` |
| Buttons | `Row(spacedBy(8.dp))`: `TextButton(weight(1f))` Cancel SemiBold; `Button(weight(1f), enabled = name.isNotBlank(), shape = RoundedCornerShape(16.dp), primary/onPrimary)` Bold |
| Validation variant | `SavePresetDialog`: standard `AlertDialog`, title in RoundedSans, body `bodyMedium` `padding(bottom = 16.dp)`, field `isError`, error text `labelSmall` error `padding(top = 4.dp)`, confirm is a filled `Button` |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextInputDialog(
    title: String, label: String, confirmText: String,
    onConfirm: (String) -> Unit, onDismiss: () -> Unit, initial: String = "",
) {
    var name by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; focus.requestFocus() }
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp, modifier = Modifier.padding(16.dp)) {
            Column(Modifier.padding(24.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    fontFamily = RoundedSans, modifier = Modifier.padding(bottom = 16.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text(label) }, placeholder = { Text(label) }, singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onConfirm(name.trim()) }),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).focusRequester(focus),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Button(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f)) {
                        Text(confirmText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
```

---

### IconHeaderChoiceDialog

**Source:** `presentation/components/SongInfoBottomSheet.kt` (`ToneTargetPickerDialog`, `ToneConfirmationDialog`)
**Use for:** a dialog that asks the user to pick one of several targets, each with an icon and description.

**Anatomy:**
```
 .------------------------------------------.  smooth 32, surfaceContainerHigh, tonal 6
 | ( [bell] )  Set as reminder sound         |  56 dp circle secondaryContainer + headlineSmall Bold
 | Choose where this sound will be used.     |  bodyMedium onSurfaceVariant
 | .--------------------------------------.  |  option group: clip 22, gap 3
 | | [42] Phone          supporting text   |  |  each ListItem clip 4, surfaceContainerHighest
 | | [42] Alarm          supporting text   |  |
 | '--------------------------------------'  |
 |                       Cancel  [ Confirm ] |  Row spacedBy(10, End)
 '------------------------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Component | `BasicAlertDialog` + `Surface(shape = smooth(32.dp), color = surfaceContainerHigh, tonalElevation = 6.dp)` |
| Column | `padding(24.dp)`, `spacedBy(18.dp)` |
| Header | `Row(spacedBy(16.dp), CenterVertically)`: icon disc 56 dp CircleShape secondaryContainer, icon 28 dp onSecondaryContainer; title `headlineSmall` Bold |
| Body | `bodyMedium`, onSurfaceVariant |
| Option group | `Column(clip(RoundedCornerShape(22.dp)), spacedBy(3.dp))` |
| Option | `ListItem(Modifier.clip(RoundedCornerShape(4.dp)).clickable{}, colors = containerColor surfaceContainerHighest)`; leading 42 dp tile with 22 dp icon; headline SemiBold; supporting text |
| Buttons | `Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End))`: `TextButton("Cancel")`, `FilledTonalButton(confirm)` |

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconHeaderChoiceDialog(
    icon: ImageVector, title: String, body: String,
    options: List<Triple<ImageVector, String, String>>, onPick: (Int) -> Unit, onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = smooth(32.dp), color = cs.surfaceContainerHigh, tonalElevation = 6.dp) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).background(cs.secondaryContainer, CircleShape), Alignment.Center) {
                        Icon(icon, null, tint = cs.onSecondaryContainer, modifier = Modifier.size(28.dp))
                    }
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Text(body, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                Column(Modifier.clip(RoundedCornerShape(22.dp)), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    options.forEachIndexed { i, (ic, t, s) ->
                        ListItem(
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { onPick(i) },
                            colors = ListItemDefaults.colors(containerColor = cs.surfaceContainerHighest),
                            leadingContent = {
                                Box(Modifier.size(42.dp).background(cs.secondaryContainer, CircleShape),
                                    Alignment.Center) { Icon(ic, null, Modifier.size(22.dp)) }
                            },
                            headlineContent = { Text(t, fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text(s) },
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            }
        }
    }
}
```

---

### OptionCardDialog

**Source:** `presentation/components/PlaylistCreationDialogs.kt` (`PlaylistCreationTypeDialog`, `CreationModeCard`)
**Use for:** "How do you want to create this?" with 2 or 3 large coloured choices.

**Anatomy:**
```
 .----------------------------------------.   TL/TR 24, BL/BR 40 (smooth), surfaceContainerHigh
 |            New project                  |   headlineSmall RoundedSans Bold primary
 |       Pick how to start                 |   bodyMedium primary 0.8
 | .------------------------------------.  |
 | | [tile] Blank                        |  |   Card smooth 22, primaryContainer
 | |        Start from nothing           |  |
 | '------------------------------------'  |
 | .------------------------------------.  |
 | | [tile] From template                |  |   Card smooth 22, tertiaryContainer
 | '------------------------------------'  |
 '----------------------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Dialog | `Dialog(properties = DialogProperties(usePlatformDefaultWidth = true))` |
| Surface | `AbsoluteSmoothCornerShape(cornerRadiusTL = 24.dp, cornerRadiusTR = 24.dp, cornerRadiusBL = 40.dp, cornerRadiusBR = 40.dp, all smoothness 60)`, surfaceContainerHigh, tonal 6 |
| Column | `padding(20.dp)`, `spacedBy(12.dp)` |
| Header | centred Column `spacedBy(6.dp)`, `padding(bottom = 6.dp)`; title `headlineSmall` RoundedSans Bold primary; subtitle `bodyMedium` primary at 0.8 |
| Card | `Card(onClick, shape = smooth(22.dp), colors = cardColors(containerColor = primaryContainer or tertiaryContainer))` |
| Card row | `padding(14.dp)`, CenterVertically |
| Icon tile | `Surface(color = contentColor.copy(alpha = 0.16f), shape = AbsoluteSmoothCornerShape(TL 12, TR 18, BL 18, BR 12))`, icon with `padding(10.dp)` |
| Text | 12 dp gap; title `titleMedium` Bold; subtitle `bodySmall` at 0.8 |

```kotlin
@Composable
fun OptionCard(title: String, subtitle: String, icon: ImageVector, container: Color, content: Color, onClick: () -> Unit) {
    Card(onClick = onClick, shape = smooth(22.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = content.copy(alpha = 0.16f),
                shape = AbsoluteSmoothCornerShape(cornerRadiusTL = 12.dp, smoothnessAsPercentTL = 60,
                    cornerRadiusTR = 18.dp, smoothnessAsPercentTR = 60,
                    cornerRadiusBL = 18.dp, smoothnessAsPercentBL = 60,
                    cornerRadiusBR = 12.dp, smoothnessAsPercentBR = 60),
            ) { Icon(icon, null, Modifier.padding(10.dp)) }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = content.copy(alpha = 0.8f))
            }
        }
    }
}
```

---

### FullScreenDialog

**Source:** `presentation/components/MetadataEditorDialog.kt`, `FileExplorerBottomSheet.kt` (`FileExplorerDialog`), `SettingsCategoryScreen.kt` (`BackupSectionSelectionDialog`)
**Use for:** editors and pickers that need the whole screen (edit task, choose folder) while staying a dialog (no navigation entry).

**Specs:**

| Property | Value |
|---|---|
| Dialog | `Dialog(onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false))` |
| Window setup (inside, via `(LocalView.current.parent as DialogWindowProvider).window`) | `setLayout(MATCH_PARENT, MATCH_PARENT)`; `setSoftInputMode(SOFT_INPUT_ADJUST_NOTHING)` (insets handled in Compose); `clearFlags(FLAG_DIM_BEHIND)`; `setDimAmount(0f)`; `setBackgroundDrawable(ColorDrawable(TRANSPARENT))`; `WindowCompat.setDecorFitsSystemWindows(window, false)`; `WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark` and same for navigation bars |
| Enter | `slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(tween(220))` |
| Exit | `slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(tween(200))` |
| Visibility | a `MutableTransitionState(false)`; set `targetState = true` on launch; on dismiss set false and call the real `onDismiss` when `isIdle && !currentState` |
| Back | `BackHandler` closes (FileExplorer: navigates up a folder unless at root) |
| Inner | `Scaffold` with a `TopAppBar` or `CenterAlignedTopAppBar` and bottom toolbar or FAB |
| Edit-form top bar | `TopAppBar(title = { Text(title, style = displaySmall, fontFamily = RoundedSans, modifier = Modifier.padding(start = 10.dp)) }, actions = { FilledTonalIconButton(Info, CircleShape, padding(end = 10.dp)) }, colors = topAppBarColors(containerColor = surface))`, `contentWindowInsets = WindowInsets.statusBars`; content uses `WindowInsets.safeDrawing.only(Horizontal + Bottom)` |
| Picker top bar | `CenterAlignedTopAppBar(title = titleMedium at 22 sp RoundedSans)`, navigation `FilledIconButton(Close, surfaceContainerLowest)`, action `FilledIconButton(Refresh, secondaryContainer)`; Scaffold `containerColor = surfaceContainerLow`, `contentWindowInsets = WindowInsets.systemBars` |
| Selection top bar | `CenterAlignedTopAppBar(title: titleMedium at 24 sp, TextGeometricTransform(scaleX = 1.2f), RoundedSans Bold; containerColor surfaceContainer)`; Scaffold `containerColor = surfaceContainerLowest` |

**Compose recipe:**
```kotlin
@Composable
fun FullScreenDialog(onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { visible.targetState = false }
    LaunchedEffect(visible.isIdle, visible.currentState) {
        if (visible.isIdle && !visible.currentState && !visible.targetState) onDismiss()
    }
    Dialog(onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val dark = isSystemInDarkTheme()
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
                w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                w.setDimAmount(0f)
                w.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                WindowCompat.setDecorFitsSystemWindows(w, false)
                WindowCompat.getInsetsController(w, view).apply {
                    isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark
                }
            }
        }
        BackHandler(onBack = close)
        AnimatedVisibility(
            visibleState = visible,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(tween(220)),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(tween(200)),
        ) { content(close) }
    }
}
```

**Porting notes:** The form inside the edit dialog uses LabeledFormField rows in a `LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp, start = 16.dp, end = 16.dp), spacedBy(12.dp))` and a bottom `HorizontalFloatingToolbar` (see "Editor bottom toolbar" below).

**Editor bottom toolbar:**

| Property | Value |
|---|---|
| Component | `HorizontalFloatingToolbar(expanded = true, colors = FloatingToolbarDefaults.standardFloatingToolbarColors(toolbarContainerColor = surfaceContainerLow), expandedShadowElevation = 0.dp, scrollBehavior = FloatingToolbarDefaults.exitAlwaysScrollBehavior(FloatingToolbarExitDirection.Bottom))` |
| Placement | `align(BottomCenter).padding(top = 8.dp, bottom = 24.dp)` |
| Content | `FilledTonalButton(Modifier.height(48.dp), secondaryContainer)` "Cancel", 8 dp, `Button(Modifier.height(48.dp))` "Save" |
| Scroll link | the list gets `Modifier.nestedScroll(scrollBehavior)` so the toolbar hides on scroll down |

---

### ProgressDialog

**Source:** `presentation/screens/SettingsCategoryScreen.kt` (`BackupTransferProgressDialog`)
**Use for:** a blocking long operation (import, export, sync) with percent.

**Anatomy:**
```
 .--------------------------------.   28 dp, surface, tonal 6
 |        Exporting backup         |   titleMedium SemiBold
 |           (  42%  )             |   LoadingIndicator scaled 1.84 in primary,
 |                                 |   percent labelLarge x1.4 Bold onPrimary on top
 |  ~~~~~~~~~~~~~~~-------------   |   LinearWavyProgressIndicator h8
 |   Writing playlists...          |   text + AnimatedContent detail
 '--------------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Dialog | `Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false))` |
| Surface | `RoundedCornerShape(28.dp)`, `color = surface`, `tonalElevation = 6.dp` |
| Column | `padding(20.dp)`, `spacedBy(12.dp)`, centred |
| Indicator box | `Box(Modifier.size(96.dp).padding(vertical = 20.dp), Alignment.Center)`; `LoadingIndicator(Modifier.scale(1.84f), color = primary)`; percent text `labelLarge` with `fontSize * 1.4`, Bold, onPrimary |
| Bar | `LinearWavyProgressIndicator(progress = { animated }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)), trackColor = surfaceContainerHighest)` |
| Progress anim | `animateFloatAsState(progress, tween(300))` |
| Detail | `AnimatedContent(detail)` with default fade |
| Min time | keep visible at least 1500 ms even if the job finishes sooner |

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProgressDialog(title: String, progress: Float, detail: String) {
    val animated by animateFloatAsState(progress, tween(300), label = "p")
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Box(Modifier.size(96.dp).padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.scale(1.84f), color = MaterialTheme.colorScheme.primary)
                    val base = MaterialTheme.typography.labelLarge
                    Text("${(animated * 100).roundToInt()}%", style = base.copy(fontSize = base.fontSize * 1.4f),
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                }
                LinearWavyProgressIndicator(progress = { animated },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                AnimatedContent(detail, label = "detail") {
                    Text(it, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
```

---

### ErrorReportDialog

**Source:** `presentation/components/CrashReportDialog.kt`
**Use for:** showing an error with technical detail plus Copy / Share.

**Specs:**

| Property | Value |
|---|---|
| Component | `AlertDialog` |
| Icon | `Icons.Outlined.BugReport`, 32 dp, tint error |
| Title | `headlineSmall` Bold |
| Text slot | `Column(Modifier.verticalScroll(rememberScrollState()))` |
| Intro | `bodyMedium` onSurfaceVariant, then 16 dp |
| Detail box | `Surface(color = errorContainer.copy(alpha = 0.3f), shape = RoundedCornerShape(12.dp))`, `padding(12.dp)`; labels `labelMedium`; message `FontFamily.Monospace` 11 sp `maxLines = 3`; stack trace monospace 10 sp, `lineHeight = 14.sp`, `maxLines = 10` |
| Actions | 16 dp, `Row(spacedBy(8.dp))` of two `FilledTonalButton(weight(1f))`: `Icons.Rounded.ContentCopy` / `Icons.Rounded.Share` 18 dp + 6 dp + label. Copy writes to the clipboard and shows a Toast |
| confirmButton | empty |
| dismissButton | `TextButton("Dismiss")` |

---

### TimePickerDialog

**Source:** `presentation/components/TimerOptionsBottomSheet.kt`
**Use for:** picking hours/minutes for a custom duration or reminder time.

**Specs:**

| Property | Value |
|---|---|
| Component | material3 Expressive `VibrantTimePickerDialog` (from androidx.compose.material3) |
| Buttons | `confirmButton = TextButton("OK")`, `dismissButton = TextButton("Cancel")` |
| Title | `headlineSmall`, `padding(bottom = 20.dp)` |
| Picker | `TimeScroll(state = rememberTimePickerState(is24Hour = true), shapes = TimePickerDefaults.shapes())` (wheel-style scroll picker) |
| Fallback | if `VibrantTimePickerDialog` / `TimeScroll` are not available in your material3 version, use `TimePickerDialog` + `TimeInput(state)` |

---

### Loading and result list dialogs

**Source:** `presentation/components/SongInfoBottomSheet.kt` (online lookup dialogs)
**Use for:** a remote lookup flow: loading, error, list of results.

| State | Layout |
|---|---|
| Loading | `AlertDialog(text = Row(spacedBy(12.dp), CenterVertically) { LoadingIndicator(Modifier.size(28.dp)); Text(...) })`, no buttons except Cancel |
| Error | `AlertDialog(title, text = message, confirm = TextButton("Retry"), dismiss = TextButton("Cancel"))` |
| Results | `AlertDialog(text = LazyColumn(Modifier.heightIn(max = 420.dp), spacedBy(8.dp)))`; each result `Surface(onClick, shape = RoundedCornerShape(16.dp), color = surfaceContainerHigh)` with `Column(padding(14.dp))`: title Bold, meta `bodyMedium`, score `labelSmall` primary |

---

## 7. Text fields

### PillSearchField

**Source:** `presentation/components/PlaylistBottomSheet.kt`, `SongPickerBottomSheet.kt`
**Use for:** search above a list inside sheets and pickers.

**Anatomy:**
```
 ( [q]  Search tasks                              (x) )   CircleShape, surfaceContainerHigh,
                                                         no indicator line
```

**Specs:**

| Property | Value |
|---|---|
| Component | `OutlinedTextField` (or `TextField`) with `shape = CircleShape`, `singleLine = true` |
| Colors | `TextFieldDefaults.colors(focusedContainerColor = surfaceContainerHigh, unfocusedContainerColor = surfaceContainerHigh, disabledContainerColor = surfaceContainerHigh, focusedIndicatorColor = Transparent, unfocusedIndicatorColor = Transparent, disabledIndicatorColor = Transparent)` |
| Leading | `Icons.Rounded.Search` |
| Trailing | when the query is not empty: `IconButton { Icon(Icons.Rounded.Clear) }` clears it |
| Label / placeholder | `label` in the playlist sheet; `placeholder` in pickers |
| Placement | `padding(horizontal = 16.dp, vertical = 8.dp)`; in a row with a `FilledTonalIconButton` view toggle: `Row(padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), spacedBy(8.dp))`, field `weight(1f)` |

```kotlin
@Composable
fun PillSearchField(query: String, onQuery: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme.surfaceContainerHigh
    OutlinedTextField(
        value = query, onValueChange = onQuery, singleLine = true,
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        placeholder = { Text(hint) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Clear, "Clear") }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = c, unfocusedContainerColor = c, disabledContainerColor = c,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
    )
}
```

**Porting notes:** `TextFieldDefaults.colors` on an `OutlinedTextField` works because both share `TextFieldColors`; the transparent indicator hides the outline.

---

### LabeledFormField

**Source:** `presentation/components/EditSongSheet.kt`
**Use for:** every field of an edit form (title, notes, due date, tags).

**Anatomy:**
```
  Title                                  labelLarge in accent colour, start 4
 .------------------------------------.
 | [T]  Buy groceries                 |  filled look: surfaceContainerHigh, smooth 10,
 '------------------------------------'  no outline; leading icon in accent colour
```

**Specs:**

| Property | Value |
|---|---|
| Wrapper | `Column(spacedBy(4.dp))` |
| Label | `labelLarge`, accent colour, `padding(start = 4.dp)` |
| Accent rotation | fields cycle primary, secondary, tertiary down the form |
| Field | `OutlinedTextField(Modifier.fillMaxWidth(), shape = smooth(10.dp), singleLine = true, placeholder, leadingIcon = { Icon(icon, tint = accent) })` |
| Colors | as PillSearchField (surfaceContainerHigh container for all states, transparent indicators) |
| Numbers | `KeyboardOptions(keyboardType = KeyboardType.Number)` |
| Multiline | `singleLine = false`, `Modifier.height(150.dp)`, with a `FilledTonalIconButton` beside it for a helper action |
| Section card | `Surface(shape = RoundedCornerShape(16.dp), color = surfaceContainerLow)`, `padding(16.dp)`, `spacedBy(12.dp)`; title `titleMedium` SemiBold, description `bodySmall` onSurfaceVariant, `HorizontalDivider` between groups |
| Nested item card | `Surface(RoundedCornerShape(12.dp), surfaceContainerHigh)`, `padding(12.dp)`, `spacedBy(8.dp)`; two fields, then `TextButton` Delete aligned End |
| Error | `bodySmall`, error colour |

```kotlin
@Composable
fun LabeledFormField(
    label: String, value: String, onValueChange: (String) -> Unit, icon: ImageVector,
    accent: Color, placeholder: String = "", singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val c = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = accent,
            modifier = Modifier.padding(start = 4.dp))
        OutlinedTextField(
            value = value, onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().then(if (singleLine) Modifier else Modifier.height(150.dp)),
            shape = smooth(10.dp), singleLine = singleLine,
            placeholder = { Text(placeholder) },
            leadingIcon = { Icon(icon, null, tint = accent) },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = c, unfocusedContainerColor = c, disabledContainerColor = c,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent),
        )
    }
}
```

---

### Classic outlined field

**Source:** `PlaylistContainer.kt:716`, `SavePresetDialog.kt`, `PlaybackSpeedControls.kt`
**Use for:** fields inside dialogs.

| Property | Value |
|---|---|
| Shape | `RoundedCornerShape(16.dp)` (create dialog) or default 4 dp (alert dialogs) |
| Colors | `focusedBorderColor = primary`, `unfocusedBorderColor = outline` |
| Error | `isError = true` plus a `labelSmall` error-coloured text 4 dp below, or `supportingText` |

Settings search overlay field (see the settings-and-onboarding file): `OutlinedTextField` with transparent container AND transparent indicators, inside a 64 dp `surfaceContainerHigh` bar.

---

## 8. Drag-to-reorder list

**Source:** `presentation/components/ReorderTabsSheet.kt`
**Use for:** reordering tasks, lists, home sections; with a "hidden" section below.

**Anatomy:**
```
 Visible  4                                  section header: titleSmall SemiBold + count
 ( [::] (o) Inbox                  ( - ) )   VisibleRow: pill, primaryContainer
 ( [::] (o) Today                  ( - ) )   dragging: alpha 0.88, shadow 8 dp
 Hidden  2
 (      (o) Someday                ( + ) )   HiddenRow: pill, surfaceContainerLowest
```

**Specs:**

| Property | Value |
|---|---|
| Library | `sh.calvin.reorderable:reorderable:3.1.0` (`ReorderableItem`, `rememberReorderableLazyListState`, `Modifier.draggableHandle`) |
| List | `LazyColumn(state, Modifier.padding(horizontal = 14.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp), verticalArrangement = spacedBy(8.dp))` |
| Keys | every item uses a stable key; headers use `"visible_header"` etc. |
| onMove | move the item by key (`from.key`, `to.key`), not by index (headers shift indices); haptic tick |
| Section header | `Row(padding(horizontal = 12.dp, vertical = 8.dp), spacedBy(8.dp))`: title `titleSmall` SemiBold onSurfaceVariant; count `labelLarge` onSurfaceVariant at 0.7 |
| Visible row | `Surface(shape = CircleShape, color = primaryContainer.copy(alpha = if (dragging) 0.88f else 1f), shadowElevation = if (dragging) 8.dp else 0.dp)`; Row `padding(horizontal = 12.dp, vertical = 8.dp)`, `spacedBy(12.dp)` |
| Visible row content | drag handle (`FilledIconButton` 44 dp surfaceContainerHigh / onSurfaceVariant, `Icons.Rounded.DragIndicator`); 44 dp primary circle with onPrimary icon; title `titleMedium` SemiBold onPrimaryContainer `weight(1f)`; hide `FilledIconButton` (surfaceContainerLowest, disabled surfaceContainerHighest at 0.38, `Icons.Rounded.Remove`); hide is disabled when only one visible item is left |
| Hidden row | `Surface(onClick = show, shape = CircleShape, color = surfaceContainerLowest)`; Row `padding(horizontal = 12.dp, vertical = 10.dp)`, `spacedBy(14.dp)`; 44 dp secondaryContainer circle; title `titleMedium`; `FilledIconButton(secondaryContainer) { Icons.Rounded.Add }` |
| Handle haptics | `onDragStarted` GESTURE_START, `onDragStopped` GESTURE_END |
| Save | Done -> `isLoading = true` -> show `ContainedLoadingIndicator` + text -> `delay(700)` -> save -> dismiss |

**Compose recipe:**
```kotlin
@Composable
fun ReorderableList(items: List<String>, onReorder: (List<String>) -> Unit, onHide: (String) -> Unit) {
    var local by remember(items) { mutableStateOf(items) }
    val view = LocalView.current
    val hapticsOn = LocalHapticsEnabled.current
    val listState = rememberLazyListState()
    val state = rememberReorderableLazyListState(listState) { from, to ->
        val f = local.indexOf(from.key); val t = local.indexOf(to.key)
        if (f < 0 || t < 0) return@rememberReorderableLazyListState
        local = local.toMutableList().apply { add(t, removeAt(f)) }
        performHaptic(view, hapticsOn, HapticFeedbackConstantsCompat.SEGMENT_TICK)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.padding(horizontal = 14.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(local, key = { it }) { item ->
            ReorderableItem(state, key = item) { dragging ->
                val cs = MaterialTheme.colorScheme
                Surface(shape = CircleShape,
                    color = cs.primaryContainer.copy(alpha = if (dragging) 0.88f else 1f),
                    shadowElevation = if (dragging) 8.dp else 0.dp) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        FilledIconButton(
                            onClick = {},
                            modifier = Modifier.draggableHandle(
                                onDragStarted = { performHaptic(view, hapticsOn, HapticFeedbackConstantsCompat.GESTURE_START) },
                                onDragStopped = {
                                    performHaptic(view, hapticsOn, HapticFeedbackConstantsCompat.GESTURE_END)
                                    onReorder(local)
                                },
                            ).size(44.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(cs.surfaceContainerHigh, cs.onSurfaceVariant),
                        ) { Icon(Icons.Rounded.DragIndicator, "Drag") }
                        Text(item, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            color = cs.onPrimaryContainer, modifier = Modifier.weight(1f))
                        FilledIconButton(
                            onClick = { onHide(item) }, enabled = local.size > 1,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = cs.surfaceContainerLowest,
                                disabledContainerColor = cs.surfaceContainerHighest.copy(alpha = 0.38f)),
                        ) { Icon(Icons.Rounded.Remove, "Hide") }
                    }
                }
            }
        }
    }
}
```

**Porting notes:** Host this list inside FullHeightPickerSheet-style `Scaffold` with FloatingDoneToolbar as the centred FAB. Commit the order on Done (or on drag stop, as above) rather than on every move.

---

## 9. Feedback: toasts, snackbars, loading and empty states

### Toasts and snackbars

**Source:** used across the app (`Toast.makeText`), `SmartMixHost.kt:48,83` (snackbars), `SetupScreen.kt`
**Use for:** transient confirmation and error messages.

| Mechanism | When the app uses it | Spec |
|---|---|---|
| Android `Toast` | the default for almost every confirmation and error ("Copied", "Grant permission first", "Saved") | `Toast.makeText(context, text, Toast.LENGTH_SHORT).show()`; `LENGTH_LONG` for results of long operations (restore finished) |
| View-model toast event | toasts raised by business logic | a `SharedFlow<String>` collected in the UI with `repeatOnLifecycle(STARTED)`, shown as a Toast |
| `Snackbar` | only where an action button is needed (undo, retry) on a screen that already has a `Scaffold` | `SnackbarHostState.showSnackbar(message, actionLabel, duration = SnackbarDuration.Short)`; `Scaffold(snackbarHost = { SnackbarHost(hostState) })`; default M3 snackbar styling |

```kotlin
// UI-side collector for one-off messages
LaunchedEffect(lifecycleOwner) {
    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
        events.collectLatest { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
    }
}
```

**Porting notes:** For a to-do app, use a Snackbar with "Undo" for delete/complete; keep Toasts for passive confirmations.

### Loading indicators

| Context | Component | Spec |
|---|---|---|
| Inline, next to text | `LoadingIndicator(Modifier.size(20.dp))` or 28 dp | `Row(spacedBy(10 to 12.dp))` + `bodyMedium` onSurfaceVariant |
| Centred panel | `ContainedLoadingIndicator()` | 12 dp, `bodyLarge`, optional 8 dp + `bodySmall`; container `padding(vertical = 36.dp)` |
| Button busy state | `LoadingIndicator` replaces the button content | button keeps its size |
| Linear progress | `LinearWavyProgressIndicator(progress = { p }, Modifier.fillMaxWidth())` | under a `labelMedium` caption |
| Big progress | see ProgressDialog | |

### EmptyState

**Source:** `SongPickerBottomSheet.kt`, `FileExplorerBottomSheet.kt`, `SettingsSearchComponents.kt`

| Variant | Spec |
|---|---|
| Picker empty | `Column(padding(horizontal = 28.dp), spacedBy(14.dp), centred)`: `Surface(56.dp, CircleShape, color = secondaryContainer.copy(alpha = 0.55f), tonalElevation = 2.dp)` with 24 dp icon; then `Column(spacedBy(6.dp))`: `titleLarge` RoundedSans SemiBold + `bodyMedium` onSurfaceVariant, centred |
| Folder empty | `padding(vertical = 36.dp)`: icon 64 dp (`Icons.Rounded.FolderOff`), 12 dp, `bodyLarge` |
| Search no results | icon `Icons.Rounded.SearchOff` 48 dp at alpha 0.6, 16 dp, `bodyLarge` Medium |

```kotlin
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(Modifier.size(56.dp), shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f), tonalElevation = 2.dp) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(24.dp)) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontFamily = RoundedSans,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text(body, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
```

---

## 10. Expandable info card

**Source:** `presentation/components/BetaInfoBottomSheet.kt` (`BetaFaqSection`, `GitHubReportCard`)
**Use for:** FAQ entries, collapsible help, "Report a problem" cards.

**Anatomy:**
```
 .---------------------------------------------.  smooth 18, container (tinted)
 | ( ? )  How do reminders work?          [v]   |  40 dp disc iconTint 0.16, 22 dp icon
 |        Short summary line                    |  bodySmall onSurfaceVariant
 |  - - - expanded - - -                        |
 |  [i] Subsection                              |  20 dp icon + labelLarge SemiBold
 |  .  bullet text                              |  5 dp dots
 '---------------------------------------------'
```

**Specs:**

| Property | Value |
|---|---|
| Container | `Surface(onClick = toggle, shape = smooth(18.dp), color = container)`; container options: surfaceContainerHighest, `tertiaryContainer.copy(alpha = 0.45f)`, `primaryContainer.copy(alpha = 0.42f)` |
| Column | `padding(16.dp)`, `spacedBy(12.dp)` |
| Header row | 40 dp `CircleShape` disc with `iconTint.copy(alpha = 0.16f)`, 22 dp icon in iconTint; title `titleMedium` SemiBold; summary `bodySmall` onSurfaceVariant; trailing `Icons.Rounded.ExpandLess` / `ExpandMore` |
| Body | `AnimatedVisibility(expanded)` (default expandVertically + fade) |
| Subsection | `Row(spacedBy(8.dp))`: 20 dp icon + `labelLarge` SemiBold |
| Bullets | 5 dp primary dots, `padding(top = 8.dp)`, `spacedBy(10.dp)`, `bodyMedium` |
| Field list | `bodyMedium` rows `padding(vertical = 8.dp)` separated by `HorizontalDivider(color = outlineVariant.copy(alpha = 0.35f))` |
| Action card variant | `secondaryContainer.copy(alpha = 0.55f)`, `padding(16.dp)`, `spacedBy(14.dp)`; 42 dp `surface` circle icon; title SemiBold; body at 0.82 alpha; full-width `FilledTonalButton(surfaceContainerHigh, smooth(14.dp))` and `Button(smooth(14.dp))` in `Column(spacedBy(10.dp))` |

```kotlin
@Composable
fun ExpandableInfoCard(
    icon: ImageVector, iconTint: Color, title: String, summary: String,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Surface(onClick = { expanded = !expanded }, shape = smooth(18.dp), color = container,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).background(iconTint.copy(alpha = 0.16f), CircleShape), Alignment.Center) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(summary, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            }
            AnimatedVisibility(expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
            }
        }
    }
}
```

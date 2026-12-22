# Settings and Onboarding Patterns

This file covers the screen-level patterns for the settings area (main list, category pages, row types, search with highlight, About page) and for first-run onboarding (a gated pager with permission pages, choice pages and a morphing next button). Everything is written generically, so the same structure can serve a to-do app's settings and welcome flow.

Stack: Jetpack Compose, Material 3 Expressive (`androidx.compose.material3` 1.5.0-beta).

Referred to by name only (documented elsewhere):
- `RoundedSans` (rounded display font), `ExpTitleTypography` (expressive display scale), colour roles and type styles: see the foundations docs.
- `smooth(r)` = `AbsoluteSmoothCornerShape(r, 60)`: see foundations.
- Controls (switch colour sets, `OptionSelectionSheet` style sheets, `ConnectedToggleButtonRow`, `StepperSlider`, `ProgressDialog`, `FullScreenDialog`, `PillSearchField`): see `components/controls-sheets-and-dialogs.md`.

## Table of contents

- [1. Settings architecture](#1-settings-architecture)
- [2. CollapsingHeaderScreen](#2-collapsingheaderscreen)
- [3. Settings main list](#3-settings-main-list)
  - [FakeSearchBar](#fakesearchbar)
  - [Grouped list shape](#grouped-list-shape)
  - [CategoryRow](#categoryrow)
- [4. Category page layout](#4-category-page-layout)
  - [SettingsSubsection](#settingssubsection)
- [5. Setting row types](#5-setting-row-types)
  - [NavigationRow](#navigationrow)
  - [SwitchRow](#switchrow)
  - [SliderRow](#sliderrow)
  - [ChoiceRow and OptionSelectionSheet](#choicerow-and-optionselectionsheet)
  - [ActionRow](#actionrow)
  - [EmbeddedControlRow](#embeddedcontrolrow)
  - [InfoNoticeCard](#infonoticecard)
  - [SelectableSectionCard](#selectablesectioncard)
- [6. Settings search](#6-settings-search)
  - [Search registry and scoring](#search-registry-and-scoring)
  - [SearchOverlay](#searchoverlay)
  - [Search result rows](#search-result-rows)
  - [Highlight on arrival](#highlight-on-arrival)
- [7. About page](#7-about-page)
- [8. Onboarding pager](#8-onboarding-pager)
  - [Page model and gating](#page-model-and-gating)
  - [OnboardingScreen scaffold](#onboardingscreen-scaffold)
  - [OnboardingBottomBar and MorphingNextFab](#onboardingbottombar-and-morphingnextfab)
  - [PermissionPage and HeroFillLayout](#permissionpage-and-herofilllayout)
  - [IconCollage](#iconcollage)
  - [WelcomePage](#welcomepage)
  - [ChoicePage and ChoiceOptionCard](#choicepage-and-choiceoptioncard)
  - [TogglePage and ServiceToggleCard](#togglepage-and-servicetogglecard)
  - [PreviewPage](#previewpage)
  - [ImportPage](#importpage)
  - [FinishPage](#finishpage)
- [9. Create/edit form screen](#9-createedit-form-screen)
  - [FormDialogHost](#formdialoghost)
  - [CreateCollectionScreen (two-step scaffold)](#createcollectionscreen-two-step-scaffold)
  - [CollectionForm (preview, name, mode, cover tabs)](#collectionform-preview-name-mode-cover-tabs)
  - [CoverColorIconShapePicker](#covercoloriconshapepicker)
  - [ImageCropSubScreen and ImageCropView](#imagecropsubscreen-and-imagecropview)
  - [ItemPickerPane](#itempickerpane)
- [10. Theme/palette picker screen](#10-themepalette-picker-screen)
  - [PalettePickerScreen (scaffold and pending/apply model)](#palettepickerscreen-scaffold-and-pendingapply-model)
  - [PalettePickerHeader](#palettepickerheader)
  - [PaletteSwatch](#paletteswatch)
  - [SkeletonScreenPreview](#skeletonscreenpreview)
  - [SteppedAccuracySlider](#steppedaccuracyslider)

---

## 1. Settings architecture

**Source:** `presentation/model/SettingsCategory.kt`, `presentation/screens/SettingsMainList.kt`, `SettingsScreen.kt`, `SettingsCategoryScreen.kt`
**Use for:** structuring any settings area.

```
SettingsScreen (main list)
 |- FakeSearchBar  -> SearchOverlay (in-place, same screen)
 |- Group of CategoryRows
 |    |- Category  -> SettingsCategoryScreen(categoryId, highlightKey?)
 |    '- Destination -> dedicated screen (e.g. Accounts, Updates)
 '- About row -> AboutScreen
```

Data model:

```kotlin
enum class SettingsIconTone { PRIMARY, SECONDARY, TERTIARY }

enum class SettingsCategory(val id: String, val title: String, val subtitle: String, val icon: ImageVector) {
    GENERAL("general", "General", "Language, start screen", Icons.Rounded.Tune),
    APPEARANCE("appearance", "Appearance", "Theme, colours, layout", Icons.Rounded.Palette),
    NOTIFICATIONS("notifications", "Reminders", "Alerts and sounds", Icons.Rounded.Notifications),
    BACKUP("backup", "Backup & restore", "Export and import", Icons.Rounded.UploadFile),
    ABOUT("about", "About", "Version, links, credits", Icons.Rounded.Info);
    companion object { fun fromId(id: String) = entries.firstOrNull { it.id == id } }
}

sealed interface MainSettingsEntry {
    data class Category(val category: SettingsCategory) : MainSettingsEntry
    enum class Destination(val title: String, val subtitle: String, val icon: ImageVector) : MainSettingsEntry {
        ACCOUNTS("Accounts", "Sync services", Icons.Rounded.AccountCircle)
    }
}

@Composable
fun settingsIconColors(tone: SettingsIconTone): Pair<Color, Color> = with(MaterialTheme.colorScheme) {
    when (tone) {
        SettingsIconTone.PRIMARY -> primaryContainer to onPrimaryContainer
        SettingsIconTone.SECONDARY -> secondaryContainer to onSecondaryContainer
        SettingsIconTone.TERTIARY -> tertiaryContainer to onTertiaryContainer
    }
}

@Composable
fun settingsAccentColor(tone: SettingsIconTone): Color = with(MaterialTheme.colorScheme) {
    when (tone) { SettingsIconTone.PRIMARY -> primary; SettingsIconTone.SECONDARY -> secondary
                  SettingsIconTone.TERTIARY -> tertiary }
}
```

Tone assignment in the source (rotate so neighbours differ): Library P, Appearance T, Playback S, Lyrics S, Equalizer T, Behavior P, Backup T, Developer S, Downloads P, Device capabilities S, Accounts T, Updates P, About S.

Display order rule: all categories in enum order, with extra destinations inserted after the category they relate to, then "utility" entries (downloads, device info, accounts, updates), and About always last.

---

## 2. CollapsingHeaderScreen

**Source:** `presentation/screens/SettingsScreen.kt`, `SettingsCategoryScreen.kt`, `AboutScreen.kt`, `presentation/components/CollapsibleCommonTopBar.kt`, `ExpressiveTopBarContent.kt`
**Use for:** every settings, category and about screen: a large title that shrinks into a compact bar as the list scrolls.

**Anatomy:**
```
 expanded (180 dp)                         collapsed (64 dp + status bar)
 .---------------------------------.       .---------------------------------.
 | (<-)                   [actions]|       | (<-)  Settings          [actions]|  bg surfaceContainerHigh
 |                                 |       '---------------------------------'  alpha = collapse*2
 |  Settings                       |       title moves from start 20 -> 68 dp,
 '---------------------------------'       scale 1.2 -> 0.8, bottom -> top
```

**Specs:**

| Property | Value |
|---|---|
| Min height | `64.dp + statusBarHeight` |
| Max height | 180 dp (settings), 170 dp (About), 200 dp on category pages whose title is longer than 13 characters (then `maxLines = 2`) |
| Height state | `Animatable(maxPx)` |
| collapseFraction | `1 - ((h - min) / (max - min)).coerceIn(0, 1)` |
| Nested scroll (`onPreScroll`) | if scrolling up while the list is not at its top: consume nothing. Otherwise `newH = (h + dy).coerceIn(min, max)`, `snapTo(newH)`, consume `newH - h`, except when scrolling down and already at min (then consume nothing so the list scrolls) |
| Settle | when `listState.isScrollInProgress` becomes false: target = max if `h > (min + max) / 2` AND the list is at item 0 offset 0, else min; `animateTo(target, spring(stiffness = Spring.StiffnessMedium))` |
| List padding | `contentPadding = PaddingValues(top = headerHeight + 8.dp, start = 16.dp, end = 16.dp, bottom = bottomBarHeight + navBarInset + 8.dp)` (category pages: + 16 dp; About: + 12 dp and no horizontal padding, items add their own) |
| Header | drawn after the list in the same `Box` (on top), `zIndex(5f)` |
| Header background | `surfaceContainerHigh.copy(alpha = (collapseFraction * 2).coerceIn(0, 1))`; the status bar colour follows it |
| Back button | `FilledIconButton` at `TopStart`, `padding(start = 12.dp, top = 4.dp)`, surfaceContainerLow / onSurface, `Icons.AutoMirrored.Rounded.ArrowBack` (inside `statusBarsPadding()`) |
| Actions | `Row` at `TopEnd`, `padding(top = 4.dp)` |
| Title box height | lerp 88 dp -> 56 dp |
| Title alignment | `BiasAlignment(-1f, lerp(1f, -1f, f))` (bottom-start to top-start) |
| Title padding | start lerp 20 -> 68 dp; end 24 dp |
| Title style | `headlineMedium`, Bold, size x lerp(1.2, 0.8, f), `lineHeight = fontSize * 1.1`, RoundedSans; `transformOrigin (0, 0.5)` |
| Width compression | if the title is too wide, the font's width axis is reduced from 100 down to 78 (variable font) before ellipsizing. Optional when porting |
| Subtitle | `labelLarge`, onSurfaceVariant, alpha `1 - f` |
| Screen appear | `MutableTransitionState(false) -> true`; content alpha 0 -> 1 `tween(500)`; translationY 40 dp -> 0 `tween(400, FastOutSlowInEasing)` |

**Compose recipe:**
```kotlin
@Composable
fun CollapsingHeaderScreen(
    title: String,
    onBack: () -> Unit,
    bottomPadding: Dp = 0.dp,
    maxHeaderHeight: Dp = 180.dp,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val minPx = with(density) { (64.dp + statusBar).toPx() }
    val maxPx = with(density) { maxHeaderHeight.toPx() }
    val height = remember { Animatable(maxPx) }
    val fraction = 1f - ((height.value - minPx) / (maxPx - minPx)).coerceIn(0f, 1f)
    val atTop = { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                val down = dy < 0
                if (!down && !atTop()) return Offset.Zero
                val old = height.value
                val new = (old + dy).coerceIn(minPx, maxPx)
                if (new != old) scope.launch { height.snapTo(new) }
                return if (down && new == minPx) Offset.Zero else Offset(0f, new - old)
            }
        }
    }
    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress) {
            val target = if (height.value > (minPx + maxPx) / 2 && atTop()) maxPx else minPx
            if (height.value != target) height.animateTo(target, spring(stiffness = Spring.StiffnessMedium))
        }
    }

    // Appear animation
    val appear = remember { MutableTransitionState(false).apply { targetState = true } }
    val t = rememberTransition(appear, label = "appear")
    val alpha by t.animateFloat({ tween(500) }, label = "a") { if (it) 1f else 0f }
    val offset by t.animateDp({ tween(400, easing = FastOutSlowInEasing) }, label = "o") { if (it) 0.dp else 40.dp }

    Box(Modifier.fillMaxSize().nestedScroll(connection)
        .graphicsLayer { this.alpha = alpha; translationY = offset.toPx() }) {
        val headerDp = with(density) { height.value.toDp() }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = headerDp + 8.dp, start = 16.dp, end = 16.dp,
                bottom = bottomPadding + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
        CollapsingHeader(title, fraction, headerDp, onBack, actions)
    }
}

@Composable
fun CollapsingHeader(
    title: String, fraction: Float, height: Dp, onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().height(height)
        .background(cs.surfaceContainerHigh.copy(alpha = (fraction * 2f).coerceIn(0f, 1f))).zIndex(5f)) {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            FilledIconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 4.dp),
                colors = IconButtonDefaults.filledIconButtonColors(cs.surfaceContainerLow, cs.onSurface),
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Row(Modifier.align(Alignment.TopEnd).padding(top = 4.dp), content = actions)

            val base = MaterialTheme.typography.headlineMedium
            val size = base.fontSize * lerp(1.2f, 0.8f, fraction)
            Box(
                Modifier.align(BiasAlignment(-1f, lerp(1f, -1f, fraction)))
                    .height(lerp(88.dp, 56.dp, fraction)).fillMaxWidth()
                    .padding(start = lerp(20.dp, 68.dp, fraction), end = 24.dp)
            ) {
                Text(title, Modifier.align(Alignment.CenterStart),
                    style = base.copy(fontSize = size, lineHeight = size * 1.1f,
                        fontWeight = FontWeight.Bold, fontFamily = RoundedSans),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
```

**Porting notes:** M3 `LargeTopAppBar` + `exitUntilCollapsedScrollBehavior` is close but cannot snap to the nearest state or move the title horizontally; use this when you want the exact feel. A transparent `Box` that swallows pointer input for the navigation transition duration prevents double taps during screen transitions.

---

## 3. Settings main list

**Source:** `presentation/screens/SettingsScreen.kt`, `SettingsMainList.kt`
**Use for:** the root settings screen.

**Anatomy:**
```
 [CollapsingHeader "Settings"]
 ( [q]  Search settings                    )   FakeSearchBar, 56 dp
 4 dp
 .--------------------------------------------.  group: outer 24, inner 4, 2 dp gaps
 | (56 o)  General                             |  CategoryRow 88 dp, surfaceContainer
 |         Language, start screen              |
 |--------------------------------------------|
 | (56 o)  Appearance                          |
 |--------------------------------------------|
 | ...                                         |
 '--------------------------------------------'
 32 dp
```

### FakeSearchBar

| Property | Value |
|---|---|
| Component | `Surface(onClick = openSearch, shape = RoundedCornerShape(28.dp), color = surfaceContainerHigh)`, `fillMaxWidth().height(56.dp)` |
| Row | `padding(horizontal = 20.dp)`, CenterVertically |
| Icon | `Icons.Rounded.Search`, 24 dp, primary |
| Gap | 16 dp |
| Hint | `bodyLarge`, onSurfaceVariant at 0.75 |
| After | 4 dp spacer |

```kotlin
@Composable
fun FakeSearchBar(hint: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Text(hint, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f))
        }
    }
}
```

### Grouped list shape

| Position | Shape |
|---|---|
| Only item | `RoundedCornerShape(24.dp)` |
| First | `RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)` |
| Middle | `RoundedCornerShape(4.dp)` |
| Last | `RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)` |
| Group container | `Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)))` |
| Gap between rows | `Spacer(Modifier.height(2.dp))` |

```kotlin
fun groupItemShape(index: Int, count: Int): Shape = when {
    count == 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
}

@Composable
fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)), content = content)
```

**Porting notes:** This is a settings-specific tightening (inner 4 dp) of the app-wide `getSegmentedItemShape` (inner 8 dp). Category pages rely on the group `clip(24.dp)` alone and give rows a 10 dp shape (see section 4).

### CategoryRow

**Source:** `SettingsScreen.kt:504` (`ExpressiveCategoryItem`, `ExpressiveNavigationItem`)

| Property | Value |
|---|---|
| Component | `Surface(onClick, shape = groupItemShape(i, n), color = surfaceContainer)`, `fillMaxWidth().height(88.dp)` |
| Row | `padding(16.dp).fillMaxSize()`, CenterVertically |
| Icon circle | 56 dp `CircleShape`, background = tone container, icon 24 dp in tone onContainer |
| Gap | 16 dp |
| Title | `titleMedium` SemiBold onSurface, `maxLines = 1`, Ellipsis |
| Subtitle | `bodyMedium`, onSurface at 0.65, `maxLines = 2`, Ellipsis |
| Trailing | 8 dp spacer (no chevron) |

```kotlin
@Composable
fun CategoryRow(
    title: String, subtitle: String, icon: ImageVector, tone: SettingsIconTone,
    shape: Shape, onClick: () -> Unit,
) {
    val (container, content) = settingsIconColors(tone)
    Surface(onClick = onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().height(88.dp)) {
        Row(Modifier.padding(16.dp).fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(container), Alignment.Center) {
                Icon(icon, null, tint = content, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
        }
    }
}

// Main list assembly
CollapsingHeaderScreen("Settings", onBack) {
    item { FakeSearchBar("Search settings") { searchOpen = true }; Spacer(Modifier.height(4.dp)) }
    item {
        SettingsGroup {
            entries.forEachIndexed { i, e ->
                CategoryRow(e.title, e.subtitle, e.icon, e.tone, groupItemShape(i, entries.size)) { open(e) }
                if (i < entries.lastIndex) Spacer(Modifier.height(2.dp))
            }
        }
    }
    item { Spacer(Modifier.height(32.dp)) }
}
```

---

## 4. Category page layout

**Source:** `presentation/screens/SettingsCategoryScreen.kt`
**Use for:** a settings sub-page holding the rows of one category.

**Anatomy:**
```
 [CollapsingHeader "Appearance"]
   Theme                                         subsection header: labelMedium primary
 .--------------------------------------------.
 | [i]  App theme                     ( Dark ) |  ChoiceRow (10 dp shape, surfaceContainer)
 |--------------------------------------------|  2 dp gaps, outer clip 24
 | [i]  Use dynamic colour               [o]   |  SwitchRow
 '--------------------------------------------'
 10 dp
   Layout
 .--------------------------------------------.
 | ...                                         |
```

**Specs:**

| Property | Value |
|---|---|
| Screen | CollapsingHeaderScreen, `maxHeaderHeight = if (title.length > 13) 200.dp else 180.dp` |
| Bottom padding | bottom bar + nav bar + 16 dp |
| Rows | each row is a full-width `Surface` with `RoundedCornerShape(10.dp)` (rows rely on the subsection clip for the outer 24 dp) |
| Highlight | every row gets `Modifier.settingHighlight(itemKey, highlightKey)` (see section 6) |

### SettingsSubsection

**Source:** `SettingsCategoryScreen.kt:2970`

| Property | Value |
|---|---|
| Header | `labelMedium`, primary, `padding(start = 12.dp, top = 8.dp, bottom = 4.dp)` |
| Body | `Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)), verticalArrangement = spacedBy(2.dp))` |
| After | `Spacer(Modifier.height(10.dp))` |
| Older section style | `SettingsSection`: `padding(horizontal = 16.dp, vertical = 8.dp)`, header `labelMedium` Bold primary |

```kotlin
@Composable
fun SettingsSubsection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)),
            verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
        Spacer(Modifier.height(10.dp))
    }
}
```

---

## 5. Setting row types

All rows share: container `surfaceContainer`, `RoundedCornerShape(10.dp)` (clip), inner padding 16 dp, leading icon box 24 dp tinted `secondary`, title `titleMedium` onSurface, subtitle `bodyMedium` onSurfaceVariant.

### NavigationRow

**Source:** `presentation/screens/SettingsComponents.kt` (`SettingsItem`)
**Use for:** opening a sub-screen or external page.

**Anatomy:**
```
 [i]  Title                                   >
      Subtitle text that may wrap
```

| Property | Value |
|---|---|
| Container | `Surface(color = surfaceContainer, Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick))` |
| Row | `padding(16.dp)`, CenterVertically |
| Leading | 24 dp icon box with 16 dp end padding; icon tint secondary |
| Texts | `Column(weight(1f).padding(end = 8.dp), spacedBy(6.dp))` |
| Trailing | `Box(size(24.dp))` with `Icons.Rounded.ChevronRight` onSurfaceVariant |

```kotlin
@Composable
fun NavigationRow(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit,
                  modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(end = 16.dp).size(24.dp), Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.secondary)
            }
            Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box(Modifier.size(24.dp), Alignment.Center) {
                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
```

### SwitchRow

**Source:** `SettingsComponents.kt` (`SwitchSettingItem`)
**Use for:** booleans.

| Property | Value |
|---|---|
| Container | as NavigationRow; the whole row toggles on click |
| Row | `padding(16.dp)`, `spacedBy(12.dp)` |
| Leading | 24 dp box with `padding(end = 4.dp)` |
| Texts | `Column(weight(1f), spacedBy(4.dp))`; whole text column at alpha 0.6 when disabled |
| Switch | colour set A with animated Check/Close thumb (see controls file, "Switch styles") |
| Haptic | GESTURE_START |

```kotlin
@Composable
fun SwitchRow(title: String, subtitle: String?, icon: ImageVector?, checked: Boolean,
              onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Box(Modifier.padding(end = 4.dp).size(24.dp), Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.secondary)
            }
            Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.6f),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            SettingsSwitch(checked, onCheckedChange, enabled)   // from the controls file
        }
    }
}
```

### SliderRow

**Source:** `SettingsComponents.kt` (`SliderSettingsItem`)
**Use for:** numeric preferences (crossfade ms, count, size).

| Property | Value |
|---|---|
| Container | `Surface(surfaceContainer, RoundedCornerShape(10.dp))`, Column `padding(16.dp)` |
| Header | `Row`: label `titleMedium` `weight(1f)` + current value `bodyMedium` primary Bold |
| Slider | `rememberSyncedSliderState(draft, steps, range)`; drag updates a local draft; commit in `onValueChangeFinished` |
| Examples | 0..120000 ms steps 23 (5 s increments), 1..5 steps 3, 50..1500 steps 28 (50 increments) |
| Steps formula | `steps = (range / increment) - 1` |

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int,
              format: (Float) -> String, onCommit: (Float) -> Unit) {
    var draft by remember(value) { mutableFloatStateOf(value) }
    val state = rememberSyncedSliderState(draft, steps, range)
    state.onValueChange = { draft = it }
    state.onValueChangeFinished = { onCommit(draft) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(format(draft), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Slider(state = state)
        }
    }
}
```

### ChoiceRow and OptionSelectionSheet

**Source:** `SettingsComponents.kt` (`ThemeSelectorItem`, `OptionSelectionSheet`)
**Use for:** picking one value from a list (theme, start screen, language).

**Anatomy:**
```
 [i]  App theme
      Choose light or dark
      ( Dark )            <- value pill, surfaceContainerLowest, labelMedium primary Bold
  tap -> sheet:
  App theme                              headlineSmall Bold, padding h24 v16
  [ Dark                         v ]     selected: primaryContainer, 24 dp, min 72
    Easy on the eyes                     description bodyMedium 0.75
  ( Light                          )     unselected: surfaceContainer
```

| Property | Value |
|---|---|
| Row | as NavigationRow (clickable), texts: title, 6 dp, description, 10 dp, value pill |
| Value pill | `Box(background(surfaceContainerLowest, CircleShape))`, text `labelMedium` primary Bold `padding(horizontal = 12.dp, vertical = 6.dp)` |
| Sheet | `ModalBottomSheet(containerColor = surface)`, Column `padding(bottom = 24.dp)` |
| Sheet title | `headlineSmall` Bold, `padding(horizontal = 24.dp, vertical = 16.dp)` |
| List | `LazyColumn(Modifier.padding(horizontal = 16.dp).heightIn(max = 400.dp), verticalArrangement = spacedBy(8.dp))` |
| Option | `Surface(onClick, enabled, shape = RoundedCornerShape(24.dp), color = primaryContainer if selected else surfaceContainer)`, `heightIn(min = 72.dp)`, `semantics { role = Role.RadioButton; selected = ... }` |
| Option row | `padding(horizontal = 24.dp)`; text column `padding(vertical = 16.dp)`, `spacedBy(4.dp)`, `weight(1f)` |
| Label | `titleMedium`, Bold when selected |
| Description | `bodyMedium`, alpha 0.75 (0.38 when disabled) |
| Trailing | `Icons.Rounded.Check` when selected |
| Select | calls onSelect then dismisses |

```kotlin
data class Choice(val key: String, val label: String, val description: String? = null, val enabled: Boolean = true)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionSelectionSheet(title: String, options: List<Choice>, selectedKey: String,
                         onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp))
            LazyColumn(Modifier.padding(horizontal = 16.dp).heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(options, key = { it.key }) { o ->
                    val sel = o.key == selectedKey
                    Surface(
                        onClick = { onSelect(o.key) }, enabled = o.enabled, shape = RoundedCornerShape(24.dp),
                        color = if (sel) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
                            .semantics { role = Role.RadioButton; selected = sel },
                    ) {
                        Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(o.label, style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                o.description?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.alpha(if (o.enabled) 0.75f else 0.38f))
                                }
                            }
                            if (sel) Icon(Icons.Rounded.Check, null)
                        }
                    }
                }
            }
        }
    }
}
```

**Porting notes:** For 2 to 4 short options, an inline `ConnectedToggleButtonRow` under the title is an alternative (see controls file).

### ActionRow

**Source:** `SettingsComponents.kt` (`RefreshLibraryItem`, `ActionSettingsItem`, `RefreshLyricsItem`)
**Use for:** rows that run something (rescan, clear cache, export).

| Property | Value |
|---|---|
| Container | `Surface(surfaceContainer, RoundedCornerShape(10.dp))`, Column `padding(16.dp)` |
| Header | icon + title + subtitle like NavigationRow (no chevron) |
| Primary | 12 dp, then `FilledTonalButton(Modifier.fillMaxWidth())` with 18 dp icon + 8 dp + label |
| Secondary | optional 8 dp + destructive `OutlinedButton` (border error at 0.5, content error, `Icons.Rounded.DeleteForever`) |
| Busy | replace the buttons with `LinearWavyProgressIndicator(Modifier.fillMaxWidth())` + `labelMedium` status text |
| Compact variant | header Row with a trailing `FilledIconButton(primaryContainer)`; container `surfaceVariant.copy(alpha = 0.7f)` |

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActionRow(title: String, subtitle: String, icon: ImageVector, actionText: String, actionIcon: ImageVector,
              onAction: () -> Unit, busy: Boolean = false, busyText: String = "",
              destructiveText: String? = null, onDestructive: () -> Unit = {}) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(end = 16.dp).size(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (busy) {
                LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(busyText, style = MaterialTheme.typography.labelMedium)
            } else {
                FilledTonalButton(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
                    Icon(actionIcon, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(actionText)
                }
                destructiveText?.let {
                    Spacer(Modifier.height(8.dp))
                    DestructiveOutlinedButton(it, onDestructive)   // from the controls file
                }
            }
        }
    }
}
```

### EmbeddedControlRow

**Source:** `SettingsCategoryScreen.kt` (playback speed block)
**Use for:** placing a complex control (StepperSlider, ConnectedToggleButtonRow) inside a settings group.

| Property | Value |
|---|---|
| Container | `Surface(color = surfaceContainer, Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)))` |
| Padding | 16 dp |
| Content | the control, e.g. `StepperSlider(...)` |

### InfoNoticeCard

**Source:** `SettingsCategoryScreen.kt` (`BackupInfoNoticeCard`)
**Use for:** a dismissible tip at the top of a category page.

| Property | Value |
|---|---|
| Container | `Surface(color = primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(20.dp))` |
| Row | `padding(horizontal = 14.dp, vertical = 12.dp)`, `spacedBy(12.dp)`, Top aligned |
| Icon | 20 dp, onPrimaryContainer |
| Texts | title `titleSmall` SemiBold; body `bodySmall` at 0.9 |
| Close | `IconButton(Modifier.size(28.dp))` with `Icons.Rounded.Close` |

```kotlin
@Composable
fun InfoNoticeCard(icon: ImageVector, title: String, body: String, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.primaryContainer.copy(alpha = 0.55f), contentColor = cs.onPrimaryContainer,
        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(body, style = MaterialTheme.typography.bodySmall, modifier = Modifier.alpha(0.9f))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Close, "Dismiss") }
        }
    }
}
```

### SelectableSectionCard

**Source:** `SettingsCategoryScreen.kt` (`BackupSectionSelectableCard`, inside `BackupSectionSelectionDialog`)
**Use for:** choosing which parts to include (export: tasks, tags, settings).

**Anatomy:**
```
 .============================================.  22 dp, surfaceContainerLow
 || [48 tile]  Tasks                    [ v] ||  selected: 2.5 dp primary 0.8 border, tonal 2
 ||            All lists and items           ||
 ||            1,234 items                   ||  labelSmall tertiary
 '============================================'
```

| Property | Value |
|---|---|
| Container | `Surface(onClick = toggle, shape = RoundedCornerShape(22.dp), color = surfaceContainerLow, tonalElevation = if (selected) 2.dp else 0.dp, border = BorderStroke(width, color))` |
| Border | animated: selected `primary.copy(alpha = 0.8f)` at 2.5 dp; unselected transparent at 1 dp (`animateColorAsState`, `animateDpAsState`) |
| Row | `padding(14.dp)`, `spacedBy(14.dp)` |
| Icon tile | 48 dp, `RoundedCornerShape(14.dp)`, background animated secondaryContainer (selected) / surfaceContainerHighest; icon tint primary / onSurfaceVariant |
| Texts | title `titleMedium` RoundedSans Bold; description `bodyMedium` onSurfaceVariant; detail `labelSmall` tertiary |
| Switch | colour set A with `uncheckedThumbColor = onSurfaceVariant` |
| Host dialog | FullScreenDialog, Scaffold `surfaceContainerLowest`; list `spacedBy(10.dp)`; info Surface `surfaceContainerHighest.copy(alpha = 0.62f)`, 18 dp, `padding(12.dp)` at the top; `BottomAppBar(containerColor = surfaceContainer)` with `padding(horizontal = 12.dp, vertical = 8.dp)`: select-all `FilledIconButton(secondaryContainer)`, clear `FilledIconButton(surfaceContainerHighest)`, spacer weight 1, `ExtendedFloatingActionButton(Modifier.height(48.dp), shape = RoundedCornerShape(16.dp), containerColor = tertiaryContainer)` (shows `LoadingIndicator` while running) |

---

## 6. Settings search

### Search registry and scoring

**Source:** `presentation/settings/search/SettingSpec.kt`, `SettingsFuzzySearchEngine.kt`
**Use for:** making every setting findable by text, with deep links into the right page.

Each searchable setting is declared once in a registry:

```kotlin
enum class SettingType { SWITCH, NAVIGABLE_CARD, ACTION }

data class SettingSpec(
    val id: String,
    val itemKey: String = "setting_$id",        // used by Modifier.settingHighlight
    val title: String,
    val subtitle: String? = null,
    val category: SettingsCategory,
    val route: String,                          // page that holds the row
    val type: SettingType,
    val keywords: List<String> = emptyList(),
    val getValue: (() -> Boolean)? = null,      // switches can be toggled from results
    val onToggle: ((Boolean) -> Unit)? = null,
) {
    fun navigationRoute() = if ("?" in route) "$route&highlightKey=$itemKey" else "$route?highlightKey=$itemKey"
}
```

Scoring (normalise all strings: lowercase, NFD, strip diacritics, trim). Return the first rule that matches:

| Rule | Score |
|---|---|
| title == query | 1.00 |
| title starts with query | 0.95 |
| a keyword == query | 0.92 |
| a keyword starts with query | 0.88 |
| title contains query | 0.85 |
| a keyword contains query | 0.82 |
| subtitle contains query | 0.75 |
| category title contains query | 0.65 |
| otherwise: per query token, best of: title token starts with it 0.8; title token contains it 0.7; Levenshtein similarity to a title token >= 0.7 gives sim x 0.75; keyword token starts with it 0.75; keyword similarity >= 0.7 gives sim x 0.7; if still < 0.6, a subtitle token starting with it gives 0.6. Average over tokens | 0..1 |

Similarity = `1 - levenshtein(a, b) / max(len a, len b)`. Keep results with score >= 0.35, sort descending, then split into two sections: "Top matches" (>= 0.70) and "Related" (0.35 to 0.70).

### SearchOverlay

**Source:** `presentation/screens/SettingsScreen.kt`
**Use for:** full-screen in-place search over the settings list.

**Anatomy:**
```
 .------------------------------------------------.   surfaceContainerHigh, statusBarsPadding
 | (<-)  [ Search settings...              ] (x)  |   height 64, padding h8
 '------------------------------------------------'
   Top matches                                        labelLarge Bold primary, padding h8 v4
 .------------------------------------------------.
 | |  Dark theme                          [  o]   |   accent bar 3 dp + SwitchResult
 |------------------------------------------------|
 | |  Theme                                   >   |   NavigableResult
 '------------------------------------------------'
```

| Property | Value |
|---|---|
| Container | `AnimatedVisibility(searchOpen, Modifier.zIndex(100f))`, background `surface`, `fillMaxSize()` |
| Enter | `fadeIn(tween(250)) + slideInVertically(tween(250)) { -it / 4 }` |
| Exit | `fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 4 }` |
| Bar | `Surface(color = surfaceContainerHigh)`; Row `statusBarsPadding().height(64.dp).padding(horizontal = 8.dp)`, CenterVertically |
| Bar content | `IconButton(Icons.AutoMirrored.Rounded.ArrowBack)`; `OutlinedTextField(weight(1f), singleLine, placeholder, colors with transparent containers and transparent indicators)`; `IconButton(Icons.Rounded.Close)` only when the query is not empty (clears it) |
| Focus | `LaunchedEffect(open) { if (open) { delay(150); focusRequester.requestFocus() } }` |
| Back | `BackHandler(open) { open = false }` |
| Results | `LazyColumn(contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp + bottomBar, start = 16.dp, end = 16.dp), spacedBy(16.dp))`, one item per section: header + `SettingsGroup` of rows using `groupItemShape` and 2 dp spacers |
| Empty | centred `Icons.Rounded.SearchOff` 48 dp at alpha 0.6, 16 dp, `bodyLarge` Medium "No results" |

```kotlin
@Composable
fun SearchOverlay(
    open: Boolean, query: String, onQuery: (String) -> Unit, onClose: () -> Unit,
    results: @Composable () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(open) { if (open) { delay(150); focus.requestFocus() } }
    BackHandler(open, onClose)
    AnimatedVisibility(
        visible = open, modifier = Modifier.zIndex(100f),
        enter = fadeIn(tween(250)) + slideInVertically(tween(250)) { -it / 4 },
        exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 4 },
    ) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    OutlinedTextField(
                        value = query, onValueChange = onQuery, singleLine = true,
                        placeholder = { Text("Search settings") },
                        modifier = Modifier.weight(1f).focusRequester(focus),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent),
                    )
                    if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "Clear") }
                }
            }
            results()
        }
    }
}
```

### Search result rows

**Source:** `presentation/settings/search/SettingsSearchComponents.kt`

| Property | Value |
|---|---|
| Container | `Surface(onClick, shape = groupItemShape(i, n), color = surfaceContainer)` |
| Row | `padding(16.dp)`, `spacedBy(12.dp)`, CenterVertically |
| Accent bar | `Box(Modifier.width(3.dp).heightIn(min = 24.dp, max = 48.dp).fillMaxHeight().background(accent, CircleShape))`; accent = `settingsAccentColor(tone of the category)` |
| Texts | `Column(weight(1f))`: title `titleMedium`; subtitle `bodyMedium` onSurfaceVariant |
| Trailing (switch) | SettingsSwitch (toggles in place via `onToggle`) |
| Trailing (navigable) | `Icons.Rounded.ChevronRight` 20 dp onSurfaceVariant; click navigates to `spec.navigationRoute()` |
| Category header (grouped mode) | `labelLarge` Bold primary, `padding(horizontal = 8.dp, vertical = 4.dp)` |

```kotlin
@Composable
fun SearchResultRow(spec: SettingSpec, accent: Color, shape: Shape, onNavigate: (String) -> Unit) {
    Surface(onClick = { if (spec.type == SettingType.SWITCH) spec.onToggle?.invoke(!(spec.getValue?.invoke() ?: false))
                        else onNavigate(spec.navigationRoute()) },
        shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).heightIn(min = 24.dp, max = 48.dp).fillMaxHeight().background(accent, CircleShape))
            Column(Modifier.weight(1f)) {
                Text(spec.title, style = MaterialTheme.typography.titleMedium)
                spec.subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (spec.type == SettingType.SWITCH) {
                SettingsSwitch(spec.getValue?.invoke() ?: false, { spec.onToggle?.invoke(it) })
            } else {
                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
```

### Highlight on arrival

**Source:** `presentation/settings/search/SettingHighlightModifier.kt`
**Use for:** after navigating from a search result, scroll the matching row into view and pulse an outline around it once.

| Step | Spec |
|---|---|
| Provide | the category screen wraps its content in `ProvideSettingsHighlight(highlightKey)`, which exposes the key through a `CompositionLocal` together with a `rememberSaveable` "consumed" flag (so rotation does not replay it) |
| Match | each row has `Modifier.settingHighlight(itemKey)`; only the row whose key matches and is not consumed animates |
| Wait | `delay(250)` (let the list lay out) |
| Scroll | `bringIntoViewRequester.bringIntoView(Rect(0f, -200.dp.toPx(), width, height + 140.dp.toPx()))` so the row sits with margin under the header; ignore `CancellationException` |
| Consume | mark consumed; `delay(150)` |
| Pulse | outline alpha keyframes: 0 -> 0.60 (250 ms) -> 0.20 (250) -> 0.50 (250) -> 0 (2000), each `tween(..., FastOutSlowInEasing)` |
| Draw | `drawWithContent { drawContent(); drawOutline(shape.createOutline(size, layoutDirection, this), primary.copy(alpha = a)) }` (filled overlay in the row's shape); default shape `RoundedCornerShape(10.dp)` |

```kotlin
class HighlightTarget(val key: String?, consumed: MutableState<Boolean>) { var consumed by consumed }
val LocalHighlightTarget = compositionLocalOf<HighlightTarget?> { null }

@Composable
fun ProvideSettingsHighlight(key: String?, content: @Composable () -> Unit) {
    val consumed = rememberSaveable(key) { mutableStateOf(false) }
    CompositionLocalProvider(LocalHighlightTarget provides HighlightTarget(key, consumed), content = content)
}

fun Modifier.settingHighlight(itemKey: String, shape: Shape = RoundedCornerShape(10.dp)): Modifier = composed {
    val target = LocalHighlightTarget.current
    val requester = remember { BringIntoViewRequester() }
    val alpha = remember { Animatable(0f) }
    val color = MaterialTheme.colorScheme.primary
    var size by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    LaunchedEffect(target?.key, itemKey) {
        if (target == null || target.key != itemKey || target.consumed) return@LaunchedEffect
        delay(250)
        try {
            with(density) {
                requester.bringIntoView(Rect(0f, -200.dp.toPx(), size.width.toFloat(), size.height + 140.dp.toPx()))
            }
        } catch (_: CancellationException) { }
        target.consumed = true
        delay(150)
        val spec = { ms: Int -> tween<Float>(ms, easing = FastOutSlowInEasing) }
        alpha.animateTo(0.60f, spec(250)); alpha.animateTo(0.20f, spec(250))
        alpha.animateTo(0.50f, spec(250)); alpha.animateTo(0f, spec(2000))
    }
    this.onSizeChanged { size = it }
        .bringIntoViewRequester(requester)
        .drawWithContent {
            drawContent()
            if (alpha.value > 0f) drawOutline(shape.createOutline(this.size, layoutDirection, this), color.copy(alpha = alpha.value))
        }
}
```

**Porting notes:** The same mechanism works for "jump to task" from notifications: pass the task id as the highlight key in the route.

---

## 7. About page

**Source:** `presentation/screens/AboutScreen.kt`
**Use for:** app info, support/sponsor card, project links, credits.

**Anatomy:**
```
 [CollapsingHeader "About", max 170]
 .--------------------------------------------.  Hero: smooth 30, surfaceContainerLow, tonal 2
 | (logo) App name                             |  48 dp circle primaryContainer + headlineSmall Bold
 |        Tagline                              |  bodyMedium onSurfaceVariant, 2 lines
 | ( Version 1.2.3 )                           |  tertiaryContainer pill, long-press easter egg
 | [o Open source] [* Community] [# Material]  |  FlowRow chips: smooth 16, surfaceContainerHigh 0.92
 '--------------------------------------------'
 .--------------------------------------------.  Support: smooth 30, primaryContainer, tonal 4
 | (<3)  SUPPORT                               |  48 dp primary circle; eyebrow labelLarge 0.78
 |       Keep the app going                    |  titleLarge Bold
 | Body text...                                |  bodyMedium 0.86
 | [chip] [chip] [chip]                        |  onPrimaryContainer 0.10 chips
 | [      (gh) Sponsor on GitHub        ]      |  FilledTonalButton full width
 '--------------------------------------------'
   Project                                       section header: titleLarge Bold + bodyMedium
 [ (o) Source code               > ]             link cards, expressive list shape 22/8, 3 dp gaps
 [ (o) Releases                  > ]
   Maintainers
 [ (avatar) Name / role / [badge]  (gh)(tg) ]
```

**Specs:**

| Part | Spec |
|---|---|
| Item padding | each item `fillMaxWidth().padding(horizontal = 16.dp)`; hero `padding(top = 8.dp)`; support `padding(top = 12.dp)`; section headers `padding(top = 24.dp)`; list rows `padding(top = if (index == 0) 0 else 3.dp)`; final 24 dp spacer |
| Hero card | `Surface(shape = smooth(30.dp), color = surfaceContainerLow, tonalElevation = 2.dp)`; Column `padding(horizontal = 18.dp, vertical = 16.dp)` |
| Hero logo | `Surface(CircleShape, primaryContainer)` with icon `padding(10.dp).size(28.dp)` onPrimaryContainer; 12 dp gap; Column `spacedBy(2.dp)`: `headlineSmall` Bold 1 line, `bodyMedium` onSurfaceVariant 2 lines |
| Version pill | 12 dp above; `Box(clip(CircleShape).background(tertiaryContainer).pointerInput { detectTapGestures(onLongPress = { haptic LongPress; open() }) })`, text `labelLarge` SemiBold onTertiaryContainer `padding(horizontal = 12.dp, vertical = 7.dp)` |
| Signal chips | 12 dp above; `FlowRow(spacedBy(6.dp), verticalArrangement = spacedBy(6.dp))`; each `Surface(smooth(16.dp), surfaceContainerHigh.copy(alpha = 0.92f))`, Row `padding(horizontal = 10.dp, vertical = 8.dp)`, `spacedBy(6.dp)`: icon 15 dp onSurfaceVariant + `labelMedium` |
| Support card | `Surface(smooth(30.dp), primaryContainer, tonalElevation = 4.dp)`, Column `padding(18.dp)`, `spacedBy(14.dp)`; icon disc `Surface(CircleShape, primary)` icon `padding(12.dp).size(24.dp)` onPrimary; 12 dp; eyebrow `labelLarge` SemiBold onPrimaryContainer 0.78; title `titleLarge` Bold (2 lines); body `bodyMedium` 0.86; chips `FlowRow(spacedBy(8.dp))` of `Surface(smooth(16.dp), onPrimaryContainer.copy(alpha = 0.10f))` with `labelMedium` `padding(horizontal = 10.dp, vertical = 7.dp)`; CTA `FilledTonalButton(fillMaxWidth)` icon 18 + 8 + SemiBold |
| Section header | Column `padding(horizontal = 16.dp, vertical = 8.dp)`: `titleLarge` Bold; `bodyMedium` onSurfaceVariant `padding(top = 2.dp)` |
| List shape | `expressiveListShape(i, n)`: single smooth 22; first TL/TR 22, BL/BR 8; last TL/TR 8, BL/BR 22; middle smooth 8 (all smoothness 60) |
| Link card | `Surface(shape, surfaceContainer, tonalElevation = 2.dp, Modifier.clip(shape).clickable(role = Role.Button, onClickLabel = "Open X"))`; Row `padding(horizontal = 12.dp, vertical = 14.dp)`: icon disc `Surface(CircleShape, primaryContainer)` icon `padding(10.dp).size(24.dp)`; 12 dp; Column(weight 1, end 8): `titleMedium` SemiBold 1 line, `bodySmall` onSurfaceVariant 1 line `padding(top = 2.dp)`; trailing chevron 22 dp onSurfaceVariant |
| Person card | same container, Row `padding(12.dp)`: 48 dp avatar (CircleShape, surfaceContainerHigh, tonal 2; image or initial letter in `titleMedium` Bold on surfaceContainerHighest); 12 dp; name `titleMedium` SemiBold; role `bodyMedium` onSurfaceVariant `padding(top = 1.dp)`; optional detail `bodySmall` 2 lines `padding(top = 4.dp)`; badges Row `padding(top = 8.dp)`, `spacedBy(6.dp)` of `Surface(CircleShape, secondaryContainer)` `labelSmall` `padding(horizontal = 8.dp, vertical = 4.dp)`; trailing social `IconButton(size 40.dp)` tinted primary, hidden when the URL is blank |

**Compose recipe (list shape + link card):**
```kotlin
fun expressiveListShape(index: Int, count: Int, outer: Dp = 22.dp, inner: Dp = 8.dp): Shape = when {
    count <= 1 -> AbsoluteSmoothCornerShape(outer, 60)
    index == 0 -> AbsoluteSmoothCornerShape(cornerRadiusTL = outer, smoothnessAsPercentTL = 60,
        cornerRadiusTR = outer, smoothnessAsPercentTR = 60, cornerRadiusBL = inner, smoothnessAsPercentBL = 60,
        cornerRadiusBR = inner, smoothnessAsPercentBR = 60)
    index == count - 1 -> AbsoluteSmoothCornerShape(cornerRadiusTL = inner, smoothnessAsPercentTL = 60,
        cornerRadiusTR = inner, smoothnessAsPercentTR = 60, cornerRadiusBL = outer, smoothnessAsPercentBL = 60,
        cornerRadiusBR = outer, smoothnessAsPercentBR = 60)
    else -> AbsoluteSmoothCornerShape(inner, 60)
}

@Composable
fun LinkCard(title: String, subtitle: String, icon: ImageVector, shape: Shape, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = shape, color = cs.surfaceContainer, tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = cs.primaryContainer) {
                Icon(icon, null, tint = cs.onPrimaryContainer, modifier = Modifier.padding(10.dp).size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
        }
    }
}
```

**Porting notes:** Links open with an `ACTION_VIEW` intent; licences open an in-app screen. The hidden long-press on the version pill is optional.

---

## 8. Onboarding pager

### Page model and gating

**Source:** `presentation/screens/SetupScreen.kt:572-670`
**Use for:** a first-run flow where some pages must be completed before moving on.

```kotlin
sealed interface OnboardingPage {
    data object Welcome : OnboardingPage
    data object NotificationsPermission : OnboardingPage   // required (API 33+ only)
    data object Import : OnboardingPage                    // optional, has Skip
    data object Theme : OnboardingPage                     // choice page
    data object Features : OnboardingPage                  // toggle page
    data object Layout : OnboardingPage                    // preview page
    data object ExactAlarms : OnboardingPage               // optional permission (API 31+)
    data object BatteryOptimization : OnboardingPage       // optional, has Skip
    data object Finish : OnboardingPage
}

fun buildPages(sdk: Int) = buildList {
    add(OnboardingPage.Welcome)
    if (sdk >= 33) add(OnboardingPage.NotificationsPermission)
    add(OnboardingPage.Import); add(OnboardingPage.Theme); add(OnboardingPage.Features); add(OnboardingPage.Layout)
    if (sdk >= 31) add(OnboardingPage.ExactAlarms)
    add(OnboardingPage.BatteryOptimization); add(OnboardingPage.Finish)
}

fun isGateSatisfied(page: OnboardingPage, ctx: Context): Boolean = when (page) {
    OnboardingPage.NotificationsPermission -> Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PERMISSION_GRANTED
    else -> true
}
```

Gating rules:
- Pages are added only on API levels where they apply.
- The pager has `userScrollEnabled = false`; only the Next button and Back move it.
- Next on a gated page that is not satisfied: re-check permissions and show a Toast ("Grant the permission first").
- Defensive check: when `currentPage` increases, find the first unsatisfied page between the previous and current index; if one exists, `scrollToPage(it)` and show the same Toast.
- Permission state is re-read on every `ON_RESUME` (the user may come back from system settings).
- Finish is enabled only when all required permissions are granted; finishing stores "setup complete" and calls `onComplete()`.
- Back (`BackHandler`) goes to the previous page unless on page 0 or a long operation runs.
- Optional pages offer a `TextButton("Skip for now")` that advances.

### OnboardingScreen scaffold

| Property | Value |
|---|---|
| Root | `Scaffold(bottomBar = { OnboardingBottomBar(...) })` |
| Pager | `HorizontalPager(state, userScrollEnabled = false, Modifier.fillMaxSize().padding(innerPadding))` |
| Page transform | `graphicsLayer { alpha = 1f - offset.coerceIn(0f, 1f); translationX = size.width * offset }` with `offset = pagerState.currentPageOffsetFraction` (cancels the normal slide, so pages cross-fade in place) |
| Page width | inner `Box(Modifier.fillMaxHeight().widthIn(max = 640.dp).fillMaxWidth())`, centred (tablet friendly) |
| Navigation | `scope.launch { pagerState.animateScrollToPage(target.coerceIn(0, last)) }` |

```kotlin
@Composable
fun OnboardingScreen(pages: List<OnboardingPage>, onComplete: () -> Unit, pageContent: @Composable (OnboardingPage, next: () -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val goTo: (Int) -> Unit = { i -> scope.launch { pager.animateScrollToPage(i.coerceIn(0, pages.lastIndex)) } }
    BackHandler(pager.currentPage > 0) { goTo(pager.currentPage - 1) }
    Scaffold(bottomBar = {
        OnboardingBottomBar(
            pagerState = pager,
            nextEnabled = isGateSatisfied(pages[pager.currentPage], ctx),
            finishEnabled = pages.all { isGateSatisfied(it, ctx) },
            onNext = {
                if (isGateSatisfied(pages[pager.currentPage], ctx)) goTo(pager.currentPage + 1)
                else Toast.makeText(ctx, "Grant the permission first", Toast.LENGTH_SHORT).show()
            },
            onFinish = onComplete,
        )
    }) { pad ->
        HorizontalPager(pager, userScrollEnabled = false, modifier = Modifier.fillMaxSize().padding(pad)) { i ->
            Box(Modifier.fillMaxSize().graphicsLayer {
                val o = pager.currentPageOffsetFraction
                alpha = 1f - o.coerceIn(0f, 1f); translationX = size.width * o
            }, contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxHeight().widthIn(max = 640.dp).fillMaxWidth(), Alignment.Center) {
                    pageContent(pages[i]) { goTo(i + 1) }
                }
            }
        }
    }
}
```

### OnboardingBottomBar and MorphingNextFab

**Source:** `presentation/screens/SetupScreen.kt:2463` (`SetupBottomBar`)
**Use for:** the step counter and the next/finish button.

**Anatomy:**
```
 .---------------------------------------------------------.  top corners 36 dp (smooth), 0 bottom
 |   Step 3 of 8                                [  ->  ]    |  surfaceContainer, shadow 8 dp
 '---------------------------------------------------------'  runs under the nav bar
   page 0: "Let's go!" in titleLarge Bold primary
   FAB: shape cycles circle -> squircle(26) -> leaf(18/50/18/50), spins 360 per page
```

**Specs:**

| Property | Value |
|---|---|
| Surface | `color = surfaceContainer`, `shape = AbsoluteSmoothCornerShape(TL 36, TR 36, BL 0, BR 0, smoothness 60)`, `Modifier.shadow(8.dp, RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp), clip = true)` |
| Inner Column | `fillMaxWidth().navigationBarsPadding().padding(bottom = 14.dp)`, centred |
| Row | `widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)`, SpaceBetween, CenterVertically |
| Step text | `AnimatedContent(currentPage, Modifier.weight(1f).padding(start = 16.dp))`; going forward: new text slides in from below + fade, old slides up + fade; backward reversed; `SizeTransform(clip = false)` |
| Step text content | page 0: "Let's go!" `titleLarge` Bold primary; others: "Step N of (count - 1)" `bodyLarge` onSurfaceVariant |
| FAB | `MediumExtendedFloatingActionButton` (icon-only content), `elevation = FloatingActionButtonDefaults.elevation(0.dp)` |
| FAB colours | enabled primaryContainer / onPrimaryContainer; disabled surfaceContainerHighest / onSurface at 0.58 |
| FAB shape | per corner radii by `currentPage % 3`: 0 -> (50, 50, 50, 50); 1 -> (26, 26, 26, 26); 2 -> TL 18, TR 50, BL 18, BR 50. Each corner `animateFloatAsState(tween(600, FastOutSlowInEasing))`, applied as `AbsoluteSmoothCornerShape(corner.dp, 60)` |
| FAB rotation | `animateFloatAsState(currentPage * 360f, tween(900, FastOutSlowInEasing))` on the FAB; the icon is counter-rotated by the same amount so it stays upright |
| FAB icon | `AnimatedContent(isNotLastPage)`: enter `fadeIn(tween(220, delayMillis = 90)) + scaleIn(0.9f, tween(220, 90))`, exit `fadeOut(tween(90)) + scaleOut(0.9f, tween(90))`; icons `Icons.AutoMirrored.Rounded.ArrowForward`, last page `Icons.Rounded.Check` (or `Icons.Rounded.Close` if finish is blocked) |

**Compose recipe:**
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingBottomBar(
    pagerState: PagerState, nextEnabled: Boolean, finishEnabled: Boolean,
    onNext: () -> Unit, onFinish: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val page = pagerState.currentPage
    val last = page == pagerState.pageCount - 1
    val targets = when (page % 3) { 0 -> listOf(50f, 50f, 50f, 50f); 1 -> listOf(26f, 26f, 26f, 26f)
                                    else -> listOf(18f, 50f, 18f, 50f) }
    val morph = tween<Float>(600, easing = FastOutSlowInEasing)
    val tl by animateFloatAsState(targets[0], morph, label = "tl")
    val tr by animateFloatAsState(targets[1], morph, label = "tr")
    val bl by animateFloatAsState(targets[2], morph, label = "bl")
    val br by animateFloatAsState(targets[3], morph, label = "br")
    val rotation by animateFloatAsState(page * 360f, tween(900, easing = FastOutSlowInEasing), label = "rot")
    val enabled = if (last) finishEnabled else nextEnabled

    Surface(
        modifier = Modifier.shadow(8.dp, RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp), clip = true),
        color = cs.surfaceContainer,
        shape = AbsoluteSmoothCornerShape(cornerRadiusTL = 36.dp, smoothnessAsPercentTL = 60,
            cornerRadiusTR = 36.dp, smoothnessAsPercentTR = 60, cornerRadiusBL = 0.dp, smoothnessAsPercentBL = 60,
            cornerRadiusBR = 0.dp, smoothnessAsPercentBR = 60),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(page, Modifier.weight(1f).padding(start = 16.dp), transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInVertically { it * dir } + fadeIn()) togetherWith
                        (slideOutVertically { -it * dir } + fadeOut()) using SizeTransform(clip = false)
                }, label = "step") { p ->
                    if (p == 0) Text("Let's go!", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, color = cs.primary)
                    else Text("Step $p of ${pagerState.pageCount - 1}", style = MaterialTheme.typography.bodyLarge,
                        color = cs.onSurfaceVariant)
                }
                MediumExtendedFloatingActionButton(
                    onClick = if (last) onFinish else onNext,
                    shape = AbsoluteSmoothCornerShape(cornerRadiusTL = tl.toInt().dp, smoothnessAsPercentTL = 60,
                        cornerRadiusTR = tr.toInt().dp, smoothnessAsPercentTR = 60,
                        cornerRadiusBL = bl.toInt().dp, smoothnessAsPercentBL = 60,
                        cornerRadiusBR = br.toInt().dp, smoothnessAsPercentBR = 60),
                    elevation = FloatingActionButtonDefaults.elevation(0.dp),
                    containerColor = if (enabled) cs.primaryContainer else cs.surfaceContainerHighest,
                    contentColor = if (enabled) cs.onPrimaryContainer else cs.onSurface.copy(alpha = 0.58f),
                    modifier = Modifier.rotate(rotation),
                ) {
                    AnimatedContent(!last, Modifier.rotate(-rotation), transitionSpec = {
                        (fadeIn(tween(220, 90)) + scaleIn(tween(220, 90), 0.9f)) togetherWith
                            (fadeOut(tween(90)) + scaleOut(tween(90), 0.9f)) using SizeTransform(clip = false)
                    }, label = "icon") { notLast ->
                        Icon(when { notLast -> Icons.AutoMirrored.Rounded.ArrowForward
                                    finishEnabled -> Icons.Rounded.Check else -> Icons.Rounded.Close }, null)
                    }
                }
            }
        }
    }
}
```

**Porting notes:** `Scaffold` does not inset its bottomBar slot in edge-to-edge mode, so the bar's surface runs under the navigation bar while its content uses `navigationBarsPadding()`. The FAB still responds when "disabled" (it shows the Toast); only its colours change.

### PermissionPage and HeroFillLayout

**Source:** `presentation/screens/SetupScreen.kt:1902` (`PermissionPageLayout`), `:2015` (`HeroFillLayout`)
**Use for:** every page that asks for one permission or one action; also reused by the import page.

**Anatomy:**
```
          Allow notifications              displayMedium RoundedSans 32 sp (29 sp compact)
   We use notifications to remind...       bodyLarge onSurfaceVariant, centred
   .-------------------------------.
   |        IconCollage (hero)      |      takes all remaining height, min 160 (120 compact)
   '-------------------------------'
          [optional extra content]         e.g. Skip button, progress card
        [   Allow notifications   ]        Button, padding h32 v16, titleMedium
                                           granted: [ v Granted ] (disabled)
```

**Specs:**

| Property | Value |
|---|---|
| Breakpoints | `BoxWithConstraints`: compact height when `maxHeight < 640.dp`; narrow when `maxWidth < 360.dp` |
| Padding | horizontal 24 dp (20 when narrow); vertical 24 dp (18 compact) |
| Section spacing | 20 dp (14 compact) |
| Title | 16 dp top spacer (none on compact); `displayMedium.copy(fontFamily = RoundedSans, fontSize = 32.sp)` (29 sp if narrow or compact), centred |
| Title to body | 16 dp (10 compact) |
| Body | `bodyLarge` centred onSurfaceVariant |
| Hero | IconCollage with `height = min(availableHeight, 220.dp)`; min hero height 160 dp (120 compact) |
| Footer | `content()` slot, `footerSpacing` 16 dp (10 compact), `Button(enabled = !granted, contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp))`, `footerSpacing` |
| Button content | `AnimatedContent(granted)`: not granted -> `Text(label, titleMedium, center)`; granted -> `Row { Icon(Check); 8 dp; Text("Granted") }` |
| Scroll | the whole layout is in `verticalScroll`, so very small screens or large fonts still work |
| HeroFillLayout | custom `Layout` with three slots: header and footer measured at natural height with loose width; hero gets `viewportHeight - header - footer - 2 * spacing`, at least `minHeroHeight`, measured with `Constraints.fixed(width, heroHeight)`; places header, spacing, hero, spacing, footer |

**Compose recipe:**
```kotlin
@Composable
fun HeroFillLayout(
    viewportHeight: Dp, spacing: Dp, minHeroHeight: Dp, modifier: Modifier = Modifier,
    header: @Composable () -> Unit, hero: @Composable () -> Unit, footer: @Composable () -> Unit,
) {
    Layout(contents = listOf(header, hero, footer), modifier = modifier) { (h, m, f), c ->
        val loose = Constraints(maxWidth = c.maxWidth)
        val hp = h.map { it.measure(loose) }; val fp = f.map { it.measure(loose) }
        val gap = spacing.roundToPx()
        val heroH = (viewportHeight.roundToPx() - hp.sumOf { it.height } - fp.sumOf { it.height } - gap * 2)
            .coerceAtLeast(minHeroHeight.roundToPx())
        val mp = m.map { it.measure(Constraints.fixed(c.maxWidth, heroH)) }
        val total = hp.sumOf { it.height } + gap + heroH + gap + fp.sumOf { it.height }
        layout(c.maxWidth, total) {
            var y = 0
            hp.forEach { it.placeRelative(0, y); y += it.height }
            y += gap; mp.forEach { it.placeRelative(0, y) }; y += heroH + gap
            fp.forEach { it.placeRelative(0, y); y += it.height }
        }
    }
}

@Composable
fun PermissionPage(
    title: String, description: String, buttonText: String, granted: Boolean,
    icons: List<Int>, onGrant: () -> Unit, extra: @Composable () -> Unit = {},
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxHeight < 640.dp; val narrow = maxWidth < 360.dp
    val vPad = if (compact) 18.dp else 24.dp
    val footerGap = if (compact) 10.dp else 16.dp
    HeroFillLayout(
        viewportHeight = maxHeight - vPad * 2, spacing = if (compact) 14.dp else 20.dp,
        minHeroHeight = if (compact) 120.dp else 160.dp,
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = if (narrow) 20.dp else 24.dp, vertical = vPad),
        header = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!compact) Spacer(Modifier.height(16.dp))
                Text(title, textAlign = TextAlign.Center, style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = RoundedSans, fontSize = if (narrow || compact) 29.sp else 32.sp))
                Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
                Text(description, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        hero = {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                IconCollage(icons, height = minOf(maxHeight, 220.dp))
            }
        },
        footer = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                extra()
                Spacer(Modifier.height(footerGap))
                Button(onClick = onGrant, enabled = !granted,
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp)) {
                    AnimatedContent(granted, label = "btn") { g ->
                        if (g) Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(8.dp)); Text("Granted")
                        } else Text(buttonText, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(footerGap))
            }
        },
    )
}
```

Permission request patterns:
- Runtime permission: `rememberMultiplePermissionsState(listOf(Manifest.permission.POST_NOTIFICATIONS))` (Accompanist) or `rememberLauncherForActivityResult(RequestPermission())`; `LaunchedEffect(allGranted) { recheck() }`.
- Special access (exact alarms): `startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:$pkg".toUri()))`, with a "Skip for now" `TextButton` in `extra` while not granted.
- Battery optimisation: open the system request/settings; if no activity handles it, show a Toast. Re-check on `ON_RESUME`.

### IconCollage

**Source:** `presentation/components/PermissionIconCollage.kt`
**Use for:** the decorative hero on permission and finish pages: 5 themed icons scattered in tiles.

**Anatomy:**
```
 (o)                [##]        TopStart small circle, TopEnd medium squircle (faded)
          [ BIG ]               Center big squircle, secondary, -15 deg
 *                    (o)       BottomStart star (tertiary), BottomEnd circle (primary)
```

| # | Size (of `m = min(200.dp, height)`) | Tint | Align | Rotation | Shape | Offset (x, y) |
|---|---|---|---|---|---|---|
| 0 | 0.8 m | secondary | Center | -15 deg | `RoundedCornerShape(20.dp)` | 0, 0 |
| 1 | 0.4 m | onSurface 0.8 | TopStart | 15 deg | Circle | 15 dp, 0.05 h |
| 2 | 0.4 m | primary | BottomEnd | 5 deg | Circle | -15 dp, -0.05 h |
| 3 | 0.5 m | onSurface 0.5 | TopEnd | -20 deg | `RoundedCornerShape(20.dp)` | -30 dp, 0.1 h |
| 4 | 0.35 m | tertiary | BottomStart | 10 deg | `RoundedStarShape(sides = 8, curve = 0.1)` | 30 dp, -0.1 h |

Each icon: `Icon(painter, tint, Modifier.size(s).align(a).offset(x, y).graphicsLayer { rotationZ = r }.background(surfaceContainerHigh, shape).clip(shape).padding(16.dp))`. Container: `BoxWithConstraints(Modifier.fillMaxWidth().height(height))`. Missing icons (fewer than 5) are skipped.

```kotlin
@Composable
fun IconCollage(@DrawableRes icons: List<Int>, modifier: Modifier = Modifier, height: Dp = 200.dp) {
    val cs = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth().height(height)) {
        val m = minOf(200.dp, height); val h = maxHeight
        data class C(val size: Dp, val tint: Color, val align: Alignment, val rot: Float, val shape: Shape, val x: Dp, val y: Dp)
        val configs = listOf(
            C(m * 0.8f, cs.secondary, Alignment.Center, -15f, RoundedCornerShape(20.dp), 0.dp, 0.dp),
            C(m * 0.4f, cs.onSurface.copy(alpha = 0.8f), Alignment.TopStart, 15f, CircleShape, 15.dp, h * 0.05f),
            C(m * 0.4f, cs.primary, Alignment.BottomEnd, 5f, CircleShape, (-15).dp, -h * 0.05f),
            C(m * 0.5f, cs.onSurface.copy(alpha = 0.5f), Alignment.TopEnd, -20f, RoundedCornerShape(20.dp), (-30).dp, h * 0.1f),
            C(m * 0.35f, cs.tertiary, Alignment.BottomStart, 10f, CircleShape /* star in source */, 30.dp, -h * 0.1f),
        )
        icons.take(5).forEachIndexed { i, res ->
            val c = configs[i]
            Icon(painterResource(res), null, tint = c.tint,
                modifier = Modifier.size(c.size).align(c.align).offset(c.x, c.y)
                    .graphicsLayer { rotationZ = c.rot }
                    .background(cs.surfaceContainerHigh, c.shape).clip(c.shape).padding(16.dp))
        }
    }
}
```

**Porting notes:** For a to-do app, pick icons on one theme per page (bell, alarm, check, calendar, star). The star shape for tile 4 is defined in the controls file ("VerticalLevelSlider" porting notes) or substitute an M3 `MaterialShapes` cookie.

### WelcomePage

**Source:** `presentation/screens/SetupScreen.kt:674`

| Part | Spec |
|---|---|
| Column | `fillMaxSize().verticalScroll().padding(16.dp)`, `SpaceBetween`, centred |
| Title block | `Column(padding(horizontal = 8.dp).padding(top = 12.dp), spacedBy(6.dp))`: prefix ("Welcome to") `ExpTitleTypography.displayLarge.copy(fontSize = 38.sp, lineHeight = 1.15.em)`; app name `displayLarge.copy(fontFamily = RoundedSans, fontSize = 42.sp, color = primary, lineHeight = 1.15.em)`; both centred |
| Pills row | 10 dp above; `Row(spacedBy(8.dp))`: badge pill (`Surface(CircleShape, surface, tonalElevation = 2.dp)`, Row `padding(horizontal = 12.dp, vertical = 6.dp)` `spacedBy(6.dp)`: symbol `labelLarge` Black + label `labelLarge` SemiBold) and a language pill (same container, `onClick`, `Icons.Rounded.Language` 18 dp + current language `labelLarge` SemiBold; opens OptionSelectionSheet; applying a language recreates the activity) |
| Art | 16 dp above; `Box(widthIn(max = 400.dp).fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(20.dp)))` with a theme-tinted vector illustration (`ContentScale.Fit`) |
| Wave edge | at the art's bottom: a thick wave (16 dp stroke in `surface`), a 22 dp `surface` strip, then a thin wave (4 dp stroke in primary), all `height(32.dp)` `padding(horizontal = 8.dp, bottom = 4.dp)`, amplitude 4 dp, 7.6 waves, animated. This makes the picture look torn along a moving wave |
| Intro | 16 dp; `bodyLarge` centred |

### ChoicePage and ChoiceOptionCard

**Source:** `presentation/screens/SetupScreen.kt:1134` (`ThemeSelectionPage`, `ThemeModeOptionCard`)
**Use for:** a page asking for one choice among 2 to 4 options, with a "Recommended" badge.

**Anatomy:**
```
              Pick a theme                 displayMedium RoundedSans 32 sp
     You can change this later.            bodyLarge onSurfaceVariant
 .------------------------------------------.  Card 24 dp; selected primaryContainer 0.7
 | [46 tile]  Dark              ( v )        |  tile 16 dp: primary / secondaryContainer
 |            ( Recommended )               |  badge pill 999 dp
 |            Easy on the eyes at night      |
 '------------------------------------------'
 .------------------------------------------.  unselected surfaceContainer, trailing 8 dp dot
 | [46 tile]  Light             (  .  )      |
 '------------------------------------------'
      Footer hint                              labelMedium onSurfaceVariant 0.7
```

| Property | Value |
|---|---|
| Page column | `fillMaxSize().verticalScroll().padding(24.dp)`, `SpaceBetween`, centred; header block: 12 dp, title, 16 dp, subtitle |
| Options column | `fillMaxWidth().padding(top = 20.dp)`, `spacedBy(10.dp)` |
| Card | `Card(onClick, shape = RoundedCornerShape(24.dp), colors = cardColors(containerColor = if (sel) primaryContainer.copy(alpha = 0.7f) else surfaceContainer))` |
| Row | `padding(horizontal = 18.dp, vertical = 16.dp)`, `spacedBy(14.dp)`, Top aligned |
| Tile | `Surface(size(46.dp), RoundedCornerShape(16.dp), color = primary if sel else secondaryContainer)`, icon tinted onPrimary / onSecondaryContainer |
| Texts | `Column(weight(1f), spacedBy(8.dp))`: title `titleMedium` Bold; optional badge `Surface(RoundedCornerShape(999.dp), primary/onPrimary if sel else primaryContainer/onPrimaryContainer)` text `labelSmall` SemiBold `padding(horizontal = 10.dp, vertical = 5.dp)`; description `bodyMedium` onSurfaceVariant |
| Radio indicator | `Surface(CircleShape, primary/onPrimary if sel else surfaceContainerHighest/onSurfaceVariant)`, `Box(size(28.dp))`: selected `Icons.Rounded.Check` 16 dp; unselected 8 dp dot `onSurfaceVariant.copy(alpha = 0.35f)` |
| Footer | `labelMedium` centred onSurfaceVariant 0.7, `padding(horizontal = 12.dp, vertical = 6.dp)` |

```kotlin
@Composable
fun ChoiceOptionCard(title: String, description: String, icon: ImageVector, selected: Boolean,
                     recommended: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (selected) cs.primaryContainer.copy(alpha = 0.7f) else cs.surfaceContainer)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(Modifier.size(46.dp), shape = RoundedCornerShape(16.dp),
                color = if (selected) cs.primary else cs.secondaryContainer) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = if (selected) cs.onPrimary else cs.onSecondaryContainer)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (recommended) Surface(shape = RoundedCornerShape(999.dp),
                    color = if (selected) cs.primary else cs.primaryContainer,
                    contentColor = if (selected) cs.onPrimary else cs.onPrimaryContainer) {
                    Text("Recommended", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
                Text(description, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            Surface(shape = CircleShape, color = if (selected) cs.primary else cs.surfaceContainerHighest,
                contentColor = if (selected) cs.onPrimary else cs.onSurfaceVariant) {
                Box(Modifier.size(28.dp), Alignment.Center) {
                    if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
                    else Box(Modifier.size(8.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.35f)))
                }
            }
        }
    }
}
```

### TogglePage and ServiceToggleCard

**Source:** `presentation/screens/SetupScreen.kt:1341` (`ExternalServicesPage`, `ExternalServiceToggleCard`)
**Use for:** opt-in features during onboarding (sync, analytics, smart suggestions).

| Property | Value |
|---|---|
| Page | same layout as ChoicePage (title, subtitle, options column, footer) |
| Card | `Surface(color = surfaceContainer, shape = RoundedCornerShape(24.dp))`; inner Row `clickable { toggle }.padding(horizontal = 18.dp, vertical = 16.dp)`, `spacedBy(14.dp)`, CenterVertically |
| Tile | 46 dp, `RoundedCornerShape(16.dp)`: on primary / onPrimary, off secondaryContainer / onSecondaryContainer |
| Texts | `Column(weight(1f), spacedBy(6.dp))`: `titleMedium` Bold + `bodyMedium` onSurfaceVariant |
| Switch | default M3 `Switch` |

```kotlin
@Composable
fun ServiceToggleCard(title: String, description: String, icon: ImageVector, checked: Boolean, onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surfaceContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(46.dp), shape = RoundedCornerShape(16.dp),
                color = if (checked) cs.primary else cs.secondaryContainer,
                contentColor = if (checked) cs.onPrimary else cs.onSecondaryContainer) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}
```

### PreviewPage

**Source:** `presentation/screens/SetupScreen.kt:1473` (`LibraryLayoutPage`), `:2627` (`NavBarLayoutPage`)
**Use for:** a page that shows a live mini-preview of a layout option and a switch to flip it (compact list vs cards, bottom bar style).

| Property | Value |
|---|---|
| Breakpoints | compact when `maxHeight < 680.dp`; narrow when `maxWidth < 360.dp` |
| Padding | horizontal 24 dp (20 narrow); vertical 24 dp (18 compact) |
| Title | as PermissionPage (32 / 29 sp) |
| Preview box | `fillMaxWidth().padding(vertical = 18.dp /* 14 compact */).height(190.dp /* 150 compact */)`, centred; contents are a miniature mock of the real screen built from coloured rounded boxes (`primaryContainer` gradients at 0.5 -> 0.25 alpha, corner radius = user's chosen radius) |
| Toggle card | `Card(onClick = flip, shape = RoundedCornerShape(24.dp), colors = cardColors(surfaceContainer))`, Row `padding(horizontal = 20.dp, vertical = 16.dp)`: Column(weight 1): `titleMedium` Bold + `bodyMedium` onSurfaceVariant hint that changes with the state; trailing `Switch` |
| Footer | 16 dp, `labelMedium` centred onSurfaceVariant 0.7 `padding(horizontal = 16.dp)`, then 24 dp (8 compact) |
| Rule | the preview uses a fixed height, never `weight(1f)`, because weighted children collapse inside `verticalScroll` |
| Extra customisation | a secondary action can open a full-screen overlay: `AnimatedVisibility(enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut())` with its own `BackHandler` |

### ImportPage

**Source:** `presentation/screens/SetupScreen.kt:1042` (`BackupRestorePage`)
**Use for:** "Restore from a backup?" with progress shown inline.

| Property | Value |
|---|---|
| Layout | PermissionPage with button label switching: "Import backup" / "Checking..." / "Restoring..." and `enabled = !busy` |
| Picker | `rememberLauncherForActivityResult(ActivityResultContracts.GetContent())`, launched with `"*/*"` |
| Progress card (extra slot) | `AnimatedVisibility(busy)`: `Surface(surfaceContainerHigh, RoundedCornerShape(20.dp), Modifier.fillMaxWidth().animateContentSize())`, Column `padding(horizontal = 16.dp, vertical = 14.dp)`, `spacedBy(10.dp)` |
| Checking state | `Row(spacedBy(10.dp))`: `LoadingIndicator(Modifier.size(20.dp))` + `bodyMedium` onSurfaceVariant |
| Progress state | title `titleSmall` SemiBold; detail `bodySmall` onSurfaceVariant; `LinearWavyProgressIndicator(progress = { p }, Modifier.fillMaxWidth())` |
| Skip | `TextButton("Not now", enabled = !busy)` clears any pending plan and advances |
| Follow-ups | password prompt dialog and a module-selection dialog (SelectableSectionCard list) before restoring; on success: Toast (LONG) and jump to the next relevant page (battery page if not yet granted, else Finish) |

### FinishPage

**Source:** `presentation/screens/SetupScreen.kt:1874`

| Property | Value |
|---|---|
| Column | `fillMaxSize().padding(16.dp)`, `Arrangement.Center`, centred |
| Title | `headlineLarge` ("All set!") |
| Hero | 16 dp, `IconCollage(Modifier.height(230.dp), icons = check-circle, heart, celebration, heart, burst)` |
| Body | 16 dp, `bodyLarge` |
| Action | none on the page; the bottom bar FAB becomes a check and calls finish |

```kotlin
@Composable
fun FinishPage(title: String, body: String, @DrawableRes icons: List<Int>) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(16.dp))
        IconCollage(icons, Modifier.height(230.dp), height = 230.dp)
        Spacer(Modifier.height(16.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}
```

**Porting notes for the whole flow:** For a to-do app a good page list is Welcome, Notifications (required on 33+), Import (optional), Theme (choice), Features (toggles), Layout (preview), Exact alarms (optional, 31+), Battery (optional), Finish. Keep the pager non-swipeable so gates cannot be bypassed, and re-check permissions on resume.

---

## 9. Create/edit form screen

A full-screen form for creating or editing a collection (a playlist in the source; a project, list or tag in a to-do app). It is a two-step flow. Step 1 is the form: a live preview of the cover, a name field, a manual/smart mode switch, and a three-way cover picker (auto collage, image, or icon on a coloured shape). Step 2 picks the items to put in the collection. A crop sub-screen opens over step 1 after an image is picked. The edit variant reuses the same form, pre-filled, as a single step with a save action.

Source overview: `presentation/screens/CreatePlaylistScreen.kt` (dialogs at 203 and 235, `CreatePlaylistContent` at 286, `EditPlaylistContent` at 704, `PlaylistFormContent` at 918, `ShapeParameterCard` at 1516, `ThickSlider` at 1564), `presentation/components/ImageCropView.kt`, `presentation/components/SongPickerBottomSheet.kt` (`SongPickerSelectionPane` at 288), `presentation/components/ConnectedToggleButtonRow.kt`.

Related, documented elsewhere: `ConnectedToggleButtonRow`, `PillTab (TabAnimation)`, `PillSearchField`, `SmoothFilterChip`, `FullHeightPickerSheet` (controls file); `PlaylistCover` and `RoundedStarShape` (`components/lists-cards-and-media.md`); seed-to-scheme for user colours (`foundations/dynamic-color-from-content.md`).

### FormDialogHost

**Source:** `CreatePlaylistScreen.kt:203` (`CreatePlaylistDialog`), `:235` (`EditPlaylistDialog`)
**Use for:** showing a full-screen form over the current screen with its own enter/exit motion, without a navigation destination.

**Anatomy:**
```
 +-------------------------------------------+  Dialog, usePlatformDefaultWidth = false,
 | (full-screen Scaffold: the form screen)   |  decorFitsSystemWindows = false
 |                                           |  -> edge to edge, fills the window
 |   slides up from +1/6 height, fades in    |
 +-------------------------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Container | `Dialog(properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false))` |
| Visibility | `MutableTransitionState(false)`; `targetState = visible`; the Dialog stays composed while `currentState || targetState`, so the exit animation can play |
| Enter | `slideInVertically { it / 6 } + fadeIn(tween(220))` |
| Exit | `slideOutVertically { it / 6 } + fadeOut(tween(200))` |
| Create vs edit | Same host, different content: create runs the two-step flow; edit pre-fills the form from the stored values |

**States & motion:** The caller just flips `visible`. Because the Dialog is removed only after the exit transition finishes, the slide-down plays fully.

**Compose recipe:**
```kotlin
@Composable
fun FullScreenFormDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val transition = remember { MutableTransitionState(false) }
    transition.targetState = visible

    if (transition.currentState || transition.targetState) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            AnimatedVisibility(
                visibleState = transition,
                enter = slideInVertically { it / 6 } + fadeIn(tween(220)),
                exit = slideOutVertically { it / 6 } + fadeOut(tween(200)),
            ) { content() }
        }
    }
}

// Usage
FullScreenFormDialog(visible = showCreate, onDismiss = { showCreate = false }) {
    CreateCollectionScreen(onDismiss = { showCreate = false }, onCreate = vm::create)
}
```

**Porting notes:** Use the same host for "New project", "Edit list" or "New tag". If the form must survive process death, move the state into a ViewModel or `rememberSaveable`. The source uses plain `remember`.

### CreateCollectionScreen (two-step scaffold)

**Source:** `CreatePlaylistScreen.kt:286` (`CreatePlaylistContent`)
**Use for:** a create flow where step 1 is metadata and step 2 picks member items, with a crop sub-screen layered over step 1.

**Anatomy:**
```
 step 0 (form)                              step 1 (pick items, manual mode only)
 +-----------------------------------------+ +-----------------------------------------+
 | (X)        New collection               | | (<-)         Add items                  |
 |   CenterAlignedTopAppBar, surfaceCont.  | |                                         |
 |  [ live cover preview, 240 high ]       | |  ( [q] Search                  (x) )    |
 |  [ Name ______________________ ]        | |  ( <3 Favourites )                      |
 |  [ Manual |  Smart ] connected row      | |  ( [] (o) Title / subtitle )  ...       |
 |  [ Default | Image | Icon ] connected   | |                                         |
 |  ...cover options...                    | | +-------------------------+  +------+   |
 |                      ( -> Next )  FAB   | | | (Phone) Offline | Online|  | (v)  |   |
 +-----------------------------------------+ | +-------------------------+  +------+   |
                                             +-----------------------------------------+
                                               bottom bar: pill tab row + 56 dp confirm
```

**Specs:**

| Part | Value |
|---|---|
| Scaffold | `containerColor = surface` |
| Top bar | `CenterAlignedTopAppBar(colors = topAppBarColors(containerColor = surfaceContainer))` |
| Title | `AnimatedContent` keyed on `if (cropOpen) 2 else step`; text "Edit cover" / "New collection" (or "New smart collection") / "Add items"; `titleMedium` at 24 sp, `TextGeometricTransform(scaleX = 1.2f)`, `RoundedSans`, Bold |
| Nav icon | `FilledIconButton`, `padding(start = 6.dp)`, colours `surfaceContainerLowest` / `onSurface`; shows `ArrowBack` when crop is open or on step 1, otherwise `Close` |
| Back behaviour | `BackHandler(enabled = cropOpen || step == 1)`: closes crop first, then returns to step 0; otherwise the nav icon dismisses |
| FAB (step 0, and the single-step smart mode) | `MediumExtendedFloatingActionButton(expanded = true, shape = CircleShape)`, `height(56.dp)`, `padding(bottom = 8.dp, end = 8.dp)`; "Next" + `ArrowForward` in manual mode, "Create" + `Check` in smart mode |
| FAB disabled look | Name blank: `surfaceContainerHighest` container, `onSurfaceVariant @ 0.38` content; the click does nothing. Valid: `tertiaryContainer` / `onTertiaryContainer` |
| FAB hidden | While crop is open and on step 1 |
| Step 1 bottom bar | `Row(navigationBarsPadding, padding 16, spacedBy 12)`: pill tab row (weight 1) + confirm button |
| Pill tab row | `PrimaryTabRow(indicator = {}, divider = {}, containerColor = Transparent)` with `clip(CircleShape).background(surfaceContainerHigh).padding(5.dp)`; two `TabAnimation` pills, the first with `TransformOrigin(0f, .5f)` and the last with `(1f, .5f)`; each pill is an 18 dp icon, 8 dp gap, then a `RoundedSans` Bold label |
| Confirm button | `FilledIconButton(size 56, RoundedCornerShape(16))`, `tertiaryContainer`, 28 dp `Check` |
| Step transition | `AnimatedContent(step)`: forward `slideInHorizontally { w } + fadeIn togetherWith slideOutHorizontally { -w } + fadeOut`; backward is mirrored |
| Content top padding | `padding(top = innerPadding.calculateTopPadding())` only; bottom is handled by the content (FAB clearance spacer 100 dp; picker `contentPadding(bottom = 120, top = 8)`) |

**Save flow:** One `buildResult()` gathers the values for the **selected cover tab only**:
- Image tab: URI, crop scale and normalized pan (x, y).
- Icon tab: colour ARGB, icon name, shape type and four shape parameters.
  - SmoothRect: (radius, smoothness, 0, 0).
  - Star: (curve, rotation, scale, sides).
  - Circle and pill: zeros.
- Default tab: all cover fields null, with scale 1 and pan 0.

Options the user tried on other tabs are dropped. Manual mode passes the selected item ids; smart mode passes an empty list plus a rule key. Creation is a single callback; the screen does not dismiss itself, so the caller closes the dialog after persisting.

**Compose recipe:**
```kotlin
enum class CoverTab { Auto, Image, Icon }
enum class CreateMode { Manual, Smart }

@Composable
fun CreateCollectionScreen(
    onDismiss: () -> Unit,
    onCreate: (CollectionDraft) -> Unit,
) {
    var draft by remember { mutableStateOf(CollectionDraft()) }   // name, tab, cover fields, mode, rule
    var step by remember { mutableIntStateOf(0) }
    var cropOpen by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    val manual = draft.mode == CreateMode.Manual
    val inPicker = step == 1 && manual

    BackHandler(enabled = cropOpen || inPicker) { if (cropOpen) cropOpen = false else step = 0 }
    fun submit() = onCreate(draft.forSelectedTab(selectedIds = if (manual) selected.filterValues { it }.keys.toList() else emptyList()))

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    AnimatedContent(if (cropOpen) 2 else step, label = "title") { s ->
                        Text(
                            when (s) { 2 -> "Edit cover"; 0 -> if (manual) "New list" else "New smart list"; else -> "Add tasks" },
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 24.sp, textGeometricTransform = TextGeometricTransform(1.2f)),
                            fontFamily = RoundedSans, fontWeight = FontWeight.Bold,
                        )
                    }
                },
                navigationIcon = {
                    FilledIconButton(
                        onClick = { when { cropOpen -> cropOpen = false; inPicker -> step = 0; else -> onDismiss() } },
                        modifier = Modifier.padding(start = 6.dp),
                        colors = IconButtonDefaults.iconButtonColors(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.colorScheme.onSurface),
                    ) { Icon(if (cropOpen || inPicker) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
        floatingActionButton = {
            if (!cropOpen && !inPicker) {
                val valid = draft.name.isNotBlank()
                val next = step == 0 && manual
                MediumExtendedFloatingActionButton(
                    text = { Text(if (next) "Next" else "Create") },
                    icon = { Icon(if (next) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check, null) },
                    onClick = { if (valid) { if (next) step = 1 else submit() } },
                    expanded = true, shape = CircleShape,
                    modifier = Modifier.padding(bottom = 8.dp, end = 8.dp).height(56.dp),
                    containerColor = if (valid) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (valid) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .38f),
                )
            }
        },
        bottomBar = {
            if (inPicker) Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                PillTabBar(Modifier.weight(1f))   // optional scope filter, e.g. "Open | Done"
                FilledIconButton(
                    onClick = ::submit, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(16.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer),
                ) { Icon(Icons.Rounded.Check, "Create", Modifier.size(28.dp)) }
            }
        },
    ) { pad ->
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally { it * dir } + fadeIn()) togetherWith (slideOutHorizontally { -it * dir } + fadeOut())
            },
            modifier = Modifier.padding(top = pad.calculateTopPadding()), label = "step",
        ) { s ->
            if (s == 0) CollectionForm(draft, { draft = it }, cropOpen, { cropOpen = it })
            else ItemPickerPane(selected, Modifier.fillMaxSize().imePadding(), PaddingValues(top = 8.dp, bottom = 120.dp))
        }
    }
}
```

**Porting notes:** The edit variant (`EditPlaylistContent`) is the same scaffold without step 1. Its initial cover tab is inferred: Image if a URI exists, Icon if a colour or icon exists, else Auto. Its FAB says "Save". Keep the "only the selected tab's values are saved" rule; it keeps stale image data from lingering under an icon cover. For a to-do app, step 1 would be "add existing tasks". Drop it entirely if collections start empty.

### CollectionForm (preview, name, mode, cover tabs)

**Source:** `CreatePlaylistScreen.kt:918` (`PlaylistFormContent`), lines 1029-1220 (preview), 1220-1310 (fields)
**Use for:** the body of step 0: a preview that reflects every choice live, then the inputs below it in a scroll.

**Anatomy:**
```
 +---------------------------------------------+
 |             +-------------+                 |  preview box: fillMaxWidth x 240,
 |             |             |                 |  centered 180 dp cover,
 |             |   [icon]    |                 |  AnimatedContent(tab) crossfade 220 ms
 |             +-------------+                 |
 |          Auto-generated collage             |  (Auto tab caption, bodySmall)
 |  ( Name                                 )   |  OutlinedTextField, filled, no border
 |  [ (v) Manual        |        Smart     ]   |  ConnectedToggleButtonRow
 |  Smart rule                                 |  (Smart only, AnimatedVisibility)
 |  (Top played) (Recently added) (...)        |  FilterChip FlowRow
 |  Picks the 50 most played songs.            |  rule subtitle, bodySmall
 |  [ (v) Default |  Image  |   Icon       ]   |  ConnectedToggleButtonRow
 |  ...Icon tab options (colour/icon/shape)    |  AnimatedVisibility(tab == Icon)
 |  (100 dp spacer for FAB clearance)          |
 +---------------------------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Root | `Column(fillMaxSize, imePadding)`; preview on top (fixed), inputs in `Column(weight 1f, verticalScroll, CenterHorizontally, spacedBy 4)` |
| Preview wrapper | `AnimatedContent(tab, fadeIn(tween(220)) togetherWith fadeOut(tween(220)))`, `padding(top = 8, bottom = 4)`; inner `Box(fillMaxWidth, height 240, Center)` |
| Auto tab preview | 180 dp `RoundedCornerShape(32)` `surfaceContainerHighest`; 80 dp `GridView` icon at `onSurfaceVariant @ 0.5`; 16 dp gap; caption `bodySmall onSurfaceVariant` |
| Image tab, empty | Same 180 dp box, clickable, opens the picker; 56 dp `AddPhotoAlternate` in `primary`; 12 dp gap; "Pick image" `titleSmall` |
| Image tab, set | 180 dp box with a read-only `ImageCropView` (`enabled = false`, same scale/pan); 12 dp gap; a row of two equal 40 dp-high buttons, `spacedBy 8`, `padding(h = 16)`, content padding h16 v8: `FilledTonalButton` "Change" (18 dp `AddPhotoAlternate`) and `Button` in `error` / `onError` "Remove" (18 dp `Delete`); labels `labelLarge`, 1 line, ellipsis |
| Icon tab preview | `AnimatedContent(shapeType, fadeIn(300) + scaleIn(0.8f) togetherWith fadeOut(300) + scaleOut(0.8f))`; a 180 dp box clipped to the chosen shape, background = the chosen colour (fallback `primaryContainer`); 80 dp icon tinted with the readable content colour for that background (fallback `onPrimaryContainer`) |
| Shape transforms | Pill: the box is `graphicsLayer(rotationZ = 45f)` and the icon counter-rotates by -45. Star: `graphicsLayer(scaleX = scaleY = starScale)` |
| Name field | `OutlinedTextField(singleLine, label, placeholder, shape = RoundedCornerShape(16))`, `fillMaxWidth().padding(horizontal = 22.dp)`; containers all `surfaceContainerHigh`; focused and unfocused border `Transparent`; then an 8 dp spacer |
| Mode row | `ConnectedToggleButtonRow(["Manual", "Smart"])`, `padding(h = 22)`; can be hidden (`showCreationModeSelector = false` in edit) |
| Smart rule block | `AnimatedVisibility(mode == Smart)`; `Column(padding h22 v6, spacedBy 8)`: label `titleSmall onSurfaceVariant`; `FlowRow(spacedBy 8, 8)` of `FilterChip(shape = CircleShape)`, one per rule; then the selected rule's description in `bodySmall onSurfaceVariant` |
| Cover tab row | `ConnectedToggleButtonRow(["Default", "Image", "Icon"])`, `padding(h = 22)` |
| Bottom spacer | 100 dp (clears the FAB) |
| Image pick | `rememberLauncherForActivityResult(GetContent())`, launched with `"image/*"`; on result: set URI, reset scale to 1 and pan to 0, and open crop. The bitmap is decoded off the URI with a software (non-hardware) bitmap so it can be drawn and cropped |

**States & motion:** Every change rebuilds the preview immediately. Tab changes crossfade over 220 ms. Shape changes scale-and-fade over 300 ms. The smart block and the Icon options expand and collapse with default `AnimatedVisibility` (expandVertically + fade).

**Compose recipe:**
```kotlin
@Composable
fun CollectionForm(
    draft: CollectionDraft,
    onDraft: (CollectionDraft) -> Unit,
    cropOpen: Boolean,
    onCropOpen: (Boolean) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { onDraft(draft.copy(imageUri = uri, cropScale = 1f, cropPan = Offset.Zero)); onCropOpen(true) }
    }
    val bitmap = rememberDecodedBitmap(draft.imageUri)   // software bitmap or null

    if (cropOpen) { CropSubScreen(bitmap, draft, onDraft, onDone = { onCropOpen(false) }); return }

    Column(Modifier.fillMaxSize().imePadding()) {
        AnimatedContent(
            targetState = draft.tab,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), label = "preview",
        ) { tab ->
            Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                when (tab) {
                    CoverTab.Auto -> AutoCoverPreview()
                    CoverTab.Image -> ImageCoverPreview(bitmap, draft, onPick = { picker.launch("image/*") },
                        onRemove = { onDraft(draft.copy(imageUri = null)) })
                    CoverTab.Icon -> ShapedIconPreview(draft)
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
            )
            OutlinedTextField(
                value = draft.name, onValueChange = { onDraft(draft.copy(name = it)) },
                label = { Text("List name") }, placeholder = { Text("e.g. Groceries") },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(8.dp))
            ConnectedToggleButtonRow(persistentListOf("Manual", "Smart"), draft.mode.ordinal,
                { onDraft(draft.copy(mode = CreateMode.entries[it])) }, Modifier.fillMaxWidth().padding(horizontal = 22.dp))
            AnimatedVisibility(draft.mode == CreateMode.Smart) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Smart rule", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmartRule.entries.forEach { r ->
                            FilterChip(draft.rule == r, { onDraft(draft.copy(rule = r)) }, { Text(r.title) }, shape = CircleShape)
                        }
                    }
                    Text(draft.rule.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ConnectedToggleButtonRow(persistentListOf("Default", "Image", "Icon"), draft.tab.ordinal,
                { onDraft(draft.copy(tab = CoverTab.entries[it])) }, Modifier.fillMaxWidth().padding(horizontal = 22.dp))
            AnimatedVisibility(draft.tab == CoverTab.Icon) { IconCoverOptions(draft, onDraft) }
            Spacer(Modifier.height(100.dp))
        }
    }
}
```

**Porting notes:** For a to-do app the smart rules become "Due today", "Overdue", "High priority" or "Tagged #x", and the description line explains each one. The source uses separate state variables and lambdas per field; a single immutable `draft` data class, as above, is easier to port and to restore for the edit variant.

### CoverColorIconShapePicker

**Source:** `CreatePlaylistScreen.kt:1305-1490` (Icon tab options), `getIconByName` at 1500, `ShapeParameterCard` at 1516, `ThickSlider` at 1564
**Use for:** letting the user style a collection with a background colour, a symbol and a shape (with tunable parameters for the smooth rectangle and the star).

**Anatomy:**
```
 Background colour                                     titleSmall onSurfaceVariant, start 22
 [##] [##] [##] [##] [##] [##] [##] [##] [##] [##]     52 dp swatches, FlowRow 12/12, h18
   selected:  rounded 12 square with a 3 dp ring in the same colour, inner 42 dp fill
 Icon                                                   titleSmall
 [ ♪ ] [ ◎ ] [ ◉ ] [ mic ] ...                         52 dp tiles; selected = primaryContainer
 Shape style                                            titleSmall
 ( (●) ) ( [■] ) ( ⬮ ) ( ✱ )                           LazyRow; each 50 dp glyph in a 12 dp-padded tile
 Shape parameters                                       (SmoothRect or Star only)
 +-------------------------------------------+
 | Corner radius                        20   |         ShapeParameterCard
 | ==========|------------------------------ |         ThickSlider: 8 dp track, 6x18 thumb
 +-------------------------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Wrapper | `AnimatedVisibility(tab == Icon)`; `Column(padding(top = 14), spacedBy 16)` |
| Section label | `titleSmall`, `onSurfaceVariant`, `padding(start = 22)` |
| Colour palette | 10 theme roles, as ARGB: `primary`, `primaryContainer`, `secondary`, `secondaryContainer`, `tertiary`, `tertiaryContainer`, `error`, `errorContainer`, `surfaceContainerHigh`, `inverseSurface`; default `primaryContainer` |
| Colour grid | `FlowRow(spacedBy 12 / 12)`, `padding(h = 18)` |
| Colour swatch | Outer 52 dp, corner animated 24 to 12 dp (`animateDpAsState`). Selected: outer filled with the colour plus a 3 dp border in the same colour; inner box 42 dp with an 8 dp corner. Unselected: outer transparent; inner 48 dp with the same corner as the outer (24 = circle). The inner box is the click target |
| Icon set | 8 named icons (the source uses music, headphones, album, mic, speaker, favourite, piano, queue). Stored **by name** and resolved with a `when` (`getIconByName`), falling back to a default |
| Icon tile | 52 dp, corner animated 24 to 12 dp; background `primaryContainer` when selected else `surfaceContainer`; icon tint `onPrimaryContainer` / `onSurface`; default 24 dp icon |
| Shape row | `LazyRow(fillMaxWidth, padding(v = 8), spacedBy 2, contentPadding h16)`; each tile `padding(2)`, a 2 dp spacer on both sides, corner animated 24 to 12, background `primaryContainer` / `surfaceContainer`, inner `padding(12)`; glyph 50 dp filled `primary` (selected) or `onSurfaceVariant` |
| Shape types | `Circle` = `CircleShape`; `SmoothRect` = `AbsoluteSmoothCornerShape(radius, smoothness)` on all corners (glyph: 12 dp, 60); `RotatedPill` = a `GenericShape` round-rect 75% of the width, centred, fully rounded, then rotated 45 degrees; `Star` = `RoundedStarShape(sides, curve, rotation)` (glyph: 5, 0.15, 0) |
| SmoothRect params | `AnimatedVisibility`; `Column(padding h22 v8, spacedBy 16)`; "Shape parameters" label; Corner radius 0..50 (default 20, shows an integer); Smoothness 0..100 (default 60, shows "N%") |
| Star params | Sides 3..20, `steps = 17` (default 5); Curve 0..0.5 (default 0.15, "%.2f"); Rotation 0..360 (default 0, "N°"); Scale 0.5..1.5 (default 1, "%.1fx") |
| ShapeParameterCard | `Card(fillMaxWidth, RoundedCornerShape(16), containerColor = surfaceContainerLow)`; `Column(padding 16, spacedBy 8)`; header row SpaceBetween: title `labelMedium onSurfaceVariant` and value `labelLarge onSurface Bold`; then `ThickSlider` |
| ThickSlider | `Slider(state = rememberSyncedSliderState(value, steps, range))`; colours thumb and active `primary`, inactive `surfaceContainerHighest`; custom thumb `Box(6 x 18 dp, primary, CircleShape)`; track `SliderDefaults.Track(height 8.dp, thumbTrackGapSize = 0.dp, trackInsideCornerSize = 4.dp, drawStopIndicator = null)` |
| Content colour on custom bg | Pick on-colour by matching the ARGB to a scheme role (`primary` to `onPrimary`, and so on); for unknown colours choose black or white by luminance |

**States & motion:** Selection animates the corner from round (24) to squarer (12), which is the main selected cue along with the fill change. The preview above updates with a 300 ms scale-and-fade when the shape changes. Slider changes apply live with no animation.

**Compose recipe:**
```kotlin
@Composable
fun ColorSwatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val corner by animateDpAsState(if (selected) 12.dp else 24.dp, label = "corner")
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(corner))
            .background(if (selected) color else Color.Transparent)
            .border(if (selected) 3.dp else 0.dp, if (selected) color else Color.Transparent, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(if (selected) 42.dp else 48.dp)
                .clip(RoundedCornerShape(if (selected) 8.dp else corner))
                .background(color).clickable(onClick = onClick),
        )
    }
}

@Composable
fun SelectableTile(selected: Boolean, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val corner by animateDpAsState(if (selected) 12.dp else 24.dp, label = "corner")
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(corner))
            .background(if (selected) cs.primaryContainer else cs.surfaceContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center, content = content,
    )
}

@Composable
fun ShapeParameterCard(
    title: String, value: Float, range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit, format: (Float) -> String, steps: Int = 0,
) {
    Card(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(format(value), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            Slider(
                state = rememberSyncedSliderState(value, steps, range),   // keeps a SliderState in sync with `value`
                onValueChange = onChange,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
                thumb = { Box(Modifier.size(6.dp, 18.dp).background(MaterialTheme.colorScheme.primary, CircleShape)) },
                track = { s ->
                    SliderDefaults.Track(s, Modifier.height(8.dp), thumbTrackGapSize = 0.dp,
                        trackInsideCornerSize = 4.dp, drawStopIndicator = null)
                },
            )
        }
    }
}

fun coverShape(d: CollectionDraft): Shape = when (d.shape) {
    CoverShape.Circle -> CircleShape
    CoverShape.SmoothRect -> AbsoluteSmoothCornerShape(d.radius.dp, d.smoothness.toInt())
    CoverShape.Pill -> GenericShape { size, _ ->   // draw rotated 45 degrees with graphicsLayer
        val w = size.width * 0.75f; val x = (size.width - w) / 2
        addRoundRect(RoundRect(x, 0f, x + w, size.height, CornerRadius(w / 2, w / 2)))
    }
    CoverShape.Star -> RoundedStarShape(d.sides, d.curve.toDouble(), d.rotation)   // then scale by d.starScale
}
```

**Porting notes:** Store colour as ARGB plus a stable icon **name** and shape parameters as four nullable floats, as the source does. That makes it easy to rebuild the cover anywhere; see `PlaylistCover` in the lists file. For a to-do app, offer task-flavoured icons (check, list, star, home, work, cart, book, flag). Because the colours are taken from the live theme, a saved cover keeps its ARGB even if the theme later changes. If you want covers to follow the theme, store the role name instead.

### ImageCropSubScreen and ImageCropView

**Source:** `CreatePlaylistScreen.kt:958-1023`, `presentation/components/ImageCropView.kt:27`
**Use for:** letting the user pan and zoom an image inside a square frame and saving only the transform (scale plus normalized pan), not a cropped file.

**Anatomy:**
```
 +--------------------------------------------+  Box padding 16, RoundedCornerShape(24), surface
 |               Adjust cover                 |  headlineSmall, center, top 32
 |   Pinch to zoom and drag to reposition     |  bodySmall onSurfaceVariant
 |                                            |
 |   +------------------------------------+   |  square, padding 16, RoundedCornerShape(32)
 |   |   image (pan / pinch-zoom 1x..5x)  |   |  black background
 |   +------------------------------------+   |
 |                                            |
 |                              ( (v) Done )  |  Button, CircleShape, 56 high, padding 24, End
 +--------------------------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Frame | `Box(fillMaxSize, padding 16, clip RoundedCornerShape(24), background surface)`; replaces the form while open (the form function returns early) |
| Texts | Title `headlineSmall` centred, `padding(h = 24)`, after a 32 dp spacer; 8 dp; hint `bodySmall onSurfaceVariant` centred, `padding(h = 32)` |
| Crop area | Between two `weight(1f)` spacers; `fillMaxWidth().aspectRatio(1f).padding(16).clip(RoundedCornerShape(32))` |
| Done | `Button(shape = CircleShape, height 56, padding 24, align End)`; `Check` + 8 dp + "Done"; closes crop (the values are already live) |
| Loading | Bitmap not ready: `ContainedLoadingIndicator` centred |
| Crop view base fit | Image sized to **cover** the square: if the bitmap is wider than the viewport, base height = viewport height; otherwise base width = viewport width |
| Gestures | `detectTransformGestures`; scale = `(scale * zoom).coerceIn(1f, 5f)`; max pan per axis = `max(0, (base * scale - viewport) / 2)`; pan clamped to it |
| Stored pan | Normalized by the viewport size (`panPx / viewport`), so it replays at any preview size |
| Rendering | `BoxWithConstraints(aspectRatio 1, clipToBounds, background Black)`; `Image(requiredSize(baseW, baseH), ContentScale.Fit)` with `graphicsLayer(scaleX/Y = scale, translationX/Y = pan * viewport)` |
| Read-only use | Same composable with `enabled = false` draws the saved transform in the 180 dp preview and in list covers |

**Compose recipe:**
```kotlin
@Composable
fun ImageCropView(
    bitmap: ImageBitmap,
    scale: Float,
    pan: Offset,                       // normalized: fraction of the viewport
    enabled: Boolean,
    onChange: (Float, Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val s by rememberUpdatedState(scale); val p by rememberUpdatedState(pan); val cb by rememberUpdatedState(onChange)
    BoxWithConstraints(modifier.aspectRatio(1f).clipToBounds().background(Color.Black), contentAlignment = Alignment.Center) {
        val vw = constraints.maxWidth.toFloat(); val vh = constraints.maxHeight.toFloat()
        val ratio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
        val (bw, bh) = if (ratio > vw / vh) vh * ratio to vh else vw to vw / ratio   // cover fit
        Box(
            Modifier.fillMaxSize().then(
                if (!enabled) Modifier else Modifier.pointerInput(bw, bh, vw, vh) {
                    detectTransformGestures { _, d, zoom, _ ->
                        val ns = (s * zoom).coerceIn(1f, 5f)
                        val mx = max(0f, (bw * ns - vw) / 2); val my = max(0f, (bh * ns - vh) / 2)
                        val nx = (p.x * vw + d.x).coerceIn(-mx, mx); val ny = (p.y * vh + d.y).coerceIn(-my, my)
                        cb(ns, Offset(nx / vw, ny / vh))
                    }
                },
            ),
        ) {
            Image(
                bitmap, null, contentScale = ContentScale.Fit,
                modifier = Modifier.requiredSize(with(density) { bw.toDp() }, with(density) { bh.toDp() })
                    .align(Alignment.Center)
                    .graphicsLayer { scaleX = scale; scaleY = scale; translationX = pan.x * vw; translationY = pan.y * vh },
            )
        }
    }
}

@Composable
fun CropSubScreen(bitmap: ImageBitmap?, draft: CollectionDraft, onDraft: (CollectionDraft) -> Unit, onDone: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(16.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface)) {
        if (bitmap == null) { ContainedLoadingIndicator(Modifier.align(Alignment.Center)); return@Box }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(32.dp))
            Text("Adjust cover", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Pinch to zoom, drag to move", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().aspectRatio(1f).padding(16.dp).clip(RoundedCornerShape(32.dp))) {
                ImageCropView(bitmap, draft.cropScale, draft.cropPan, enabled = true,
                    onChange = { sc, pn -> onDraft(draft.copy(cropScale = sc, cropPan = pn)) }, modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.weight(1f))
            Button(onDone, Modifier.align(Alignment.End).padding(24.dp).height(56.dp), shape = CircleShape) {
                Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(8.dp)); Text("Done")
            }
        }
    }
}
```

**Porting notes:** Saving the transform instead of a cropped bitmap keeps the original image and lets the user re-crop later. Persist the URI with `takePersistableUriPermission` (or copy the file into app storage). Otherwise a `GetContent` URI may stop working after a restart.

### ItemPickerPane

**Source:** `presentation/components/SongPickerBottomSheet.kt:288` (`SongPickerSelectionPane`), `SongPickerSearchField` at 435, `SongPickerRow` at 604
**Use for:** multi-selecting existing items for a new collection, inline as step 2 (the same pane is also used inside a bottom sheet; see `FullHeightPickerSheet` in the controls file).

**Anatomy:**
```
 ( [q]  Search                            (x) )   OutlinedTextField, CircleShape, h16 v8
 ( <3 Favourites )                                FilterChip row, padding h20 v4
 +----------------------------------------------+
 | [v] (o)  Title                               |  row: CircleShape, surfaceContainerLowest,
 |          Subtitle                            |  padding h10 v8; 36 dp thumb; 16 dp gap
 +----------------------------------------------+
 | [ ] (o)  Title ...                           |  LazyColumn spacedBy 8, padding h14
                                       |         scrollbar on the end edge
```

**Specs:**

| Part | Value |
|---|---|
| Selection state | `MutableMap<String, Boolean>` owned by the screen (`mutableStateMapOf`), so the selection survives step changes and filter changes; the selected ids are `filterValues { it }.keys` |
| Search field | `OutlinedTextField(singleLine, shape = CircleShape)`, `fillMaxWidth().padding(h = 16, v = 8)`; containers `surfaceContainerHigh`; all indicator colours transparent; leading `Search`; trailing clear `IconButton` only when the query is not empty |
| Filter row | `Row(padding h20 v4, spacedBy 8)`; one `FilterChip`, "Favourites": shape smooth 12 when selected, else a smooth pill; no border; container `surfaceContainerHigh` / selected `primaryContainer`; label `RoundedSans`, Bold when selected, else Medium; leading heart filled or outlined at `FilterChipDefaults.IconSize` |
| Source switch | Query not blank: search results (async; null means loading). Favourites: the paged favourites. Else: the paged list. A scope filter (from the bottom bar tabs) applies to all three |
| List | `Box(padding h14)`, `LazyColumn(spacedBy 8)` with stable keys and contentType; padding from the caller (top 8, bottom 120 in the create screen); end padding animates to 12 dp when a scrollbar is shown |
| Row | `Row(fillMaxWidth, clip CircleShape, clickable toggles, background surfaceContainerLowest CircleShape, padding h10 v8, CenterVertically)`; `Checkbox`; 36 dp thumbnail on a `surfaceVariant` circle (smooth-60 corner shape); 16 dp; title (1 line, ellipsis) over subtitle `bodySmall` |
| Placeholder row | Same frame; 24 dp checkbox block, 36 dp thumbnail block, then 14 dp and 12 dp text bars |
| Paging footer | Append loading: `LoadingIndicator` centred with 16 dp vertical padding. Append error: a "Load more" `Button` that calls retry |
| Empty | `EmptyState`-style column (56 dp icon tile, title, subtitle) in place of the list |

**Compose recipe:**
```kotlin
@Composable
fun ItemPickerPane(
    selected: MutableMap<String, Boolean>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(top = 8.dp, bottom = 120.dp),
    items: (query: String, favouritesOnly: Boolean) -> List<PickItem>,   // or a paging flow
) {
    var query by remember { mutableStateOf("") }
    var favs by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true, shape = CircleShape,
            label = { Text("Search") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Filled.Clear, "Clear") } },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = cs.surfaceContainerHigh, unfocusedContainerColor = cs.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
            SmoothFilterChip(selected = favs, onClick = { favs = !favs }, label = "Starred")
        }
        val list = remember(query, favs) { items(query, favs) }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 14.dp),
            contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.id }) { item ->
                val checked = selected[item.id] == true
                Row(
                    Modifier.fillMaxWidth().clip(CircleShape)
                        .clickable { selected[item.id] = !checked }
                        .background(cs.surfaceContainerLowest, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked, { selected[item.id] = it })
                    Box(Modifier.size(36.dp).background(cs.surfaceVariant, CircleShape)) { item.Thumbnail() }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
```

**Porting notes:** In a to-do app, the thumbnail becomes a priority dot or a project-colour circle, and the subtitle becomes the due date. Keep the selection map outside the pane so the bottom bar's confirm button and scope tabs can read it.

---

## 10. Theme/palette picker screen

A screen for choosing how a colour scheme is generated from a seed. It shows four style swatches (Tonal spot, Vibrant, Expressive, Fruit salad), a skeleton mock-up of a real screen painted with the candidate scheme, a description pill, and a stepped "accuracy" slider. Changes are **pending** until Apply is pressed. The whole screen (background, header, cards) recolours live with the pending choice, so the user previews the result on the picker itself.

Source overview: `presentation/screens/PaletteStyleSettingsScreen.kt` (screen at 79, `PaletteStyleHeader` at 279, `MiniFullPlayerSkeletonPreview` at 337, `PaletteSwatchSquare` at 537, `PaletteAccuracySlider` at 620, label/description/summary helpers at 723-753). Scheme generation (`generateColorSchemeFromSeed`, style definitions, accuracy) is in `foundations/dynamic-color-from-content.md`.

### PalettePickerScreen (scaffold and pending/apply model)

**Source:** `PaletteStyleSettingsScreen.kt:79`
**Use for:** any "pick a theme style" or "pick an accent" settings page where the effect should be previewed before it is committed.

**Anatomy:**
```
 +---------------------------------------------+  Scaffold(containerColor = preview.background)
 | (X)  Colours                     ( Apply )  |  PaletteStyleHeader (status bar padded)
 |                                             |
 |        +-------------------------+          |  SkeletonScreenPreview (centred, 50% width)
 |        |  skeleton of a screen   |          |
 |        +-------------------------+          |
 | +-----------------------------------------+ |  Surface(surfaceContainer, RoundedCornerShape(34))
 | | Palette style                           | |  titleLarge SemiBold
 | | How colours are built from the seed     | |  bodyMedium onSurfaceVariant
 | | [##] [##] [##] [##]                     | |  4 PaletteSwatch, weight 1, spacedBy 12
 | | Vibrant                                 | |  titleMedium Medium
 | | ( Bold, saturated colours from ... )    | |  pill: tertiaryContainer, CircleShape
 | | Colour accuracy               (Precise 9)| |  PaletteAccuracySlider
 | | ===o===|===|===|===|===|===|            | |
 | | Current                  More accurate  | |
 | +-----------------------------------------+ |
 |  (bottom spacer: nav inset + mini player)   |
 +---------------------------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Seed | The current content's scheme `primary` (the first one seen for this content is frozen, so the swatches do not shift while you play with options); falls back to the app scheme's `primary` when there is no content |
| Per-style schemes | `remember(seed, isDark) { Style.entries.associateWith { generateColorSchemeFromSeed(seed, it).pick(isDark) } }`; these colour the four swatches |
| Pending state | `pendingStyle` and `pendingAccuracy`, initialised from saved settings and re-synced by `LaunchedEffect` when the saved values change |
| Preview scheme | If pending equals applied: the live scheme. Otherwise an async preview generated from the actual source image with the pending style and accuracy (`LaunchedEffect` keyed on both). Fallback: `styleSchemes[pendingStyle]`, then the base scheme |
| `hasPendingChanges` | `pendingStyle != saved.style \|\| pendingAccuracy != saved.accuracy`; this enables Apply |
| Apply | Writes both values in one call; the saved values then match pending, so Apply disables itself |
| Scaffold | `containerColor = preview.background`; every colour on the page comes from `previewScheme`, not `MaterialTheme` |
| Body | `Column(fillMaxSize, padding(inner), padding(h = 16), verticalScroll, spacedBy 8)` |
| Preview | `SkeletonScreenPreview(fillMaxWidth, padding(v = 2))` |
| Options card | `Surface(color = surfaceContainer, shape = RoundedCornerShape(34), fillMaxWidth)`; `Column(padding h18 v20, spacedBy 12)` |
| Heading / subtitle | `titleLarge` SemiBold `onSurface`; `bodyMedium onSurfaceVariant` |
| Swatch row | `Row(fillMaxWidth, padding(top = 4), spacedBy 12)`; four `PaletteSwatch(weight 1f)` |
| Style label | 4 dp spacer, then `titleMedium` Medium `onSurface` |
| Description pill | `Box(fillMaxWidth, background(tertiaryContainer, CircleShape))`; text `bodyMedium onTertiaryContainer`, `padding(8).padding(start = 4)` |
| Accuracy | 2 dp spacer, then `PaletteAccuracySlider` |
| Bottom spacer | nav bar inset + (mini player height + 12 dp if a mini player is showing, else 16 dp) |

**States & motion:** The swatch shape animates on selection (below). The page recolours when the preview scheme changes. To make that smooth, wrap `previewScheme` in an animated scheme (see "Animated transitions between schemes" in the dynamic colour foundations); the source swaps instantly.

**Compose recipe:**
```kotlin
enum class PaletteStyle { TonalSpot, Vibrant, Expressive, FruitSalad }

@Composable
fun PalettePickerScreen(
    seed: Color,
    saved: PaletteSettings,                                    // style + accuracy (0..10)
    previewFor: suspend (PaletteStyle, Int) -> ColorScheme?,   // optional, e.g. re-extract from an image
    onApply: (PaletteStyle, Int) -> Unit,
    onBack: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val styleSchemes = remember(seed, dark) {
        PaletteStyle.entries.associateWith { generateColorSchemeFromSeed(seed, it).let { p -> if (dark) p.dark else p.light } }
    }
    var style by remember(saved.style) { mutableStateOf(saved.style) }
    var accuracy by remember(saved.accuracy) { mutableIntStateOf(saved.accuracy) }
    var asyncPreview by remember { mutableStateOf<ColorScheme?>(null) }
    LaunchedEffect(style, accuracy) { asyncPreview = previewFor(style, accuracy) }

    val scheme = asyncPreview ?: styleSchemes.getValue(style)
    val dirty = style != saved.style || accuracy != saved.accuracy

    Scaffold(
        containerColor = scheme.background,
        topBar = { PalettePickerHeader(scheme, onBack, onApply = { onApply(style, accuracy) }, applyEnabled = dirty) },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SkeletonScreenPreview(scheme, Modifier.fillMaxWidth().padding(vertical = 2.dp))
            Surface(color = scheme.surfaceContainer, shape = RoundedCornerShape(34.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Palette style", style = MaterialTheme.typography.titleLarge, color = scheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text("How colours are built from your accent", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PaletteStyle.entries.forEach { s ->
                            PaletteSwatch(styleSchemes.getValue(s), selected = s == style, onClick = { style = s }, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(style.label, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, fontWeight = FontWeight.Medium)
                    Box(Modifier.fillMaxWidth().background(scheme.tertiaryContainer, CircleShape)) {
                        Text(style.description, Modifier.padding(8.dp).padding(start = 4.dp),
                            style = MaterialTheme.typography.bodyMedium, color = scheme.onTertiaryContainer)
                    }
                    Spacer(Modifier.height(2.dp))
                    SteppedAccuracySlider(scheme, accuracy, onValueChange = { accuracy = it })
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}
```

**Porting notes:** For a to-do app with a user-picked accent colour (not image-derived), drop `previewFor` and the accuracy slider. Keep the style swatches and the skeleton. Add a row of seed colours above the swatches (re-use `ColorSwatch` from section 9) so both the seed and the style are pending until Apply. Painting the whole page with the candidate scheme is what makes this pattern feel good; keep that.

### PalettePickerHeader

**Source:** `PaletteStyleSettingsScreen.kt:279` (`PaletteStyleHeader`)
**Use for:** a custom top bar with close, a large title and a confirm action that is only enabled when something changed.

**Anatomy:**
```
 (X)  Colours                                   ( Apply )
  ^ FilledIconButton surfaceContainerLow          FilledTonalButton, RoundedCornerShape(22)
       headlineMedium onSurface, weight 1          secondaryContainer; disabled surfaceContainerHigh
```

**Specs:**

| Part | Value |
|---|---|
| Container | `Surface(color = scheme.background)`; `Row(fillMaxWidth, statusBarsPadding, padding(h = 12, v = 8), CenterVertically)` |
| Close | `FilledIconButton` with `filledIconButtonColors(containerColor = surfaceContainerLow, contentColor = onSurface)`, `Icons.Rounded.Close` |
| Gap | 12 dp |
| Title | `headlineMedium`, `onSurface`, `weight(1f)` |
| Apply | `FilledTonalButton(enabled = dirty, shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(h = 20, v = 10))`; colours `secondaryContainer` / `onSecondaryContainer`; disabled `surfaceContainerHigh` / `onSurfaceVariant`; label `titleMedium` |

**Compose recipe:**
```kotlin
@Composable
fun PalettePickerHeader(scheme: ColorScheme, onBack: () -> Unit, onApply: () -> Unit, applyEnabled: Boolean) {
    Surface(color = scheme.background) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(
                onClick = onBack,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = scheme.surfaceContainerLow, contentColor = scheme.onSurface),
            ) { Icon(Icons.Rounded.Close, "Close") }
            Spacer(Modifier.width(12.dp))
            Text("Colours", style = MaterialTheme.typography.headlineMedium, color = scheme.onSurface, modifier = Modifier.weight(1f))
            FilledTonalButton(
                onClick = onApply, enabled = applyEnabled,
                shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer,
                    disabledContainerColor = scheme.surfaceContainerHigh, disabledContentColor = scheme.onSurfaceVariant,
                ),
            ) { Text("Apply", style = MaterialTheme.typography.titleMedium) }
        }
    }
}
```

**Porting notes:** The same header works for any "edit, then apply" settings sub-page (notification schedule, widget layout). Close discards pending changes; if that might surprise the user, show a `ConfirmDialog` when `dirty` is true.

### PaletteSwatch

**Source:** `PaletteStyleSettingsScreen.kt:537` (`PaletteSwatchSquare`)
**Use for:** showing a whole colour scheme as one tappable tile: four quadrants (primary, secondary, tertiary, a surface tone), morphing from a circle to a rounded square with a ring when selected.

**Anatomy:**
```
 unselected (circle)            selected (rounded square + ring)
     .-----.                    +=============+   outer: corner 16, 2 dp primary border,
   / P | S  \                   | +---------+ |          surfaceContainerHighest
  |----+-----|                  | | P  | S  | |   4 dp inner padding
   \ T | Sc /                   | |----+----| |   inner: corner 12, the 2x2 quadrants
     '-----'                    | | T  | Sc | |
                                | +---------+ |
                                +=============+
```

**Specs:**

| Part | Value |
|---|---|
| Size | `BoxWithConstraints(modifier.aspectRatio(1f))`; the width comes from `weight(1f)` in the row; `circleRadius = maxWidth / 2` |
| Animated values (`animateDpAsState`, default spring) | inner corner: circle radius to 12 dp; outer corner: circle radius to 16 dp; outline padding 0 to 4 dp; border width 0 to 2 dp |
| Outer | `Surface(onClick, color = scheme.surfaceContainerHighest, shape = RoundedCornerShape(outer), border = BorderStroke(w, scheme.primary) if w > 0)`, `fillMaxSize` |
| Inner | `Box(padding(outlinePadding))` then `Surface(color = scheme.surface, shape = RoundedCornerShape(inner))` |
| Quadrants | `Column` of two `Row(weight 1)`, each with two `Box(weight 1, fillMaxSize)`: top-left `primary`, top-right `secondary`, bottom-left `tertiary`, bottom-right `surfaceContainerHighest` |
| Colours | Each swatch uses **its own** style's scheme, not the page preview scheme, except that the ring uses its own `primary` |

**States & motion:** Selecting animates all four values at once, so the tile morphs from a circle into an inset, rounded square with a primary ring. The previously selected tile morphs back at the same time.

**Compose recipe:**
```kotlin
@Composable
fun PaletteSwatch(scheme: ColorScheme, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val round = maxWidth / 2
        val inner by animateDpAsState(if (selected) 12.dp else round, label = "inner")
        val outer by animateDpAsState(if (selected) 16.dp else round, label = "outer")
        val inset by animateDpAsState(if (selected) 4.dp else 0.dp, label = "inset")
        val ring by animateDpAsState(if (selected) 2.dp else 0.dp, label = "ring")

        Surface(
            onClick = onClick,
            color = scheme.surfaceContainerHighest,
            shape = RoundedCornerShape(outer),
            border = if (ring > 0.dp) BorderStroke(ring, scheme.primary) else null,
            modifier = Modifier.fillMaxSize().semantics { this.selected = selected },
        ) {
            Box(Modifier.fillMaxSize().padding(inset)) {
                Surface(color = scheme.surface, shape = RoundedCornerShape(inner), modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.weight(1f)) {
                            Box(Modifier.weight(1f).fillMaxSize().background(scheme.primary))
                            Box(Modifier.weight(1f).fillMaxSize().background(scheme.secondary))
                        }
                        Row(Modifier.weight(1f)) {
                            Box(Modifier.weight(1f).fillMaxSize().background(scheme.tertiary))
                            Box(Modifier.weight(1f).fillMaxSize().background(scheme.surfaceContainerHighest))
                        }
                    }
                }
            }
        }
    }
}
```

**Porting notes:** The same tile works for theme presets ("Ocean", "Forest", "Sunset"), each with a precomputed scheme. Add a content description naming the style; the source has none.

### SkeletonScreenPreview

**Source:** `PaletteStyleSettingsScreen.kt:337` (`MiniFullPlayerSkeletonPreview`)
**Use for:** a small, content-free mock-up of a real screen, drawn only with blocks in scheme roles, so the user sees where each role lands without real data.

**Anatomy (all dp values multiplied by 0.7):**
```
        +---------------------------------+   Surface primaryContainer, corner 34,
        | (●)                  (======)   |   width = 0.72 * 0.7 of the parent, padding 14
        | +-----------------------------+ |   top row: 42 circle, 92x42 pill  (onPrimary @ 0.7)
        | |                             | |   art block 190 high, corner 22 (onPrimaryContainer @ 0.1)
        | +-----------------------------+ |
        | ============         (●)        |   title bar 78%x18 (@0.1), sub bar 46%x12 (@0.2); 40 dot (onPrimary @ 0.8)
        | ------------------------------- |   track 6 high (onPrimaryContainer @ 0.2)
        | ===                         === |   two 12% ticks (primary @ 0.35)
        |    (  )      ( ▶ )      (  )     |   3 pills 58x50: onPrimary / primary / onPrimary
        |  [ (primary)(secondary)(tert.) ] |   toggle bar 48 high, surfaceContainerLowest @ 0.7
        +---------------------------------+
```

**Specs:**

| Part | Value |
|---|---|
| Scale | `sizeFactor = 0.7f`; `scaled(dp) = dp * 0.7`; card width `fillMaxWidth(0.72f * 0.7f)`; the card is centred in a `Box` |
| Card | `Surface(color = primaryContainer, shape = RoundedCornerShape(scaled(34)))`; `Column(padding(scaled 14), spacedBy(scaled 10))` |
| Alpha recipe | placeholder `onPrimaryContainer @ 0.1`; secondary placeholder `onPrimaryContainer @ 0.2`; chip `onPrimary @ 0.8`; top-bar buttons `onPrimary @ 0.7`; inactive track `onPrimaryContainer @ 0.2`; toggle bar `surfaceContainerLowest @ 0.7` |
| Rows | As in the anatomy: top bar (SpaceBetween); hero block; text bars plus a round chip; progress track; time ticks (SpaceBetween); 3 control pills (SpaceEvenly, `CircleShape`); toggle bar `padding(h = 16)` holding 3 `weight(1)` 40-high blocks with a scaled 18 corner in `primary`, `secondary` and `tertiary`, `spacedBy(scaled 6)`, inner padding scaled 6 |

**Compose recipe (a to-do screen skeleton, same technique):**
```kotlin
@Composable
fun SkeletonScreenPreview(scheme: ColorScheme, modifier: Modifier = Modifier, factor: Float = 0.7f) {
    fun s(v: Int) = (v * factor).dp
    val ph = scheme.onPrimaryContainer.copy(alpha = 0.1f)
    val ph2 = scheme.onPrimaryContainer.copy(alpha = 0.2f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Surface(color = scheme.primaryContainer, shape = RoundedCornerShape(s(34)), modifier = Modifier.fillMaxWidth(0.72f * factor)) {
            Column(Modifier.padding(s(14)), verticalArrangement = Arrangement.spacedBy(s(10))) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Box(Modifier.size(s(42)).clip(CircleShape).background(scheme.onPrimary.copy(alpha = .7f)))
                    Box(Modifier.size(s(92), s(42)).clip(CircleShape).background(scheme.onPrimary.copy(alpha = .7f)))
                }
                Box(Modifier.fillMaxWidth(0.6f).height(s(24)).clip(RoundedCornerShape(s(6))).background(ph))   // title
                repeat(4) { i ->                                                                                 // task rows
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(s(20)).clip(CircleShape).background(if (i == 0) scheme.primary else ph2))
                        Spacer(Modifier.width(s(10)))
                        Box(Modifier.weight(1f).height(s(14)).clip(RoundedCornerShape(s(6))).background(ph))
                    }
                }
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(scheme.surfaceContainerLowest.copy(alpha = .7f)).padding(s(6)),
                    horizontalArrangement = Arrangement.spacedBy(s(6))) {
                    listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach {
                        Box(Modifier.weight(1f).height(s(40)).clip(RoundedCornerShape(s(18))).background(it))
                    }
                }
                Box(Modifier.align(Alignment.End).size(s(56)).clip(RoundedCornerShape(s(16))).background(scheme.tertiaryContainer))   // FAB
            }
        }
    }
}
```

**Porting notes:** Build the skeleton from the app's real signature screen (for a to-do app, a list with checkboxes and a FAB), and make sure every major role shows up at least once: primary, secondary, tertiary, containers and the surface ladder. Keep it decorative: no click handlers, and set `clearAndSetSemantics {}` so screen readers skip it.

### SteppedAccuracySlider

**Source:** `PaletteStyleSettingsScreen.kt:620` (`PaletteAccuracySlider`), `:745` (`accuracySummaryText`), `data/preferences/AlbumArtColorAccuracy.kt`
**Use for:** an integer setting from 0 to 10 with a live summary badge, tick marks, end captions, and one haptic tick per step.

**Anatomy:**
```
 Colour accuracy                            ( Balanced · 5 )   titleMedium Medium / badge primaryContainer
 Closer to the source image                                    bodyMedium onSurfaceVariant
 ●====●====●====●====●----·----·----·----·----·               M3 Slider, 9 steps (11 stops)
 Current                                     More accurate     bodySmall onSurfaceVariant
```

**Specs:**

| Part | Value |
|---|---|
| Range | MIN 0, MAX 10, `steps = MAX - MIN - 1 = 9`; default 0; values clamped with `coerceIn` |
| Layout | `Column(spacedBy 10)`: header row, slider, caption row |
| Header row | `Row(SpaceBetween, CenterVertically)`: `Column(weight 1, spacedBy 2)` with title `titleMedium` Medium `onSurface` and subtitle `bodyMedium onSurfaceVariant`; 12 dp; badge `Box(background(primaryContainer, CircleShape))` with text `labelLarge` SemiBold `onPrimaryContainer`, `padding(h = 12, v = 8)` |
| Badge text | 0 = "Current"; 1-3 = "Subtle N"; 4-7 = "Balanced N"; 8-10 = "Precise N" |
| Slider | `Slider(state = rememberSyncedSliderState(value, steps = 9, range = 0f..10f))`; colours thumb and active `primary`, inactive `surfaceContainerHighest`, active tick `primary`, inactive tick `onSurfaceVariant @ 0.22` |
| Dispatch | `onValueChange`: round and clamp; if it equals the last dispatched value, ignore it; otherwise `performHapticFeedback(TextHandleMove)` (when haptics are enabled), remember it, then call back. So there is exactly one haptic tick and one update per step |
| Captions | `Row(SpaceBetween)`: start "Current", end "More accurate", `bodySmall onSurfaceVariant` |

**Compose recipe:**
```kotlin
@Composable
fun SteppedAccuracySlider(
    scheme: ColorScheme,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange = 0..10,
    hapticsEnabled: Boolean = true,
) {
    val v = value.coerceIn(range)
    val haptics = LocalHapticFeedback.current
    var last by remember { mutableIntStateOf(v) }
    LaunchedEffect(v) { last = v }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Colour accuracy", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, fontWeight = FontWeight.Medium)
                Text("Closer to the source", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.background(scheme.primaryContainer, CircleShape)) {
                Text(
                    when (v) { 0 -> "Current"; in 1..3 -> "Subtle $v"; in 4..7 -> "Balanced $v"; else -> "Precise $v" },
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Slider(
            state = rememberSyncedSliderState(v.toFloat(), steps = range.last - range.first - 1, range.first.toFloat()..range.last.toFloat()),
            onValueChange = {
                val next = it.roundToInt().coerceIn(range)
                if (next == last) return@Slider
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                last = next
                onValueChange(next)
            },
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary, activeTrackColor = scheme.primary,
                inactiveTrackColor = scheme.surfaceContainerHighest,
                activeTickColor = scheme.primary, inactiveTickColor = scheme.onSurfaceVariant.copy(alpha = 0.22f),
            ),
        )
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("Current", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            Text("More accurate", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}
```

**Porting notes:** `rememberSyncedSliderState` is the app's helper, a `SliderState` that is re-synced whenever the external value changes (see the settings slider rows earlier in this file). The banded badge text ("Subtle / Balanced / Precise") turns a bare number into something meaningful. In a to-do app the same control fits "Reminder lead time" or "Daily goal" settings.

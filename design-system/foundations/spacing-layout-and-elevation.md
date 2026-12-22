# Spacing, layout and elevation

The app uses a 4dp base grid with a few in-between values (6, 10, 14, 18) for optical tuning. Screens are edge-to-edge: content draws under the status and navigation bars and pads itself with window insets.

---

## 1. Spacing scale

Usage counts from the code: `padding(16.dp)` 235, 12dp 140, 8dp 129, 4dp 104, 24dp 62, 10dp 54, 14dp 53, 6dp 50, 20dp 50, 18dp 30, 32dp 17. `Arrangement.spacedBy`: 8dp 137, 12dp 127, 4dp 66, 10dp 66, 6dp 52, 2dp 40, 16dp 38, 14dp 27.

| Token | dp | Typical use |
|---|---|---|
| `xxs` | 2 | gap between segmented list items; icon-to-text inside a tight chip |
| `xs` | 4 | gap between grouped cards, badge offsets, title↔subtitle |
| `s` | 6 | small chip padding, icon/text gap in buttons |
| `m` | 8 | default gap between related items; inner padding of compact rows |
| `m+` | 10 | horizontal list padding (`contentPadding(horizontal = 10.dp)`), row gaps |
| `l` | 12 | gap inside cards; between thumbnail and text; between grid cells |
| `l+` | 14 | card internal padding (14h/10v) |
| `xl` | 16 | **screen horizontal margin**, card padding, gaps between sections' inner blocks |
| `xl+` | 18–20 | hero card padding |
| `xxl` | 24 | between home sections, sheet horizontal padding, dialog padding |
| `xxxl` | 32 | top of empty states, large separations |

### Screen-level rules

| Rule | Value |
|---|---|
| Horizontal screen margin | 16dp (lists of rows sometimes 10–12dp so the row background reaches closer to the edge) |
| Gap between home/dashboard sections | 24dp (section header to content 8–12dp) |
| Gap between items in a segmented list | 2–4dp |
| Gap between grid cells | 8–12dp |
| Card inner padding | 12–16dp (heroes 18–24dp) |
| Bottom content padding | `navBarHeight + miniPlayerHeight + 30dp` so the last item clears the floating bottom chrome |
| Sheet horizontal padding | 16–24dp; bottom = `navigationBars` inset + 16–24dp |

---

## 2. Component sizes

### Icons

| Size | Use |
|---|---|
| 16dp | inline metadata icons, chip leading icons |
| 18dp | small buttons, trailing icons in rows (most common: 65 uses) |
| 20dp | buttons with label, settings row icons |
| 24dp | standard icon button / navigation / top bar icons |
| 28–32dp | hero action icons, play icon in mini bar |
| 36–48dp | empty-state hero icons inside a 72–120dp shaped badge |

### Touch targets and containers

| Element | Size |
|---|---|
| Icon button | 40–48dp (min touch target 48dp) |
| Small icon button (in rows) | 36dp |
| List row thumbnail | 48–56dp square |
| List row height | 64–72dp (two lines + 8–10dp vertical padding) |
| Avatar (list) | 40–48dp; (hero) 120–200dp |
| Chip / pill button height | 32–40dp |
| Primary pill button | 48–56dp tall |
| FAB | 56dp (large hero play: 64–80dp) |
| Top bar (collapsed) | 64dp + status bar inset |
| Top bar (expanded, large title) | ~150–200dp |
| Mini player | **64dp** tall, 8dp gap above the nav bar |
| Bottom navigation bar | **90dp** content height (+ navigation inset) |
| Grid card min width | `GridCells.Adaptive(minSize = 140–150.dp)` or `Fixed(2/3)` by user setting |

Text-field and button heights follow M3 defaults (56dp fields, 40dp buttons) unless noted in the component docs.

---

## 3. Edge-to-edge and insets

```kotlin
// Activity
enableEdgeToEdge()
WindowCompat.setDecorFitsSystemWindows(window, false)

// Theme: transparent bars, icon color from background luminance (> 0.55 → dark icons)
window.statusBarColor = Color.TRANSPARENT
window.navigationBarColor = Color.TRANSPARENT
if (Build.VERSION.SDK_INT >= 29) {
    window.isStatusBarContrastEnforced = false
    window.isNavigationBarContrastEnforced = false
}
```

- Top bars pad with `WindowInsets.statusBars`.
- Lists add bottom padding for the floating chrome (section 1), not a Scaffold `bottomBar`.
- Bottom sheets and the nav bar pad with `WindowInsets.navigationBars`.
- Full-screen art (player, detail hero) draws behind the status bar; a top gradient scrim keeps icons readable.

## 4. Responsive behavior

The app is phone-first with a few adaptations:

| Condition | Change |
|---|---|
| Landscape | player switches to a two-pane layout (art left, controls right); a navigation rail can replace the bottom bar |
| `maxWidth < 360dp` | compact variants: smaller paddings, smaller fonts in stat tiles and chips (`compact` flag) |
| Grids | `GridCells.Adaptive(140–150.dp)` or a user-chosen fixed column count |
| Interface scale setting | 90/100/110/120% multiplies density (see typography.md) |

Use `BoxWithConstraints` for the compact checks; the app doesn't use `WindowSizeClass` widely.

---

## 5. Elevation

Depth comes from **tonal color steps**, not shadows (see color.md §4). Values used: `tonalElevation` 2dp (18×), 6dp (17×), 0dp (11×), 8dp (7×), 4dp; `shadowElevation` 0/2/4/6/8dp.

| Layer | Container | tonal | shadow |
|---|---|---|---|
| Screen | `surface` | 0 | 0 |
| Card in content | `surfaceContainer*` | 0–2dp | 0 |
| Selected card | `primaryContainer` | 0 | 0 |
| Bottom sheet | `surfaceContainerLow` | 0–2dp | 0 (scrim behind) |
| Floating mini player / bottom nav | `surfaceContainer(High)` or palette color | 2–6dp | 4–8dp |
| FAB / floating action bar | `primaryContainer` | 6dp | 6dp |
| Item being dragged | its container | +4dp | 6–8dp, plus scale 1.02–1.04 |
| Dialog | `surfaceContainerHigh` | 6dp (M3) | M3 default |
| Dropdown menu | `surfaceContainerHigh` | 3–6dp | 2–4dp |

---

## 6. Layout skeleton of a typical screen

```
┌──────────────────────────────────────┐  ← status bar inset (content draws under it)
│  Large title (collapsing)        ⋮   │  top bar, 64dp collapsed, surface → surfaceContainer when scrolled
├──────────────────────────────────────┤
│  [chip] [chip] [chip]   sort ▾       │  filter/sort row, 16dp margins, 8dp gaps
│ ╭──────────────────────────────────╮ │
│ │ ▢  Title                     ⋮   │ │  segmented list, 2–4dp gaps, 24/8 corners
│ ╰──────────────────────────────────╯ │
│ ╭──────────────────────────────────╮ │
│ │ ▢  Title                     ⋮   │ │
│ ╰──────────────────────────────────╯ │
│              …                       │
│ ╭──────────────────────────────────╮ │  ← floating mini player (64dp), 8dp above nav bar
│ │ ▢  Now doing…          ▶  ⏭      │ │
│ ╰──────────────────────────────────╯ │
│  ⌂ Home     ⌕ Search    ▤ Library    │  ← bottom nav (90dp) + navigation inset
└──────────────────────────────────────┘
```

Lists get `contentPadding(bottom = navBarHeight + miniPlayerHeight + 30.dp)` so the last row can scroll above the floating chrome.

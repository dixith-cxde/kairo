# Color

The app is themed entirely through `MaterialTheme.colorScheme` (Material 3 color roles). No component hard-codes a hex color except decorative category palettes (see `components/data-viz-and-decorative.md`) and the AMOLED surface ramp below. If you reproduce the roles, every component in this kit recolors itself correctly.

Related: [dynamic-color-from-content.md](dynamic-color-from-content.md) (scheme from an image), [typography.md](typography.md), [shape.md](shape.md).

---

## 1. How the scheme is chosen

`PixelPlayerTheme` picks the scheme in this order:

| Priority | Condition | Scheme |
|---|---|---|
| 1 | Theme preset = **AMOLED** | A **dark** scheme (override pair's `.dark`, else wallpaper dynamic dark, else `DarkColorScheme`) with its surfaces replaced by the AMOLED ramp. AMOLED is dark even when the app is in light mode. |
| 2 | No override and Android 12+ | `dynamicDarkColorScheme(context)` / `dynamicLightColorScheme(context)` (wallpaper colors). Falls back to the static schemes if that throws. |
| 3 | An override `ColorSchemePair(light, dark)` is given | `override.dark` or `override.light`. Used for "app-wide now-playing colors": the whole app takes the palette of the current item's artwork. |
| 4 | Otherwise | Static `DarkColorScheme` / `LightColorScheme` below. |

Dark mode is `isSystemInDarkTheme()` unless the user forces light/dark. Two composition locals carry the result: `LocalPixelPlayerDarkTheme` (true for dark **or** AMOLED) and `LocalPixelPlayerAmoledTheme`. Components that need a dark/light decision read these, never `isSystemInDarkTheme()` directly.

The system bars are made transparent and their icon color follows the luminance of `colorScheme.background` (dark icons when luminance > 0.55). Contrast enforcement is turned off on Android 10+.

---

## 2. Static fallback palettes

### Base swatches

| Token | Hex | Notes |
|---|---|---|
| `PurpleDark` | `#1E1234` | dark background |
| `PurplePrimary` | `#AB47BC` | dark primary |
| `Pink` | `#F06292` | secondary (both modes) |
| `Orange` | `#FF8A65` | tertiary (both modes) |
| `LightPurple` | `#E1BEE7` | dark onSurface |
| `White` | `#FFFFFF` | |
| `Black` | `#000000` | |
| `PurpleSurface` | `#2A1F40` | dark surface |
| `LightBackground` | `#F7F2FF` | |
| `LightSurface` | `#FBF8FF` | |
| `LightSurfaceVariant` | `#E8DEF9` | |
| `LightOnSurface` | `#1E1237` | |
| `LightOnSurfaceVariant` | `#4D4165` | |
| `LightPrimary` | `#6C4FF5` | |
| `LightPrimaryContainer` | `#E3DBFF` | |
| `LightOnPrimaryContainer` | `#23005C` | |
| `LightOutline` | `#78659A` | |

### Dark scheme (`darkColorScheme(...)`, unspecified roles keep the M3 baseline)

| Role | Value |
|---|---|
| primary | `#AB47BC` |
| onPrimary | `#FFFFFF` |
| secondary | `#F06292` |
| onSecondary | `#FFFFFF` |
| tertiary | `#FF8A65` |
| onTertiary | `#FFFFFF` |
| background | `#1E1234` |
| onBackground | `#FFFFFF` |
| surface | `#2A1F40` |
| onSurface | `#E1BEE7` |
| error | `#FF5252` |
| onError | `#FFFFFF` |

### Light scheme (`lightColorScheme(...)`)

| Role | Value |
|---|---|
| primary | `#6C4FF5` |
| onPrimary | `#FFFFFF` |
| primaryContainer | `#E3DBFF` |
| onPrimaryContainer | `#23005C` |
| secondary | `#F06292` |
| onSecondary | `#FFFFFF` |
| secondaryContainer | `#F06292` at 15% alpha |
| onSecondaryContainer | `#F06292` at 85% alpha |
| tertiary | `#FF8A65` |
| onTertiary | `#000000` |
| background | `#F7F2FF` |
| onBackground | `#1E1237` |
| surface | `#FBF8FF` |
| onSurface | `#1E1237` |
| surfaceVariant | `#E8DEF9` |
| onSurfaceVariant | `#4D4165` |
| outline | `#78659A` |
| outlineVariant | `#78659A` at 60% alpha |
| surfaceTint | `#6C4FF5` |
| error | `#D32F2F` |
| onError | `#FFFFFF` |

In practice most users on Android 12+ see the dynamic (wallpaper) scheme, so **design against roles, not these hexes**. Use these as the brand fallback when porting.

### AMOLED surface ramp

Keeps the accents (primary/secondary/tertiary and all `on*` colors) of the source scheme and replaces only the surfaces:

| Role | Value |
|---|---|
| background, surface, surfaceDim, surfaceContainerLowest | `#000000` |
| surfaceContainerLow | `#080808` |
| surfaceContainer | `#101010` |
| surfaceContainerHigh | `#181818` |
| surfaceContainerHighest, surfaceVariant, surfaceBright | `#242424` |

```kotlin
fun ColorScheme.withAmoledSurfaces(): ColorScheme = copy(
    background = Color.Black, surface = Color.Black, surfaceDim = Color.Black,
    surfaceBright = Color(0xFF242424),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF080808),
    surfaceContainer = Color(0xFF101010), surfaceContainerHigh = Color(0xFF181818),
    surfaceContainerHighest = Color(0xFF242424), surfaceVariant = Color(0xFF242424),
)
```

---

## 3. How roles are used (the real rules)

Usage counts across the UI code, most used first: onSurfaceVariant (447), primary (272), onSurface (258), surfaceContainerHigh (136), onPrimaryContainer (132), primaryContainer (129), secondary (119), surfaceContainerLow (105), surfaceContainer (84), secondaryContainer (81), onPrimary (77), surface (72), surfaceContainerHighest (65), tertiaryContainer (54), surfaceVariant (53), surfaceContainerLowest (51), tertiary (49), error/errorContainer (~37 each). `background`, `outline`, `scrim` are rare.

So the visual language is: **surfaces are layered tonal containers, text is onSurface / onSurfaceVariant, accents are container colors, and borders are almost never used.**

| Element | Container | Content |
|---|---|---|
| Screen background | `surface` (or `background` for root) | `onSurface` |
| Grouped list rows (segmented lists) | `surfaceContainer` / `surfaceContainerLow` | title `onSurface`, subtitle `onSurfaceVariant` |
| Cards on a screen | `surfaceContainerHigh` (raised) or `surfaceContainerLow` (quiet) | `onSurface` |
| Bottom sheets | `surfaceContainerLow` / `surfaceContainer` | `onSurface` |
| Selected / active row | `primaryContainer` (or `secondaryContainer`) | `onPrimaryContainer` |
| Primary action button (play, save, FAB) | `primary` or `primaryContainer` | `onPrimary` / `onPrimaryContainer` |
| Secondary actions (shuffle, filters) | `secondaryContainer` / `tertiaryContainer` | matching `on*Container` |
| Icon in a shaped badge (settings, empty states) | `primaryContainer`, `secondaryContainer`, `tertiaryContainer` rotated per item | matching `on*Container` |
| Metadata, captions, inactive icons | n/a | `onSurfaceVariant` (often 0.6–0.8 alpha for tertiary text) |
| Dividers | `outlineVariant` (rare: spacing and tonal steps separate things instead) | |
| Destructive | `errorContainer` | `onErrorContainer`; text buttons `error` |
| Scrim over content | `scrim` or black at 0.3–0.6 alpha | |
| Text over artwork | vertical gradient from transparent to black ~0.6–0.8 alpha | `Color.White` |

### Accent rotation

Lists of feature cards (settings categories, home quick actions, stat tiles) rotate through the three container pairs so neighbours differ:

```kotlin
val accents = listOf(
    cs.primaryContainer to cs.onPrimaryContainer,
    cs.secondaryContainer to cs.onSecondaryContainer,
    cs.tertiaryContainer to cs.onTertiaryContainer,
)
val (bg, fg) = accents[index % accents.size]
```

### Alpha conventions

| Use | Alpha |
|---|---|
| Disabled content | 0.38 |
| Disabled container | 0.12 |
| Secondary text on a colored container | 0.7–0.8 |
| Hint/placeholder text | 0.5–0.6 |
| Subtle tinted fill behind an icon | `primary` at 0.12–0.16 |
| Pressed/selected overlay | `primary` at 0.08–0.12 |

---

## 4. Tonal elevation

The app uses **tonal steps, not shadows**, for depth. Ordering from back to front:

`surfaceContainerLowest` → `surface` → `surfaceContainerLow` → `surfaceContainer` → `surfaceContainerHigh` → `surfaceContainerHighest`

Rule of thumb: each nested layer is one step higher than its parent. Shadows (`shadowElevation`) appear only on floating things: the mini player / bottom bar, FABs, dragged items, and dialogs (M3 default). See [spacing-layout-and-elevation.md](spacing-layout-and-elevation.md).

---

## 5. Animating between schemes

When the scheme changes (new artwork, theme toggle), the app animates each role rather than snapping. Pattern:

```kotlin
@Composable
fun animatedColorScheme(target: ColorScheme, spec: AnimationSpec<Color> = tween(500)): ColorScheme {
    @Composable fun a(c: Color) = animateColorAsState(c, spec, label = "scheme").value
    return target.copy(
        primary = a(target.primary), onPrimary = a(target.onPrimary),
        primaryContainer = a(target.primaryContainer), onPrimaryContainer = a(target.onPrimaryContainer),
        secondary = a(target.secondary), secondaryContainer = a(target.secondaryContainer),
        onSecondaryContainer = a(target.onSecondaryContainer),
        tertiary = a(target.tertiary), tertiaryContainer = a(target.tertiaryContainer),
        onTertiaryContainer = a(target.onTertiaryContainer),
        surface = a(target.surface), onSurface = a(target.onSurface),
        onSurfaceVariant = a(target.onSurfaceVariant),
        surfaceContainerLow = a(target.surfaceContainerLow),
        surfaceContainer = a(target.surfaceContainer),
        surfaceContainerHigh = a(target.surfaceContainerHigh),
        surfaceContainerHighest = a(target.surfaceContainerHighest),
    )
}
```

Full details of the image → scheme pipeline and how the player applies it: [dynamic-color-from-content.md](dynamic-color-from-content.md).

---

## 6. Porting checklist

1. Copy the static palettes above (or put in your own brand seed and generate light/dark with `dynamicColorScheme`-style tooling).
2. Keep dynamic color on Android 12+.
3. Offer an AMOLED toggle with `withAmoledSurfaces()`.
4. Never color a surface by hex in a component; pick the role from the table in section 3.
5. Optional: per-item themes (a project, a list, a note cover) via [dynamic-color-from-content.md](dynamic-color-from-content.md).

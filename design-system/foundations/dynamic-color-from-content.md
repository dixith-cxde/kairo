# Dynamic colour from content

The app recolours itself from the artwork of whatever is playing. It quantizes the image, picks one seed colour, and runs Material Color Utilities (MCU) to build a full Material 3 `ColorScheme`, in light and dark. The scheme is applied to the player sheet, and optionally to the whole app. When it changes, it animates over about half a second.

This file documents that pipeline exactly, so it can be reused for any "this screen takes its colour from its content" feature. Examples:

- a project page tinted by its cover image
- a habit card tinted by a colour the user picked
- a note tinted by an attached photo
- a list header tinted by the list's emoji or avatar

Related foundations:

- `color.md`: the static app palette and role usage
- `typography.md`
- `shape.md`

The component that uses this most is `../components/expandable-player-sheet.md`.

Paths are relative to `app/src/main/java/com/lostf1sh/pixelplayeross/`.

---

## Table of contents

1. [Pipeline at a glance](#pipeline-at-a-glance)
2. [Seed extraction](#seed-extraction)
3. [Neutral (grayscale) artwork detection](#neutral-grayscale-artwork-detection)
4. [Palette styles](#palette-styles)
5. [DynamicScheme to Compose ColorScheme](#dynamicscheme-to-compose-colorscheme)
6. [Caching and request flow](#caching-and-request-flow)
7. [Applying the scheme: player only, per screen, app wide](#applying-the-scheme)
8. [Animated transitions between schemes](#animated-transitions-between-schemes)
9. [Role usage map inside a content-tinted surface](#role-usage-map)
10. [Portable recipe: tint any screen from an image or a chosen seed](#portable-recipe)
11. [Alternative: androidx Palette](#alternative-androidx-palette)
12. [Porting notes and pitfalls](#porting-notes-and-pitfalls)

---

## Pipeline at a glance

```
 image URI
   |  Coil 2: 128x128, ARGB_8888, allowHardware(false)          ColorSchemeProcessor.kt:48
   v
 Bitmap --(downscale to max 128px)--> IntArray pixels
   |  QuantizerCelebi.quantize(pixels, 128)                      ui/theme/ColorRoles.kt:176
   |  neutral check -> if neutral: use the average colour
   |  representative colour + scoring + hue-diverse pick
   |  local refinement blend
   v
 seed ARGB
   |  Hct.fromInt(seed) -> SchemeTonalSpot / Vibrant / Expressive / FruitSalad (light + dark)
   |  -> toComposeColorScheme()   (48 roles incl. the *Fixed roles)
   |  -> grayscale if the seed is near-gray
   v
 ColorSchemePair(light, dark)
   |  memory LRU(20) + Room table (hex strings), key "uri|style|accuracy|algo_v7"
   v
 ThemeStateHolder StateFlows ---> player sheet (MaterialTheme override, animated)
                             \--> PixelPlayerTheme(colorSchemePairOverride) when "app wide" is on
                             \--> per-screen flows (album, genre, list cards)
```

Libraries:

- `com.google.android.material:material:1.14.0`. This provides `com.google.android.material.color.utilities.*`, which is annotated `@RestrictTo`. The file therefore starts with `@file:SuppressLint("RestrictedApi")`.
- `androidx.palette:palette-ktx:1.0.0` is a dependency, but this pipeline does not use it.

---

## Seed extraction

**Source:** `ui/theme/ColorRoles.kt:106` (`extractSeedColor`), `ui/theme/ColorRoles.kt:176` (`selectSeedColorArgbFromPixels`)

**Use for:** picking one representative, pleasant seed colour from any image.

**Algorithm:**

1. **Downscale.** If either side is over 128px, scale so the longest side is 128 (`ColorExtractionConfig.downscaleMaxDimension`).
2. **Fallback.** The fallback colour is the plain RGB average of all pixels.
3. **Quantize.** `QuantizerCelebi.quantize(pixels, 128)` returns a `Map<argb, population>`.
4. **Neutral short-circuit.** If the artwork is mostly neutral and the average is near grey, return the average. See the next section.
5. **Representative colour.** Take the weighted mean of the "visible, colourful" pixels:
   - skip pixels with alpha < 28 or `r+g+b <= 36`
   - skip pixels with chroma < 10 (6 at full accuracy)
   - weight = `1 + max(0, (chroma - threshold)/24) * lerp(1, 0.42, acc) + tone/100`
   - return null if fewer than 4% of the pixels qualify
6. **Score each quantized colour (HCT).**
   - Build a 360-bin hue histogram. Each colour's "excited proportion" is the share of population within a 30-degree window (hue -14..+15).
   - Drop colours with chroma below the cutoff (5, or 3.5 at full accuracy), or with an excited proportion <= 0.01.
   - `score = excitedProportion * 100 * 0.7`
   - `+ (chroma - targetChroma) * (0.1 below target | 0.3 above target)`. The target is 48, pulled toward the representative's chroma (clamped 12..72) as accuracy rises.
   - `+ fidelity` (closeness to the representative colour in hue, chroma and tone)
   - `- excessChromaPenalty` (chroma more than 18 above the representative's, weight 0.18)
7. **Hue-diverse pick.** Sort by score. Walk the hue separation from 90 degrees down to 15 degrees, greedily choosing up to 4 colours that differ by at least that much. The first chosen colour is the seed. This is the same idea as MCU's `Score`, re-implemented with the fidelity terms.
8. **Local refinement.**
   - Average the pixels whose hue is within 32 degrees of the candidate, weighted by hue closeness and chroma. This needs at least 8% of the pixels.
   - Blend the candidate 42% toward that local average.
   - If the local average is also within the fidelity hue window of the representative colour, blend again toward the representative (by 21% at default accuracy).
9. **Cache.** Store the result in `LruCache<Int, Color>(32)`, keyed by `31 * bitmap.hashCode() + config.hashCode()`.

**Accuracy level.** `AlbumArtColorAccuracy` runs 0..10, and the default is 0. Every constant is `lerp(default, ACCURATE_*, level/10)`. Higher accuracy:

- narrows the hue windows
- lowers the chroma cutoffs
- weights fidelity to the real artwork more heavily
- penalises over-saturated picks harder

The result is "true to the cover" rather than "pleasant accent".

**Specs:**

| Constant | Default (accuracy 0) | Accurate (accuracy 10) |
|---|---|---|
| Quantizer colours | 128 | 128 |
| Target chroma | 48 | toward the representative chroma, clamped 12..72 |
| Proportion weight | 0.7 | 0.7 |
| Chroma weight above / below target | 0.3 / 0.1 | 0.14 / 0.04 |
| Cutoff chroma | 5.0 | 3.5 |
| Excited-proportion cutoff | 0.01 | 0.01 |
| Hue separation range | 90 down to 15 degrees | 64 down to 10 degrees |
| Max colours considered | 4 | 4 |
| Fidelity windows: hue / chroma / tone | 90 / 32 / 28 | 52 / 18 / 18 |
| Fidelity weights: hue / chroma / tone | 18 / 7 / 3 | 28 / 14 / 6 |
| Excess chroma penalty: start / weight | 18 / 0.18 | 8 / 0.38 |
| Local refinement: hue window / blend | 32 degrees / 0.42 | 18 degrees / 0.72 |
| Representative blend | 0.21 (half of 0.42) | 0.42 |
| Min pixel ratio: representative / refinement | 0.04 / 0.08 | same |

---

## Neutral (grayscale) artwork detection

**Source:** `ui/theme/ColorRoles.kt` (`isMostlyNeutralArtwork`, `shouldUseNeutralArtworkScheme`, `toGrayscaleColorScheme`)

**Use for:** keeping black-and-white or near-grey images from producing a muddy "beige" or "teal" scheme. MCU always invents some chroma from a seed, even a grey one.

There are two gates.

**Gate A (during extraction).** The artwork is "mostly neutral" when all of these hold over the quantized populations:

| Check | Threshold |
|---|---|
| Share of population with chroma <= 8 | >= 0.92 |
| Share with chroma >= 18 | <= 0.03 |
| Population-weighted mean chroma | <= 9 |

In that case, if the RGB average is near grey (`max(|r-g|, |g-b|, |r-b|) <= 10`), the average itself becomes the seed.

**Gate B (during scheme generation).** If the seed's HCT chroma is <= 12 and the seed is near grey (channel delta <= 10), the light and dark schemes are generated normally and then every role is desaturated: convert to HSL, set hue = 0 and saturation = 0, and keep lightness. The tonal hierarchy (container vs surface vs on-colour contrast) survives; only the tint is removed.

**Porting notes:** keep both gates. Gate A alone still lets MCU tint grey seeds. Gate B alone lets a grey photo with one red pixel pick red.

---

## Palette styles

**Source:** `data/preferences/AlbumArtPaletteStyle.kt`, `ui/theme/ColorRoles.kt` (`createDynamicScheme`, `generateMonochromeColorSchemeFromSeed`)

**Use for:** letting the user (or the design) choose how bold the derived scheme is.

| Style | MCU class | Character | Where the app uses it |
|---|---|---|---|
| TONAL_SPOT (default) | `SchemeTonalSpot(hct, isDark, 0.0)` | Calm. A mid-chroma primary from the seed hue; low-chroma secondary; tertiary hue rotated from the seed. Closest to Android's wallpaper theming. | The default player and app-wide scheme |
| VIBRANT | `SchemeVibrant(hct, isDark, 0.0)` | Maximum-chroma primary on the seed hue; secondary and tertiary are hue-shifted and colourful. Loud and saturated. | User option |
| EXPRESSIVE | `SchemeExpressive(hct, isDark, 0.0)` | The primary hue is rotated away from the seed, so the scheme may not "match" the image literally. Playful, with tinted neutrals. | User option; the default for genre seed colours (`ui/theme/GenreColors.kt`) |
| FRUIT_SALAD | `SchemeFruitSalad(hct, isDark, 0.0)` | Primary and secondary hues rotated about 50 degrees from the seed; multi-colour. | User option |
| Monochrome | `SchemeMonochrome(hct, isDark, 0.0)` | Zero chroma: pure greys. | Unknown or unassigned genres (`forceMonochrome`) |

The third argument (`contrastLevel`) is always `0.0`, which is standard contrast. The scheme is always generated in pairs: light and dark.

---

## DynamicScheme to Compose ColorScheme

**Source:** `ui/theme/ColorRoles.kt` (`toComposeColorScheme`)

The conversion is a straight field copy. Every one of the 48 Compose roles is read from the MCU scheme's getter. Copy it in full. The `*Fixed` roles in particular are what the player's accent buttons use.

| Group | Roles |
|---|---|
| Primary | `primary, onPrimary, primaryContainer, onPrimaryContainer, inversePrimary` |
| Secondary | `secondary, onSecondary, secondaryContainer, onSecondaryContainer` |
| Tertiary | `tertiary, onTertiary, tertiaryContainer, onTertiaryContainer` |
| Surface | `background, onBackground, surface, onSurface, surfaceVariant, onSurfaceVariant, surfaceTint, inverseSurface, inverseOnSurface, surfaceBright, surfaceDim, surfaceContainerLowest, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest` |
| Error and outline | `error, onError, errorContainer, onErrorContainer, outline, outlineVariant, scrim` |
| Fixed | `primaryFixed, primaryFixedDim, onPrimaryFixed, onPrimaryFixedVariant`, the same four for secondary and for tertiary |

**AMOLED variant** (`ui/theme/Theme.kt:124`, `withAmoledSurfaces()`): this keeps the accents and replaces only the surfaces:

| Role | Value |
|---|---|
| background, surface, surfaceDim, surfaceContainerLowest | `#000000` |
| surfaceContainerLow | `#080808` |
| surfaceContainer | `#101010` |
| surfaceContainerHigh | `#181818` |
| surfaceContainerHighest, surfaceBright, surfaceVariant | `#242424` |

AMOLED always uses the **dark** member of the pair, even in light mode.

**Fallback:** if anything throws, the app returns its static `LightColorScheme` / `DarkColorScheme` (see `color.md`).

---

## Caching and request flow

**Source:** `presentation/viewmodel/ColorSchemeProcessor.kt:48`, `presentation/viewmodel/ThemeStateHolder.kt`, `data/database/AlbumArtThemeEntity.kt`, `presentation/viewmodel/PlayerViewModel.kt` (around lines 973 and 993)

| Layer | Detail |
|---|---|
| Seed cache | `LruCache<Int, Color>(32)`, keyed by bitmap hash and config |
| Scheme memory cache | `LruCache<String, ColorSchemePair>(20)`, key `"$uri|$styleKey|accuracy_$n|algo_v7"`. Bump the algorithm version whenever the extraction changes, so old entries are ignored. |
| Disk cache | Room `AlbumArtThemeEntity(albumArtUriString PK, paletteStyle, @Embedded(prefix="light_"), @Embedded(prefix="dark_"))`. Every role is stored as a hex string. |
| Lookup order | memory, then database, then generate. `forceRefresh` skips both caches and the image cache. |
| Bitmap load | Coil 2 `ImageRequest` with `size(128, 128)`, `allowHardware(false)` (pixels must be readable) and `ARGB_8888`. Drawn into a software bitmap, then recycled after extraction. |
| Threads | load on `Dispatchers.IO`, extract and generate on `Dispatchers.Default`, write the database on IO |
| Dedupe | `markProcessing(uri)` under a `Mutex`. The ThemeStateHolder coalesces several waiting flows per URI into one request. |
| Burst handling | the current song's artwork flows through `distinctUntilChanged().mapLatest { extract }`, so skipping fast cancels stale work. Neighbours (index +1 and -1) are pre-generated after a 220ms debounce, so a skip lands on a cached scheme. |
| Request channel | `Channel<String>(32, DROP_OLDEST)` for background work |
| Per-item flows | `getAlbumColorSchemeFlow(uri, eager)` returns a `StateFlow<ColorSchemePair?>` per URI. They are kept in an access-ordered map capped at 96 entries. Screens subscribe lazily (`eager = false`) and call `ensureAlbumColorScheme(uri)` once the header image has loaded. |
| Memory trim | `onTrimMemory` clears the LRUs. For background or UI-hidden levels it also drops the per-item flows. |
| Style or accuracy change | regenerate the current URI and push it to its flow |
| Local edits | user-replaced artwork bumps `artworkCacheVersion`. Schemes for local-artwork URIs are invalidated and regenerated for subscribed flows only. |

---

## Applying the scheme

There are three scopes. Each is a plain `MaterialTheme(colorScheme = ...)` override, so components need no special code.

### 1. Player only (default)

**Source:** `presentation/components/scoped/SheetThemeState.kt:42` (`resolvePlayerSheetTargetScheme`), `:59` (`rememberSheetThemeState`)

The target scheme for the sheet is resolved in this order:

1. If the player theme preference is not ALBUM_ART, or the item has no artwork: the system scheme (dynamic wallpaper colours or the app palette).
2. The generated scheme for **this exact artwork URI**. It is only accepted if `currentSong.artUri == themedAlbumArtUri`, so a late result for the previous song is never shown on the new one.
3. The **last** album scheme. This keeps the previous colours while the new ones are being computed, instead of flashing to the system colours.
4. The system scheme.
5. Then, if AMOLED is on: `.withAmoledSurfaces()`.

The result is animated (see the next section) and provided twice:

```kotlin
CompositionLocalProvider(LocalMaterialTheme provides albumColorScheme) {   // staticCompositionLocalOf<ColorScheme>
    MaterialTheme(colorScheme = albumColorScheme) { PlayerSheet(...) }
}
```

`LocalMaterialTheme` lets deep player components read the player scheme even inside nested `MaterialTheme` blocks, such as dialogs that reset to the app theme.

### 2. Per screen

**Source:** `presentation/screens/AlbumDetailScreen.kt:160`, `ui/theme/GenreColors.kt:181`

A detail screen subscribes to the flow for its own image:

```kotlin
val pair by remember(artUri) { holder.getAlbumColorSchemeFlow(artUri, eager = false) }
    .collectAsStateWithLifecycle()
val scheme = pair?.let { if (isDark) it.dark else it.light } ?: MaterialTheme.colorScheme
LaunchedEffect(headerLoaded) { if (headerLoaded) holder.ensureAlbumColorScheme(artUri) }
MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
    // whole screen
}
```

Requesting the scheme after the header image has loaded means the extraction reads the image from Coil's memory cache, and the page draws first.

Genres use a **chosen seed** instead of an image. Each genre has a hex colour per mode. It goes through `generateColorSchemeFromSeed(seed, EXPRESSIVE)`, or `generateMonochromeColorSchemeFromSeed` for unknown genres, with its own LRU. This is the pattern for "user picks a project colour".

### 3. App wide

**Source:** `ui/theme/AppWideNowPlayingTheme.kt:11`, `MainActivity.kt:317`, `ui/theme/Theme.kt` (`PixelPlayerTheme`)

When the "now playing colours app wide" preference is on, the pair is passed to the root theme as `colorSchemePairOverride`:

```kotlin
internal fun resolveAppWideNowPlayingColorSchemePair(
    enabled: Boolean, currentSongId: String?, isPlaying: Boolean,
    currentSongScheme: ColorSchemePair?, lastValidSongId: String?, lastValidScheme: ColorSchemePair?,
): ColorSchemePair? {
    if (!enabled || currentSongId == null) return null
    if (currentSongScheme != null) return currentSongScheme
    if (!isPlaying && currentSongId == lastValidSongId) return lastValidScheme   // pausing never recolours
    return null                                                                   // fall back to the normal theme
}
```

`PixelPlayerTheme` priority:

1. AMOLED: (override dark, or wallpaper dark) with AMOLED surfaces
2. no override and API 31+: `dynamicDark/LightColorScheme(context)`
3. override: `override.dark` or `override.light`
4. static dark or light

The root theme also sets `motionScheme = MotionScheme.expressive()` and the status/navigation bar colour to `background`.

---

## Animated transitions between schemes

**Source:** `presentation/components/scoped/SheetThemeState.kt:171` (`rememberBatchAnimatedColorScheme`), `:197` (`lerpColorScheme`)

**Use for:** cross-fading an entire `ColorScheme` with one animation instead of one per role.

**Specs:**

| Item | Value |
|---|---|
| Driver | a single `Animatable(1f)` |
| Spec | `spring(stiffness = Spring.StiffnessLow)` (default damping 1.0, so no bounce) |
| On a new target | `from = lerp(from, to, progress)` (the colours on screen right now), `to = target`, snap the progress to 0, then animate to 1. An interrupted transition continues smoothly from where it is. |
| Output | `derivedStateOf { lerpColorScheme(from, to, progress) }` |
| Roles interpolated | 36: primary and secondary families (4 each), tertiary (4), `surface, onSurface, surfaceVariant, onSurfaceVariant, background, onBackground, inverseSurface, inverseOnSurface, inversePrimary`, the five `surfaceContainer*`, `outline, outlineVariant, surfaceTint, error, onError, errorContainer, onErrorContainer, scrim, surfaceBright, surfaceDim` |
| Roles not interpolated | the 12 `*Fixed` roles. `lerpColorScheme` starts from `to.copy(...)`, so they **snap** to the new values at the start of the transition. |
| Mini bar appear | the first item fades the bar in with `tween(260, FastOutSlowInEasing)`: alpha 0 to 1, scale 0.985 to 1 |

The app wide theme and per-screen themes are **not** animated in the source. They swap instantly when the flow emits. Wrap them with the same helper if you want them animated.

**Compose recipe:**

```kotlin
@Composable
fun rememberAnimatedColorScheme(target: ColorScheme): ColorScheme {
    val progress = remember { Animatable(1f) }
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (to == target) return@LaunchedEffect
        from = lerpScheme(from, to, progress.value)   // start from what is on screen
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, spring(stiffness = Spring.StiffnessLow))
    }
    val result by remember { derivedStateOf { lerpScheme(from, to, progress.value) } }
    return result
}

/** Interpolates every role, including the Fixed ones the source leaves out. */
fun lerpScheme(a: ColorScheme, b: ColorScheme, t: Float): ColorScheme = b.copy(
    primary = lerp(a.primary, b.primary, t), onPrimary = lerp(a.onPrimary, b.onPrimary, t),
    primaryContainer = lerp(a.primaryContainer, b.primaryContainer, t),
    onPrimaryContainer = lerp(a.onPrimaryContainer, b.onPrimaryContainer, t),
    inversePrimary = lerp(a.inversePrimary, b.inversePrimary, t),
    secondary = lerp(a.secondary, b.secondary, t), onSecondary = lerp(a.onSecondary, b.onSecondary, t),
    secondaryContainer = lerp(a.secondaryContainer, b.secondaryContainer, t),
    onSecondaryContainer = lerp(a.onSecondaryContainer, b.onSecondaryContainer, t),
    tertiary = lerp(a.tertiary, b.tertiary, t), onTertiary = lerp(a.onTertiary, b.onTertiary, t),
    tertiaryContainer = lerp(a.tertiaryContainer, b.tertiaryContainer, t),
    onTertiaryContainer = lerp(a.onTertiaryContainer, b.onTertiaryContainer, t),
    background = lerp(a.background, b.background, t), onBackground = lerp(a.onBackground, b.onBackground, t),
    surface = lerp(a.surface, b.surface, t), onSurface = lerp(a.onSurface, b.onSurface, t),
    surfaceVariant = lerp(a.surfaceVariant, b.surfaceVariant, t),
    onSurfaceVariant = lerp(a.onSurfaceVariant, b.onSurfaceVariant, t),
    surfaceTint = lerp(a.surfaceTint, b.surfaceTint, t),
    inverseSurface = lerp(a.inverseSurface, b.inverseSurface, t),
    inverseOnSurface = lerp(a.inverseOnSurface, b.inverseOnSurface, t),
    error = lerp(a.error, b.error, t), onError = lerp(a.onError, b.onError, t),
    errorContainer = lerp(a.errorContainer, b.errorContainer, t),
    onErrorContainer = lerp(a.onErrorContainer, b.onErrorContainer, t),
    outline = lerp(a.outline, b.outline, t), outlineVariant = lerp(a.outlineVariant, b.outlineVariant, t),
    scrim = lerp(a.scrim, b.scrim, t),
    surfaceBright = lerp(a.surfaceBright, b.surfaceBright, t), surfaceDim = lerp(a.surfaceDim, b.surfaceDim, t),
    surfaceContainerLowest = lerp(a.surfaceContainerLowest, b.surfaceContainerLowest, t),
    surfaceContainerLow = lerp(a.surfaceContainerLow, b.surfaceContainerLow, t),
    surfaceContainer = lerp(a.surfaceContainer, b.surfaceContainer, t),
    surfaceContainerHigh = lerp(a.surfaceContainerHigh, b.surfaceContainerHigh, t),
    surfaceContainerHighest = lerp(a.surfaceContainerHighest, b.surfaceContainerHighest, t),
    primaryFixed = lerp(a.primaryFixed, b.primaryFixed, t),
    primaryFixedDim = lerp(a.primaryFixedDim, b.primaryFixedDim, t),
    onPrimaryFixed = lerp(a.onPrimaryFixed, b.onPrimaryFixed, t),
    onPrimaryFixedVariant = lerp(a.onPrimaryFixedVariant, b.onPrimaryFixedVariant, t),
    secondaryFixed = lerp(a.secondaryFixed, b.secondaryFixed, t),
    secondaryFixedDim = lerp(a.secondaryFixedDim, b.secondaryFixedDim, t),
    onSecondaryFixed = lerp(a.onSecondaryFixed, b.onSecondaryFixed, t),
    onSecondaryFixedVariant = lerp(a.onSecondaryFixedVariant, b.onSecondaryFixedVariant, t),
    tertiaryFixed = lerp(a.tertiaryFixed, b.tertiaryFixed, t),
    tertiaryFixedDim = lerp(a.tertiaryFixedDim, b.tertiaryFixedDim, t),
    onTertiaryFixed = lerp(a.onTertiaryFixed, b.onTertiaryFixed, t),
    onTertiaryFixedVariant = lerp(a.onTertiaryFixedVariant, b.onTertiaryFixedVariant, t),
)
```

**Porting notes:** the recipe also lerps the Fixed roles. The source does not, so the hero play button (`tertiaryFixedDim`) and the toggle row (`*Fixed`) jump colour at the start of a transition while everything else glides. Lerp them if you use them prominently.

---

## Role usage map

This is how a content-tinted surface uses the generated roles. Copy the mapping and every derived screen will feel related to the player.

| Surface or element | Role (alpha) |
|---|---|
| Sheet / page background | `primaryContainer` |
| Primary text on it | `onPrimaryContainer` |
| Secondary text | `onPrimaryContainer` 0.7 |
| Placeholders | `onPrimaryContainer` 0.1 (block), 0.2 (line) |
| Image scrims | `primaryContainer` 0.7 (top), 0 to 0.85 to 1.0 (bottom) |
| Round tonal header buttons | background `onPrimary` 0.7, icon `primary` |
| Secondary transport pills | `primary` / `onPrimary` |
| Hero action | `tertiaryFixedDim` / `onTertiaryFixed` |
| Toggle 1 / 2 / 3 active | `primaryFixed` / `secondaryFixed` / `tertiaryFixed`, each with its `on*Fixed` |
| Toggle inactive | `onSurface` 0.07 / `onSurface` |
| Toggle strip background | `surfaceContainerLowest` 0.7 |
| Progress active / inactive | `primary` / `onPrimaryContainer` 0.2 |
| Busy chip | `onPrimary` 0.8 with a `primary` indicator |
| Overlay sheet | `surfaceContainer`; list `surfaceContainerHigh`; rows `surfaceContainerLowest` |
| Scrim | `scrim` 0.45 (sheet), 0.55 (FAB menu) |
| Lyrics focus line | `primary`, or `onPrimaryContainer` if contrast is better |

---

## Portable recipe

**Use for:** tinting a task, project, note or habit screen from its cover image, or from a colour the user picked.

`ContentColor.kt`, self-contained. It needs:

- `com.google.android.material:material` (for `color.utilities`)
- Coil, or any bitmap source

```kotlin
@file:SuppressLint("RestrictedApi")

import com.google.android.material.color.utilities.*

enum class PaletteStyle { TonalSpot, Vibrant, Expressive, FruitSalad, Monochrome }

data class SchemePair(val light: ColorScheme, val dark: ColorScheme)

/* ---------- seed ---------- */

fun seedFromBitmap(source: Bitmap): Int {
    val bmp = if (max(source.width, source.height) > 128) {
        val s = 128f / max(source.width, source.height)
        source.scale((source.width * s).roundToInt().coerceAtLeast(1), (source.height * s).roundToInt().coerceAtLeast(1))
    } else source
    val px = IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) }
    val average = averageArgb(px)
    val quantized = QuantizerCelebi.quantize(px, 128)
    if (isMostlyNeutral(quantized) && isNearGray(average)) return average
    // MCU's own ranking (hue-diverse, chroma-aware). The app adds a fidelity term; see "Seed extraction".
    return Score.score(quantized, 4, average, true).firstOrNull() ?: average
}

private fun averageArgb(px: IntArray): Int {
    var r = 0L; var g = 0L; var b = 0L
    px.forEach { r += (it shr 16) and 0xFF; g += (it shr 8) and 0xFF; b += it and 0xFF }
    val n = px.size.coerceAtLeast(1)
    return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
}

private fun isNearGray(argb: Int): Boolean {
    val r = (argb shr 16) and 0xFF; val g = (argb shr 8) and 0xFF; val b = argb and 0xFF
    return maxOf(abs(r - g), abs(g - b), abs(r - b)) <= 10
}

private fun isMostlyNeutral(pop: Map<Int, Int>): Boolean {
    var total = 0.0; var neutral = 0.0; var vivid = 0.0; var chromaSum = 0.0
    for ((argb, n) in pop) {
        if (n <= 0) continue
        val c = Hct.fromInt(argb).chroma
        total += n; chromaSum += c * n
        if (c <= 8.0) neutral += n
        if (c >= 18.0) vivid += n
    }
    if (total <= 0.0) return false
    return neutral / total >= 0.92 && vivid / total <= 0.03 && chromaSum / total <= 9.0
}

/* ---------- scheme ---------- */

fun schemePairFromSeed(seedArgb: Int, style: PaletteStyle = PaletteStyle.TonalSpot): SchemePair {
    val hct = Hct.fromInt(seedArgb)
    fun build(dark: Boolean): DynamicScheme = when (style) {
        PaletteStyle.TonalSpot -> SchemeTonalSpot(hct, dark, 0.0)
        PaletteStyle.Vibrant -> SchemeVibrant(hct, dark, 0.0)
        PaletteStyle.Expressive -> SchemeExpressive(hct, dark, 0.0)
        PaletteStyle.FruitSalad -> SchemeFruitSalad(hct, dark, 0.0)
        PaletteStyle.Monochrome -> SchemeMonochrome(hct, dark, 0.0)
    }
    val forceGray = style != PaletteStyle.Monochrome && hct.chroma <= 12.0 && isNearGray(seedArgb)
    val light = build(false).toCompose().let { if (forceGray) it.grayscale() else it }
    val dark = build(true).toCompose().let { if (forceGray) it.grayscale() else it }
    return SchemePair(light, dark)
}

fun DynamicScheme.toCompose(): ColorScheme = ColorScheme(
    primary = Color(primary), onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer), onPrimaryContainer = Color(onPrimaryContainer),
    inversePrimary = Color(inversePrimary),
    secondary = Color(secondary), onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer), onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(tertiary), onTertiary = Color(onTertiary),
    tertiaryContainer = Color(tertiaryContainer), onTertiaryContainer = Color(onTertiaryContainer),
    background = Color(background), onBackground = Color(onBackground),
    surface = Color(surface), onSurface = Color(onSurface),
    surfaceVariant = Color(surfaceVariant), onSurfaceVariant = Color(onSurfaceVariant),
    surfaceTint = Color(surfaceTint), inverseSurface = Color(inverseSurface),
    inverseOnSurface = Color(inverseOnSurface),
    error = Color(error), onError = Color(onError),
    errorContainer = Color(errorContainer), onErrorContainer = Color(onErrorContainer),
    outline = Color(outline), outlineVariant = Color(outlineVariant), scrim = Color(scrim),
    surfaceBright = Color(surfaceBright), surfaceDim = Color(surfaceDim),
    surfaceContainer = Color(surfaceContainer), surfaceContainerHigh = Color(surfaceContainerHigh),
    surfaceContainerHighest = Color(surfaceContainerHighest), surfaceContainerLow = Color(surfaceContainerLow),
    surfaceContainerLowest = Color(surfaceContainerLowest),
    primaryFixed = Color(primaryFixed), primaryFixedDim = Color(primaryFixedDim),
    onPrimaryFixed = Color(onPrimaryFixed), onPrimaryFixedVariant = Color(onPrimaryFixedVariant),
    secondaryFixed = Color(secondaryFixed), secondaryFixedDim = Color(secondaryFixedDim),
    onSecondaryFixed = Color(onSecondaryFixed), onSecondaryFixedVariant = Color(onSecondaryFixedVariant),
    tertiaryFixed = Color(tertiaryFixed), tertiaryFixedDim = Color(tertiaryFixedDim),
    onTertiaryFixed = Color(onTertiaryFixed), onTertiaryFixedVariant = Color(onTertiaryFixedVariant),
)

private fun ColorScheme.grayscale(): ColorScheme {
    fun g(c: Color): Color {
        val hsl = FloatArray(3); ColorUtils.colorToHSL(c.toArgb(), hsl); hsl[0] = 0f; hsl[1] = 0f
        return Color(ColorUtils.HSLToColor(hsl))
    }
    return copy(
        primary = g(primary), onPrimary = g(onPrimary), primaryContainer = g(primaryContainer),
        onPrimaryContainer = g(onPrimaryContainer), secondary = g(secondary),
        secondaryContainer = g(secondaryContainer), tertiary = g(tertiary),
        tertiaryContainer = g(tertiaryContainer), surface = g(surface), background = g(background),
        surfaceContainer = g(surfaceContainer), surfaceContainerHigh = g(surfaceContainerHigh),
        surfaceContainerHighest = g(surfaceContainerHighest), surfaceContainerLow = g(surfaceContainerLow),
        surfaceContainerLowest = g(surfaceContainerLowest), surfaceVariant = g(surfaceVariant),
        onSurfaceVariant = g(onSurfaceVariant), outline = g(outline), outlineVariant = g(outlineVariant),
        primaryFixed = g(primaryFixed), primaryFixedDim = g(primaryFixedDim),
        secondaryFixed = g(secondaryFixed), tertiaryFixed = g(tertiaryFixed), tertiaryFixedDim = g(tertiaryFixedDim),
        // ...repeat for every remaining role, as the source does (all 48)
    )
}

/* ---------- compose glue ---------- */

private val schemeCache = LruCache<String, SchemePair>(20)

@Composable
fun rememberContentScheme(
    key: String,                                    // e.g. "project:42|cover:abc|TonalSpot|v1"
    seed: suspend () -> Int?,                       // image -> seedFromBitmap, or a chosen colour
    style: PaletteStyle = PaletteStyle.TonalSpot,
    dark: Boolean = isSystemInDarkTheme(),
): ColorScheme {
    val fallback = MaterialTheme.colorScheme
    var pair by remember(key) { mutableStateOf(schemeCache.get(key)) }
    LaunchedEffect(key) {
        if (pair != null) return@LaunchedEffect
        val s = withContext(Dispatchers.Default) { seed() } ?: return@LaunchedEffect
        val p = withContext(Dispatchers.Default) { schemePairFromSeed(s, style) }
        schemeCache.put(key, p); pair = p
    }
    val target = pair?.let { if (dark) it.dark else it.light } ?: fallback
    return rememberAnimatedColorScheme(target)      // from "Animated transitions"
}
```

**Usage: a task project page tinted by its cover image:**

```kotlin
@Composable
fun ProjectScreen(project: Project) {
    val context = LocalContext.current
    val scheme = rememberContentScheme(
        key = "project:${project.id}|${project.coverUrl}|${project.colorSeed}",
        seed = {
            project.colorSeed                                   // user-chosen colour wins
                ?: project.coverUrl?.let { url ->
                    val req = ImageRequest.Builder(context).data(url)
                        .size(128, 128).allowHardware(false).build()
                    (context.imageLoader.execute(req).drawable as? BitmapDrawable)?.bitmap
                        ?.let(::seedFromBitmap)
                }
        },
        style = PaletteStyle.TonalSpot,
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer) {
            // Header on primaryContainer, task rows on surfaceContainerLowest,
            // primary FAB on tertiaryFixedDim, filter chips on primaryFixed/secondaryFixed/tertiaryFixed.
        }
    }
}
```

**Usage: a user-picked seed (a habit colour picker):**

```kotlin
val habitScheme = remember(habit.seedArgb, isDark) {
    schemePairFromSeed(habit.seedArgb, PaletteStyle.Expressive).let { if (isDark) it.dark else it.light }
}
```

For chosen seeds the app uses EXPRESSIVE, which gives playful, distinct schemes from a small set of hand-picked swatches, and Monochrome for "no colour".

---

## Alternative: androidx Palette

`androidx.palette:palette-ktx` is on the classpath but is not used for theming. If you cannot use the restricted MCU classes, Palette can **pick the seed**, and the tonal scheme still has to come from a generator. Use one of:

- `MaterialKolor` (`com.materialkolor:material-kolor`), a public port of MCU for Compose: `dynamicColorScheme(seedColor, isDark, style = PaletteStyle.TonalSpot)`
- Compose's own `dynamicLightColorScheme` (wallpaper only, so not suitable)

```kotlin
fun seedWithPalette(bitmap: Bitmap): Int {
    val p = Palette.from(bitmap).maximumColorCount(16).resizeBitmapArea(128 * 128).generate()
    return (p.vibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch)?.rgb ?: 0xFF6750A4.toInt()
}
```

Palette's "vibrant" pick is close to the app's default (accuracy 0) behaviour. "Dominant" is closer to high accuracy. Keep the neutral gates from this file in either case.

---

## Porting notes and pitfalls

- **Match the request to the item.** Only accept a generated scheme if its source key still equals the item on screen. Otherwise a slow extraction for item A recolours item B.
- **Hold the previous scheme while loading.** Falling back to the system scheme between items causes a flash of a different colour on every skip or navigation.
- **Generate both light and dark at once** and store them as a pair. Switching modes then needs no recomputation.
- **Version your cache key** (`algo_vN`) and include the style and accuracy in it.
- **Read pixels from a software bitmap.** Hardware bitmaps throw on `getPixels`.
- **Prefetch neighbours.** For anything the user pages through (tasks in a list, projects in a carousel), generate the schemes for index +1 and -1 after a short debounce (220ms in the app).
- **Respect AMOLED.** Swap the surfaces only, and always from the dark member.
- **Fixed roles do not change with light or dark mode.** That makes them ideal for identity accents (toggles, the hero button) that should look the same in both modes. Animate them too, or they will jump during transitions.

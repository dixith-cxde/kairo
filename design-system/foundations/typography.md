# Typography

One variable font does nearly all the work: **Google Sans Flex** (`gflex_variable.ttf`, about 4 MB), set to its **rounded** variant (`ROND = 100`). Headlines get personality from the variable axes (width, weight, roundness), not from a second typeface. A second variable font, **Roboto Flex** (`genre_variable.ttf`), is used for small condensed chart and category labels.

Users can turn on "use system font", which swaps every family for `FontFamily.Default` while keeping sizes and weights. Every custom font helper below respects that switch.

---

## 1. Font files and axes

| File | Family | Axes (min / default / max) |
|---|---|---|
| `res/font/gflex_variable.ttf` | Google Sans Flex | `opsz` 6/18/144 · `wdth` 25/100/151 · `wght` 1/400/1000 · `GRAD` 0/0/100 · `ROND` 0/0/100 · `slnt` -10/0/0 |
| `res/font/genre_variable.ttf` | Roboto Flex | `opsz` 8/14/144 · `wght` 100/400/1000 · `GRAD` -200/0/150 · `wdth` 25/100/151 · `slnt` -10/0/0 · `XOPQ` 27/96/175 · `YOPQ` 25/79/135 · `XTRA` 323/468/603 · `YTUC` 528/712/760 · `YTLC` 416/514/570 · `YTAS` 649/750/854 · `YTDE` -305/-203/-98 · `YTFI` 560/738/788 |

Both fonts are under the SIL Open Font License, so you can bundle them in other apps. Variable font settings need API 26+ (`ExperimentalTextApi`).

---

## 2. Families

```kotlin
// Body/UI family: rounded Google Sans Flex, 5 weights
@OptIn(ExperimentalTextApi::class)
private fun roundedFlex(weight: FontWeight) = Font(
    resId = R.font.gflex_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("ROND", 100f),
    ),
)
val RoundedSans = FontFamily(
    roundedFlex(FontWeight.Light), roundedFlex(FontWeight.Normal), roundedFlex(FontWeight.Medium),
    roundedFlex(FontWeight.SemiBold), roundedFlex(FontWeight.Bold),
)

// "Montserrat" family (historical name): same file, NOT rounded, weights Light..Black.
// Used only by the expressive title typography below.
val TitleFamily = FontFamily(
    listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold,
           FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black).map { w ->
        Font(R.font.gflex_variable, weight = w,
             variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    }
)

// System-font switch
internal val LocalUseSystemFont = staticCompositionLocalOf { false }

@Composable
fun rememberDisplayFont(vararg keys: Any, bundled: () -> FontFamily): FontFamily =
    if (LocalUseSystemFont.current) FontFamily.Default else remember(*keys, calculation = bundled)
```

---

## 3. The type scale (`MaterialTheme.typography`)

All styles use `RoundedSans`. Letter spacing in sp.

| Style | Weight | Size / line height | Tracking | How often | Typical use |
|---|---|---|---|---|---|
| displayLarge | Bold | 48 / 56 | 0 | rare | splash/hero numbers |
| displayMedium | Bold | 36 / 44 | 0 | rare | big stat values |
| displaySmall | Normal | 30 / 38 | 0 | rare | onboarding titles |
| headlineLarge | SemiBold | 32 / 40 | 0 | rare | |
| headlineMedium | SemiBold | 28 / 36 | 0 | medium | screen titles in collapsed bars, dialog heroes |
| headlineSmall | SemiBold | 24 / 32 | 0 | common | section headers, sheet titles |
| titleLarge | Normal | 22 / 28 | 0 | common | top bar titles, card titles (usually overridden to Bold) |
| titleMedium | Medium | 18 / 24 | 0.15 | **very common** | list item titles, card titles, section headers |
| titleSmall | Medium | 14 / 20 | 0.1 | common | small card titles, chip-like headers |
| bodyLarge | Normal | 16 / 24 | 0.5 | common | paragraphs, setting titles |
| bodyMedium | Normal | 14 / 20 | 0.25 | **very common** | list subtitles, descriptions |
| bodySmall | Normal | 12 / 16 | 0.4 | **very common** | metadata, captions, durations |
| labelLarge | Medium | 16 / 20 | 0.1 | very common | button text, top bar subtitles |
| labelMedium | Medium | 14 / 16 | 0.5 | common | chips, tags, small buttons |
| labelSmall | Medium | 11 / 16 | 0.5 | common | badges, overlines, counters |

Note that `labelLarge` (16sp) and `labelMedium` (14sp) are larger than the M3 defaults (14/12). The `*Emphasized` styles come from the M3 Expressive baseline and are used only a few times.

### Weight overrides

Components override weight far more than they pick new styles. Counts: Bold 185, SemiBold 109, Medium 31, Normal 6, ExtraBold/Black 3 each. In practice:

- **Titles of rows and cards:** `titleMedium` + `FontWeight.SemiBold` or `Bold`.
- **Section headers:** `titleLarge` or `headlineSmall` + `Bold`.
- **Numbers in stat tiles:** `headlineMedium`/`displaySmall` + `Bold`/`ExtraBold`.
- **Secondary text:** never bold; `bodyMedium`/`bodySmall` in `onSurfaceVariant`.

---

## 4. Expressive title typography (`ExpTitleTypography`)

A separate `Typography` used for large, stretched hero titles (onboarding welcome, changelog and beta sheets, licenses header). Uses the non-rounded `TitleFamily`, removes font padding, and stretches glyphs horizontally with `TextGeometricTransform(scaleX = …)`.

| Style | Weight | Size | scaleX | Tracking | Line height |
|---|---|---|---|---|---|
| displayLarge | SemiBold | 60sp | **1.5** | -0.02em | 0.95em |
| displayMedium | Normal | 50sp | 1.0 | -0.02em | 0.95em |
| titleMedium | Bold | 32sp | **1.3** | -0.02em | 0.95em |
| displaySmall | (M3 default) | 36sp | 1.0 | M3 default | M3 default |

All set `platformStyle = PlatformTextStyle(includeFontPadding = false)`.

```kotlin
val ExpTitleTypography = Typography(
    displayLarge = TextStyle(fontFamily = TitleFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 60.sp, textGeometricTransform = TextGeometricTransform(scaleX = 1.5f),
        letterSpacing = (-0.02).em, lineHeight = 0.95.em,
        platformStyle = PlatformTextStyle(includeFontPadding = false)),
    displayMedium = TextStyle(fontFamily = TitleFamily, fontWeight = FontWeight.Normal,
        fontSize = 50.sp, letterSpacing = (-0.02).em, lineHeight = 0.95.em,
        platformStyle = PlatformTextStyle(includeFontPadding = false)),
    titleMedium = TextStyle(fontFamily = TitleFamily, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, textGeometricTransform = TextGeometricTransform(scaleX = 1.3f),
        letterSpacing = (-0.02).em, lineHeight = 0.95.em,
        platformStyle = PlatformTextStyle(includeFontPadding = false)),
)
```

When stretching with `scaleX`, set `transformOrigin` to the start (`Modifier.graphicsLayer { transformOrigin = TransformOrigin(0f, 0.5f) }`) or the text grows past its box. Leave room: the layout width is the unscaled width.

---

## 5. Per-component variable fonts

These are built inline with `rememberDisplayFont(...)` so they turn into the system font when that setting is on.

| Where | Font | Axes |
|---|---|---|
| Collapsing top bar titles | gflex | `wght` = style weight, `wdth` 100 expanded → **78** when the title is long (compressed), `ROND` 100, `XTRA` 520, `YOPQ` 90, `YTLC` 505 |
| Stats screen headers | gflex | `wght` 700, `wdth` 118, `ROND` 100 |
| Stats big values | gflex | `wght` 760, `wdth` 118 |
| Stats labels | gflex | `wght` 620/`wdth` 108; `wght` 600/`wdth` 104; `wght` 560/`wdth` 102; `wght` 750/`wdth` 110 |
| Chart axis / genre labels | Roboto Flex | `wght` 650, `wdth` 95, `GRAD` 30; 10sp/12sp line height (compact) or 12/14 |
| Category tiles (search) | Roboto Flex / gflex | per-category weight/width; see `components/data-viz-and-decorative.md` |

```kotlin
@OptIn(ExperimentalTextApi::class)
@Composable
fun rememberFlexFont(weight: Int, width: Float, rond: Float = 100f): FontFamily =
    rememberDisplayFont(weight, width, rond) {
        FontFamily(Font(
            resId = R.font.gflex_variable,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.width(width.coerceIn(25f, 151f)),
                FontVariation.Setting("ROND", rond),
            ),
        ))
    }
```

Pattern worth copying: **wide + heavy (wdth 104–118, wght 600–760) for numbers and headers, condensed (wdth 78–95) for long titles and dense labels.** This gives the "expressive" look without extra fonts.

---

## 6. Text behaviors

| Behavior | Where | How |
|---|---|---|
| Marquee for long titles | player title, detail headers | `Modifier.basicMarquee()` with a custom fade at the edges, see `components/lists-cards-and-media.md` (MarqueeText) |
| Auto-size to fit | category tiles, stat values | shrink font in steps until it fits; see AutoSizingText in `components/lists-cards-and-media.md` |
| Tight wrap | multi-line titles in cards | measure lines and set width to the widest line so a background hugs the text |
| Ellipsis | all list rows | `maxLines = 1`, `TextOverflow.Ellipsis` |
| Interface scale | whole app | user setting 90 / 100 / 110 / 120%: multiplies `Density.density` but keeps `fontScale`, so layout scales and text keeps the system text-size preference |

```kotlin
// Interface scale (wrap your theme content)
val sys = LocalDensity.current
val scaled = remember(sys, scalePercent) {
    if (scalePercent == 100) sys else object : Density {
        override val density = sys.density * scalePercent / 100f
        override val fontScale = sys.fontScale
    }
}
CompositionLocalProvider(LocalDensity provides scaled) { content() }
```

---

## 7. Porting checklist

1. Bundle `gflex_variable.ttf` (and Roboto Flex if you need condensed labels).
2. Define `RoundedSans` and the scale in section 3; pass it as `MaterialTheme(typography = …)`.
3. Keep `ExpTitleTypography` for hero moments (onboarding, "what's new", empty-state titles).
4. Use the `rememberFlexFont` helper for numbers and dashboard headers.
5. Respect a "system font" toggle through `LocalUseSystemFont`.

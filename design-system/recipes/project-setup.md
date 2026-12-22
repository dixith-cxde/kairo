# Project setup: start a new app with this design system

Follow this once per new app. After it, every component doc in this folder works by copy-and-adapt.

Reference stack of the source app: Kotlin 2.4, AGP 9.3, compileSdk/targetSdk 37, **minSdk 30**, Java 21, Compose BOM 2026.09.00, Material 3 **1.5.0-beta02** (Expressive APIs), Hilt for DI, Navigation Compose, Coil 2.7.

---

## 1. Dependencies

`settings.gradle.kts`: add JitPack (for the smooth-corner library).

```kotlin
dependencyResolutionManagement {
    repositories { google(); mavenCentral(); maven("https://jitpack.io") }
}
```

`app/build.gradle.kts`:

```kotlin
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3:1.5.0-beta02")        // Expressive: MaterialShapes, LoadingIndicator, ButtonGroup, motionScheme
    implementation("androidx.compose.material3:material3-adaptive")             // optional, landscape/tablet panes
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.graphics:graphics-shapes:1.1.0")                   // RoundedPolygon, Morph
    implementation("com.github.racra:smooth-corner-rect-android-compose:v1.0.0") // AbsoluteSmoothCornerShape
    implementation("io.coil-kt:coil-compose:2.7.0")                             // images
    implementation("ir.mahozad.multiplatform:wavy-slider:2.2.0")                // wavy progress slider (optional)
    implementation("com.google.android.material:material:1.12.0")              // color utilities (Hct, Scheme*) for dynamic color from images
    implementation("androidx.palette:palette-ktx:1.0.0")                       // optional, simpler color extraction
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.navigation:navigation-compose:2.9.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-collections-immutable:0.5.1") // stable list params
}
```

Use the newest versions available to you; the APIs used here are stable within these lines. If Material 3 Expressive APIs are missing (`MaterialShapes`, `LoadingIndicator`, `MotionScheme.expressive()`), your material3 is too old: you need **1.4.0+**, and the source app uses 1.5.0-beta02. Opt in with `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`.

## 2. Fonts

Copy into `res/font/`:
- `gflex_variable.ttf`: Google Sans Flex variable (axes opsz, wdth, wght, GRAD, ROND, slnt).
- `genre_variable.ttf`: Roboto Flex variable (optional; condensed chart labels).

Both are OFL. In the source repo they live at `app/src/main/res/font/`. You can also download them from Google Fonts.

## 3. Theme package (copy this file set)

Create `ui/theme/` with:

| File | Contents | From |
|---|---|---|
| `Color.kt` | swatches | [foundations/color.md §2](../foundations/color.md) |
| `Type.kt` | `RoundedSans`, `Typography`, `ExpTitleTypography`, `rememberDisplayFont`, `LocalUseSystemFont` | [foundations/typography.md](../foundations/typography.md) |
| `Shape.kt` | M3 `Shapes`, `ShapeCache`, `RoundedPolygonShape`, segmented shape helpers | [foundations/shape.md](../foundations/shape.md) |
| `Motion.kt` | easing curves, spring tokens, nav transitions | [foundations/motion-and-haptics.md](../foundations/motion-and-haptics.md) |
| `Haptics.kt` | `AppHapticsConfig`, `LocalAppHapticsConfig`, `NoOpHapticFeedback` | [foundations/motion-and-haptics.md §6](../foundations/motion-and-haptics.md) |
| `Theme.kt` | below | |

### `Theme.kt` (complete)

```kotlin
val LocalAppDarkTheme = staticCompositionLocalOf { false }
val LocalAppAmoledTheme = staticCompositionLocalOf { false }

data class ColorSchemePair(val light: ColorScheme, val dark: ColorScheme)
data class InterfaceAppearance(val useSystemFont: Boolean = false, val scalePercent: Int = 100)

@Suppress("DEPRECATION")
@Composable
fun AppSystemBarStyle(color: Color) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val darkIcons = ColorUtils.calculateLuminance(color.toArgb()) > 0.55
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    override: ColorSchemePair? = null,          // e.g. palette from a cover image
    appearance: InterfaceAppearance = InterfaceAppearance(),
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val dynamicOk = Build.VERSION.SDK_INT >= 31
    val scheme = when {
        amoled -> (override?.dark ?: if (dynamicOk) dynamicDarkColorScheme(ctx) else DarkColorScheme)
            .withAmoledSurfaces()
        override != null -> if (darkTheme) override.dark else override.light
        dynamicOk -> if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    AppSystemBarStyle(scheme.background)

    val sys = LocalDensity.current
    val density = remember(sys, appearance.scalePercent) {
        if (appearance.scalePercent == 100) sys else object : Density {
            override val density = sys.density * appearance.scalePercent / 100f
            override val fontScale = sys.fontScale
        }
    }
    CompositionLocalProvider(
        LocalDensity provides density,
        LocalUseSystemFont provides appearance.useSystemFont,
        LocalAppDarkTheme provides (darkTheme || amoled),
        LocalAppAmoledTheme provides amoled,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            typography = if (appearance.useSystemFont) SystemTypography else Typography,
            shapes = Shapes,
            content = content,
        )
    }
}
```

## 4. Activity

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                // Fade the whole UI in after the splash hands over
                var visible by remember { mutableStateOf(false) }
                val alpha by animateFloatAsState(if (visible) 1f else 0f,
                    tween(600, easing = LinearOutSlowInEasing), label = "contentAlpha")
                LaunchedEffect(Unit) { visible = true }

                val haptics = remember { AppHapticsConfig() }          // from settings
                val real = LocalHapticFeedback.current
                CompositionLocalProvider(
                    LocalAppHapticsConfig provides haptics,
                    LocalHapticFeedback provides if (haptics.enabled) real else NoOpHapticFeedback,
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }) {
                        AppShell()   // see components/navigation-and-chrome.md
                    }
                }
            }
        }
    }
}
```

`res/values/themes.xml`:

```xml
<style name="Theme.App" parent="Theme.Material3.DynamicColors.DayNight">
    <item name="windowActionBar">false</item>
    <item name="windowNoTitle">true</item>
</style>
<style name="Theme.App.Starting" parent="Theme.SplashScreen">
    <item name="windowSplashScreenBackground">@color/splash_background</item>
    <item name="windowSplashScreenAnimatedIcon">@drawable/splash_icon</item>
    <item name="postSplashScreenTheme">@style/Theme.App</item>
</style>
```

## 5. Settings the design system expects

Expose these user preferences; the components read them through composition locals:

| Preference | Values | Read by |
|---|---|---|
| Theme mode | system / light / dark | `AppTheme(darkTheme)` |
| AMOLED | on/off | `AppTheme(amoled)` |
| Use system font | on/off | `LocalUseSystemFont` |
| Interface scale | 90/100/110/120 | `AppTheme(appearance)` |
| Haptics | on/off | `LocalAppHapticsConfig` |
| Show scrollbar | on/off | `LocalShowScrollbar` (expressive scrollbar) |
| Item-colored theme | off / content only / app-wide | [dynamic-color-from-content.md](../foundations/dynamic-color-from-content.md) |
| Nav bar corner radius | 0–40dp | floating bottom bar (navigation-and-chrome.md) |
| Grid columns / list vs grid | per collection | collection screens |

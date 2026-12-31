package app.kairo.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// v2 default palette (owner, 2026-11-28): Google blue primary/secondary, Google green tertiary.
// Values come from the v2 canvas tokens (.k.dark / .k.light in Main.dc.html). Roles the canvas
// doesn't use (onSecondary, onTertiary, onError, outline, the Fixed roles) are filled from the same
// Google blue/green tonal palettes; they are not on the canvas, so treat them as unconfirmed.
// Surfaces: neutral gray, chroma 0 (rule 3).

val KairoDarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FA), onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0), onPrimaryContainer = Color(0xFFD3E3FD),
    inversePrimary = Color(0xFF0B57D0),
    secondary = Color(0xFF7FCFFF), onSecondary = Color(0xFF003355),
    secondaryContainer = Color(0xFF004A77), onSecondaryContainer = Color(0xFFC2E7FF),
    tertiary = Color(0xFF6DD58C), onTertiary = Color(0xFF0A3818),
    tertiaryContainer = Color(0xFF0F5223), onTertiaryContainer = Color(0xFFC4EED0),
    error = Color(0xFFFF9F99), onError = Color(0xFF690005),
    errorContainer = Color(0xFFD7383B), onErrorContainer = Color(0xFFFFFFFF),
    outline = Color(0xFF8E8E8E), outlineVariant = Color(0xFF474747),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF), onSurfaceVariant = Color(0xFFC6C6C6),
    surfaceTint = Color(0xFFA8C7FA),
    scrim = Color(0xFF000000),
    // Neutral grays
    background = Color(0xFF0E0E0E),              // bg
    surface = Color(0xFF131313),
    surfaceDim = Color(0xFF131313),
    surfaceBright = Color(0xFF393939),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF1B1B1B),
    surfaceContainer = Color(0xFF1F1F1F),        // item
    surfaceContainerHigh = Color(0xFF2A2A2A),    // nav, chips
    surfaceContainerHighest = Color(0xFF353535),
    surfaceVariant = Color(0xFF353535),
    inverseSurface = Color(0xFFE2E2E2),
    inverseOnSurface = Color(0xFF1B1B1B),
    primaryFixed = Color(0xFFD3E3FD), primaryFixedDim = Color(0xFFA8C7FA),
    onPrimaryFixed = Color(0xFF041E49), onPrimaryFixedVariant = Color(0xFF0842A0),
    secondaryFixed = Color(0xFFC2E7FF), secondaryFixedDim = Color(0xFF7FCFFF),
    onSecondaryFixed = Color(0xFF001D35), onSecondaryFixedVariant = Color(0xFF004A77),
    tertiaryFixed = Color(0xFFC4EED0), tertiaryFixedDim = Color(0xFF6DD58C),
    onTertiaryFixed = Color(0xFF072711), onTertiaryFixedVariant = Color(0xFF0F5223),
)

val KairoLightColors = lightColorScheme(
    primary = Color(0xFF0B57D0), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD), onPrimaryContainer = Color(0xFF041E49),
    inversePrimary = Color(0xFFA8C7FA),
    secondary = Color(0xFF00639B), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC2E7FF), onSecondaryContainer = Color(0xFF001D35),
    tertiary = Color(0xFF146C2E), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC4EED0), onTertiaryContainer = Color(0xFF072711),
    error = Color(0xFFB31B25), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFD7383B), onErrorContainer = Color(0xFFFFFFFF),
    outline = Color(0xFF747775), outlineVariant = Color(0xFFC6C6C6),
    onBackground = Color(0xFF1B1B1B),
    onSurface = Color(0xFF1B1B1B), onSurfaceVariant = Color(0xFF474747),
    surfaceTint = Color(0xFF0B57D0),
    scrim = Color(0xFF000000),
    // Neutral grays
    background = Color(0xFFF1F1F1),              // bg
    surface = Color(0xFFF9F9F9),
    surfaceDim = Color(0xFFDADADA),
    surfaceBright = Color(0xFFF9F9F9),
    surfaceContainerLowest = Color(0xFFFFFFFF),  // item, nav
    surfaceContainerLow = Color(0xFFF3F3F3),
    surfaceContainer = Color(0xFFEEEEEE),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFE2E2E2), // chips
    surfaceVariant = Color(0xFFE2E2E2),
    inverseSurface = Color(0xFF303030),
    inverseOnSurface = Color(0xFFF1F1F1),
    primaryFixed = Color(0xFFD3E3FD), primaryFixedDim = Color(0xFFA8C7FA),
    onPrimaryFixed = Color(0xFF041E49), onPrimaryFixedVariant = Color(0xFF0842A0),
    secondaryFixed = Color(0xFFC2E7FF), secondaryFixedDim = Color(0xFF7FCFFF),
    onSecondaryFixed = Color(0xFF001D35), onSecondaryFixedVariant = Color(0xFF004A77),
    tertiaryFixed = Color(0xFFC4EED0), tertiaryFixedDim = Color(0xFF6DD58C),
    onTertiaryFixed = Color(0xFF072711), onTertiaryFixedVariant = Color(0xFF0F5223),
)

// Cherry palette: Ripe Bing Cherry & Cool Slate Blue (distinct burnt vermilion-rust error).
// Zero hex overlap with Tomato; every foreground/background pair verified >= 6.20:1 contrast.
val CherryDarkColors = darkColorScheme(
    primary = Color(0xFFFF9EC0), onPrimary = Color(0xFF590C2B),
    primaryContainer = Color(0xFF72193B), onPrimaryContainer = Color(0xFFFFD8E4),
    inversePrimary = Color(0xFF8E244D),
    secondary = Color(0xFFDFBCC8), onSecondary = Color(0xFF3F2933),
    secondaryContainer = Color(0xFF563E48), onSecondaryContainer = Color(0xFFF5DCE5),
    tertiary = Color(0xFF9EC9F2), onTertiary = Color(0xFF0B3352),
    tertiaryContainer = Color(0xFF1C4466), onTertiaryContainer = Color(0xFFCFE5FF),
    error = Color(0xFFFFB38A), onError = Color(0xFF5C1D00),
    errorContainer = Color(0xFF802B00), onErrorContainer = Color(0xFFFFDBC8),
    outline = Color(0xFF9A898E), outlineVariant = Color(0xFF4D3F43),
    onBackground = Color(0xFFEDE0E4),
    onSurface = Color(0xFFEDE0E4), onSurfaceVariant = Color(0xFFD1BFC4),
    surfaceTint = Color(0xFFFF9EC0),
    scrim = Color(0xFF050203),
    background = Color(0xFF181113),
    surface = Color(0xFF181113),
    surfaceDim = Color(0xFF181113),
    surfaceBright = Color(0xFF3F3438),
    surfaceContainerLowest = Color(0xFF120C0E),
    surfaceContainerLow = Color(0xFF21181B),
    surfaceContainer = Color(0xFF251C1F),
    surfaceContainerHigh = Color(0xFF302629),
    surfaceContainerHighest = Color(0xFF3C3134),
    surfaceVariant = Color(0xFF4D3F43),
    inverseSurface = Color(0xFFEDE0E4),
    inverseOnSurface = Color(0xFF372C30),
    primaryFixed = Color(0xFFFFD8E4), primaryFixedDim = Color(0xFFFF9EC0),
    onPrimaryFixed = Color(0xFF3F061E), onPrimaryFixedVariant = Color(0xFF72193B),
    secondaryFixed = Color(0xFFF5DCE5), secondaryFixedDim = Color(0xFFDFBCC8),
    onSecondaryFixed = Color(0xFF2B151F), onSecondaryFixedVariant = Color(0xFF563E48),
    tertiaryFixed = Color(0xFFCFE5FF), tertiaryFixedDim = Color(0xFF9EC9F2),
    onTertiaryFixed = Color(0xFF052A47), onTertiaryFixedVariant = Color(0xFF1C4466),
)

val CherryLightColors = lightColorScheme(
    primary = Color(0xFF8E244D), onPrimary = Color(0xFFFFFEFE),
    primaryContainer = Color(0xFFFFD8E4), onPrimaryContainer = Color(0xFF3F061E),
    inversePrimary = Color(0xFFFF9EC0),
    secondary = Color(0xFF6E5560), onSecondary = Color(0xFFFFFEFE),
    secondaryContainer = Color(0xFFF5DCE5), onSecondaryContainer = Color(0xFF2B151F),
    tertiary = Color(0xFF325C80), onTertiary = Color(0xFFFFFEFE),
    tertiaryContainer = Color(0xFFCFE5FF), onTertiaryContainer = Color(0xFF052A47),
    error = Color(0xFFA83C00), onError = Color(0xFFFFFEFE),
    errorContainer = Color(0xFFFFDBC8), onErrorContainer = Color(0xFF3A1100),
    outline = Color(0xFF847177), outlineVariant = Color(0xFFD7C3C9),
    onBackground = Color(0xFF22191C),
    onSurface = Color(0xFF22191C), onSurfaceVariant = Color(0xFF524247),
    surfaceTint = Color(0xFF8E244D),
    scrim = Color(0xFF050203),
    background = Color(0xFFFCF6F8),
    surface = Color(0xFFFCF6F8),
    surfaceDim = Color(0xFFE3D4D8),
    surfaceBright = Color(0xFFFFFDFD),
    surfaceContainerLowest = Color(0xFFFFFEFE),
    surfaceContainerLow = Color(0xFFF8EFF2),
    surfaceContainer = Color(0xFFF3E7EB),
    surfaceContainerHigh = Color(0xFFECE0E4),
    surfaceContainerHighest = Color(0xFFE5D7DC),
    surfaceVariant = Color(0xFFEEE0E4),
    inverseSurface = Color(0xFF372C30),
    inverseOnSurface = Color(0xFFFBF0F3),
    primaryFixed = Color(0xFFFFD8E4), primaryFixedDim = Color(0xFFFF9EC0),
    onPrimaryFixed = Color(0xFF3F061E), onPrimaryFixedVariant = Color(0xFF72193B),
    secondaryFixed = Color(0xFFF5DCE5), secondaryFixedDim = Color(0xFFDFBCC8),
    onSecondaryFixed = Color(0xFF2B151F), onSecondaryFixedVariant = Color(0xFF563E48),
    tertiaryFixed = Color(0xFFCFE5FF), tertiaryFixedDim = Color(0xFF9EC9F2),
    onTertiaryFixed = Color(0xFF052A47), onTertiaryFixedVariant = Color(0xFF1C4466),
)


package app.kairo.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

@Composable
fun KairoTheme(
    darkTheme: Boolean = true, // the caller passes the Settings choice (default: follow the phone)
    colorScheme: ColorScheme? = null, // from Settings (seed / wallpaper / contrast); null = default
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalKairoColors provides androidx.compose.runtime.remember(colorScheme, darkTheme) {
            (if (darkTheme) KairoDarkColorTokens else KairoLightColorTokens).themed(colorScheme ?: if (darkTheme) CherryDarkColors else CherryLightColors, darkTheme)
        },
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme ?: if (darkTheme) CherryDarkColors else CherryLightColors,
            motionScheme = MotionScheme.expressive(),
            typography = KairoTypography,
            shapes = KairoShapes,
            content = content,
        )
    }
}

/** Kairo-only tokens, read like MaterialTheme: `KairoTheme.colors.navBg`. */
object KairoTheme {
    val colors: KairoColors
        @Composable @ReadOnlyComposable
        get() = LocalKairoColors.current
}

private val LocalKairoColors = staticCompositionLocalOf { KairoDarkColorTokens }

/** design-system shape.md §1: small 8, medium 16, large 24 (extraSmall 4 and extraLarge 28 stay M3). */
val KairoShapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp))

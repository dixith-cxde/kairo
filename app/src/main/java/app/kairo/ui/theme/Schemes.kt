package app.kairo.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.android.material.color.utilities.Blend
import com.google.android.material.color.utilities.DynamicColor
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeExpressive
import com.google.android.material.color.utilities.SchemeTonalSpot
import app.kairo.data.settings.AppSettings
import app.kairo.data.settings.Contrast
import app.kairo.data.settings.Seed

/**
 * Builds the color scheme from settings: wallpaper (dynamic) colors or a seed, at a contrast level.
 * Design-system (2026-12-22): surfaces are the scheme's own tonal ladder (surface →
 * surfaceContainerLowest…Highest), tinted by the source colour, not neutral gray.
 */
@android.annotation.SuppressLint("RestrictedApi")
fun kairoScheme(context: Context, s: AppSettings, dark: Boolean): ColorScheme {
    val base = if (dark) KairoDarkColors else KairoLightColors
    val photo = if (ThemeLab.pick == null && s.photoColor && s.avatar != 0)
        PhotoScheme.scheme(context, s.avatar, dark, when (s.contrast) { Contrast.Standard -> 0.0; Contrast.Medium -> 0.5; Contrast.High -> 1.0 }, base) else null
    val contrast = when (s.contrast) { Contrast.Standard -> 0.0; Contrast.Medium -> 0.5; Contrast.High -> 1.0 }
    // Debug theme lab wins over everything while it's on (owner, 2026-12-19).
    val lab = ThemeLab.pick
    val accents: ColorScheme = if (lab != null) ThemeLab.dynamic(lab, dark, contrast).let { base.withAccents(it).withSurfaces(it) }
    else if (photo != null) photo else if (s.wallpaperColor && android.os.Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (s.seed == Seed.Default) {
        defaultScheme(dark, contrast)
    } else {
        val v = SeedSchemes.data.getValue(s.seed.name)[if (dark) 1 else 0][s.contrast.ordinal]
        val r = SeedSchemes.ROLES.mapIndexed { i, name -> name to Color(v[i]) }.toMap()
        base.copy(
            primary = r.getValue("primary"), onPrimary = r.getValue("onPrimary"),
            primaryContainer = r.getValue("primaryContainer"), onPrimaryContainer = r.getValue("onPrimaryContainer"),
            inversePrimary = r.getValue("inversePrimary"),
            secondary = r.getValue("secondary"), onSecondary = r.getValue("onSecondary"),
            secondaryContainer = r.getValue("secondaryContainer"), onSecondaryContainer = r.getValue("onSecondaryContainer"),
            tertiary = r.getValue("tertiary"), onTertiary = r.getValue("onTertiary"),
            tertiaryContainer = r.getValue("tertiaryContainer"), onTertiaryContainer = r.getValue("onTertiaryContainer"),
            error = r.getValue("error"), onError = r.getValue("onError"),
            errorContainer = r.getValue("errorContainer"), onErrorContainer = r.getValue("onErrorContainer"),
            outline = r.getValue("outline"), outlineVariant = r.getValue("outlineVariant"),
            onSurface = r.getValue("onSurface"), onBackground = r.getValue("onSurface"), onSurfaceVariant = r.getValue("onSurfaceVariant"),
            surfaceTint = r.getValue("primary"),
            primaryFixed = r.getValue("primaryFixed"), primaryFixedDim = r.getValue("primaryFixedDim"),
            onPrimaryFixed = r.getValue("onPrimaryFixed"), onPrimaryFixedVariant = r.getValue("onPrimaryFixedVariant"),
            secondaryFixed = r.getValue("secondaryFixed"), secondaryFixedDim = r.getValue("secondaryFixedDim"),
            onSecondaryFixed = r.getValue("onSecondaryFixed"), onSecondaryFixedVariant = r.getValue("onSecondaryFixedVariant"),
            tertiaryFixed = r.getValue("tertiaryFixed"), tertiaryFixedDim = r.getValue("tertiaryFixedDim"),
            onTertiaryFixed = r.getValue("onTertiaryFixed"), onTertiaryFixedVariant = r.getValue("onTertiaryFixedVariant"),
        ).let { it.withSurfaces(SchemeTonalSpot(Hct.fromInt(it.primary.toArgb()), dark, contrast)) }
    }
    // Error turns toward primary, at most 15°, so red sits with any theme and still reads as red
    // (what MDC's HarmonizedColors does for the error roles by default).
    val p = accents.primary.toArgb()
    fun turn(c: Color) = Color(Blend.harmonize(c.toArgb(), p))
    return accents.copy(
        error = turn(accents.error), onError = turn(accents.onError),
        errorContainer = turn(accents.errorContainer), onErrorContainer = turn(accents.onErrorContainer),
    )
}

/**
 * Kairo's own look (owner, 2026-12-24: the blue was bland): Material's Expressive scheme on a teal
 * seed, which gives amber accents, teal containers and slate surfaces. Amber stays clear of the
 * green for money in and the coral for overspending.
 */
@android.annotation.SuppressLint("RestrictedApi")
internal fun defaultScheme(dark: Boolean, contrast: Double = 0.0): ColorScheme =
    SchemeExpressive(Hct.fromInt(0xFF00666A.toInt()), dark, contrast).let { (if (dark) KairoDarkColors else KairoLightColors).withAccents(it).withSurfaces(it) }

/** This scheme with its surface roles (the tonal ladder) taken from a Material dynamic scheme. */
@android.annotation.SuppressLint("RestrictedApi")
internal fun ColorScheme.withSurfaces(ds: DynamicScheme): ColorScheme {
    val m = MaterialDynamicColors()
    fun c(d: DynamicColor) = Color(d.getArgb(ds))
    return copy(
        background = c(m.background()), onBackground = c(m.onBackground()),
        surface = c(m.surface()), onSurface = c(m.onSurface()), onSurfaceVariant = c(m.onSurfaceVariant()),
        surfaceDim = c(m.surfaceDim()), surfaceBright = c(m.surfaceBright()),
        surfaceContainerLowest = c(m.surfaceContainerLowest()), surfaceContainerLow = c(m.surfaceContainerLow()),
        surfaceContainer = c(m.surfaceContainer()), surfaceContainerHigh = c(m.surfaceContainerHigh()),
        surfaceContainerHighest = c(m.surfaceContainerHighest()), surfaceVariant = c(m.surfaceVariant()),
        inverseSurface = c(m.inverseSurface()), inverseOnSurface = c(m.inverseOnSurface()), scrim = c(m.scrim()),
    )
}

@file:SuppressLint("RestrictedApi")

package app.kairo.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.google.android.material.color.utilities.DynamicColor
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeContent
import com.google.android.material.color.utilities.SchemeExpressive
import com.google.android.material.color.utilities.SchemeFidelity
import com.google.android.material.color.utilities.SchemeFruitSalad
import com.google.android.material.color.utilities.SchemeMonochrome
import com.google.android.material.color.utilities.SchemeNeutral
import com.google.android.material.color.utilities.SchemeRainbow
import com.google.android.material.color.utilities.SchemeTonalSpot
import com.google.android.material.color.utilities.SchemeVibrant

/**
 * Debug-only theme lab (owner, 2026-12-19): try any seed with any of Material's official scheme
 * styles, live across the app. Every style here is one of the M3 dynamic-colour variants from
 * Google's material-color-utilities (shipped in MDC 1.13), the same ones Android offers as
 * wallpaper styles. Tonal spot is Android's default; Expressive and Vibrant are the bolder ones.
 * Surfaces come from the picked scheme's tonal ladder (see [kairoScheme]).
 */
object ThemeLab {
    enum class Style(val label: String) {
        TonalSpot("Tonal spot"), Vibrant("Vibrant"), Expressive("Expressive"), Fidelity("Fidelity"),
        Content("Content"), Rainbow("Rainbow"), FruitSalad("Fruit salad"), Neutral("Neutral"), Monochrome("Monochrome"),
    }

    /** Seeds to try: Kairo's Google blue and green first, then a spread round the hue wheel. */
    val seeds: List<Pair<String, Int>> = listOf(
        "Google blue" to 0xFF0B57D0.toInt(), "Google green" to 0xFF146C2E.toInt(), "Sky" to 0xFF0288D1.toInt(),
        "Teal" to 0xFF006A6A.toInt(), "Lime" to 0xFF5B8C00.toInt(), "Amber" to 0xFFF9A825.toInt(),
        "Orange" to 0xFFE8710A.toInt(), "Red" to 0xFFD93025.toInt(), "Rose" to 0xFFC2185B.toInt(),
        "M3 purple" to 0xFF6750A4.toInt(), "Indigo" to 0xFF3F51B5.toInt(), "Slate" to 0xFF607D8B.toInt(),
    )

    data class Pick(val seed: Int, val style: Style)

    /** The lab's pick, or null to use the normal Settings colours. Read in composition, so changes apply live. */
    var pick by mutableStateOf<Pick?>(null)
        private set

    fun init(context: Context) {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val p = context.getSharedPreferences("themelab", Context.MODE_PRIVATE)
        val style = Style.entries.firstOrNull { it.name == p.getString("style", null) } ?: return
        pick = Pick(p.getInt("seed", seeds[0].second), style)
    }

    fun set(context: Context, value: Pick?) {
        pick = value
        context.getSharedPreferences("themelab", Context.MODE_PRIVATE).edit().apply {
            if (value == null) clear() else putInt("seed", value.seed).putString("style", value.style.name)
        }.apply()
        (context.applicationContext as app.kairo.KairoApplication).themeTick.value++ // widgets follow
    }

    fun dynamic(p: Pick, dark: Boolean, contrast: Double): DynamicScheme {
        val h = Hct.fromInt(p.seed)
        return when (p.style) {
            Style.TonalSpot -> SchemeTonalSpot(h, dark, contrast)
            Style.Vibrant -> SchemeVibrant(h, dark, contrast)
            Style.Expressive -> SchemeExpressive(h, dark, contrast)
            Style.Fidelity -> SchemeFidelity(h, dark, contrast)
            Style.Content -> SchemeContent(h, dark, contrast)
            Style.Rainbow -> SchemeRainbow(h, dark, contrast)
            Style.FruitSalad -> SchemeFruitSalad(h, dark, contrast)
            Style.Neutral -> SchemeNeutral(h, dark, contrast)
            Style.Monochrome -> SchemeMonochrome(h, dark, contrast)
        }
    }
}

/** This scheme with its accent roles taken from a Material dynamic scheme (surfaces are left alone). */
internal fun ColorScheme.withAccents(ds: DynamicScheme): ColorScheme {
    val m = MaterialDynamicColors()
    fun c(d: DynamicColor) = Color(d.getArgb(ds))
    return copy(
        primary = c(m.primary()), onPrimary = c(m.onPrimary()),
        primaryContainer = c(m.primaryContainer()), onPrimaryContainer = c(m.onPrimaryContainer()),
        inversePrimary = c(m.inversePrimary()),
        secondary = c(m.secondary()), onSecondary = c(m.onSecondary()),
        secondaryContainer = c(m.secondaryContainer()), onSecondaryContainer = c(m.onSecondaryContainer()),
        tertiary = c(m.tertiary()), onTertiary = c(m.onTertiary()),
        tertiaryContainer = c(m.tertiaryContainer()), onTertiaryContainer = c(m.onTertiaryContainer()),
        error = c(m.error()), onError = c(m.onError()),
        errorContainer = c(m.errorContainer()), onErrorContainer = c(m.onErrorContainer()),
        outline = c(m.outline()), outlineVariant = c(m.outlineVariant()),
        surfaceTint = c(m.primary()),
        primaryFixed = c(m.primaryFixed()), primaryFixedDim = c(m.primaryFixedDim()),
        onPrimaryFixed = c(m.onPrimaryFixed()), onPrimaryFixedVariant = c(m.onPrimaryFixedVariant()),
        secondaryFixed = c(m.secondaryFixed()), secondaryFixedDim = c(m.secondaryFixedDim()),
        onSecondaryFixed = c(m.onSecondaryFixed()), onSecondaryFixedVariant = c(m.onSecondaryFixedVariant()),
        tertiaryFixed = c(m.tertiaryFixed()), tertiaryFixedDim = c(m.tertiaryFixedDim()),
        onTertiaryFixed = c(m.onTertiaryFixed()), onTertiaryFixedVariant = c(m.onTertiaryFixedVariant()),
    )
}

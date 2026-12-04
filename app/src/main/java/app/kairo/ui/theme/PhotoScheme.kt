@file:SuppressLint("RestrictedApi")

package app.kairo.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.google.android.material.color.utilities.DynamicColor
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.QuantizerCelebi
import com.google.android.material.color.utilities.Score
import com.google.android.material.color.utilities.SchemeContent
import java.io.File

/**
 * Colours from the profile photo (owner, 2026-12-04): Material's content-based dynamic colour, the
 * same pipeline as MDC's `DynamicColorsOptions.setContentBasedSource`: quantize the photo
 * (QuantizerCelebi, 128 colours), pick the best source colour (Score), and build a SchemeContent,
 * which keeps the scheme close to the photo's own colour. Only the accent roles are used; Kairo's
 * surfaces stay neutral gray (rule 3), see [kairoScheme].
 */
object PhotoScheme {
    private var cache: Pair<String, ColorScheme>? = null
    private var seedCache: Pair<Int, Int?>? = null

    /** The photo's source colour (ARGB), or null with no photo. Cached per avatar version. */
    fun seed(context: Context, version: Int): Int? {
        if (version == 0) return null
        seedCache?.let { (v, s) -> if (v == version) return s }
        val s = runCatching {
            val f = File(context.filesDir, "avatar.jpg")
            val full = BitmapFactory.decodeFile(f.path) ?: return@runCatching null
            // 128px is plenty to find the main colours, and keeps this quick on the main thread.
            val small = Bitmap.createScaledBitmap(full, 128, 128, true)
            val px = IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
            Score.score(QuantizerCelebi.quantize(px, 128)).firstOrNull()
        }.getOrNull()
        seedCache = version to s
        return s
    }

    /** The scheme for this photo, light or dark, at the chosen contrast (0, 0.5, 1). */
    fun scheme(context: Context, version: Int, dark: Boolean, contrast: Double, base: ColorScheme): ColorScheme? {
        val key = "$version/$dark/$contrast"
        cache?.let { (k, s) -> if (k == key) return s }
        val seed = seed(context, version) ?: return null
        val ds = SchemeContent(Hct.fromInt(seed), dark, contrast)
        val m = MaterialDynamicColors()
        fun c(d: DynamicColor) = Color(d.getArgb(ds))
        val out = base.copy(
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
        cache = key to out
        return out
    }

    /** A new photo: forget the old colours. */
    fun clear() { cache = null; seedCache = null }
}

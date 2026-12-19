@file:SuppressLint("RestrictedApi")

package app.kairo.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.material3.ColorScheme
import com.google.android.material.color.utilities.Hct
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
        val out = base.withAccents(ds)
        cache = key to out
        return out
    }

    /** A new photo: forget the old colours. */
    fun clear() { cache = null; seedCache = null }
}

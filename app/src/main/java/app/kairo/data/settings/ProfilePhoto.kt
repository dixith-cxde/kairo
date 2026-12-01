package app.kairo.data.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The profile photo: one square JPEG in the app's private files (never leaves the phone, rule §6).
 * The photo picker hands us a Uri we may read only for a while, so we copy it in, centre-cropped
 * and scaled to 512px (enough for the 120dp greeting avatar on a 3x screen).
 */
object ProfilePhoto {
    private const val SIDE = 512
    private fun file(context: Context) = File(context.filesDir, "avatar.jpg")

    /** Last decoded photo, keyed by the settings' avatar version, so four tab headers share one. */
    private var cached: Pair<Int, ImageBitmap>? = null

    suspend fun save(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                // Decode small: the shorter side lands near SIDE, keeping memory low for 50MP photos.
                val short = minOf(info.size.width, info.size.height)
                if (short > SIDE * 2) d.setTargetSampleSize(short / SIDE) // short side stays ≥ SIDE
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val side = minOf(src.width, src.height)
            val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            val out = if (side > SIDE) Bitmap.createScaledBitmap(square, SIDE, SIDE, true) else square
            file(context).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            cached = null
            true
        }.getOrDefault(false)
    }

    suspend fun remove(context: Context) = withContext(Dispatchers.IO) { file(context).delete(); cached = null }

    suspend fun load(context: Context, version: Int): ImageBitmap? {
        if (version == 0) return null
        cached?.let { (v, b) -> if (v == version) return b }
        return withContext(Dispatchers.IO) {
            runCatching { android.graphics.BitmapFactory.decodeFile(file(context).path)?.asImageBitmap() }.getOrNull()
        }?.also { cached = version to it }
    }

    /** Synchronous peek at the cache, so a header recomposing doesn't flash the initial first. */
    fun peek(version: Int): ImageBitmap? = cached?.takeIf { it.first == version }?.second
}

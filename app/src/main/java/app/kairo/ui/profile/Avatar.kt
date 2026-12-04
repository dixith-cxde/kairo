@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairo.R
import app.kairo.data.settings.ProfilePhoto

/** The profile's own shape (rule 7): the Cookie-9 the account button always had. */
val AvatarShape @Composable get() = MaterialShapes.Cookie9Sided.toShape()

/** Loads the saved photo for this avatar version (null while loading or when there is none). */
@Composable
fun rememberAvatarPhoto(version: Int): ImageBitmap? {
    val context = LocalContext.current
    val photo by produceState(ProfilePhoto.peek(version), version) { value = ProfilePhoto.load(context, version) }
    return photo
}

/**
 * You, on a Cookie-9: your photo, else your initial, else the person glyph. Without a photo it is
 * chip gray (owner, 2026-12-04: no green when there's nothing set), so it never competes with the
 * primary nav and +.
 */
@Composable
fun Avatar(name: String, version: Int, size: Dp, modifier: Modifier = Modifier, photo: ImageBitmap? = rememberAvatarPhoto(version)) {
    val c = MaterialTheme.colorScheme
    Box(modifier.size(size).clip(AvatarShape).background(app.kairo.ui.theme.KairoTheme.colors.chip), contentAlignment = Alignment.Center) {
        val initial = name.trim().firstOrNull()?.uppercaseChar()
        when {
            photo != null -> Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            initial != null -> Text(
                initial.toString(), color = c.onSurfaceVariant,
                style = MaterialTheme.typography.titleLargeEmphasized.merge(TextStyle(fontSize = (size.value * 0.42f).sp)),
            )
            else -> Icon(painterResource(R.drawable.ic_person_filled), null, tint = c.onSurfaceVariant,
                modifier = Modifier.size(size * 0.5f))
        }
    }
}

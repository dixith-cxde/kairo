@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.R
import app.kairo.data.settings.ProfilePhoto
import app.kairo.ui.common.LocalKairoApp
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/**
 * Your photo and name, used by the welcome's last page and the profile drawer. The photo is saved
 * as soon as it's picked (the system photo picker is already the confirm step; it needs no storage
 * permission); the name is hoisted so the caller decides when to save it.
 */
@Composable
fun ProfileEditor(name: String, onName: (String) -> Unit, modifier: Modifier = Modifier, onDone: (() -> Unit)? = null) {
    val app = LocalKairoApp.current
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by app.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val version = prefs?.avatar ?: 0
    var saving by remember { mutableStateOf(false) }
    // A new photo pops in on the spatial spring.
    val pop = remember { Animatable(1f) }
    val spring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        saving = true
        scope.launch {
            val ok = ProfilePhoto.save(context, uri)
            if (ok) app.settings.setAvatar(true)
            saving = false
            pop.snapTo(0.85f); pop.animateTo(1f, spring)
        }
    }
    fun choose() = pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Avatar(name, version, 120.dp, Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clickable(role = Role.Button, onClickLabel = "Choose a photo") { choose() })
            if (saving) LoadingIndicator(Modifier.size(56.dp))
            // Small solid badge: this is where the photo changes.
            Box(
                Modifier.align(Alignment.BottomEnd).size(40.dp).background(k.bg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(34.dp).background(c.primary, CircleShape).clickable(role = Role.Button, onClickLabel = "Choose a photo") { choose() },
                    contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_add_a_photo), null, tint = c.onPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = ::choose, shapes = ButtonDefaults.shapes()) { Text(if (version == 0) "Add photo" else "Change photo") }
            if (version != 0) TextButton(
                onClick = { scope.launch { ProfilePhoto.remove(context); app.settings.setAvatar(false) } },
                shapes = ButtonDefaults.shapes(),
            ) { Text("Remove") }
        }
        TextField(
            value = name, onValueChange = { onName(it.take(40)) }, singleLine = true,
            placeholder = { Text("Your name") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            shape = RoundedCornerShape(16.dp),
            textStyle = MaterialTheme.typography.titleMedium,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = k.item, unfocusedContainerColor = k.item,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

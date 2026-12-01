@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.settings.AppSettings
import app.kairo.ui.profile.Avatar
import app.kairo.ui.profile.ProfileSheet
import app.kairo.ui.theme.KairoTheme

/** Top of Settings: you (photo + name) and the local-only promise. Tap to edit in a drawer. */
@Composable
internal fun ProfileCard(s: AppSettings) {
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    var editing by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(k.item)
            .clickable(role = Role.Button, onClickLabel = "Edit profile") { editing = true }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Avatar(s.name, s.avatar, 64.dp)
        Column(Modifier.weight(1f)) {
            Text(s.name.ifBlank { "Add your name" }, style = MaterialTheme.typography.titleLargeEmphasized,
                color = if (s.name.isBlank()) c.primary else c.onSurface)
            Text("Stored on this phone · no account", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
        Icon(painterResource(R.drawable.ic_edit), null, tint = c.onSurfaceVariant)
    }
    if (editing) ProfileSheet(s.name) { editing = false }
}

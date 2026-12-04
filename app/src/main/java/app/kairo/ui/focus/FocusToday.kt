@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.focus

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.focus.FocusSessionEntity
import app.kairo.focus.OUT_GAVE_UP
import app.kairo.ui.theme.KairoTheme

/** A small label over a tabular number (canvas .zline). */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = c.onSurface, maxLines = 1)
    }
}

/**
 * A running session while its page is hidden (canvas .zrun), as plain detail on the screen, not a
 * card (owner, 2026-12-04): phase / time / item, and a small native wavy ring of the time spent.
 */
@Composable
fun MiniBar(face: ClockFace, item: FocusItem, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Open the focus timer", onClick = onOpen).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(face.phase, style = MaterialTheme.typography.labelLarge, color = c.primary)
            Text(face.time, style = MaterialTheme.typography.displayMediumEmphasized.copy(fontFeatureSettings = "tnum"), color = c.onSurface)
            Text(item.title, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(progress = { 1f - face.left }, color = c.primary, modifier = Modifier.fillMaxSize())
            Icon(painterResource(R.drawable.ic_open_in_full), null, Modifier.size(22.dp), tint = c.onSurfaceVariant)
        }
    }
}

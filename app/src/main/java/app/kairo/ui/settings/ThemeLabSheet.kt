@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@file:SuppressLint("RestrictedApi")

package app.kairo.ui.settings

import app.kairo.ui.common.KairoSheet

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kairo.ui.theme.KairoTheme
import app.kairo.ui.theme.ThemeLab
import com.google.android.material.color.utilities.MaterialDynamicColors

/**
 * Debug: try seed × style live (owner, 2026-12-19). The app behind the sheet changes as you tap;
 * the preview at the top shows the main roles. "Use Settings colours" turns the lab off.
 */
@Composable
internal fun ThemeLabSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val dark = k.bg.red < 0.5f
    val current = ThemeLab.pick
    var style by remember { mutableStateOf(current?.style ?: ThemeLab.Style.TonalSpot) }
    fun pick(seed: Int, s: ThemeLab.Style = style) = ThemeLab.set(context, ThemeLab.Pick(seed, s))

    KairoSheet(onDismissRequest = onDismiss, scrimColor = Color.Transparent) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Theme lab", style = MaterialTheme.typography.headlineSmallEmphasized, color = c.onSurface)

            // What the picked scheme looks like on real components.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {}, shapes = ButtonDefaults.shapes()) { Text("Primary") }
                FilledTonalButton(onClick = {}, shapes = ButtonDefaults.shapes()) { Text("Tonal") }
                OutlinedButton(onClick = {}, shapes = ButtonDefaults.shapes()) { Text("Outline") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoleChip(c.primaryContainer, c.onPrimaryContainer, "Primary")
                RoleChip(c.secondaryContainer, c.onSecondaryContainer, "Secondary")
                RoleChip(c.tertiaryContainer, c.onTertiaryContainer, "Tertiary")
                Switch(checked = true, onCheckedChange = {})
            }

            Text("Style", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ThemeLab.Style.entries.forEach { s ->
                    ToggleButton(checked = s == style, onCheckedChange = { style = s; pick(current?.seed ?: ThemeLab.seeds[0].second, s) }) {
                        Text(s.label)
                    }
                }
            }

            Text("Seed", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 4) {
                ThemeLab.seeds.forEach { (name, seed) ->
                    Swatch(name, ThemeLab.Pick(seed, style), dark, selected = current?.seed == seed && current.style == style) { pick(seed) }
                }
            }

            FilledTonalButton(
                onClick = { ThemeLab.set(context, null) }, enabled = current != null, shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Use Settings colours") }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.RoleChip(bg: Color, fg: Color, label: String) =
    Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
    }

/** A seed in this style: primary, secondary and tertiary as thirds of a circle, ringed when picked. */
@Composable
private fun Swatch(name: String, p: ThemeLab.Pick, dark: Boolean, selected: Boolean, onClick: () -> Unit) {
    val roles = remember(p, dark) {
        val ds = ThemeLab.dynamic(p, dark, 0.0); val m = MaterialDynamicColors()
        listOf(m.primary(), m.secondary(), m.tertiary()).map { Color(it.getArgb(ds)) }
    }
    Column(
        Modifier.size(width = 76.dp, height = 82.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.RadioButton, onClickLabel = name, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.size(52.dp).then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                .padding(if (selected) 6.dp else 2.dp).clip(CircleShape).drawBehind {
                    drawRect(roles[0], size = Size(size.width, size.height / 2))
                    drawRect(roles[1], Offset(0f, size.height / 2), Size(size.width / 2, size.height / 2))
                    drawRect(roles[2], Offset(size.width / 2, size.height / 2), Size(size.width / 2, size.height / 2))
                },
        )
        Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1)
    }
}


@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.kairo.ui.finance

import app.kairo.ui.common.KairoSheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.kairo.R
import app.kairo.data.model.ListColor
import app.kairo.data.money.MoneyRepository
import app.kairo.ui.common.rememberKeyboardCloser
import app.kairo.ui.money.CategoryIconChoices
import app.kairo.ui.money.categoryIcon
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

/**
 * New category drawer, in the New account sheet's style: name, Expense/Income (only when it isn't
 * already decided by the amount drawer), icon, colour; Cancel / Add. [onDone] gets the new id.
 */
@Composable
fun NewCategorySheet(money: MoneyRepository, income: Boolean?, onDismiss: () -> Unit, onDone: (id: Long, msg: String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val k = KairoTheme.colors
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val cats by money.categories.collectAsState(initial = emptyList())
    var name by rememberSaveable { mutableStateOf("") }
    var isIncome by rememberSaveable { mutableStateOf(income ?: false) }
    var icon by rememberSaveable { mutableStateOf(CategoryIconChoices.first()) }
    var color by rememberSaveable { mutableStateOf(ListColor.entries.first()) }
    val clash = cats.any { it.income == isIncome && it.name.equals(name.trim(), ignoreCase = true) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val closeKeyboard = rememberKeyboardCloser()
    fun close() = scope.launch { closeKeyboard(); sheet.hide() }.invokeOnCompletion { onDismiss() }
    KairoSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).imePadding()) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text("New category", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp, bottom = 16.dp))
                // Preview: the icon on its colour, then the name.
                Row(
                    Modifier.fillMaxWidth().background(k.item, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(40.dp).background(k.container(color), MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
                        Icon(painterResource(categoryIcon(icon)), null, tint = k.onContainer(color), modifier = Modifier.size(22.dp))
                    }
                    BasicTextField(
                        name, { if (it.length <= 30) name = it }, singleLine = true, cursorBrush = SolidColor(c.primary),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.weight(1f).padding(vertical = 10.dp).focusRequester(focus),
                        decorationBox = { inner -> Box { if (name.isEmpty()) Text("Name, e.g. Rent", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant); inner() } },
                    )
                }
                if (clash) Text("You already have this one", style = MaterialTheme.typography.bodySmall, color = c.error, modifier = Modifier.padding(start = 12.dp, top = 6.dp))
                if (income == null) Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Expense", true to "Income").forEach { (v, label) ->
                        FilterChip(
                            selected = isIncome == v, onClick = { isIncome = v }, label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.primary, selectedLabelColor = c.onPrimary),
                        )
                    }
                }
                Text("Icon", style = MaterialTheme.typography.titleSmall, color = c.primary, modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryIconChoices.forEach { ic ->
                        val on = ic == icon
                        Box(
                            Modifier.size(44.dp).clip(if (on) MaterialShapes.Cookie9Sided.toShape() else CircleShape)
                                .background(if (on) k.container(color) else k.item)
                                .clickable(role = Role.RadioButton) { icon = ic }
                                .semantics { contentDescription = ic.replace('_', ' '); selected = on },
                            contentAlignment = Alignment.Center,
                        ) { Icon(painterResource(categoryIcon(ic)), null, tint = if (on) k.onContainer(color) else c.onSurfaceVariant, modifier = Modifier.size(22.dp)) }
                    }
                }
                Text("Colour", style = MaterialTheme.typography.titleSmall, color = c.primary, modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ListColor.entries.forEach { co ->
                        val on = co == color
                        Box(
                            Modifier.size(40.dp).clip(if (on) RoundedCornerShape(12.dp) else CircleShape).background(k.accent(co))
                                .clickable(role = Role.RadioButton) { color = co }.semantics { contentDescription = co.name; selected = on },
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(painterResource(R.drawable.ic_check), null, tint = c.surface, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.Reject); close() }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).height(56.dp)) { Text("Cancel") }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm) // rule 9: save on a sheet
                        scope.launch {
                            val id = money.addCategory(name.trim(), icon, color, isIncome)
                            closeKeyboard(); sheet.hide(); onDone(id, "Category added")
                        }
                    },
                    enabled = name.isNotBlank() && !clash, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1.4f).height(56.dp),
                ) { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)); Text("  Add") }
            }
        }
    }
}

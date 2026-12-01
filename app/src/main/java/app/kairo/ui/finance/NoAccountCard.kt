@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import app.kairo.R
import app.kairo.ui.common.slowSpin

/**
 * First run on Finance (owner, 2026-12-01): with no account, nothing can be added, so say so once,
 * up top, with the one button that fixes it. Shown on Activity and Accounts until an account exists.
 */
@Composable
internal fun NoAccountCard(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val spin by slowSpin(40_000)
    Column(
        modifier.fillMaxWidth().padding(top = 12.dp).background(c.primaryContainer, RoundedCornerShape(28.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(56.dp).graphicsLayer { rotationZ = spin }.background(c.primary, MaterialShapes.Cookie9Sided.toShape()))
                Icon(painterResource(R.drawable.ic_account_balance_wallet_filled), null, tint = c.onPrimary, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Add your first account", style = MaterialTheme.typography.titleLargeEmphasized, color = c.onPrimaryContainer)
                Text("Every expense and income goes into one: bank, UPI, cash or card.", style = MaterialTheme.typography.bodyMedium, color = c.onPrimaryContainer)
            }
        }
        Button(onClick = onAdd, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp))
            Text("  Add account", style = MaterialTheme.typography.titleMediumEmphasized)
        }
    }
}

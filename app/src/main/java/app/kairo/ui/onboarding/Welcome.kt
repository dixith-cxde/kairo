@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.kairo.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import app.kairo.R
import app.kairo.ui.common.rememberKeyboardCloser
import app.kairo.ui.common.slowSpin
import app.kairo.ui.profile.ProfileEditor
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch

// Welcome: four pages (shape + title + body + three points), then "what should we call you?".

private class Page(val shape: RoundedPolygon, val icon: Int, val title: String, val body: String, val points: List<Pair<Int, String>>)

private val Pages = listOf(
    Page(MaterialShapes.Cookie9Sided, R.drawable.ic_checklist_filled, "Your day,\nin one place",
        "Tasks and your phone's calendar, side by side.",
        listOf(R.drawable.ic_task_alt to "Type naturally: \"gym tmrw 7am\"",
            R.drawable.ic_notifications to "Reminders that fire on time",
            R.drawable.ic_calendar_month to "Month, week and day views")),
    Page(MaterialShapes.Gem, R.drawable.ic_check_circle, "Habits\nthat stick",
        "Small daily wins, each with its own shape that fills in.",
        listOf(R.drawable.ic_check_circle to "Yes/no, count or timed goals",
            R.drawable.ic_today to "Your week at a glance",
            R.drawable.ic_timer to "A focus timer when you need it")),
    Page(MaterialShapes.Clover4Leaf, R.drawable.ic_account_balance_wallet_filled, "Money,\nwithout the noise",
        "Spending, accounts and bills in ₹ with Indian grouping.",
        listOf(R.drawable.ic_payments to "Add an expense in two taps",
            R.drawable.ic_repeat to "Bills that repeat",
            R.drawable.ic_drive_file_move to "Bring your Ivy Wallet history")),
    Page(MaterialShapes.Sunny, R.drawable.ic_lock, "Yours,\nand only yours",
        "Everything stays on this phone. No account, no tracking.",
        listOf(R.drawable.ic_person_filled to "No sign-in, ever",
            R.drawable.ic_lock to "Optional app lock",
            R.drawable.ic_bolt to "Widgets for your home screen")),
)

/** First run. [onDone] gets the name typed on the last page ("" if skipped). */
@Composable
fun WelcomeScreen(onDone: (name: String) -> Unit) {
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    val count = Pages.size + 1 // + the profile page
    val pager = rememberPagerState { count }
    val scope = rememberCoroutineScope()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val last = pager.currentPage == count - 1
    var name by rememberSaveable { mutableStateOf("") }
    val closeKeyboard = rememberKeyboardCloser()
    fun go(page: Int) = scope.launch { closeKeyboard(); pager.animateScrollToPage(page, animationSpec = spatial) }
    fun finish() { closeKeyboard(); onDone(name.trim()) }
    BackHandler(enabled = pager.currentPage > 0) { go(pager.currentPage - 1) }
    // No Surface here, so set the text color ourselves (it defaulted to black on the dark screen).
    CompositionLocalProvider(LocalContentColor provides c.onSurface) {
        Column(Modifier.fillMaxSize().background(k.bg).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                // Skip jumps to the name page, not past it: the greeting needs it (it's still optional there).
                if (!last) TextButton(onClick = { go(count - 1) }, shapes = ButtonDefaults.shapes()) { Text("Skip") }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i -> if (i < Pages.size) WelcomePage(Pages[i]) else NamePage(name, { name = it }, ::finish) }
            Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(count) { i ->
                    val w by animateDpAsState(if (i == pager.currentPage) 24.dp else 8.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dot")
                    Box(Modifier.padding(end = 6.dp).size(w, 8.dp).background(if (i == pager.currentPage) c.primary else c.outlineVariant, CircleShape))
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = { if (last) finish() else go(pager.currentPage + 1) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.height(56.dp)) {
                    val fx = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                    AnimatedContent(last, transitionSpec = { fadeIn(fx) togetherWith fadeOut(fx) }, label = "cta") {
                        Text(if (it) "Get started" else "Next", style = MaterialTheme.typography.titleMediumEmphasized)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(painterResource(R.drawable.ic_chevron_right), null)
                }
            }
        }
    }
}

/** The shape pops in on the slow spatial spring, then turns slowly (the ambient loop, rule §3). */
@Composable
private fun HeroShape(shape: RoundedPolygon, content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val spin by slowSpin(40_000)
    val pop = remember { Animatable(0.6f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { pop.animateTo(1f, spec) }
    Box(Modifier.size(168.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin }.background(c.primaryContainer, shape.toShape()))
        content()
    }
}

@Composable
private fun WelcomePage(p: Page) {
    val k = KairoTheme.colors
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        HeroShape(p.shape) { Icon(painterResource(p.icon), null, tint = c.onPrimaryContainer, modifier = Modifier.size(64.dp)) }
        Text(p.title, style = MaterialTheme.typography.displaySmallEmphasized, modifier = Modifier.padding(top = 12.dp))
        Text(p.body, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
        Column(Modifier.fillMaxWidth().background(k.item, RoundedCornerShape(24.dp)).padding(8.dp)) {
            p.points.forEach { (icon, text) ->
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).background(c.secondaryContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Icon(painterResource(icon), null, tint = c.onSecondaryContainer, modifier = Modifier.size(20.dp))
                    }
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun NamePage(name: String, onName: (String) -> Unit, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text("What should\nwe call you?", style = MaterialTheme.typography.displaySmallEmphasized)
        Text("For your greeting. It stays on this phone.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
        ProfileEditor(name, onName, Modifier.padding(top = 12.dp), onDone = onDone)
    }
}

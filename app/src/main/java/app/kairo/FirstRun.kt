package app.kairo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.ui.onboarding.TourOverlay
import app.kairo.ui.onboarding.WelcomeScreen
import app.kairo.ui.update.UpdatePrompt
import kotlinx.coroutines.launch

/**
 * Everything drawn over the app: the welcome pages (first run), each tab's spotlight tour (on its
 * first visit; Settings can replay them all) and the update offer (only when neither is up).
 */
@Composable
internal fun FirstRun(app: KairoApplication, homeTab: app.kairo.navigation.Tab?, sheetOpen: Boolean, onShowNav: () -> Unit) {
    val scope = rememberCoroutineScope()
    val prefs by app.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val p = prefs ?: return
    when {
        !p.onboarded -> WelcomeScreen { name -> scope.launch { app.settings.setName(name); app.settings.setOnboarded(true) } }
        // Each tab's own tour, the first time it's opened (homeTab: on a tab, nothing over it).
        homeTab != null && homeTab.name !in p.toursSeen && !sheetOpen -> key(homeTab) {
            // Scrolling may have tucked the nav away; some steps point at it.
            LaunchedEffect(Unit) { onShowNav() }
            TourOverlay(homeTab) { scope.launch { app.settings.setTourSeen(homeTab.name) } }
        }
        "Tasks" in p.toursSeen && !sheetOpen -> UpdatePrompt()
    }
}

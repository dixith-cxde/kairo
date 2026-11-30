package app.kairo.ui.common

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Drops focus and closes the keyboard. Called before a drawer hides or a page goes back: closing a
 * sheet (or leaving a page) while the keyboard was still up could leave the app blank and
 * unresponsive until you left and came back (owner report, 2026-11-30).
 */
@Composable
fun rememberKeyboardCloser(): () -> Unit {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(focus, keyboard) { { keyboard?.hide(); focus.clearFocus(force = true) } }
}

/**
 * Room under a page while the keyboard is up: [fraction] of the keyboard's height (owner,
 * 2026-11-30: the full height left too much empty space; 20% is enough).
 */
fun Modifier.imeSpace(fraction: Float = 0.2f): Modifier = composed {
    val d = LocalDensity.current
    val ime = WindowInsets.ime.getBottom(d)
    padding(bottom = with(d) { (ime * fraction).toDp() })
}

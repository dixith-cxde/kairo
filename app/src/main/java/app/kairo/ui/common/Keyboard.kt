package app.kairo.ui.common

import androidx.compose.runtime.Composable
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

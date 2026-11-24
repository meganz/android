package mega.privacy.android.feature.chat.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Returns the function that opens a bottom sheet of the chat room. The function hides the
 * keyboard and opens the sheet only after the keyboard is hidden, because a modal bottom sheet
 * that opens while the keyboard is visible can stay hidden or show at the top of the keyboard.
 *
 * @param navigate Opens the sheet of the key.
 */
@Composable
internal fun rememberChatRoomSheetOpener(navigate: (NavKey) -> Unit): (NavKey) -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val currentNavigate by rememberUpdatedState(navigate)
    return remember(focusManager, keyboardController, ime, density, coroutineScope) {
        { key ->
            focusManager.clearFocus()
            keyboardController?.hide()
            coroutineScope.launch {
                awaitKeyboardHidden(keyboardHeight = { ime.getBottom(density) })
                currentNavigate(key)
            }
        }
    }
}

/**
 * Suspends until [keyboardHeight] is 0 or until [timeout] has passed. The timeout makes sure that
 * the sheet opens when the keyboard does not report that it is hidden.
 *
 * @param keyboardHeight Height of the keyboard in pixels. It must read snapshot state, so that a
 * change of the height is observed.
 * @param timeout Maximum time to wait.
 */
internal suspend fun awaitKeyboardHidden(
    keyboardHeight: () -> Int,
    timeout: Duration = KEYBOARD_HIDE_TIMEOUT,
) {
    withTimeoutOrNull(timeout) { snapshotFlow(keyboardHeight).first { it == 0 } }
}

private val KEYBOARD_HIDE_TIMEOUT = 1.seconds

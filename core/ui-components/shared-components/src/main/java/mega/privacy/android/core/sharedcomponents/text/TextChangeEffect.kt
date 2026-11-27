package mega.privacy.android.core.sharedcomponents.text

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * Calls [onTextChange] each time the text of [state] changes, for example to clear an error
 * message when the user edits the input.
 *
 * [onTextChange] is not called for the text that [state] has when it is first composed, so that
 * the effect replaces the `onValueChange` callback of a value-based text field.
 *
 * The text is read in composition, not with `snapshotFlow`, because a `snapshotFlow` collector
 * that starts after the first edit takes that edit as its initial value and does not report it.
 *
 * @param state The state of the text field.
 * @param onTextChange Called with the new text.
 */
@Composable
fun TextChangeEffect(
    state: TextFieldState,
    onTextChange: (String) -> Unit,
) {
    val text = state.text.toString()
    val lastText = remember(state) { arrayOf(text) }
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    LaunchedEffect(text) {
        if (text != lastText[0]) {
            lastText[0] = text
            currentOnTextChange(text)
        }
    }
}

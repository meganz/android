package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop

/**
 * Creates the state of a text field whose text a ViewModel also holds and can change, for example
 * when it loads a saved text or clears the text after an action.
 *
 * Each user edit goes to [onTextChange]. When [text] changes to a value that is not the last text
 * that the field sent, the ViewModel changed it, so the field shows [text]. When [text] is the last
 * text that the field sent, it is an echo of an edit and it is ignored. A compare with the field
 * text is not used, because the field text is newer than the echo when the user types fast, and the
 * field would then lose the newer characters.
 *
 * [onTextChange] must update the ViewModel synchronously, so that the ViewModel text is the last
 * sent text until something else changes it.
 *
 * @param text The text that the ViewModel holds.
 * @param onTextChange Called with the full text after each edit.
 */
@Composable
fun rememberSyncedTextFieldState(
    text: String,
    onTextChange: (String) -> Unit,
): TextFieldState {
    val state = remember { TextFieldState(text) }
    var lastSentText by remember { mutableStateOf(text) }
    val currentOnTextChange by rememberUpdatedState(onTextChange)

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .drop(1)
            .collect {
                lastSentText = it
                currentOnTextChange(it)
            }
    }
    LaunchedEffect(text) {
        if (text != lastSentText && text != state.text.toString()) {
            state.setTextAndPlaceCursorAtEnd(text)
        }
    }
    return state
}

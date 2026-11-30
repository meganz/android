package mega.privacy.android.core.sharedcomponents.text

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * Creates the state of a text field whose text a ViewModel holds and can change, for example when
 * it clears a password after a failed login.
 *
 * Each user edit goes to [onTextChange]. When [text] changes to a value that is not the last text
 * of the field, the field shows [text], and [onTextChange] is not called for it. This is the
 * behavior of a value-based text field, which calls `onValueChange` for user edits only.
 *
 * When the ViewModel stores a changed version of an edit (for example the trimmed text) and [text]
 * stays the same, the field keeps the text that the user typed.
 *
 * The state is not saveable, because the ViewModel keeps the text and the text can be a password.
 *
 * @param text The text that the ViewModel holds.
 * @param onTextChange Called with the full text after each user edit.
 */
@Composable
fun rememberControlledTextFieldState(
    text: String,
    onTextChange: (String) -> Unit,
): TextFieldState {
    val state = remember { TextFieldState(text) }
    val lastText = remember { arrayOf(text) }
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    LaunchedEffect(text) {
        if (text != lastText[0]) {
            lastText[0] = text
            state.setTextAndPlaceCursorAtEnd(text)
        }
    }
    val fieldText = state.text.toString()
    LaunchedEffect(fieldText) {
        if (fieldText != lastText[0]) {
            lastText[0] = fieldText
            currentOnTextChange(fieldText)
        }
    }
    return state
}

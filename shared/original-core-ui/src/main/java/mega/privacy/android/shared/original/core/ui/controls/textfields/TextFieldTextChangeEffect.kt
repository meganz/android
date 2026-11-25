package mega.privacy.android.shared.original.core.ui.controls.textfields

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop

/**
 * Calls [onTextChange] with the full text each time the text of [state] changes.
 *
 * It is not called for the text that [state] has when the effect starts, so that showing or
 * restoring a screen does not send a change that the user did not make.
 *
 * @param state The state of the text field.
 * @param onTextChange Called with the new text.
 */
@Composable
fun TextFieldTextChangeEffect(
    state: TextFieldState,
    onTextChange: (String) -> Unit,
) {
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .drop(1)
            .collect { currentOnTextChange(it) }
    }
}

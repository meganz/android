package mega.privacy.android.feature.photos.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import mega.android.core.ui.components.dialogs.BasicInputDialog
import mega.privacy.android.core.sharedcomponents.text.TextChangeEffect
import mega.privacy.android.shared.resources.R as sharedR

@Composable
fun EditVideoPlaylistDialog(
    handle: Long,
    title: String,
    positiveButtonText: String,
    onConfirm: (Long, String) -> Unit,
    resetErrorMessage: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    initialInputText: String = "",
    inputPlaceHolderText: () -> String = { "" },
    errorText: String? = null,
) {
    val state = rememberSaveable(
        inputs = arrayOf(initialInputText),
        saver = TextFieldState.Saver,
    ) {
        TextFieldState(initialInputText, TextRange(0, initialInputText.length))
    }
    TextChangeEffect(state) { resetErrorMessage() }

    BasicInputDialog(
        modifier = modifier,
        title = title,
        positiveButtonText = positiveButtonText,
        negativeButtonText = stringResource(id = sharedR.string.general_dialog_cancel_button),
        state = state,
        placeholder = inputPlaceHolderText(),
        onPositiveButtonClicked = {
            resetErrorMessage()
            val finalTitle = state.text.toString().trim().ifBlank { inputPlaceHolderText().trim() }
            onConfirm(handle, finalTitle)

        },
        onNegativeButtonClicked = {
            resetErrorMessage()
            onDismiss()
        },
        onDismiss = {
            resetErrorMessage()
            onDismiss()
        },
        errorText = errorText,
        capitalization = KeyboardCapitalization.Sentences,
    )
}

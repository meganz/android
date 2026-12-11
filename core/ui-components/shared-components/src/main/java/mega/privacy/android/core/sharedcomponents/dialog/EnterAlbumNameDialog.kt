package mega.privacy.android.core.sharedcomponents.dialog

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import mega.android.core.ui.components.dialogs.BasicInputDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.sharedcomponents.text.TextChangeEffect
import mega.privacy.android.shared.resources.R as sharedResR

/**
 * Dialog prompting the user for an album name. Shared across features that create albums
 * (e.g. the Photos albums screen and the Home "Do more with MEGA" widget).
 */
@Composable
fun EnterAlbumNameDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    resetErrorMessage: () -> Unit,
    positiveButtonText: String,
    modifier: Modifier = Modifier,
    name: String = "",
    errorText: String? = null,
    defaultSuggestion: () -> String = { "" },
) {
    val state = rememberSaveable(name, saver = TextFieldState.Saver) {
        TextFieldState(name, TextRange(name.length))
    }

    TextChangeEffect(state) { resetErrorMessage() }

    BasicInputDialog(
        modifier = modifier,
        title = stringResource(sharedResR.string.media_add_new_album_dialog_title),
        positiveButtonText = positiveButtonText,
        negativeButtonText = stringResource(sharedResR.string.general_dialog_cancel_button),
        state = state,
        onPositiveButtonClicked = {
            resetErrorMessage()
            val finalName = state.text.toString().trim().ifBlank { defaultSuggestion().trim() }
            onConfirm(finalName)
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
        placeholder = defaultSuggestion(),
        capitalization = KeyboardCapitalization.Sentences,
        inputTransformation = AlbumNameInputTransformation,
    )
}

@CombinedThemePreviews
@Composable
private fun EnterAlbumNameDialogPreview() {
    AndroidThemeForPreviews {
        EnterAlbumNameDialog(
            onConfirm = {},
            onDismiss = {},
            resetErrorMessage = {},
            positiveButtonText = ""
        )
    }
}

/**
 * Rejects an edit that makes an album name longer than [MAX_ALBUM_NAME_LENGTH] characters, the
 * same as the legacy album dialog. Pass it as `inputTransformation` of `BasicInputDialog`.
 */
val AlbumNameInputTransformation: InputTransformation =
    InputTransformation.maxLength(MAX_ALBUM_NAME_LENGTH)

/**
 * Maximum length of an album name, in characters
 */
const val MAX_ALBUM_NAME_LENGTH = 250

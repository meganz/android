package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.dialogs.BasicDialogButton
import mega.android.core.ui.components.inputfields.TextInputField
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.sharedcomponents.text.TextChangeEffect
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Dialog to change the first name and the last name of the account.
 *
 * @param firstName current first name, set in the first name field when the dialog opens.
 * @param lastName current last name, set in the last name field when the dialog opens.
 * @param onConfirm invoked with the new first name and last name when both are not empty.
 * @param onDismiss invoked when the dialog is cancelled or dismissed.
 * @param modifier
 */
@Composable
internal fun ChangeNameDialog(
    firstName: String,
    lastName: String,
    onConfirm: (firstName: String, lastName: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstNameState = rememberTextFieldState(firstName)
    val lastNameState = rememberTextFieldState(lastName)
    var firstNameError by rememberSaveable { mutableStateOf<Int?>(null) }
    var lastNameError by rememberSaveable { mutableStateOf<Int?>(null) }
    val focusRequester = remember { FocusRequester() }

    TextChangeEffect(firstNameState) { firstNameError = null }
    TextChangeEffect(lastNameState) { lastNameError = null }

    val onSave = {
        firstNameError = sharedR.string.edit_profile_enter_first_name_error
            .takeIf { firstNameState.text.isEmpty() }
        lastNameError = sharedR.string.edit_profile_enter_last_name_error
            .takeIf { lastNameState.text.isEmpty() }
        if (firstNameError == null && lastNameError == null) {
            onConfirm(firstNameState.text.toString(), lastNameState.text.toString())
        }
    }

    BasicDialog(
        modifier = modifier.testTag(CHANGE_NAME_DIALOG_TAG),
        title = stringResource(sharedR.string.edit_profile_change_name_title),
        buttons = persistentListOf(
            BasicDialogButton(
                text = stringResource(sharedR.string.general_dialog_cancel_button),
                onClick = onDismiss,
            ),
            BasicDialogButton(
                text = stringResource(sharedR.string.general_action_save),
                onClick = onSave,
            ),
        ),
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextInputField(
                state = firstNameState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag(CHANGE_NAME_DIALOG_FIRST_NAME_TAG),
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
                label = stringResource(sharedR.string.general_first_name),
                errorText = firstNameError?.let { stringResource(it) },
                inputTransformation = TruncateNameInputTransformation,
            )
            TextInputField(
                state = lastNameState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(CHANGE_NAME_DIALOG_LAST_NAME_TAG),
                keyboardType = KeyboardType.Text,
                label = stringResource(sharedR.string.general_last_name),
                errorText = lastNameError?.let { stringResource(it) },
                inputTransformation = TruncateNameInputTransformation,
            )
        }
    }

    LaunchedEffect(Unit) {
        // requestFocus() throws IllegalStateException when the FocusRequester is not attached yet.
        runCatching { focusRequester.requestFocus() }
    }
}

/**
 * Removes the characters after [MAX_NAME_LENGTH], so that a pasted text that is too long is cut
 * instead of rejected.
 */
private val TruncateNameInputTransformation = InputTransformation {
    if (length > MAX_NAME_LENGTH) replace(MAX_NAME_LENGTH, length, "")
}

@CombinedThemePreviews
@Composable
private fun ChangeNameDialogPreview() {
    AndroidThemeForPreviews {
        ChangeNameDialog(
            firstName = "Alice",
            lastName = "Anderson",
            onConfirm = { _, _ -> },
            onDismiss = {},
        )
    }
}

/**
 * Maximum length of the first name and the last name, in characters
 */
internal const val MAX_NAME_LENGTH = 40

internal const val CHANGE_NAME_DIALOG_TAG = "change_name_dialog"
internal const val CHANGE_NAME_DIALOG_FIRST_NAME_TAG = "change_name_dialog:input_first_name"
internal const val CHANGE_NAME_DIALOG_LAST_NAME_TAG = "change_name_dialog:input_last_name"

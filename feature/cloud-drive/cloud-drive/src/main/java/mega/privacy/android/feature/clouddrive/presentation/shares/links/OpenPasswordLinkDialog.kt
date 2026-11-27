package mega.privacy.android.feature.clouddrive.presentation.shares.links

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.dialogs.PasswordInputDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.sharedcomponents.text.TextChangeEffect
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Open password link dialog
 */
@Composable
fun OpenPasswordLinkDialog(
    passwordProtectedLink: String,
    onDismiss: () -> Unit,
    onNavigateToFileLink: (String) -> Unit,
    onNavigateToFolderLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OpenPasswordLinkViewModel = hiltViewModel(),
) {
    var password by remember { mutableStateOf("") }
    val viewState by viewModel.uiState.collectAsStateWithLifecycle()

    EventEffect(
        viewState.decryptedLinkEvent,
        onConsumed = viewModel::consumeDecryptedLinkEvent,
    ) {
        when (it) {
            is DecryptedLink.FileLink -> onNavigateToFileLink(it.link)
            is DecryptedLink.FolderLink -> onNavigateToFolderLink(it.link)
        }
    }
    OpenPasswordLinkDialog(
        password = password,
        errorText = if (viewState.errorMessage) stringResource(sharedR.string.password_dialog_error) else null,
        onValueChanged = {
            viewModel.resetError()
            password = it
        },
        onConfirm = {
            viewModel.decryptPasswordProtectedLink(passwordProtectedLink, password)
        },
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

@Composable
internal fun OpenPasswordLinkDialog(
    password: String,
    errorText: String?,
    onValueChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Not saveable, because the caller does not keep the password across a configuration change.
    val state = remember { TextFieldState(password) }

    TextChangeEffect(state) { onValueChanged(it) }

    PasswordInputDialog(
        modifier = modifier.testTag(OPEN_PASSWORD_TAG),
        title = stringResource(sharedR.string.pdf_viewer_dialog_title_enter_password),
        description = stringResource(sharedR.string.link_password_dialog_message),
        positiveButtonText = stringResource(sharedR.string.general_decrypt),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        errorText = errorText,
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
        state = state,
    )
}

@CombinedThemePreviews
@Composable
private fun PreviewCannotVerifyContactDialog() {
    AndroidThemeForPreviews {
        OpenPasswordLinkDialog("", {}, {}, {})
    }
}

internal const val OPEN_PASSWORD_TAG = "open_password_dialog"
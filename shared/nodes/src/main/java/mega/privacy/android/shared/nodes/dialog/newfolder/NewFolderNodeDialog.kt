package mega.privacy.android.shared.nodes.dialog.newfolder

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.dialogs.BasicInputDialog
import mega.privacy.android.core.sharedcomponents.text.TextChangeEffect
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.exception.DotNameException
import mega.privacy.android.domain.exception.DoubleDotNameException
import mega.privacy.android.domain.exception.EmptyNodeNameException
import mega.privacy.android.domain.exception.InvalidNodeNameException
import mega.privacy.android.domain.exception.NodeNameAlreadyExistsException
import mega.privacy.android.shared.nodes.R as NodesR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Composable function to show a new folder creation dialog.
 *
 * @param viewModel The ViewModel for the dialog
 * @param parentNode The parent node ID where the folder will be created
 * @param modifier Modifier to be applied to the dialog
 * @param onDismiss Callback when dialog is dismissed
 */
@Composable
fun NewFolderNodeDialog(
    parentNode: NodeId,
    onCreateFolder: (NodeId?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NewFolderNodeDialogViewModel = hiltViewModel(),
    onDismiss: () -> Unit = {},
) {
    val resources = LocalResources.current
    val dialogState by viewModel.uiState.collectAsStateWithLifecycle()
    val state = rememberTextFieldState()
    var errorMessage by remember { mutableStateOf<String?>(null) }

    TextChangeEffect(state) { errorMessage = null }

    EventEffect(
        event = dialogState.folderCreatedEvent,
        onConsumed = viewModel::clearFolderCreatedEvent,
    ) {
        onCreateFolder(it)
    }

    EventEffect(
        event = dialogState.dismissOnDisconnectionEvent,
        onConsumed = viewModel::clearDismissOnDisconnectionEvent,
    ) {
        onDismiss()
    }

    EventEffect(
        event = dialogState.errorEvent,
        onConsumed = viewModel::clearError
    ) {
        errorMessage = when (it) {
            is EmptyNodeNameException -> resources.getString(sharedR.string.general_invalid_string)
            is DotNameException -> resources.getString(sharedR.string.general_invalid_dot_name_warning)
            is DoubleDotNameException -> resources.getString(sharedR.string.general_invalid_double_dot_name_warning)
            is InvalidNodeNameException -> resources.getString(
                sharedR.string.general_invalid_characters_defined, INVALID_CHARACTERS
            )

            is NodeNameAlreadyExistsException -> resources.getString(NodesR.string.same_item_name_warning)
            else -> null
        }
    }

    BasicInputDialog(
        title = stringResource(id = sharedR.string.general_new_folder),
        modifier = modifier.testTag(NEW_FOLDER_NODE_DIALOG_TAG),
        inputLabel = stringResource(id = sharedR.string.create_new_folder_dialog_hint_text),
        state = state,
        errorText = errorMessage,
        positiveButtonText = stringResource(id = sharedR.string.general_create_label),
        onPositiveButtonClicked = {
            viewModel.createFolder(
                folderName = state.text.toString(),
                parentNodeId = parentNode,
            )
        },
        negativeButtonText = stringResource(id = sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        keyboardType = KeyboardType.Text,
        capitalization = KeyboardCapitalization.Sentences,
        onDismiss = onDismiss,
    )
}

internal const val NEW_FOLDER_NODE_DIALOG_TAG = "new_folder_node:dialog"

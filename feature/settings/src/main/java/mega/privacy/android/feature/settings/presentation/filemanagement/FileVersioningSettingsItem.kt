package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.settings.SettingsToggleItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.filemanagement.model.FileVersioningSettingsUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Row of the Files and media settings screen that turns file versioning on or off for the
 * account.
 */
internal object FileVersioningSettingsItem : SettingsItem {
    override val key = FILE_VERSIONING_SETTINGS_ITEM_KEY
    override val preferredOrdinal = FileManagementSettingsOrdinal.FILE_VERSIONING
    override val section = FileManagementSettingsSection.FileVersions

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        val viewModel = hiltViewModel<FileVersioningSettingsViewModel>(key = key)
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        FileVersioningSettingsRow(
            uiState = uiState,
            onFileVersioningChanged = viewModel::setFileVersioningEnabled,
            modifier = modifier,
        )
    }
}

/**
 * Toggle row of the file versioning setting.
 *
 * The user must confirm before file versioning is turned off, because the account then keeps no
 * previous version of a file that is replaced. The toggle is disabled until the value is
 * available, and while the device is offline, because the setting is saved on the server.
 */
@Composable
internal fun FileVersioningSettingsRow(
    uiState: FileVersioningSettingsUiState,
    onFileVersioningChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDisableConfirmation by rememberSaveable { mutableStateOf(false) }
    val data = uiState as? FileVersioningSettingsUiState.Data
    SettingsToggleItem(
        key = FILE_VERSIONING_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.settings_file_versioning_title),
        subtitle = stringResource(sharedR.string.settings_file_versioning_description),
        checked = data?.isFileVersioningEnabled ?: false,
        enabled = data?.isConnected == true,
        modifier = modifier,
        onSettingsChanged = { _, checked ->
            if (checked) {
                onFileVersioningChanged(true)
            } else {
                showDisableConfirmation = true
            }
        },
    )
    if (showDisableConfirmation) {
        DisableFileVersioningConfirmationDialog(
            onConfirm = {
                showDisableConfirmation = false
                onFileVersioningChanged(false)
            },
            onDismiss = { showDisableConfirmation = false },
        )
    }
}

/**
 * Dialog that asks the user to confirm that file versioning is turned off.
 */
@Composable
internal fun DisableFileVersioningConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(DISABLE_FILE_VERSIONING_CONFIRMATION_DIALOG_TAG),
        title = stringResource(sharedR.string.settings_disable_file_versioning_dialog_title),
        description = stringResource(sharedR.string.settings_disable_file_versioning_dialog_message),
        positiveButtonText = stringResource(
            sharedR.string.settings_disable_file_versioning_dialog_confirm_button
        ),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@CombinedThemePreviews
@Composable
private fun FileVersioningSettingsRowPreview() {
    AndroidThemeForPreviews {
        FileVersioningSettingsRow(
            uiState = FileVersioningSettingsUiState.Data(
                isFileVersioningEnabled = true,
                isConnected = true,
            ),
            onFileVersioningChanged = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun DisableFileVersioningConfirmationDialogPreview() {
    AndroidThemeForPreviews {
        DisableFileVersioningConfirmationDialog(onConfirm = {}, onDismiss = {})
    }
}

internal const val FILE_VERSIONING_SETTINGS_ITEM_KEY = "file_versioning"
internal const val DISABLE_FILE_VERSIONING_CONFIRMATION_DIALOG_TAG =
    "file_versioning_settings:disable_confirmation_dialog"

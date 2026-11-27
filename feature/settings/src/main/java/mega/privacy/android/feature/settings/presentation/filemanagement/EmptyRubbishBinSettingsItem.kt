package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.feature.settings.presentation.filemanagement.model.EmptyRubbishBinSettingsUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsOrdinal
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Row of the Files and media settings screen that permanently removes all the items from the
 * Rubbish bin.
 */
internal object EmptyRubbishBinSettingsItem : SettingsItem {
    override val key = EMPTY_RUBBISH_BIN_SETTINGS_ITEM_KEY
    override val preferredOrdinal = FileManagementSettingsOrdinal.RUBBISH_BIN
    override val section = FileManagementSettingsSection.RubbishBin

    @Composable
    override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
        val viewModel = hiltViewModel<EmptyRubbishBinSettingsViewModel>(key = key)
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        EmptyRubbishBinSettingsRow(
            uiState = uiState,
            onEmptyRubbishBinConfirmed = viewModel::emptyRubbishBin,
            modifier = modifier,
        )
    }
}

/**
 * Row that shows the storage that the Rubbish bin uses. A click on the row asks the user to
 * confirm before the Rubbish bin is emptied, because the items cannot be restored after that.
 *
 * The row is disabled when the device is offline, because the Rubbish bin is emptied on the server.
 */
@Composable
internal fun EmptyRubbishBinSettingsRow(
    uiState: EmptyRubbishBinSettingsUiState,
    onEmptyRubbishBinConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showConfirmation by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    SettingsNavigationItem(
        key = EMPTY_RUBBISH_BIN_SETTINGS_ITEM_KEY,
        title = stringResource(sharedR.string.empty_rubbish_bin_menu),
        subtitle = uiState.usedRubbishInBytes?.let {
            stringResource(
                sharedR.string.settings_rubbish_bin_currently_using,
                formatFileSize(it, context),
            )
        } ?: stringResource(sharedR.string.settings_value_calculating),
        enabled = uiState.isConnected,
        modifier = modifier,
        onClicked = { showConfirmation = true },
    )
    if (showConfirmation) {
        EmptyRubbishBinConfirmationDialog(
            onConfirm = {
                showConfirmation = false
                onEmptyRubbishBinConfirmed()
            },
            onDismiss = { showConfirmation = false },
        )
    }
}

/**
 * Dialog that asks the user to confirm that all the items in the Rubbish bin are permanently
 * removed.
 */
@Composable
internal fun EmptyRubbishBinConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(EMPTY_RUBBISH_BIN_CONFIRMATION_DIALOG_TAG),
        title = stringResource(sharedR.string.empty_rubbish_bin_menu),
        description = stringResource(sharedR.string.remove_all_rubbish_bin_confirmation),
        positiveButtonText = stringResource(sharedR.string.general_clear),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@CombinedThemePreviews
@Composable
private fun EmptyRubbishBinSettingsRowPreview() {
    AndroidThemeForPreviews {
        EmptyRubbishBinSettingsRow(
            uiState = EmptyRubbishBinSettingsUiState(
                usedRubbishInBytes = 1_288_490_189L,
                isConnected = true,
            ),
            onEmptyRubbishBinConfirmed = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun EmptyRubbishBinConfirmationDialogPreview() {
    AndroidThemeForPreviews {
        EmptyRubbishBinConfirmationDialog(onConfirm = {}, onDismiss = {})
    }
}

internal const val EMPTY_RUBBISH_BIN_SETTINGS_ITEM_KEY = "empty_rubbish_bin"
internal const val EMPTY_RUBBISH_BIN_CONFIRMATION_DIALOG_TAG =
    "empty_rubbish_bin_settings:confirmation_dialog"

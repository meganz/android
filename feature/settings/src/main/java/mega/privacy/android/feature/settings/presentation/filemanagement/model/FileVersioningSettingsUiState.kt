package mega.privacy.android.feature.settings.presentation.filemanagement.model

import androidx.compose.runtime.Stable

/**
 * UI state of the File versioning row of the Files and media settings screen.
 */
@Stable
sealed interface FileVersioningSettingsUiState {

    /**
     * The current value of the setting is not available yet.
     */
    data object Loading : FileVersioningSettingsUiState

    /**
     * The current value of the setting is available.
     *
     * @property isFileVersioningEnabled true if the account keeps the previous versions of a file
     * @property isConnected true if the device is connected to the internet. The setting can be
     * changed only when it is, because the setting is saved on the server.
     */
    data class Data(
        val isFileVersioningEnabled: Boolean,
        val isConnected: Boolean,
    ) : FileVersioningSettingsUiState
}

package mega.privacy.android.feature.settings.presentation.filemanagement.model

import androidx.compose.runtime.Stable

/**
 * UI state of the Empty Rubbish bin row of the Files and media settings screen.
 *
 * @property usedRubbishInBytes Storage that the items in the Rubbish bin use, in bytes, or null
 * until the storage detail of the account is available
 * @property isConnected true if the device is connected to the internet. The Rubbish bin can be
 * emptied only when it is.
 */
@Stable
data class EmptyRubbishBinSettingsUiState(
    val usedRubbishInBytes: Long?,
    val isConnected: Boolean,
)

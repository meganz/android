package mega.privacy.android.feature.settings.presentation.appearance.model

import androidx.compose.runtime.Stable

/**
 * UI state of the Hide recent activity row of the Appearance settings screen.
 */
@Stable
sealed interface HideRecentActivitySettingsUiState {

    /**
     * The current value of the setting is not available yet.
     */
    data object Loading : HideRecentActivitySettingsUiState

    /**
     * The current value of the setting is available.
     *
     * @property isRecentActivityHidden true if the Home screen hides the recent activity
     */
    data class Data(
        val isRecentActivityHidden: Boolean,
    ) : HideRecentActivitySettingsUiState
}

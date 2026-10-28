package mega.privacy.android.feature.myaccount.presentation.settings.model

import androidx.compose.runtime.Stable
import mega.privacy.android.shared.account.presentation.model.AvatarContent

/**
 * UI state of the My account item on the settings landing screen.
 */
@Stable
sealed interface MyAccountSettingsItemUiState {

    /**
     * The account details are not available yet.
     */
    data object Loading : MyAccountSettingsItemUiState

    /**
     * The account details are available.
     *
     * @property name Full name of the user, or the email when the user has no full name
     * @property email Email of the user
     * @property avatarContent Avatar of the user
     */
    data class Data(
        val name: String,
        val email: String,
        val avatarContent: AvatarContent,
    ) : MyAccountSettingsItemUiState
}

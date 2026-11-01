package mega.privacy.android.app.presentation.settings.compose.home.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Settings ui state
 */
@Immutable
sealed interface SettingsHomeState {
    val rootItems: ImmutableList<SettingsItem>

    /**
     * Loading
     */
    data class Loading(
        override val rootItems: ImmutableList<SettingsItem>,
    ) : SettingsHomeState

    /**
     * Data
     *
     * @property myAccountState
     */
    data class Data(
        val myAccountState: MyAccountSettingsState,
        override val rootItems: ImmutableList<SettingsItem>,
    ) : SettingsHomeState
}

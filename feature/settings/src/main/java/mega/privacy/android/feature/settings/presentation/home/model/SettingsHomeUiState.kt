package mega.privacy.android.feature.settings.presentation.home.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * UI state for the settings landing screen.
 *
 * @property myAccountItem Item of the "My account" section, or null if no feature contributes it
 * @property featureItems Items of the "Features" section, sorted by [SettingsItem.preferredOrdinal]
 * @property moreItems Items of the "More" section, in the order to show them
 * @property logoutEvent Event that opens the next step of the logout flow
 */
@Stable
data class SettingsHomeUiState(
    val myAccountItem: SettingsItem?,
    val featureItems: ImmutableList<SettingsItem>,
    val moreItems: ImmutableList<SettingsItem>,
    val logoutEvent: StateEventWithContent<LogoutStep>,
)

package mega.privacy.android.feature.settings.presentation.home.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.feature.settings.presentation.section.model.SettingsSectionUiState

/**
 * UI state for the settings landing screen.
 *
 * @property sections Sections of the screen that have items, in the order to show them
 * @property logoutEvent Event that opens the next step of the logout flow
 */
@Stable
data class SettingsHomeUiState(
    val sections: ImmutableList<SettingsSectionUiState>,
    val logoutEvent: StateEventWithContent<LogoutStep>,
)

package mega.privacy.android.feature.settings.presentation.list.model

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.feature.settings.presentation.section.model.SettingsSectionUiState
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * UI state for a settings screen that shows a list of [SettingsItem] rows, for example the
 * Security settings screen.
 *
 * @property sections Sections of the screen that have items, in the order to show them
 */
@Stable
data class SettingsItemListUiState(
    val sections: ImmutableList<SettingsSectionUiState>,
)

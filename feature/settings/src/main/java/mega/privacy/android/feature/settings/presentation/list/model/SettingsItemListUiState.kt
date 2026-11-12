package mega.privacy.android.feature.settings.presentation.list.model

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * UI state for a settings screen that shows a list of [SettingsItem] rows, for example the
 * Security settings screen.
 *
 * @property items Items of the screen, sorted by [SettingsItem.preferredOrdinal]
 */
@Stable
data class SettingsItemListUiState(
    val items: ImmutableList<SettingsItem>,
)

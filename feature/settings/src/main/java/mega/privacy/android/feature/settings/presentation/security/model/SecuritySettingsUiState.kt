package mega.privacy.android.feature.settings.presentation.security.model

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * UI state for the Security settings screen.
 *
 * @property items Items of the screen, sorted by [SettingsItem.preferredOrdinal]
 */
@Stable
data class SecuritySettingsUiState(
    val items: ImmutableList<SettingsItem>,
)

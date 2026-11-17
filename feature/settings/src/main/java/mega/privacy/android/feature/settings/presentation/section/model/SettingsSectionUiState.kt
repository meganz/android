package mega.privacy.android.feature.settings.presentation.section.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.navigation.contract.settings.SettingsSection

/**
 * UI state of one section of a settings screen.
 *
 * @property section Section that this state shows
 * @property titleId String resource of the header of the section, or null if the section has no
 * header
 * @property items Items of the section, sorted by [SettingsItem.preferredOrdinal]
 */
@Stable
data class SettingsSectionUiState(
    val section: SettingsSection,
    @StringRes val titleId: Int?,
    val items: ImmutableList<SettingsItem>,
)

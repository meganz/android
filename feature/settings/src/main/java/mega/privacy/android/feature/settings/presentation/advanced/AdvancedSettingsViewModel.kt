package mega.privacy.android.feature.settings.presentation.advanced

import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.feature.settings.presentation.list.SettingsItemListViewModel
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionUiStateMapper
import mega.privacy.android.navigation.contract.settings.AdvancedSettings
import mega.privacy.android.navigation.contract.settings.AdvancedSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import javax.inject.Inject

/**
 * ViewModel for the Advanced settings screen.
 *
 * @param items Items that features contribute to the Advanced settings screen
 * @param settingsSectionUiStateMapper Groups the items into the sections of the screen
 */
@HiltViewModel
class AdvancedSettingsViewModel @Inject constructor(
    @AdvancedSettings items: Set<@JvmSuppressWildcards SettingsItem>,
    settingsSectionUiStateMapper: SettingsSectionUiStateMapper,
) : SettingsItemListViewModel(
    items = items,
    sections = AdvancedSettingsSection.entries,
    settingsSectionUiStateMapper = settingsSectionUiStateMapper,
)

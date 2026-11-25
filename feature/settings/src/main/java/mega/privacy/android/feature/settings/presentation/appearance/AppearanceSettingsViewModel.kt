package mega.privacy.android.feature.settings.presentation.appearance

import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.feature.settings.presentation.list.SettingsItemListViewModel
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionUiStateMapper
import mega.privacy.android.navigation.contract.settings.AppearanceSettings
import mega.privacy.android.navigation.contract.settings.AppearanceSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import javax.inject.Inject

/**
 * ViewModel for the Appearance settings screen.
 *
 * @param items Items that features contribute to the Appearance settings screen
 * @param settingsSectionUiStateMapper Groups the items into the sections of the screen
 */
@HiltViewModel
class AppearanceSettingsViewModel @Inject constructor(
    @AppearanceSettings items: Set<@JvmSuppressWildcards SettingsItem>,
    settingsSectionUiStateMapper: SettingsSectionUiStateMapper,
) : SettingsItemListViewModel(
    items = items,
    sections = AppearanceSettingsSection.entries,
    settingsSectionUiStateMapper = settingsSectionUiStateMapper,
)

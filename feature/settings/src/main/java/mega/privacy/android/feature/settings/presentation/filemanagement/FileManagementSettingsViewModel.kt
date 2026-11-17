package mega.privacy.android.feature.settings.presentation.filemanagement

import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.feature.settings.presentation.list.SettingsItemListViewModel
import mega.privacy.android.feature.settings.presentation.section.mapper.SettingsSectionUiStateMapper
import mega.privacy.android.navigation.contract.settings.FileManagementSettings
import mega.privacy.android.navigation.contract.settings.FileManagementSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import javax.inject.Inject

/**
 * ViewModel for the File management settings screen.
 *
 * @param items Items that features contribute to the File management settings screen
 * @param settingsSectionUiStateMapper Groups the items into the sections of the screen
 */
@HiltViewModel
class FileManagementSettingsViewModel @Inject constructor(
    @FileManagementSettings items: Set<@JvmSuppressWildcards SettingsItem>,
    settingsSectionUiStateMapper: SettingsSectionUiStateMapper,
) : SettingsItemListViewModel(
    items = items,
    sections = FileManagementSettingsSection.entries,
    settingsSectionUiStateMapper = settingsSectionUiStateMapper,
)

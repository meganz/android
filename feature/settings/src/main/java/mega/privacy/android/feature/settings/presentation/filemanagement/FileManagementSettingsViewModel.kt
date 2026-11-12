package mega.privacy.android.feature.settings.presentation.filemanagement

import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.feature.settings.presentation.list.SettingsItemListViewModel
import mega.privacy.android.navigation.contract.settings.FileManagementSettings
import mega.privacy.android.navigation.contract.settings.SettingsItem
import javax.inject.Inject

/**
 * ViewModel for the File management settings screen.
 *
 * @param items Items that features contribute to the File management settings screen
 */
@HiltViewModel
class FileManagementSettingsViewModel @Inject constructor(
    @FileManagementSettings items: Set<@JvmSuppressWildcards SettingsItem>,
) : SettingsItemListViewModel(items)

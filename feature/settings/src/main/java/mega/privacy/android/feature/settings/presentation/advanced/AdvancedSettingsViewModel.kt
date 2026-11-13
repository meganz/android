package mega.privacy.android.feature.settings.presentation.advanced

import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.feature.settings.presentation.list.SettingsItemListViewModel
import mega.privacy.android.navigation.contract.settings.AdvancedSettings
import mega.privacy.android.navigation.contract.settings.SettingsItem
import javax.inject.Inject

/**
 * ViewModel for the Advanced settings screen.
 *
 * @param items Items that features contribute to the Advanced settings screen
 */
@HiltViewModel
class AdvancedSettingsViewModel @Inject constructor(
    @AdvancedSettings items: Set<@JvmSuppressWildcards SettingsItem>,
) : SettingsItemListViewModel(items)

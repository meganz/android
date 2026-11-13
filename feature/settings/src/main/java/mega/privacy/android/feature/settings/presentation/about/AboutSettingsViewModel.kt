package mega.privacy.android.feature.settings.presentation.about

import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.feature.settings.presentation.list.SettingsItemListViewModel
import mega.privacy.android.navigation.contract.settings.AboutSettings
import mega.privacy.android.navigation.contract.settings.SettingsItem
import javax.inject.Inject

/**
 * ViewModel for the About settings screen.
 *
 * @param items Items that features contribute to the About settings screen
 */
@HiltViewModel
class AboutSettingsViewModel @Inject constructor(
    @AboutSettings items: Set<@JvmSuppressWildcards SettingsItem>,
) : SettingsItemListViewModel(items)

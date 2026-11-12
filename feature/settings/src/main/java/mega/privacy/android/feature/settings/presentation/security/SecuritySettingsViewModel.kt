package mega.privacy.android.feature.settings.presentation.security

import dagger.hilt.android.lifecycle.HiltViewModel
import mega.privacy.android.feature.settings.presentation.list.SettingsItemListViewModel
import mega.privacy.android.navigation.contract.settings.SecuritySettings
import mega.privacy.android.navigation.contract.settings.SettingsItem
import javax.inject.Inject

/**
 * ViewModel for the Security settings screen.
 *
 * @param items Items that features contribute to the Security settings screen
 */
@HiltViewModel
class SecuritySettingsViewModel @Inject constructor(
    @SecuritySettings items: Set<@JvmSuppressWildcards SettingsItem>,
) : SettingsItemListViewModel(items)

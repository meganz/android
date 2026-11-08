package mega.privacy.android.feature.settings.presentation.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.feature.settings.presentation.security.model.SecuritySettingsUiState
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
) : ViewModel() {

    private val state = SecuritySettingsUiState(
        items = items.sortedBy { it.preferredOrdinal }.toImmutableList(),
    )

    /**
     * UI state of the screen.
     */
    val uiState: StateFlow<SecuritySettingsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        flowOf(state).asUiStateFlow(viewModelScope, state)
    }
}

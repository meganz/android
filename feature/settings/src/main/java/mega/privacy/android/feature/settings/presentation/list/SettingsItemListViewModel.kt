package mega.privacy.android.feature.settings.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.feature.settings.presentation.list.model.SettingsItemListUiState
import mega.privacy.android.navigation.contract.settings.SettingsItem

/**
 * Base ViewModel for a settings screen that shows the [SettingsItem] set of one settings
 * qualifier, for example the Security settings screen.
 *
 * Each screen has a small `@HiltViewModel` subclass, because Hilt selects the injected set by the
 * qualifier on the constructor parameter, and one class cannot have a different qualifier for
 * each screen.
 *
 * @param items Items that features contribute to the screen
 */
abstract class SettingsItemListViewModel(
    items: Set<SettingsItem>,
) : ViewModel() {

    private val state = SettingsItemListUiState(
        items = items.sortedBy { it.preferredOrdinal }.toImmutableList(),
    )

    /**
     * UI state of the screen.
     */
    val uiState: StateFlow<SettingsItemListUiState> by lazy(LazyThreadSafetyMode.NONE) {
        flowOf(state).asUiStateFlow(viewModelScope, state)
    }
}

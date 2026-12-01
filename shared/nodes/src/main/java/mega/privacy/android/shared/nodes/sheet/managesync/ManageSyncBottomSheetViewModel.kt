package mega.privacy.android.shared.nodes.sheet.managesync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Reads whether the Manage sheet offers the exclusions of the sync. A failed read hides them.
 */
@HiltViewModel
internal class ManageSyncBottomSheetViewModel @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<ManageSyncSheetState>(ManageSyncSheetState.Loading)

    /**
     * The options of the sheet. The sheet shows no option while [ManageSyncSheetState.Loading], so
     * that the options appear once and do not move.
     */
    val state: StateFlow<ManageSyncSheetState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val isExclusionsEnabled =
                runCatching { getFeatureFlagValueUseCase(ApiFeatures.SyncExclusions) }
                    .logAndSwallowExceptions()
                    .getOrDefault(false)
            _state.value = ManageSyncSheetState.Loaded(isExclusionsEnabled)
        }
    }
}

/**
 * The options of the Manage sheet
 */
internal sealed interface ManageSyncSheetState {

    /**
     * The exclusions flag is being read
     */
    data object Loading : ManageSyncSheetState

    /**
     * @property isExclusionsEnabled True if the sheet shows Exclusions
     */
    data class Loaded(val isExclusionsEnabled: Boolean) : ManageSyncSheetState
}

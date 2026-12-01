package mega.privacy.android.feature.settings.presentation.appearance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.setting.MonitorHideRecentActivityUseCase
import mega.privacy.android.domain.usecase.setting.SetHideRecentActivityUseCase
import mega.privacy.android.feature.settings.presentation.appearance.model.HideRecentActivitySettingsUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel of the Hide recent activity row of the Appearance settings screen.
 */
@HiltViewModel
class HideRecentActivitySettingsViewModel @Inject constructor(
    private val monitorHideRecentActivityUseCase: MonitorHideRecentActivityUseCase,
    private val setHideRecentActivityUseCase: SetHideRecentActivityUseCase,
) : ViewModel() {

    /**
     * UI state of the row. It is [HideRecentActivitySettingsUiState.Loading] until the current
     * value of the setting is available.
     */
    val uiState: StateFlow<HideRecentActivitySettingsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        monitorHideRecentActivityUseCase()
            .map<Boolean, HideRecentActivitySettingsUiState> {
                HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = it)
            }
            .catch { Timber.e(it, "Failed to monitor the hide recent activity setting") }
            .asUiStateFlow(viewModelScope, HideRecentActivitySettingsUiState.Loading)
    }

    /**
     * Saves the hide recent activity setting.
     *
     * @param hide true to hide the recent activity on the Home screen
     */
    fun setHideRecentActivity(hide: Boolean) {
        viewModelScope.launch {
            runCatching { setHideRecentActivityUseCase(hide) }
                .onFailure { Timber.e(it, "Failed to set the hide recent activity setting") }
        }
    }
}

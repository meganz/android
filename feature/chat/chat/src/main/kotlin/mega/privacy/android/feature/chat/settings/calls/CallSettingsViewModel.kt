package mega.privacy.android.feature.chat.settings.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.CallsSoundEnabledState
import mega.privacy.android.domain.usecase.call.IsSystemCallIntegrationAvailableUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallSoundEnabledUseCase
import mega.privacy.android.domain.usecase.call.MonitorSystemCallIntegrationSettingUseCase
import mega.privacy.android.domain.usecase.call.SetCallsSoundEnabledStateUseCase
import mega.privacy.android.domain.usecase.call.SetSystemCallIntegrationSettingUseCase
import mega.privacy.android.feature.chat.runCatchingCancellable
import mega.privacy.android.feature.chat.settings.calls.model.CallSettingsUiState
import timber.log.Timber
import javax.inject.Inject

/**
 * View model for call settings
 */
@HiltViewModel
class CallSettingsViewModel @Inject constructor(
    private val monitorCallSoundEnabledUseCase: MonitorCallSoundEnabledUseCase,
    private val setCallSoundEnabledUseCase: SetCallsSoundEnabledStateUseCase,
    private val isSystemCallIntegrationAvailableUseCase: IsSystemCallIntegrationAvailableUseCase,
    private val monitorSystemCallIntegrationSettingUseCase: MonitorSystemCallIntegrationSettingUseCase,
    private val setSystemCallIntegrationSettingUseCase: SetSystemCallIntegrationSettingUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        CallSettingsUiState(
            isSoundNotificationActive = null,
            isSystemCallIntegrationEnabled = null,
        )
    )

    /**
     * Current Ui state for call settings
     */
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            runCatchingCancellable {
                monitorCallSoundEnabledUseCase()
                    .collectLatest { callSoundState ->
                        _uiState.update {
                            it.copy(isSoundNotificationActive = callSoundState == CallsSoundEnabledState.Enabled)
                        }
                    }
            }.onFailure { Timber.e(it, "Failed to monitor the call sound setting") }
        }
        viewModelScope.launch {
            runCatchingCancellable {
                if (isSystemCallIntegrationAvailableUseCase()) {
                    monitorSystemCallIntegrationSettingUseCase()
                        .collectLatest { enabled ->
                            _uiState.update { it.copy(isSystemCallIntegrationEnabled = enabled) }
                        }
                }
            }.onFailure { Timber.e(it, "Failed to monitor the system call integration setting") }
        }
    }

    /**
     * Set the sound notification flag
     */
    fun setSoundNotification(active: Boolean) {
        viewModelScope.launch {
            setCallSoundEnabledUseCase(
                if (active) CallsSoundEnabledState.Enabled else CallsSoundEnabledState.Disabled
            )
        }
    }

    /**
     * Turn the system call integration setting on or off. The change applies to the next call.
     */
    fun setSystemCallIntegration(enabled: Boolean) {
        viewModelScope.launch {
            runCatchingCancellable {
                setSystemCallIntegrationSettingUseCase(enabled)
            }.onFailure { Timber.e(it, "Failed to set the system call integration setting") }
        }
    }
}

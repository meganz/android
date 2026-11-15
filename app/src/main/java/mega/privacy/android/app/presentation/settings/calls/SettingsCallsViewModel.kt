package mega.privacy.android.app.presentation.settings.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.app.presentation.settings.calls.model.SettingsCallsState
import mega.privacy.android.domain.entity.CallsMeetingInvitations
import mega.privacy.android.domain.entity.CallsMeetingReminders
import mega.privacy.android.domain.entity.CallsSoundEnabledState
import mega.privacy.android.domain.entity.statistics.DisableSoundNotification
import mega.privacy.android.domain.entity.statistics.EnableSoundNotification
import mega.privacy.android.domain.usecase.call.IsSystemCallIntegrationAvailableUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallSoundEnabledUseCase
import mega.privacy.android.domain.usecase.call.MonitorSystemCallIntegrationSettingUseCase
import mega.privacy.android.domain.usecase.call.SetCallsSoundEnabledStateUseCase
import mega.privacy.android.domain.usecase.call.SetSystemCallIntegrationSettingUseCase
import mega.privacy.android.domain.usecase.meeting.GetCallsMeetingInvitationsUseCase
import mega.privacy.android.domain.usecase.meeting.GetCallsMeetingRemindersUseCase
import mega.privacy.android.domain.usecase.meeting.SendStatisticsMeetingsUseCase
import mega.privacy.android.domain.usecase.meeting.SetCallsMeetingInvitationsUseCase
import mega.privacy.android.domain.usecase.meeting.SetCallsMeetingRemindersUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * View model for [SettingsCallsFragment].
 */
@HiltViewModel
class SettingsCallsViewModel @Inject constructor(
    private val monitorCallSoundEnabledUseCase: MonitorCallSoundEnabledUseCase,
    private val setCallsSoundEnabledStateUseCase: SetCallsSoundEnabledStateUseCase,
    private val getCallsMeetingInvitations: GetCallsMeetingInvitationsUseCase,
    private val setCallsMeetingInvitations: SetCallsMeetingInvitationsUseCase,
    private val getCallsMeetingReminders: GetCallsMeetingRemindersUseCase,
    private val setCallsMeetingReminders: SetCallsMeetingRemindersUseCase,
    private val sendStatisticsMeetingsUseCase: SendStatisticsMeetingsUseCase,
    private val isSystemCallIntegrationAvailableUseCase: IsSystemCallIntegrationAvailableUseCase,
    private val monitorSystemCallIntegrationSettingUseCase: MonitorSystemCallIntegrationSettingUseCase,
    private val setSystemCallIntegrationSettingUseCase: SetSystemCallIntegrationSettingUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsCallsState(isSystemCallIntegrationEnabled = null)
    )

    /**
     * Get Settings Calls state
     *
     * @return  SettingsCallsState
     */
    val uiState: StateFlow<SettingsCallsState> = _uiState

    init {
        viewModelScope.launch {
            monitorCallSoundEnabledUseCase().collectLatest { result ->
                _uiState.update { it.copy(soundNotifications = result) }
            }
        }
        viewModelScope.launch {
            getCallsMeetingInvitations().collectLatest { result ->
                _uiState.update { it.copy(callsMeetingInvitations = result) }
            }
        }
        viewModelScope.launch {
            getCallsMeetingReminders().collectLatest { result ->
                _uiState.update { it.copy(callsMeetingReminders = result) }
            }
        }
        viewModelScope.launch {
            val isAvailable = runCatching { isSystemCallIntegrationAvailableUseCase() }
                .onFailure { Timber.e(it, "Failed to check the system call integration") }
                .getOrDefault(false)
            if (isAvailable) {
                monitorSystemCallIntegrationSettingUseCase()
                    .catch { Timber.e(it, "Failed to monitor the system call integration setting") }
                    .collectLatest { enabled ->
                        _uiState.update { it.copy(isSystemCallIntegrationEnabled = enabled) }
                    }
            }
        }
    }

    /**
     * Enable or disable sound notifications.
     *
     * @param enable
     */
    fun setNewCallsSoundNotifications(enable: Boolean) {
        viewModelScope.launch {
            runCatching {
                if (enable) {
                    sendStatisticsMeetingsUseCase(EnableSoundNotification())
                    setCallsSoundEnabledStateUseCase(CallsSoundEnabledState.Enabled)
                } else {
                    sendStatisticsMeetingsUseCase(DisableSoundNotification())
                    setCallsSoundEnabledStateUseCase(CallsSoundEnabledState.Disabled)
                }
            }
        }
    }

    /**
     * Set calls meeting invitations
     *
     * @param enable
     */
    fun setNewCallsMeetingInvitations(enable: Boolean) {
        viewModelScope.launch {
            setCallsMeetingInvitations(
                if (enable) {
                    CallsMeetingInvitations.Enabled
                } else {
                    CallsMeetingInvitations.Disabled
                }
            )
        }
    }

    /**
     * Set calls meeting reminders
     *
     * @param enable
     */
    fun setNewCallsMeetingReminders(enable: Boolean) {
        viewModelScope.launch {
            setCallsMeetingReminders(
                if (enable) {
                    CallsMeetingReminders.Enabled
                } else {
                    CallsMeetingReminders.Disabled
                }
            )
        }
    }

    /**
     * Turn the system call integration setting on or off. The change applies to the next call.
     *
     * @param enable
     */
    fun setSystemCallIntegration(enable: Boolean) {
        viewModelScope.launch {
            runCatching {
                setSystemCallIntegrationSettingUseCase(enable)
            }.onFailure { Timber.e(it, "Failed to set the system call integration setting") }
        }
    }
}

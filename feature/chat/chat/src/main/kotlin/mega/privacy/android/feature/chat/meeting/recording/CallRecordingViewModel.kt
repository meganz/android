package mega.privacy.android.feature.chat.meeting.recording

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.call.CallRecordingConsentStatus
import mega.privacy.android.domain.entity.call.CallRecordingEvent
import mega.privacy.android.domain.usecase.call.BroadcastCallRecordingConsentEventUseCase
import mega.privacy.android.domain.usecase.call.HangChatCallByChatIdUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallRecordingConsentEventUseCase
import mega.privacy.android.domain.usecase.call.MonitorRecordedChatsUseCase
import mega.privacy.android.domain.usecase.chat.MonitorCallInChatUseCase
import mega.privacy.android.feature.chat.meeting.call.isJoined
import mega.privacy.android.feature.chat.meeting.recording.model.CallRecordingNotice
import mega.privacy.android.feature.chat.meeting.recording.model.CallRecordingUIState
import mega.privacy.android.feature.chat.runCatchingCancellable
import mega.privacy.android.navigation.destination.ChatNavKey
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for call recording
 *
 * @property state [mega.privacy.android.feature.chat.meeting.recording.model.CallRecordingUIState]
 */
@HiltViewModel
class CallRecordingViewModel @Inject constructor(
    private val monitorRecordedChatsUseCase: MonitorRecordedChatsUseCase,
    private val hangChatCallByChatIdUseCase: HangChatCallByChatIdUseCase,
    private val broadcastCallRecordingConsentEventUseCase: BroadcastCallRecordingConsentEventUseCase,
    private val monitorCallRecordingConsentEventUseCase: MonitorCallRecordingConsentEventUseCase,
    private val monitorCallInChatUseCase: MonitorCallInChatUseCase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _state = MutableStateFlow(CallRecordingUIState())
    val state = _state.asStateFlow()

    private var chatId: Long? = savedStateHandle[ChatNavKey.LEGACY_CHAT_ID]

    private var monitorCallSessionOnRecordingJob: Job? = null
    private var monitorCallInChatJob: Job? = null

    init {
        chatId?.let {
            monitorCallSessionOnRecording(it)
            monitorCallInChat(it)
        }
        viewModelScope.launch {
            monitorCallRecordingConsentEventUseCase().collectLatest { callRecordingConsentStatus ->
                _state.update { state ->
                    state.copy(callRecordingConsentStatus = callRecordingConsentStatus)
                }
            }
        }
    }

    /**
     * Sets chatId.
     */
    fun setChatId(chatId: Long) {
        if (chatId == this.chatId) {
            return
        }

        this.chatId = chatId
        monitorCallSessionOnRecording(chatId)
        monitorCallInChat(chatId)
    }

    /**
     * Monitors call session on recording.
     */
    private fun monitorCallSessionOnRecording(chatId: Long) {
        monitorCallSessionOnRecordingJob?.cancel()
        monitorCallSessionOnRecordingJob = viewModelScope.launch {
            monitorRecordedChatsUseCase().filter { it.chatId == chatId }
                .catch { Timber.d(it) }
                .collectLatest { callRecordingEvent ->
                    _state.update { state ->
                        val notice = callRecordingEvent.toRecordingNotice()
                        state.copy(
                            isSessionOnRecording = callRecordingEvent.isSessionOnRecording,
                            recordingNoticeEvent = notice?.let { triggered(it) }
                                ?: state.recordingNoticeEvent,
                        )
                    }
                    if (callRecordingEvent.isSessionOnRecording.not()) {
                        broadcastCallRecordingConsentEvent(CallRecordingConsentStatus.None)
                    }

                }
        }
    }

    private fun monitorCallInChat(chatId: Long) {
        monitorCallInChatJob?.cancel()
        monitorCallInChatJob = viewModelScope.launch {
            monitorCallInChatUseCase(chatId)
                .catch { Timber.d(it) }
                .collectLatest { call ->
                    _state.update { state ->
                        call?.let {
                            val isParticipatingInCall = call.status?.isJoined == true
                            val isRecording = call.sessionByClientId
                                .filter { it.value.isRecording }.isNotEmpty()

                            if (!isRecording || !isParticipatingInCall) {
                                broadcastCallRecordingConsentEvent(CallRecordingConsentStatus.None)
                            }

                            state.copy(
                                isSessionOnRecording = isRecording,
                                isParticipatingInCall = isParticipatingInCall,
                            )
                        } ?: CallRecordingUIState()
                    }
                }
        }
    }

    private fun CallRecordingEvent.toRecordingNotice(): CallRecordingNotice? = when (this) {
        is CallRecordingEvent.Recording -> participantRecording?.let { CallRecordingNotice.Started(it) }
        is CallRecordingEvent.RecordingEnded -> participantRecording?.let { CallRecordingNotice.Stopped(it) }
        else -> null
    }

    /**
     * Marks the recording notice event as consumed.
     */
    fun onRecordingNoticeConsumed() {
        _state.update { state ->
            state.copy(recordingNoticeEvent = consumed())
        }
    }

    /**
     * Sets isRecordingConsentAccepted.
     */
    fun setIsRecordingConsentAccepted(accepted: Boolean) {
        chatId?.let { chatId ->
            val status =
                if (accepted) CallRecordingConsentStatus.Granted(chatId) else CallRecordingConsentStatus.Denied(
                    chatId
                )
            broadcastCallRecordingConsentEvent(status)

            if (status is CallRecordingConsentStatus.Denied) {
                viewModelScope.launch {
                    runCatchingCancellable { hangChatCallByChatIdUseCase(chatId) }
                        .onFailure { Timber.d(it) }
                }
            }
        }
    }

    private fun broadcastCallRecordingConsentEvent(accepted: CallRecordingConsentStatus) {
        viewModelScope.launch {
            broadcastCallRecordingConsentEventUseCase(accepted)
        }
    }

    fun consentDialogDisplayed() {
        chatId?.let {
            broadcastCallRecordingConsentEvent(CallRecordingConsentStatus.Requested(it))
        }
    }
}
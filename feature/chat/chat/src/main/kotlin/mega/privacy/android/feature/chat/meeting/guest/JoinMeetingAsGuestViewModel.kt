package mega.privacy.android.feature.chat.meeting.guest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.chat.IsMeetingEndedUseCase
import mega.privacy.android.feature.chat.meeting.guest.model.JoinMeetingAsGuestUiState
import mega.privacy.android.feature.chat.meeting.guest.model.MeetingLinkStatus
import timber.log.Timber

/**
 * View model for the join meeting as guest screen. When the user taps the join button, it checks
 * the meeting link again, because the meeting can end while the user types a name.
 *
 * The view model does not create the guest account. The in-call screen creates it with the name
 * that the user typed and then joins the call. The meeting onboarding view model controls the
 * microphone, the camera and the speaker.
 */
@HiltViewModel(assistedFactory = JoinMeetingAsGuestViewModel.Factory::class)
internal class JoinMeetingAsGuestViewModel @AssistedInject constructor(
    private val checkChatLinkUseCase: CheckChatLinkUseCase,
    private val isMeetingEndedUseCase: IsMeetingEndedUseCase,
    @Assisted private val meetingLink: String,
) : ViewModel() {

    /**
     * Factory for [JoinMeetingAsGuestViewModel].
     */
    @AssistedFactory
    interface Factory {

        /**
         * @param meetingLink The meeting link that the user opened.
         */
        fun create(meetingLink: String): JoinMeetingAsGuestViewModel
    }

    private val stateUpdates = Channel<JoinMeetingAsGuestUiState>(Channel.UNLIMITED)
    private var linkCheck: Job? = null

    /**
     * UI state of the join meeting as guest screen.
     */
    val uiState: StateFlow<JoinMeetingAsGuestUiState> by lazy(LazyThreadSafetyMode.NONE) {
        stateUpdates.receiveAsFlow()
            .asUiStateFlow(viewModelScope, JoinMeetingAsGuestUiState.Ready)
    }

    /**
     * Checks the meeting link, then triggers [JoinMeetingAsGuestUiState.LinkChecked.linkStatusEvent].
     * If the check fails, the state returns to [JoinMeetingAsGuestUiState.Ready], so that the user
     * can try again. Calls while a check runs or after a check is complete do nothing.
     */
    fun onJoin() {
        if (linkCheck != null) return
        linkCheck = viewModelScope.launch {
            stateUpdates.send(JoinMeetingAsGuestUiState.CheckingLink)
            runCatching {
                val request = checkChatLinkUseCase(meetingLink)
                isMeetingEndedUseCase(request.privilege, request.handleList)
            }.onSuccess { isEnded ->
                val status = if (isEnded) MeetingLinkStatus.Ended else MeetingLinkStatus.Open
                stateUpdates.send(JoinMeetingAsGuestUiState.LinkChecked(triggered(status)))
            }.onFailure {
                Timber.e(it, "Failed to check the meeting link")
                linkCheck = null
                stateUpdates.send(JoinMeetingAsGuestUiState.Ready)
            }
        }
    }

    /**
     * Consumes [JoinMeetingAsGuestUiState.LinkChecked.linkStatusEvent].
     */
    fun onLinkStatusEventConsumed() {
        stateUpdates.trySend(JoinMeetingAsGuestUiState.LinkChecked(consumed()))
    }
}

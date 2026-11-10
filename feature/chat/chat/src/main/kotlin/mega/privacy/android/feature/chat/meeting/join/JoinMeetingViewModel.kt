package mega.privacy.android.feature.chat.meeting.join

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.IsMeetingEndedUseCase
import mega.privacy.android.domain.usecase.chat.link.JoinPublicChatUseCase
import mega.privacy.android.feature.chat.meeting.join.model.JoinMeetingUiState
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean

/**
 * View model for the join meeting screen of a user who is logged in. When the user taps the join
 * button, it checks that the meeting has not ended, then joins the chat of the meeting if the user
 * is not a participant yet. The in-call screen answers the call after the handoff.
 */
@HiltViewModel(assistedFactory = JoinMeetingViewModel.Factory::class)
internal class JoinMeetingViewModel @AssistedInject constructor(
    private val checkChatLinkUseCase: CheckChatLinkUseCase,
    private val isMeetingEndedUseCase: IsMeetingEndedUseCase,
    private val getChatRoomUseCase: GetChatRoomUseCase,
    private val joinPublicChatUseCase: JoinPublicChatUseCase,
    @Assisted private val args: Args,
) : ViewModel() {

    /**
     * Factory for [JoinMeetingViewModel].
     */
    @AssistedFactory
    interface Factory {

        /**
         * @param args The meeting that the user joins.
         */
        fun create(args: Args): JoinMeetingViewModel
    }

    /**
     * @property chatId The chat of the meeting.
     * @property link The meeting link.
     * @property publicChatHandle The public handle of the chat. Not null when the user was a
     * participant before, so that the user can rejoin the chat after a removal.
     */
    data class Args(
        val chatId: Long,
        val link: String,
        val publicChatHandle: Long?,
    )

    private val joinStates = Channel<JoinMeetingUiState>(Channel.UNLIMITED)
    private val isJoinStarted = AtomicBoolean(false)

    /**
     * UI state of the join meeting screen.
     */
    val uiState: StateFlow<JoinMeetingUiState> by lazy(LazyThreadSafetyMode.NONE) {
        joinStates.receiveAsFlow()
            .asUiStateFlow(viewModelScope, JoinMeetingUiState.Ready(joinFailedEvent = consumed))
    }

    /**
     * Checks the meeting link and joins the chat of the meeting. Calls while a join is in progress
     * or after a successful join do nothing.
     */
    fun onJoin() {
        if (!isJoinStarted.compareAndSet(false, true)) return
        viewModelScope.launch {
            joinStates.send(JoinMeetingUiState.Joining)
            runCatching {
                if (hasMeetingEnded()) {
                    JoinMeetingUiState.MeetingEnded
                } else {
                    joinChatIfNotParticipant()
                    JoinMeetingUiState.Joined
                }
            }.onSuccess {
                joinStates.send(it)
            }.onFailure {
                Timber.e(it, "Failed to join the meeting")
                isJoinStarted.set(false)
                joinStates.send(JoinMeetingUiState.Ready(joinFailedEvent = triggered))
            }
        }
    }

    /**
     * Consumes [JoinMeetingUiState.Ready.joinFailedEvent].
     */
    fun onJoinFailedEventConsumed() {
        if (isJoinStarted.get()) return
        joinStates.trySend(JoinMeetingUiState.Ready(joinFailedEvent = consumed))
    }

    private suspend fun hasMeetingEnded(): Boolean {
        val request = checkChatLinkUseCase(args.link)
        return isMeetingEndedUseCase(request.privilege, request.handleList)
    }

    private suspend fun joinChatIfNotParticipant() {
        val chatRoom = getChatRoomUseCase(args.chatId)
        if (chatRoom?.isParticipant() == true) return
        val rejoinPublicChatHandle = args.publicChatHandle
            .takeIf { chatRoom?.ownPrivilege == ChatRoomPermission.Removed }
        joinPublicChatUseCase(chatId = args.chatId, chatPublicHandle = rejoinPublicChatHandle)
    }

    private fun ChatRoom.isParticipant() = !isPreview && ownPrivilege in participantPermissions

    private companion object {
        val participantPermissions = setOf(
            ChatRoomPermission.ReadOnly,
            ChatRoomPermission.Standard,
            ChatRoomPermission.Moderator,
        )
    }
}

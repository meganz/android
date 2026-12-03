package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.runningFold
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.entity.call.CallAudioSession
import mega.privacy.android.domain.entity.call.CallAudioState
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import javax.inject.Inject

/**
 * Monitors the call audio that the current call state needs.
 *
 * - A session is needed while the meeting onboarding screen needs audio, or while any call is in
 *   [ChatCallStatus.Connecting], [ChatCallStatus.WaitingRoom], [ChatCallStatus.Joining] or
 *   [ChatCallStatus.InProgress]. The session continues from the meeting onboarding screen into
 *   the call, so that the device that the user selects stays selected.
 * - The default device of a session comes from [GetDefaultCallAudioDeviceUseCase]. A session that
 *   the meeting onboarding screen starts uses [CallAudioScenario.MeetingOnboarding]. A session that
 *   a call starts uses [CallAudioScenario.VideoCall] if the call has local video, and
 *   [CallAudioScenario.AudioCall] otherwise. The default is evaluated again once, when that call
 *   reaches [ChatCallStatus.InProgress] for the first time, because a call that is answered with
 *   video can have no local video while it joins.
 * - The ringback is needed while [MonitorCallRingingOutUseCase] reports a call.
 * - A call rings on this device while it is in [ChatCallStatus.UserNoPresent], rings, and is not
 *   ignored.
 *
 * The calls that exist when the collection starts are read first, so that a call that is already
 * in progress gets a session at once.
 */
class MonitorCallAudioStateUseCase @Inject constructor(
    private val monitorMeetingOnboardingAudioUseCase: MonitorMeetingOnboardingAudioUseCase,
    private val monitorChatCallUpdatesUseCase: MonitorChatCallUpdatesUseCase,
    private val monitorCallRingingOutUseCase: MonitorCallRingingOutUseCase,
    private val getCallHandleListUseCase: GetCallHandleListUseCase,
    private val getChatCallUseCase: GetChatCallUseCase,
    private val getDefaultCallAudioDeviceUseCase: GetDefaultCallAudioDeviceUseCase,
) {

    /**
     * Invoke.
     *
     * @return A flow of [CallAudioState]. The flow emits a state with no session first, and then
     * each change. A failed update is logged and does not stop the flow, because the next update
     * must still be applied.
     */
    operator fun invoke(): Flow<CallAudioState> =
        merge(
            flow { emit(Update.Calls(getCurrentCalls())) }
                .catch { Log.e("Failed to read the current calls", it) },
            monitorChatCallUpdatesUseCase().map { Update.Calls(listOf(it)) },
            monitorMeetingOnboardingAudioUseCase().map { Update.Onboarding(it) },
            monitorCallRingingOutUseCase().map { Update.RingingOut(it) },
        ).runningFold(AudioState()) { state, update ->
            try {
                when (update) {
                    is Update.Calls -> update.calls.fold(state) { current, call ->
                        current.onCall(call)
                    }

                    is Update.Onboarding -> state.onOnboarding(update.isNeeded)
                    is Update.RingingOut -> state.copy(ringingOutChatIds = update.chatIds)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Failed to derive the call audio state from $update", e)
                state
            }
        }.map { it.toCallAudioState() }.distinctUntilChanged()

    private suspend fun getCurrentCalls(): List<ChatCall> =
        getCallHandleListUseCase(ChatCallStatus.Unknown).mapNotNull { getChatCallUseCase(it) }

    private fun AudioState.onCall(call: ChatCall): AudioState {
        val chatId = call.chatId
        val isActive = call.status in activeStatuses
        val isRinging = call.status == ChatCallStatus.UserNoPresent && call.isRinging
                && !call.isIgnored
        val next = copy(
            activeChatIds = if (isActive) activeChatIds + chatId else activeChatIds - chatId,
            ringingChatIds = if (isRinging) ringingChatIds + chatId else ringingChatIds - chatId,
        )
        val session = next.session
        return when {
            !next.isSessionNeeded -> next.copy(session = null)

            session == null -> next.copy(
                session = SessionState(
                    defaultDevice = defaultDeviceFor(call),
                    originChatId = chatId,
                    isDefaultReevaluated = call.status == ChatCallStatus.InProgress,
                    isStartedByCall = true,
                )
            )

            session.originChatId != chatId -> next

            !isActive -> next.copy(session = session.copy(originChatId = null))

            !session.isDefaultReevaluated && call.status == ChatCallStatus.InProgress ->
                next.copy(
                    session = session.copy(
                        defaultDevice = defaultDeviceFor(call),
                        isDefaultReevaluated = true,
                    )
                )

            else -> next
        }
    }

    private fun AudioState.onOnboarding(isNeeded: Boolean): AudioState {
        val next = copy(isOnboarding = isNeeded)
        return when {
            !next.isSessionNeeded -> next.copy(session = null)
            session == null -> next.copy(
                session = SessionState(
                    defaultDevice = getDefaultCallAudioDeviceUseCase(CallAudioScenario.MeetingOnboarding),
                    originChatId = null,
                    isDefaultReevaluated = false,
                    isStartedByCall = false,
                )
            )

            else -> next
        }
    }

    private fun defaultDeviceFor(call: ChatCall): AudioDevice = getDefaultCallAudioDeviceUseCase(
        if (call.hasLocalVideo) CallAudioScenario.VideoCall else CallAudioScenario.AudioCall
    )

    /**
     * The session of one collection of [invoke].
     *
     * @property defaultDevice See [CallAudioSession.defaultDevice].
     * @property originChatId The chat id of the call that started the session. It is null when the
     * meeting onboarding screen started the session, or when that call is no longer active, because
     * then no call can change the default.
     * @property isDefaultReevaluated See [CallAudioSession.isDefaultReevaluated].
     * @property isStartedByCall See [CallAudioSession.isStartedByCall].
     */
    private data class SessionState(
        val defaultDevice: AudioDevice,
        val originChatId: Long?,
        val isDefaultReevaluated: Boolean,
        val isStartedByCall: Boolean,
    )

    /**
     * State of one collection of [invoke].
     *
     * @property isOnboarding True while the meeting onboarding screen needs audio.
     * @property activeChatIds The chat ids of the calls that need a session.
     * @property ringingChatIds The chat ids of the incoming calls that ring.
     * @property ringingOutChatIds The chat ids of the calls that ring out.
     * @property session The current session, or null when no session is needed.
     */
    private data class AudioState(
        val isOnboarding: Boolean = false,
        val activeChatIds: Set<Long> = emptySet(),
        val ringingChatIds: Set<Long> = emptySet(),
        val ringingOutChatIds: Set<Long> = emptySet(),
        val session: SessionState? = null,
    ) {
        val isSessionNeeded: Boolean
            get() = isOnboarding || activeChatIds.isNotEmpty()

        fun toCallAudioState() = CallAudioState(
            session = session?.let {
                CallAudioSession(
                    defaultDevice = it.defaultDevice,
                    isDefaultReevaluated = it.isDefaultReevaluated,
                    isStartedByCall = it.isStartedByCall,
                )
            },
            isRingbackNeeded = ringingOutChatIds.isNotEmpty(),
            ringingChatIds = ringingChatIds,
        )
    }

    private sealed interface Update {
        data class Calls(val calls: List<ChatCall>) : Update
        data class Onboarding(val isNeeded: Boolean) : Update
        data class RingingOut(val chatIds: Set<Long>) : Update
    }

    companion object {
        private val activeStatuses = setOf(
            ChatCallStatus.Connecting,
            ChatCallStatus.WaitingRoom,
            ChatCallStatus.Joining,
            ChatCallStatus.InProgress,
        )
    }
}

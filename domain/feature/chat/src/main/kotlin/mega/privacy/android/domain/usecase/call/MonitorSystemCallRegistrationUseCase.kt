package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.transform
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatCallTermCodeType
import mega.privacy.android.domain.entity.call.EndCallReason
import mega.privacy.android.domain.entity.call.SystemCallDirection
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import mega.privacy.android.domain.entity.call.SystemCallRegistrationChange
import mega.privacy.android.domain.entity.meeting.FakeIncomingCallState
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.meeting.IsPendingToHangUpUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorFakeIncomingCallStateUseCase
import mega.privacy.android.domain.usecase.permisison.HasRecordAudioPermissionUseCase
import javax.inject.Inject

/**
 * Monitors the changes that keep the system call integration in the same state as the chat calls.
 *
 * The changes come from the chat call updates and from the call push messages. A push message
 * registers the incoming call before the chat call is available, so that the system can ring at
 * once. Each collection keeps its own state for each chat, so a repeated update does not emit the
 * same change again. A new call is registered only if [IsSystemCallIntegrationEnabledUseCase] is
 * true when the call starts, but a registered call stays in sync until it ends.
 *
 * An incoming call is registered only if the app can record audio. The system sets a call as
 * active when the user answers it from the system UI, for example from a Bluetooth headset or a
 * car, and the system cannot set an answered call back to ringing. Without the permission the
 * chat call cannot be answered, so the call rings only with the call notification of the app,
 * where the user can grant the permission. If the user answers the call there, the call is
 * registered as outgoing when the local user connects to the call.
 *
 * A call that the local user starts or joins is registered as outgoing when the local user
 * enters the waiting room or connects to the call. The call type is the local video state when
 * the call is registered or answered, because the system cannot change the type of a call later.
 */
class MonitorSystemCallRegistrationUseCase @Inject constructor(
    private val isSystemCallIntegrationEnabledUseCase: IsSystemCallIntegrationEnabledUseCase,
    private val monitorChatCallUpdatesUseCase: MonitorChatCallUpdatesUseCase,
    private val monitorFakeIncomingCallStateUseCase: MonitorFakeIncomingCallStateUseCase,
    private val getChatCallUseCase: GetChatCallUseCase,
    private val isPendingToHangUpUseCase: IsPendingToHangUpUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val hasRecordAudioPermissionUseCase: HasRecordAudioPermissionUseCase,
) {

    /**
     * Invoke.
     *
     * @return A flow of [SystemCallRegistrationChange]. A failed update is logged and does not
     * stop the flow, because the next update must still be applied.
     */
    operator fun invoke(): Flow<SystemCallRegistrationChange> =
        merge(
            monitorChatCallUpdatesUseCase().map { CallUpdate.Call(it) },
            monitorFakeIncomingCallStateUseCase().map { CallUpdate.PushCalls(it) },
        ).runningFold(RegistrationState()) { state, update ->
            val current = state.copy(changes = emptyList())
            try {
                when (update) {
                    is CallUpdate.Call -> current.onCall(update.call)
                    is CallUpdate.PushCalls -> current.onPushCalls(update.calls)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Failed to derive the system call registration from $update", e)
                current
            }
        }.transform { state -> state.changes.forEach { emit(it) } }

    private suspend fun RegistrationState.onCall(call: ChatCall): RegistrationState {
        val chatId = call.chatId
        val changes = call.changes.orEmpty()
        val phase = phases[chatId]
        val isStatusChange = ChatCallChanges.Status in changes
        val isNotPresent = call.status == ChatCallStatus.UserNoPresent

        return when {
            phase != null && isStatusChange && call.status in endedStatuses ->
                disconnect(chatId, call.toDisconnectReason())

            phase == Phase.Ringing && isNotPresent && call.isIgnored ->
                disconnect(chatId, SystemCallDisconnectReason.Rejected)

            phase == Phase.Ringing && isNotPresent && !call.isRinging
                    && ChatCallChanges.RingingStatus in changes ->
                disconnect(chatId, ringingStopReason(call))

            phase == null && isNotPresent && call.isRinging && !call.isIgnored ->
                if (!isPendingToHangUpUseCase(chatId) && canRegisterIncomingCall()) {
                    register(chatId, SystemCallDirection.Incoming, isVideo = false)
                } else {
                    this
                }

            isStatusChange && call.status in joinedStatuses -> join(call)

            (phase == Phase.Active || phase == Phase.Inactive)
                    && ChatCallChanges.OnHold in changes
                    && call.status == ChatCallStatus.InProgress -> hold(chatId, call.isOnHold)

            else -> this
        }
    }

    private suspend fun RegistrationState.join(call: ChatCall): RegistrationState {
        val chatId = call.chatId
        val registered = when {
            chatId in phases -> this
            isSystemCallIntegrationEnabledUseCase() ->
                register(chatId, SystemCallDirection.Outgoing, call.hasLocalVideo)

            else -> return this
        }
        val phase = registered.phases[chatId]
        return when {
            // A call answered into a waiting room is answered at once, because the system rings
            // until the answer and the moderator can wait minutes before admitting the local user.
            // An active call that a moderator moves back to the waiting room keeps its phase,
            // because the system has no state for a call that waits to be admitted again.
            phase == Phase.Ringing && call.status in answeredStatuses -> registered.update(
                chatId,
                Phase.Active,
                SystemCallRegistrationChange.Answer(chatId, isVideo = call.hasLocalVideo)
            )

            // A call in the waiting room is set active immediately, because the system
            // disconnects a call that stays in the dialing state for more than 2 minutes, and
            // the moderator can wait longer before admitting the local user.
            phase == Phase.Connecting && call.status in answeredStatuses ->
                registered.update(
                    chatId,
                    Phase.Active,
                    SystemCallRegistrationChange.SetActive(chatId)
                )

            else -> registered
        }
    }

    private fun RegistrationState.hold(chatId: Long, isOnHold: Boolean): RegistrationState =
        when {
            isOnHold && phases[chatId] == Phase.Active -> update(
                chatId,
                Phase.Inactive,
                SystemCallRegistrationChange.SetInactive(chatId)
            )

            !isOnHold && phases[chatId] == Phase.Inactive -> update(
                chatId,
                Phase.Active,
                SystemCallRegistrationChange.SetActive(chatId)
            )

            else -> this
        }

    private suspend fun RegistrationState.onPushCalls(
        calls: Map<Long, FakeIncomingCallState>,
    ): RegistrationState {
        var next = this
        calls.filterValues { it in ringingPushStates }.keys
            .filter { it !in next.phases }
            .forEach { chatId ->
                if (canRegisterIncomingCall()) {
                    next = next.register(chatId, SystemCallDirection.Incoming, isVideo = false)
                        .let { it.copy(pushChatIds = it.pushChatIds + chatId) }
                }
            }

        val activePushChatIds = calls.filterValues { it != FakeIncomingCallState.Remove }.keys
        (next.pushChatIds - activePushChatIds).forEach { chatId ->
            next = next.copy(pushChatIds = next.pushChatIds - chatId)
            if (next.phases[chatId] == Phase.Ringing) {
                next = next.onPushCallRemoved(chatId)
            }
        }
        return next
    }

    /**
     * The chat call updates end a call that this device retrieved while it rings. A call that
     * stopped ringing before this device retrieved it gets no ringing update, so the removal of
     * the push message ends it.
     */
    private suspend fun RegistrationState.onPushCallRemoved(chatId: Long): RegistrationState {
        val call = getChatCallUseCase(chatId)
        return when {
            call == null -> disconnect(chatId, SystemCallDisconnectReason.Missed)
            call.status == ChatCallStatus.UserNoPresent && !call.isRinging ->
                disconnect(chatId, ringingStopReason(call))

            else -> this
        }
    }

    private suspend fun canRegisterIncomingCall(): Boolean =
        isSystemCallIntegrationEnabledUseCase() && hasRecordAudioPermissionUseCase()

    private suspend fun ringingStopReason(call: ChatCall): SystemCallDisconnectReason =
        if (call.peerIdParticipants.orEmpty().contains(getMyUserHandleUseCase())) {
            SystemCallDisconnectReason.AnsweredElsewhere
        } else {
            SystemCallDisconnectReason.Missed
        }

    private fun ChatCall.toDisconnectReason(): SystemCallDisconnectReason =
        if (status == ChatCallStatus.TerminatingUserParticipation) {
            when (termCode) {
                ChatCallTermCodeType.Error, ChatCallTermCodeType.ProtocolVersion ->
                    SystemCallDisconnectReason.Error

                ChatCallTermCodeType.Reject -> SystemCallDisconnectReason.Rejected
                ChatCallTermCodeType.Hangup, ChatCallTermCodeType.Invalid, null ->
                    SystemCallDisconnectReason.Local

                else -> SystemCallDisconnectReason.Remote
            }
        } else {
            when (endCallReason) {
                EndCallReason.Failed -> SystemCallDisconnectReason.Error
                EndCallReason.Rejected -> if (isIncoming) {
                    SystemCallDisconnectReason.Rejected
                } else {
                    SystemCallDisconnectReason.Remote
                }

                EndCallReason.NoAnswer -> if (isIncoming) {
                    SystemCallDisconnectReason.Missed
                } else {
                    SystemCallDisconnectReason.Remote
                }

                EndCallReason.Cancelled -> if (isIncoming) {
                    SystemCallDisconnectReason.Missed
                } else {
                    SystemCallDisconnectReason.Local
                }

                else -> SystemCallDisconnectReason.Remote
            }
        }

    private enum class Phase {
        Ringing,
        Connecting,
        Active,
        Inactive,
    }

    /**
     * State of one collection of [invoke].
     *
     * @property phases The phase of each registered call, by chat id.
     * @property pushChatIds The registered calls that a push message registered and that still
     * have a push message.
     * @property changes The changes that the last update caused.
     */
    private data class RegistrationState(
        val phases: Map<Long, Phase> = emptyMap(),
        val pushChatIds: Set<Long> = emptySet(),
        val changes: List<SystemCallRegistrationChange> = emptyList(),
    ) {
        fun register(chatId: Long, direction: SystemCallDirection, isVideo: Boolean) = update(
            chatId = chatId,
            phase = if (direction == SystemCallDirection.Incoming) Phase.Ringing else Phase.Connecting,
            change = SystemCallRegistrationChange.Register(chatId, direction, isVideo),
        )

        fun update(chatId: Long, phase: Phase, change: SystemCallRegistrationChange) = copy(
            phases = phases + (chatId to phase),
            changes = changes + change,
        )

        fun disconnect(chatId: Long, reason: SystemCallDisconnectReason) = copy(
            phases = phases - chatId,
            pushChatIds = pushChatIds - chatId,
            changes = changes + SystemCallRegistrationChange.Disconnect(chatId, reason),
        )
    }

    private sealed interface CallUpdate {
        data class Call(val call: ChatCall) : CallUpdate
        data class PushCalls(val calls: Map<Long, FakeIncomingCallState>) : CallUpdate
    }

    companion object {
        private val endedStatuses = setOf(
            ChatCallStatus.TerminatingUserParticipation,
            ChatCallStatus.Destroyed,
            ChatCallStatus.Unknown,
        )
        private val joinedStatuses = setOf(
            ChatCallStatus.Connecting,
            ChatCallStatus.WaitingRoom,
            ChatCallStatus.Joining,
            ChatCallStatus.InProgress,
        )
        private val answeredStatuses = setOf(
            ChatCallStatus.WaitingRoom,
            ChatCallStatus.InProgress,
        )
        private val ringingPushStates = setOf(
            FakeIncomingCallState.Notification,
            FakeIncomingCallState.Screen,
        )
    }
}

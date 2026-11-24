package mega.privacy.android.app.usecase.call

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.app.utils.Constants.SECONDS_TO_WAIT_FOR_OTHERS_TO_JOIN_THE_CALL
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.OutgoingCallsState
import mega.privacy.android.domain.entity.call.ParticipantsCountChange
import mega.privacy.android.domain.entity.call.UnansweredOutgoingCall
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.call.AmIAloneOnAnyCallUseCase
import mega.privacy.android.domain.usecase.call.GetOutgoingCallsStateUseCase
import mega.privacy.android.domain.usecase.call.HangChatCallUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallSoundEnabledUseCase
import mega.privacy.android.domain.usecase.call.MonitorUnansweredOutgoingCallsUseCase
import mega.privacy.android.domain.usecase.chat.MonitorCallsReconnectingStatusUseCase
import mega.privacy.android.domain.usecase.meeting.BroadcastWaitingForOtherParticipantsHasEndedUseCase
import mega.privacy.android.domain.usecase.meeting.GetParticipantsChangesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatSessionUpdatesUseCase
import nz.mega.sdk.MegaChatApiAndroid
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.concurrent.TimeUnit

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorCallSoundsUseCaseTest {

    private val megaChatApi = mock<MegaChatApiAndroid>()
    private val getParticipantsChangesUseCase = mock<GetParticipantsChangesUseCase>()
    private val monitorChatSessionUpdatesUseCase = mock<MonitorChatSessionUpdatesUseCase>()
    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val monitorCallsReconnectingStatusUseCase =
        mock<MonitorCallsReconnectingStatusUseCase>()
    private val rtcAudioManagerGateway = mock<RTCAudioManagerGateway>()
    private val monitorCallSoundEnabledUseCase = mock<MonitorCallSoundEnabledUseCase>()
    private val monitorChatCallUpdatesUseCase = mock<MonitorChatCallUpdatesUseCase>()
    private val hangChatCallUseCase = mock<HangChatCallUseCase>()
    private val amIAloneOnAnyCallUseCase = mock<AmIAloneOnAnyCallUseCase>()
    private val broadcastWaitingForOtherParticipantsHasEndedUseCase =
        mock<BroadcastWaitingForOtherParticipantsHasEndedUseCase>()
    private val monitorUnansweredOutgoingCallsUseCase =
        mock<MonitorUnansweredOutgoingCallsUseCase>()
    private val getOutgoingCallsStateUseCase = mock<GetOutgoingCallsStateUseCase>()
    private val chatManagement = mock<ChatManagement>()

    private lateinit var callUpdates: MutableSharedFlow<ChatCall>
    private lateinit var participantsCountChanges: MutableSharedFlow<ParticipantsCountChange>
    private lateinit var unansweredOutgoingCalls: MutableStateFlow<Set<UnansweredOutgoingCall>>

    private val unansweredCall = UnansweredOutgoingCall(
        chatId = CHAT_ID,
        callId = CALL_ID,
        status = ChatCallStatus.InProgress,
        isOneToOne = false,
    )

    private val onlyMeChange = ParticipantsCountChange(
        chatId = CHAT_ID,
        callId = CALL_ID,
        onlyMeInTheCall = true,
        isReceivedChange = true,
    )

    @BeforeEach
    fun setUp() {
        reset(
            megaChatApi,
            getParticipantsChangesUseCase,
            monitorChatSessionUpdatesUseCase,
            getChatRoomUseCase,
            monitorCallsReconnectingStatusUseCase,
            rtcAudioManagerGateway,
            monitorCallSoundEnabledUseCase,
            monitorChatCallUpdatesUseCase,
            hangChatCallUseCase,
            amIAloneOnAnyCallUseCase,
            broadcastWaitingForOtherParticipantsHasEndedUseCase,
            monitorUnansweredOutgoingCallsUseCase,
            getOutgoingCallsStateUseCase,
            chatManagement,
        )
        callUpdates = MutableSharedFlow()
        participantsCountChanges = MutableSharedFlow()
        unansweredOutgoingCalls = MutableStateFlow(emptySet())
        whenever(monitorCallsReconnectingStatusUseCase()).thenReturn(emptyFlow())
        whenever(monitorChatSessionUpdatesUseCase()).thenReturn(emptyFlow())
        whenever(getParticipantsChangesUseCase()).thenReturn(emptyFlow())
        whenever(monitorChatCallUpdatesUseCase()).thenReturn(callUpdates)
        whenever(amIAloneOnAnyCallUseCase()).thenReturn(participantsCountChanges)
        whenever(monitorUnansweredOutgoingCallsUseCase()).thenReturn(unansweredOutgoingCalls)
        whenever(getOutgoingCallsStateUseCase()).thenReturn(OutgoingCallsState())
    }

    @Test
    fun `test that invoke hangs up the call when the outgoing ringing stops before an answer`() =
        runSoundsTest {
            callUpdates.emit(ringingStoppedCall())

            verify(hangChatCallUseCase).invoke(CALL_ID)
        }

    @Test
    fun `test that invoke does not hang up the call when the outgoing ringing stops after an answer`() =
        runSoundsTest {
            whenever(getOutgoingCallsStateUseCase())
                .thenReturn(OutgoingCallsState(answeredCallIds = setOf(CALL_ID)))

            callUpdates.emit(ringingStoppedCall())

            verify(hangChatCallUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke does not hang up the call when the ringing stops for an incoming call`() =
        runSoundsTest {
            callUpdates.emit(ringingStoppedCall(isOutgoing = false))

            verify(hangChatCallUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke waits for others when the call becomes unanswered after the only me change`() =
        runSoundsTest {
            participantsCountChanges.emit(onlyMeChange)
            verify(chatManagement).startCounterToFinishCall(CHAT_ID)
            reset(chatManagement)

            unansweredOutgoingCalls.value = setOf(unansweredCall)

            verify(chatManagement).stopCounterToFinishCall()
            verify(chatManagement, never()).startCounterToFinishCall(any())
            advanceTimeBy(waitForOthersMillis + 1)
            runCurrent()
            verify(broadcastWaitingForOtherParticipantsHasEndedUseCase).invoke(CHAT_ID, false)
        }

    @Test
    fun `test that invoke keeps waiting for others when the call is answered while the last change is only me`() =
        runSoundsTest {
            unansweredOutgoingCalls.value = setOf(unansweredCall)
            participantsCountChanges.emit(onlyMeChange)

            unansweredOutgoingCalls.value = emptySet()

            verify(chatManagement, never()).startCounterToFinishCall(any())
            advanceTimeBy(waitForOthersMillis + 1)
            runCurrent()
            verify(broadcastWaitingForOtherParticipantsHasEndedUseCase).invoke(CHAT_ID, false)
        }

    private val waitForOthersMillis =
        TimeUnit.SECONDS.toMillis(SECONDS_TO_WAIT_FOR_OTHERS_TO_JOIN_THE_CALL)

    private fun runSoundsTest(block: suspend TestScope.() -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val underTest = MonitorCallSoundsUseCase(
                megaChatApi = megaChatApi,
                getParticipantsChangesUseCase = getParticipantsChangesUseCase,
                monitorChatSessionUpdatesUseCase = monitorChatSessionUpdatesUseCase,
                getChatRoomUseCase = getChatRoomUseCase,
                monitorCallsReconnectingStatusUseCase = monitorCallsReconnectingStatusUseCase,
                rtcAudioManagerGateway = rtcAudioManagerGateway,
                monitorCallSoundEnabledUseCase = monitorCallSoundEnabledUseCase,
                monitorChatCallUpdatesUseCase = monitorChatCallUpdatesUseCase,
                hangChatCallUseCase = hangChatCallUseCase,
                amIAloneOnAnyCallUseCase = amIAloneOnAnyCallUseCase,
                broadcastWaitingForOtherParticipantsHasEndedUseCase = broadcastWaitingForOtherParticipantsHasEndedUseCase,
                monitorUnansweredOutgoingCallsUseCase = monitorUnansweredOutgoingCallsUseCase,
                getOutgoingCallsStateUseCase = getOutgoingCallsStateUseCase,
                chatManagement = chatManagement,
                mainImmediateDispatcher = UnconfinedTestDispatcher(testScheduler),
            )
            backgroundScope.launch { underTest().collect {} }
            block()
        }

    private fun ringingStoppedCall(isOutgoing: Boolean = true) = ChatCall(
        chatId = CHAT_ID,
        callId = CALL_ID,
        status = ChatCallStatus.InProgress,
        isOutgoing = isOutgoing,
        numParticipants = 1,
        changes = listOf(ChatCallChanges.OutgoingRingingStop),
    )

    companion object {
        private const val CHAT_ID = 1L
        private const val CALL_ID = 2L
    }
}

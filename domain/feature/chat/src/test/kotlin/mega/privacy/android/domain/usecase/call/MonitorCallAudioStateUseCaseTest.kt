package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.entity.call.CallAudioSession
import mega.privacy.android.domain.entity.call.CallAudioState
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorCallAudioStateUseCaseTest {
    private lateinit var underTest: MonitorCallAudioStateUseCase
    private lateinit var onboardingUpdates: MutableSharedFlow<Boolean>
    private lateinit var callUpdates: MutableSharedFlow<ChatCall>
    private lateinit var ringingOutUpdates: MutableSharedFlow<Set<Long>>
    private lateinit var emissions: MutableList<CallAudioState>

    private val monitorMeetingOnboardingAudioUseCase = mock<MonitorMeetingOnboardingAudioUseCase>()
    private val monitorChatCallUpdatesUseCase = mock<MonitorChatCallUpdatesUseCase>()
    private val monitorCallRingingOutUseCase = mock<MonitorCallRingingOutUseCase>()
    private val getCallHandleListUseCase = mock<GetCallHandleListUseCase>()
    private val getChatCallUseCase = mock<GetChatCallUseCase>()
    private val getDefaultCallAudioDeviceUseCase = mock<GetDefaultCallAudioDeviceUseCase>()

    @BeforeEach
    fun setUp() = runTest {
        reset(
            monitorMeetingOnboardingAudioUseCase,
            monitorChatCallUpdatesUseCase,
            monitorCallRingingOutUseCase,
            getCallHandleListUseCase,
            getChatCallUseCase,
            getDefaultCallAudioDeviceUseCase,
        )
        onboardingUpdates = MutableSharedFlow()
        callUpdates = MutableSharedFlow()
        ringingOutUpdates = MutableSharedFlow()
        emissions = mutableListOf()
        whenever(monitorMeetingOnboardingAudioUseCase()).thenReturn(onboardingUpdates)
        whenever(monitorChatCallUpdatesUseCase()).thenReturn(callUpdates)
        whenever(monitorCallRingingOutUseCase()).thenReturn(ringingOutUpdates)
        whenever(getCallHandleListUseCase(ChatCallStatus.Unknown)).thenReturn(emptyList())
        whenever(getDefaultCallAudioDeviceUseCase(CallAudioScenario.AudioCall))
            .thenReturn(AudioDevice.Earpiece)
        whenever(getDefaultCallAudioDeviceUseCase(CallAudioScenario.VideoCall))
            .thenReturn(AudioDevice.SpeakerPhone)
        whenever(getDefaultCallAudioDeviceUseCase(CallAudioScenario.MeetingOnboarding))
            .thenReturn(AudioDevice.SpeakerPhone)
        underTest = MonitorCallAudioStateUseCase(
            monitorMeetingOnboardingAudioUseCase = monitorMeetingOnboardingAudioUseCase,
            monitorChatCallUpdatesUseCase = monitorChatCallUpdatesUseCase,
            monitorCallRingingOutUseCase = monitorCallRingingOutUseCase,
            getCallHandleListUseCase = getCallHandleListUseCase,
            getChatCallUseCase = getChatCallUseCase,
            getDefaultCallAudioDeviceUseCase = getDefaultCallAudioDeviceUseCase,
        )
    }

    @Test
    fun `test that invoke emits no session, no ringback and no ringing calls when there are no calls`() =
        runMonitorTest {
            assertThat(emissions).containsExactly(idleState)
        }

    @Test
    fun `test that invoke emits a speaker session when the meeting onboarding needs audio`() =
        runMonitorTest {
            onboardingUpdates.emit(true)

            assertThat(emissions.last().session).isEqualTo(
                CallAudioSession(
                    AudioDevice.SpeakerPhone,
                    isDefaultReevaluated = false,
                    isStartedByCall = false,
                )
            )
        }

    @Test
    fun `test that invoke ends the session when the meeting onboarding no longer needs audio`() =
        runMonitorTest {
            onboardingUpdates.emit(true)

            onboardingUpdates.emit(false)

            assertThat(emissions.last()).isEqualTo(idleState)
        }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["Connecting", "WaitingRoom", "Joining"],
    )
    fun `test that invoke emits an earpiece session when a call without local video joins`(
        status: ChatCallStatus,
    ) = runMonitorTest {
        callUpdates.emit(call(status))

        assertThat(emissions.last().session).isEqualTo(
            CallAudioSession(
                AudioDevice.Earpiece,
                isDefaultReevaluated = false,
                isStartedByCall = true,
            )
        )
    }

    @Test
    fun `test that invoke emits a speaker session when a call with local video joins`() =
        runMonitorTest {
            callUpdates.emit(call(ChatCallStatus.Joining, hasLocalVideo = true))

            assertThat(emissions.last().session).isEqualTo(
                CallAudioSession(
                    AudioDevice.SpeakerPhone,
                    isDefaultReevaluated = false,
                    isStartedByCall = true,
                )
            )
        }

    @Test
    fun `test that invoke emits a final default when the first status of the call is in progress`() =
        runMonitorTest {
            callUpdates.emit(call(ChatCallStatus.InProgress))

            assertThat(emissions.last().session).isEqualTo(
                CallAudioSession(
                    AudioDevice.Earpiece,
                    isDefaultReevaluated = true,
                    isStartedByCall = true,
                )
            )
        }

    @Test
    fun `test that invoke evaluates the default again when the call reaches in progress with local video`() =
        runMonitorTest {
            callUpdates.emit(call(ChatCallStatus.Joining))

            callUpdates.emit(call(ChatCallStatus.InProgress, hasLocalVideo = true))

            assertThat(emissions.map { it.session }).containsExactly(
                null,
                CallAudioSession(
                    AudioDevice.Earpiece,
                    isDefaultReevaluated = false,
                    isStartedByCall = true,
                ),
                CallAudioSession(
                    AudioDevice.SpeakerPhone,
                    isDefaultReevaluated = true,
                    isStartedByCall = true,
                ),
            ).inOrder()
        }

    @Test
    fun `test that invoke does not evaluate the default again after the first in progress`() =
        runMonitorTest {
            callUpdates.emit(call(ChatCallStatus.Joining))
            callUpdates.emit(call(ChatCallStatus.InProgress, hasLocalVideo = true))

            callUpdates.emit(call(ChatCallStatus.Connecting))
            callUpdates.emit(call(ChatCallStatus.InProgress))

            assertThat(emissions.last().session).isEqualTo(
                CallAudioSession(
                    AudioDevice.SpeakerPhone,
                    isDefaultReevaluated = true,
                    isStartedByCall = true,
                )
            )
        }

    @Test
    fun `test that invoke keeps the onboarding session when the call starts and the onboarding ends`() =
        runMonitorTest {
            onboardingUpdates.emit(true)
            callUpdates.emit(call(ChatCallStatus.Connecting))
            onboardingUpdates.emit(false)

            callUpdates.emit(call(ChatCallStatus.InProgress))

            assertThat(emissions.map { it.session }).containsExactly(
                null,
                CallAudioSession(
                    AudioDevice.SpeakerPhone,
                    isDefaultReevaluated = false,
                    isStartedByCall = false,
                ),
            ).inOrder()
        }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["TerminatingUserParticipation", "Destroyed", "UserNoPresent"],
    )
    fun `test that invoke ends the session when the call ends`(
        status: ChatCallStatus,
    ) = runMonitorTest {
        callUpdates.emit(call(ChatCallStatus.InProgress))

        callUpdates.emit(call(status))

        assertThat(emissions.last()).isEqualTo(idleState)
    }

    @Test
    fun `test that invoke keeps the session when another call is still active`() = runMonitorTest {
        callUpdates.emit(call(ChatCallStatus.Joining))
        callUpdates.emit(call(ChatCallStatus.InProgress, chatId = OTHER_CHAT_ID))

        callUpdates.emit(call(ChatCallStatus.TerminatingUserParticipation))
        callUpdates.emit(
            call(ChatCallStatus.InProgress, chatId = OTHER_CHAT_ID, hasLocalVideo = true)
        )

        assertThat(emissions.last().session).isEqualTo(
            CallAudioSession(
                AudioDevice.Earpiece,
                isDefaultReevaluated = false,
                isStartedByCall = true,
            )
        )
    }

    @Test
    fun `test that invoke emits the chat id when an incoming call rings`() = runMonitorTest {
        callUpdates.emit(call(ChatCallStatus.UserNoPresent, isRinging = true))

        assertThat(emissions.last()).isEqualTo(idleState.copy(ringingChatIds = setOf(CHAT_ID)))
    }

    @Test
    fun `test that invoke does not emit the chat id when the ringing call is ignored`() =
        runMonitorTest {
            callUpdates.emit(call(ChatCallStatus.UserNoPresent, isRinging = true))

            callUpdates.emit(
                call(ChatCallStatus.UserNoPresent, isRinging = true, isIgnored = true)
            )

            assertThat(emissions.last().ringingChatIds).isEmpty()
        }

    @Test
    fun `test that invoke removes the chat id when the call stops ringing`() = runMonitorTest {
        callUpdates.emit(call(ChatCallStatus.UserNoPresent, isRinging = true))

        callUpdates.emit(call(ChatCallStatus.UserNoPresent, isRinging = false))

        assertThat(emissions.last().ringingChatIds).isEmpty()
    }

    @Test
    fun `test that invoke removes the chat id when the ringing call is answered`() =
        runMonitorTest {
            callUpdates.emit(call(ChatCallStatus.UserNoPresent, isRinging = true))

            callUpdates.emit(call(ChatCallStatus.Joining, isRinging = true))

            assertThat(emissions.last().ringingChatIds).isEmpty()
        }

    @Test
    fun `test that invoke needs the ringback while a call rings out`() = runMonitorTest {
        ringingOutUpdates.emit(setOf(CHAT_ID))
        ringingOutUpdates.emit(emptySet())

        assertThat(emissions.map { it.isRingbackNeeded }).containsExactly(false, true, false)
            .inOrder()
    }

    @Test
    fun `test that invoke emits a session for a call that is in progress when the collection starts`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(getCallHandleListUseCase(ChatCallStatus.Unknown)).thenReturn(listOf(CHAT_ID))
            whenever(getChatCallUseCase(CHAT_ID))
                .thenReturn(call(ChatCallStatus.InProgress, hasLocalVideo = true))

            backgroundScope.launch { underTest().toList(emissions) }

            assertThat(emissions.last().session).isEqualTo(
                CallAudioSession(
                    AudioDevice.SpeakerPhone,
                    isDefaultReevaluated = true,
                    isStartedByCall = true,
                )
            )
        }

    @Test
    fun `test that invoke continues when the current calls cannot be read`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(getCallHandleListUseCase(ChatCallStatus.Unknown))
                .thenThrow(RuntimeException("error"))
            backgroundScope.launch { underTest().toList(emissions) }

            callUpdates.emit(call(ChatCallStatus.Joining))

            assertThat(emissions.last().session).isNotNull()
        }

    @Test
    fun `test that invoke continues when an update fails`() = runMonitorTest {
        whenever(getDefaultCallAudioDeviceUseCase(CallAudioScenario.AudioCall))
            .thenThrow(RuntimeException("error"))
        callUpdates.emit(call(ChatCallStatus.Joining))
        doReturn(AudioDevice.Earpiece).whenever(getDefaultCallAudioDeviceUseCase)
            .invoke(CallAudioScenario.AudioCall)

        callUpdates.emit(call(ChatCallStatus.Joining))

        assertThat(emissions.last().session).isEqualTo(
            CallAudioSession(
                AudioDevice.Earpiece,
                isDefaultReevaluated = false,
                isStartedByCall = true,
            )
        )
    }

    private fun runMonitorTest(block: suspend TestScope.() -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            backgroundScope.launch { underTest().toList(emissions) }
            block()
        }

    private fun call(
        status: ChatCallStatus,
        chatId: Long = CHAT_ID,
        hasLocalVideo: Boolean = false,
        isRinging: Boolean = false,
        isIgnored: Boolean = false,
    ) = ChatCall(
        chatId = chatId,
        callId = chatId + 1,
        status = status,
        hasLocalVideo = hasLocalVideo,
        isRinging = isRinging,
        isIgnored = isIgnored,
    )

    private val idleState = CallAudioState(
        session = null,
        isRingbackNeeded = false,
        ringingChatIds = emptySet(),
    )

    companion object {
        private const val CHAT_ID = 123L
        private const val OTHER_CHAT_ID = 456L
    }
}

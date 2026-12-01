package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatCallTermCodeType
import mega.privacy.android.domain.entity.call.EndCallReason
import mega.privacy.android.domain.entity.call.SystemCallDirection
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import mega.privacy.android.domain.entity.call.SystemCallRegistrationChange
import mega.privacy.android.domain.entity.meeting.FakeIncomingCallState
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.meeting.IsPendingToHangUpUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorFakeIncomingCallStateUseCase
import mega.privacy.android.domain.usecase.permisison.HasRecordAudioPermissionUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorSystemCallRegistrationUseCaseTest {
    private lateinit var underTest: MonitorSystemCallRegistrationUseCase
    private lateinit var callUpdates: MutableSharedFlow<ChatCall>
    private lateinit var fakeIncomingCalls: MutableSharedFlow<Map<Long, FakeIncomingCallState>>
    private lateinit var operations: MutableList<SystemCallRegistrationChange>
    private var isEnabled = true
    private var hasRecordAudioPermission = true

    private val isSystemCallIntegrationEnabledUseCase = mock<IsSystemCallIntegrationEnabledUseCase>()
    private val monitorChatCallUpdatesUseCase = mock<MonitorChatCallUpdatesUseCase>()
    private val monitorFakeIncomingCallStateUseCase = mock<MonitorFakeIncomingCallStateUseCase>()
    private val getChatCallUseCase = mock<GetChatCallUseCase>()
    private val isPendingToHangUpUseCase = mock<IsPendingToHangUpUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val hasRecordAudioPermissionUseCase = mock<HasRecordAudioPermissionUseCase>()

    @BeforeEach
    fun setUp() = runTest {
        reset(
            isSystemCallIntegrationEnabledUseCase,
            monitorChatCallUpdatesUseCase,
            monitorFakeIncomingCallStateUseCase,
            getChatCallUseCase,
            isPendingToHangUpUseCase,
            getMyUserHandleUseCase,
            hasRecordAudioPermissionUseCase,
        )
        callUpdates = MutableSharedFlow()
        fakeIncomingCalls = MutableSharedFlow()
        operations = mutableListOf()
        isEnabled = true
        hasRecordAudioPermission = true
        whenever(isSystemCallIntegrationEnabledUseCase()).thenAnswer { isEnabled }
        whenever(hasRecordAudioPermissionUseCase()).thenAnswer { hasRecordAudioPermission }
        whenever(isPendingToHangUpUseCase(any())).thenReturn(false)
        whenever(monitorChatCallUpdatesUseCase()).thenReturn(callUpdates)
        whenever(monitorFakeIncomingCallStateUseCase()).thenReturn(fakeIncomingCalls)
        underTest = MonitorSystemCallRegistrationUseCase(
            isSystemCallIntegrationEnabledUseCase = isSystemCallIntegrationEnabledUseCase,
            monitorChatCallUpdatesUseCase = monitorChatCallUpdatesUseCase,
            monitorFakeIncomingCallStateUseCase = monitorFakeIncomingCallStateUseCase,
            getChatCallUseCase = getChatCallUseCase,
            isPendingToHangUpUseCase = isPendingToHangUpUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            hasRecordAudioPermissionUseCase = hasRecordAudioPermissionUseCase,
        )
    }

    @Test
    fun `test that invoke registers an incoming call when the call rings`() = runMonitorTest {
        callUpdates.emit(ringingCall())

        assertThat(operations).containsExactly(
            SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
        )
    }

    @Test
    fun `test that invoke registers an incoming call only once when the ringing call updates again`() =
        runMonitorTest {
            callUpdates.emit(ringingCall())
            callUpdates.emit(ringingCall(changes = listOf(ChatCallChanges.CallComposition)))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
            )
        }

    @Test
    fun `test that invoke does not register a ringing call when the integration is disabled`() =
        runMonitorTest {
            isEnabled = false

            callUpdates.emit(ringingCall())

            assertThat(operations).isEmpty()
        }

    @Test
    fun `test that invoke registers the next call when the integration is enabled again`() =
        runMonitorTest {
            isEnabled = false
            callUpdates.emit(ringingCall())
            isEnabled = true

            callUpdates.emit(ringingCall(changes = listOf(ChatCallChanges.CallComposition)))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
            )
        }

    @Test
    fun `test that invoke does not register a ringing call when the record audio permission is not granted`() =
        runMonitorTest {
            hasRecordAudioPermission = false

            callUpdates.emit(ringingCall())

            assertThat(operations).isEmpty()
        }

    @Test
    fun `test that invoke registers the ringing call when the record audio permission is granted while the call rings`() =
        runMonitorTest {
            hasRecordAudioPermission = false
            callUpdates.emit(ringingCall())
            hasRecordAudioPermission = true

            callUpdates.emit(ringingCall(changes = listOf(ChatCallChanges.CallComposition)))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
            )
        }

    @Test
    fun `test that invoke registers an outgoing call when the user answers in the app a call that was not registered without the record audio permission`() =
        runMonitorTest {
            hasRecordAudioPermission = false
            callUpdates.emit(ringingCall())
            hasRecordAudioPermission = true

            callUpdates.emit(statusCall(ChatCallStatus.Connecting))
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Outgoing, isVideo = false),
                SystemCallRegistrationChange.SetActive(CHAT_ID),
            ).inOrder()
        }

    @Test
    fun `test that invoke does not register a ringing call when the call is ignored`() =
        runMonitorTest {
            callUpdates.emit(ringingCall(isIgnored = true))

            assertThat(operations).isEmpty()
        }

    @Test
    fun `test that invoke disconnects the call as rejected when the registered call is ignored`() =
        runMonitorTest {
            callUpdates.emit(ringingCall())

            callUpdates.emit(ringingCall(isIgnored = true, changes = listOf(ChatCallChanges.Status)))

            assertThat(operations.last()).isEqualTo(
                SystemCallRegistrationChange.Disconnect(CHAT_ID, SystemCallDisconnectReason.Rejected),
            )
        }

    @ParameterizedTest(name = "answered by another client: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke disconnects the call when the registered call stops ringing`(
        isAnsweredByAnotherClient: Boolean,
    ) = runMonitorTest {
        whenever(getMyUserHandleUseCase()).thenReturn(MY_USER_HANDLE)
        callUpdates.emit(ringingCall())

        callUpdates.emit(
            ringingCall(
                isRinging = false,
                changes = listOf(ChatCallChanges.RingingStatus),
                peerIdParticipants = if (isAnsweredByAnotherClient) {
                    listOf(OTHER_USER_HANDLE, MY_USER_HANDLE)
                } else {
                    listOf(OTHER_USER_HANDLE)
                },
            )
        )

        val expectedReason = if (isAnsweredByAnotherClient) {
            SystemCallDisconnectReason.AnsweredElsewhere
        } else {
            SystemCallDisconnectReason.Missed
        }
        assertThat(operations.last())
            .isEqualTo(SystemCallRegistrationChange.Disconnect(CHAT_ID, expectedReason))
    }

    @ParameterizedTest(name = "hasLocalVideo: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke answers the call with the local video state when the registered incoming call is in progress`(
        hasLocalVideo: Boolean,
    ) = runMonitorTest {
        callUpdates.emit(ringingCall())

        callUpdates.emit(statusCall(ChatCallStatus.Connecting))
        callUpdates.emit(statusCall(ChatCallStatus.InProgress, hasLocalVideo = hasLocalVideo))

        assertThat(operations).containsExactly(
            SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
            SystemCallRegistrationChange.Answer(CHAT_ID, isVideo = hasLocalVideo),
        ).inOrder()
    }

    @ParameterizedTest(name = "hasLocalVideo: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke answers the call once when the registered incoming call enters the waiting room`(
        hasLocalVideo: Boolean,
    ) = runMonitorTest {
        callUpdates.emit(ringingCall())

        callUpdates.emit(statusCall(ChatCallStatus.Connecting))
        callUpdates.emit(statusCall(ChatCallStatus.WaitingRoom, hasLocalVideo = hasLocalVideo))
        callUpdates.emit(statusCall(ChatCallStatus.Joining))
        callUpdates.emit(statusCall(ChatCallStatus.InProgress))

        assertThat(operations).containsExactly(
            SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
            SystemCallRegistrationChange.Answer(CHAT_ID, isVideo = hasLocalVideo),
        ).inOrder()
    }

    @ParameterizedTest(name = "status: {0}, hasLocalVideo: {1}")
    @MethodSource("provideOutgoingParameters")
    fun `test that invoke registers an outgoing call when the local user starts or joins a call`(
        status: ChatCallStatus,
        hasLocalVideo: Boolean,
    ) = runMonitorTest {
        callUpdates.emit(statusCall(status, hasLocalVideo = hasLocalVideo))

        assertThat(operations.first()).isEqualTo(
            SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Outgoing, isVideo = hasLocalVideo),
        )
    }

    @Test
    fun `test that invoke sets the outgoing call active when the call is in progress`() =
        runMonitorTest {
            callUpdates.emit(statusCall(ChatCallStatus.Connecting))
            callUpdates.emit(statusCall(ChatCallStatus.Joining))
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Outgoing, isVideo = false),
                SystemCallRegistrationChange.SetActive(CHAT_ID),
            ).inOrder()
        }

    @Test
    fun `test that invoke sets the outgoing call active when the local user enters the waiting room`() =
        runMonitorTest {
            callUpdates.emit(statusCall(ChatCallStatus.Connecting))
            callUpdates.emit(statusCall(ChatCallStatus.WaitingRoom))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Outgoing, isVideo = false),
                SystemCallRegistrationChange.SetActive(CHAT_ID),
            ).inOrder()
        }

    @Test
    fun `test that invoke does not set the call active again when the local user is admitted from the waiting room`() =
        runMonitorTest {
            callUpdates.emit(statusCall(ChatCallStatus.Connecting))
            callUpdates.emit(statusCall(ChatCallStatus.WaitingRoom))
            callUpdates.emit(statusCall(ChatCallStatus.Joining))
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Outgoing, isVideo = false),
                SystemCallRegistrationChange.SetActive(CHAT_ID),
            ).inOrder()
        }

    @Test
    fun `test that invoke does not change the active call when a moderator moves the local user back to the waiting room`() =
        runMonitorTest {
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            callUpdates.emit(
                statusCall(
                    ChatCallStatus.WaitingRoom,
                    changes = listOf(ChatCallChanges.Status, ChatCallChanges.WaitingRoomPushedFromCall),
                )
            )
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Outgoing, isVideo = false),
                SystemCallRegistrationChange.SetActive(CHAT_ID),
            ).inOrder()
        }

    @ParameterizedTest(name = "status: {0}, termCode: {1}, endCallReason: {2}")
    @MethodSource("provideWaitingRoomDisconnectParameters")
    fun `test that invoke disconnects the call with the reason when the call in the waiting room ends`(
        status: ChatCallStatus,
        termCode: ChatCallTermCodeType?,
        endCallReason: EndCallReason?,
        expected: SystemCallDisconnectReason,
    ) = runMonitorTest {
        callUpdates.emit(statusCall(ChatCallStatus.WaitingRoom))

        callUpdates.emit(
            ChatCall(
                chatId = CHAT_ID,
                callId = CALL_ID,
                status = status,
                termCode = termCode,
                endCallReason = endCallReason,
                changes = listOf(ChatCallChanges.Status),
            )
        )

        assertThat(operations).containsExactly(
            SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Outgoing, isVideo = false),
            SystemCallRegistrationChange.SetActive(CHAT_ID),
            SystemCallRegistrationChange.Disconnect(CHAT_ID, expected),
        ).inOrder()
    }

    @Test
    fun `test that invoke registers and sets the call active when a call that is not registered is in progress`() =
        runMonitorTest {
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Outgoing, isVideo = false),
                SystemCallRegistrationChange.SetActive(CHAT_ID),
            ).inOrder()
        }

    @ParameterizedTest(name = "status: {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["Connecting", "WaitingRoom", "Joining", "InProgress"],
    )
    fun `test that invoke does not register an outgoing call when the integration is disabled`(
        status: ChatCallStatus,
    ) = runMonitorTest {
        isEnabled = false

        callUpdates.emit(statusCall(status))

        assertThat(operations).isEmpty()
    }

    @Test
    fun `test that invoke does not register a call when the status did not change`() =
        runMonitorTest {
            callUpdates.emit(
                ChatCall(
                    chatId = CHAT_ID,
                    callId = CALL_ID,
                    status = ChatCallStatus.InProgress,
                    changes = listOf(ChatCallChanges.LocalAVFlags),
                )
            )

            assertThat(operations).isEmpty()
        }

    @Test
    fun `test that invoke sets the registered call inactive when the call is put on hold`() =
        runMonitorTest {
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            callUpdates.emit(onHoldCall(isOnHold = true))

            assertThat(operations.last()).isEqualTo(SystemCallRegistrationChange.SetInactive(CHAT_ID))
        }

    @Test
    fun `test that invoke sets the registered call active when the call is resumed`() =
        runMonitorTest {
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))
            callUpdates.emit(onHoldCall(isOnHold = true))

            callUpdates.emit(onHoldCall(isOnHold = false))

            assertThat(operations.last()).isEqualTo(SystemCallRegistrationChange.SetActive(CHAT_ID))
            assertThat(operations).hasSize(4)
        }

    @Test
    fun `test that invoke does not change the active state when the call is not registered`() =
        runMonitorTest {
            callUpdates.emit(
                ChatCall(
                    chatId = CHAT_ID,
                    callId = CALL_ID,
                    status = ChatCallStatus.InProgress,
                    isOnHold = true,
                    changes = listOf(ChatCallChanges.OnHold),
                )
            )

            assertThat(operations).isEmpty()
        }

    @ParameterizedTest(name = "status: {0}, termCode: {1}, endCallReason: {2}, isIncoming: {3}")
    @MethodSource("provideDisconnectParameters")
    fun `test that invoke disconnects the registered call with the reason when the call ends`(
        status: ChatCallStatus,
        termCode: ChatCallTermCodeType?,
        endCallReason: EndCallReason?,
        isIncoming: Boolean,
        expected: SystemCallDisconnectReason,
    ) = runMonitorTest {
        callUpdates.emit(statusCall(ChatCallStatus.InProgress))

        callUpdates.emit(
            ChatCall(
                chatId = CHAT_ID,
                callId = CALL_ID,
                status = status,
                termCode = termCode,
                endCallReason = endCallReason,
                isIncoming = isIncoming,
                changes = listOf(ChatCallChanges.Status),
            )
        )

        assertThat(operations.last())
            .isEqualTo(SystemCallRegistrationChange.Disconnect(CHAT_ID, expected))
    }

    @Test
    fun `test that invoke disconnects the call only once when the call ends`() = runMonitorTest {
        callUpdates.emit(statusCall(ChatCallStatus.InProgress))

        callUpdates.emit(statusCall(ChatCallStatus.TerminatingUserParticipation))
        callUpdates.emit(statusCall(ChatCallStatus.Destroyed))

        assertThat(operations.filterIsInstance<SystemCallRegistrationChange.Disconnect>())
            .hasSize(1)
    }

    @Test
    fun `test that invoke does not disconnect a call that is not registered`() = runMonitorTest {
        callUpdates.emit(statusCall(ChatCallStatus.Destroyed))

        assertThat(operations).isEmpty()
    }

    @ParameterizedTest(name = "state: {0}")
    @EnumSource(value = FakeIncomingCallState::class, names = ["Notification", "Screen"])
    fun `test that invoke registers an incoming call when a call push message arrives`(
        state: FakeIncomingCallState,
    ) = runMonitorTest {
        fakeIncomingCalls.emit(mapOf(CHAT_ID to state))

        assertThat(operations).containsExactly(
            SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
        )
    }

    @ParameterizedTest(name = "state: {0}")
    @EnumSource(value = FakeIncomingCallState::class, names = ["Dismiss", "Remove"])
    fun `test that invoke does not register a call for a push message state that does not ring`(
        state: FakeIncomingCallState,
    ) = runMonitorTest {
        fakeIncomingCalls.emit(mapOf(CHAT_ID to state))

        assertThat(operations).isEmpty()
    }

    @Test
    fun `test that invoke does not register a call from a push message when the integration is disabled`() =
        runMonitorTest {
            isEnabled = false

            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Notification))

            assertThat(operations).isEmpty()
        }

    @Test
    fun `test that invoke does not register a call from a push message when the record audio permission is not granted`() =
        runMonitorTest {
            hasRecordAudioPermission = false

            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Notification))
            callUpdates.emit(ringingCall())

            assertThat(operations).isEmpty()
        }

    @Test
    fun `test that invoke registers the call once when the push message and the ringing call arrive`() =
        runMonitorTest {
            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Notification))
            callUpdates.emit(ringingCall())
            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Screen))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
            )
        }

    @Test
    fun `test that invoke answers the call registered from a push message when the call is in progress`() =
        runMonitorTest {
            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Notification))

            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            assertThat(operations.last())
                .isEqualTo(SystemCallRegistrationChange.Answer(CHAT_ID, isVideo = false))
        }

    @ParameterizedTest(name = "remaining state: {0}")
    @MethodSource("provideRemovedFakeIncomingCalls")
    fun `test that invoke disconnects the call as missed when the push message is removed before the call is retrieved`(
        calls: Map<Long, FakeIncomingCallState>,
    ) = runMonitorTest {
        whenever(getChatCallUseCase(CHAT_ID)).thenReturn(null)
        fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Notification))

        fakeIncomingCalls.emit(calls)

        assertThat(operations.last())
            .isEqualTo(SystemCallRegistrationChange.Disconnect(CHAT_ID, SystemCallDisconnectReason.Missed))
    }

    @Test
    fun `test that invoke does not disconnect the call when the push message is removed and the call is retrieved`() =
        runMonitorTest {
            whenever(getChatCallUseCase(CHAT_ID)).thenReturn(ringingCall())
            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Notification))

            fakeIncomingCalls.emit(emptyMap())

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
            )
        }

    @Test
    fun `test that invoke does not disconnect the call when the push message is dismissed`() =
        runMonitorTest {
            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Notification))

            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Dismiss))

            assertThat(operations).containsExactly(
                SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
            )
        }

    @Test
    fun `test that invoke does not register a ringing call when the call is pending to hang up`() =
        runMonitorTest {
            whenever(isPendingToHangUpUseCase(CHAT_ID)).thenReturn(true)

            callUpdates.emit(ringingCall())

            assertThat(operations).isEmpty()
        }

    @Test
    fun `test that invoke disconnects the call when the push message is removed and the retrieved call does not ring`() =
        runMonitorTest {
            whenever(getMyUserHandleUseCase()).thenReturn(MY_USER_HANDLE)
            whenever(getChatCallUseCase(CHAT_ID)).thenReturn(
                ringingCall(isRinging = false, peerIdParticipants = listOf(MY_USER_HANDLE))
            )
            fakeIncomingCalls.emit(mapOf(CHAT_ID to FakeIncomingCallState.Notification))

            fakeIncomingCalls.emit(emptyMap())

            assertThat(operations.last()).isEqualTo(
                SystemCallRegistrationChange.Disconnect(
                    CHAT_ID,
                    SystemCallDisconnectReason.AnsweredElsewhere,
                )
            )
        }

    @Test
    fun `test that invoke sets the call inactive only once when the hold update repeats`() =
        runMonitorTest {
            callUpdates.emit(statusCall(ChatCallStatus.InProgress))

            repeat(2) { callUpdates.emit(onHoldCall(isOnHold = true)) }

            assertThat(operations.filterIsInstance<SystemCallRegistrationChange.SetInactive>())
                .hasSize(1)
        }

    @Test
    fun `test that invoke applies the next update when an update fails`() = runMonitorTest {
        whenever(isPendingToHangUpUseCase(OTHER_CHAT_ID)).thenThrow(IllegalStateException("failed"))

        callUpdates.emit(ringingCall(chatId = OTHER_CHAT_ID))
        callUpdates.emit(ringingCall())

        assertThat(operations).containsExactly(
            SystemCallRegistrationChange.Register(CHAT_ID, SystemCallDirection.Incoming, isVideo = false),
        )
    }

    private fun runMonitorTest(block: suspend TestScope.() -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            backgroundScope.launch { underTest().toList(operations) }
            block()
        }

    private fun onHoldCall(isOnHold: Boolean) = ChatCall(
        chatId = CHAT_ID,
        callId = CALL_ID,
        status = ChatCallStatus.InProgress,
        isOnHold = isOnHold,
        changes = listOf(ChatCallChanges.OnHold),
    )

    private fun ringingCall(
        chatId: Long = CHAT_ID,
        isRinging: Boolean = true,
        isIgnored: Boolean = false,
        changes: List<ChatCallChanges> = listOf(ChatCallChanges.RingingStatus),
        peerIdParticipants: List<Long> = emptyList(),
    ) = ChatCall(
        chatId = chatId,
        callId = CALL_ID,
        status = ChatCallStatus.UserNoPresent,
        isRinging = isRinging,
        isIgnored = isIgnored,
        isIncoming = true,
        changes = changes,
        peerIdParticipants = peerIdParticipants,
    )

    private fun statusCall(
        status: ChatCallStatus,
        hasLocalVideo: Boolean = false,
        changes: List<ChatCallChanges> = listOf(ChatCallChanges.Status),
    ) = ChatCall(
        chatId = CHAT_ID,
        callId = CALL_ID,
        status = status,
        hasLocalVideo = hasLocalVideo,
        changes = changes,
    )

    private fun provideOutgoingParameters(): Stream<Arguments> = Stream.of(
        Arguments.of(ChatCallStatus.Connecting, false),
        Arguments.of(ChatCallStatus.Connecting, true),
        Arguments.of(ChatCallStatus.WaitingRoom, false),
        Arguments.of(ChatCallStatus.WaitingRoom, true),
        Arguments.of(ChatCallStatus.Joining, false),
        Arguments.of(ChatCallStatus.InProgress, true),
    )

    private fun provideDisconnectParameters(): Stream<Arguments> {
        val terminating = ChatCallStatus.TerminatingUserParticipation
        val destroyed = ChatCallStatus.Destroyed
        return Stream.of(
            Arguments.of(terminating, ChatCallTermCodeType.Hangup, null, false, SystemCallDisconnectReason.Local),
            Arguments.of(terminating, null, null, false, SystemCallDisconnectReason.Local),
            Arguments.of(terminating, ChatCallTermCodeType.Invalid, null, true, SystemCallDisconnectReason.Local),
            Arguments.of(terminating, ChatCallTermCodeType.Reject, null, true, SystemCallDisconnectReason.Rejected),
            Arguments.of(terminating, ChatCallTermCodeType.Error, null, false, SystemCallDisconnectReason.Error),
            Arguments.of(terminating, ChatCallTermCodeType.ProtocolVersion, null, false, SystemCallDisconnectReason.Error),
            Arguments.of(terminating, ChatCallTermCodeType.Kicked, null, false, SystemCallDisconnectReason.Remote),
            Arguments.of(terminating, ChatCallTermCodeType.CallDurationLimit, null, false, SystemCallDisconnectReason.Remote),
            Arguments.of(terminating, ChatCallTermCodeType.TooManyParticipants, null, false, SystemCallDisconnectReason.Remote),
            Arguments.of(destroyed, null, EndCallReason.Ended, false, SystemCallDisconnectReason.Remote),
            Arguments.of(destroyed, null, EndCallReason.ByModerator, true, SystemCallDisconnectReason.Remote),
            Arguments.of(destroyed, null, EndCallReason.Failed, false, SystemCallDisconnectReason.Error),
            Arguments.of(destroyed, null, EndCallReason.Rejected, true, SystemCallDisconnectReason.Rejected),
            Arguments.of(destroyed, null, EndCallReason.Rejected, false, SystemCallDisconnectReason.Remote),
            Arguments.of(destroyed, null, EndCallReason.NoAnswer, true, SystemCallDisconnectReason.Missed),
            Arguments.of(destroyed, null, EndCallReason.NoAnswer, false, SystemCallDisconnectReason.Remote),
            Arguments.of(destroyed, null, EndCallReason.Cancelled, true, SystemCallDisconnectReason.Missed),
            Arguments.of(destroyed, null, EndCallReason.Cancelled, false, SystemCallDisconnectReason.Local),
            Arguments.of(destroyed, null, null, false, SystemCallDisconnectReason.Remote),
            Arguments.of(ChatCallStatus.Unknown, null, null, false, SystemCallDisconnectReason.Remote),
        )
    }

    private fun provideWaitingRoomDisconnectParameters(): Stream<Arguments> {
        val terminating = ChatCallStatus.TerminatingUserParticipation
        return Stream.of(
            Arguments.of(terminating, ChatCallTermCodeType.Hangup, null, SystemCallDisconnectReason.Local),
            Arguments.of(terminating, ChatCallTermCodeType.Kicked, null, SystemCallDisconnectReason.Remote),
            Arguments.of(terminating, ChatCallTermCodeType.WaitingRoomTimeout, null, SystemCallDisconnectReason.Remote),
            Arguments.of(ChatCallStatus.Destroyed, null, EndCallReason.Ended, SystemCallDisconnectReason.Remote),
        )
    }

    private fun provideRemovedFakeIncomingCalls(): Stream<Arguments> = Stream.of(
        Arguments.of(emptyMap<Long, FakeIncomingCallState>()),
        Arguments.of(mapOf(CHAT_ID to FakeIncomingCallState.Remove)),
        Arguments.of(mapOf(OTHER_CHAT_ID to FakeIncomingCallState.Dismiss)),
    )

    companion object {
        private const val CHAT_ID = 123L
        private const val OTHER_CHAT_ID = 789L
        private const val CALL_ID = 456L
        private const val MY_USER_HANDLE = 1L
        private const val OTHER_USER_HANDLE = 2L
    }
}

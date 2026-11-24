package mega.privacy.android.app.meeting.fragments

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.main.controllers.ChatController
import mega.privacy.android.app.meeting.CallLocalVideoController
import mega.privacy.android.app.meeting.activity.MeetingActivity.Companion.MEETING_CHAT_ID
import mega.privacy.android.app.presentation.mapper.GetStringFromStringResMapper
import mega.privacy.android.app.presentation.myaccount.InstantTaskExecutorExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatSession
import mega.privacy.android.domain.entity.call.ChatSessionChanges
import mega.privacy.android.domain.entity.call.ChatSessionStatus
import mega.privacy.android.domain.entity.call.ChatSessionUpdatesResult
import mega.privacy.android.domain.entity.call.ParticipantsCountChange
import mega.privacy.android.domain.entity.call.UnansweredOutgoingCall
import mega.privacy.android.domain.entity.meeting.SubtitleCallType
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.MonitorChatListItemUpdates
import mega.privacy.android.domain.usecase.MonitorContactCacheUpdates
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarUseCase
import mega.privacy.android.domain.usecase.call.AmIAloneOnAnyCallUseCase
import mega.privacy.android.domain.usecase.call.BroadcastCallEndedUseCase
import mega.privacy.android.domain.usecase.call.GetChatCallUseCase
import mega.privacy.android.domain.usecase.call.HangChatCallUseCase
import mega.privacy.android.domain.usecase.call.MonitorParticipatingInAnotherCallUseCase
import mega.privacy.android.domain.usecase.call.MonitorUnansweredOutgoingCallsUseCase
import mega.privacy.android.domain.usecase.call.SetChatVideoInDeviceUseCase
import mega.privacy.android.domain.usecase.call.StartCallUseCase
import mega.privacy.android.domain.usecase.chat.EndCallUseCase
import mega.privacy.android.domain.usecase.chat.HoldChatCallUseCase
import mega.privacy.android.domain.usecase.chat.IsEphemeralPlusPlusUseCase
import mega.privacy.android.domain.usecase.chat.MonitorCallReconnectingStatusUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatConnectionStateUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.SetChatTitleUseCase
import mega.privacy.android.domain.usecase.chat.link.JoinPublicChatUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.MonitorContactVisibilityUpdateUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.login.ChatLogoutUseCase
import mega.privacy.android.domain.usecase.meeting.EnableAudioLevelMonitorUseCase
import mega.privacy.android.domain.usecase.meeting.GetParticipantsChangesUseCase
import mega.privacy.android.domain.usecase.meeting.IsAudioLevelMonitorEnabledUseCase
import mega.privacy.android.domain.usecase.meeting.JoinMeetingAsGuestUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatSessionUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorLocalVideoChangedDueToProximitySensorUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorWaitingForOtherParticipantsHasEndedUseCase
import mega.privacy.android.domain.usecase.meeting.RequestHighResolutionVideoUseCase
import mega.privacy.android.domain.usecase.meeting.RequestLowResolutionVideoUseCase
import mega.privacy.android.domain.usecase.meeting.SendStatisticsMeetingsUseCase
import mega.privacy.android.domain.usecase.meeting.StopHighResolutionVideoUseCase
import mega.privacy.android.domain.usecase.meeting.StopLowResolutionVideoUseCase
import mega.privacy.android.domain.usecase.meeting.raisehandtospeak.IsRaiseToHandSuggestionShownUseCase
import mega.privacy.android.domain.usecase.meeting.raisehandtospeak.LowerHandToStopSpeakUseCase
import mega.privacy.android.domain.usecase.meeting.raisehandtospeak.RaiseHandToSpeakUseCase
import mega.privacy.android.domain.usecase.meeting.raisehandtospeak.SetRaiseToHandSuggestionShownUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.user.MonitorUserAvatarUpdatesUseCase
import nz.mega.sdk.MegaChatApiAndroid
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

@ExtendWith(value = [CoroutineMainDispatcherExtension::class, InstantTaskExecutorExtension::class])
class InMeetingViewModelTest {

    private lateinit var underTest: InMeetingViewModel

    private val chatId = 1L
    private val callId = 2L
    private val myUserHandle = 3L
    private val calleeUserHandle = 4L
    private val calleeClientId = 5L

    private val callUpdates = MutableSharedFlow<ChatCall>()
    private val participantsCountChanges = MutableSharedFlow<ParticipantsCountChange>()
    private val unansweredOutgoingCalls = MutableStateFlow(
        setOf(
            UnansweredOutgoingCall(
                chatId = chatId,
                callId = callId,
                status = ChatCallStatus.InProgress,
                isOneToOne = true,
            )
        )
    )
    private val sessionUpdates = MutableSharedFlow<ChatSessionUpdatesResult>()

    private val chatManagement = mock<ChatManagement>()
    private val monitorChatCallUpdatesUseCase = mock<MonitorChatCallUpdatesUseCase>()
    private val monitorChatSessionUpdatesUseCase = mock<MonitorChatSessionUpdatesUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val monitorChatListItemUpdates = mock<MonitorChatListItemUpdates>()
    private val monitorWaitingForOtherParticipantsHasEndedUseCase =
        mock<MonitorWaitingForOtherParticipantsHasEndedUseCase>()
    private val monitorLocalVideoChangedDueToProximitySensorUseCase =
        mock<MonitorLocalVideoChangedDueToProximitySensorUseCase>()
    private val monitorContactVisibilityUpdateUseCase =
        mock<MonitorContactVisibilityUpdateUseCase>()
    private val getParticipantsChangesUseCase = mock<GetParticipantsChangesUseCase>()
    private val amIAloneOnAnyCallUseCase = mock<AmIAloneOnAnyCallUseCase>()
    private val monitorUnansweredOutgoingCallsUseCase =
        mock<MonitorUnansweredOutgoingCallsUseCase>()
    private val monitorUserAvatarUpdatesUseCase = mock<MonitorUserAvatarUpdatesUseCase>()
    private val monitorContactCacheUpdates = mock<MonitorContactCacheUpdates>()
    private val monitorUserUpdates = mock<MonitorUserUpdates>()

    @BeforeEach
    fun setUp() {
        monitorUnansweredOutgoingCallsUseCase.stub {
            on { invoke() } doReturn unansweredOutgoingCalls
        }
        monitorChatCallUpdatesUseCase.stub { on { invoke() } doReturn callUpdates }
        monitorChatSessionUpdatesUseCase.stub { on { invoke() } doReturn sessionUpdates }
        getMyUserHandleUseCase.stub { onBlocking { invoke() } doReturn myUserHandle }
        monitorChatListItemUpdates.stub { on { invoke() } doReturn emptyFlow() }
        monitorWaitingForOtherParticipantsHasEndedUseCase.stub {
            on { invoke() } doReturn emptyFlow()
        }
        monitorLocalVideoChangedDueToProximitySensorUseCase.stub {
            on { invoke() } doReturn emptyFlow()
        }
        monitorContactVisibilityUpdateUseCase.stub { on { invoke() } doReturn emptyFlow() }
        getParticipantsChangesUseCase.stub { on { invoke() } doReturn emptyFlow() }
        amIAloneOnAnyCallUseCase.stub { on { invoke() } doReturn participantsCountChanges }
        monitorUserAvatarUpdatesUseCase.stub { on { invoke() } doReturn emptyFlow() }
        monitorContactCacheUpdates.stub { on { invoke() } doReturn emptyFlow() }
        monitorUserUpdates.stub { on { invoke() } doReturn emptyFlow() }

        underTest = InMeetingViewModel(
            inMeetingRepository = mock<InMeetingRepository>(),
            startCallUseCase = mock<StartCallUseCase>(),
            monitorCallReconnectingStatusUseCase = mock<MonitorCallReconnectingStatusUseCase>(),
            endCallUseCase = mock<EndCallUseCase>(),
            getParticipantsChangesUseCase = getParticipantsChangesUseCase,
            setChatVideoInDeviceUseCase = mock<SetChatVideoInDeviceUseCase>(),
            megaChatApiGateway = mock<MegaChatApiGateway>(),
            chatManagement = chatManagement,
            callLocalVideoController = mock<CallLocalVideoController>(),
            sendStatisticsMeetingsUseCase = mock<SendStatisticsMeetingsUseCase>(),
            enableAudioLevelMonitorUseCase = mock<EnableAudioLevelMonitorUseCase>(),
            isAudioLevelMonitorEnabledUseCase = mock<IsAudioLevelMonitorEnabledUseCase>(),
            monitorChatCallUpdatesUseCase = monitorChatCallUpdatesUseCase,
            monitorChatSessionUpdatesUseCase = monitorChatSessionUpdatesUseCase,
            monitorChatRoomUpdatesUseCase = mock<MonitorChatRoomUpdatesUseCase>(),
            requestHighResolutionVideoUseCase = mock<RequestHighResolutionVideoUseCase>(),
            requestLowResolutionVideoUseCase = mock<RequestLowResolutionVideoUseCase>(),
            stopHighResolutionVideoUseCase = mock<StopHighResolutionVideoUseCase>(),
            stopLowResolutionVideoUseCase = mock<StopLowResolutionVideoUseCase>(),
            getChatCallUseCase = mock<GetChatCallUseCase>(),
            getChatRoomUseCase = mock<GetChatRoomUseCase>(),
            broadcastCallEndedUseCase = mock<BroadcastCallEndedUseCase>(),
            hangChatCallUseCase = mock<HangChatCallUseCase>(),
            joinMeetingAsGuestUseCase = mock<JoinMeetingAsGuestUseCase>(),
            joinPublicChatUseCase = mock<JoinPublicChatUseCase>(),
            chatLogoutUseCase = mock<ChatLogoutUseCase>(),
            getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>(),
            holdChatCallUseCase = mock<HoldChatCallUseCase>(),
            monitorParticipatingInAnotherCallUseCase = mock<MonitorParticipatingInAnotherCallUseCase>(),
            getStringFromStringResMapper = mock<GetStringFromStringResMapper>(),
            isEphemeralPlusPlusUseCase = mock<IsEphemeralPlusPlusUseCase>(),
            raiseHandToSpeakUseCase = mock<RaiseHandToSpeakUseCase>(),
            lowerHandToStopSpeakUseCase = mock<LowerHandToStopSpeakUseCase>(),
            isRaiseToHandSuggestionShownUseCase = mock<IsRaiseToHandSuggestionShownUseCase>(),
            setRaiseToHandSuggestionShownUseCase = mock<SetRaiseToHandSuggestionShownUseCase>(),
            setChatTitleUseCase = mock<SetChatTitleUseCase>(),
            isConnectedToInternetUseCase = mock<IsConnectedToInternetUseCase>(),
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            amIAloneOnAnyCallUseCase = amIAloneOnAnyCallUseCase,
            monitorUnansweredOutgoingCallsUseCase = monitorUnansweredOutgoingCallsUseCase,
            monitorChatListItemUpdates = monitorChatListItemUpdates,
            monitorWaitingForOtherParticipantsHasEndedUseCase = monitorWaitingForOtherParticipantsHasEndedUseCase,
            monitorLocalVideoChangedDueToProximitySensorUseCase = monitorLocalVideoChangedDueToProximitySensorUseCase,
            monitorUserAvatarUpdatesUseCase = monitorUserAvatarUpdatesUseCase,
            context = mock<Context>(),
            getUserAvatarUseCase = mock<GetUserAvatarUseCase>(),
            monitorContactVisibilityUpdateUseCase = monitorContactVisibilityUpdateUseCase,
            monitorChatConnectionStateUseCase = mock<MonitorChatConnectionStateUseCase>(),
            monitorContactCacheUpdates = monitorContactCacheUpdates,
            monitorUserUpdates = monitorUserUpdates,
            megaChatApi = mock<MegaChatApiAndroid>(),
            chatController = mock<ChatController>(),
            savedStateHandle = SavedStateHandle(mapOf(MEETING_CHAT_ID to chatId)),
        )
    }

    @Test
    fun `test that updateCallSubtitle is Established when the call update arrives before the session update`() =
        runTest {
            callUpdates.emit(outgoingCall(status = ChatCallStatus.InProgress))

            underTest.state.test {
                assertThat(awaitItem().updateCallSubtitle).isEqualTo(SubtitleCallType.Calling)

                sessionUpdates.emit(
                    ChatSessionUpdatesResult(
                        session = calleeSessionInProgress,
                        call = outgoingCall(
                            status = ChatCallStatus.InProgress,
                            sessions = listOf(calleeSessionInProgress),
                        ),
                    )
                )

                val actual = expectMostRecentItem()
                assertThat(actual.updateCallSubtitle).isEqualTo(SubtitleCallType.Established)
                assertThat(actual.showCallDuration).isTrue()
            }
        }

    @Test
    fun `test that updateCallSubtitle is Established when the session update arrives before the call update`() =
        runTest {
            sessionUpdates.emit(
                ChatSessionUpdatesResult(
                    session = calleeSessionInProgress,
                    call = outgoingCall(
                        status = ChatCallStatus.Connecting,
                        sessions = listOf(calleeSessionInProgress),
                    ),
                )
            )
            callUpdates.emit(
                outgoingCall(
                    status = ChatCallStatus.InProgress,
                    sessions = listOf(calleeSessionInProgress),
                )
            )

            underTest.state.test {
                val actual = awaitItem()
                assertThat(actual.updateCallSubtitle).isEqualTo(SubtitleCallType.Established)
                assertThat(actual.showCallDuration).isTrue()
            }
        }

    @Test
    fun `test that updateCallSubtitle is Calling when no remote session is in progress`() =
        runTest {
            val ownSession = session(peerId = myUserHandle, status = ChatSessionStatus.Progress)
            callUpdates.emit(
                outgoingCall(status = ChatCallStatus.InProgress, sessions = listOf(ownSession))
            )

            underTest.state.test {
                val actual = awaitItem()
                assertThat(actual.updateCallSubtitle).isEqualTo(SubtitleCallType.Calling)
                assertThat(actual.showCallDuration).isFalse()
            }
        }

    @Test
    fun `test that updateCallSubtitle is Established when the outgoing call is not unanswered`() =
        runTest {
            unansweredOutgoingCalls.value = emptySet()
            callUpdates.emit(outgoingCall(status = ChatCallStatus.InProgress))

            underTest.state.test {
                val actual = awaitItem()
                assertThat(actual.updateCallSubtitle).isEqualTo(SubtitleCallType.Established)
                assertThat(actual.showCallDuration).isTrue()
            }
        }

    @Test
    fun `test that updateCallSubtitle is Established when the outgoing call is answered`() =
        runTest {
            callUpdates.emit(outgoingCall(status = ChatCallStatus.InProgress))

            underTest.state.test {
                assertThat(awaitItem().updateCallSubtitle).isEqualTo(SubtitleCallType.Calling)

                unansweredOutgoingCalls.value = emptySet()

                assertThat(awaitItem().updateCallSubtitle)
                    .isEqualTo(SubtitleCallType.Established)
            }
        }

    @Test
    fun `test that the waiting for others banner is shown when I am alone in an unanswered outgoing call`() =
        runTest {
            participantsCountChanges.emit(participantsCountChange(isReceivedChange = true))

            assertThat(underTest.showWaitingForOthersBanner.value).isTrue()
            assertThat(underTest.showOnlyMeBanner.value).isFalse()
        }

    @Test
    fun `test that the only me banner is shown when I am alone in a call that is not unanswered`() =
        runTest {
            unansweredOutgoingCalls.value = emptySet()

            participantsCountChanges.emit(participantsCountChange(isReceivedChange = false))

            assertThat(underTest.showWaitingForOthersBanner.value).isFalse()
            assertThat(underTest.showOnlyMeBanner.value).isTrue()
        }

    @Test
    fun `test that the waiting for others banner is shown when the call becomes unanswered after I am alone`() =
        runTest {
            unansweredOutgoingCalls.value = emptySet()
            participantsCountChanges.emit(participantsCountChange(isReceivedChange = false))

            unansweredOutgoingCalls.value = setOf(
                UnansweredOutgoingCall(
                    chatId = chatId,
                    callId = callId,
                    status = ChatCallStatus.InProgress,
                    isOneToOne = false,
                )
            )

            assertThat(underTest.showWaitingForOthersBanner.value).isTrue()
            assertThat(underTest.showOnlyMeBanner.value).isFalse()
        }

    @Test
    fun `test that the banners do not change when the call is answered while the last participants change is only me`() =
        runTest {
            participantsCountChanges.emit(participantsCountChange(isReceivedChange = false))
            assertThat(underTest.showWaitingForOthersBanner.value).isTrue()
            assertThat(underTest.showOnlyMeBanner.value).isFalse()

            unansweredOutgoingCalls.value = emptySet()

            assertThat(underTest.showWaitingForOthersBanner.value).isTrue()
            assertThat(underTest.showOnlyMeBanner.value).isFalse()
        }

    @Test
    fun `test that the banners are hidden when the answer adds a participant`() =
        runTest {
            participantsCountChanges.emit(participantsCountChange(isReceivedChange = false))
            unansweredOutgoingCalls.value = emptySet()

            participantsCountChanges.emit(
                participantsCountChange(isReceivedChange = true).copy(onlyMeInTheCall = false)
            )

            assertThat(underTest.showWaitingForOthersBanner.value).isFalse()
            assertThat(underTest.showOnlyMeBanner.value).isFalse()
        }

    private fun participantsCountChange(isReceivedChange: Boolean) = ParticipantsCountChange(
        chatId = chatId,
        callId = callId,
        onlyMeInTheCall = true,
        isReceivedChange = isReceivedChange,
    )

    private val calleeSessionInProgress
        get() = session(peerId = calleeUserHandle, status = ChatSessionStatus.Progress)

    private fun session(peerId: Long, status: ChatSessionStatus) = mock<ChatSession> {
        on { this.peerId } doReturn peerId
        on { this.clientId } doReturn calleeClientId
        on { this.status } doReturn status
        on { this.changes } doReturn listOf(ChatSessionChanges.Status)
    }

    private fun outgoingCall(
        status: ChatCallStatus,
        sessions: List<ChatSession> = emptyList(),
    ) = ChatCall(
        chatId = chatId,
        callId = callId,
        status = status,
        isOutgoing = true,
        changes = listOf(ChatCallChanges.Status),
        sessionByClientId = sessions.associateBy { it.clientId },
        sessionsClientId = sessions.map { it.clientId },
    )
}

package mega.privacy.android.app.presentation.meeting

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.R
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.meeting.activity.InCallInputs
import mega.privacy.android.app.meeting.activity.MeetingActivity
import mega.privacy.android.app.meeting.activity.MeetingActivityRepository
import mega.privacy.android.app.meeting.activity.MeetingActivityViewModel
import mega.privacy.android.app.presentation.mapper.GetPluralStringFromStringResMapper
import mega.privacy.android.app.presentation.mapper.GetStringFromStringResMapper
import mega.privacy.android.app.presentation.meeting.mapper.ChatParticipantMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import mega.privacy.android.domain.entity.call.CallNotificationType
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatCallTermCodeType
import mega.privacy.android.domain.entity.chat.ChatConnectionState
import mega.privacy.android.domain.entity.chat.ChatConnectionStatus
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.QueryChatLinkUseCase
import mega.privacy.android.domain.usecase.RemoveFromChat
import mega.privacy.android.domain.usecase.SetOpenInviteWithChatIdUseCase
import mega.privacy.android.domain.usecase.account.GetCurrentSubscriptionPlanUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.avatar.GetUserAvatarUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallAudioRouteUseCase
import mega.privacy.android.domain.usecase.call.SetCallSpeakerUseCase
import mega.privacy.android.domain.usecase.call.AllowUsersJoinCallUseCase
import mega.privacy.android.domain.usecase.call.AnswerChatCallUseCase
import mega.privacy.android.domain.usecase.call.BroadcastCallEndedUseCase
import mega.privacy.android.domain.usecase.call.CreateMeetingUseCase
import mega.privacy.android.domain.usecase.call.GetCallIdsOfOthersCallsUseCase
import mega.privacy.android.domain.usecase.call.GetChatCallUseCase
import mega.privacy.android.domain.usecase.call.HangChatCallUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallEndedUseCase
import mega.privacy.android.domain.usecase.call.RingIndividualInACallUseCase
import mega.privacy.android.domain.usecase.call.SetChatVideoInDeviceUseCase
import mega.privacy.android.domain.usecase.call.SetMeetingOnboardingAudioUseCase
import mega.privacy.android.domain.usecase.call.StartCallUseCase
import mega.privacy.android.domain.usecase.chat.CreateChatLinkUseCase
import mega.privacy.android.domain.usecase.chat.IsEphemeralPlusPlusUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatConnectionStateUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.StartConversationUseCase
import mega.privacy.android.domain.usecase.chat.UpdateChatPermissionsUseCase
import mega.privacy.android.domain.usecase.chat.participants.MonitorChatParticipantsUseCase
import mega.privacy.android.domain.usecase.contact.GetMyFullNameUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.InviteContactWithHandleUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.login.MonitorFinishActivityUseCase
import mega.privacy.android.domain.usecase.meeting.BroadcastCallScreenOpenedUseCase
import mega.privacy.android.domain.usecase.meeting.EnableOrDisableAudioUseCase
import mega.privacy.android.domain.usecase.meeting.EnableOrDisableVideoUseCase
import mega.privacy.android.domain.usecase.meeting.GetScheduledMeetingByChatUseCase
import mega.privacy.android.domain.usecase.meeting.IsMeetingPermissionsEducationShownUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatSessionUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorScheduledMeetingUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MuteAllPeersUseCase
import mega.privacy.android.domain.usecase.meeting.MutePeersUseCase
import mega.privacy.android.domain.usecase.meeting.SetMeetingPermissionsEducationShownUseCase
import mega.privacy.android.domain.usecase.meeting.StartVideoDeviceUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@ExperimentalCoroutinesApi
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MeetingActivityViewModelTest {

    private lateinit var underTest: MeetingActivityViewModel

    private val meetingActivityRepository: MeetingActivityRepository = mock()
    private val answerChatCallUseCase: AnswerChatCallUseCase = mock()
    private val getCallIdsOfOthersCallsUseCase: GetCallIdsOfOthersCallsUseCase = mock()
    private val getChatCallUseCase: GetChatCallUseCase = mock()
    private val chatManagement: ChatManagement = mock()
    private val setChatVideoInDeviceUseCase: SetChatVideoInDeviceUseCase = mock()
    private val checkChatLink: CheckChatLinkUseCase = mock()
    private val monitorChatParticipantsUseCase: MonitorChatParticipantsUseCase = mock()
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase = mock()
    private val monitorFinishActivityUseCase: MonitorFinishActivityUseCase = mock()
    private val monitorChatCallUpdatesUseCase: MonitorChatCallUpdatesUseCase = mock()
    private val monitorChatSessionUpdatesUseCase: MonitorChatSessionUpdatesUseCase = mock()
    private val getChatRoomUseCase: GetChatRoomUseCase = mock()
    private val monitorChatRoomUpdatesUseCase: MonitorChatRoomUpdatesUseCase = mock()
    private val queryChatLinkUseCase: QueryChatLinkUseCase = mock()
    private val setOpenInviteWithChatIdUseCase: SetOpenInviteWithChatIdUseCase = mock()
    private val chatParticipantMapper: ChatParticipantMapper = mock()
    private val isEphemeralPlusPlusUseCase: IsEphemeralPlusPlusUseCase = mock()
    private val createChatLinkUseCase: CreateChatLinkUseCase = mock()
    private val inviteContactWithHandleUseCase: InviteContactWithHandleUseCase = mock()
    private val updateChatPermissionsUseCase: UpdateChatPermissionsUseCase = mock()
    private val removeFromChaUseCase: RemoveFromChat = mock()
    private val startConversationUseCase: StartConversationUseCase = mock()
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase = mock()
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase = mock()
    private val hangChatCallUseCase: HangChatCallUseCase = mock()
    private val broadcastCallEndedUseCase: BroadcastCallEndedUseCase = mock()
    private val broadcastCallScreenOpenedUseCase: BroadcastCallScreenOpenedUseCase = mock()
    private val getScheduledMeetingByChatUseCase: GetScheduledMeetingByChatUseCase = mock()
    private val getMyFullNameUseCase: GetMyFullNameUseCase = mock()
    private val monitorUserUpdates: MonitorUserUpdates = mock()
    private val monitorScheduledMeetingUpdatesUseCase: MonitorScheduledMeetingUpdatesUseCase =
        mock()

    private val deviceGateway: DeviceGateway = mock()
    private val ringIndividualInACallUseCase: RingIndividualInACallUseCase = mock()
    private val allowUsersJoinCallUseCase: AllowUsersJoinCallUseCase = mock()
    private val mutePeersUseCase: MutePeersUseCase = mock()
    private val muteAllPeersUseCase: MuteAllPeersUseCase = mock()
    private val getStringFromStringResMapper: GetStringFromStringResMapper = mock()
    private val getPluralStringFromStringResMapper: GetPluralStringFromStringResMapper = mock()
    private val getCurrentSubscriptionPlanUseCase: GetCurrentSubscriptionPlanUseCase = mock()
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase = mock()
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase = mock()
    private val savedStateHandle: SavedStateHandle = mock()
    private val startVideoDeviceUseCase: StartVideoDeviceUseCase = mock()
    private val monitorCallEndedUseCase: MonitorCallEndedUseCase = mock()
    private val monitorCallAudioRouteUseCase: MonitorCallAudioRouteUseCase = mock()
    private val setCallSpeakerUseCase: SetCallSpeakerUseCase = mock()
    private val setMeetingOnboardingAudioUseCase: SetMeetingOnboardingAudioUseCase = mock()
    private val monitorChatConnectionStateUseCase: MonitorChatConnectionStateUseCase = mock()

    private val enableOrDisableVideoUseCase: EnableOrDisableVideoUseCase = mock()
    private val enableOrDisableAudioUseCase: EnableOrDisableAudioUseCase = mock()
    private val createMeetingUseCase: CreateMeetingUseCase = mock()
    private val startCallUseCase: StartCallUseCase = mock()
    private val getUserAvatarUseCase: GetUserAvatarUseCase = mock()
    private val isMeetingPermissionsEducationShownUseCase: IsMeetingPermissionsEducationShownUseCase =
        mock()
    private val setMeetingPermissionsEducationShownUseCase: SetMeetingPermissionsEducationShownUseCase =
        mock()

    private val context: Context = mock()

    private val chatId = 123L

    @BeforeEach
    fun setUp() {
        reset(
            meetingActivityRepository,
            answerChatCallUseCase,
            getCallIdsOfOthersCallsUseCase,
            getChatCallUseCase,
            chatManagement,
            setChatVideoInDeviceUseCase,
            checkChatLink,
            context,
            monitorChatParticipantsUseCase,
            monitorConnectivityUseCase,
            monitorFinishActivityUseCase,
            monitorChatCallUpdatesUseCase,
            monitorChatSessionUpdatesUseCase,
            getChatRoomUseCase,
            monitorChatRoomUpdatesUseCase,
            queryChatLinkUseCase,
            setOpenInviteWithChatIdUseCase,
            chatParticipantMapper,
            isEphemeralPlusPlusUseCase,
            createChatLinkUseCase,
            inviteContactWithHandleUseCase,
            updateChatPermissionsUseCase,
            removeFromChaUseCase,
            startConversationUseCase,
            isConnectedToInternetUseCase,
            monitorStorageStateEventUseCase,
            hangChatCallUseCase,
            broadcastCallEndedUseCase,
            broadcastCallScreenOpenedUseCase,
            getScheduledMeetingByChatUseCase,
            getMyFullNameUseCase,
            monitorUserUpdates,
            monitorScheduledMeetingUpdatesUseCase,
            deviceGateway,
            ringIndividualInACallUseCase,
            allowUsersJoinCallUseCase,
            mutePeersUseCase,
            muteAllPeersUseCase,
            getStringFromStringResMapper,
            getPluralStringFromStringResMapper,
            getCurrentSubscriptionPlanUseCase,
            getFeatureFlagValueUseCase,
            getMyUserHandleUseCase,
            startVideoDeviceUseCase,
            createMeetingUseCase,
            startCallUseCase,
            monitorCallEndedUseCase,
            enableOrDisableAudioUseCase,
            enableOrDisableVideoUseCase,
            monitorCallAudioRouteUseCase,
            setCallSpeakerUseCase,
            isMeetingPermissionsEducationShownUseCase,
            setMeetingPermissionsEducationShownUseCase,
            setMeetingOnboardingAudioUseCase,
            savedStateHandle,
        )
        wheneverBlocking { monitorChatConnectionStateUseCase() } doReturn emptyFlow()
        wheneverBlocking { monitorConnectivityUseCase() } doReturn emptyFlow()
        wheneverBlocking { monitorFinishActivityUseCase() } doReturn emptyFlow()
        wheneverBlocking { monitorChatCallUpdatesUseCase() } doReturn emptyFlow()
        wheneverBlocking { monitorChatSessionUpdatesUseCase() } doReturn emptyFlow()
        wheneverBlocking { monitorChatRoomUpdatesUseCase(chatId) } doReturn emptyFlow()
        wheneverBlocking { monitorStorageStateEventUseCase() } doReturn MutableStateFlow(
            StorageStateEvent(1L, StorageState.Unknown)
        )
        wheneverBlocking { monitorUserUpdates() } doReturn emptyFlow()
        wheneverBlocking { monitorScheduledMeetingUpdatesUseCase() } doReturn emptyFlow()
        wheneverBlocking { monitorCallEndedUseCase() } doReturn emptyFlow()
        wheneverBlocking { monitorCallAudioRouteUseCase() } doReturn emptyFlow()
    }

    private fun initUnderTest() {
        stubCommon()
        underTest = MeetingActivityViewModel(
            meetingActivityRepository = meetingActivityRepository,
            answerChatCallUseCase = answerChatCallUseCase,
            getCallIdsOfOthersCallsUseCase = getCallIdsOfOthersCallsUseCase,
            getChatCallUseCase = getChatCallUseCase,
            chatManagement = chatManagement,
            rtcAudioManagerController = mock(),
            setChatVideoInDeviceUseCase = setChatVideoInDeviceUseCase,
            checkChatLink = checkChatLink,
            context = context,
            monitorChatParticipantsUseCase = monitorChatParticipantsUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            monitorChatCallUpdatesUseCase = monitorChatCallUpdatesUseCase,
            monitorChatSessionUpdatesUseCase = monitorChatSessionUpdatesUseCase,
            getChatRoomUseCase = getChatRoomUseCase,
            monitorChatRoomUpdatesUseCase = monitorChatRoomUpdatesUseCase,
            queryChatLinkUseCase = queryChatLinkUseCase,
            setOpenInviteWithChatIdUseCase = setOpenInviteWithChatIdUseCase,
            chatParticipantMapper = chatParticipantMapper,
            isEphemeralPlusPlusUseCase = isEphemeralPlusPlusUseCase,
            createChatLinkUseCase = createChatLinkUseCase,
            inviteContactWithHandleUseCase = inviteContactWithHandleUseCase,
            updateChatPermissionsUseCase = updateChatPermissionsUseCase,
            removeFromChaUseCase = removeFromChaUseCase,
            startConversationUseCase = startConversationUseCase,
            isConnectedToInternetUseCase = isConnectedToInternetUseCase,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            hangChatCallUseCase = hangChatCallUseCase,
            broadcastCallEndedUseCase = broadcastCallEndedUseCase,
            broadcastCallScreenOpenedUseCase = broadcastCallScreenOpenedUseCase,
            getScheduledMeetingByChatUseCase = getScheduledMeetingByChatUseCase,
            getMyFullNameUseCase = getMyFullNameUseCase,
            monitorUserUpdates = monitorUserUpdates,
            monitorScheduledMeetingUpdatesUseCase = monitorScheduledMeetingUpdatesUseCase,
            deviceGateway = deviceGateway,
            ringIndividualInACallUseCase = ringIndividualInACallUseCase,
            allowUsersJoinCallUseCase = allowUsersJoinCallUseCase,
            mutePeersUseCase = mutePeersUseCase,
            muteAllPeersUseCase = muteAllPeersUseCase,
            getStringFromStringResMapper = getStringFromStringResMapper,
            getPluralStringFromStringResMapper = getPluralStringFromStringResMapper,
            getCurrentSubscriptionPlanUseCase = getCurrentSubscriptionPlanUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            savedStateHandle = savedStateHandle,
            enableOrDisableAudioUseCase = enableOrDisableAudioUseCase,
            enableOrDisableVideoUseCase = enableOrDisableVideoUseCase,
            startVideoDeviceUseCase = startVideoDeviceUseCase,
            monitorCallEndedUseCase = monitorCallEndedUseCase,
            createMeetingUseCase = createMeetingUseCase,
            startCallUseCase = startCallUseCase,
            monitorCallAudioRouteUseCase = monitorCallAudioRouteUseCase,
            setCallSpeakerUseCase = setCallSpeakerUseCase,
            monitorChatConnectionStateUseCase = monitorChatConnectionStateUseCase,
            getUserAvatarUseCase = getUserAvatarUseCase,
            megaChatRequestHandler = mock(),
            megaChatApi = mock(),
            isMeetingPermissionsEducationShownUseCase = isMeetingPermissionsEducationShownUseCase,
            setMeetingPermissionsEducationShownUseCase = setMeetingPermissionsEducationShownUseCase,
            setMeetingOnboardingAudioUseCase = setMeetingOnboardingAudioUseCase,
        )
    }

    private fun stubCommon() {
        whenever(savedStateHandle.get<Long>(MeetingActivity.MEETING_CHAT_ID)).thenReturn(chatId)
    }

    @Test
    fun `test that shouldShowPermissionsEducation returns true and marks the education as shown when it has not been shown`() =
        runTest {
            whenever(isMeetingPermissionsEducationShownUseCase()).thenReturn(false)

            initUnderTest()

            assertThat(underTest.shouldShowPermissionsEducation()).isTrue()
            verify(setMeetingPermissionsEducationShownUseCase).invoke()
        }

    @Test
    fun `test that shouldShowPermissionsEducation returns false and does not update the preference when it has already been shown`() =
        runTest {
            whenever(isMeetingPermissionsEducationShownUseCase()).thenReturn(true)

            initUnderTest()

            assertThat(underTest.shouldShowPermissionsEducation()).isFalse()
            verifyNoInteractions(setMeetingPermissionsEducationShownUseCase)
        }

    @Test
    fun `test that shouldShowPermissionsEducation returns true when reading the preference fails`() =
        runTest {
            whenever(isMeetingPermissionsEducationShownUseCase()).thenThrow(RuntimeException())

            initUnderTest()

            assertThat(underTest.shouldShowPermissionsEducation()).isTrue()
        }

    @ParameterizedTest
    @EnumSource(ChatConnectionStatus::class)
    fun `test that MonitorChatConnectionStateUseCase updates state if invoked with correct chatId`(
        chatConnectionStatus: ChatConnectionStatus,
    ) = runTest {
        val updateFlow = MutableStateFlow(
            ChatConnectionState(
                chatId = chatId,
                chatConnectionStatus = chatConnectionStatus
            )
        )

        whenever(monitorChatConnectionStateUseCase()).thenReturn(updateFlow)

        initUnderTest()
        underTest.monitorChatConnectionStatus(chatId)
        underTest.state.map { it.chatConnectionStatus }.test {
            assertThat(awaitItem()).isEqualTo(chatConnectionStatus)
        }
    }

    @ParameterizedTest
    @EnumSource(ChatConnectionStatus::class)
    fun `test that MonitorChatConnectionStateUseCase updates state if invoked with incorrect chatId`(
        chatConnectionStatus: ChatConnectionStatus,
    ) = runTest {
        val updateFlow = MutableStateFlow(
            ChatConnectionState(
                chatId = 321L,
                chatConnectionStatus = chatConnectionStatus
            )
        )

        whenever(monitorChatConnectionStateUseCase()).thenReturn(updateFlow)

        initUnderTest()
        underTest.monitorChatConnectionStatus(chatId)
        underTest.state.map { it.chatConnectionStatus }.test {
            assertThat(awaitItem()).isNull()
        }
    }

    @Test
    fun `test that onEditProfileClicked updates state if invoked with true value`() = runTest {
        initUnderTest()
        underTest.onEditProfileClicked(true)
        underTest.state.map { it.editProfileEvent }.test {
            assertThat(awaitItem()).isTrue()
        }
    }

    @Test
    fun `test that onEditProfileClicked updates state if invoked with false value`() = runTest {
        initUnderTest()
        underTest.onEditProfileClicked(false)
        underTest.state.map { it.editProfileEvent }.test {
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that onContactInfoClicked updates state if invoked with null value`() = runTest {
        initUnderTest()
        underTest.onContactInfoClicked(null)
        underTest.state.map { it.emailContactToShowInfo }.test {
            assertThat(awaitItem()).isNull()
        }
    }

    @Test
    fun `test that onContactInfoClicked updates state if invoked with value`() = runTest {
        initUnderTest()
        val email = "test@email.com"
        underTest.onContactInfoClicked(email)
        underTest.state.map { it.emailContactToShowInfo }.test {
            assertThat(awaitItem()).isEqualTo(email)
        }
    }

    @Test
    fun `test that free plan limits state is set when a generic notification reports CallUsersLimit`() =
        runTest {
            stubChatCallUpdate(
                status = ChatCallStatus.InProgress,
                changes = listOf(ChatCallChanges.GenericNotification),
                termCode = ChatCallTermCodeType.CallUsersLimit,
                notificationType = CallNotificationType.SFUError,
            )
            initUnderTest()

            underTest.state.map { it.callEndedDueToFreePlanLimits }.test {
                assertThat(awaitItem()).isTrue()
            }
            verifyNoInteractions(broadcastCallEndedUseCase)
        }

    @Test
    fun `test that too many participants state is set when a generic notification reports TooManyParticipants`() =
        runTest {
            stubChatCallUpdate(
                status = ChatCallStatus.InProgress,
                changes = listOf(ChatCallChanges.GenericNotification),
                termCode = ChatCallTermCodeType.TooManyParticipants,
                notificationType = CallNotificationType.SFUError,
            )
            initUnderTest()

            underTest.state.map { it.callEndedDueToTooManyParticipants }.test {
                assertThat(awaitItem()).isTrue()
            }
            verifyNoInteractions(broadcastCallEndedUseCase)
        }

    @Test
    fun `test that free plan limits state is set when the call ends due to CallUsersLimit`() =
        runTest {
            stubChatCallUpdate(
                status = ChatCallStatus.TerminatingUserParticipation,
                changes = listOf(ChatCallChanges.Status),
                termCode = ChatCallTermCodeType.CallUsersLimit,
            )
            initUnderTest()

            underTest.state.map { it.callEndedDueToFreePlanLimits }.test {
                assertThat(awaitItem()).isTrue()
            }
            verifyNoInteractions(broadcastCallEndedUseCase)
        }

    @Test
    fun `test that the call ended broadcast is sent when the call ends without a limit term code`() =
        runTest {
            stubChatCallUpdate(
                status = ChatCallStatus.TerminatingUserParticipation,
                changes = listOf(ChatCallChanges.Status),
                termCode = ChatCallTermCodeType.Hangup,
            )
            initUnderTest()

            verify(broadcastCallEndedUseCase).invoke(chatId)
        }

    @ParameterizedTest(name = " when the notification type is {0}")
    @EnumSource(
        value = CallNotificationType::class,
        names = ["SFUError"],
        mode = EnumSource.Mode.EXCLUDE
    )
    fun `test that no limit state is set when a generic notification is not an SFU error`(
        notificationType: CallNotificationType,
    ) = runTest {
        stubChatCallUpdate(
            status = ChatCallStatus.InProgress,
            changes = listOf(ChatCallChanges.GenericNotification),
            termCode = ChatCallTermCodeType.CallUsersLimit,
            notificationType = notificationType,
        )
        initUnderTest()

        underTest.state.map { it.callEndedDueToFreePlanLimits }.test {
            assertThat(awaitItem()).isFalse()
        }
        verifyNoInteractions(broadcastCallEndedUseCase)
    }

    @Test
    fun `test that no limit state is set when a non generic notification change reports CallUsersLimit`() =
        runTest {
            stubChatCallUpdate(
                status = ChatCallStatus.InProgress,
                changes = listOf(ChatCallChanges.CallLimitsUpdated),
                termCode = ChatCallTermCodeType.CallUsersLimit,
                notificationType = CallNotificationType.SFUError,
            )
            initUnderTest()

            underTest.state.map { it.callEndedDueToFreePlanLimits }.test {
                assertThat(awaitItem()).isFalse()
            }
        }

    @ParameterizedTest(name = " when the action is {0}")
    @ValueSource(
        strings = [
            MeetingActivity.MEETING_ACTION_CREATE,
            MeetingActivity.MEETING_ACTION_JOIN,
            MeetingActivity.MEETING_ACTION_REJOIN,
            MeetingActivity.MEETING_ACTION_GUEST,
            MeetingActivity.MEETING_ACTION_START,
            MeetingActivity.MEETING_ACTION_IN,
        ]
    )
    fun `test that setAction seeds the meeting name, link and guest names`(action: String) =
        runTest {
            initUnderTest()

            underTest.setAction(action, fullInCallInputs)

            val actual = underTest.state.value
            assertThat(actual.action).isEqualTo(action)
            assertThat(actual.meetingName).isEqualTo(MEETING_NAME)
            assertThat(actual.meetingLink).isEqualTo(MEETING_LINK)
            assertThat(actual.guestFirstName).isEqualTo(GUEST_FIRST_NAME)
            assertThat(actual.guestLastName).isEqualTo(GUEST_LAST_NAME)
        }

    @ParameterizedTest(name = " when the action is {0}")
    @ValueSource(
        strings = [
            MeetingActivity.MEETING_ACTION_CREATE,
            MeetingActivity.MEETING_ACTION_JOIN,
            MeetingActivity.MEETING_ACTION_REJOIN,
            MeetingActivity.MEETING_ACTION_GUEST,
            MeetingActivity.MEETING_ACTION_START,
        ]
    )
    fun `test that setAction seeds the microphone, camera and speaker`(action: String) =
        runTest {
            initUnderTest()

            underTest.setAction(action, fullInCallInputs)

            val actual = underTest.state.value
            assertThat(actual.micEnabled).isTrue()
            assertThat(actual.camEnabled).isTrue()
            assertThat(actual.speakerType).isEqualTo(AudioDevice.SpeakerPhone)
        }

    @Test
    fun `test that setAction seeds the earpiece when the speaker is disabled`() = runTest {
        initUnderTest()

        underTest.setAction(
            MeetingActivity.MEETING_ACTION_CREATE,
            fullInCallInputs.copy(isSpeakerEnabled = false),
        )

        assertThat(underTest.state.value.speakerType).isEqualTo(AudioDevice.Earpiece)
    }

    @Test
    fun `test that setAction does not seed the microphone, camera and speaker when the action is in meeting`() =
        runTest {
            initUnderTest()

            underTest.setAction(MeetingActivity.MEETING_ACTION_IN, fullInCallInputs)

            val actual = underTest.state.value
            assertThat(actual.micEnabled).isFalse()
            assertThat(actual.camEnabled).isFalse()
            assertThat(actual.speakerType).isEqualTo(AudioDevice.None)
        }

    @ParameterizedTest(name = " when the action is {0}")
    @ValueSource(
        strings = [
            MeetingActivity.MEETING_ACTION_RINGING,
            MeetingActivity.MEETING_ACTION_MAKE_MODERATOR,
        ]
    )
    fun `test that setAction does not seed the in-call inputs when the action does not open the call`(
        action: String,
    ) = runTest {
        initUnderTest()
        val initialState = underTest.state.value

        underTest.setAction(action, fullInCallInputs)

        assertThat(underTest.state.value).isEqualTo(initialState.copy(action = action))
    }

    @Test
    fun `test that setAction keeps the current state when no inputs are supplied`() = runTest {
        initUnderTest()
        underTest.setAction(MeetingActivity.MEETING_ACTION_CREATE, fullInCallInputs)

        underTest.setAction(MeetingActivity.MEETING_ACTION_JOIN, emptyInCallInputs)

        val actual = underTest.state.value
        assertThat(actual.action).isEqualTo(MeetingActivity.MEETING_ACTION_JOIN)
        assertThat(actual.meetingName).isEqualTo(MEETING_NAME)
        assertThat(actual.meetingLink).isEqualTo(MEETING_LINK)
        assertThat(actual.guestFirstName).isEqualTo(GUEST_FIRST_NAME)
        assertThat(actual.guestLastName).isEqualTo(GUEST_LAST_NAME)
        assertThat(actual.micEnabled).isTrue()
        assertThat(actual.camEnabled).isTrue()
        assertThat(actual.speakerType).isEqualTo(AudioDevice.SpeakerPhone)
    }

    @Test
    fun `test that setAction keeps the defaults when no inputs are supplied`() = runTest {
        initUnderTest()
        val initialState = underTest.state.value

        underTest.setAction(MeetingActivity.MEETING_ACTION_CREATE, emptyInCallInputs)

        assertThat(underTest.state.value).isEqualTo(
            initialState.copy(action = MeetingActivity.MEETING_ACTION_CREATE)
        )
    }

    @Test
    fun `test that initRTCAudioManager sets that the meeting onboarding needs audio`() = runTest {
        initUnderTest()

        underTest.initRTCAudioManager()

        verify(setMeetingOnboardingAudioUseCase).invoke(true)
    }

    @Test
    fun `test that onMeetingOnboardingClosed sets that the meeting onboarding does not need audio`() =
        runTest {
            initUnderTest()
            underTest.initRTCAudioManager()

            underTest.onMeetingOnboardingClosed()

            verify(setMeetingOnboardingAudioUseCase).invoke(false)
        }

    @Test
    fun `test that onCleared sets that the meeting onboarding does not need audio`() = runTest {
        initUnderTest()

        ViewModelStore().apply { put("meeting", underTest) }.clear()

        verify(setMeetingOnboardingAudioUseCase).invoke(false)
    }

    @Test
    fun `test that the meeting onboarding audio is cleared when the call reaches InProgress`() =
        runTest {
            stubChatCallUpdate(
                status = ChatCallStatus.InProgress,
                changes = listOf(ChatCallChanges.Status),
                termCode = ChatCallTermCodeType.Invalid,
            )

            initUnderTest()

            verify(setMeetingOnboardingAudioUseCase).invoke(false)
        }

    private fun stubChatCallUpdate(
        status: ChatCallStatus,
        changes: List<ChatCallChanges>,
        termCode: ChatCallTermCodeType,
        notificationType: CallNotificationType? = null,
    ) {
        wheneverBlocking { monitorChatCallUpdatesUseCase() } doReturn flowOf(
            ChatCall(
                chatId = chatId,
                callId = 1L,
                status = status,
                changes = changes,
                notificationType = notificationType,
                termCode = termCode,
            )
        )
    }

    companion object {
        private val testDispatcher = UnconfinedTestDispatcher()

        private const val MEETING_NAME = "Meeting name"
        private const val MEETING_LINK = "https://mega.nz/chat/link"
        private const val GUEST_FIRST_NAME = "First"
        private const val GUEST_LAST_NAME = "Last"

        private val fullInCallInputs = InCallInputs(
            isMicEnabled = true,
            isCameraEnabled = true,
            isSpeakerEnabled = true,
            meetingName = MEETING_NAME,
            meetingLink = MEETING_LINK,
            guestFirstName = GUEST_FIRST_NAME,
            guestLastName = GUEST_LAST_NAME,
        )

        private val emptyInCallInputs = InCallInputs(
            isMicEnabled = null,
            isCameraEnabled = null,
            isSpeakerEnabled = null,
            meetingName = null,
            meetingLink = null,
            guestFirstName = null,
            guestLastName = null,
        )

        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension(testDispatcher)
    }

    @Test
    fun `test that speakerType is the current device of the call audio route`() = runTest {
        whenever(monitorCallAudioRouteUseCase()).thenReturn(
            flowOf(
                AudioRoute(
                    current = AudioDevice.WiredHeadset,
                    available = setOf(AudioDevice.WiredHeadset, AudioDevice.SpeakerPhone),
                )
            )
        )

        initUnderTest()

        underTest.state.test {
            assertThat(awaitItem().speakerType).isEqualTo(AudioDevice.WiredHeadset)
        }
    }

    @Test
    fun `test that speakerType keeps the last device when the call audio route ends`() = runTest {
        whenever(monitorCallAudioRouteUseCase()).thenReturn(
            flowOf(
                AudioRoute(current = AudioDevice.SpeakerPhone, available = setOf(AudioDevice.SpeakerPhone)),
                AudioRoute(current = AudioDevice.None, available = emptySet()),
            )
        )

        initUnderTest()

        underTest.state.test {
            assertThat(awaitItem().speakerType).isEqualTo(AudioDevice.SpeakerPhone)
        }
    }

    @Test
    fun `test that clickSpeaker turns the speaker off when the call audio is on the speaker`() =
        runTest {
            whenever(monitorCallAudioRouteUseCase()).thenReturn(
                flowOf(
                    AudioRoute(
                        current = AudioDevice.SpeakerPhone,
                        available = setOf(AudioDevice.SpeakerPhone, AudioDevice.Earpiece),
                    )
                )
            )
            initUnderTest()

            underTest.clickSpeaker()

            verify(setCallSpeakerUseCase).invoke(false)
        }

    @Test
    fun `test that clickSpeaker turns the speaker on when the call audio is not on the speaker`() =
        runTest {
            initUnderTest()

            underTest.clickSpeaker()

            verify(setCallSpeakerUseCase).invoke(true)
        }

    @Test
    fun `test that setSpeaker turns the speaker on when enabled is true`() = runTest {
        initUnderTest()

        underTest.setSpeaker(true)

        verify(setCallSpeakerUseCase).invoke(true)
    }

    @Test
    fun `test that clickCamera triggers the camera permission request when the permission is not granted`() =
        runTest {
            initUnderTest()

            underTest.clickCamera(true)

            assertThat(underTest.state.value.cameraPermissionRequestEvent).isEqualTo(triggered)
        }

    @Test
    fun `test that onCameraPermissionRequestConsumed consumes the camera permission request`() =
        runTest {
            initUnderTest()
            underTest.clickCamera(true)

            underTest.onCameraPermissionRequestConsumed()

            assertThat(underTest.state.value.cameraPermissionRequestEvent).isEqualTo(consumed)
        }

    @Test
    fun `test that clickMic triggers the record audio permission request when the permission is not granted`() =
        runTest {
            initUnderTest()

            underTest.clickMic(true)

            assertThat(underTest.state.value.recordAudioPermissionRequestEvent)
                .isEqualTo(triggered)
            assertThat(underTest.state.value.micEnabled).isFalse()
        }

    @Test
    fun `test that onRecordAudioPermissionRequestConsumed consumes the record audio permission request`() =
        runTest {
            initUnderTest()
            underTest.clickMic(true)

            underTest.onRecordAudioPermissionRequestConsumed()

            assertThat(underTest.state.value.recordAudioPermissionRequestEvent)
                .isEqualTo(consumed)
        }

    @Test
    fun `test that clickMic triggers the tip message when the permission is granted and the call is not established`() =
        runTest {
            val message = "Microphone unmuted"
            whenever(context.getString(R.string.general_mic_unmute)).thenReturn(message)
            initUnderTest()
            underTest.setRecordAudioPermission(true)

            underTest.clickMic(true)

            assertThat(underTest.state.value.tipMessageEvent).isEqualTo(triggered(message))
            assertThat(underTest.state.value.recordAudioPermissionRequestEvent)
                .isEqualTo(consumed)
        }

    @Test
    fun `test that onTipMessageConsumed consumes the tip message`() = runTest {
        whenever(context.getString(R.string.general_mic_unmute)).thenReturn("Microphone unmuted")
        initUnderTest()
        underTest.setRecordAudioPermission(true)
        underTest.clickMic(true)

        underTest.onTipMessageConsumed()

        assertThat(underTest.state.value.tipMessageEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that showSnackBar triggers the in-meeting snack bar message`() = runTest {
        initUnderTest()

        underTest.showSnackBar("message")

        assertThat(underTest.state.value.inMeetingSnackbarMessageEvent)
            .isEqualTo(triggered("message"))
    }

    @Test
    fun `test that onInMeetingSnackbarMessageConsumed consumes the in-meeting snack bar message`() =
        runTest {
            initUnderTest()
            underTest.showSnackBar("message")

            underTest.onInMeetingSnackbarMessageConsumed()

            assertThat(underTest.state.value.inMeetingSnackbarMessageEvent).isEqualTo(consumed())
        }
}

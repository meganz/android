package mega.privacy.android.feature.chat.room.info

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.triggered
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.entity.call.CallCompositionChanges
import mega.privacy.android.domain.entity.call.CallNotificationType
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatCallTermCodeType
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.ChatScheduledMeeting
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.entity.meeting.UsersCallLimitReminders
import mega.privacy.android.domain.exception.chat.ResourceDoesNotExistChatException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.call.AnswerChatCallUseCase
import mega.privacy.android.domain.usecase.call.HangChatCallUseCase
import mega.privacy.android.domain.usecase.call.StartCallUseCase
import mega.privacy.android.domain.usecase.call.StartChatCallNoRingingUseCase
import mega.privacy.android.domain.usecase.chat.EndCallUseCase
import mega.privacy.android.domain.usecase.chat.HoldChatCallUseCase
import mega.privacy.android.domain.usecase.chat.IsEphemeralPlusPlusUseCase
import mega.privacy.android.domain.usecase.chat.MonitorCallInChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorParticipatingInACallInOtherChatsUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.meeting.GetScheduledMeetingByChatUseCase
import mega.privacy.android.domain.usecase.meeting.IsScheduledMeetingPendingUseCase
import mega.privacy.android.domain.usecase.meeting.SendStatisticsMeetingsUseCase
import mega.privacy.android.domain.usecase.meeting.SetUsersCallLimitRemindersUseCase
import mega.privacy.android.domain.usecase.meeting.StartMeetingInWaitingRoomChatUseCase
import mega.privacy.android.feature.chat.room.info.model.CallAfterPermission
import mega.privacy.android.feature.chat.room.info.model.CallToOpen
import mega.privacy.android.domain.usecase.chat.ArchiveChatUseCase
import mega.privacy.android.domain.usecase.chat.BroadcastChatArchivedUseCase
import mega.privacy.android.domain.usecase.chat.ClearChatHistoryUseCase
import mega.privacy.android.domain.usecase.chat.CloseChatPreviewUseCase
import mega.privacy.android.domain.usecase.chat.GetChatMuteOptionListUseCase
import mega.privacy.android.domain.usecase.chat.GetCustomSubtitleListUseCase
import mega.privacy.android.domain.usecase.chat.GetOpenChatIdUseCase
import mega.privacy.android.domain.usecase.chat.InviteToChatUseCase
import mega.privacy.android.domain.usecase.chat.IsAnonymousModeUseCase
import mega.privacy.android.domain.usecase.chat.IsChatNotificationMuteUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomConnectedUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.MonitorLeavingChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorUserChatStatusByHandleUseCase
import mega.privacy.android.domain.usecase.chat.MuteChatNotificationForChatRoomsUseCase
import mega.privacy.android.domain.usecase.chat.OpenChatLinkUseCase
import mega.privacy.android.domain.usecase.chat.SetOpenChatIdUseCase
import mega.privacy.android.domain.usecase.chat.UnmuteChatNotificationUseCase
import mega.privacy.android.domain.usecase.chat.link.JoinPublicChatUseCase
import mega.privacy.android.domain.usecase.chat.link.MonitorJoiningChatUseCase
import mega.privacy.android.domain.usecase.contact.GetUserOnlineStatusByHandleUseCase
import mega.privacy.android.domain.usecase.contact.MonitorAllContactParticipantsInChatUseCase
import mega.privacy.android.domain.usecase.contact.MonitorHasAnyContactUseCase
import mega.privacy.android.domain.usecase.contact.MonitorUserLastGreenUpdatesUseCase
import mega.privacy.android.domain.usecase.contact.RequestUserLastGreenUseCase
import mega.privacy.android.domain.usecase.setting.MonitorUpdatePushNotificationSettingsUseCase
import mega.privacy.android.feature.chat.room.info.mapper.InviteParticipantResultMapper
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoMessage
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.info.model.ChatRoomMenuOption
import mega.privacy.android.feature.chat.room.info.model.ChatRoomUnavailableReason
import mega.privacy.android.feature.chat.room.info.model.InviteContactToChatResult
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class ChatRoomInfoViewModelTest {

    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val monitorChatRoomUpdatesUseCase = mock<MonitorChatRoomUpdatesUseCase>()
    private val openChatLinkUseCase = mock<OpenChatLinkUseCase>()
    private val joinPublicChatUseCase = mock<JoinPublicChatUseCase>()
    private val closeChatPreviewUseCase = mock<CloseChatPreviewUseCase>()
    private val monitorJoiningChatUseCase = mock<MonitorJoiningChatUseCase>()
    private val monitorLeavingChatUseCase = mock<MonitorLeavingChatUseCase>()
    private val isAnonymousModeUseCase = mock<IsAnonymousModeUseCase>()
    private val monitorChatRoomConnectedUseCase = mock<MonitorChatRoomConnectedUseCase>()
    private val isChatNotificationMuteUseCase = mock<IsChatNotificationMuteUseCase>()
    private val monitorUpdatePushNotificationSettingsUseCase =
        mock<MonitorUpdatePushNotificationSettingsUseCase>()
    private val getCustomSubtitleListUseCase = mock<GetCustomSubtitleListUseCase>()
    private val getUserOnlineStatusByHandleUseCase = mock<GetUserOnlineStatusByHandleUseCase>()
    private val monitorUserChatStatusByHandleUseCase = mock<MonitorUserChatStatusByHandleUseCase>()
    private val requestUserLastGreenUseCase = mock<RequestUserLastGreenUseCase>()
    private val monitorUserLastGreenUpdatesUseCase = mock<MonitorUserLastGreenUpdatesUseCase>()
    private val monitorHasAnyContactUseCase = mock<MonitorHasAnyContactUseCase>()
    private val monitorAllContactParticipantsInChatUseCase =
        mock<MonitorAllContactParticipantsInChatUseCase>()
    private val muteChatNotificationForChatRoomsUseCase =
        mock<MuteChatNotificationForChatRoomsUseCase>()
    private val getChatMuteOptionListUseCase = mock<GetChatMuteOptionListUseCase>()
    private val unmuteChatNotificationUseCase = mock<UnmuteChatNotificationUseCase>()
    private val inviteToChatUseCase = mock<InviteToChatUseCase>()
    private val inviteParticipantResultMapper = mock<InviteParticipantResultMapper>()
    private val clearChatHistoryUseCase = mock<ClearChatHistoryUseCase>()
    private val archiveChatUseCase = mock<ArchiveChatUseCase>()
    private val broadcastChatArchivedUseCase = mock<BroadcastChatArchivedUseCase>()
    private val monitorCallInChatUseCase = mock<MonitorCallInChatUseCase>()
    private val monitorParticipatingInACallInOtherChatsUseCase =
        mock<MonitorParticipatingInACallInOtherChatsUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val getScheduledMeetingByChatUseCase = mock<GetScheduledMeetingByChatUseCase>()
    private val isScheduledMeetingPendingUseCase = mock<IsScheduledMeetingPendingUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val setUsersCallLimitRemindersUseCase = mock<SetUsersCallLimitRemindersUseCase>()
    private val isEphemeralPlusPlusUseCase = mock<IsEphemeralPlusPlusUseCase>()
    private val startCallUseCase = mock<StartCallUseCase>()
    private val startChatCallNoRingingUseCase = mock<StartChatCallNoRingingUseCase>()
    private val startMeetingInWaitingRoomChatUseCase = mock<StartMeetingInWaitingRoomChatUseCase>()
    private val answerChatCallUseCase = mock<AnswerChatCallUseCase>()
    private val holdChatCallUseCase = mock<HoldChatCallUseCase>()
    private val hangChatCallUseCase = mock<HangChatCallUseCase>()
    private val endCallUseCase = mock<EndCallUseCase>()
    private val sendStatisticsMeetingsUseCase = mock<SendStatisticsMeetingsUseCase>()
    private val setOpenChatIdUseCase = mock<SetOpenChatIdUseCase>()
    private val getOpenChatIdUseCase = mock<GetOpenChatIdUseCase>()
    private val monitorStorageStateEventUseCase = mock<MonitorStorageStateEventUseCase>()

    private val chatRoomUpdates = MutableSharedFlow<ChatRoom>()
    private val callUpdates = MutableSharedFlow<ChatCall?>()
    private val storageState = MutableStateFlow(StorageStateEvent(handle = 1L, StorageState.Green))

    @BeforeEach
    fun setUp() {
        monitorChatRoomUpdatesUseCase.stub { on { invoke(CHAT_ID) } doReturn chatRoomUpdates }
        monitorJoiningChatUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableSharedFlow() }
        monitorLeavingChatUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableSharedFlow() }
        monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(true) }
        monitorUpdatePushNotificationSettingsUseCase.stub { on { invoke() } doReturn neverEnding() }
        monitorUserChatStatusByHandleUseCase.stub { on { invoke(any()) } doReturn neverEnding() }
        monitorUserLastGreenUpdatesUseCase.stub { on { invoke(any()) } doReturn neverEnding() }
        monitorHasAnyContactUseCase.stub { on { invoke() } doReturn MutableStateFlow(true) }
        monitorAllContactParticipantsInChatUseCase.stub {
            on { invoke(any()) } doReturn MutableStateFlow(false)
        }
        whenever { isChatNotificationMuteUseCase(CHAT_ID) } doReturn false
        whenever { isAnonymousModeUseCase() } doReturn false
        monitorCallInChatUseCase.stub { on { invoke(CHAT_ID) } doReturn callUpdates }
        monitorParticipatingInACallInOtherChatsUseCase.stub {
            on { invoke(CHAT_ID) } doReturn MutableStateFlow(emptyList())
        }
        whenever { getMyUserHandleUseCase() } doReturn MY_HANDLE
        whenever { getScheduledMeetingByChatUseCase(CHAT_ID) } doReturn null
        whenever { getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1) } doReturn false
        whenever { isEphemeralPlusPlusUseCase() } doReturn false
        storageState.value = StorageStateEvent(handle = 1L, StorageState.Green)
        monitorStorageStateEventUseCase.stub { on { invoke() } doReturn storageState }
    }

    @AfterEach
    fun tearDown() {
        reset(
            getChatRoomUseCase,
            monitorChatRoomUpdatesUseCase,
            openChatLinkUseCase,
            joinPublicChatUseCase,
            closeChatPreviewUseCase,
            monitorJoiningChatUseCase,
            monitorLeavingChatUseCase,
            isAnonymousModeUseCase,
            monitorChatRoomConnectedUseCase,
            isChatNotificationMuteUseCase,
            monitorUpdatePushNotificationSettingsUseCase,
            getCustomSubtitleListUseCase,
            getUserOnlineStatusByHandleUseCase,
            monitorUserChatStatusByHandleUseCase,
            requestUserLastGreenUseCase,
            monitorUserLastGreenUpdatesUseCase,
            monitorHasAnyContactUseCase,
            monitorAllContactParticipantsInChatUseCase,
            getChatMuteOptionListUseCase,
            muteChatNotificationForChatRoomsUseCase,
            unmuteChatNotificationUseCase,
            inviteToChatUseCase,
            inviteParticipantResultMapper,
            clearChatHistoryUseCase,
            archiveChatUseCase,
            broadcastChatArchivedUseCase,
            monitorCallInChatUseCase,
            monitorParticipatingInACallInOtherChatsUseCase,
            getMyUserHandleUseCase,
            getScheduledMeetingByChatUseCase,
            isScheduledMeetingPendingUseCase,
            getFeatureFlagValueUseCase,
            setUsersCallLimitRemindersUseCase,
            isEphemeralPlusPlusUseCase,
            startCallUseCase,
            startChatCallNoRingingUseCase,
            startMeetingInWaitingRoomChatUseCase,
            answerChatCallUseCase,
            holdChatCallUseCase,
            hangChatCallUseCase,
            endCallUseCase,
            sendStatisticsMeetingsUseCase,
            setOpenChatIdUseCase,
            getOpenChatIdUseCase,
            monitorStorageStateEventUseCase,
        )
    }

    @Test
    fun `test that the initial state is Loading`() = runTest {
        val underTest = createViewModel()

        assertThat(underTest.uiState.value).isEqualTo(ChatRoomInfoUiState.Loading)
    }

    @Test
    fun `test that uiState emits the chat room when it is loaded`() = runTest {
        val chatRoom = chatRoom(title = "Title")
        stubChatRoom(chatRoom)

        createViewModel().uiState.test {
            val actual = awaitData()
            assertThat(actual.chatRoom).isEqualTo(chatRoom)
            assertThat(actual.isJoining).isFalse()
            assertThat(actual.isLeaving).isFalse()
            assertThat(actual.isAnonymousMode).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that uiState emits ChatRoomNotFound when the chat room does not exist`() = runTest {
        whenever { getChatRoomUseCase(CHAT_ID) } doReturn null

        createViewModel().uiState.test {
            assertThat(awaitUnavailable().reason)
                .isEqualTo(ChatRoomUnavailableReason.ChatRoomNotFound)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that uiState emits the update when the chat room changes`() = runTest {
        stubChatRoom(chatRoom(title = "Old"))

        createViewModel().uiState.test {
            awaitData()
            chatRoomUpdates.emit(chatRoom(title = "New"))
            assertThat(awaitData { it.chatRoom.title == "New" }.chatRoom.title).isEqualTo("New")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the chat link is opened before the chat room is loaded`() = runTest {
        stubChatRoom(chatRoom())
        whenever { openChatLinkUseCase(CHAT_LINK, CHAT_ID) } doReturn CHAT_ID

        createViewModel(chatLink = CHAT_LINK).uiState.test {
            awaitData()
            cancelAndIgnoreRemainingEvents()
        }
        verify(openChatLinkUseCase).invoke(CHAT_LINK, CHAT_ID)
    }

    @Test
    fun `test that the chat link is not opened when there is no chat link`() = runTest {
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            awaitData()
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(openChatLinkUseCase)
    }

    @Test
    fun `test that uiState emits InvalidChatLink when the chat link does not exist`() = runTest {
        whenever { openChatLinkUseCase(any(), anyOrNull()) } doThrow
                ResourceDoesNotExistChatException()

        createViewModel(chatLink = CHAT_LINK).uiState.test {
            assertThat(awaitUnavailable().reason)
                .isEqualTo(ChatRoomUnavailableReason.InvalidChatLink)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(getChatRoomUseCase)
    }

    @ParameterizedTest(name = "when the chat room is {0}")
    @EnumSource(ChatRoomType::class)
    fun `test that uiState emits the chat room when the joining and leaving states do not emit`(
        type: ChatRoomType,
    ) = runTest {
        val chatRoom = when (type) {
            ChatRoomType.NoteToSelf -> chatRoom(
                isGroup = false,
                isNoteToSelf = true,
                peerCount = 0,
                peerHandles = emptyList(),
            )

            ChatRoomType.OneToOne -> chatRoom(isGroup = false)
            ChatRoomType.Group -> chatRoom(isGroup = true)
        }
        monitorJoiningChatUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableSharedFlow() }
        monitorLeavingChatUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableSharedFlow() }
        stubChatRoom(chatRoom)

        createViewModel().uiState.test {
            val actual = awaitData()
            assertThat(actual.chatRoom).isEqualTo(chatRoom)
            assertThat(actual.isJoining).isFalse()
            assertThat(actual.isLeaving).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that uiState emits ChatLinkError when the chat link fails to open`() = runTest {
        whenever { openChatLinkUseCase(any(), anyOrNull()) } doThrow
                RuntimeException()

        createViewModel(chatLink = CHAT_LINK).uiState.test {
            assertThat(awaitUnavailable().reason).isEqualTo(ChatRoomUnavailableReason.ChatLinkError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isJoining is true while the user joins the chat room`() = runTest {
        val joining = MutableStateFlow(false)
        monitorJoiningChatUseCase.stub { on { invoke(CHAT_ID) } doReturn joining }
        stubChatRoom(chatRoom(isPreview = true))

        createViewModel().uiState.test {
            assertThat(awaitData().isJoining).isFalse()
            joining.value = true
            assertThat(awaitData { it.isJoining }.isJoining).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the chat room is loaded again when the join completes`() = runTest {
        val joining = MutableStateFlow(true)
        monitorJoiningChatUseCase.stub { on { invoke(CHAT_ID) } doReturn joining }
        whenever { getChatRoomUseCase(CHAT_ID) }.doReturn(
            chatRoom(isPreview = true),
            chatRoom(isPreview = false),
        )

        createViewModel().uiState.test {
            assertThat(awaitData().isJoining).isTrue()
            joining.value = false
            val actual = awaitData { !it.chatRoom.isPreview }
            assertThat(actual.isJoining).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
        verify(getChatRoomUseCase, times(2)).invoke(CHAT_ID)
    }

    @Test
    fun `test that isJoining stays true while the chat room is a preview after the join completes`() =
        runTest {
            val joining = MutableStateFlow(true)
            monitorJoiningChatUseCase.stub { on { invoke(CHAT_ID) } doReturn joining }
            stubChatRoom(chatRoom(isPreview = true))

            createViewModel().uiState.test {
                awaitData { it.isJoining }
                joining.value = false
                chatRoomUpdates.emit(chatRoom(isPreview = true, title = "Updated"))
                assertThat(awaitData { it.chatRoom.title == "Updated" }.isJoining).isTrue()
                chatRoomUpdates.emit(chatRoom(isPreview = false))
                assertThat(awaitData { !it.chatRoom.isPreview }.isJoining).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isLeaving is true while the user leaves the chat room`() = runTest {
        monitorLeavingChatUseCase.stub { on { invoke(CHAT_ID) } doReturn flowOf(true) }
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            assertThat(awaitData().isLeaving).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isAnonymousMode is true when the user has no session`() = runTest {
        whenever { isAnonymousModeUseCase() } doReturn true
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            assertThat(awaitData { it.isAnonymousMode }.isAnonymousMode).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isConnected is true when the chat room is connected`() = runTest {
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            assertThat(awaitData { it.isConnected }.isConnected).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isConnected is false when the chat room loses the connection`() = runTest {
        val isConnected = MutableStateFlow(true)
        monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn isConnected }
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            awaitData { it.isConnected }
            isConnected.value = false
            assertThat(awaitData { !it.isConnected }.isConnected).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isNotificationMuted is true when the notifications are muted`() = runTest {
        whenever { isChatNotificationMuteUseCase(CHAT_ID) } doReturn true
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            assertThat(awaitData().isNotificationMuted).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isNotificationMuted updates when the push notification settings change`() =
        runTest {
            val settingsChanges = MutableSharedFlow<Boolean>()
            monitorUpdatePushNotificationSettingsUseCase.stub {
                on { invoke() } doReturn settingsChanges
            }
            whenever { isChatNotificationMuteUseCase(CHAT_ID) }.doReturn(false, true)
            stubChatRoom(chatRoom())

            createViewModel().uiState.test {
                assertThat(awaitData().isNotificationMuted).isFalse()
                settingsChanges.emit(true)
                assertThat(awaitData { it.isNotificationMuted }.isNotificationMuted).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isNotificationMuted is false when the mute state cannot be read`() = runTest {
        whenever { isChatNotificationMuteUseCase(CHAT_ID) } doThrow RuntimeException()
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            assertThat(awaitData().isNotificationMuted).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that participantsCount includes the user when the user can read the group`() =
        runTest {
            stubChatRoom(
                chatRoom(isGroup = true, peerCount = 3, ownPrivilege = ChatRoomPermission.Standard)
            )

            createViewModel().uiState.test {
                assertThat(awaitData().participantsCount).isEqualTo(4)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that participantsCount does not include the user when the user was removed`() =
        runTest {
            stubChatRoom(
                chatRoom(isGroup = true, peerCount = 3, ownPrivilege = ChatRoomPermission.Removed)
            )

            createViewModel().uiState.test {
                assertThat(awaitData().participantsCount).isEqualTo(3)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that participantsCount is null when the chat room is not a group`() = runTest {
        stubChatRoom(chatRoom(isGroup = false))

        createViewModel().uiState.test {
            assertThat(awaitData().participantsCount).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that customSubtitleList is set when the group has a custom title`() = runTest {
        val peers = listOf(1L, 2L)
        stubChatRoom(chatRoom(isGroup = true, hasCustomTitle = true, peerHandles = peers))
        whenever { getCustomSubtitleListUseCase(CHAT_ID, peers) } doReturn listOf("A", "B")

        createViewModel().uiState.test {
            assertThat(awaitData { it.customSubtitleList != null }.customSubtitleList)
                .containsExactly("A", "B")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that customSubtitleList is fetched again when the participants change`() = runTest {
        stubChatRoom(chatRoom(isGroup = true, hasCustomTitle = true, peerHandles = listOf(1L)))
        whenever { getCustomSubtitleListUseCase(CHAT_ID, listOf(1L)) } doReturn listOf("A")
        whenever { getCustomSubtitleListUseCase(CHAT_ID, listOf(1L, 2L)) } doReturn
                listOf("A", "B")

        createViewModel().uiState.test {
            awaitData { it.customSubtitleList != null }
            chatRoomUpdates.emit(
                chatRoom(isGroup = true, hasCustomTitle = true, peerHandles = listOf(1L, 2L))
            )
            assertThat(awaitData { it.customSubtitleList?.size == 2 }.customSubtitleList)
                .containsExactly("A", "B")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that customSubtitleList is not fetched when the chat room is not a group`() =
        runTest {
            stubChatRoom(chatRoom(isGroup = false, hasCustomTitle = true))

            createViewModel().uiState.test {
                assertThat(awaitData().customSubtitleList).isNull()
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoInteractions(getCustomSubtitleListUseCase)
        }

    @Test
    fun `test that userChatStatus is the status of the contact when the chat room is 1to1`() =
        runTest {
            stubChatRoom(chatRoom(isGroup = false, peerHandles = listOf(PEER_HANDLE)))
            whenever { getUserOnlineStatusByHandleUseCase(PEER_HANDLE) } doReturn
                    UserChatStatus.Online

            createViewModel().uiState.test {
                val actual = awaitData { it.userChatStatus != null }
                assertThat(actual.userChatStatus).isEqualTo(UserChatStatus.Online)
                assertThat(actual.userLastGreen).isNull()
                cancelAndIgnoreRemainingEvents()
            }
            verify(requestUserLastGreenUseCase, never()).invoke(any())
        }

    @Test
    fun `test that the last green time is requested when the contact is not online`() = runTest {
        stubChatRoom(chatRoom(isGroup = false, peerHandles = listOf(PEER_HANDLE)))
        whenever { getUserOnlineStatusByHandleUseCase(PEER_HANDLE) } doReturn
                UserChatStatus.Away
        monitorUserLastGreenUpdatesUseCase.stub {
            on { invoke(PEER_HANDLE) } doReturn flowOf(LAST_GREEN)
        }

        createViewModel().uiState.test {
            val actual = awaitData { it.userLastGreen != null }
            assertThat(actual.userChatStatus).isEqualTo(UserChatStatus.Away)
            assertThat(actual.userLastGreen).isEqualTo(LAST_GREEN)
            cancelAndIgnoreRemainingEvents()
        }
        verify(requestUserLastGreenUseCase).invoke(PEER_HANDLE)
    }

    @Test
    fun `test that userLastGreen is null when the contact becomes online`() = runTest {
        val statusUpdates = MutableSharedFlow<UserChatStatus>()
        stubChatRoom(chatRoom(isGroup = false, peerHandles = listOf(PEER_HANDLE)))
        whenever { getUserOnlineStatusByHandleUseCase(PEER_HANDLE) } doReturn
                UserChatStatus.Away
        monitorUserChatStatusByHandleUseCase.stub {
            on { invoke(PEER_HANDLE) } doReturn statusUpdates
        }
        monitorUserLastGreenUpdatesUseCase.stub {
            on { invoke(PEER_HANDLE) } doReturn flowOf(LAST_GREEN)
        }

        createViewModel().uiState.test {
            awaitData { it.userLastGreen != null }
            statusUpdates.emit(UserChatStatus.Online)
            val actual = awaitData { it.userChatStatus == UserChatStatus.Online }
            assertThat(actual.userLastGreen).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the presence is not monitored when the chat room is a group`() = runTest {
        stubChatRoom(chatRoom(isGroup = true, peerHandles = listOf(PEER_HANDLE)))

        createViewModel().uiState.test {
            assertThat(awaitData().userChatStatus).isNull()
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(getUserOnlineStatusByHandleUseCase)
    }

    @Test
    fun `test that hasAnyContact is false when the user has no contacts`() = runTest {
        monitorHasAnyContactUseCase.stub { on { invoke() } doReturn flowOf(false) }
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            assertThat(awaitData().hasAnyContact).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that allContactsParticipateInChat is true when all the contacts are in the group`() =
        runTest {
            val peers = listOf(PEER_HANDLE)
            stubChatRoom(chatRoom(isGroup = true, peerHandles = peers))
            monitorAllContactParticipantsInChatUseCase.stub {
                on { invoke(peers) } doReturn flowOf(true)
            }

            createViewModel().uiState.test {
                assertThat(awaitData { it.allContactsParticipateInChat }.allContactsParticipateInChat)
                    .isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions has the moderator options when the user moderates an active group`() =
        runTest {
            stubChatRoom(
                chatRoom(
                    isGroup = true,
                    isActive = true,
                    ownPrivilege = ChatRoomPermission.Moderator,
                )
            )

            createViewModel().uiState.test {
                assertThat(awaitData { it.menuOptions.isNotEmpty() }.menuOptions).containsExactly(
                    ChatRoomMenuOption.AudioCall(enabled = true),
                    ChatRoomMenuOption.AddParticipants,
                    ChatRoomMenuOption.Info,
                    ChatRoomMenuOption.ClearHistory,
                    ChatRoomMenuOption.Archive,
                    ChatRoomMenuOption.Mute,
                ).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions has Unarchive and Unmute when the group is archived and muted`() =
        runTest {
            whenever { isChatNotificationMuteUseCase(CHAT_ID) } doReturn true
            stubChatRoom(
                chatRoom(
                    isGroup = true,
                    isActive = true,
                    isArchived = true,
                    ownPrivilege = ChatRoomPermission.Standard,
                )
            )

            createViewModel().uiState.test {
                assertThat(awaitData { it.menuOptions.isNotEmpty() }.menuOptions).containsExactly(
                    ChatRoomMenuOption.AudioCall(enabled = true),
                    ChatRoomMenuOption.Info,
                    ChatRoomMenuOption.Unarchive,
                    ChatRoomMenuOption.Unmute,
                ).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions has the note to self options when the chat room is the note to self`() =
        runTest {
            stubChatRoom(
                chatRoom(
                    isGroup = false,
                    isNoteToSelf = true,
                    ownPrivilege = ChatRoomPermission.Moderator,
                )
            )

            createViewModel().uiState.test {
                assertThat(awaitData { it.menuOptions.isNotEmpty() }.menuOptions).containsExactly(
                    ChatRoomMenuOption.Info,
                    ChatRoomMenuOption.ClearHistory,
                    ChatRoomMenuOption.Archive,
                ).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions is empty when the chat room is a preview`() = runTest {
        stubChatRoom(chatRoom(isGroup = true, isPreview = true))

        createViewModel().uiState.test {
            assertThat(awaitData { it.isConnected }.menuOptions).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that menuOptions is empty when the chat room is not connected`() = runTest {
        monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(false) }
        stubChatRoom(chatRoom(isGroup = true))

        createViewModel().uiState.test {
            assertThat(awaitData().menuOptions).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isOfflineMode is false when the chat room is not connected and the offline mode flag is off`() =
        runTest {
            monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(false) }
            stubChatRoom(chatRoom(isGroup = true))

            createViewModel().uiState.test {
                val actual = awaitData()
                assertThat(actual.isOfflineMode).isFalse()
                assertThat(actual.menuOptions).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isOfflineMode is false when the chat room is connected and the offline mode flag is off`() =
        runTest {
            stubChatRoom(chatRoom(isGroup = true))

            createViewModel().uiState.test {
                val actual = awaitData { it.isConnected }
                assertThat(actual.isOfflineMode).isFalse()
                assertThat(actual.menuOptions).isNotEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isOfflineMode is false when the chat room is connected and the offline mode flag is on`() =
        runTest {
            whenever { getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1) } doReturn true
            stubChatRoom(chatRoom(isGroup = true))

            createViewModel().uiState.test {
                val actual = awaitData { it.isConnected }
                assertThat(actual.isOfflineMode).isFalse()
                assertThat(actual.menuOptions).isNotEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions keeps the options listed when the chat room is not connected and the offline mode flag is on`() =
        runTest {
            whenever { getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1) } doReturn true
            monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(false) }
            stubChatRoom(
                chatRoom(
                    isGroup = true,
                    isActive = true,
                    ownPrivilege = ChatRoomPermission.Moderator,
                )
            )

            createViewModel().uiState.test {
                val actual = awaitData { it.isOfflineMode }
                assertThat(actual.menuOptions).containsExactly(
                    ChatRoomMenuOption.AudioCall(enabled = true),
                    ChatRoomMenuOption.AddParticipants,
                    ChatRoomMenuOption.Info,
                    ChatRoomMenuOption.ClearHistory,
                    ChatRoomMenuOption.Archive,
                    ChatRoomMenuOption.Mute,
                ).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions is empty when the chat room is a preview and the app is in offline mode`() =
        runTest {
            whenever { getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1) } doReturn true
            monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(false) }
            stubChatRoom(chatRoom(isGroup = true, isPreview = true))

            createViewModel().uiState.test {
                assertThat(awaitData { it.isOfflineMode }.menuOptions).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions is empty when the user leaves the chat room and the app is in offline mode`() =
        runTest {
            whenever { getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1) } doReturn true
            monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(false) }
            monitorLeavingChatUseCase.stub { on { invoke(CHAT_ID) } doReturn flowOf(true) }
            stubChatRoom(chatRoom(isGroup = true))

            createViewModel().uiState.test {
                assertThat(awaitData { it.isOfflineMode }.menuOptions).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions is empty when the user joins the chat room and the app is in offline mode`() =
        runTest {
            whenever { getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1) } doReturn true
            monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(false) }
            monitorJoiningChatUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(true) }
            stubChatRoom(chatRoom(isGroup = true))

            createViewModel().uiState.test {
                assertThat(awaitData { it.isOfflineMode && it.isJoining }.menuOptions).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onChatShown sets the chat room as the open chat`() = runTest {
        createViewModel().onChatShown()

        verify(setOpenChatIdUseCase).invoke(CHAT_ID)
    }

    @Test
    fun `test that onChatHidden clears the open chat when the open chat is this chat room`() =
        runTest {
            whenever { getOpenChatIdUseCase() } doReturn CHAT_ID

            createViewModel().onChatHidden()

            verify(setOpenChatIdUseCase).invoke(null)
        }

    @Test
    fun `test that onChatHidden does not clear the open chat when another chat room is open`() =
        runTest {
            whenever { getOpenChatIdUseCase() } doReturn OTHER_CHAT_ID

            createViewModel().onChatHidden()

            verify(setOpenChatIdUseCase, never()).invoke(anyOrNull())
        }

    @Test
    fun `test that onJoinChat joins the chat room`() = runTest {
        createViewModel().onJoinChat()

        verify(joinPublicChatUseCase).invoke(CHAT_ID)
    }

    @Test
    fun `test that muteOptions returns the mute options of a single chat room`() = runTest {
        val options = listOf(
            ChatPushNotificationMuteOption.Mute30Minutes,
            ChatPushNotificationMuteOption.MuteUntilTurnBackOn,
        )
        whenever(getChatMuteOptionListUseCase(emptyChatList = false)).thenReturn(options)

        assertThat(createViewModel().muteOptions()).isEqualTo(options)
    }

    @Test
    fun `test that muteOptions returns no options when the options cannot be loaded`() = runTest {
        whenever(getChatMuteOptionListUseCase(emptyChatList = false))
            .thenThrow(RuntimeException())

        assertThat(createViewModel().muteOptions()).isEmpty()
    }

    @Test
    fun `test that onJoinChat does not join the chat room when the user has no session`() =
        runTest {
            whenever { isAnonymousModeUseCase() } doReturn true

            createViewModel().onJoinChat()

            verifyNoInteractions(joinPublicChatUseCase)
        }

    @Test
    fun `test that onJoinChat joins the chat room when the anonymous mode check fails`() =
        runTest {
            whenever { isAnonymousModeUseCase() } doThrow RuntimeException()

            createViewModel().onJoinChat()

            verify(joinPublicChatUseCase).invoke(CHAT_ID)
        }

    @Test
    fun `test that onMute emits the mute result when the chat room is muted`() = runTest {
        stubChatRoom(chatRoom())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onMute(ChatPushNotificationMuteOption.Mute1Hour)
            assertThat(awaitMessage())
                .isEqualTo(ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Mute1Hour))
            cancelAndIgnoreRemainingEvents()
        }
        verify(muteChatNotificationForChatRoomsUseCase)
            .invoke(listOf(CHAT_ID), ChatPushNotificationMuteOption.Mute1Hour)
    }

    @Test
    fun `test that onUnmute emits the unmute result when the chat room is unmuted`() = runTest {
        stubChatRoom(chatRoom())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onUnmute()
            assertThat(awaitMessage())
                .isEqualTo(ChatRoomInfoMessage.MuteResult(ChatPushNotificationMuteOption.Unmute))
            cancelAndIgnoreRemainingEvents()
        }
        verify(unmuteChatNotificationUseCase).invoke(CHAT_ID)
    }

    @Test
    fun `test that onUnmute does not emit a message when the unmute fails`() = runTest {
        stubChatRoom(chatRoom())
        whenever { unmuteChatNotificationUseCase(CHAT_ID) } doThrow RuntimeException()
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onUnmute()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onInviteContacts emits the mapped invite result`() = runTest {
        val emails = listOf("a@mega.co.nz", "b@mega.co.nz")
        val results = listOf(Result.success(mock<ChatRequest>()))
        stubChatRoom(chatRoom())
        whenever { inviteToChatUseCase(CHAT_ID, emails) } doReturn results
        inviteParticipantResultMapper.stub {
            on { invoke(results) } doReturn InviteContactToChatResult.OnlyOneContactAdded
        }
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onInviteContacts(emails)
            assertThat(awaitMessage()).isEqualTo(
                ChatRoomInfoMessage.InviteResult(InviteContactToChatResult.OnlyOneContactAdded)
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onClearHistory emits HistoryCleared when the history is deleted`() = runTest {
        stubChatRoom(chatRoom())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onClearHistory()
            assertThat(awaitMessage()).isEqualTo(ChatRoomInfoMessage.HistoryCleared)
            cancelAndIgnoreRemainingEvents()
        }
        verify(clearChatHistoryUseCase).invoke(CHAT_ID)
    }

    @Test
    fun `test that onClearHistory emits ClearHistoryFailed when the history is not deleted`() =
        runTest {
            stubChatRoom(chatRoom())
            whenever { clearChatHistoryUseCase(CHAT_ID) } doThrow RuntimeException()
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.onClearHistory()
                assertThat(awaitMessage()).isEqualTo(ChatRoomInfoMessage.ClearHistoryFailed)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onArchive broadcasts the title and closes the chat room when it is archived`() =
        runTest {
            stubChatRoom(chatRoom())
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.onArchive("Title")
                assertThat(awaitData { it.closeEvent == triggered }.closeEvent).isEqualTo(triggered)
                cancelAndIgnoreRemainingEvents()
            }
            verify(archiveChatUseCase).invoke(CHAT_ID, true)
            verify(broadcastChatArchivedUseCase).invoke("Title")
        }

    @Test
    fun `test that onArchive emits ArchiveFailed when the chat room is not archived`() = runTest {
        stubChatRoom(chatRoom())
        whenever { archiveChatUseCase(CHAT_ID, true) } doThrow RuntimeException()
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onArchive("Title")
            assertThat(awaitMessage()).isEqualTo(ChatRoomInfoMessage.ArchiveFailed)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(broadcastChatArchivedUseCase)
    }

    @Test
    fun `test that onUnarchive emits Unarchived when the chat room is unarchived`() = runTest {
        stubChatRoom(chatRoom())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onUnarchive()
            assertThat(awaitMessage()).isEqualTo(ChatRoomInfoMessage.Unarchived)
            cancelAndIgnoreRemainingEvents()
        }
        verify(archiveChatUseCase).invoke(CHAT_ID, false)
    }

    @Test
    fun `test that onUnarchive emits UnarchiveFailed when the chat room is not unarchived`() =
        runTest {
            stubChatRoom(chatRoom())
            whenever { archiveChatUseCase(CHAT_ID, false) } doThrow RuntimeException()
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.onUnarchive()
                assertThat(awaitMessage()).isEqualTo(ChatRoomInfoMessage.UnarchiveFailed)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onMessageEventConsumed clears the message event`() = runTest {
        stubChatRoom(chatRoom())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onClearHistory()
            awaitMessage()
            underTest.onMessageEventConsumed()
            assertThat(awaitData { it.messageEvent !is StateEventWithContentTriggered }.messageEvent)
                .isNotInstanceOf(StateEventWithContentTriggered::class.java)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that callInThisChat is the call of the chat room`() = runTest {
        stubChatRoom(chatRoom())
        val call = ChatCall(chatId = CHAT_ID, callId = CALL_ID, status = ChatCallStatus.InProgress)

        createViewModel().uiState.test {
            awaitData()
            callUpdates.emit(call)
            assertThat(awaitData { it.callInThisChat != null }.callInThisChat).isEqualTo(call)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that callsInOtherChats are the calls of the other chat rooms`() = runTest {
        val otherCall = ChatCall(chatId = OTHER_CHAT_ID, callId = OTHER_CALL_ID)
        monitorParticipatingInACallInOtherChatsUseCase.stub {
            on { invoke(CHAT_ID) } doReturn flowOf(listOf(otherCall))
        }
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            assertThat(awaitData { it.callsInOtherChats.isNotEmpty() }.callsInOtherChats)
                .containsExactly(otherCall)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isScheduledMeetingPending is true when the scheduled meeting has not ended`() =
        runTest {
            val meeting = ChatScheduledMeeting(chatId = CHAT_ID, schedId = SCHED_ID, parentSchedId = -1L)
            whenever { getScheduledMeetingByChatUseCase(CHAT_ID) } doReturn listOf(meeting)
            isScheduledMeetingPendingUseCase.stub { on { invoke(meeting) } doReturn true }
            stubChatRoom(chatRoom(isMeeting = true))

            createViewModel().uiState.test {
                assertThat(awaitData { it.isScheduledMeetingPending }.isScheduledMeetingPending)
                    .isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isScheduledMeetingPending is false when the chat room has no scheduled meeting`() =
        runTest {
            stubChatRoom(chatRoom())

            createViewModel().uiState.test {
                assertThat(awaitData().isScheduledMeetingPending).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoInteractions(isScheduledMeetingPendingUseCase)
        }

    @Test
    fun `test that scheduledMeetingId is the id of the scheduled meeting of the chat room`() =
        runTest {
            val meeting = ChatScheduledMeeting(chatId = CHAT_ID, schedId = SCHED_ID, parentSchedId = -1L)
            whenever { getScheduledMeetingByChatUseCase(CHAT_ID) } doReturn listOf(meeting)
            stubChatRoom(chatRoom(isMeeting = true))

            createViewModel().uiState.test {
                assertThat(awaitData { it.scheduledMeetingId != null }.scheduledMeetingId)
                    .isEqualTo(SCHED_ID)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that scheduledMeetingId is null when the chat room has no scheduled meeting`() =
        runTest {
            stubChatRoom(chatRoom())

            createViewModel().uiState.test {
                assertThat(awaitData().scheduledMeetingId).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isParticipatingWithAnotherClient is true when the user is in the call from another device`() =
        runTest {
            stubChatRoom(chatRoom(isGroup = false))

            createViewModel().uiState.test {
                awaitData()
                callUpdates.emit(
                    ChatCall(
                        chatId = CHAT_ID,
                        callId = CALL_ID,
                        status = ChatCallStatus.UserNoPresent,
                        peerIdParticipants = listOf(MY_HANDLE),
                    )
                )
                assertThat(awaitData { it.callInThisChat != null }.isParticipatingWithAnotherClient)
                    .isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that isOneToOneCallBeingEnded is true when the user is removed from the 1to1 call`() =
        runTest {
            stubChatRoom(chatRoom(isGroup = false))

            createViewModel().uiState.test {
                awaitData()
                callUpdates.emit(
                    ChatCall(
                        chatId = CHAT_ID,
                        callId = CALL_ID,
                        status = ChatCallStatus.InProgress,
                        changes = listOf(ChatCallChanges.CallComposition),
                        callCompositionChange = CallCompositionChanges.Removed,
                        peerIdCallCompositionChange = MY_HANDLE,
                    )
                )
                assertThat(awaitData { it.callInThisChat != null }.isOneToOneCallBeingEnded).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions has a disabled audio call and EndCallForAll when the group has a call`() =
        runTest {
            stubChatRoom(chatRoom(isGroup = true, ownPrivilege = ChatRoomPermission.Moderator))

            createViewModel().uiState.test {
                awaitData()
                callUpdates.emit(ChatCall(chatId = CHAT_ID, callId = CALL_ID))
                val actual = awaitData { it.callInThisChat != null && it.menuOptions.isNotEmpty() }
                assertThat(actual.menuOptions).contains(ChatRoomMenuOption.AudioCall(enabled = false))
                assertThat(actual.menuOptions).contains(ChatRoomMenuOption.EndCallForAll)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that menuOptions has a video call when the chat room is 1to1`() = runTest {
        stubChatRoom(chatRoom(isGroup = false, ownPrivilege = ChatRoomPermission.Standard))

        createViewModel().uiState.test {
            val actual = awaitData { it.menuOptions.isNotEmpty() }
            assertThat(actual.menuOptions).containsAtLeast(
                ChatRoomMenuOption.AudioCall(enabled = true),
                ChatRoomMenuOption.VideoCall(enabled = true),
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that menuOptions has a disabled audio call when a participant is in a waiting room`() =
        runTest {
            stubChatRoom(
                chatRoom(isWaitingRoom = true, ownPrivilege = ChatRoomPermission.Standard)
            )

            createViewModel().uiState.test {
                assertThat(awaitData { it.menuOptions.isNotEmpty() }.menuOptions)
                    .contains(ChatRoomMenuOption.AudioCall(enabled = false))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onCallPermissionsResult opens the started call for VideoCall`() = runTest {
        stubChatRoom(chatRoom())
        whenever { startCallUseCase(chatId = CHAT_ID, audio = true, video = true) } doReturn
                ChatCall(chatId = CHAT_ID, callId = CALL_ID, hasLocalVideo = true, isOutgoing = true)
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.runCall(CallAfterPermission.VideoCall)
            assertThat(awaitOpenCall()).isEqualTo(
                CallToOpen(
                    chatId = CHAT_ID,
                    callId = CALL_ID,
                    hasLocalVideo = true,
                    isOutgoing = true,
                    isAnswer = false,
                    isGuest = false,
                )
            )
            cancelAndIgnoreRemainingEvents()
        }
        verify(setUsersCallLimitRemindersUseCase).invoke(UsersCallLimitReminders.Enabled)
    }

    @Test
    fun `test that onCallPermissionsResult does not open a call when the call does not start for AudioCall`() = runTest {
        stubChatRoom(chatRoom())
        whenever { startCallUseCase(any(), any(), any()) } doReturn null
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.runCall(CallAfterPermission.AudioCall)
            awaitData { it.requestCallPermissionsEvent == triggered }
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onCallPermissionsResult opens the answered call for AnswerCall`() = runTest {
        stubChatRoom(chatRoom())
        whenever { isEphemeralPlusPlusUseCase() } doReturn true
        stubAnswer()
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.runCall(CallAfterPermission.AnswerCall)
            val actual = awaitOpenCall()
            assertThat(actual.isAnswer).isTrue()
            assertThat(actual.isGuest).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        verify(answerChatCallUseCase).invoke(chatId = CHAT_ID, video = false, audio = true)
    }

    @Test
    fun `test that onCallPermissionsResult opens the waiting room when a participant starts a waiting room meeting for StartOrJoinMeeting`() =
        runTest {
            stubChatRoom(chatRoom(isWaitingRoom = true, ownPrivilege = ChatRoomPermission.Standard))
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.runCall(CallAfterPermission.StartOrJoinMeeting)
                assertThat(awaitData { it.openWaitingRoomEvent == triggered }.openWaitingRoomEvent)
                    .isEqualTo(triggered)
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoInteractions(startMeetingInWaitingRoomChatUseCase, answerChatCallUseCase)
        }

    @Test
    fun `test that onCallPermissionsResult opens the waiting room when a participant joins a started waiting room meeting for StartOrJoinMeeting`() =
        runTest {
            stubChatRoom(chatRoom(isWaitingRoom = true, ownPrivilege = ChatRoomPermission.Standard))
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                callUpdates.emit(startedCall())
                awaitData { it.callInThisChat != null }
                underTest.runCall(CallAfterPermission.StartOrJoinMeeting)
                assertThat(awaitData { it.openWaitingRoomEvent == triggered }.openWaitingRoomEvent)
                    .isEqualTo(triggered)
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoInteractions(answerChatCallUseCase)
        }

    @Test
    fun `test that onCallPermissionsResult starts the waiting room meeting when the host starts it for StartOrJoinMeeting`() =
        runTest {
            val meeting = ChatScheduledMeeting(chatId = CHAT_ID, schedId = SCHED_ID, parentSchedId = -1L)
            whenever { getScheduledMeetingByChatUseCase(CHAT_ID) } doReturn listOf(meeting)
            stubChatRoom(chatRoom(isWaitingRoom = true, ownPrivilege = ChatRoomPermission.Moderator))
            whenever {
                startMeetingInWaitingRoomChatUseCase(CHAT_ID, SCHED_ID, false, true)
            } doReturn ChatCall(chatId = CHAT_ID, callId = CALL_ID)
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.runCall(CallAfterPermission.StartOrJoinMeeting)
                assertThat(awaitOpenCall().isAnswer).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onCallPermissionsResult starts the meeting without ringing when the meeting has not started for StartOrJoinMeeting`() =
        runTest {
            val meeting = ChatScheduledMeeting(chatId = CHAT_ID, schedId = SCHED_ID, parentSchedId = -1L)
            whenever { getScheduledMeetingByChatUseCase(CHAT_ID) } doReturn listOf(meeting)
            stubChatRoom(chatRoom(isMeeting = true))
            whenever { startChatCallNoRingingUseCase(CHAT_ID, SCHED_ID, false, true) } doReturn
                    ChatCall(chatId = CHAT_ID, callId = CALL_ID)
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.runCall(CallAfterPermission.StartOrJoinMeeting)
                assertThat(awaitOpenCall().callId).isEqualTo(CALL_ID)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onCallPermissionsResult answers the call when the meeting has started for StartOrJoinMeeting`() = runTest {
        stubChatRoom(chatRoom(isMeeting = true))
        stubAnswer()
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            callUpdates.emit(startedCall())
            awaitData { it.callInThisChat != null }
            underTest.runCall(CallAfterPermission.StartOrJoinMeeting)
            assertThat(awaitOpenCall().isAnswer).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(startChatCallNoRingingUseCase)
    }

    @Test
    fun `test that onCallPermissionsResult holds the other call and answers when the hold succeeds for HoldAndAnswerCall`() =
        runTest {
            stubCallsInOtherChats(joinedOtherCall(isOnHold = false))
            stubAnswer()
            stubChatRoom(chatRoom())
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData { it.callsInOtherChats.isNotEmpty() }
                underTest.runCall(CallAfterPermission.HoldAndAnswerCall)
                awaitOpenCall()
                cancelAndIgnoreRemainingEvents()
            }
            verify(holdChatCallUseCase).invoke(chatId = OTHER_CHAT_ID, setOnHold = true)
            verify(answerChatCallUseCase).invoke(chatId = CHAT_ID, video = false, audio = true)
        }

    @Test
    fun `test that onCallPermissionsResult does not answer when the hold fails for HoldAndAnswerCall`() = runTest {
        stubCallsInOtherChats(joinedOtherCall(isOnHold = false))
        whenever { holdChatCallUseCase(OTHER_CHAT_ID, true) } doThrow RuntimeException()
        stubChatRoom(chatRoom())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData { it.callsInOtherChats.isNotEmpty() }
            underTest.runCall(CallAfterPermission.HoldAndAnswerCall)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(answerChatCallUseCase)
    }

    @Test
    fun `test that onCallPermissionsResult only answers when the other call is already on hold for HoldAndAnswerCall`() =
        runTest {
            stubCallsInOtherChats(joinedOtherCall(isOnHold = true))
            stubAnswer()
            stubChatRoom(chatRoom())
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData { it.callsInOtherChats.isNotEmpty() }
                underTest.runCall(CallAfterPermission.HoldAndAnswerCall)
                awaitOpenCall()
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoInteractions(holdChatCallUseCase)
        }

    @Test
    fun `test that onCallPermissionsResult only answers when there is no call in other chat rooms for HoldAndAnswerCall`() =
        runTest {
            stubAnswer()
            stubChatRoom(chatRoom())
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.runCall(CallAfterPermission.HoldAndAnswerCall)
                awaitOpenCall()
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoInteractions(holdChatCallUseCase)
        }

    @Test
    fun `test that onCallPermissionsResult ends the other call and answers when the end succeeds for EndAndAnswerCall`() =
        runTest {
            stubCallsInOtherChats(joinedOtherCall(isOnHold = false))
            stubAnswer()
            stubChatRoom(chatRoom())
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData { it.callsInOtherChats.isNotEmpty() }
                underTest.runCall(CallAfterPermission.EndAndAnswerCall)
                awaitOpenCall()
                cancelAndIgnoreRemainingEvents()
            }
            verify(hangChatCallUseCase).invoke(OTHER_CALL_ID)
        }

    @Test
    fun `test that onCallPermissionsResult does not answer when the end fails for EndAndAnswerCall`() = runTest {
        stubCallsInOtherChats(joinedOtherCall(isOnHold = false))
        whenever { hangChatCallUseCase(OTHER_CALL_ID) } doThrow RuntimeException()
        stubChatRoom(chatRoom())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData { it.callsInOtherChats.isNotEmpty() }
            underTest.runCall(CallAfterPermission.EndAndAnswerCall)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(answerChatCallUseCase)
    }

    @Test
    fun `test that onCallPermissionsResult only answers when there is no call in other chat rooms for EndAndAnswerCall`() =
        runTest {
            stubAnswer()
            stubChatRoom(chatRoom())
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.runCall(CallAfterPermission.EndAndAnswerCall)
                awaitOpenCall()
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoInteractions(hangChatCallUseCase)
        }

    @Test
    fun `test that onEndCallForAll ends the call and sends the statistics`() = runTest {
        createViewModel().onEndCallForAll()

        verify(endCallUseCase).invoke(CHAT_ID)
        verify(sendStatisticsMeetingsUseCase).invoke(any())
    }

    @Test
    fun `test that TooManyParticipants is shown when a generic notification reports it`() =
        runTest {
            stubChatRoom(chatRoom())

            createViewModel().uiState.test {
                awaitData()
                callUpdates.emit(
                    limitCall(
                        termCode = ChatCallTermCodeType.TooManyParticipants,
                        changes = listOf(ChatCallChanges.GenericNotification),
                        notificationType = CallNotificationType.SFUError,
                    )
                )
                assertThat(awaitMessage()).isEqualTo(ChatRoomInfoMessage.TooManyParticipants)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @ParameterizedTest(name = "when the call is {0}")
    @EnumSource(CallAfterPermission::class)
    fun `test that onCallRequested opens the paywall and does not request the call permissions when the storage state is PayWall`(
        call: CallAfterPermission,
    ) = runTest {
        stubEveryCallAction()
        storageState.value = StorageStateEvent(handle = 1L, StorageState.PayWall)
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onCallRequested(call)
            val actual = awaitData { it.paywallEvent == triggered }
            assertThat(actual.requestCallPermissionsEvent).isNotEqualTo(triggered)
            cancelAndIgnoreRemainingEvents()
        }
        underTest.onCallPermissionsResult(isMicrophoneGranted = true)
        verifyNoCallAction()
    }

    @ParameterizedTest(name = "when the call is {0}")
    @EnumSource(CallAfterPermission::class)
    fun `test that onCallRequested requests the call permissions when the storage state is not PayWall`(
        call: CallAfterPermission,
    ) = runTest {
        stubEveryCallAction()
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onCallRequested(call)
            val actual = awaitData { it.requestCallPermissionsEvent == triggered }
            assertThat(actual.paywallEvent).isNotEqualTo(triggered)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoCallAction()
    }

    @ParameterizedTest(name = "when the call is {0}")
    @EnumSource(CallAfterPermission::class)
    fun `test that onCallPermissionsResult opens the paywall and does not run the call when the storage state changes to PayWall during the request`(
        call: CallAfterPermission,
    ) = runTest {
        stubEveryCallAction()
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onCallRequested(call)
            awaitData { it.requestCallPermissionsEvent == triggered }
            storageState.value = StorageStateEvent(handle = 1L, StorageState.PayWall)
            underTest.onCallPermissionsResult(isMicrophoneGranted = true)
            assertThat(awaitData { it.paywallEvent == triggered }.paywallEvent).isEqualTo(triggered)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoCallAction()
    }

    @ParameterizedTest(name = "when the call is {0}")
    @EnumSource(CallAfterPermission::class)
    fun `test that onCallPermissionsResult shows that the microphone permission is denied and does not run the call when the permission is denied`(
        call: CallAfterPermission,
    ) = runTest {
        stubEveryCallAction()
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onCallRequested(call)
            underTest.onCallPermissionsResult(isMicrophoneGranted = false)
            assertThat(
                awaitData { it.microphonePermissionDeniedEvent == triggered }
                    .microphonePermissionDeniedEvent
            ).isEqualTo(triggered)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoCallAction()
    }

    @Test
    fun `test that onCallPermissionsResult does not run a call when no call is requested`() =
        runTest {
            stubEveryCallAction()
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.onCallPermissionsResult(isMicrophoneGranted = true)
                cancelAndIgnoreRemainingEvents()
            }
            verifyNoCallAction()
        }

    @Test
    fun `test that onCallPermissionsResult runs the requested call only once`() = runTest {
        stubChatRoom(chatRoom())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onCallRequested(CallAfterPermission.AudioCall)
            underTest.onCallPermissionsResult(isMicrophoneGranted = true)
            underTest.onCallPermissionsResult(isMicrophoneGranted = true)
            cancelAndIgnoreRemainingEvents()
        }
        verify(startCallUseCase).invoke(chatId = CHAT_ID, audio = true, video = false)
    }

    @Test
    fun `test that onRequestCallPermissionsEventConsumed clears the request call permissions event`() =
        runTest {
            stubChatRoom(chatRoom())
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.onCallRequested(CallAfterPermission.AudioCall)
                awaitData { it.requestCallPermissionsEvent == triggered }
                underTest.onRequestCallPermissionsEventConsumed()
                assertThat(
                    awaitData { it.requestCallPermissionsEvent != triggered }
                        .requestCallPermissionsEvent
                ).isNotEqualTo(triggered)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onPaywallEventConsumed clears the paywall event`() = runTest {
        stubChatRoom(chatRoom())
        storageState.value = StorageStateEvent(handle = 1L, StorageState.PayWall)
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitData()
            underTest.onCallRequested(CallAfterPermission.AudioCall)
            awaitData { it.paywallEvent == triggered }
            underTest.onPaywallEventConsumed()
            assertThat(awaitData { it.paywallEvent != triggered }.paywallEvent)
                .isNotEqualTo(triggered)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onMicrophonePermissionDeniedEventConsumed clears the microphone permission denied event`() =
        runTest {
            stubChatRoom(chatRoom())
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.onCallRequested(CallAfterPermission.AudioCall)
                underTest.onCallPermissionsResult(isMicrophoneGranted = false)
                awaitData { it.microphonePermissionDeniedEvent == triggered }
                underTest.onMicrophonePermissionDeniedEventConsumed()
                assertThat(
                    awaitData { it.microphonePermissionDeniedEvent != triggered }
                        .microphonePermissionDeniedEvent
                ).isNotEqualTo(triggered)
                cancelAndIgnoreRemainingEvents()
            }
        }

    /*
     * Each call action reaches a use case with this state: the chat room is a meeting with a
     * scheduled meeting, and the user is in a call in another chat room.
     */
    private fun stubEveryCallAction() {
        val meeting = ChatScheduledMeeting(chatId = CHAT_ID, schedId = SCHED_ID, parentSchedId = -1L)
        whenever { getScheduledMeetingByChatUseCase(CHAT_ID) } doReturn listOf(meeting)
        stubCallsInOtherChats(joinedOtherCall(isOnHold = false))
        stubChatRoom(chatRoom(isMeeting = true))
    }

    private fun verifyNoCallAction() {
        verifyNoInteractions(
            startCallUseCase,
            startChatCallNoRingingUseCase,
            startMeetingInWaitingRoomChatUseCase,
            answerChatCallUseCase,
            holdChatCallUseCase,
            hangChatCallUseCase,
        )
    }

    private fun ChatRoomInfoViewModel.runCall(call: CallAfterPermission) {
        onCallRequested(call)
        onCallPermissionsResult(isMicrophoneGranted = true)
    }

    private fun stubAnswer() {
        whenever { answerChatCallUseCase(chatId = CHAT_ID, video = false, audio = true) } doReturn
                ChatCall(chatId = CHAT_ID, callId = CALL_ID)
    }

    private fun stubCallsInOtherChats(vararg calls: ChatCall) {
        monitorParticipatingInACallInOtherChatsUseCase.stub {
            on { invoke(CHAT_ID) } doReturn MutableStateFlow(calls.toList())
        }
    }

    private fun joinedOtherCall(isOnHold: Boolean) = ChatCall(
        chatId = OTHER_CHAT_ID,
        callId = OTHER_CALL_ID,
        status = ChatCallStatus.InProgress,
        isOnHold = isOnHold,
    )

    private fun startedCall() =
        ChatCall(chatId = CHAT_ID, callId = CALL_ID, status = ChatCallStatus.UserNoPresent)

    private fun limitCall(
        termCode: ChatCallTermCodeType,
        changes: List<ChatCallChanges>? = null,
        notificationType: CallNotificationType? = null,
    ) = ChatCall(
        chatId = CHAT_ID,
        callId = CALL_ID,
        status = ChatCallStatus.InProgress,
        changes = changes,
        notificationType = notificationType,
        termCode = termCode,
    )

    private suspend fun ReceiveTurbine<ChatRoomInfoUiState>.awaitOpenCall(): CallToOpen {
        val event = awaitData { it.openCallEvent is StateEventWithContentTriggered }.openCallEvent
        return (event as StateEventWithContentTriggered).content
    }

    private fun TestScope.createViewModel(
        chatLink: String? = null,
    ) = ChatRoomInfoViewModel(
        getChatRoomUseCase = getChatRoomUseCase,
        monitorChatRoomUpdatesUseCase = monitorChatRoomUpdatesUseCase,
        openChatLinkUseCase = openChatLinkUseCase,
        joinPublicChatUseCase = joinPublicChatUseCase,
        closeChatPreviewUseCase = closeChatPreviewUseCase,
        monitorJoiningChatUseCase = monitorJoiningChatUseCase,
        monitorLeavingChatUseCase = monitorLeavingChatUseCase,
        isAnonymousModeUseCase = isAnonymousModeUseCase,
        monitorChatRoomConnectedUseCase = monitorChatRoomConnectedUseCase,
        isChatNotificationMuteUseCase = isChatNotificationMuteUseCase,
        monitorUpdatePushNotificationSettingsUseCase = monitorUpdatePushNotificationSettingsUseCase,
        getCustomSubtitleListUseCase = getCustomSubtitleListUseCase,
        getUserOnlineStatusByHandleUseCase = getUserOnlineStatusByHandleUseCase,
        monitorUserChatStatusByHandleUseCase = monitorUserChatStatusByHandleUseCase,
        requestUserLastGreenUseCase = requestUserLastGreenUseCase,
        monitorUserLastGreenUpdatesUseCase = monitorUserLastGreenUpdatesUseCase,
        monitorHasAnyContactUseCase = monitorHasAnyContactUseCase,
        monitorAllContactParticipantsInChatUseCase = monitorAllContactParticipantsInChatUseCase,
        getChatMuteOptionListUseCase = getChatMuteOptionListUseCase,
        muteChatNotificationForChatRoomsUseCase = muteChatNotificationForChatRoomsUseCase,
        unmuteChatNotificationUseCase = unmuteChatNotificationUseCase,
        inviteToChatUseCase = inviteToChatUseCase,
        inviteParticipantResultMapper = inviteParticipantResultMapper,
        clearChatHistoryUseCase = clearChatHistoryUseCase,
        archiveChatUseCase = archiveChatUseCase,
        broadcastChatArchivedUseCase = broadcastChatArchivedUseCase,
        monitorCallInChatUseCase = monitorCallInChatUseCase,
        monitorParticipatingInACallInOtherChatsUseCase = monitorParticipatingInACallInOtherChatsUseCase,
        getMyUserHandleUseCase = getMyUserHandleUseCase,
        getScheduledMeetingByChatUseCase = getScheduledMeetingByChatUseCase,
        isScheduledMeetingPendingUseCase = isScheduledMeetingPendingUseCase,
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        setUsersCallLimitRemindersUseCase = setUsersCallLimitRemindersUseCase,
        isEphemeralPlusPlusUseCase = isEphemeralPlusPlusUseCase,
        startCallUseCase = startCallUseCase,
        startChatCallNoRingingUseCase = startChatCallNoRingingUseCase,
        startMeetingInWaitingRoomChatUseCase = startMeetingInWaitingRoomChatUseCase,
        answerChatCallUseCase = answerChatCallUseCase,
        holdChatCallUseCase = holdChatCallUseCase,
        hangChatCallUseCase = hangChatCallUseCase,
        endCallUseCase = endCallUseCase,
        sendStatisticsMeetingsUseCase = sendStatisticsMeetingsUseCase,
        setOpenChatIdUseCase = setOpenChatIdUseCase,
        getOpenChatIdUseCase = getOpenChatIdUseCase,
        monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
        applicationScope = backgroundScope,
        args = ChatRoomInfoViewModel.Args(
            chatId = CHAT_ID,
            chatLink = chatLink,
        ),
    )

    private fun stubChatRoom(chatRoom: ChatRoom) {
        whenever { getChatRoomUseCase(CHAT_ID) } doReturn chatRoom
    }

    private fun <T> neverEnding() = flow<T> { awaitCancellation() }

    private suspend fun ReceiveTurbine<ChatRoomInfoUiState>.awaitData(
        predicate: (ChatRoomInfoUiState.Data) -> Boolean = { true },
    ): ChatRoomInfoUiState.Data {
        while (true) {
            val item = awaitItem()
            if (item is ChatRoomInfoUiState.Data && predicate(item)) return item
        }
    }

    private suspend fun ReceiveTurbine<ChatRoomInfoUiState>.awaitUnavailable(): ChatRoomInfoUiState.Unavailable {
        while (true) {
            val item = awaitItem()
            if (item is ChatRoomInfoUiState.Unavailable) return item
        }
    }

    private suspend fun ReceiveTurbine<ChatRoomInfoUiState>.awaitMessage(): ChatRoomInfoMessage {
        val event = awaitData { it.messageEvent is StateEventWithContentTriggered }.messageEvent
        return (event as StateEventWithContentTriggered).content
    }

    private fun chatRoom(
        title: String = "Chat",
        isGroup: Boolean = true,
        isPreview: Boolean = false,
        isActive: Boolean = true,
        isArchived: Boolean = false,
        isNoteToSelf: Boolean = false,
        hasCustomTitle: Boolean = false,
        peerCount: Long = 1,
        peerHandles: List<Long> = listOf(PEER_HANDLE),
        ownPrivilege: ChatRoomPermission = ChatRoomPermission.Moderator,
        isMeeting: Boolean = false,
        isWaitingRoom: Boolean = false,
    ) = ChatRoom(
        chatId = CHAT_ID,
        ownPrivilege = ownPrivilege,
        numPreviewers = 0,
        peerPrivilegesByHandles = emptyMap(),
        peerCount = peerCount,
        peerHandlesList = peerHandles,
        peerPrivilegesList = emptyList(),
        isGroup = isGroup,
        isPublic = false,
        isPreview = isPreview,
        authorizationToken = null,
        title = title,
        hasCustomTitle = hasCustomTitle,
        unreadCount = 0,
        userTyping = 0,
        userHandle = 0,
        isActive = isActive,
        isArchived = isArchived,
        retentionTime = 0,
        creationTime = 0,
        isMeeting = isMeeting,
        isWaitingRoom = isWaitingRoom,
        isOpenInvite = false,
        isSpeakRequest = false,
        isNoteToSelf = isNoteToSelf,
    )

    enum class ChatRoomType { NoteToSelf, OneToOne, Group }

    companion object {
        private const val CHAT_ID = 123L
        private const val PEER_HANDLE = 456L
        private const val LAST_GREEN = 10
        private const val CHAT_LINK = "https://mega.nz/chat/link"
        private const val MY_HANDLE = 789L
        private const val CALL_ID = 321L
        private const val OTHER_CHAT_ID = 654L
        private const val OTHER_CALL_ID = 987L
        private const val SCHED_ID = 111L
    }
}

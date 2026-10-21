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
import mega.privacy.android.domain.entity.chat.ChatConnectionState
import mega.privacy.android.domain.entity.chat.ChatConnectionStatus
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.domain.exception.chat.ResourceDoesNotExistChatException
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.call.IsChatStatusConnectedForCallUseCase
import mega.privacy.android.domain.usecase.chat.ArchiveChatUseCase
import mega.privacy.android.domain.usecase.chat.BroadcastChatArchivedUseCase
import mega.privacy.android.domain.usecase.chat.ClearChatHistoryUseCase
import mega.privacy.android.domain.usecase.chat.CloseChatPreviewUseCase
import mega.privacy.android.domain.usecase.chat.GetCustomSubtitleListUseCase
import mega.privacy.android.domain.usecase.chat.InviteToChatUseCase
import mega.privacy.android.domain.usecase.chat.IsAnonymousModeUseCase
import mega.privacy.android.domain.usecase.chat.IsChatNotificationMuteUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatConnectionStateUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.MonitorLeavingChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorUserChatStatusByHandleUseCase
import mega.privacy.android.domain.usecase.chat.MuteChatNotificationForChatRoomsUseCase
import mega.privacy.android.domain.usecase.chat.OpenChatLinkUseCase
import mega.privacy.android.domain.usecase.chat.UnmuteChatNotificationUseCase
import mega.privacy.android.domain.usecase.chat.link.JoinPublicChatUseCase
import mega.privacy.android.domain.usecase.chat.link.MonitorJoiningChatUseCase
import mega.privacy.android.domain.usecase.contact.GetUserOnlineStatusByHandleUseCase
import mega.privacy.android.domain.usecase.contact.MonitorAllContactParticipantsInChatUseCase
import mega.privacy.android.domain.usecase.contact.MonitorHasAnyContactUseCase
import mega.privacy.android.domain.usecase.contact.MonitorUserLastGreenUpdatesUseCase
import mega.privacy.android.domain.usecase.contact.RequestUserLastGreenUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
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
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val monitorChatConnectionStateUseCase = mock<MonitorChatConnectionStateUseCase>()
    private val isChatStatusConnectedForCallUseCase = mock<IsChatStatusConnectedForCallUseCase>()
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
    private val unmuteChatNotificationUseCase = mock<UnmuteChatNotificationUseCase>()
    private val inviteToChatUseCase = mock<InviteToChatUseCase>()
    private val inviteParticipantResultMapper = mock<InviteParticipantResultMapper>()
    private val clearChatHistoryUseCase = mock<ClearChatHistoryUseCase>()
    private val archiveChatUseCase = mock<ArchiveChatUseCase>()
    private val broadcastChatArchivedUseCase = mock<BroadcastChatArchivedUseCase>()

    private val chatRoomUpdates = MutableSharedFlow<ChatRoom>()

    @BeforeEach
    fun setUp() {
        monitorChatRoomUpdatesUseCase.stub { on { invoke(CHAT_ID) } doReturn chatRoomUpdates }
        monitorJoiningChatUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(false) }
        monitorLeavingChatUseCase.stub { on { invoke(CHAT_ID) } doReturn MutableStateFlow(false) }
        monitorConnectivityUseCase.stub { on { invoke() } doReturn MutableStateFlow(true) }
        monitorChatConnectionStateUseCase.stub { on { invoke() } doReturn neverEnding() }
        monitorUpdatePushNotificationSettingsUseCase.stub { on { invoke() } doReturn neverEnding() }
        monitorUserChatStatusByHandleUseCase.stub { on { invoke(any()) } doReturn neverEnding() }
        monitorUserLastGreenUpdatesUseCase.stub { on { invoke(any()) } doReturn neverEnding() }
        monitorHasAnyContactUseCase.stub { on { invoke() } doReturn MutableStateFlow(true) }
        monitorAllContactParticipantsInChatUseCase.stub {
            on { invoke(any()) } doReturn MutableStateFlow(false)
        }
        whenever { isChatStatusConnectedForCallUseCase(CHAT_ID) } doReturn true
        whenever { isChatNotificationMuteUseCase(CHAT_ID) } doReturn false
        whenever { isAnonymousModeUseCase() } doReturn false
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
            monitorConnectivityUseCase,
            monitorChatConnectionStateUseCase,
            isChatStatusConnectedForCallUseCase,
            isChatNotificationMuteUseCase,
            monitorUpdatePushNotificationSettingsUseCase,
            getCustomSubtitleListUseCase,
            getUserOnlineStatusByHandleUseCase,
            monitorUserChatStatusByHandleUseCase,
            requestUserLastGreenUseCase,
            monitorUserLastGreenUpdatesUseCase,
            monitorHasAnyContactUseCase,
            monitorAllContactParticipantsInChatUseCase,
            muteChatNotificationForChatRoomsUseCase,
            unmuteChatNotificationUseCase,
            inviteToChatUseCase,
            inviteParticipantResultMapper,
            clearChatHistoryUseCase,
            archiveChatUseCase,
            broadcastChatArchivedUseCase,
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
        whenever { openChatLinkUseCase(CHAT_LINK, CHAT_ID, true) } doReturn CHAT_ID

        createViewModel(chatLink = CHAT_LINK, requireJoin = true).uiState.test {
            awaitData()
            cancelAndIgnoreRemainingEvents()
        }
        verify(openChatLinkUseCase).invoke(CHAT_LINK, CHAT_ID, true)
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
        whenever { openChatLinkUseCase(any(), anyOrNull(), any()) } doThrow
                ResourceDoesNotExistChatException()

        createViewModel(chatLink = CHAT_LINK).uiState.test {
            assertThat(awaitUnavailable().reason)
                .isEqualTo(ChatRoomUnavailableReason.InvalidChatLink)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(getChatRoomUseCase)
    }

    @Test
    fun `test that uiState emits ChatLinkError when the chat link fails to open`() = runTest {
        whenever { openChatLinkUseCase(any(), anyOrNull(), any()) } doThrow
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
    fun `test that isConnected is false when the network is not available`() = runTest {
        val connectivity = MutableStateFlow(true)
        monitorConnectivityUseCase.stub { on { invoke() } doReturn connectivity }
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            awaitData { it.isConnected }
            connectivity.value = false
            assertThat(awaitData { !it.isConnected }.isConnected).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isConnected is false when the chat connection is not online`() = runTest {
        val connectionStates = MutableSharedFlow<ChatConnectionState>()
        monitorChatConnectionStateUseCase.stub { on { invoke() } doReturn connectionStates }
        stubChatRoom(chatRoom())

        createViewModel().uiState.test {
            awaitData { it.isConnected }
            connectionStates.emit(ChatConnectionState(CHAT_ID, ChatConnectionStatus.Offline))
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
        whenever { isChatStatusConnectedForCallUseCase(CHAT_ID) } doReturn false
        stubChatRoom(chatRoom(isGroup = true))

        createViewModel().uiState.test {
            assertThat(awaitData().menuOptions).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onJoinChat joins the chat room`() = runTest {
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

    private fun TestScope.createViewModel(
        chatLink: String? = null,
        requireJoin: Boolean = false,
    ) = ChatRoomInfoViewModel(
        getChatRoomUseCase = getChatRoomUseCase,
        monitorChatRoomUpdatesUseCase = monitorChatRoomUpdatesUseCase,
        openChatLinkUseCase = openChatLinkUseCase,
        joinPublicChatUseCase = joinPublicChatUseCase,
        closeChatPreviewUseCase = closeChatPreviewUseCase,
        monitorJoiningChatUseCase = monitorJoiningChatUseCase,
        monitorLeavingChatUseCase = monitorLeavingChatUseCase,
        isAnonymousModeUseCase = isAnonymousModeUseCase,
        monitorConnectivityUseCase = monitorConnectivityUseCase,
        monitorChatConnectionStateUseCase = monitorChatConnectionStateUseCase,
        isChatStatusConnectedForCallUseCase = isChatStatusConnectedForCallUseCase,
        isChatNotificationMuteUseCase = isChatNotificationMuteUseCase,
        monitorUpdatePushNotificationSettingsUseCase = monitorUpdatePushNotificationSettingsUseCase,
        getCustomSubtitleListUseCase = getCustomSubtitleListUseCase,
        getUserOnlineStatusByHandleUseCase = getUserOnlineStatusByHandleUseCase,
        monitorUserChatStatusByHandleUseCase = monitorUserChatStatusByHandleUseCase,
        requestUserLastGreenUseCase = requestUserLastGreenUseCase,
        monitorUserLastGreenUpdatesUseCase = monitorUserLastGreenUpdatesUseCase,
        monitorHasAnyContactUseCase = monitorHasAnyContactUseCase,
        monitorAllContactParticipantsInChatUseCase = monitorAllContactParticipantsInChatUseCase,
        muteChatNotificationForChatRoomsUseCase = muteChatNotificationForChatRoomsUseCase,
        unmuteChatNotificationUseCase = unmuteChatNotificationUseCase,
        inviteToChatUseCase = inviteToChatUseCase,
        inviteParticipantResultMapper = inviteParticipantResultMapper,
        clearChatHistoryUseCase = clearChatHistoryUseCase,
        archiveChatUseCase = archiveChatUseCase,
        broadcastChatArchivedUseCase = broadcastChatArchivedUseCase,
        applicationScope = backgroundScope,
        args = ChatRoomInfoViewModel.Args(
            chatId = CHAT_ID,
            chatLink = chatLink,
            requireJoin = requireJoin,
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
        isMeeting = false,
        isWaitingRoom = false,
        isOpenInvite = false,
        isSpeakRequest = false,
        isNoteToSelf = isNoteToSelf,
    )

    companion object {
        private const val CHAT_ID = 123L
        private const val PEER_HANDLE = 456L
        private const val LAST_GREEN = 10
        private const val CHAT_LINK = "https://mega.nz/chat/link"
    }
}

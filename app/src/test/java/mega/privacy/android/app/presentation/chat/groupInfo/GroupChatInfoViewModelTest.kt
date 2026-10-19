package mega.privacy.android.app.presentation.chat.groupInfo

import android.content.Context
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.chat.ChatParticipant
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatRoomChange
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.SetOpenInviteWithChatIdUseCase
import mega.privacy.android.domain.usecase.call.MonitorSFUServerUpgradeUseCase
import mega.privacy.android.domain.usecase.call.SetChatVideoInDeviceUseCase
import mega.privacy.android.domain.usecase.call.StartCallUseCase
import mega.privacy.android.domain.usecase.chat.BroadcastChatArchivedUseCase
import mega.privacy.android.domain.usecase.chat.BroadcastLeaveChatUseCase
import mega.privacy.android.domain.usecase.chat.EndCallUseCase
import mega.privacy.android.domain.usecase.chat.Get1On1ChatIdUseCase
import mega.privacy.android.domain.usecase.chat.ArchiveChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorCallInChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.RemoveParticipantFromChatUseCase
import mega.privacy.android.domain.usecase.chat.SetChatTitleUseCase
import mega.privacy.android.domain.usecase.chat.UpdateChatPermissionsUseCase
import mega.privacy.android.domain.usecase.chat.participants.MonitorChatParticipantsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.meeting.SendStatisticsMeetingsUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.setting.MonitorUpdatePushNotificationSettingsUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GroupChatInfoViewModelTest {

    private lateinit var underTest: GroupChatInfoViewModel

    private val setOpenInviteWithChatIdUseCase: SetOpenInviteWithChatIdUseCase = mock()
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase = mock()
    private val startCallUseCase: StartCallUseCase = mock()
    private val get1On1ChatIdUseCase: Get1On1ChatIdUseCase = mock()
    private val chatApiGateway: MegaChatApiGateway = mock()
    private val setChatVideoInDeviceUseCase: SetChatVideoInDeviceUseCase = mock()
    private val chatManagement: ChatManagement = mock()
    private val endCallUseCase: EndCallUseCase = mock()
    private val sendStatisticsMeetingsUseCase: SendStatisticsMeetingsUseCase = mock()
    private val monitorUpdatePushNotificationSettingsUseCase: MonitorUpdatePushNotificationSettingsUseCase =
        mock()
    private val broadcastChatArchivedUseCase: BroadcastChatArchivedUseCase = mock()
    private val broadcastLeaveChatUseCase: BroadcastLeaveChatUseCase = mock()
    private val monitorSFUServerUpgradeUseCase: MonitorSFUServerUpgradeUseCase = mock()
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase = mock()
    private val monitorChatRoomUpdatesUseCase = mock<MonitorChatRoomUpdatesUseCase>()
    private val monitorChatParticipantsUseCase = mock<MonitorChatParticipantsUseCase>()

    private val monitorCallInChatUseCase = mock<MonitorCallInChatUseCase>()
    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val setChatTitleUseCase = mock<SetChatTitleUseCase>()
    private val archiveChatUseCase = mock<ArchiveChatUseCase>()
    private val updateChatPermissionsUseCase = mock<UpdateChatPermissionsUseCase>()
    private val removeParticipantFromChatUseCase = mock<RemoveParticipantFromChatUseCase>()

    private val connectivityFlow = MutableSharedFlow<Boolean>()
    private val updatePushNotificationSettings = MutableSharedFlow<Boolean>()
    private val chatCallUpdates = MutableSharedFlow<ChatCall>()
    private val chatRoomUpdates = MutableSharedFlow<ChatRoom>()
    private val chatParticipantsUpdates = MutableSharedFlow<List<ChatParticipant>>()

    private val chatId = 123L

    @BeforeEach
    fun resetMocks() {
        reset(
            setOpenInviteWithChatIdUseCase,
            monitorConnectivityUseCase,
            startCallUseCase,
            get1On1ChatIdUseCase,
            chatApiGateway,
            setChatVideoInDeviceUseCase,
            chatManagement,
            endCallUseCase,
            sendStatisticsMeetingsUseCase,
            monitorUpdatePushNotificationSettingsUseCase,
            broadcastChatArchivedUseCase,
            broadcastLeaveChatUseCase,
            monitorCallInChatUseCase,
            getChatRoomUseCase,
            setChatTitleUseCase,
            archiveChatUseCase,
            updateChatPermissionsUseCase,
            removeParticipantFromChatUseCase
        )
        initializeStubbing()
    }

    private fun initializeStubbing() {
        whenever(monitorConnectivityUseCase()) doReturn connectivityFlow
        whenever(monitorUpdatePushNotificationSettingsUseCase()) doReturn updatePushNotificationSettings
        wheneverBlocking { monitorSFUServerUpgradeUseCase() } doReturn emptyFlow()
        wheneverBlocking { getFeatureFlagValueUseCase.invoke(any()) } doReturn false
        wheneverBlocking { monitorChatRoomUpdatesUseCase(chatId) } doReturn chatRoomUpdates
        wheneverBlocking { monitorChatParticipantsUseCase(chatId) } doReturn chatParticipantsUpdates
        whenever(monitorCallInChatUseCase(any())) doReturn chatCallUpdates
    }

    private fun initializeViewModel() {
        underTest = GroupChatInfoViewModel(
            applicationContext = mock<Context>(),
            setOpenInviteWithChatIdUseCase = setOpenInviteWithChatIdUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            startCallUseCase = startCallUseCase,
            get1On1ChatIdUseCase = get1On1ChatIdUseCase,
            chatApiGateway = chatApiGateway,
            setChatVideoInDeviceUseCase = setChatVideoInDeviceUseCase,
            chatManagement = chatManagement,
            endCallUseCase = endCallUseCase,
            sendStatisticsMeetingsUseCase = sendStatisticsMeetingsUseCase,
            monitorUpdatePushNotificationSettingsUseCase = monitorUpdatePushNotificationSettingsUseCase,
            broadcastChatArchivedUseCase = broadcastChatArchivedUseCase,
            broadcastLeaveChatUseCase = broadcastLeaveChatUseCase,
            monitorSFUServerUpgradeUseCase = monitorSFUServerUpgradeUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            monitorChatRoomUpdatesUseCase = monitorChatRoomUpdatesUseCase,
            monitorCallInChatUseCase = monitorCallInChatUseCase,
            getChatRoomUseCase = getChatRoomUseCase,
            monitorChatParticipantsUseCase = monitorChatParticipantsUseCase,
            setChatTitleUseCase = setChatTitleUseCase,
            archiveChatUseCase = archiveChatUseCase,
            updateChatPermissionsUseCase = updateChatPermissionsUseCase,
            removeParticipantFromChatUseCase = removeParticipantFromChatUseCase
        )
    }

    @Test
    fun `test that the end call use case is executed, and the meeting's statistics are sent when the user ends the call for all`() =
        runTest {
            initializeViewModel()
            underTest.endCallForAll()

            verify(endCallUseCase).invoke(underTest.state.value.chatId)
            verify(sendStatisticsMeetingsUseCase).invoke(any())
        }

    @Test
    fun `test that a call is started when on call button tapped`() = runTest {
        val chatID = 123L

        whenever(get1On1ChatIdUseCase(any())).thenReturn(chatID)
        whenever(setChatVideoInDeviceUseCase()).thenThrow(RuntimeException())

        initializeViewModel()
        underTest.onCallTap(
            userHandle = 456L,
            video = false,
            audio = true
        )

        verify(chatApiGateway).getChatCall(chatID)
    }

    @Test
    fun `test that new chatId and call are set when setChatId is invoked`() =
        runTest {
            val call = mock<ChatCall> {
                on { callId } doReturn 456L
            }

            initializeViewModel()
            underTest.setChatId(chatId)

            underTest.state.test {
                val item = awaitItem()
                assertThat(item.chatId).isEqualTo(chatId)
                verify(monitorCallInChatUseCase).invoke(chatId)
            }
        }

    @Test
    fun `test that call is not set if there is no existing call when setChatId is invoked`() =
        runTest {
            whenever(monitorCallInChatUseCase(chatId)).thenReturn(flowOf(null))

            initializeViewModel()
            underTest.setChatId(chatId)

            underTest.state.test {
                val item = awaitItem()
                assertThat(item.chatId).isEqualTo(chatId)
                assertThat(item.call).isNull()
            }
        }

    @Test
    fun `test that open invite updates update state`() = runTest {
        val chat1 = mock<ChatRoom> {
            on { chatId } doReturn chatId
            on { isOpenInvite } doReturn true
            on { hasChanged(ChatRoomChange.OpenInvite) } doReturn true
        }
        val chat2 = mock<ChatRoom> {
            on { chatId } doReturn chatId
            on { isOpenInvite } doReturn false
            on { hasChanged(ChatRoomChange.OpenInvite) } doReturn true
        }


        initializeViewModel()
        underTest.setChatId(chatId)
        chatRoomUpdates.emit(chat1)

        underTest.state.map { it.resultSetOpenInvite }.test {
            assertThat(awaitItem()).isTrue()
            chatRoomUpdates.emit(chat2)
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that retention time updates update state correctly`() = runTest {
        val retentionTime = 5693L
        val chat1 = mock<ChatRoom> {
            on { chatId } doReturn chatId
            on { this.retentionTime } doReturn retentionTime
            on { hasChanged(ChatRoomChange.RetentionTime) } doReturn true
        }

        initializeViewModel()
        underTest.setChatId(chatId)
        chatRoomUpdates.emit(chat1)

        underTest.state.map { it.retentionTime }.test {
            assertThat(awaitItem()).isEqualTo(retentionTime)
        }
    }

    @Test
    fun `test that chat call updates state correctly`() = runTest {
        val call = mock<ChatCall> {
            on { callId } doReturn 456L
        }

        initializeViewModel()
        whenever(monitorCallInChatUseCase(chatId)).thenReturn(flowOf(call))
        underTest.setChatId(chatId)

        underTest.state.map { it.call }.test {
            assertThat(awaitItem()).isEqualTo(call)
        }
    }

    @Test
    fun `test that chat room updates state correctly`() = runTest {
        val chat = mock<ChatRoom> {
            on { chatId } doReturn chatId
        }

        initializeViewModel()
        whenever(monitorChatRoomUpdatesUseCase(chatId)).thenReturn(flowOf(chat))
        underTest.setChatId(chatId)

        underTest.state.map { it.chatRoom }.test {
            assertThat(awaitItem()).isEqualTo(chat)
        }
    }

    @Test
    fun `test that chat participants updates state correctly`() = runTest {
        val participant1 = mock<ChatParticipant> {
            on { handle } doReturn 1L
        }

        val list = listOf(participant1)

        initializeViewModel()
        whenever(monitorChatParticipantsUseCase(chatId)).thenReturn(flowOf(list))
        underTest.setChatId(chatId)

        underTest.state.map { it.participantUpdated }.test {
            assertThat(awaitItem()).isEqualTo(participant1)
        }
    }

    @Test
    fun `test that get chat room use case is invoked when setChatId is invoked`() = runTest {
        val chat = mock<ChatRoom> {
            on { chatId } doReturn chatId
        }

        initializeViewModel()
        whenever(getChatRoomUseCase(chatId)).thenReturn(chat)
        underTest.setChatId(chatId)

        verify(getChatRoomUseCase).invoke(chatId)
        underTest.state.test {
            val item = awaitItem()
            assertThat(item.chatRoom).isEqualTo(chat)
        }
    }

    @Test
    fun `test that setChatTitle invokes setChatTitleUseCase with the given chatId and title`() =
        runTest {
            val title = "New group name"

            initializeViewModel()
            underTest.setChatTitle(chatId, title)

            verify(setChatTitleUseCase).invoke(chatId, title)
        }

    @Test
    fun `test that setChatTitle does not crash when setChatTitleUseCase fails`() = runTest {
        val title = "New group name"
        whenever(setChatTitleUseCase(chatId, title)).thenThrow(RuntimeException())

        initializeViewModel()
        underTest.setChatTitle(chatId, title)

        verify(setChatTitleUseCase).invoke(chatId, title)
    }

    @Test
    fun `test that archiveChat archives the chat and broadcasts when the chat is not archived`() =
        runTest {
            val chatRoom = mock<ChatRoom> {
                on { chatId } doReturn chatId
                on { isArchived } doReturn false
                on { title } doReturn "Group"
                on { isGroup } doReturn true
                on { hasCustomTitle } doReturn true
            }
            whenever(getChatRoomUseCase(chatId)).thenReturn(chatRoom)
            initializeViewModel()
            underTest.setChatId(chatId)

            underTest.archiveChat()

            verify(archiveChatUseCase).invoke(chatId, true)
            verify(broadcastChatArchivedUseCase).invoke("Group")
            underTest.state.test {
                val result = awaitItem().archiveChatResult
                assertThat(result?.success).isTrue()
                assertThat(result?.isArchive).isTrue()
            }
        }

    @Test
    fun `test that archiveChat unarchives the chat without broadcasting when the chat is archived`() =
        runTest {
            val chatRoom = mock<ChatRoom> {
                on { chatId } doReturn chatId
                on { isArchived } doReturn true
                on { title } doReturn "Group"
                on { isGroup } doReturn true
                on { hasCustomTitle } doReturn true
            }
            whenever(getChatRoomUseCase(chatId)).thenReturn(chatRoom)
            initializeViewModel()
            underTest.setChatId(chatId)

            underTest.archiveChat()

            verify(archiveChatUseCase).invoke(chatId, false)
            verify(broadcastChatArchivedUseCase, never()).invoke(any())
            underTest.state.test {
                val result = awaitItem().archiveChatResult
                assertThat(result?.success).isTrue()
                assertThat(result?.isArchive).isFalse()
            }
        }

    @Test
    fun `test that archiveChat updates state with failure when archiveChatUseCase fails`() =
        runTest {
            val chatRoom = mock<ChatRoom> {
                on { chatId } doReturn chatId
                on { isArchived } doReturn false
                on { title } doReturn "Group"
                on { isGroup } doReturn true
                on { hasCustomTitle } doReturn true
            }
            whenever(getChatRoomUseCase(chatId)).thenReturn(chatRoom)
            whenever(archiveChatUseCase(chatId, true)).thenThrow(RuntimeException())
            initializeViewModel()
            underTest.setChatId(chatId)

            underTest.archiveChat()

            underTest.state.test {
                assertThat(awaitItem().archiveChatResult?.success).isFalse()
            }
        }

    @Test
    fun `test that updateChatPermissions invokes the use case with the mapped node id and permission`() =
        runTest {
            val handle = 456L

            initializeViewModel()
            underTest.updateChatPermissions(chatId, handle, ChatRoomPermission.Moderator)

            verify(updateChatPermissionsUseCase).invoke(
                chatId,
                NodeId(handle),
                ChatRoomPermission.Moderator
            )
        }

    @Test
    fun `test that removeParticipant updates state with success when the use case succeeds`() =
        runTest {
            val handle = 456L

            initializeViewModel()
            underTest.removeParticipant(chatId, handle)

            verify(removeParticipantFromChatUseCase).invoke(chatId, handle)
            underTest.state.test {
                assertThat(awaitItem().removeParticipantSuccess).isTrue()
            }
        }

    @Test
    fun `test that removeParticipant updates state with failure when the use case fails`() =
        runTest {
            val handle = 456L
            whenever(removeParticipantFromChatUseCase(chatId, handle)).thenThrow(RuntimeException())

            initializeViewModel()
            underTest.removeParticipant(chatId, handle)

            underTest.state.test {
                assertThat(awaitItem().removeParticipantSuccess).isFalse()
            }
        }

    companion object {
        private val testDispatcher = UnconfinedTestDispatcher()

        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension(testDispatcher)
    }
}

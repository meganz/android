package mega.privacy.android.feature.chat.room.composer

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatMessage
import mega.privacy.android.domain.entity.chat.ChatPendingChanges
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.ChatRoomChange
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.EnableGeolocationUseCase
import mega.privacy.android.domain.usecase.chat.GetChatMessageUseCase
import mega.privacy.android.domain.usecase.chat.IsGeolocationEnabledUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatPendingChangesUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomConnectedUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.RecordAudioUseCase
import mega.privacy.android.domain.usecase.chat.SetChatDraftMessageUseCase
import mega.privacy.android.domain.usecase.chat.SetUserTypingStatusUseCase
import mega.privacy.android.domain.usecase.chat.message.GetVoiceClipCacheFileUseCase
import mega.privacy.android.domain.usecase.chat.message.SendGiphyMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.SendLocationMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.SendTextMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.edit.EditLocationMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.edit.EditMessageUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFirstNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.DeleteFileUseCase
import mega.privacy.android.domain.usecase.transfers.paused.MonitorPausedTransfersUseCase
import mega.privacy.android.domain.usecase.transfers.paused.PauseTransfersQueueUseCase
import mega.privacy.android.feature.chat.components.composer.recorder.VoiceClipRecordEvent
import mega.privacy.android.feature.chat.room.composer.model.ChatComposerUiState
import mega.privacy.android.feature.chat.room.composer.model.EditingMessage
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import java.io.File
import java.util.Base64
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class ChatComposerViewModelTest {

    private lateinit var underTest: ChatComposerViewModel
    private lateinit var applicationScope: CoroutineScope
    private lateinit var chatRoomUpdates: MutableSharedFlow<ChatRoom>
    private lateinit var pendingChanges: MutableSharedFlow<ChatPendingChanges>
    private lateinit var pausedTransfers: MutableStateFlow<Boolean>
    private lateinit var isConnected: MutableStateFlow<Boolean>

    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val monitorChatRoomUpdatesUseCase = mock<MonitorChatRoomUpdatesUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val getParticipantFirstNameUseCase = mock<GetParticipantFirstNameUseCase>()
    private val monitorChatPendingChangesUseCase = mock<MonitorChatPendingChangesUseCase>()
    private val setChatDraftMessageUseCase = mock<SetChatDraftMessageUseCase>()
    private val getChatMessageUseCase = mock<GetChatMessageUseCase>()
    private val setUserTypingStatusUseCase = mock<SetUserTypingStatusUseCase>()
    private val sendTextMessageUseCase = mock<SendTextMessageUseCase>()
    private val editMessageUseCase = mock<EditMessageUseCase>()
    private val isGeolocationEnabledUseCase = mock<IsGeolocationEnabledUseCase>()
    private val enableGeolocationUseCase = mock<EnableGeolocationUseCase>()
    private val sendLocationMessageUseCase = mock<SendLocationMessageUseCase>()
    private val editLocationMessageUseCase = mock<EditLocationMessageUseCase>()
    private val sendGiphyMessageUseCase = mock<SendGiphyMessageUseCase>()
    private val getVoiceClipCacheFileUseCase = mock<GetVoiceClipCacheFileUseCase>()
    private val recordAudioUseCase = mock<RecordAudioUseCase>()
    private val deleteFileUseCase = mock<DeleteFileUseCase>()
    private val monitorPausedTransfersUseCase = mock<MonitorPausedTransfersUseCase>()
    private val pauseTransfersQueueUseCase = mock<PauseTransfersQueueUseCase>()
    private val monitorChatRoomConnectedUseCase = mock<MonitorChatRoomConnectedUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        chatRoomUpdates = MutableSharedFlow()
        pendingChanges = MutableSharedFlow(replay = 1)
        pausedTransfers = MutableStateFlow(false)
        isConnected = MutableStateFlow(true)
        stubChatRoom(chatRoom())
        monitorChatRoomUpdatesUseCase.stub { on { invoke(CHAT_ID) } doReturn chatRoomUpdates }
        getMyUserHandleUseCase.stub { onBlocking { invoke() } doReturn MY_HANDLE }
        monitorChatPendingChangesUseCase.stub { on { invoke(CHAT_ID) } doReturn pendingChanges }
        isGeolocationEnabledUseCase.stub { onBlocking { invoke() } doReturn false }
        monitorPausedTransfersUseCase.stub { on { invoke() } doReturn pausedTransfers }
        monitorChatRoomConnectedUseCase.stub { on { invoke(CHAT_ID) } doReturn isConnected }
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.OfflineModePhase1) } doReturn false
        }

        underTest = ChatComposerViewModel(
            getChatRoomUseCase = getChatRoomUseCase,
            monitorChatRoomUpdatesUseCase = monitorChatRoomUpdatesUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
            getParticipantFirstNameUseCase = getParticipantFirstNameUseCase,
            monitorChatPendingChangesUseCase = monitorChatPendingChangesUseCase,
            setChatDraftMessageUseCase = setChatDraftMessageUseCase,
            getChatMessageUseCase = getChatMessageUseCase,
            setUserTypingStatusUseCase = setUserTypingStatusUseCase,
            sendTextMessageUseCase = sendTextMessageUseCase,
            editMessageUseCase = editMessageUseCase,
            isGeolocationEnabledUseCase = isGeolocationEnabledUseCase,
            enableGeolocationUseCase = enableGeolocationUseCase,
            sendLocationMessageUseCase = sendLocationMessageUseCase,
            editLocationMessageUseCase = editLocationMessageUseCase,
            sendGiphyMessageUseCase = sendGiphyMessageUseCase,
            getVoiceClipCacheFileUseCase = getVoiceClipCacheFileUseCase,
            recordAudioUseCase = recordAudioUseCase,
            deleteFileUseCase = deleteFileUseCase,
            monitorPausedTransfersUseCase = monitorPausedTransfersUseCase,
            pauseTransfersQueueUseCase = pauseTransfersQueueUseCase,
            monitorChatRoomConnectedUseCase = monitorChatRoomConnectedUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            applicationScope = applicationScope,
            chatId = CHAT_ID,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
        reset(
            getChatRoomUseCase,
            monitorChatRoomUpdatesUseCase,
            getMyUserHandleUseCase,
            getParticipantFirstNameUseCase,
            monitorChatPendingChangesUseCase,
            setChatDraftMessageUseCase,
            getChatMessageUseCase,
            setUserTypingStatusUseCase,
            sendTextMessageUseCase,
            editMessageUseCase,
            isGeolocationEnabledUseCase,
            enableGeolocationUseCase,
            sendLocationMessageUseCase,
            editLocationMessageUseCase,
            sendGiphyMessageUseCase,
            getVoiceClipCacheFileUseCase,
            recordAudioUseCase,
            deleteFileUseCase,
            monitorPausedTransfersUseCase,
            pauseTransfersQueueUseCase,
            monitorChatRoomConnectedUseCase,
            getFeatureFlagValueUseCase,
        )
    }

    @Test
    fun `test that initial state is Loading`() = runTest {
        assertThat(underTest.uiState.value).isEqualTo(ChatComposerUiState.Loading)
    }

    @Test
    fun `test that state is Unavailable when the chat room cannot be resolved`() = runTest {
        getChatRoomUseCase.stub { onBlocking { invoke(CHAT_ID) } doThrow RuntimeException() }

        underTest.uiState.test {
            var item = awaitItem()
            while (item == ChatComposerUiState.Loading) item = awaitItem()
            assertThat(item).isEqualTo(ChatComposerUiState.Unavailable)
        }
    }

    @Test
    fun `test that state contains the chat room title and note to self flag`() = runTest {
        stubChatRoom(chatRoom(title = "Notes", isNoteToSelf = true))

        underTest.uiState.test {
            val actual = awaitDataState()
            assertThat(actual.title).isEqualTo("Notes")
            assertThat(actual.isNoteToSelf).isTrue()
        }
    }

    @ParameterizedTest(name = "permission {0}")
    @EnumSource(ChatRoomPermission::class)
    fun `test that canWrite is true only when the user is a standard member or a moderator`(
        permission: ChatRoomPermission,
    ) = runTest {
        stubChatRoom(chatRoom(ownPrivilege = permission))

        underTest.uiState.test {
            assertThat(awaitDataState().canWrite).isEqualTo(
                permission == ChatRoomPermission.Standard
                        || permission == ChatRoomPermission.Moderator
            )
        }
    }

    @Test
    fun `test that canWrite changes when the own privilege of the chat room changes`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().canWrite).isTrue()

            chatRoomUpdates.emit(chatRoom(ownPrivilege = ChatRoomPermission.ReadOnly))

            assertThat(awaitDataState { !it.canWrite }.canWrite).isFalse()
        }
    }

    @ParameterizedTest(name = "offline mode flag {0}, chat room connected {1}")
    @CsvSource("false,true,true", "false,false,true", "true,true,true", "true,false,false")
    fun `test that canWrite depends on the chat connection when the user has the permission to write`(
        isOfflineModeEnabled: Boolean,
        isChatRoomConnected: Boolean,
        expected: Boolean,
    ) = runTest {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.OfflineModePhase1) } doReturn isOfflineModeEnabled
        }
        isConnected.value = isChatRoomConnected

        underTest.uiState.test {
            assertThat(awaitDataState().canWrite).isEqualTo(expected)
        }
    }

    @Test
    fun `test that canWrite changes when the chat connection changes and the offline mode flag is on`() =
        runTest {
            getFeatureFlagValueUseCase.stub {
                onBlocking { invoke(ApiFeatures.OfflineModePhase1) } doReturn true
            }

            underTest.uiState.test {
                assertThat(awaitDataState().canWrite).isTrue()

                isConnected.value = false
                assertThat(awaitDataState { !it.canWrite }.canWrite).isFalse()

                isConnected.value = true
                assertThat(awaitDataState { it.canWrite }.canWrite).isTrue()
            }
        }

    @Test
    fun `test that canWrite is true when the offline mode flag fails to load and the chat room is not connected`() =
        runTest {
            getFeatureFlagValueUseCase.stub {
                onBlocking { invoke(ApiFeatures.OfflineModePhase1) } doThrow RuntimeException()
            }
            isConnected.value = false

            underTest.uiState.test {
                assertThat(awaitDataState().canWrite).isTrue()
            }
        }

    @Test
    fun `test that the saved draft is triggered as the text to apply`() = runTest {
        pendingChanges.emit(ChatPendingChanges(chatId = CHAT_ID, draftMessage = "draft"))

        underTest.uiState.test {
            val actual = awaitDataState { it.textToApplyEvent is StateEventWithContentTriggered }
            assertThat(actual.textToApplyEvent).isEqualTo(triggered("draft"))
        }
    }

    @Test
    fun `test that no text to apply is triggered when the saved draft is empty`() = runTest {
        pendingChanges.emit(ChatPendingChanges(chatId = CHAT_ID, draftMessage = ""))

        underTest.uiState.test {
            assertThat(awaitDataState().textToApplyEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
            expectNoEvents()
        }
    }

    @Test
    fun `test that the saved draft is not restored again when the screen collects the state again`() =
        runTest {
            pendingChanges.emit(ChatPendingChanges(chatId = CHAT_ID, draftMessage = "draft"))
            underTest.uiState.test {
                awaitDataState { it.textToApplyEvent is StateEventWithContentTriggered }
                underTest.onTextToApplyEventConsumed()
                awaitDataState { it.textToApplyEvent is StateEventWithContentConsumed }
            }

            advanceTimeBy(6.seconds)

            underTest.uiState.test {
                assertThat(awaitDataState().textToApplyEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
                expectNoEvents()
            }
        }

    @Test
    fun `test that the saved draft is not restored when the draft is saved before it loads`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onSaveDraft("newer")
                pendingChanges.emit(ChatPendingChanges(chatId = CHAT_ID, draftMessage = "newer"))

                expectNoEvents()
            }
        }

    @Test
    fun `test that editingMessage is set when the pending changes have an editable message`() =
        runTest {
            stubMessage(messageId = MESSAGE_ID, content = "old", isEditable = true)
            pendingChanges.emit(
                ChatPendingChanges(CHAT_ID, draftMessage = "new", editingMessageId = MESSAGE_ID)
            )

            underTest.uiState.test {
                val actual = awaitDataState { it.editingMessage != null }
                assertThat(actual.editingMessage).isEqualTo(EditingMessage(MESSAGE_ID, "old"))
            }
        }

    @Test
    fun `test that editingMessage is null when the message in the pending changes is not editable`() =
        runTest {
            stubMessage(messageId = MESSAGE_ID, content = "old", isEditable = false)
            pendingChanges.emit(
                ChatPendingChanges(CHAT_ID, draftMessage = "new", editingMessageId = MESSAGE_ID)
            )

            underTest.uiState.test {
                awaitDataState { it.textToApplyEvent is StateEventWithContentTriggered }
                verify(getChatMessageUseCase).invoke(CHAT_ID, MESSAGE_ID)
                assertThat(currentDataState().editingMessage).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onSendText sends a text message and stops the typing status when not editing`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onSendText("hello")

                verify(sendTextMessageUseCase).invoke(CHAT_ID, "hello")
                verify(setUserTypingStatusUseCase).invoke(false, CHAT_ID)
                verifyNoInteractions(editMessageUseCase)
            }
        }

    @Test
    fun `test that onSendText edits the message and clears the editing when editing`() = runTest {
        stubMessage(messageId = MESSAGE_ID, content = "old", isEditable = true)
        val editedMessage = mock<ChatMessage>()
        editMessageUseCase.stub {
            onBlocking { invoke(CHAT_ID, MESSAGE_ID, "new") } doReturn editedMessage
        }
        pendingChanges.emit(
            ChatPendingChanges(CHAT_ID, draftMessage = "new", editingMessageId = MESSAGE_ID)
        )

        underTest.uiState.test {
            awaitDataState { it.editingMessage != null }
            underTest.onSendText("new")

            verify(editMessageUseCase).invoke(CHAT_ID, MESSAGE_ID, "new")
            verify(setChatDraftMessageUseCase).invoke(CHAT_ID, "", null)
            verifyNoInteractions(sendTextMessageUseCase)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onSendText triggers messageCannotBeEditedEvent when the edit fails`() =
        runTest {
            stubMessage(messageId = MESSAGE_ID, content = "old", isEditable = true)
            editMessageUseCase.stub {
                onBlocking { invoke(CHAT_ID, MESSAGE_ID, "new") } doReturn null
            }
            pendingChanges.emit(
                ChatPendingChanges(CHAT_ID, draftMessage = "new", editingMessageId = MESSAGE_ID)
            )

            underTest.uiState.test {
                awaitDataState { it.editingMessage != null }
                underTest.onSendText("new")

                awaitDataState { it.messageCannotBeEditedEvent == triggered }
                underTest.onMessageCannotBeEditedEventConsumed()
                awaitDataState { it.messageCannotBeEditedEvent != triggered }
            }
        }

    @Test
    fun `test that onEditMessage saves the message as the one being edited and applies its content`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onEditMessage(MESSAGE_ID, "content")

                val actual = awaitDataState { it.textToApplyEvent is StateEventWithContentTriggered }
                assertThat(actual.textToApplyEvent).isEqualTo(triggered("content"))
                verify(setChatDraftMessageUseCase).invoke(CHAT_ID, "content", MESSAGE_ID)
            }
        }

    @Test
    fun `test that onEditMessage triggers messageCannotBeEditedEvent when the message has no content`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onEditMessage(MESSAGE_ID, null)

                awaitDataState { it.messageCannotBeEditedEvent == triggered }
                verify(setChatDraftMessageUseCase).invoke(CHAT_ID, "", null)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onCloseEditing clears the editing, the text field and the typing status`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onCloseEditing()

                val actual = awaitDataState { it.textToApplyEvent is StateEventWithContentTriggered }
                assertThat(actual.textToApplyEvent).isEqualTo(triggered(""))
                verify(setChatDraftMessageUseCase).invoke(CHAT_ID, "", null)
                verify(setUserTypingStatusUseCase).invoke(false, CHAT_ID)
            }
        }

    @Test
    fun `test that onSaveDraft saves the text with the message being edited`() = runTest {
        stubMessage(messageId = MESSAGE_ID, content = "old", isEditable = true)
        pendingChanges.emit(
            ChatPendingChanges(CHAT_ID, draftMessage = "new", editingMessageId = MESSAGE_ID)
        )

        underTest.uiState.test {
            awaitDataState { it.editingMessage != null }
            underTest.onSaveDraft("newer")

            verify(setChatDraftMessageUseCase).invoke(CHAT_ID, "newer", MESSAGE_ID)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onSaveDraft saves the text without a message when not editing`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onSaveDraft("draft")

            verify(setChatDraftMessageUseCase).invoke(CHAT_ID, "draft", null)
        }
    }

    @Test
    fun `test that onUserTyping sets the typing status`() = runTest {
        underTest.onUserTyping()

        verify(setUserTypingStatusUseCase).invoke(true, CHAT_ID)
    }

    @Test
    fun `test that usersTyping contains a participant that starts to type`() = runTest {
        getParticipantFirstNameUseCase.stub { onBlocking { invoke(PEER_HANDLE, true) } doReturn "Ann" }

        underTest.uiState.test {
            awaitDataState()
            chatRoomUpdates.emit(typingChatRoom(PEER_HANDLE, ChatRoomChange.UserTyping))

            assertThat(awaitDataState { it.usersTyping.isNotEmpty() }.usersTyping)
                .containsExactly("Ann")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that usersTyping removes a participant that stops to type`() = runTest {
        getParticipantFirstNameUseCase.stub { onBlocking { invoke(PEER_HANDLE, true) } doReturn "Ann" }

        underTest.uiState.test {
            awaitDataState()
            chatRoomUpdates.emit(typingChatRoom(PEER_HANDLE, ChatRoomChange.UserTyping))
            awaitDataState { it.usersTyping.isNotEmpty() }
            chatRoomUpdates.emit(typingChatRoom(PEER_HANDLE, ChatRoomChange.UserStopTyping))

            assertThat(awaitDataState { it.usersTyping.isEmpty() }.usersTyping).isEmpty()
        }
    }

    @Test
    fun `test that usersTyping removes a participant after the typing timeout`() = runTest {
        getParticipantFirstNameUseCase.stub { onBlocking { invoke(PEER_HANDLE, true) } doReturn "Ann" }

        underTest.uiState.test {
            awaitDataState()
            chatRoomUpdates.emit(typingChatRoom(PEER_HANDLE, ChatRoomChange.UserTyping))
            awaitDataState { it.usersTyping.isNotEmpty() }

            advanceTimeBy(6.seconds)

            assertThat(awaitDataState { it.usersTyping.isEmpty() }.usersTyping).isEmpty()
        }
    }

    @Test
    fun `test that usersTyping ignores the typing events of the user`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            chatRoomUpdates.emit(typingChatRoom(MY_HANDLE, ChatRoomChange.UserTyping))

            verify(getParticipantFirstNameUseCase, never()).invoke(any(), any())
            assertThat(currentDataState().usersTyping).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that isGeolocationEnabled is true after onEnableGeolocation succeeds`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().isGeolocationEnabled).isFalse()
            underTest.onEnableGeolocation()

            assertThat(awaitDataState { it.isGeolocationEnabled }.isGeolocationEnabled).isTrue()
            verify(enableGeolocationUseCase).invoke()
        }
    }

    @Test
    fun `test that isGeolocationEnabled stays false when onEnableGeolocation fails`() = runTest {
        enableGeolocationUseCase.stub { onBlocking { invoke() } doThrow RuntimeException() }

        underTest.uiState.test {
            awaitDataState()
            underTest.onEnableGeolocation()

            expectNoEvents()
        }
    }

    @Test
    fun `test that areTransfersPaused follows the paused transfers`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().areTransfersPaused).isFalse()
            pausedTransfers.value = true

            assertThat(awaitDataState { it.areTransfersPaused }.areTransfersPaused).isTrue()
        }
    }

    @Test
    fun `test that onResumeTransfers resumes the transfers queue`() = runTest {
        underTest.onResumeTransfers()

        verify(pauseTransfersQueueUseCase).invoke(false)
    }

    @Test
    fun `test that onSendLocation sends a location message when not editing`() = runTest {
        val snapshot = byteArrayOf(1, 2, 3)

        underTest.onSendLocation(1f, 2f, snapshot, null)

        verify(sendLocationMessageUseCase).invoke(
            chatId = CHAT_ID,
            longitude = 2f,
            latitude = 1f,
            image = Base64.getEncoder().encodeToString(snapshot),
        )
        verifyNoInteractions(editLocationMessageUseCase)
    }

    @Test
    fun `test that onSendLocation edits the location message when editing`() = runTest {
        val snapshot = byteArrayOf(1, 2, 3)
        val editedMessage = mock<ChatMessage>()
        editLocationMessageUseCase.stub {
            onBlocking { invoke(any(), any(), any(), any(), any()) } doReturn editedMessage
        }

        underTest.onSendLocation(1f, 2f, snapshot, MESSAGE_ID)

        verify(editLocationMessageUseCase).invoke(
            chatId = CHAT_ID,
            msgId = MESSAGE_ID,
            longitude = 2f,
            latitude = 1f,
            image = Base64.getEncoder().encodeToString(snapshot),
        )
        verifyNoInteractions(sendLocationMessageUseCase)
    }

    @Test
    fun `test that onSendLocation triggers messageCannotBeEditedEvent when the edit fails`() =
        runTest {
            editLocationMessageUseCase.stub {
                onBlocking { invoke(any(), any(), any(), any(), any()) } doReturn null
            }

            underTest.uiState.test {
                awaitDataState()
                underTest.onSendLocation(1f, 2f, byteArrayOf(1), MESSAGE_ID)

                awaitDataState { it.messageCannotBeEditedEvent == triggered }
            }
        }

    @Test
    fun `test that onSendGiphy sends the GIF`() = runTest {
        val giphy = Giphy(
            mp4Src = "mp4",
            webpSrc = "webp",
            title = "title",
            mp4Size = 10,
            webpSize = 20,
            width = 30,
            height = 40,
        )

        underTest.onSendGiphy(giphy)

        verify(sendGiphyMessageUseCase).invoke(
            chatId = CHAT_ID,
            srcMp4 = "mp4",
            srcWebp = "webp",
            sizeMp4 = 10L,
            sizeWebp = 20L,
            width = 30,
            height = 40,
            title = "title",
        )
    }

    @Test
    fun `test that the voice clip is recorded until it finishes and is then uploaded`() = runTest {
        val stopped = CompletableDeferred<Unit>()
        stubRecording(onStop = { stopped.complete(Unit) })

        underTest.uiState.test {
            awaitDataState()
            underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Start)
            verify(recordAudioUseCase).invoke(VOICE_CLIP_FILE)
            assertThat(stopped.isCompleted).isFalse()

            underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Finish)

            val actual = awaitDataState { it.transferEvent is StateEventWithContentTriggered }
            assertThat(stopped.isCompleted).isTrue()
            assertThat(actual.transferEvent).isEqualTo(
                triggered(TransferTriggerEvent.StartChatUpload.VoiceClip(CHAT_ID, VOICE_CLIP_FILE))
            )
            verify(deleteFileUseCase, never()).invoke(any())

            underTest.onTransferEventConsumed()
            awaitDataState { it.transferEvent is StateEventWithContentConsumed }
        }
    }

    @Test
    fun `test that the voice clip is deleted and not uploaded when the recording is cancelled`() =
        runTest {
            val stopped = CompletableDeferred<Unit>()
            stubRecording(onStop = { stopped.complete(Unit) })

            underTest.uiState.test {
                awaitDataState()
                underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Start)
                underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Cancel)

                assertThat(stopped.isCompleted).isTrue()
                verify(deleteFileUseCase).invoke(VOICE_CLIP_FILE.absolutePath)
                expectNoEvents()
            }
        }

    @Test
    fun `test that the voice clip recording continues when it is locked`() = runTest {
        val stopped = CompletableDeferred<Unit>()
        stubRecording(onStop = { stopped.complete(Unit) })

        underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Start)
        underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Lock)

        assertThat(stopped.isCompleted).isFalse()
    }

    @Test
    fun `test that the voice clip is deleted and not uploaded when the recording fails`() =
        runTest {
            getVoiceClipCacheFileUseCase.stub { on { invoke(any()) } doReturn VOICE_CLIP_FILE }
            recordAudioUseCase.stub {
                on { invoke(VOICE_CLIP_FILE) } doReturn flow { throw RuntimeException() }
            }

            underTest.uiState.test {
                awaitDataState()
                underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Start)
                verify(deleteFileUseCase).invoke(VOICE_CLIP_FILE.absolutePath)

                underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Finish)
                expectNoEvents()
            }
        }

    @Test
    fun `test that the voice clip is not recorded when the cache file is not available`() =
        runTest {
            getVoiceClipCacheFileUseCase.stub { on { invoke(any()) } doReturn null }

            underTest.onVoiceClipRecordEvent(VoiceClipRecordEvent.Start)

            verifyNoInteractions(recordAudioUseCase)
        }

    private fun stubChatRoom(chatRoom: ChatRoom) {
        getChatRoomUseCase.stub { onBlocking { invoke(CHAT_ID) } doReturn chatRoom }
    }

    private fun stubRecording(onStop: () -> Unit) {
        getVoiceClipCacheFileUseCase.stub { on { invoke(any()) } doReturn VOICE_CLIP_FILE }
        recordAudioUseCase.stub {
            on { invoke(VOICE_CLIP_FILE) } doReturn flow<Int> { awaitCancellation() }
                .onCompletion { onStop() }
        }
    }

    private fun stubMessage(messageId: Long, content: String?, isEditable: Boolean) {
        val message = mock<ChatMessage> {
            on { this.messageId } doReturn messageId
            on { this.content } doReturn content
            on { this.isEditable } doReturn isEditable
        }
        getChatMessageUseCase.stub {
            onBlocking { invoke(CHAT_ID, messageId) } doReturn message
        }
    }

    private suspend fun ReceiveTurbine<ChatComposerUiState>.awaitDataState(
        predicate: (ChatComposerUiState.Data) -> Boolean = { true },
    ): ChatComposerUiState.Data {
        var item = awaitItem()
        while (item !is ChatComposerUiState.Data || !predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private fun currentDataState() = underTest.uiState.value as ChatComposerUiState.Data

    private fun chatRoom(
        ownPrivilege: ChatRoomPermission = ChatRoomPermission.Standard,
        title: String = "Chat",
        isNoteToSelf: Boolean = false,
    ) = mock<ChatRoom> {
        on { this.chatId } doReturn CHAT_ID
        on { this.ownPrivilege } doReturn ownPrivilege
        on { this.title } doReturn title
        on { this.isNoteToSelf } doReturn isNoteToSelf
    }

    private fun typingChatRoom(userHandle: Long, change: ChatRoomChange) = mock<ChatRoom> {
        on { this.chatId } doReturn CHAT_ID
        on { this.ownPrivilege } doReturn ChatRoomPermission.Standard
        on { this.title } doReturn "Chat"
        on { this.userTyping } doReturn userHandle
        on { hasChanged(anyOrNull()) } doReturn false
        on { hasChanged(change) } doReturn true
    }

    private companion object {
        const val CHAT_ID = 1L
        const val MESSAGE_ID = 2L
        const val MY_HANDLE = 3L
        const val PEER_HANDLE = 4L
        val VOICE_CLIP_FILE = File("/cache/voiceclips/note_voice.m4a")
    }
}

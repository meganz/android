package mega.privacy.android.feature.chat.sharedfiles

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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.ZipFileTypeInfo
import mega.privacy.android.domain.entity.chat.ChatNodeHistoryFileEvent
import mega.privacy.android.domain.entity.chat.ChatNodeHistoryPage
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.messages.ForwardResult
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.entity.node.NodeNameCollisionWithActionResult
import mega.privacy.android.domain.entity.node.NodeNameCollisionsResult
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.node.chat.ChatFile
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.SignalChatPresenceActivity
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.chat.IsAnonymousModeUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.message.delete.RevokeAttachmentMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.forward.ForwardMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.nodehistory.LoadChatNodeHistoryPageUseCase
import mega.privacy.android.domain.usecase.chat.message.nodehistory.MonitorChatNodeHistoryUseCase
import mega.privacy.android.domain.usecase.favourites.IsAvailableOfflineUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.CheckChatNodesNameCollisionAndCopyUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetNodePreviewFileUseCase
import mega.privacy.android.domain.usecase.node.ResolveFileTypeInfoUseCase
import mega.privacy.android.domain.usecase.offline.RemoveOfflineNodeUseCase
import mega.privacy.android.feature.chat.files.mapper.ChatFileNavKeyMapper
import mega.privacy.android.feature.chat.files.mapper.ForwardMessagesResultMapper
import mega.privacy.android.feature.chat.files.model.ForwardMessagesResult
import mega.privacy.android.feature.chat.sharedfiles.mapper.SharedFileMessageMapper
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileMessage
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileOpening
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileSender
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesActionResult
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesAvailableActions
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState
import mega.privacy.android.navigation.destination.LegacyChatImageViewerNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class SharedFilesViewModelTest {

    private lateinit var underTest: SharedFilesViewModel
    private lateinit var applicationScope: CoroutineScope
    private lateinit var historyEvents: MutableSharedFlow<ChatNodeHistoryFileEvent>
    private lateinit var storageState: MutableStateFlow<StorageStateEvent>

    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val monitorChatRoomUpdatesUseCase = mock<MonitorChatRoomUpdatesUseCase>()
    private val monitorChatNodeHistoryUseCase = mock<MonitorChatNodeHistoryUseCase>()
    private val loadChatNodeHistoryPageUseCase = mock<LoadChatNodeHistoryPageUseCase>()
    private val sharedFileMessageMapper = mock<SharedFileMessageMapper>()
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val isAnonymousModeUseCase = mock<IsAnonymousModeUseCase>()
    private val monitorStorageStateEventUseCase = mock<MonitorStorageStateEventUseCase>()
    private val isAvailableOfflineUseCase = mock<IsAvailableOfflineUseCase>()
    private val removeOfflineNodeUseCase = mock<RemoveOfflineNodeUseCase>()
    private val checkChatNodesNameCollisionAndCopyUseCase =
        mock<CheckChatNodesNameCollisionAndCopyUseCase>()
    private val forwardMessagesUseCase = mock<ForwardMessagesUseCase>()
    private val revokeAttachmentMessageUseCase = mock<RevokeAttachmentMessageUseCase>()
    private val signalChatPresenceActivity = mock<SignalChatPresenceActivity>()
    private val getNodeContentUriUseCase = mock<GetNodeContentUriUseCase>()
    private val getNodePreviewFileUseCase = mock<GetNodePreviewFileUseCase>()
    private val resolveFileTypeInfoUseCase = mock<ResolveFileTypeInfoUseCase>()
    private val chatFileNavKeyMapper = mock<ChatFileNavKeyMapper>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val forwardMessagesResultMapper = mock<ForwardMessagesResultMapper>()

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        historyEvents = MutableSharedFlow()
        storageState = MutableStateFlow(storageEvent(StorageState.Green))
        stubChatRoom(chatRoom())
        monitorChatNodeHistoryUseCase.stub { on { invoke(CHAT_ID) } doReturn historyEvents }
        sharedFileMessageMapper.stub {
            on { invoke(any(), any()) } doSuspendableAnswer {
                item(it.getArgument<NodeAttachmentMessage>(0))
            }
        }
        monitorConnectivityUseCase.stub { on { invoke() } doReturn flowOf(true) }
        isAnonymousModeUseCase.stub { on { invoke() } doReturn false }
        monitorStorageStateEventUseCase.stub { on { invoke() } doReturn storageState }
        resolveFileTypeInfoUseCase.stub {
            onBlocking { invoke(any()) } doSuspendableAnswer {
                it.getArgument<TypedFileNode>(0).type
            }
        }

        underTest = SharedFilesViewModel(
            getChatRoomUseCase = getChatRoomUseCase,
            monitorChatRoomUpdatesUseCase = monitorChatRoomUpdatesUseCase,
            monitorChatNodeHistoryUseCase = monitorChatNodeHistoryUseCase,
            loadChatNodeHistoryPageUseCase = loadChatNodeHistoryPageUseCase,
            sharedFileMessageMapper = sharedFileMessageMapper,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            isAnonymousModeUseCase = isAnonymousModeUseCase,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            isAvailableOfflineUseCase = isAvailableOfflineUseCase,
            removeOfflineNodeUseCase = removeOfflineNodeUseCase,
            checkChatNodesNameCollisionAndCopyUseCase = checkChatNodesNameCollisionAndCopyUseCase,
            forwardMessagesUseCase = forwardMessagesUseCase,
            revokeAttachmentMessageUseCase = revokeAttachmentMessageUseCase,
            signalChatPresenceActivity = signalChatPresenceActivity,
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            getNodePreviewFileUseCase = getNodePreviewFileUseCase,
            resolveFileTypeInfoUseCase = resolveFileTypeInfoUseCase,
            chatFileNavKeyMapper = chatFileNavKeyMapper,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            forwardMessagesResultMapper = forwardMessagesResultMapper,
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
            monitorChatNodeHistoryUseCase,
            loadChatNodeHistoryPageUseCase,
            sharedFileMessageMapper,
            monitorConnectivityUseCase,
            isAnonymousModeUseCase,
            monitorStorageStateEventUseCase,
            isAvailableOfflineUseCase,
            removeOfflineNodeUseCase,
            checkChatNodesNameCollisionAndCopyUseCase,
            forwardMessagesUseCase,
            revokeAttachmentMessageUseCase,
            signalChatPresenceActivity,
            getNodeContentUriUseCase,
            getNodePreviewFileUseCase,
            resolveFileTypeInfoUseCase,
            chatFileNavKeyMapper,
            getFeatureFlagValueUseCase,
            forwardMessagesResultMapper,
        )
    }

    @Test
    fun `test that the initial state is Loading`() = runTest {
        assertThat(underTest.uiState.value).isEqualTo(SharedFilesUiState.Loading)
    }

    @Test
    fun `test that uiState emits Unavailable when the chat room does not exist`() = runTest {
        stubChatRoom(null)

        underTest.uiState.test {
            var state = awaitItem()
            while (state == SharedFilesUiState.Loading) state = awaitItem()
            assertThat(state).isEqualTo(SharedFilesUiState.Unavailable)
        }
        verifyNoInteractions(monitorChatNodeHistoryUseCase)
    }

    @Test
    fun `test that uiState stays Loading until the history is opened`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(SharedFilesUiState.Loading)
            expectNoEvents()
        }
        verifyNoInteractions(loadChatNodeHistoryPageUseCase)
    }

    @Test
    fun `test that the first page is loaded when the history is opened`() = runTest {
        val messages = listOf(message(3L), message(2L))
        stubPages(ChatNodeHistoryPage(messages, hasMore = true))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)

            val actual = awaitDataState()
            assertThat(actual.items.map { it.messageId }).containsExactly(3L, 2L).inOrder()
            assertThat(actual.hasMore).isTrue()
            assertThat(actual.isLoadingMore).isFalse()
        }
        verify(loadChatNodeHistoryPageUseCase).invoke(CHAT_ID, SharedFilesViewModel.PAGE_SIZE)
    }

    @Test
    fun `test that the first page is loaded once when the history is opened again`() = runTest {
        stubPages(ChatNodeHistoryPage(listOf(message(1L)), hasMore = true))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)

            awaitDataState()
            cancelAndIgnoreRemainingEvents()
        }
        verify(loadChatNodeHistoryPageUseCase, times(1)).invoke(any(), any())
    }

    @Test
    fun `test that loadMore appends the next page`() = runTest {
        stubPages(
            ChatNodeHistoryPage(listOf(message(5L), message(4L)), hasMore = true),
            ChatNodeHistoryPage(listOf(message(3L)), hasMore = false),
        )

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.loadMore()

            val actual = awaitDataState { !it.hasMore }
            assertThat(actual.items.map { it.messageId }).containsExactly(5L, 4L, 3L).inOrder()
        }
        verify(loadChatNodeHistoryPageUseCase, times(2)).invoke(CHAT_ID, SharedFilesViewModel.PAGE_SIZE)
    }

    @Test
    fun `test that loadMore does not load when there is no more history`() = runTest {
        stubPages(ChatNodeHistoryPage(listOf(message(1L)), hasMore = false))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.loadMore()
            cancelAndIgnoreRemainingEvents()
        }
        verify(loadChatNodeHistoryPageUseCase, times(1)).invoke(any(), any())
    }

    @Test
    fun `test that loadMore does not load while a page is loading`() = runTest {
        val secondPage = CompletableDeferred<ChatNodeHistoryPage>()
        var calls = 0
        loadChatNodeHistoryPageUseCase.stub {
            on { invoke(any(), any()) } doSuspendableAnswer {
                calls++
                if (calls == 1) {
                    ChatNodeHistoryPage(listOf(message(2L)), hasMore = true)
                } else {
                    secondPage.await()
                }
            }
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.loadMore()
            assertThat(awaitDataState { it.isLoadingMore }.isLoadingMore).isTrue()
            underTest.loadMore()
            secondPage.complete(ChatNodeHistoryPage(listOf(message(1L)), hasMore = false))

            val actual = awaitDataState { !it.isLoadingMore }
            assertThat(actual.items.map { it.messageId }).containsExactly(2L, 1L).inOrder()
        }
        verify(loadChatNodeHistoryPageUseCase, times(2)).invoke(any(), any())
    }

    @Test
    fun `test that loadMore does not load before the history is opened`() = runTest {
        underTest.uiState.test {
            underTest.loadMore()
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(loadChatNodeHistoryPageUseCase)
    }

    @Test
    fun `test that a failed page load keeps the loaded items`() = runTest {
        var calls = 0
        loadChatNodeHistoryPageUseCase.stub {
            on { invoke(any(), any()) } doSuspendableAnswer {
                calls++
                if (calls == 1) {
                    ChatNodeHistoryPage(listOf(message(2L)), hasMore = true)
                } else {
                    throw RuntimeException("boom")
                }
            }
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.loadMore()

            val actual = underTest.uiState.value as SharedFilesUiState.Data
            assertThat(actual.items.map { it.messageId }).containsExactly(2L)
            assertThat(actual.isLoadingMore).isFalse()
            assertThat(actual.hasMore).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        verify(loadChatNodeHistoryPageUseCase, times(2)).invoke(any(), any())
    }

    @Test
    fun `test that a failed first page load shows no items`() = runTest {
        loadChatNodeHistoryPageUseCase.stub {
            on { invoke(any(), any()) } doThrow RuntimeException("boom")
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)

            val actual = awaitDataState()
            assertThat(actual.items).isEmpty()
            assertThat(actual.isLoadingMore).isFalse()
        }
    }

    @Test
    fun `test that a received attachment is inserted newest first`() = runTest {
        stubPages(ChatNodeHistoryPage(listOf(message(2L, timestamp = 20L)), hasMore = true))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            historyEvents.emit(
                ChatNodeHistoryFileEvent.FileReceived(message(3L, timestamp = 30L))
            )

            val actual = awaitDataState { it.items.size == 2 }
            assertThat(actual.items.map { it.messageId }).containsExactly(3L, 2L).inOrder()
        }
    }

    @Test
    fun `test that a received attachment is placed by its timestamp`() = runTest {
        stubPages(
            ChatNodeHistoryPage(
                listOf(message(3L, timestamp = 30L), message(1L, timestamp = 10L)),
                hasMore = true,
            )
        )

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            historyEvents.emit(
                ChatNodeHistoryFileEvent.FileReceived(message(2L, timestamp = 20L))
            )

            val actual = awaitDataState { it.items.size == 3 }
            assertThat(actual.items.map { it.messageId }).containsExactly(3L, 2L, 1L).inOrder()
        }
    }

    @Test
    fun `test that a received attachment replaces the message with the same id`() = runTest {
        stubPages(ChatNodeHistoryPage(listOf(message(2L, timestamp = 20L)), hasMore = true))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            historyEvents.emit(
                ChatNodeHistoryFileEvent.FileReceived(
                    message(2L, timestamp = 20L, isDeletable = false)
                )
            )

            val actual = awaitDataState { it.items.none { item -> item.isDeletable } }
            assertThat(actual.items.map { it.messageId }).containsExactly(2L)
        }
    }

    @Test
    fun `test that a deleted attachment is removed by its message id`() = runTest {
        stubPages(ChatNodeHistoryPage(listOf(message(2L), message(1L)), hasMore = true))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            historyEvents.emit(ChatNodeHistoryFileEvent.FileDeleted(2L))

            val actual = awaitDataState { it.items.size == 1 }
            assertThat(actual.items.map { it.messageId }).containsExactly(1L)
        }
    }

    @Test
    fun `test that a truncated history clears every item`() = runTest {
        stubPages(ChatNodeHistoryPage(listOf(message(2L), message(1L)), hasMore = true))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryTruncated(2L))

            val actual = awaitDataState { it.items.isEmpty() }
            assertThat(actual.hasMore).isFalse()
        }
    }

    @Test
    fun `test that the history stays open after the screen stops collecting`() = runTest {
        var isHistoryClosed = false
        monitorChatNodeHistoryUseCase.stub {
            on { invoke(CHAT_ID) } doReturn historyEvents.onCompletion { isHistoryClosed = true }
        }
        stubPages(ChatNodeHistoryPage(listOf(message(1L)), hasMore = true))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()
        }
        advanceTimeBy(10_000)

        assertThat(isHistoryClosed).isFalse()
        underTest.uiState.test {
            val actual = awaitDataState()
            assertThat(actual.items.map { it.messageId }).containsExactly(1L)
        }
        verify(monitorChatNodeHistoryUseCase, times(1)).invoke(CHAT_ID)
        verify(loadChatNodeHistoryPageUseCase, times(1)).invoke(any(), any())
    }

    @Test
    fun `test that every action is available in a writable chat while online`() = runTest {
        assertThat(loadedState().availableActions).isEqualTo(
            SharedFilesAvailableActions(
                canDownload = true,
                canSaveOffline = true,
                canImport = true,
                canForward = true,
                canDelete = true,
            )
        )
    }

    @Test
    fun `test that only delete is available when offline`() = runTest {
        monitorConnectivityUseCase.stub { on { invoke() } doReturn flowOf(false) }

        assertThat(loadedState().availableActions).isEqualTo(
            SharedFilesAvailableActions(
                canDownload = false,
                canSaveOffline = false,
                canImport = false,
                canForward = false,
                canDelete = true,
            )
        )
    }

    @Test
    fun `test that import forward and offline are not available in anonymous mode`() = runTest {
        isAnonymousModeUseCase.stub { on { invoke() } doReturn true }

        assertThat(loadedState().availableActions).isEqualTo(
            SharedFilesAvailableActions(
                canDownload = true,
                canSaveOffline = false,
                canImport = false,
                canForward = false,
                canDelete = true,
            )
        )
    }

    @Test
    fun `test that no action is available when the chat is read only`() = runTest {
        stubChatRoom(chatRoom(ownPrivilege = ChatRoomPermission.ReadOnly))

        assertThat(loadedState().availableActions).isEqualTo(NO_ACTIONS)
    }

    @Test
    fun `test that no action is available when the user was removed from the chat`() = runTest {
        stubChatRoom(chatRoom(ownPrivilege = ChatRoomPermission.Removed))

        assertThat(loadedState().availableActions).isEqualTo(NO_ACTIONS)
    }

    @Test
    fun `test that actions stay available when previewing a read only chat`() = runTest {
        stubChatRoom(chatRoom(ownPrivilege = ChatRoomPermission.ReadOnly, isPreview = true))

        assertThat(loadedState().availableActions.canDownload).isTrue()
    }

    @Test
    fun `test that available actions follow privilege changes of the chat`() = runTest {
        monitorChatRoomUpdatesUseCase.stub {
            on { invoke(CHAT_ID) } doReturn flow {
                emit(chatRoom(ownPrivilege = ChatRoomPermission.Removed))
            }
        }
        stubPages(ChatNodeHistoryPage(listOf(message(1L)), hasMore = true))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            val actual = awaitDataState { it.availableActions == NO_ACTIONS }
            assertThat(actual.availableActions).isEqualTo(NO_ACTIONS)
        }
    }

    @Test
    fun `test that onDownload emits a download of the file of each message`() = runTest {
        val file2 = chatFile(2L)
        val file1 = chatFile(1L)
        stubPages(
            ChatNodeHistoryPage(
                listOf(message(2L), message(1L), message(0L)),
                hasMore = true,
            )
        )
        stubFiles(mapOf(2L to file2, 1L to file1))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onDownload(listOf(2L, 1L))

            val event = awaitDataState { it.transferEvent is StateEventWithContentTriggered }
                .transferEvent as StateEventWithContentTriggered
            assertThat(event.content).isEqualTo(
                TransferTriggerEvent.StartDownloadNode(
                    nodes = listOf(file2, file1),
                    withStartMessage = true,
                )
            )
        }
    }

    @Test
    fun `test that onDownload emits the paywall event when the storage is over quota`() =
        runTest {
            stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
            stubFiles(mapOf(2L to chatFile(2L)))
            storageState.value = storageEvent(StorageState.PayWall)

            underTest.uiState.test {
                historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
                awaitDataState()

                underTest.onDownload(listOf(2L))

                val actual = awaitDataState { it.paywallEvent == triggered }
                assertThat(actual.transferEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    @Test
    fun `test that onSaveOffline emits an offline download when the file is not offline`() =
        runTest {
            val file = chatFile(2L)
            stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
            stubFiles(mapOf(2L to file))
            isAvailableOfflineUseCase.stub { on { invoke(file) } doReturn false }

            underTest.uiState.test {
                historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
                awaitDataState()

                underTest.onSaveOffline(messageId = 2L)

                val event = awaitDataState { it.transferEvent is StateEventWithContentTriggered }
                    .transferEvent as StateEventWithContentTriggered
                assertThat(event.content).isEqualTo(
                    TransferTriggerEvent.StartDownloadForOffline(
                        node = file,
                        withStartMessage = true,
                    )
                )
            }
        }

    @Test
    fun `test that onSaveOffline reports the file is already offline`() = runTest {
        val file = chatFile(2L)
        stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
        stubFiles(mapOf(2L to file))
        isAvailableOfflineUseCase.stub { on { invoke(file) } doReturn true }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onSaveOffline(messageId = 2L)

            assertThat(awaitActionResult())
                .isEqualTo(SharedFilesActionResult.AlreadyAvailableOffline)
        }
    }

    @Test
    fun `test that onSaveOffline emits the paywall event when the storage is over quota`() =
        runTest {
            stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
            stubFiles(mapOf(2L to chatFile(2L)))
            storageState.value = storageEvent(StorageState.PayWall)

            underTest.uiState.test {
                historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
                awaitDataState()

                underTest.onSaveOffline(messageId = 2L)

                awaitDataState { it.paywallEvent == triggered }
            }
            verifyNoInteractions(isAvailableOfflineUseCase)
        }

    @Test
    fun `test that onRemoveOffline removes the file from offline`() = runTest {
        val file = chatFile(2L)
        stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
        stubFiles(mapOf(2L to file))

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onRemoveOffline(messageId = 2L)
            cancelAndIgnoreRemainingEvents()
        }
        verify(removeOfflineNodeUseCase).invoke(file.id)
    }

    @Test
    fun `test that onImport copies the messages and reports the result`() = runTest {
        val copyResult = mock<MoveRequestResult.Copy>()
        checkChatNodesNameCollisionAndCopyUseCase.stub {
            on { invoke(CHAT_ID, listOf(2L, 1L), TARGET_FOLDER) } doReturn
                    NodeNameCollisionWithActionResult(
                        collisionResult = collisionResult(emptyMap()),
                        moveRequestResult = copyResult,
                    )
        }

        underTest.uiState.test {
            openHistory()
            underTest.onImport(listOf(2L, 1L), TARGET_FOLDER)

            assertThat(awaitActionResult()).isEqualTo(SharedFilesActionResult.Imported(copyResult))
        }
    }

    @Test
    fun `test that onImport reports the name collisions`() = runTest {
        val collision = mock<NodeNameCollision.Chat>()
        checkChatNodesNameCollisionAndCopyUseCase.stub {
            on { invoke(any(), any(), any()) } doReturn
                    NodeNameCollisionWithActionResult(
                        collisionResult = collisionResult(mapOf(10L to collision)),
                        moveRequestResult = null,
                    )
        }

        underTest.uiState.test {
            openHistory()
            underTest.onImport(listOf(2L), TARGET_FOLDER)

            val event = awaitState {
                it is SharedFilesUiState.Data &&
                        it.nameCollisionEvent is StateEventWithContentTriggered
            } as SharedFilesUiState.Data
            assertThat((event.nameCollisionEvent as StateEventWithContentTriggered).content)
                .containsExactly(collision)
        }
    }

    @Test
    fun `test that onImport reports a failure`() = runTest {
        checkChatNodesNameCollisionAndCopyUseCase.stub {
            on { invoke(any(), any(), any()) } doThrow RuntimeException("boom")
        }

        underTest.uiState.test {
            openHistory()
            underTest.onImport(listOf(2L), TARGET_FOLDER)

            assertThat(awaitActionResult()).isEqualTo(SharedFilesActionResult.ImportFailed)
        }
    }

    @Test
    fun `test that onImport emits the paywall event when the storage is over quota`() = runTest {
        storageState.value = storageEvent(StorageState.PayWall)

        underTest.uiState.test {
            openHistory()
            underTest.onImport(listOf(2L), TARGET_FOLDER)

            awaitDataState { it.paywallEvent == triggered }
        }
        verifyNoInteractions(checkChatNodesNameCollisionAndCopyUseCase)
    }

    @Test
    fun `test that onForward forwards the messages and reports the result`() = runTest {
        val results = listOf(ForwardResult.Success(TARGET_CHAT))
        val newer = message(2L)
        val older = message(1L)
        stubPages(ChatNodeHistoryPage(listOf(newer, message(3L), older), hasMore = true))
        val expected = ForwardMessagesResult.AllSucceeded(TARGET_CHAT, 2)
        forwardMessagesUseCase.stub {
            on { invoke(any(), anyOrNull(), anyOrNull()) } doReturn results
        }
        forwardMessagesResultMapper.stub { on { invoke(results, 2) } doReturn expected }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onForward(listOf(1L, 2L), listOf(TARGET_CHAT), listOf(TARGET_CONTACT))

            assertThat(awaitActionResult()).isEqualTo(SharedFilesActionResult.Forwarded(expected))
        }
        verify(forwardMessagesUseCase).invoke(
            listOf(newer, older),
            listOf(TARGET_CHAT),
            listOf(TARGET_CONTACT),
        )
    }

    @Test
    fun `test that onForward reports a failure`() = runTest {
        forwardMessagesUseCase.stub {
            on { invoke(any(), anyOrNull(), anyOrNull()) } doThrow RuntimeException("boom")
        }

        underTest.uiState.test {
            openHistory()
            underTest.onForward(listOf(2L), listOf(TARGET_CHAT), null)

            assertThat(awaitActionResult()).isEqualTo(SharedFilesActionResult.ForwardFailed)
        }
    }

    @Test
    fun `test that onForward does not forward when no message is loaded`() = runTest {
        underTest.uiState.test {
            openHistory()
            underTest.onForward(listOf(99L), listOf(TARGET_CHAT), null)
            cancelAndIgnoreRemainingEvents()
        }
        verifyNoInteractions(forwardMessagesUseCase)
    }

    @Test
    fun `test that onForward emits the paywall event when the storage is over quota`() = runTest {
        storageState.value = storageEvent(StorageState.PayWall)

        underTest.uiState.test {
            openHistory()
            underTest.onForward(listOf(2L), listOf(TARGET_CHAT), null)

            awaitDataState { it.paywallEvent == triggered }
        }
        verifyNoInteractions(forwardMessagesUseCase)
    }

    @Test
    fun `test that onDelete revokes each own deletable message`() = runTest {
        stubPages(
            ChatNodeHistoryPage(
                listOf(
                    message(3L),
                    message(2L, userHandle = OTHER_HANDLE),
                    message(1L, isDeletable = false),
                ),
                hasMore = true,
            )
        )

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onDelete(listOf(3L, 2L, 1L))
            cancelAndIgnoreRemainingEvents()
        }
        verify(revokeAttachmentMessageUseCase).invoke(CHAT_ID, 3L)
        verify(revokeAttachmentMessageUseCase, never()).invoke(CHAT_ID, 2L)
        verify(revokeAttachmentMessageUseCase, never()).invoke(CHAT_ID, 1L)
    }

    @Test
    fun `test that onDelete reports a failure and still revokes the other messages`() = runTest {
        stubPages(ChatNodeHistoryPage(listOf(message(2L), message(1L)), hasMore = true))
        revokeAttachmentMessageUseCase.stub {
            on { invoke(CHAT_ID, 2L) } doThrow RuntimeException("boom")
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onDelete(listOf(2L, 1L))

            assertThat(awaitActionResult()).isEqualTo(SharedFilesActionResult.DeleteFailed)
        }
        verify(revokeAttachmentMessageUseCase).invoke(CHAT_ID, 1L)
    }

    @Test
    fun `test that onOpenFile opens the viewer that the mapper finds`() = runTest {
        val message = message(2L)
        val content = NodeContentUri.RemoteContentUri("http://127.0.0.1/file", false)
        val file = typedFile(2L, PdfFileTypeInfo)
        val viewer = LegacyTextEditorNavKey(chatId = CHAT_ID, messageId = 2L)
        stubPages(ChatNodeHistoryPage(listOf(message), hasMore = true))
        stubFiles(mapOf(2L to file))
        getNodeContentUriUseCase.stub { onBlocking { invoke(file) } doReturn content }
        chatFileNavKeyMapper.stub {
            on { invoke(message, FileNodeContent.Pdf(content), false) } doReturn viewer
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onOpenFile(2L)

            assertThat(awaitOpenFile()).isEqualTo(SharedFileOpening.Viewer(viewer))
        }
    }

    @Test
    fun `test that onOpenFile emits Viewer when the resolved type of an unmapped file has a viewer`() =
        runTest {
            val message = message(2L)
            val content = NodeContentUri.RemoteContentUri("http://127.0.0.1/file", false)
            val file = typedFile(2L, UnMappedFileTypeInfo(""))
            val viewer = LegacyTextEditorNavKey(chatId = CHAT_ID, messageId = 2L)
            stubPages(ChatNodeHistoryPage(listOf(message), hasMore = true))
            stubFiles(mapOf(2L to file))
            resolveFileTypeInfoUseCase.stub {
                onBlocking { invoke(file) } doReturn PdfFileTypeInfo
            }
            getNodeContentUriUseCase.stub { onBlocking { invoke(file) } doReturn content }
            chatFileNavKeyMapper.stub {
                on { invoke(message, FileNodeContent.Pdf(content), false) } doReturn viewer
            }

            underTest.uiState.test {
                historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
                awaitDataState()

                underTest.onOpenFile(2L)

                assertThat(awaitOpenFile()).isEqualTo(SharedFileOpening.Viewer(viewer))
            }
        }

    @Test
    fun `test that onOpenFile emits Options when the resolved type of an unmapped file is unmapped`() =
        runTest {
            val type = UnMappedFileTypeInfo("")
            val file = typedFile(2L, type)
            stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
            stubFiles(mapOf(2L to file))
            resolveFileTypeInfoUseCase.stub { onBlocking { invoke(file) } doReturn type }

            underTest.uiState.test {
                historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
                awaitDataState()

                underTest.onOpenFile(2L)

                assertThat(awaitOpenFile()).isEqualTo(SharedFileOpening.Options(2L))
            }
            verify(chatFileNavKeyMapper).invoke(
                any(),
                argThat { this is FileNodeContent.Other && localFile == null },
                eq(false),
            )
        }

    @Test
    fun `test that onOpenFile opens an image with the ids of the loaded messages`() = runTest {
        val message = message(2L)
        val viewer = LegacyChatImageViewerNavKey(
            chatId = CHAT_ID,
            nodeHandle = 2L,
            messageIds = listOf(3L, 2L),
        )
        stubPages(ChatNodeHistoryPage(listOf(message(3L), message), hasMore = true))
        stubFiles(mapOf(2L to typedFile(2L, StaticImageFileTypeInfo("image/jpeg", "jpg"))))
        chatFileNavKeyMapper.stub {
            on {
                invoke(message, FileNodeContent.ImageForChat(listOf(3L, 2L)), false)
            } doReturn viewer
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onOpenFile(2L)

            assertThat(awaitOpenFile()).isEqualTo(SharedFileOpening.Viewer(viewer))
        }
    }

    @Test
    fun `test that onOpenFile shows the options when the content cannot be read`() = runTest {
        val file = typedFile(2L, PdfFileTypeInfo)
        stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
        stubFiles(mapOf(2L to file))
        getNodeContentUriUseCase.stub { onBlocking { invoke(file) } doThrow RuntimeException() }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onOpenFile(2L)

            assertThat(awaitOpenFile()).isEqualTo(SharedFileOpening.Options(2L))
        }
        verifyNoInteractions(chatFileNavKeyMapper)
    }

    @Test
    fun `test that onOpenFile opens a text file only up to the maximum size`() = runTest {
        val textType = TextFileTypeInfo("text/plain", "txt")
        val maxSize = TextFileTypeInfo.MAX_SIZE_OPENABLE_TEXT_FILE.toLong()
        stubPages(ChatNodeHistoryPage(listOf(message(2L), message(1L)), hasMore = true))
        stubFiles(
            mapOf(
                2L to typedFile(2L, textType, maxSize),
                1L to typedFile(1L, textType, maxSize + 1),
            )
        )
        val contents = mutableListOf<FileNodeContent>()
        chatFileNavKeyMapper.stub {
            on { invoke(any(), any(), any()) } doAnswer {
                contents.add(it.getArgument(1))
                null
            }
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onOpenFile(2L)
            awaitOpenFile()
            underTest.onOpenFileEventConsumed()
            awaitDataState { it.openFileEvent is StateEventWithContentConsumed }
            underTest.onOpenFile(1L)
            awaitOpenFile()
        }
        assertThat(contents.first()).isEqualTo(FileNodeContent.TextContent)
        assertThat(contents.last()).isInstanceOf(FileNodeContent.Other::class.java)
        assertThat((contents.last() as FileNodeContent.Other).localFile).isNull()
    }

    @Test
    fun `test that onOpenFile opens a zip file only when it is on the device`() = runTest {
        val zip = File("/cache/archive.zip")
        val file = typedFile(2L, ZipFileTypeInfo("application/zip", "zip"))
        stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
        stubFiles(mapOf(2L to file))
        getNodePreviewFileUseCase.stub { onBlocking { invoke(file) } doReturn zip }
        val contents = mutableListOf<FileNodeContent>()
        chatFileNavKeyMapper.stub {
            on { invoke(any(), any(), any()) } doAnswer {
                contents.add(it.getArgument(1))
                null
            }
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onOpenFile(2L)
            awaitOpenFile()
        }
        assertThat((contents.single() as FileNodeContent.LocalZipFile).localFile).isEqualTo(zip)
    }

    @ParameterizedTest(name = "revamp flag {0}")
    @ValueSource(booleans = [true, false])
    fun `test that onOpenFile opens a zip file in the browser that the revamp flag selects`(
        isRevampEnabled: Boolean,
    ) = runTest {
        val message = message(2L)
        val file = typedFile(2L, ZipFileTypeInfo("application/zip", "zip"))
        stubPages(ChatNodeHistoryPage(listOf(message), hasMore = true))
        stubFiles(mapOf(2L to file))
        getNodePreviewFileUseCase.stub {
            onBlocking { invoke(file) } doReturn File("/cache/archive.zip")
        }
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.ZipBrowserRevamp) } doReturn isRevampEnabled
        }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()

            underTest.onOpenFile(2L)
            awaitOpenFile()
        }
        verify(chatFileNavKeyMapper).invoke(eq(message), any(), eq(isRevampEnabled))
    }

    @Test
    fun `test that onOpenFile opens a zip file in the legacy browser when the flag read fails`() =
        runTest {
            val message = message(2L)
            val file = typedFile(2L, ZipFileTypeInfo("application/zip", "zip"))
            stubPages(ChatNodeHistoryPage(listOf(message), hasMore = true))
            stubFiles(mapOf(2L to file))
            getNodePreviewFileUseCase.stub {
                onBlocking { invoke(file) } doReturn File("/cache/archive.zip")
            }
            getFeatureFlagValueUseCase.stub {
                onBlocking { invoke(ApiFeatures.ZipBrowserRevamp) } doThrow RuntimeException()
            }

            underTest.uiState.test {
                historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
                awaitDataState()

                underTest.onOpenFile(2L)
                awaitOpenFile()
            }
            verify(chatFileNavKeyMapper).invoke(eq(message), any(), eq(false))
        }

    @Test
    fun `test that onOpenFile does not read the zip browser flag for a file that is not a zip`() =
        runTest {
            val file = typedFile(2L, PdfFileTypeInfo)
            stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
            stubFiles(mapOf(2L to file))
            getNodeContentUriUseCase.stub {
                onBlocking { invoke(file) } doReturn
                        NodeContentUri.RemoteContentUri("http://127.0.0.1/file", false)
            }

            underTest.uiState.test {
                historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
                awaitDataState()

                underTest.onOpenFile(2L)
                awaitOpenFile()
            }
            verifyNoInteractions(getFeatureFlagValueUseCase)
        }

    @Test
    fun `test that onUserInteraction signals the chat presence`() = runTest {
        underTest.onUserInteraction()

        verify(signalChatPresenceActivity).invoke()
    }

    @Test
    fun `test that consuming the events resets them`() = runTest {
        stubPages(ChatNodeHistoryPage(listOf(message(2L)), hasMore = true))
        stubFiles(mapOf(2L to chatFile(2L)))
        isAvailableOfflineUseCase.stub { on { invoke(any()) } doReturn true }

        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            awaitDataState()
            underTest.onDownload(listOf(2L))
            underTest.onSaveOffline(2L)
            awaitDataState {
                it.transferEvent is StateEventWithContentTriggered &&
                        it.actionResultEvent is StateEventWithContentTriggered
            }

            underTest.onTransferEventConsumed()
            underTest.onActionResultEventConsumed()

            awaitDataState {
                it.transferEvent is StateEventWithContentConsumed &&
                        it.actionResultEvent is StateEventWithContentConsumed
            }
        }
    }

    private suspend fun loadedState(): SharedFilesUiState.Data {
        stubPages(ChatNodeHistoryPage(listOf(message(1L)), hasMore = true))
        var state: SharedFilesUiState.Data? = null
        underTest.uiState.test {
            historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
            state = awaitDataState()
        }
        return requireNotNull(state)
    }

    private suspend fun ReceiveTurbine<SharedFilesUiState>.openHistory() {
        stubPages(ChatNodeHistoryPage(listOf(message(2L), message(1L)), hasMore = true))
        historyEvents.emit(ChatNodeHistoryFileEvent.HistoryOpened)
        awaitDataState()
    }

    private suspend fun ReceiveTurbine<SharedFilesUiState>.awaitDataState(
        predicate: (SharedFilesUiState.Data) -> Boolean = { true },
    ): SharedFilesUiState.Data =
        awaitState { it is SharedFilesUiState.Data && predicate(it) } as SharedFilesUiState.Data

    private suspend fun ReceiveTurbine<SharedFilesUiState>.awaitState(
        predicate: (SharedFilesUiState) -> Boolean,
    ): SharedFilesUiState {
        var item = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private suspend fun ReceiveTurbine<SharedFilesUiState>.awaitOpenFile(): SharedFileOpening {
        val state = awaitDataState { it.openFileEvent is StateEventWithContentTriggered }
        return (state.openFileEvent as StateEventWithContentTriggered).content
    }

    private suspend fun ReceiveTurbine<SharedFilesUiState>.awaitActionResult(): SharedFilesActionResult {
        val state = awaitState {
            it is SharedFilesUiState.Data &&
                    it.actionResultEvent is StateEventWithContentTriggered
        } as SharedFilesUiState.Data
        return (state.actionResultEvent as StateEventWithContentTriggered).content
    }

    private fun stubChatRoom(chatRoom: ChatRoom?) {
        getChatRoomUseCase.stub { on { invoke(CHAT_ID) } doReturn chatRoom }
        monitorChatRoomUpdatesUseCase.stub {
            on { invoke(CHAT_ID) } doReturn flow { awaitCancellation() }
        }
    }

    private fun stubPages(vararg pages: ChatNodeHistoryPage) {
        val remaining = pages.toMutableList()
        loadChatNodeHistoryPageUseCase.stub {
            on { invoke(any(), any()) } doSuspendableAnswer {
                remaining.removeFirstOrNull() ?: ChatNodeHistoryPage(emptyList(), hasMore = false)
            }
        }
    }

    private fun stubFiles(fileByMessage: Map<Long, ChatFile>) {
        sharedFileMessageMapper.stub {
            on { invoke(any(), any()) } doSuspendableAnswer {
                val message = it.getArgument<NodeAttachmentMessage>(0)
                item(message, fileByMessage[message.msgId] ?: chatFile(message.msgId))
            }
        }
    }

    private fun item(message: NodeAttachmentMessage, file: ChatFile = chatFile(message.msgId)) =
        SharedFileMessage(
            messageId = message.msgId,
            sender = if (message.isMine) SharedFileSender.Me else SharedFileSender.Participant(null),
            timestamp = message.time,
            isDeletable = message.isDeletable,
            file = file,
        )

    private fun message(
        messageId: Long,
        timestamp: Long = messageId,
        userHandle: Long = MY_HANDLE,
        isDeletable: Boolean = true,
    ) = mock<NodeAttachmentMessage> {
        on { this.msgId } doReturn messageId
        on { this.time } doReturn timestamp
        on { this.userHandle } doReturn userHandle
        on { this.isMine } doReturn (userHandle == MY_HANDLE)
        on { this.isDeletable } doReturn isDeletable
    }

    private fun chatFile(messageId: Long) = mock<ChatDefaultFile> {
        on { this.id } doReturn NodeId(messageId * 100)
        on { this.messageId } doReturn messageId
        on { this.chatId } doReturn CHAT_ID
        on { this.name } doReturn "file$messageId"
    }

    private fun typedFile(messageId: Long, type: FileTypeInfo, size: Long = 1L) =
        mock<ChatDefaultFile> {
            on { this.id } doReturn NodeId(messageId * 100)
            on { this.messageId } doReturn messageId
            on { this.chatId } doReturn CHAT_ID
            on { this.name } doReturn "file$messageId"
            on { this.type } doReturn type
            on { this.size } doReturn size
        }

    private fun chatRoom(
        ownPrivilege: ChatRoomPermission = ChatRoomPermission.Standard,
        isPreview: Boolean = false,
    ) = mock<ChatRoom> {
        on { this.chatId } doReturn CHAT_ID
        on { this.ownPrivilege } doReturn ownPrivilege
        on { this.isPreview } doReturn isPreview
        on { this.isGroup } doReturn true
        on { this.title } doReturn "Chat"
    }

    private fun storageEvent(state: StorageState) = StorageStateEvent(
        handle = 1L,
        storageState = state,
    )

    private fun collisionResult(conflicts: Map<Long, NodeNameCollision>) =
        NodeNameCollisionsResult(
            noConflictNodes = emptyMap(),
            conflictNodes = conflicts,
            type = NodeNameCollisionType.COPY,
        )

    companion object {
        private const val CHAT_ID = 100L
        private const val MY_HANDLE = 200L
        private const val OTHER_HANDLE = 300L
        private const val TARGET_CHAT = 400L
        private const val TARGET_CONTACT = 500L
        private val TARGET_FOLDER = NodeId(600L)
        private val NO_ACTIONS = SharedFilesAvailableActions(
            canDownload = false,
            canSaveOffline = false,
            canImport = false,
            canForward = false,
            canDelete = false,
        )
    }
}

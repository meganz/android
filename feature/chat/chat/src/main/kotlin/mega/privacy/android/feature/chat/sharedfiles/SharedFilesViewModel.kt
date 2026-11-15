package mega.privacy.android.feature.chat.sharedfiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.ZipFileTypeInfo
import mega.privacy.android.domain.entity.chat.ChatNodeHistoryFileEvent
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.chat.ChatFile
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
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
import mega.privacy.android.feature.chat.runCatchingCancellable
import mega.privacy.android.feature.chat.sharedfiles.mapper.SharedFileMessageMapper
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileMessage
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileOpening
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesActionResult
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesAvailableActions
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState
import timber.log.Timber

/**
 * Drives the chat shared files screen: pages through the attachment messages of a chat, keeps
 * them in sync with the live node history and runs the actions the user picks on them.
 *
 * The node history of the chat stays open for the whole lifetime of the ViewModel, not only
 * while the screen is collecting, because the viewers and downloads started from the screen
 * resolve their nodes through it.
 */
@HiltViewModel(assistedFactory = SharedFilesViewModel.Factory::class)
class SharedFilesViewModel @AssistedInject constructor(
    private val getChatRoomUseCase: GetChatRoomUseCase,
    private val monitorChatRoomUpdatesUseCase: MonitorChatRoomUpdatesUseCase,
    private val monitorChatNodeHistoryUseCase: MonitorChatNodeHistoryUseCase,
    private val loadChatNodeHistoryPageUseCase: LoadChatNodeHistoryPageUseCase,
    private val sharedFileMessageMapper: SharedFileMessageMapper,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val isAnonymousModeUseCase: IsAnonymousModeUseCase,
    private val monitorStorageStateEventUseCase: MonitorStorageStateEventUseCase,
    private val isAvailableOfflineUseCase: IsAvailableOfflineUseCase,
    private val removeOfflineNodeUseCase: RemoveOfflineNodeUseCase,
    private val checkChatNodesNameCollisionAndCopyUseCase: CheckChatNodesNameCollisionAndCopyUseCase,
    private val forwardMessagesUseCase: ForwardMessagesUseCase,
    private val revokeAttachmentMessageUseCase: RevokeAttachmentMessageUseCase,
    private val signalChatPresenceActivity: SignalChatPresenceActivity,
    private val getNodeContentUriUseCase: GetNodeContentUriUseCase,
    private val getNodePreviewFileUseCase: GetNodePreviewFileUseCase,
    private val resolveFileTypeInfoUseCase: ResolveFileTypeInfoUseCase,
    private val chatFileNavKeyMapper: ChatFileNavKeyMapper,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val forwardMessagesResultMapper: ForwardMessagesResultMapper,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val chatId: Long,
) : ViewModel() {

    /**
     * Creates a [SharedFilesViewModel] for the chat the destination was opened with.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param chatId Id of the chat whose shared files are shown.
         */
        fun create(chatId: Long): SharedFilesViewModel
    }

    private val loadMoreRequests = Channel<Unit>(Channel.CONFLATED)
    private val transferEventChannel =
        Channel<StateEventWithContent<TransferTriggerEvent>>(Channel.BUFFERED)
    private val nameCollisionEventChannel =
        Channel<StateEventWithContent<List<NodeNameCollision.Chat>>>(Channel.BUFFERED)
    private val actionResultEventChannel =
        Channel<StateEventWithContent<SharedFilesActionResult>>(Channel.BUFFERED)
    private val paywallEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private val openFileEventChannel =
        Channel<StateEventWithContent<SharedFileOpening>>(Channel.BUFFERED)

    private val history: StateFlow<History?> by lazy(LazyThreadSafetyMode.NONE) {
        monitorHistory()
            .catch { Timber.e(it, "Failed to monitor the chat node history") }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    val uiState: StateFlow<SharedFilesUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorChatRoom(),
            history,
            monitorConnectivityUseCase()
                .catch {
                    Timber.e(it, "Failed to monitor the connectivity")
                    emit(false)
                },
            isAnonymousMode(),
            monitorEvents(),
        ) { chatRoom, history, isOnline, isAnonymous, events ->
            when {
                chatRoom == null -> SharedFilesUiState.Unavailable
                history == null -> SharedFilesUiState.Loading
                else -> SharedFilesUiState.Data(
                    items = history.entries.map { it.item }.toImmutableList(),
                    hasMore = history.hasMore,
                    isLoadingMore = history.isLoadingMore,
                    availableActions = availableActions(chatRoom, isOnline, isAnonymous),
                    transferEvent = events.transferEvent,
                    nameCollisionEvent = events.nameCollisionEvent,
                    actionResultEvent = events.actionResultEvent,
                    paywallEvent = events.paywallEvent,
                    openFileEvent = events.openFileEvent,
                )
            }
        }.catch { Timber.e(it, "Failed to build the shared files state") }
            .asUiStateFlow(viewModelScope, SharedFilesUiState.Loading)
    }

    private fun monitorChatRoom(): Flow<ChatRoom?> = flow {
        val chatRoom = runCatchingCancellable { getChatRoomUseCase(chatId) }
            .onFailure { Timber.e(it, "Failed to get the chat room") }
            .getOrNull()
        emit(chatRoom)
        if (chatRoom != null) {
            emitAll(
                monitorChatRoomUpdatesUseCase(chatId)
                    .catch { Timber.e(it, "Failed to monitor the chat room") }
            )
        }
    }

    private fun isAnonymousMode(): Flow<Boolean> = flow {
        emit(
            runCatchingCancellable { isAnonymousModeUseCase() }
                .onFailure { Timber.e(it, "Failed to check the anonymous mode") }
                .getOrDefault(false)
        )
    }

    private fun monitorEvents(): Flow<Events> = combine(
        transferEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        nameCollisionEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        actionResultEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        paywallEventChannel.receiveAsFlow().onStart { emit(consumed) },
        openFileEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        ::Events,
    )

    private fun monitorHistory(): Flow<History> = channelFlow {
        val chatRoom = runCatchingCancellable { getChatRoomUseCase(chatId) }
            .onFailure { Timber.e(it, "Failed to get the chat room") }
            .getOrNull()
            ?: return@channelFlow

        var entries = emptyList<HistoryEntry>()
        var hasMore = true
        var isLoadingMore = false
        var isFirstPageDone = false
        var isOpened = false
        var truncations = 0
        var pageJob: Job? = null

        suspend fun publish() {
            if (isFirstPageDone) send(History(entries, hasMore, isLoadingMore))
        }

        suspend fun entryOf(message: NodeAttachmentMessage) =
            HistoryEntry(message, sharedFileMessageMapper(message, chatRoom))

        fun loadPage() {
            if (!isOpened || !hasMore || pageJob?.isActive == true) return
            pageJob = launch {
                val truncationsAtStart = truncations
                isLoadingMore = true
                publish()
                runCatchingCancellable {
                    val page = loadChatNodeHistoryPageUseCase(chatId, PAGE_SIZE)
                    page.messages.map { entryOf(it) } to page.hasMore
                }.onSuccess { (loaded, pageHasMore) ->
                    if (truncations == truncationsAtStart) {
                        entries = entries + loaded.filter { new ->
                            entries.none { it.messageId == new.messageId }
                        }
                        hasMore = pageHasMore
                    }
                }.onFailure {
                    Timber.e(it, "Failed to load the chat node history page")
                }
                isLoadingMore = false
                isFirstPageDone = true
                publish()
            }
        }

        launch { loadMoreRequests.receiveAsFlow().collect { loadPage() } }

        monitorChatNodeHistoryUseCase(chatId).collect { event ->
            when (event) {
                ChatNodeHistoryFileEvent.HistoryOpened -> if (!isOpened) {
                    isOpened = true
                    loadPage()
                }

                is ChatNodeHistoryFileEvent.FileReceived -> {
                    runCatchingCancellable { entryOf(event.message) }
                        .onSuccess { entry ->
                            entries = entries.withReceived(entry)
                            publish()
                        }.onFailure { Timber.e(it, "Failed to map a received attachment") }
                }

                is ChatNodeHistoryFileEvent.FileDeleted -> {
                    entries = entries.filterNot { it.messageId == event.messageId }
                    publish()
                }

                is ChatNodeHistoryFileEvent.HistoryTruncated -> {
                    truncations++
                    entries = emptyList()
                    hasMore = false
                    publish()
                }
            }
        }
    }

    private fun List<HistoryEntry>.withReceived(entry: HistoryEntry): List<HistoryEntry> {
        val others = filterNot { it.messageId == entry.messageId }
        val index = others.indexOfFirst { it.item.timestamp < entry.item.timestamp }
            .takeIf { it >= 0 } ?: others.size
        return others.toMutableList().apply { add(index, entry) }
    }

    private fun availableActions(
        chatRoom: ChatRoom,
        isOnline: Boolean,
        isAnonymous: Boolean,
    ): SharedFilesAvailableActions {
        val isRestricted = chatRoom.ownPrivilege == ChatRoomPermission.Removed ||
                (chatRoom.ownPrivilege == ChatRoomPermission.ReadOnly && !chatRoom.isPreview)
        val canTransfer = !isRestricted && isOnline
        return SharedFilesAvailableActions(
            canDownload = canTransfer,
            canSaveOffline = canTransfer && !isAnonymous,
            canImport = canTransfer && !isAnonymous,
            canForward = canTransfer && !isAnonymous,
            canDelete = !isRestricted,
        )
    }

    /**
     * Loads the next page of older attachment messages, unless a page is already loading or
     * there is no older history.
     */
    fun loadMore() {
        loadMoreRequests.trySend(Unit)
    }

    /**
     * Finds the viewer that opens the file of a message. The options of the file show instead when
     * no viewer in the app can open it.
     *
     * @param messageId Id of the message carrying the file.
     */
    fun onOpenFile(messageId: Long) {
        val entry = entriesOf(listOf(messageId)).firstOrNull() ?: return
        viewModelScope.launch {
            val destination = runCatchingCancellable {
                val content = contentOf(entry.item.file)
                chatFileNavKeyMapper(
                    message = entry.message,
                    content = content,
                    isZipBrowserRevampEnabled = content is FileNodeContent.LocalZipFile &&
                            isZipBrowserRevampEnabled(),
                )
            }.onFailure { Timber.e(it, "Failed to find the viewer of the chat file") }
                .getOrNull()
            openFileEventChannel.send(
                triggered(
                    destination?.let { SharedFileOpening.Viewer(it) }
                        ?: SharedFileOpening.Options(messageId)
                )
            )
        }
    }

    /**
     * Read when the file opens, so that a change of the remote flag applies without a restart. A
     * failed read opens the legacy browser, which every user has.
     */
    private suspend fun isZipBrowserRevampEnabled(): Boolean =
        runCatchingCancellable { getFeatureFlagValueUseCase(ApiFeatures.ZipBrowserRevamp) }
            .onFailure { Timber.e(it, "Failed to read the zip browser flag") }
            .getOrDefault(false)

    private suspend fun contentOf(file: ChatFile): FileNodeContent {
        return when (resolveFileTypeInfoUseCase(file)) {
            is ImageFileTypeInfo -> FileNodeContent.ImageForChat(
                allAttachmentMessageIds = history.value?.entries.orEmpty().map { it.messageId },
            )

            is TextFileTypeInfo -> if (file.size <= TextFileTypeInfo.MAX_SIZE_OPENABLE_TEXT_FILE) {
                FileNodeContent.TextContent
            } else {
                FileNodeContent.Other(localFile = null)
            }

            PdfFileTypeInfo -> FileNodeContent.Pdf(uri = getNodeContentUriUseCase(file))

            is VideoFileTypeInfo, is AudioFileTypeInfo ->
                FileNodeContent.AudioOrVideo(uri = getNodeContentUriUseCase(file))

            // The zip browser reads a local file only, so a zip file that is not on the device
            // shows its options.
            is ZipFileTypeInfo -> getNodePreviewFileUseCase(file)
                ?.let { FileNodeContent.LocalZipFile(it) }
                ?: FileNodeContent.Other(localFile = null)

            else -> FileNodeContent.Other(localFile = null)
        }
    }

    /**
     * Downloads the file of each given message to the device.
     *
     * @param messageIds Ids of the selected messages.
     */
    fun onDownload(messageIds: List<Long>) {
        val files = entriesOf(messageIds).map { it.item.file }
        if (files.isEmpty() || isBlockedByPaywall()) return
        transferEventChannel.trySend(
            triggered(TransferTriggerEvent.StartDownloadNode(nodes = files, withStartMessage = true))
        )
    }

    /**
     * Makes the file of a message available offline, unless it already is.
     *
     * @param messageId Id of the message carrying the file.
     */
    fun onSaveOffline(messageId: Long) {
        val file = fileOf(messageId) ?: return
        if (isBlockedByPaywall()) return
        viewModelScope.launch {
            runCatchingCancellable { isAvailableOfflineUseCase(file) }
                .onSuccess { isAvailableOffline ->
                    if (isAvailableOffline) {
                        actionResultEventChannel.send(
                            triggered(SharedFilesActionResult.AlreadyAvailableOffline)
                        )
                    } else {
                        transferEventChannel.send(
                            triggered(
                                TransferTriggerEvent.StartDownloadForOffline(
                                    node = file,
                                    withStartMessage = true,
                                )
                            )
                        )
                    }
                }.onFailure { Timber.e(it, "Failed to check if the file is available offline") }
        }
    }

    /**
     * Removes the file of a message from offline.
     *
     * @param messageId Id of the message carrying the file.
     */
    fun onRemoveOffline(messageId: Long) {
        val file = fileOf(messageId) ?: return
        applicationScope.launch {
            runCatchingCancellable { removeOfflineNodeUseCase(file.id) }
                .onFailure { Timber.e(it, "Failed to remove the file from offline") }
        }
    }

    /**
     * Copies the files of the given messages to a cloud drive folder, reporting the files whose
     * names collide with nodes already in the folder.
     *
     * @param messageIds Ids of the selected messages.
     * @param targetFolder Folder to copy the files to.
     */
    fun onImport(messageIds: List<Long>, targetFolder: NodeId) {
        if (messageIds.isEmpty() || isBlockedByPaywall()) return
        applicationScope.launch {
            runCatchingCancellable {
                checkChatNodesNameCollisionAndCopyUseCase(
                    chatId = chatId,
                    messageIds = messageIds,
                    newNodeParent = targetFolder,
                )
            }.onSuccess { result ->
                val collisions = result.collisionResult.conflictNodes.values
                    .filterIsInstance<NodeNameCollision.Chat>()
                if (collisions.isNotEmpty()) {
                    nameCollisionEventChannel.send(triggered(collisions))
                }
                result.moveRequestResult?.let {
                    actionResultEventChannel.send(
                        triggered(SharedFilesActionResult.Imported(it))
                    )
                }
            }.onFailure {
                Timber.e(it, "Failed to import the chat files")
                actionResultEventChannel.send(triggered(SharedFilesActionResult.ImportFailed))
            }
        }
    }

    /**
     * Forwards the given messages to other chats.
     *
     * @param messageIds Ids of the selected messages.
     * @param chatIds Ids of the chats to forward to.
     * @param contactIds Handles of the contacts to forward to, through their 1:1 chats.
     */
    fun onForward(messageIds: List<Long>, chatIds: List<Long>?, contactIds: List<Long>?) {
        val messages = entriesOf(messageIds).map { it.message }
        if (messages.isEmpty() || isBlockedByPaywall()) return
        applicationScope.launch {
            runCatchingCancellable {
                forwardMessagesUseCase(messages, chatIds, contactIds)
            }.onSuccess {
                val result = forwardMessagesResultMapper(it, messages.size)
                actionResultEventChannel.send(triggered(SharedFilesActionResult.Forwarded(result)))
            }.onFailure {
                Timber.e(it, "Failed to forward the chat files")
                actionResultEventChannel.send(triggered(SharedFilesActionResult.ForwardFailed))
            }
        }
    }

    /**
     * Deletes the given messages that the current user sent and can still delete.
     *
     * @param messageIds Ids of the selected messages.
     */
    fun onDelete(messageIds: List<Long>) {
        val deletable = entriesOf(messageIds).filter { it.item.isMine && it.item.isDeletable }
        if (deletable.isEmpty()) return
        applicationScope.launch {
            val hasFailures = deletable.map { entry ->
                runCatchingCancellable { revokeAttachmentMessageUseCase(chatId, entry.messageId) }
                    .onFailure { Timber.e(it, "Failed to delete an attachment message") }
                    .isFailure
            }.any { it }
            if (hasFailures) {
                actionResultEventChannel.send(triggered(SharedFilesActionResult.DeleteFailed))
            }
        }
    }

    /**
     * Keeps the chat presence of the user active while they use the screen.
     */
    fun onUserInteraction() {
        viewModelScope.launch {
            runCatchingCancellable { signalChatPresenceActivity() }
                .onFailure { Timber.e(it, "Failed to signal the chat presence") }
        }
    }

    /**
     * Clears the transfer event once it has been handed over.
     */
    fun onTransferEventConsumed() {
        transferEventChannel.trySend(consumed())
    }

    /**
     * Clears the name collision event once it has been handled.
     */
    fun onNameCollisionEventConsumed() {
        nameCollisionEventChannel.trySend(consumed())
    }

    /**
     * Clears the action result event once it has been shown.
     */
    fun onActionResultEventConsumed() {
        actionResultEventChannel.trySend(consumed())
    }

    /**
     * Clears the paywall event once it has been shown.
     */
    fun onPaywallEventConsumed() {
        paywallEventChannel.trySend(consumed)
    }

    /**
     * Clears the open file event once the file has opened.
     */
    fun onOpenFileEventConsumed() {
        openFileEventChannel.trySend(consumed())
    }

    private fun isBlockedByPaywall(): Boolean {
        val isPaywall = runCatching {
            monitorStorageStateEventUseCase().value.storageState == StorageState.PayWall
        }.onFailure { Timber.e(it, "Failed to get the storage state") }
            .getOrDefault(false)
        if (isPaywall) paywallEventChannel.trySend(triggered)
        return isPaywall
    }

    private fun entriesOf(messageIds: List<Long>): List<HistoryEntry> {
        val ids = messageIds.toSet()
        return history.value?.entries.orEmpty().filter { it.messageId in ids }
    }

    private fun fileOf(messageId: Long): ChatFile? =
        entriesOf(listOf(messageId)).firstOrNull()?.item?.file

    private data class HistoryEntry(
        val message: NodeAttachmentMessage,
        val item: SharedFileMessage,
    ) {
        val messageId get() = message.msgId
    }

    private data class History(
        val entries: List<HistoryEntry>,
        val hasMore: Boolean,
        val isLoadingMore: Boolean,
    )

    private data class Events(
        val transferEvent: StateEventWithContent<TransferTriggerEvent>,
        val nameCollisionEvent: StateEventWithContent<List<NodeNameCollision.Chat>>,
        val actionResultEvent: StateEventWithContent<SharedFilesActionResult>,
        val paywallEvent: StateEvent,
        val openFileEvent: StateEventWithContent<SharedFileOpening>,
    )

    internal companion object {
        /**
         * Number of attachment messages requested per page.
         */
        const val PAGE_SIZE = 20
    }
}

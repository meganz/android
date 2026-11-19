package mega.privacy.android.feature.chat.room.actions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.chat.ChatMessageType
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.TypedMessage
import mega.privacy.android.domain.entity.contacts.InviteContactRequest
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.exception.NotEnoughQuotaMegaException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.exception.chat.CreateChatException
import mega.privacy.android.domain.exception.node.ForeignNodeException
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.chat.GetShareChatNodesUseCase
import mega.privacy.android.domain.usecase.chat.LeaveChatUseCase
import mega.privacy.android.domain.usecase.chat.MonitorLeaveChatUseCase
import mega.privacy.android.domain.usecase.chat.message.GetChatFromContactMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.GetMessageIdsByTypeUseCase
import mega.privacy.android.domain.usecase.chat.message.ResendMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.delete.DeleteMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.forward.ForwardMessagesUseCase
import mega.privacy.android.domain.usecase.chat.message.reactions.AddReactionUseCase
import mega.privacy.android.domain.usecase.chat.message.reactions.DeleteReactionUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import mega.privacy.android.domain.usecase.contact.InviteContactWithHandleUseCase
import mega.privacy.android.domain.usecase.favourites.IsAvailableOfflineUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetNodePreviewFileUseCase
import mega.privacy.android.domain.usecase.node.ImportTypedNodesUseCase
import mega.privacy.android.domain.usecase.node.ResolveFileTypeInfoUseCase
import mega.privacy.android.domain.usecase.offline.RemoveOfflineNodeUseCase
import mega.privacy.android.domain.usecase.transfers.paused.MonitorPausedTransfersUseCase
import mega.privacy.android.domain.usecase.transfers.paused.PauseTransfersQueueUseCase
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.files.mapper.ForwardMessagesResultMapper
import mega.privacy.android.feature.chat.room.actions.mapper.ApplicableMessageActionsMapper
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionEvent
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionMessage
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionsUiState
import mega.privacy.android.feature.chat.room.actions.model.MessageAction
import mega.privacy.android.feature.chat.room.actions.model.ReactionsInfo
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber
import java.util.UUID

/**
 * Drives the actions on the messages of the chat room: which actions apply to the messages that
 * the user selected, what each action does, the reactions of the messages, and leaving the chat
 * room.
 *
 * The screen keeps select mode and the selected messages in a [ChatMessageSelectionState], and
 * gives the selected messages to this view model.
 */
@HiltViewModel(assistedFactory = ChatRoomActionsViewModel.Factory::class)
class ChatRoomActionsViewModel @AssistedInject constructor(
    private val monitorPausedTransfersUseCase: MonitorPausedTransfersUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val getParticipantFullNameUseCase: GetParticipantFullNameUseCase,
    private val addReactionUseCase: AddReactionUseCase,
    private val deleteReactionUseCase: DeleteReactionUseCase,
    private val forwardMessagesUseCase: ForwardMessagesUseCase,
    private val deleteMessagesUseCase: DeleteMessagesUseCase,
    private val getChatFromContactMessagesUseCase: GetChatFromContactMessagesUseCase,
    private val inviteContactWithHandleUseCase: InviteContactWithHandleUseCase,
    private val resendMessageUseCase: ResendMessageUseCase,
    private val pauseTransfersQueueUseCase: PauseTransfersQueueUseCase,
    private val monitorLeaveChatUseCase: MonitorLeaveChatUseCase,
    private val leaveChatUseCase: LeaveChatUseCase,
    private val getShareChatNodesUseCase: GetShareChatNodesUseCase,
    private val getNodeContentUriUseCase: GetNodeContentUriUseCase,
    private val isAvailableOfflineUseCase: IsAvailableOfflineUseCase,
    private val removeOfflineNodeUseCase: RemoveOfflineNodeUseCase,
    private val importTypedNodesUseCase: ImportTypedNodesUseCase,
    private val resolveFileTypeInfoUseCase: ResolveFileTypeInfoUseCase,
    private val getMessageIdsByTypeUseCase: GetMessageIdsByTypeUseCase,
    private val getNodePreviewFileUseCase: GetNodePreviewFileUseCase,
    private val applicableMessageActionsMapper: ApplicableMessageActionsMapper,
    private val forwardMessagesResultMapper: ForwardMessagesResultMapper,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val chatId: Long,
) : ViewModel() {

    /**
     * Creates a [ChatRoomActionsViewModel] for the chat room the destination was opened with.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param chatId Id of the chat room of the messages.
         */
        fun create(chatId: Long): ChatRoomActionsViewModel
    }

    private val reactionsInfoRequestChannel = Channel<ReactionsInfoRequest?>(Channel.BUFFERED)
    private val actionEventChannel =
        Channel<StateEventWithContent<ChatRoomActionEvent>>(Channel.BUFFERED)
    private val messageEventChannel =
        Channel<StateEventWithContent<ChatRoomActionMessage>>(Channel.BUFFERED)
    private val transferEventChannel =
        Channel<StateEventWithContent<TransferTriggerEvent>>(Channel.BUFFERED)

    init {
        // The request to leave comes from the chat room information screen, which is above the
        // chat room. The chat room does not collect the ui state then, so the request must be
        // collected for the life of the view model.
        monitorLeaveChat()
    }

    val uiState: StateFlow<ChatRoomActionsUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorPausedTransfersUseCase()
                .catch {
                    Timber.e(it, "Failed to monitor the paused transfers")
                    emit(false)
                },
            monitorReactionsInfo(),
            actionEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            messageEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            transferEventChannel.receiveAsFlow().onStart { emit(consumed()) },
        ) { areTransfersPaused, reactionsInfo, actionEvent, messageEvent, transferEvent ->
            ChatRoomActionsUiState.Data(
                areTransfersPaused = areTransfersPaused,
                reactionsInfo = reactionsInfo,
                actionEvent = actionEvent,
                messageEvent = messageEvent,
                transferEvent = transferEvent,
            )
        }.catch { Timber.e(it, "Failed to observe the chat room actions") }
            .asUiStateFlow(viewModelScope, ChatRoomActionsUiState.Loading)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorReactionsInfo(): Flow<ReactionsInfo?> =
        reactionsInfoRequestChannel.receiveAsFlow()
            .mapLatest { request -> request?.let { resolveReactionsInfo(it) } }
            .onStart { emit(null) }

    private suspend fun resolveReactionsInfo(request: ReactionsInfoRequest): ReactionsInfo {
        val myUserHandle = runCatchingCancellable { getMyUserHandleUseCase() }
            .onFailure { Timber.e(it, "Failed to get the user handle") }
            .getOrNull()
        val names = getFullNames(
            request.reactions.flatMap { reaction -> reaction.userList.map { it.userHandle } }
                .distinct()
        )
        return ReactionsInfo(
            initialReaction = request.initialReaction,
            reactions = request.reactions.map { reaction ->
                reaction.copy(
                    userList = reaction.userList.map { user ->
                        user.copy(name = names[user.userHandle].orEmpty())
                    }
                )
            }.toImmutableList(),
            myUserHandle = myUserHandle,
        )
    }

    private suspend fun getFullNames(userHandles: List<Long>): Map<Long, String?> =
        coroutineScope {
            userHandles.map { userHandle ->
                async {
                    userHandle to runCatchingCancellable { getParticipantFullNameUseCase(userHandle) }
                        .onFailure { Timber.e(it, "Failed to get the participant name") }
                        .getOrNull()
                }
            }.awaitAll().toMap()
        }

    private fun monitorLeaveChat() {
        viewModelScope.launch {
            monitorLeaveChatUseCase()
                .filter { it == chatId }
                .catch { Timber.e(it, "Failed to monitor the request to leave the chat room") }
                .collect { leaveChat() }
        }
    }

    private fun leaveChat() {
        applicationScope.launch {
            runCatchingCancellable { leaveChatUseCase(chatId) }
                .onFailure {
                    Timber.e(it, "Failed to leave the chat room")
                    messageEventChannel.send(triggered(ChatRoomActionMessage.LeaveChatFailed))
                }
        }
    }

    /**
     * Gets the actions that apply to all the messages that the user selected.
     *
     * The result depends on [uiState], so the screen must get the actions again when [uiState]
     * changes.
     *
     * @param messages The messages that the user selected, or the message of the options sheet.
     */
    fun getApplicableActions(messages: Collection<TypedMessage>): ImmutableList<MessageAction> =
        applicableMessageActionsMapper(
            messages = messages,
            areTransfersPaused = (uiState.value as? ChatRoomActionsUiState.Data)
                ?.areTransfersPaused == true,
        )

    /**
     * Opens the sheet with the reactions and the actions of the message that the user long
     * pressed.
     *
     * @param message The message that the user long pressed.
     */
    fun onMessageLongClick(message: TypedMessage) {
        val actions = getApplicableActions(listOf(message))
        viewModelScope.launch {
            val isAvailableOffline = MessageAction.AvailableOffline in actions &&
                    message is NodeAttachmentMessage &&
                    runCatchingCancellable { isAvailableOfflineUseCase(message.fileNode) }
                        .onFailure { Timber.e(it, "Failed to get the offline state of the file") }
                        .getOrDefault(false)
            sendActionEvent(
                ChatRoomActionEvent.ShowMessageOptions(
                    messageId = message.msgId,
                    actions = actions,
                    isAvailableOffline = isAvailableOffline,
                )
            )
        }
    }

    /**
     * Opens the sheet with the actions of a message that was not sent.
     *
     * @param message The message that was not sent.
     */
    fun onNotSentClick(message: TypedMessage) {
        sendActionEvent(
            ChatRoomActionEvent.ShowNotSentOptions(
                messageId = message.msgId,
                actions = getApplicableActions(listOf(message)),
            )
        )
    }

    /**
     * Does a message action on the messages. Call it only with an action that
     * [getApplicableActions] returned for the same messages.
     *
     * [MessageAction.Select] does nothing here, because the screen starts select mode in its
     * [ChatMessageSelectionState].
     *
     * @param action The action that the user clicked.
     * @param messages The messages of the action.
     */
    fun onMessageAction(action: MessageAction, messages: Collection<TypedMessage>) {
        if (messages.isEmpty()) return
        when (action) {
            MessageAction.Edit -> messages.first().let {
                sendActionEvent(ChatRoomActionEvent.EditMessage(it.msgId, it.content))
            }

            MessageAction.EditLocation ->
                sendActionEvent(ChatRoomActionEvent.EditLocation(messages.first().msgId))

            MessageAction.Copy -> sendActionEvent(
                ChatRoomActionEvent.CopyText(
                    messages.sortedBy { it.time }.joinToString("\n") { it.content.orEmpty() }
                )
            )

            MessageAction.Forward -> sendActionEvent(
                ChatRoomActionEvent.PickForwardDestinations(messages.toImmutableList())
            )

            MessageAction.Delete ->
                sendActionEvent(ChatRoomActionEvent.ConfirmDelete(messages.toImmutableList()))

            MessageAction.ContactInfo -> (messages.first() as? ContactAttachmentMessage)?.let {
                sendActionEvent(ChatRoomActionEvent.OpenContactInfo(it.contactEmail))
            }

            MessageAction.SendMessage ->
                openChatWith(messages.filterIsInstance<ContactAttachmentMessage>())

            MessageAction.Invite -> invite(messages.filterIsInstance<ContactAttachmentMessage>())
            MessageAction.Retry -> retry(messages)
            MessageAction.ResumeTransfers -> resumeTransfers()
            MessageAction.OpenWith ->
                messages.filterIsInstance<NodeAttachmentMessage>().firstOrNull()?.let(::openWith)

            MessageAction.Share -> share(messages.filterIsInstance<NodeAttachmentMessage>())
            MessageAction.Import -> messages.filterIsInstance<NodeAttachmentMessage>()
                .takeIf { it.isNotEmpty() }
                ?.let { sendActionEvent(ChatRoomActionEvent.PickImportFolder(it.toImmutableList())) }

            MessageAction.SaveToDevice -> messages.filterIsInstance<NodeAttachmentMessage>()
                .map { it.fileNode }
                .takeIf { it.isNotEmpty() }
                ?.let {
                    sendTransferEvent(
                        TransferTriggerEvent.StartDownloadNode(nodes = it, withStartMessage = true)
                    )
                }

            MessageAction.AvailableOffline -> messages.filterIsInstance<NodeAttachmentMessage>()
                .firstOrNull()?.let(::toggleAvailableOffline)

            MessageAction.Select -> Unit
        }
    }

    private fun sendTransferEvent(event: TransferTriggerEvent) {
        transferEventChannel.trySend(triggered(event))
    }

    private fun openWith(message: NodeAttachmentMessage) {
        viewModelScope.launch {
            runCatchingCancellable { getNodeContentUriUseCase(message.fileNode) }
                .onSuccess {
                    sendActionEvent(
                        ChatRoomActionEvent.OpenWith(it, message.fileNode.type.mimeType)
                    )
                }.onFailure { Timber.e(it, "Failed to get the content of the file") }
        }
    }

    private fun share(messages: List<NodeAttachmentMessage>) {
        if (messages.isEmpty()) return
        val files = messages.map { it.fileNode }
        viewModelScope.launch {
            runCatchingCancellable { getShareChatNodesUseCase(files) }
                .onSuccess { content ->
                    val mimeType = files.map { it.type.mimeType }.distinct().singleOrNull()
                        ?: ANY_MIME_TYPE
                    // Several files get a generated title, because no file name describes all of
                    // them.
                    val title = files.singleOrNull()?.name ?: "${UUID.randomUUID()}.url"
                    sendActionEvent(ChatRoomActionEvent.ShareFiles(content, title, mimeType))
                }.onFailure { Timber.e(it, "Failed to share the files") }
        }
    }

    private fun toggleAvailableOffline(message: NodeAttachmentMessage) {
        val file = message.fileNode
        viewModelScope.launch {
            runCatchingCancellable {
                if (isAvailableOfflineUseCase(file)) {
                    removeOfflineNodeUseCase(file.id)
                    messageEventChannel.send(triggered(ChatRoomActionMessage.RemovedFromOffline))
                } else {
                    sendTransferEvent(
                        TransferTriggerEvent.StartDownloadForOffline(
                            node = file,
                            withStartMessage = true,
                        )
                    )
                }
            }.onFailure { Timber.e(it, "Failed to change the offline state of the file") }
        }
    }

    /**
     * Opens the PDF file of a message in the PDF viewer.
     *
     * @param message The message with the PDF file.
     */
    fun onOpenPdf(message: NodeAttachmentMessage) {
        viewModelScope.launch {
            runCatchingCancellable { getNodeContentUriUseCase(message.fileNode) }
                .onSuccess { sendActionEvent(ChatRoomActionEvent.OpenPdf(message, it)) }
                .onFailure { Timber.e(it, "Failed to get the content of the PDF file") }
        }
    }

    /**
     * Opens the file of a message that the user tapped, in the viewer for the type of the file.
     * A file that has no viewer in the app opens from its local copy, or downloads first when
     * there is no local copy.
     *
     * @param message The message with the file.
     */
    fun onOpenFile(message: NodeAttachmentMessage) {
        if (!message.exists) {
            messageEventChannel.trySend(triggered(ChatRoomActionMessage.FileNotAvailable))
            return
        }
        viewModelScope.launch {
            runCatchingCancellable { openFile(message) }
                .onFailure { Timber.e(it, "Failed to open the file") }
        }
    }

    private suspend fun openFile(message: NodeAttachmentMessage) {
        val file = message.fileNode
        val fileType = resolveFileTypeInfoUseCase(file)
        when {
            fileType is ImageFileTypeInfo -> sendActionEvent(
                ChatRoomActionEvent.OpenImageViewer(
                    message = message,
                    messageIds = getMessageIdsByTypeUseCase(
                        message.chatId,
                        ChatMessageType.NODE_ATTACHMENT,
                    ).toImmutableList(),
                )
            )

            fileType is TextFileTypeInfo &&
                    file.size <= TextFileTypeInfo.MAX_SIZE_OPENABLE_TEXT_FILE -> sendActionEvent(
                ChatRoomActionEvent.OpenTextEditor(
                    chatId = message.chatId,
                    messageId = message.msgId,
                )
            )

            fileType is PdfFileTypeInfo -> sendActionEvent(
                ChatRoomActionEvent.OpenPdf(message, getNodeContentUriUseCase(file))
            )

            fileType is VideoFileTypeInfo || fileType is AudioFileTypeInfo -> sendActionEvent(
                ChatRoomActionEvent.OpenMediaPlayer(message, getNodeContentUriUseCase(file))
            )

            else -> getNodePreviewFileUseCase(file)
                ?.let { sendActionEvent(ChatRoomActionEvent.OpenLocalFile(message, it)) }
                ?: sendTransferEvent(
                    TransferTriggerEvent.StartDownloadForPreview(node = file, isOpenWith = false)
                )
        }
    }

    /**
     * Copies the files of the messages to the folder that the user selected in the cloud drive.
     *
     * @param messages The messages with the files to import.
     * @param parentHandle Handle of the destination folder.
     */
    fun onImportFolderSelected(messages: Collection<NodeAttachmentMessage>, parentHandle: Long) {
        if (messages.isEmpty()) return
        applicationScope.launch {
            runCatchingCancellable {
                importTypedNodesUseCase(messages.map { it.fileNode }, parentHandle)
            }.onSuccess { result ->
                val totalCount = result.copySuccess + result.copyError
                if (totalCount > 0) {
                    messageEventChannel.send(
                        triggered(ChatRoomActionMessage.Imported(totalCount, result.copyError))
                    )
                }
                val collisions = result.conflictNodes.mapNotNull { collision ->
                    messages.firstOrNull { it.fileNode.id.longValue == collision.nodeHandle }
                        ?.let { collision.toChatCollision(it) }
                }
                if (collisions.isNotEmpty()) {
                    sendActionEvent(
                        ChatRoomActionEvent.ResolveNameCollisions(collisions.toImmutableList())
                    )
                }
            }.onFailure {
                Timber.e(it, "Failed to import the files")
                when (it) {
                    is ForeignNodeException ->
                        sendActionEvent(ChatRoomActionEvent.ShowForeignStorageOverQuota)

                    is QuotaExceededMegaException, is NotEnoughQuotaMegaException ->
                        sendActionEvent(ChatRoomActionEvent.OpenStorageUpsell)

                    else -> messageEventChannel.send(triggered(ChatRoomActionMessage.ImportFailed))
                }
            }
        }
    }

    private fun NodeNameCollision.toChatCollision(message: NodeAttachmentMessage) =
        NodeNameCollision.Chat(
            collisionHandle = collisionHandle,
            nodeHandle = nodeHandle,
            name = name,
            size = size,
            childFolderCount = childFolderCount,
            childFileCount = childFileCount,
            lastModified = lastModified,
            parentHandle = parentHandle,
            isFile = isFile,
            renameName = renameName,
            chatId = message.chatId,
            messageId = message.msgId,
        )

    private fun sendActionEvent(event: ChatRoomActionEvent) {
        actionEventChannel.trySend(triggered(event))
    }

    private fun openChatWith(messages: List<ContactAttachmentMessage>) {
        if (messages.isEmpty()) return
        viewModelScope.launch {
            runCatchingCancellable { getChatFromContactMessagesUseCase(messages) }
                .onSuccess { sendActionEvent(ChatRoomActionEvent.OpenChat(it)) }
                .onFailure { Timber.e(it, "Failed to get the chat with the contacts") }
        }
    }

    private fun invite(messages: List<ContactAttachmentMessage>) {
        if (messages.isEmpty()) return
        applicationScope.launch {
            val requests = coroutineScope {
                messages.map { message ->
                    async {
                        runCatchingCancellable {
                            inviteContactWithHandleUseCase(
                                email = message.contactEmail,
                                handle = message.contactHandle,
                                message = null,
                            )
                        }.onFailure { Timber.e(it, "Failed to invite the contact") }
                            .getOrNull()
                    }
                }.awaitAll()
            }
            val message = if (messages.size == 1) {
                ChatRoomActionMessage.ContactInvited(
                    email = messages.first().contactEmail,
                    request = requests.first(),
                )
            } else {
                val sentCount = requests.count { it == InviteContactRequest.Sent }
                val alreadySentCount = requests.count { it == InviteContactRequest.AlreadySent }
                ChatRoomActionMessage.ContactsInvited(
                    sentCount = sentCount,
                    alreadySentCount = alreadySentCount,
                    failedCount = requests.size - sentCount - alreadySentCount,
                )
            }
            messageEventChannel.send(triggered(message))
        }
    }

    private fun retry(messages: Collection<TypedMessage>) {
        applicationScope.launch {
            // Each message is sent again in its own call, so that one failure does not stop the
            // other messages.
            messages.forEach { message ->
                runCatchingCancellable { resendMessageUseCase(message) }
                    .onFailure { Timber.e(it, "Failed to send the message again") }
            }
        }
    }

    private fun resumeTransfers() {
        viewModelScope.launch {
            runCatchingCancellable { pauseTransfersQueueUseCase(false) }
                .onFailure { Timber.e(it, "Failed to resume the transfers") }
        }
    }

    /**
     * Deletes the messages after the user confirmed it.
     *
     * @param messages The messages to delete.
     */
    fun onDeleteConfirmed(messages: Collection<TypedMessage>) {
        if (messages.isEmpty()) return
        applicationScope.launch {
            runCatchingCancellable { deleteMessagesUseCase(messages.toList()) }
                .onFailure { Timber.e(it, "Failed to delete the messages") }
        }
    }

    /**
     * Forwards the messages to the chats and contacts that the user selected in the chat picker.
     *
     * @param messages The messages to forward.
     * @param chatIds Ids of the chats that receive the messages.
     * @param contactHandles Handles of the contacts that receive the messages. A chat is created
     * with a contact that has no chat with the user.
     */
    fun onForwardMessages(
        messages: Collection<TypedMessage>,
        chatIds: List<Long>?,
        contactHandles: List<Long>?,
    ) {
        if (messages.isEmpty()) return
        applicationScope.launch {
            runCatchingCancellable {
                forwardMessagesUseCase(messages.toList(), chatIds, contactHandles)
            }.onSuccess { results ->
                messageEventChannel.send(
                    triggered(
                        ChatRoomActionMessage.Forwarded(
                            forwardMessagesResultMapper(results, messages.size)
                        )
                    )
                )
            }.onFailure {
                Timber.e(it, "Failed to forward the messages")
                if (it is CreateChatException) {
                    messageEventChannel.send(
                        triggered(
                            ChatRoomActionMessage.ForwardChatNotCreated(contactHandles?.size ?: 0)
                        )
                    )
                }
            }
        }
    }

    /**
     * Adds a reaction of the current user to a message.
     *
     * @param messageId Id of the message.
     * @param reaction The emoji of the reaction.
     */
    fun onAddReaction(messageId: Long, reaction: String) {
        applicationScope.launch {
            runCatchingCancellable { addReactionUseCase(chatId, messageId, reaction) }
                .onFailure { Timber.e(it, "Failed to add the reaction") }
        }
    }

    /**
     * Removes a reaction of the current user from a message.
     *
     * @param messageId Id of the message.
     * @param reaction The emoji of the reaction.
     */
    fun onDeleteReaction(messageId: Long, reaction: String) {
        applicationScope.launch {
            runCatchingCancellable { deleteReactionUseCase(chatId, messageId, reaction) }
                .onFailure { Timber.e(it, "Failed to delete the reaction") }
        }
    }

    /**
     * Adds the reaction of the current user when the current user did not give it, and removes it
     * when the current user gave it.
     *
     * @param messageId Id of the message.
     * @param reaction The reaction that the user clicked.
     */
    fun onReactionClicked(messageId: Long, reaction: UIReaction) {
        if (reaction.hasMe) {
            onDeleteReaction(messageId, reaction.reaction)
        } else {
            onAddReaction(messageId, reaction.reaction)
        }
    }

    /**
     * Shows the reactions information sheet for the reactions of a message.
     *
     * @param initialReaction The reaction that the user clicked, which the sheet shows first.
     * @param reactions The reactions of the message.
     */
    fun onShowReactionsInfo(initialReaction: String, reactions: List<UIReaction>) {
        if (initialReaction.isEmpty() || reactions.isEmpty()) return
        reactionsInfoRequestChannel.trySend(ReactionsInfoRequest(initialReaction, reactions))
    }

    /**
     * Clears the reactions information once the sheet is closed.
     */
    fun onReactionsInfoDismissed() {
        reactionsInfoRequestChannel.trySend(null)
    }

    /**
     * Clears the action event once the screen has handled it.
     */
    fun onActionEventConsumed() {
        actionEventChannel.trySend(consumed())
    }

    /**
     * Clears the message event once the screen has shown it.
     */
    fun onMessageEventConsumed() {
        messageEventChannel.trySend(consumed())
    }

    /**
     * Clears the download once the transfers implementation has received it.
     */
    fun onTransferEventConsumed() {
        transferEventChannel.trySend(consumed())
    }

    private data class ReactionsInfoRequest(
        val initialReaction: String,
        val reactions: List<UIReaction>,
    )

    private companion object {
        const val ANY_MIME_TYPE = "*/*"
    }
}

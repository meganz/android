package mega.privacy.android.feature.chat.room.attachment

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.chat.message.AttachContactsUseCase
import mega.privacy.android.domain.usecase.chat.message.AttachNodeUseCase
import mega.privacy.android.domain.usecase.chat.message.SendGiphyMessageUseCase
import mega.privacy.android.domain.usecase.file.TakePersistableReadPermissionUseCase
import mega.privacy.android.feature.chat.room.attachment.model.ChatRoomAttachmentUiState
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber

/**
 * Sends the attachments that the user picks in a chat room: device files, cloud drive files,
 * contacts and GIFs.
 *
 * Device files are uploaded through the transfer handler, which also shows the messages about
 * the upload and the storage and transfer quota warnings. A scanned document is a device file
 * with the [PitagTrigger.Scanner] trigger.
 */
@HiltViewModel(assistedFactory = ChatRoomAttachmentViewModel.Factory::class)
class ChatRoomAttachmentViewModel @AssistedInject constructor(
    private val takePersistableReadPermissionUseCase: TakePersistableReadPermissionUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val attachNodeUseCase: AttachNodeUseCase,
    private val attachContactsUseCase: AttachContactsUseCase,
    private val sendGiphyMessageUseCase: SendGiphyMessageUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val chatId: Long,
) : ViewModel() {

    /**
     * Creates a [ChatRoomAttachmentViewModel] for the chat the room was opened with.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param chatId Id of the chat that the attachments are sent to.
         */
        fun create(chatId: Long): ChatRoomAttachmentViewModel
    }

    private val transferEventChannel =
        Channel<StateEventWithContent<TransferTriggerEvent>>(Channel.BUFFERED)
    private val attachNodesFailedEventChannel = Channel<StateEvent>(Channel.BUFFERED)

    val uiState: StateFlow<ChatRoomAttachmentUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            transferEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            attachNodesFailedEventChannel.receiveAsFlow().onStart { emit(consumed) },
            ::ChatRoomAttachmentUiState,
        ).asUiStateFlow(
            viewModelScope,
            ChatRoomAttachmentUiState(
                transferEvent = consumed(),
                attachNodesFailedEvent = consumed,
            ),
        )
    }

    /**
     * Uploads the files picked from the system photo picker to the chat.
     *
     * The upload continues in a worker after the screen closes, so the read access to each file
     * must be persisted first.
     *
     * @param files Files picked by the user.
     */
    fun onGalleryFilesPicked(files: List<UriPath>) {
        if (files.isEmpty()) return
        viewModelScope.launch {
            files.forEach { file ->
                runCatchingCancellable { takePersistableReadPermissionUseCase(file) }
                    .onFailure { Timber.e(it, "Failed to take the persistable read permission") }
            }
            onAttachFiles(files, PitagTrigger.Picker)
        }
    }

    /**
     * Uploads device files to the chat.
     *
     * @param files Files to upload.
     * @param pitagTrigger Source of the files, for example the picker, the camera or the scanner.
     */
    fun onAttachFiles(files: List<UriPath>, pitagTrigger: PitagTrigger) {
        if (files.isEmpty()) return
        transferEventChannel.trySend(
            triggered(
                TransferTriggerEvent.StartChatUpload.Files(
                    chatIds = listOf(chatId),
                    uris = files,
                    pitagTrigger = pitagTrigger,
                )
            )
        )
    }

    /**
     * Sends cloud drive files to the chat. Nodes that are not files are not sent.
     *
     * @param nodes Ids of the nodes picked by the user.
     */
    fun onAttachNodes(nodes: List<NodeId>) {
        if (nodes.isEmpty()) return
        applicationScope.launch {
            // The nodes are sent one at a time so that the messages show in the order of the selection.
            val sent = nodes.count { nodeId ->
                runCatchingCancellable {
                    val node = getNodeByIdUseCase(nodeId) as? TypedFileNode
                        ?: error("Node $nodeId is not a file")
                    attachNodeUseCase(chatId, node)
                }.onFailure { Timber.e(it, "Failed to attach a node to the chat") }
                    .isSuccess
            }
            if (sent != nodes.size) attachNodesFailedEventChannel.trySend(triggered)
        }
    }

    /**
     * Sends contacts to the chat.
     *
     * @param contactEmails Emails of the contacts picked by the user.
     */
    fun onAttachContacts(contactEmails: List<String>) {
        if (contactEmails.isEmpty()) return
        applicationScope.launch {
            runCatchingCancellable { attachContactsUseCase(chatId, contactEmails) }
                .onFailure { Timber.e(it, "Failed to attach the contacts to the chat") }
        }
    }

    /**
     * Sends a GIF to the chat.
     *
     * @param giphy The GIF picked by the user.
     */
    fun onSendGiphy(giphy: Giphy) {
        applicationScope.launch {
            runCatchingCancellable {
                sendGiphyMessageUseCase(
                    chatId = chatId,
                    srcMp4 = giphy.mp4Src,
                    srcWebp = giphy.webpSrc,
                    sizeMp4 = giphy.mp4Size.toLong(),
                    sizeWebp = giphy.webpSize.toLong(),
                    width = giphy.width,
                    height = giphy.height,
                    title = giphy.title,
                )
            }.onFailure { Timber.e(it, "Failed to send the GIF to the chat") }
        }
    }

    /**
     * Clears the transfer event once it has been handed over to the transfer handler.
     */
    fun onTransferEventConsumed() {
        transferEventChannel.trySend(consumed())
    }

    /**
     * Clears the attach nodes failed event once it has been shown.
     */
    fun onAttachNodesFailedEventConsumed() {
        attachNodesFailedEventChannel.trySend(consumed)
    }
}

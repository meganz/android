package mega.privacy.android.domain.usecase.transfers.active

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.domain.entity.chat.PendingMessageState
import mega.privacy.android.domain.entity.chat.messages.pending.UpdatePendingMessageStateRequest
import mega.privacy.android.domain.entity.chat.messages.pending.UpdatePendingMessageTransferTagRequest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.TransferAppData
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.entity.transfer.pendingMessageIds
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.chat.message.AttachNodeWithPendingMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.UpdatePendingMessageUseCase
import mega.privacy.android.domain.usecase.file.IsPdfFileUseCase
import mega.privacy.android.domain.usecase.transfers.uploads.SetNodeAttributesAfterUploadUseCase
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Use case to handle chat transfer events
 */
class HandleChatTransferEventsUseCase @Inject constructor(
    private val attachNodeWithPendingMessageUseCase: AttachNodeWithPendingMessageUseCase,
    private val updatePendingMessageUseCase: UpdatePendingMessageUseCase,
    private val setNodeAttributesAfterUploadUseCase: SetNodeAttributesAfterUploadUseCase,
    private val isPdfFileUseCase: IsPdfFileUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : IHandleTransferEventUseCase {
    /**
     * Invoke
     */
    override suspend operator fun invoke(vararg events: TransferEvent) {
        val chatEvents = events.filter { it.transfer.transferType == TransferType.CHAT_UPLOAD }
        if (chatEvents.isEmpty()) return

        //update transfer uniqueId on Start event
        chatEvents
            .filterIsInstance<TransferEvent.TransferStartEvent>()
            .flatMap {
                it.transfer.pendingMessageIds()?.map { pendingMessageId ->
                    UpdatePendingMessageTransferTagRequest(
                        pendingMessageId = pendingMessageId,
                        transferUniqueId = it.transfer.uniqueId,
                        state = PendingMessageState.UPLOADING
                    )
                } ?: emptyList()
            }
            .takeIf { it.isNotEmpty() }
            ?.let {
                updatePendingMessageUseCase(*it.toTypedArray())
            }
        //once uploaded, attach the node to the chat
        chatEvents
            .filterIsInstance<TransferEvent.TransferFinishEvent>()
            .forEach { finishEvent ->
                val pendingMessageIds = finishEvent.transfer.pendingMessageIds()
                    ?: return@forEach
                if (finishEvent.error != null) {
                    pendingMessageIds.forEach {
                        updateState(it, PendingMessageState.ERROR_UPLOADING)
                    }
                    return@forEach
                }
                val transfer = finishEvent.transfer
                val nodeId = NodeId(transfer.nodeHandle)
                val uriPath = transfer.appData
                    .filterIsInstance<TransferAppData.OriginalUriPath>()
                    .firstOrNull()?.originalUriPath ?: UriPath(transfer.localPath)
                // Create the thumbnail and preview of the file and set them on the uploaded node.
                val nodeAttributesJob = applicationScope.launch {
                    withContext(NonCancellable) {
                        runCatching {
                            setNodeAttributesAfterUploadUseCase(
                                nodeHandle = transfer.nodeHandle,
                                uriPath = uriPath,
                                appData = transfer.appData,
                            )
                        }
                    }
                }
                if (runCatching { isPdfFileUseCase(uriPath) }.getOrDefault(false)) {
                    // The message stores the node attributes at attach time and never updates them,
                    // so wait for the PDF thumbnail and preview.
                    applicationScope.launch {
                        withTimeoutOrNull(PDF_NODE_ATTRIBUTES_TIMEOUT) { nodeAttributesJob.join() }
                        runCatching { attachNode(pendingMessageIds, nodeId) }
                    }
                } else {
                    attachNode(pendingMessageIds, nodeId)
                }
            }
        //mark as error if it's a temporary error (typically an over quota error)
        chatEvents
            .filterIsInstance<TransferEvent.TransferTemporaryErrorEvent>()
            .flatMap {
                it.transfer.pendingMessageIds()?.map { pendingMessageId ->
                    UpdatePendingMessageStateRequest(
                        pendingMessageId = pendingMessageId,
                        state = PendingMessageState.ERROR_UPLOADING
                    )
                } ?: emptyList()
            }
            .takeIf { it.isNotEmpty() }
            ?.let {
                updatePendingMessageUseCase(*it.toTypedArray())
            }
    }

    private suspend fun attachNode(pendingMessageIds: List<Long>, nodeId: NodeId) {
        pendingMessageIds.forEach { pendingMessageId ->
            runCatching {
                attachNodeWithPendingMessageUseCase(pendingMessageId, nodeId)
            }.onFailure {
                updateState(pendingMessageId, PendingMessageState.ERROR_ATTACHING)
            }
        }
    }

    private suspend fun updateState(
        pendingMessageId: Long,
        state: PendingMessageState,
    ) {
        updatePendingMessageUseCase(UpdatePendingMessageStateRequest(pendingMessageId, state))
    }

    private companion object {
        /**
         * Maximum wait for the PDF thumbnail and preview, to avoid an endless wait on the SDK.
         */
        val PDF_NODE_ATTRIBUTES_TIMEOUT = 30.seconds
    }
}
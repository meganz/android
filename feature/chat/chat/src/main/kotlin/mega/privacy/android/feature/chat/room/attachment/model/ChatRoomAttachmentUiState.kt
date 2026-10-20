package mega.privacy.android.feature.chat.room.attachment.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent

/**
 * State of the attachments that the user sends to a chat room.
 *
 * @property transferEvent Upload to hand over to the transfer handler. The transfer handler shows
 * all the messages about the upload, so the screen must not show its own.
 * @property attachNodesFailedEvent Raised when one or more cloud drive files could not be sent to
 * the chat.
 */
@Stable
data class ChatRoomAttachmentUiState(
    val transferEvent: StateEventWithContent<TransferTriggerEvent>,
    val attachNodesFailedEvent: StateEvent,
)

package mega.privacy.android.feature.chat.room.composer.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent

/**
 * State of the message composer of the chat room.
 */
@Stable
sealed interface ChatComposerUiState {

    /**
     * The chat room is still being resolved.
     */
    data object Loading : ChatComposerUiState

    /**
     * The chat room could not be resolved, so the composer does not show.
     */
    data object Unavailable : ChatComposerUiState

    /**
     * The composer of the resolved chat room.
     *
     * @property canWrite True when the user can send messages to the chat room now: the
     * permission of the user allows writing and the app is not in Offline Mode. A message cannot
     * be sent without a connection, so the composer shows only when this is true.
     * @property title Title of the chat room, for the placeholder of the text field.
     * @property isNoteToSelf True when the chat room is the note to self chat, which has a
     * different placeholder.
     * @property editingMessage The message that the user edits, or null when the user does not
     * edit a message.
     * @property usersTyping First names of the other participants that type now, in the order
     * they started to type.
     * @property isGeolocationEnabled True when the user has enabled geolocation for location
     * messages.
     * @property areTransfersPaused True when the transfers are paused, so the attachments that
     * the user sends wait until the transfers resume.
     * @property textToApplyEvent Carries the text that the screen must put in the text field: the
     * restored draft, the content of the message to edit, or an empty text when the edit closes.
     * @property messageCannotBeEditedEvent Triggered when a message could not be edited.
     * @property transferEvent Carries the upload of a recorded voice clip, which the transfers
     * implementation starts.
     */
    data class Data(
        val canWrite: Boolean,
        val title: String,
        val isNoteToSelf: Boolean,
        val editingMessage: EditingMessage?,
        val usersTyping: ImmutableList<String>,
        val isGeolocationEnabled: Boolean,
        val areTransfersPaused: Boolean,
        val textToApplyEvent: StateEventWithContent<String>,
        val messageCannotBeEditedEvent: StateEvent,
        val transferEvent: StateEventWithContent<TransferTriggerEvent>,
    ) : ChatComposerUiState
}

/**
 * Message that the user edits in the composer.
 *
 * @property messageId Id of the message.
 * @property content Text of the message before the edit.
 */
data class EditingMessage(
    val messageId: Long,
    val content: String,
)

package mega.privacy.android.feature.chat.room.actions.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent

/**
 * State of the actions on the messages of the chat room.
 */
@Stable
sealed interface ChatRoomActionsUiState {

    /**
     * The state is still being resolved.
     */
    data object Loading : ChatRoomActionsUiState

    /**
     * The state of the actions.
     *
     * @property areTransfersPaused True if the transfers are paused. The actions that apply to a
     * pending attachment depend on it.
     * @property actionEvent Carries what the screen must do for a message action.
     * @property messageEvent Carries the outcome of a message action that the screen shows.
     * @property transferEvent Carries a download of the files of messages, which the transfers
     * implementation starts. The transfer handler shows all the messages about the download.
     */
    data class Data(
        val areTransfersPaused: Boolean,
        val actionEvent: StateEventWithContent<ChatRoomActionEvent>,
        val messageEvent: StateEventWithContent<ChatRoomActionMessage>,
        val transferEvent: StateEventWithContent<TransferTriggerEvent>,
    ) : ChatRoomActionsUiState
}

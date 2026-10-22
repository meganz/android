package mega.privacy.android.feature.chat.room.actions.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction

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
     * @property reactionsInfo The reactions that the reactions information sheet shows, or null
     * when the sheet is not shown.
     * @property actionEvent Carries what the screen must do for a message action.
     * @property messageEvent Carries the outcome of a message action that the screen shows.
     * @property transferEvent Carries a download of the files of messages, which the transfers
     * implementation starts. The transfer handler shows all the messages about the download.
     */
    data class Data(
        val areTransfersPaused: Boolean,
        val reactionsInfo: ReactionsInfo?,
        val actionEvent: StateEventWithContent<ChatRoomActionEvent>,
        val messageEvent: StateEventWithContent<ChatRoomActionMessage>,
        val transferEvent: StateEventWithContent<TransferTriggerEvent>,
    ) : ChatRoomActionsUiState
}

/**
 * The reactions of a message, with the names of the users who gave them.
 *
 * @property initialReaction The reaction that the sheet shows first.
 * @property reactions The reactions of the message. The name of each user is the full name.
 * @property myUserHandle Handle of the current user, so that the sheet can mark the reactions of
 * the current user. Null if the handle could not be resolved.
 */
data class ReactionsInfo(
    val initialReaction: String,
    val reactions: ImmutableList<UIReaction>,
    val myUserHandle: Long?,
)

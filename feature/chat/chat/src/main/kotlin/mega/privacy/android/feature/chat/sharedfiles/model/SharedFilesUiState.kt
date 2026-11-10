package mega.privacy.android.feature.chat.sharedfiles.model

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.chat.files.model.ForwardMessagesResult

/**
 * State of the chat shared files screen.
 */
@Stable
sealed interface SharedFilesUiState {

    /**
     * The chat or its first page of shared files is still loading.
     */
    data object Loading : SharedFilesUiState

    /**
     * The chat could not be found, so there is nothing to show and the screen closes.
     */
    data object Unavailable : SharedFilesUiState

    /**
     * The loaded shared files.
     *
     * @property items Attachment messages, newest first.
     * @property hasMore Whether older attachment messages can still be loaded.
     * @property isLoadingMore Whether older attachment messages are being loaded.
     * @property availableActions Actions the chat allows on its shared files.
     * @property transferEvent Download to hand over to the transfer handler.
     * @property nameCollisionEvent Files that could not be imported because the target folder
     * already has a node with the same name.
     * @property actionResultEvent Outcome of an action to report to the user.
     * @property paywallEvent Raised instead of an action because the account is over its storage
     * quota.
     * @property openFileEvent How to open the file that the user clicked.
     */
    data class Data(
        val items: ImmutableList<SharedFileMessage>,
        val hasMore: Boolean,
        val isLoadingMore: Boolean,
        val availableActions: SharedFilesAvailableActions,
        val transferEvent: StateEventWithContent<TransferTriggerEvent>,
        val nameCollisionEvent: StateEventWithContent<List<NodeNameCollision.Chat>>,
        val actionResultEvent: StateEventWithContent<SharedFilesActionResult>,
        val paywallEvent: StateEvent,
        val openFileEvent: StateEventWithContent<SharedFileOpening>,
    ) : SharedFilesUiState {

        /**
         * Whether the given messages can be deleted: the chat allows it and the current user
         * sent every one of them while they can still be deleted.
         *
         * @param messageIds Ids of the selected messages.
         */
        fun canDelete(messageIds: Collection<Long>): Boolean {
            if (!availableActions.canDelete || messageIds.isEmpty()) return false
            val selected = items.filter { it.messageId in messageIds }
            return selected.size == messageIds.toSet().size &&
                    selected.all { it.isMine && it.isDeletable }
        }
    }
}

/**
 * Actions the chat allows on its shared files.
 *
 * @property canDownload Whether files can be downloaded to the device.
 * @property canSaveOffline Whether a file can be made available offline.
 * @property canImport Whether files can be imported to the cloud drive.
 * @property canForward Whether messages can be forwarded to other chats.
 * @property canDelete Whether own deletable messages can be deleted. See
 * [SharedFilesUiState.Data.canDelete] for a given selection.
 */
@Stable
data class SharedFilesAvailableActions(
    val canDownload: Boolean,
    val canSaveOffline: Boolean,
    val canImport: Boolean,
    val canForward: Boolean,
    val canDelete: Boolean,
)

/**
 * Outcome of an action on the shared files.
 */
@Stable
sealed interface SharedFilesActionResult {

    /**
     * Files were copied to the cloud drive.
     *
     * @property result Result of the copy.
     */
    data class Imported(val result: MoveRequestResult) : SharedFilesActionResult

    /**
     * Files could not be imported.
     */
    data object ImportFailed : SharedFilesActionResult

    /**
     * Messages were forwarded, or some or all of them could not be forwarded.
     *
     * @property result Result of forwarding the messages.
     */
    data class Forwarded(val result: ForwardMessagesResult) : SharedFilesActionResult

    /**
     * Messages could not be forwarded.
     */
    data object ForwardFailed : SharedFilesActionResult

    /**
     * Messages could not be deleted.
     */
    data object DeleteFailed : SharedFilesActionResult

    /**
     * The file is already available offline, so it is not downloaded again.
     */
    data object AlreadyAvailableOffline : SharedFilesActionResult
}

/**
 * How to open the file of a message that the user clicked.
 */
@Stable
sealed interface SharedFileOpening {

    /**
     * A viewer in the app opens the file.
     *
     * @property destination Destination of the viewer.
     */
    data class Viewer(val destination: NavKey) : SharedFileOpening

    /**
     * No viewer in the app can open the file, so the options of the file show instead.
     *
     * @property messageId Id of the message with the file.
     */
    data class Options(val messageId: Long) : SharedFileOpening
}

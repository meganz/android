package mega.privacy.android.app.presentation.folderlink.model

import android.content.Intent
import androidx.annotation.StringRes
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.app.presentation.data.NodeUIItem
import mega.privacy.android.domain.entity.node.NameCollision
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent

/**
 * Data class defining the state of [mega.privacy.android.app.presentation.folderlink.FolderLinkViewModel]
 *
 * @property isInitialState             Whether it is initial state
 * @property url                        Url of the folder
 * @property shareUrl                   Url of the folder to share, in the new link format
 * @property folderSubHandle            Handle of the folder link
 * @property isLoginComplete            Whether is login is successfully completed
 * @property isNodesFetched             Whether nodes are fetched
 * @property hasDbCredentials           Whether db credentials are valid
 * @property hasMediaItem               Whether current folder has any image/video
 * @property nodesList                  List of nodes to show
 * @property rootNode                   Root node
 * @property parentNode                 Parent node of the nodes shown
 * @property currentViewType            Whether list or grid view
 * @property title                      Title of the folder
 * @property selectedNodeCount          Count of nodes selected
 * @property askForDecryptionKeyDialogEvent  Event to show AskForDecryptionDialog
 * @property collisionsEvent            Event with list of nodes with existing names
 * @property copyResultEvent            Event to show on successful copy text or error
 * @property finishActivityEvent        Event to finish the activity
 * @property openFile                   State to handle file opening
 * @property openFileNodeEvent          State to handle open a file node
 * @property downloadEvent              Event to download nodes with DownloadsWorker
 * @property importNode                 Node to import
 * @property selectImportLocation       State to open location selection
 * @property snackbarMessageContent     State to show snackbar message
 * @property openMoreOption             State to open more option bottom sheet
 * @property moreOptionNode             Node to show more options for
 * @property showStorageQuotaWarning   Whether to show the storage quota warning
 * @property snackBarMessage            String id of content for snack bar
 * @property shouldShowAdsForLink       Whether ads should be shown for the link
 * @property errorState                 Error state of the folder link
 */
data class FolderLinkState(
    val isInitialState: Boolean = true,
    val url: String? = null,
    val shareUrl: String? = null,
    val folderSubHandle: String? = null,
    val isLoginComplete: Boolean = false,
    val isNodesFetched: Boolean = false,
    val hasDbCredentials: Boolean = false,
    val hasMediaItem: Boolean = false,
    val nodesList: List<NodeUIItem<TypedNode>> = listOf(),
    val rootNode: TypedFolderNode? = null,
    val parentNode: TypedFolderNode? = null,
    val currentViewType: ViewType = ViewType.LIST,
    val title: String = "",
    val selectedNodeCount: Int = 0,
    val importNode: TypedNode? = null,
    @StringRes val snackBarMessage: Int = -1,
    val moreOptionNode: NodeUIItem<TypedNode>? = null,
    val showStorageQuotaWarning: Boolean = false,
    val finishActivityEvent: StateEvent = consumed,
    val askForDecryptionKeyDialogEvent: StateEvent = consumed,
    val selectImportLocation: StateEvent = consumed,
    val openMoreOption: StateEvent = consumed,
    val collisionsEvent: StateEventWithContent<List<NameCollision>> = consumed(),
    val copyResultEvent: StateEventWithContent<Pair<String?, Throwable?>> = consumed(),
    val openFile: StateEventWithContent<Intent> = consumed(),
    val openFileNodeEvent: StateEventWithContent<NodeUIItem<TypedNode>> = consumed(),
    val downloadEvent: StateEventWithContent<TransferTriggerEvent.DownloadTriggerEvent> = consumed(),
    val snackbarMessageContent: StateEventWithContent<String> = consumed(),
    val shouldShowAdsForLink: Boolean = false,
    val errorState: LinkErrorState = LinkErrorState.NoError,
) {

    /**
     * Whether the folder link is in loading state
     */
    val isLoading: Boolean
        get() = errorState == LinkErrorState.NoError && !isNodesFetched

    /**
     * Whether to show toolbar and bottom bar actions
     */
    val showContentActions: Boolean
        get() = errorState == LinkErrorState.NoError && isNodesFetched

    /**
     * Whether the folder currently shown is the one the link points at.
     */
    val isRootFolder: Boolean
        get() = rootNode?.id != null && parentNode?.id == rootNode?.id

    /**
     * Whether to show the actions that operate on the folder being shown.
     *
     * A folder whose key could not be decrypted has nothing to offer: downloading and importing
     * are refused and the options sheet opens empty, so the controls are hidden rather than left
     * inert.
     */
    val showDecryptedActions: Boolean
        get() = showContentActions && parentNode?.isNodeKeyDecrypted == true

    /**
     * Whether to show the toolbar share action.
     *
     * Sharing always sends the folder link itself, never the folder currently open, so the action
     * only makes sense at the root. Deeper in the tree it would silently share something other
     * than what the user is looking at.
     */
    val showShareAction: Boolean
        get() = showDecryptedActions && isRootFolder
}

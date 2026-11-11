package mega.privacy.android.core.nodecomponents.action

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent

/**
 * Handle node action click for m3
 *
 * @param imageNodeIds The IDs of the nodes that the image viewer pages through, in display
 * order. When null, the image viewer pages through the images in the parent folder.
 * @param resumeFromSavedPosition Whether an opened audio item resumes from its saved position
 * whatever its length and however close to the end it was left, as long as a position was kept.
 * Set it where the user asked to continue where they left off.
 */
@Composable
fun HandleNodeAction3(
    typedFileNode: TypedFileNode,
    onNavigate: (NavKey) -> Unit,
    onActionHandled: () -> Unit,
    nodeSourceData: NodeSourceData,
    snackBarHostState: SnackbarHostState? = LocalSnackBarHostState.current,
    coroutineScope: CoroutineScope,
    onDownloadEvent: (TransferTriggerEvent) -> Unit = {},
    sortOrder: SortOrder = SortOrder.ORDER_NONE,
    isMediaQueueAvailable: Boolean = true,
    imageNodeIds: List<Long>? = null,
    resumeFromSavedPosition: Boolean = false,
) {
    val nodeActionsViewModel: NodeActionHandlerViewModel = hiltViewModel()
    BaseHandleNodeAction(
        typedFileNode = typedFileNode,
        isLinkNode = nodeSourceData.isPublicLinkSource(),
        showSnackbar = { message ->
            coroutineScope.launch {
                snackBarHostState?.showAutoDurationSnackbar(message)
            }
        },
        onActionHandled = onActionHandled,
        onOpenFileContent = { content: FileNodeContent ->
            nodeActionsViewModel.getFileNodeContentNavKey(
                content = content,
                fileNode = typedFileNode,
                nodeSourceData = nodeSourceData,
                sortOrder = sortOrder,
                isMediaQueueAvailable = isMediaQueueAvailable,
                imageNodeIds = imageNodeIds,
                resumeFromSavedPosition = resumeFromSavedPosition,
            )?.let { navKey ->
                onNavigate(navKey)
            }
        },
        onDownloadEvent = onDownloadEvent,
    )
}


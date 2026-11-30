package mega.privacy.android.app.presentation.imagepreview.model

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.AccountType
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NameCollision
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent

internal data class ImagePreviewState(
    val isInitialized: Boolean = false,
    val imageNodes: List<ImageNode> = emptyList(),
    val currentImageNode: ImageNode? = null,
    val currentImageNodeIndex: Int = 0,
    val isCurrentImageNodeAvailableOffline: Boolean = false,
    val showAppBar: Boolean = true,
    val inFullScreenMode: Boolean = false,
    val resultMessage: String = "",
    val copyMoveException: Throwable? = null,
    val nameCollision: NameCollision? = null,
    val transferEvent: StateEventWithContent<TransferTriggerEvent> = consumed(),
    val showDeletedMessage: Boolean = false,
    val accountType: AccountType? = null,
    val isHiddenNodesOnboarded: Boolean? = null,
    val isBusinessAccountExpired: Boolean = false,
    val isOnline: Boolean = false,
    val openPhotoEditorEvent: StateEventWithContent<PhotoEditorRequest> = consumed(),
    val isFromLink: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isFromOffline: Boolean = false,
    val showVideoEditorTooltip: Boolean = false,
    val totalImageCount: Int? = null,
    val removedImageCount: Int = 0,
    val anchorImageNodeId: Long? = null,
    val anchorImagePath: String? = null,
    val isToolbarRevampEnabled: Boolean = false,
) {
    val isPaginated = totalImageCount != null
    val pageCount = totalImageCount ?: imageNodes.size
    val hasNoContent = if (isPaginated) totalImageCount == 0 else imageNodes.isEmpty()
}
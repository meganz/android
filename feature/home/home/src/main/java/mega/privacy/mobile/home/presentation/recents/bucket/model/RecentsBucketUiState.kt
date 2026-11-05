package mega.privacy.mobile.home.presentation.recents.bucket.model

import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.nodes.model.NodeViewItem

/**
 * UI state for RecentsBucketScreen
 *
 * @param items list of node items in the bucket
 * @param isLoading true if loading
 * @param fileCount number of files in the bucket
 * @param timestamp timestamp of the bucket
 * @param parentFolderName localized name of the parent folder
 * @param parentFolderHandle handle of the parent folder
 * @param nodeSourceType source type of the nodes
 * @param isSharedSource whether [nodeSourceType] is a shared source
 * @param excludeSensitives whether sensitive items are excluded
 * @param isHiddenNodesEnabled whether the hidden nodes feature is enabled
 * @param showHiddenNodes whether to show hidden (sensitive) nodes
 * @param isOfflineMode true if the app is in offline mode
 * @param navigateBack event to navigate back
 */
data class RecentsBucketUiState(
    val items: List<NodeViewItem<TypedNode>> = emptyList(),
    val isMediaBucket: Boolean = false,
    val isLoading: Boolean = true,
    val fileCount: Int = 0,
    val timestamp: Long = 0L,
    val parentFolderName: LocalizedText = LocalizedText.Literal(""),
    val parentFolderHandle: Long = -1L,
    val nodeSourceType: NodeSourceType,
    val isSharedSource: Boolean,
    val isHiddenNodesEnabled: Boolean = false,
    val showHiddenNodes: Boolean = false,
    val isOfflineMode: Boolean = false,
    val navigateBack: StateEvent = consumed,
) {

    /**
     * True if there are no visible items and not loading
     */
    val isEmpty = items.isEmpty() && !isLoading

    /**
     * Returns a list of current node ids in the bucket.
     */
    val nodeIds: List<Long>
        get() = items.map { it.node.id.longValue }

    /**
     * Whether sensitive items are excluded from the bucket.
     */
    val excludeSensitives: Boolean = isHiddenNodesEnabled && !showHiddenNodes

}
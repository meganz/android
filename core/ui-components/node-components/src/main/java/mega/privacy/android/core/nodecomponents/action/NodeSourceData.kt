package mega.privacy.android.core.nodecomponents.action

import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Represents the source type of a node with some data based on context
 */
sealed class NodeSourceData(
    open val nodeSourceType: NodeSourceType,
) {
    /**
     * Recents bucket node source type with required data
     */
    data class RecentsBucket(
        val bucketId: String,
        val nodeIds: List<Long>,
        val isInShare: Boolean,
    ) : NodeSourceData(
        nodeSourceType = NodeSourceType.RECENTS_BUCKET
    )

    /**
     * Search node source type with the IDs the media player queues, in display order
     */
    data class Search(val nodeIds: List<Long>) : NodeSourceData(
        nodeSourceType = NodeSourceType.SEARCH
    )

    /**
     * Folder link node source type with the public folder link URL
     */
    data class FolderLink(val url: String? = null) : NodeSourceData(
        nodeSourceType = NodeSourceType.FOLDER_LINK
    )

    /**
     * File link node source type with required data
     */
    data class FileLink(
        val url: String,
    ) : NodeSourceData(
        nodeSourceType = NodeSourceType.FILE_LINK
    )

    /**
     * Default node source type that doesn't require any additional data
     */
    data class Default(
        override val nodeSourceType: NodeSourceType,
    ) : NodeSourceData(
        nodeSourceType = nodeSourceType
    )

    /**
     * Determines if the node source is a public link
     */
    fun isPublicLinkSource() = this is FolderLink || this is FileLink
}

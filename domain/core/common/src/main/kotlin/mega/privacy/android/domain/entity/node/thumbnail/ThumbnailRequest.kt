package mega.privacy.android.domain.entity.node.thumbnail

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.uri.UriPath

/**
 * data to load thumbnail
 */
sealed interface ThumbnailData

/**
 * Thumbnail request
 *
 * @property id handle of node
 * @property isPublicNode is public node
 */
data class ThumbnailRequest(val id: NodeId, val isPublicNode: Boolean = false) : ThumbnailData {
    companion object {
        /**
         * Create a ThumbnailRequest from a handle
         */
        @JvmStatic
        fun fromHandle(handle: Long) = ThumbnailRequest(NodeId(handle))
    }
}

/**
 * Chat thumbnail request
 *
 * @property chatId handle of chat
 * @property messageId handle of message
 */
data class ChatThumbnailRequest(val chatId: Long, val messageId: Long) : ThumbnailData

/**
 * Thumbnail from Uri request
 */
data class ThumbnailUriRequest(val uri: UriPath) : ThumbnailData

/**
 * Preview request
 *
 * Loads the node preview instead of its thumbnail, for screens that draw the image far larger
 * than the 200x200 pixels a thumbnail holds.
 *
 * @property id handle of node
 * @property isPublicNode is public node
 */
data class PreviewRequest(val id: NodeId, val isPublicNode: Boolean = false) : ThumbnailData {
    companion object {
        /**
         * Create a PreviewRequest from a handle
         */
        fun fromHandle(handle: Long, isPublicNode: Boolean = false) =
            PreviewRequest(NodeId(handle), isPublicNode)
    }
}

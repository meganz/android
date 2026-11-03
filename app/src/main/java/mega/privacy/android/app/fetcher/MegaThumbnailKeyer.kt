package mega.privacy.android.app.fetcher

import coil3.key.Keyer
import coil3.memory.MemoryCache
import coil3.request.Options
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.thumbnail.ChatThumbnailRequest
import mega.privacy.android.domain.entity.node.thumbnail.PreviewRequest
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailUriRequest

/**
 * Mega thumbnail keyer to build the key for MegaNode thumbnail in the memory cache
 *
 */
internal object MegaThumbnailKeyer : Keyer<ThumbnailData> {
    override fun key(data: ThumbnailData, options: Options): String = when (data) {
        is ThumbnailRequest -> "${thumbnailKeyPrefix(data.id)}${options.size}"
        is ChatThumbnailRequest -> "${data.chatId}-${data.messageId}-${options.size}"
        is ThumbnailUriRequest -> data.uri.value
        is PreviewRequest -> "${previewKeyPrefix(data.id)}${options.size}"
    }

    /**
     * Removes the memory cache entries of [node] because its thumbnail or preview changed on the
     * server. A [MediaThumbnailKeyer] key starts with the same node id prefix, so the Photos entries
     * of the node are removed too. An entry keyed by a file path, such as a [ThumbnailUriRequest]
     * entry, is matched by the [Node.base64Id] in that path.
     */
    fun removeEntriesOf(node: Node, memoryCache: MemoryCache) {
        memoryCache.keys.toList()
            .filter {
                it.key.startsWith(thumbnailKeyPrefix(node.id))
                        || it.key.startsWith(previewKeyPrefix(node.id))
                        || it.key.contains(node.base64Id)
            }
            .forEach { memoryCache.remove(it) }
    }

    private fun thumbnailKeyPrefix(id: NodeId) = "${id.longValue}-"

    private fun previewKeyPrefix(id: NodeId) = "preview-${id.longValue}-"
}

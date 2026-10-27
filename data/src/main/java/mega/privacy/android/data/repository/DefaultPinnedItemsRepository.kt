package mega.privacy.android.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import mega.privacy.android.data.extensions.getRequestListener
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.handles.MegaHandleListMapper
import mega.privacy.android.data.mapper.home.PinnedHomeItemMapper
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.PinnedItemsRepository
import javax.inject.Inject

/**
 * Implementation of [PinnedItemsRepository] backed by the SDK's pinned items user attribute.
 */
internal class DefaultPinnedItemsRepository @Inject constructor(
    private val megaApiGateway: MegaApiGateway,
    private val pinnedHomeItemMapper: PinnedHomeItemMapper,
    private val megaHandleListMapper: MegaHandleListMapper,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : PinnedItemsRepository {

    override suspend fun getPinnedItems(): List<PinnedHomeItem> = withContext(ioDispatcher) {
        // The list belongs to the request, which can be released once the callback returns.
        val pinnedItems = suspendCancellableCoroutine { continuation ->
            val listener = continuation.getRequestListener("getPinnedItems") { request ->
                request.megaPinnedItemList?.let { megaApiGateway.pinnedItemListToArray(it) }
                    .orEmpty()
            }
            megaApiGateway.getPinnedItems(listener)
        }
        pinnedItems.map { pinnedHomeItemMapper(it) }
    }

    override suspend fun pinNode(nodeId: NodeId) = withContext(ioDispatcher) {
        suspendCancellableCoroutine { continuation ->
            val listener = continuation.getRequestListener("pinNode") {}
            megaApiGateway.pinNode(nodeId.longValue, listener)
        }
    }

    override suspend fun unpinNode(nodeId: NodeId) = withContext(ioDispatcher) {
        suspendCancellableCoroutine { continuation ->
            val listener = continuation.getRequestListener("unpinNode") {}
            megaApiGateway.unpinNode(nodeId.longValue, listener)
        }
    }

    override suspend fun setPinnedItems(nodeIds: List<NodeId>) = withContext(ioDispatcher) {
        val handles = requireNotNull(megaHandleListMapper(nodeIds.map { it.longValue })) {
            "Unable to create a MegaHandleList"
        }
        suspendCancellableCoroutine { continuation ->
            val listener = continuation.getRequestListener("resetPinnedItems") {}
            megaApiGateway.resetPinnedItems(handles, listener)
        }
    }
}

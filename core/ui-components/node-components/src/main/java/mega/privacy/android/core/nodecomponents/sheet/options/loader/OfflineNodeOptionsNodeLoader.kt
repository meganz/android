package mega.privacy.android.core.nodecomponents.sheet.options.loader

import mega.privacy.android.core.nodecomponents.mapper.OfflineTypedNodeMapper
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.usecase.offline.GetOfflineFileInformationByIdUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Loads the node of an offline file.
 *
 * The node is loaded from the cloud first, so that the sheet shows the cloud actions while the
 * node still exists in the current user's account. When the cloud lookup returns null, the node
 * is loaded from the offline information on the device. The fallback also runs when the cloud
 * lookup fails.
 */
class OfflineNodeOptionsNodeLoader @Inject constructor(
    private val cloudNodeOptionsNodeLoader: CloudNodeOptionsNodeLoader,
    private val getOfflineFileInformationByIdUseCase: GetOfflineFileInformationByIdUseCase,
    private val offlineTypedNodeMapper: OfflineTypedNodeMapper,
) : NodeOptionsNodeLoader {

    override val supportedSourceTypes = setOf(NodeSourceType.OFFLINE)

    override suspend fun load(request: NodeOptionsNodeRequest): NodeOptionsNode? =
        cloudNodeOptionsNodeLoader.load(request) ?: loadOfflineNode(request)

    private suspend fun loadOfflineNode(request: NodeOptionsNodeRequest): NodeOptionsNode? =
        runCatching { getOfflineFileInformationByIdUseCase(request.nodeId) }
            .onFailure {
                Timber.e(it, "Failed to load offline file information for nodeId=${request.nodeId}")
            }
            .getOrNull()
            ?.let(offlineTypedNodeMapper::invoke)
            ?.let { NodeOptionsNode(node = it, isOwnedByAnotherUser = false) }
}

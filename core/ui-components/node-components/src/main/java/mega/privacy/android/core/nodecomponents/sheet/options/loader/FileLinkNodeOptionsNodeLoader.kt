package mega.privacy.android.core.nodecomponents.sheet.options.loader

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.domain.usecase.node.publiclink.MapTypedNodeToPublicLinkUseCase
import javax.inject.Inject

/**
 * Loads the node of a file link.
 *
 * When [NodeOptionsNodeRequest.publicLinkUrl] is set, the node is loaded from the link and
 * wrapped as a public link node, so that the actions copy it with the public link use cases.
 * Otherwise the node is loaded by its id, because the file can also be in the current user's
 * account.
 */
class FileLinkNodeOptionsNodeLoader @Inject constructor(
    private val getPublicNodeUseCase: GetPublicNodeUseCase,
    private val mapTypedNodeToPublicLinkUseCase: MapTypedNodeToPublicLinkUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
) : NodeOptionsNodeLoader {

    override val supportedSourceTypes = setOf(NodeSourceType.FILE_LINK)

    override suspend fun load(request: NodeOptionsNodeRequest): NodeOptionsNode? =
        runCatching {
            val publicLinkUrl = request.publicLinkUrl
            if (!publicLinkUrl.isNullOrBlank()) {
                mapTypedNodeToPublicLinkUseCase(getPublicNodeUseCase(publicLinkUrl))
            } else {
                getNodeByIdUseCase(request.nodeId)
            }
        }.getOrNull()?.let { NodeOptionsNode(node = it, isOwnedByAnotherUser = false) }
}

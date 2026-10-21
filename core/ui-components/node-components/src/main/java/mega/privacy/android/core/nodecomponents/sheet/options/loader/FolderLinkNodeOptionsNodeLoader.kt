package mega.privacy.android.core.nodecomponents.sheet.options.loader

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeFromSerializedDataUseCase
import mega.privacy.android.domain.usecase.node.GetPublicNodeByIdUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Loads the node of a folder link by its id. When the id lookup returns null, the node is loaded
 * from [NodeOptionsNodeRequest.serializedData].
 */
class FolderLinkNodeOptionsNodeLoader @Inject constructor(
    private val getPublicNodeByIdUseCase: GetPublicNodeByIdUseCase,
    private val getPublicNodeFromSerializedDataUseCase: GetPublicNodeFromSerializedDataUseCase,
) : NodeOptionsNodeLoader {

    override val supportedSourceTypes = setOf(NodeSourceType.FOLDER_LINK)

    override suspend fun load(request: NodeOptionsNodeRequest): NodeOptionsNode? =
        runCatching {
            getPublicNodeByIdUseCase(request.nodeId) ?: run {
                Timber.d("getPublicNodeByIdUseCase returned null for nodeId=${request.nodeId}, trying serializedData fallback")
                request.serializedData?.let { getPublicNodeFromSerializedDataUseCase(it) }
            }
        }.getOrNull()?.let { NodeOptionsNode(node = it, isOwnedByAnotherUser = false) }
}

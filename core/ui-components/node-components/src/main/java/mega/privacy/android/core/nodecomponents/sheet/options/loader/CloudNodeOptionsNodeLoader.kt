package mega.privacy.android.core.nodecomponents.sheet.options.loader

import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeOptionsNodeLoaderSources
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import javax.inject.Inject

/**
 * Loads a node of the current user's account by its id.
 *
 * @property supportedSourceTypes The sources that use cloud loading. Each module adds its sources
 * to the [CloudNodeOptionsNodeLoaderSources] multibinding.
 */
class CloudNodeOptionsNodeLoader @Inject constructor(
    @CloudNodeOptionsNodeLoaderSources
    override val supportedSourceTypes: Set<@JvmSuppressWildcards NodeSourceType>,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
) : NodeOptionsNodeLoader {

    override suspend fun load(request: NodeOptionsNodeRequest): NodeOptionsNode? = runCatching {
        getNodeByIdUseCase(
            id = request.nodeId,
            excludeSensitives = request.excludeSensitives,
        )
    }.getOrNull()?.let { NodeOptionsNode(node = it, isOwnedByAnotherUser = false) }
}

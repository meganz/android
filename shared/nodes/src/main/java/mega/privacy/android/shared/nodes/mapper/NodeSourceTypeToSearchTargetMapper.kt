package mega.privacy.android.shared.nodes.mapper

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import javax.inject.Inject

/**
 * Maps a [NodeSourceType] to the [SearchTarget] used when searching that source.
 */
class NodeSourceTypeToSearchTargetMapper @Inject constructor(
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
) {
    /**
     * @param nodeSourceType source type for nodes leading to search
     */
    operator fun invoke(nodeSourceType: NodeSourceType): SearchTarget =
        nodeSourcePolicyRegistry[nodeSourceType].searchTarget
}

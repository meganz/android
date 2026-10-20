package mega.privacy.android.core.nodecomponents.mapper

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import javax.inject.Inject

/**
 * Mapper to Map [mega.privacy.android.domain.entity.node.NodeSourceType] to the legacy
 * [NodeSourceTypeInt] adapter constant
 */
class NodeSourceTypeToViewTypeMapper @Inject constructor(
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
) {

    /**
     * invoke
     * @param nodeSourceType [mega.privacy.android.domain.entity.node.NodeSourceType]
     * @return The [NodeSourceUiPolicy.legacyViewType] of the source, or null if the source has no
     * legacy adapter
     */
    operator fun invoke(nodeSourceType: NodeSourceType): Int? =
        nodeSourceUiPolicyRegistry[nodeSourceType].legacyViewType
}

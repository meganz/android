package mega.privacy.android.shared.nodes.policy

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy

/**
 * Gives the [NodeSourceUiPolicy] of each [NodeSourceType] that the app knows.
 */
interface NodeSourceUiPolicyRegistry {

    /**
     * All registered policies, one for each [NodeSourceType].
     */
    val all: Set<NodeSourceUiPolicy>

    /**
     * Returns the policy of [type].
     *
     * @throws IllegalStateException if no module contributes a policy for [type]
     */
    operator fun get(type: NodeSourceType): NodeSourceUiPolicy
}

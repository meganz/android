package mega.privacy.android.domain.node

import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Gives the [NodeSourcePolicy] of each [NodeSourceType] that the app knows.
 */
interface NodeSourcePolicyRegistry {

    /**
     * All registered policies, one for each [NodeSourceType].
     */
    val all: Set<NodeSourcePolicy>

    /**
     * Returns the policy of [type].
     *
     * @throws IllegalStateException if no module contributes a policy for [type]
     */
    operator fun get(type: NodeSourceType): NodeSourcePolicy
}

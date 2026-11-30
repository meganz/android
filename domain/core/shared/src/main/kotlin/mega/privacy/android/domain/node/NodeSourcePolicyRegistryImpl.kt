package mega.privacy.android.domain.node

import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of [NodeSourcePolicyRegistry] that indexes the policies contributed to the
 * dependency graph.
 *
 * The registry fails fast and never returns a default policy, because a silent default lets a new
 * [NodeSourceType] get the behaviour of another source without a warning. A duplicate policy throws
 * when the registry is created, and a missing policy throws when it is requested.
 *
 * @param policies The policies that all modules contribute
 * @throws IllegalArgumentException if two policies have the same [NodeSourcePolicy.type]
 */
@Singleton
class NodeSourcePolicyRegistryImpl @Inject constructor(
    policies: Set<@JvmSuppressWildcards NodeSourcePolicy>,
) : NodeSourcePolicyRegistry {

    private val policiesByType: Map<NodeSourceType, NodeSourcePolicy> =
        policies.groupBy { it.type }.mapValues { (type, policiesForType) ->
            require(policiesForType.size == 1) {
                "${policiesForType.size} NodeSourcePolicy instances are contributed for " +
                        "NodeSourceType ${type.value}. Exactly one is allowed."
            }
            policiesForType.single()
        }

    override val all: Set<NodeSourcePolicy> = policiesByType.values.toSet()

    override fun get(type: NodeSourceType): NodeSourcePolicy =
        policiesByType[type] ?: throw IllegalStateException(
            "No NodeSourcePolicy is registered for NodeSourceType ${type.value}. The module that " +
                    "owns this source must contribute a NodeSourcePolicy to the NodeSourcePolicy set."
        )
}

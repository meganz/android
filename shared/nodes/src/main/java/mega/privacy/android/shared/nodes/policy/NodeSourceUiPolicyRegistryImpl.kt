package mega.privacy.android.shared.nodes.policy

import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of [NodeSourceUiPolicyRegistry] that indexes the policies contributed to the
 * dependency graph.
 *
 * The registry fails fast and never returns a default policy, because a silent default lets a new
 * [NodeSourceType] get the behaviour of another source without a warning. A duplicate policy throws
 * when the registry is created, and a missing policy throws when it is requested.
 *
 * @param policies The policies that all modules contribute
 * @throws IllegalArgumentException if two policies have the same [NodeSourceUiPolicy.type]
 */
@Singleton
class NodeSourceUiPolicyRegistryImpl @Inject constructor(
    policies: Set<@JvmSuppressWildcards NodeSourceUiPolicy>,
) : NodeSourceUiPolicyRegistry {

    private val policiesByType: Map<NodeSourceType, NodeSourceUiPolicy> =
        policies.groupBy { it.type }.mapValues { (type, policiesForType) ->
            require(policiesForType.size == 1) {
                "${policiesForType.size} NodeSourceUiPolicy instances are contributed for " +
                        "NodeSourceType ${type.value}. Exactly one is allowed."
            }
            policiesForType.single()
        }

    override val all: Set<NodeSourceUiPolicy> = policiesByType.values.toSet()

    override fun get(type: NodeSourceType): NodeSourceUiPolicy =
        policiesByType[type] ?: throw IllegalStateException(
            "No NodeSourceUiPolicy is registered for NodeSourceType ${type.value}. The module " +
                    "that owns this source must contribute a NodeSourceUiPolicy to the " +
                    "NodeSourceUiPolicy set."
        )
}

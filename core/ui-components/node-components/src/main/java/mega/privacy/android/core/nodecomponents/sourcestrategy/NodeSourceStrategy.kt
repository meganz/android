package mega.privacy.android.core.nodecomponents.sourcestrategy

import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Implements one behaviour for the [NodeSourceType] values in [supportedSourceTypes].
 *
 * Each module that owns a node source contributes its own strategy, so that shared code never
 * checks for a specific [NodeSourceType] and a new source does not need a change in shared code.
 *
 * The strategies that implement the same behaviour form a family, and [NodeSourceStrategies]
 * resolves a strategy from that family. Each [NodeSourceType] must be claimed by exactly one
 * strategy in a family.
 *
 * The built-in cloud strategy of a family gets its [supportedSourceTypes] from an injected
 * multibinding of [NodeSourceType] values. A feature source that wants the cloud behaviour adds
 * its type to that multibinding with `@IntoSet` from its own module, so that it does not need its
 * own strategy and the module that declares the cloud strategy does not change.
 */
interface NodeSourceStrategy {

    /**
     * The node sources that this strategy claims.
     */
    val supportedSourceTypes: Set<NodeSourceType>
}

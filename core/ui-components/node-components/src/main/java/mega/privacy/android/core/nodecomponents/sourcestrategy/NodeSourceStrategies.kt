package mega.privacy.android.core.nodecomponents.sourcestrategy

import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Resolves the strategy of one family for a [NodeSourceType].
 *
 * The lookup fails fast and has no default strategy, because a silent default lets a new
 * [NodeSourceType] get the behaviour of another source without a warning. A type that two
 * strategies claim throws when this class is created, and a type that no strategy claims throws
 * when it is requested.
 *
 * Callers create one instance for each family, usually in their constructor.
 *
 * @param strategies The strategies of the family that all modules contribute
 * @param family The name of the family, for example the strategy interface name. The error
 * messages show it.
 * @throws IllegalArgumentException if two strategies claim the same [NodeSourceType]
 */
class NodeSourceStrategies<T : NodeSourceStrategy>(
    strategies: Set<T>,
    private val family: String,
) {

    private val strategiesByType: Map<NodeSourceType, T> =
        strategies
            .flatMap { strategy -> strategy.supportedSourceTypes.map { type -> type to strategy } }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .mapValues { (type, claimingStrategies) ->
                require(claimingStrategies.size == 1) {
                    "${claimingStrategies.size} $family strategies claim NodeSourceType " +
                            "${type.value}: " +
                            claimingStrategies.joinToString { it::class.java.name } +
                            ". Exactly one is allowed."
                }
                claimingStrategies.single()
            }

    /**
     * Returns the strategy that claims [type].
     *
     * @throws IllegalStateException if no strategy of the family claims [type]
     */
    operator fun get(type: NodeSourceType): T =
        strategiesByType[type] ?: throw IllegalStateException(
            "No $family strategy claims NodeSourceType ${type.value}. The module that owns " +
                    "this source must contribute a $family strategy, or claim the cloud " +
                    "behaviour for it."
        )
}

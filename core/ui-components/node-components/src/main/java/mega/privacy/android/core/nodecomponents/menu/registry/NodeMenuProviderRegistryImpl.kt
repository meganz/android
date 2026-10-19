package mega.privacy.android.core.nodecomponents.menu.registry

import mega.privacy.android.core.nodecomponents.menu.provider.EmptyNodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.domain.entity.node.NodeSourceType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of [NodeMenuProviderRegistry] that indexes the [NodeMenuOptionsProvider]
 * instances contributed to the dependency graph.
 *
 * The registry fails fast and never returns a default menu, because a silent default hides a
 * source that has no provider. A duplicate provider throws when the registry is created, and a
 * missing provider throws when its options are requested. A source that shows no options must
 * contribute an [EmptyNodeMenuOptionsProvider].
 *
 * @param providers The providers that all modules contribute
 * @throws IllegalArgumentException if two providers have the same
 * [NodeMenuOptionsProvider.supportedSourceType]
 */
@Singleton
class NodeMenuProviderRegistryImpl @Inject constructor(
    providers: Set<@JvmSuppressWildcards NodeMenuOptionsProvider>,
) : NodeMenuProviderRegistry {

    private val providerMap: Map<NodeSourceType, NodeMenuOptionsProvider> =
        providers.groupBy { it.supportedSourceType }.mapValues { (type, providersForType) ->
            require(providersForType.size == 1) {
                "${providersForType.size} NodeMenuOptionsProvider instances are contributed for " +
                        "NodeSourceType ${type.value}. Exactly one is allowed."
            }
            providersForType.single()
        }

    override fun getBottomSheetOptions(sourceType: NodeSourceType) =
        getProvider(sourceType).getBottomSheetOptions()

    override fun getSelectionModeOptions(sourceType: NodeSourceType) =
        getProvider(sourceType).getSelectionModeOptions()

    override fun isSourceTypeSupported(sourceType: NodeSourceType) =
        providerMap.containsKey(sourceType)

    private fun getProvider(sourceType: NodeSourceType): NodeMenuOptionsProvider =
        providerMap[sourceType] ?: throw IllegalStateException(
            "No NodeMenuOptionsProvider is registered for NodeSourceType ${sourceType.value}. " +
                    "The module that owns this source must contribute a NodeMenuOptionsProvider, " +
                    "or an EmptyNodeMenuOptionsProvider if the source shows no options."
        )
}

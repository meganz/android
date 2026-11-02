package mega.privacy.android.core.nodecomponents.action.savetomega

import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeSaveToMegaSources
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.navigation.destination.ImportNavKey
import javax.inject.Inject

/**
 * Imports public nodes into the account. The cloud explorer picks the destination when it is
 * available, otherwise the legacy copy launchers do, and a [PublicLinkFile] goes through the
 * public copy launcher.
 *
 * @property supportedSourceTypes The sources in the [CloudNodeSaveToMegaSources] multibinding
 */
class CloudNodeSaveToMegaStrategy @Inject internal constructor(
    @CloudNodeSaveToMegaSources override val supportedSourceTypes: Set<@JvmSuppressWildcards NodeSourceType>,
) : NodeSaveToMegaStrategy {

    override fun saveToMega(node: TypedNode, provider: SingleNodeActionProvider) {
        val navigationHandler = provider.navigationHandler
        if (navigationHandler != null && provider.viewModel.uiState.value.isCloudExplorerAvailable) {
            navigationHandler.navigate(ImportNavKey(nodeIds = listOf(node.id)))
        } else if (node is PublicLinkFile) {
            provider.publicCopyLauncher.launch(longArrayOf(node.id.longValue))
        } else {
            provider.copyLauncher.launch(longArrayOf(node.id.longValue))
        }
    }

    override fun saveToMega(nodes: List<TypedNode>, provider: MultipleNodesActionProvider) {
        val navigationHandler = provider.navigationHandler
        if (navigationHandler != null && provider.viewModel.uiState.value.isCloudExplorerAvailable) {
            navigationHandler.navigate(ImportNavKey(nodeIds = nodes.map { it.id }))
        } else {
            provider.copyLauncher.launch(nodes.map { it.id.longValue }.toLongArray())
        }
    }
}

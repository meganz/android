package mega.privacy.android.core.nodecomponents.action.clickhandler

import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.action.download.CloudNodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.action.download.NodeDownloadStrategy
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import javax.inject.Inject

class DownloadActionClickHandler @Inject constructor(
    strategies: Set<@JvmSuppressWildcards NodeDownloadStrategy>,
    private val cloudNodeDownloadStrategy: CloudNodeDownloadStrategy,
) : SingleNodeAction, MultiNodeAction {

    private val strategies = NodeSourceStrategies(strategies, "NodeDownloadStrategy")

    override fun canHandle(action: MenuAction): Boolean = action is DownloadMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        strategyFor(provider.viewModel.getNodeSourceType()).download(node, provider)
    }

    override fun handle(
        action: MenuAction,
        nodes: List<TypedNode>,
        provider: MultipleNodesActionProvider,
    ) {
        strategyFor(provider.viewModel.getNodeSourceType()).download(nodes, provider)
    }

    // A null source type uses the cloud strategy, because callers without a node source
    // always downloaded their nodes as cloud nodes.
    private fun strategyFor(nodeSourceType: NodeSourceType?): NodeDownloadStrategy =
        nodeSourceType?.let { strategies[it] } ?: cloudNodeDownloadStrategy
}

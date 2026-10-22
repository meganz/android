package mega.privacy.android.core.nodecomponents.action.clickhandler

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.action.share.CloudNodeShareStrategy
import mega.privacy.android.core.nodecomponents.action.share.NodeShareStrategy
import mega.privacy.android.core.nodecomponents.menu.menuaction.ShareMenuAction
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import javax.inject.Inject

class ShareActionClickHandler @Inject constructor(
    strategies: Set<@JvmSuppressWildcards NodeShareStrategy>,
    private val cloudNodeShareStrategy: CloudNodeShareStrategy,
) : SingleNodeAction, MultiNodeAction {

    private val strategies = NodeSourceStrategies(strategies, "NodeShareStrategy")

    override fun canHandle(action: MenuAction): Boolean = action is ShareMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        val strategy = strategyFor(provider.viewModel.getNodeSourceType())
        provider.coroutineScope.launch {
            withContext(NonCancellable) {
                try {
                    strategy.share(node, provider)
                } finally {
                    provider.viewModel.dismiss()
                }
            }
        }
    }

    override fun handle(
        action: MenuAction,
        nodes: List<TypedNode>,
        provider: MultipleNodesActionProvider,
    ) {
        val strategy = strategyFor(provider.viewModel.getNodeSourceType())
        provider.coroutineScope.launch {
            withContext(NonCancellable) {
                try {
                    strategy.share(nodes, provider)
                } finally {
                    provider.viewModel.dismiss()
                }
            }
        }
    }

    // A null source type uses the cloud strategy, because callers without a node source
    // always shared their nodes as cloud nodes.
    private fun strategyFor(nodeSourceType: NodeSourceType?): NodeShareStrategy =
        nodeSourceType?.let { strategies[it] } ?: cloudNodeShareStrategy
}

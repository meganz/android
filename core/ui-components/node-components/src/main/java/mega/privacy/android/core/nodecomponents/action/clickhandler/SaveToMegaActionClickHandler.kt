package mega.privacy.android.core.nodecomponents.action.clickhandler

import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.action.savetomega.CloudNodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.action.savetomega.NodeSaveToMegaStrategy
import mega.privacy.android.core.nodecomponents.menu.menuaction.SaveToMegaMenuAction
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import javax.inject.Inject

class SaveToMegaActionClickHandler @Inject constructor(
    strategies: Set<@JvmSuppressWildcards NodeSaveToMegaStrategy>,
    private val cloudNodeSaveToMegaStrategy: CloudNodeSaveToMegaStrategy,
) : SingleNodeAction, MultiNodeAction {

    private val strategies = NodeSourceStrategies(strategies, "NodeSaveToMegaStrategy")

    override fun canHandle(action: MenuAction): Boolean = action is SaveToMegaMenuAction

    override fun handle(
        action: MenuAction,
        node: TypedNode,
        provider: SingleNodeActionProvider,
    ) {
        if (!provider.viewModel.uiState.value.isLoggedIn) {
            provider.viewModel.triggerLoginRequiredEvent()
            return
        }
        strategyFor(provider.viewModel.getNodeSourceType()).saveToMega(node, provider)
    }

    override fun handle(
        action: MenuAction,
        nodes: List<TypedNode>,
        provider: MultipleNodesActionProvider,
    ) {
        if (!provider.viewModel.uiState.value.isLoggedIn) {
            provider.viewModel.triggerLoginRequiredEvent()
            return
        }
        strategyFor(provider.viewModel.getNodeSourceType()).saveToMega(nodes, provider)
    }

    // A null source type uses the cloud strategy, because callers without a node source
    // always imported their nodes as cloud nodes.
    private fun strategyFor(nodeSourceType: NodeSourceType?): NodeSaveToMegaStrategy =
        nodeSourceType?.let { strategies[it] } ?: cloudNodeSaveToMegaStrategy
}

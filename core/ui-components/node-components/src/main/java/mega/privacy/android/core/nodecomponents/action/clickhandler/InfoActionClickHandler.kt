package mega.privacy.android.core.nodecomponents.action.clickhandler

import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.action.info.FileNodeInfoOpener
import mega.privacy.android.core.nodecomponents.action.info.NodeInfoOpener
import mega.privacy.android.core.nodecomponents.menu.menuaction.InfoMenuAction
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.TypedNode
import javax.inject.Inject

class InfoActionClickHandler @Inject constructor(
    openers: Set<@JvmSuppressWildcards NodeInfoOpener>,
    private val fileNodeInfoOpener: FileNodeInfoOpener,
) : SingleNodeAction {

    private val strategies = NodeSourceStrategies(openers, "NodeInfoOpener")

    override fun canHandle(action: MenuAction): Boolean = action is InfoMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        // A null source type uses the file opener, because callers without a node source
        // always opened the file info screen.
        val opener = provider.viewModel.getNodeSourceType()
            ?.let { strategies[it] }
            ?: fileNodeInfoOpener
        opener.open(node, provider)

        provider.viewModel.dismiss()
    }
}

package mega.privacy.android.core.nodecomponents.action.clickhandler

import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.RenameMenuAction
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.nodes.dialog.batchrename.BatchRenameDialogNavKey
import mega.privacy.android.shared.nodes.dialog.batchrename.BatchRenameLaunchSourceHolder
import java.util.UUID
import javax.inject.Inject

class RenameNodeActionClickHandler @Inject constructor(
    private val batchRenameLaunchSourceHolder: BatchRenameLaunchSourceHolder,
) : SingleNodeAction, MultiNodeAction {
    override fun canHandle(action: MenuAction): Boolean =
        action is RenameMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        provider.viewModel.handleRenameNodeRequest(node.id)
    }

    /**
     * One node opens the rename dialog of one node. More nodes open the batch rename dialog. The
     * selection menu shows Rename for more nodes only when batch rename is enabled.
     */
    override fun handle(
        action: MenuAction,
        nodes: List<TypedNode>,
        provider: MultipleNodesActionProvider,
    ) {
        when (nodes.size) {
            0 -> return
            1 -> provider.viewModel.handleRenameNodeRequest(nodes.first().id)
            else -> {
                val launchId = UUID.randomUUID().toString()
                batchRenameLaunchSourceHolder.put(launchId, nodes.map { it.id.longValue })
                provider.viewModel.navigateWithNavKey(BatchRenameDialogNavKey(launchId))
            }
        }
    }
}

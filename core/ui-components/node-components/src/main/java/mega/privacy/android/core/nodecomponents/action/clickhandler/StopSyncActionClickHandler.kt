package mega.privacy.android.core.nodecomponents.action.clickhandler

import kotlinx.coroutines.launch
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopSyncMenuAction
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.sync.GetSyncByRootNodeUseCase
import mega.privacy.android.shared.nodes.dialog.stopsync.StopSyncDialogNavKey
import javax.inject.Inject

class StopSyncActionClickHandler @Inject constructor(
    private val getSyncByRootNodeUseCase: GetSyncByRootNodeUseCase,
) : SingleNodeAction {

    override fun canHandle(action: MenuAction): Boolean = action is StopSyncMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        provider.coroutineScope.launch {
            runCatching { getSyncByRootNodeUseCase(node.id) }
                .logAndSwallowExceptions()
                .getOrNull()
                ?.let { provider.viewModel.navigateWithNavKey(StopSyncDialogNavKey(it.syncId)) }
                ?: provider.viewModel.dismiss()
        }
    }
}

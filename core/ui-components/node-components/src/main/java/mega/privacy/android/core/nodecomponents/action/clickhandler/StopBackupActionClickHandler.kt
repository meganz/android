package mega.privacy.android.core.nodecomponents.action.clickhandler

import kotlinx.coroutines.launch
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopBackupMenuAction
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.sync.GetSyncByRootNodeUseCase
import mega.privacy.android.shared.nodes.dialog.stopbackup.StopBackupDialogNavKey
import javax.inject.Inject

class StopBackupActionClickHandler @Inject constructor(
    private val getSyncByRootNodeUseCase: GetSyncByRootNodeUseCase,
) : SingleNodeAction {

    override fun canHandle(action: MenuAction): Boolean = action is StopBackupMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        provider.coroutineScope.launch {
            runCatching { getSyncByRootNodeUseCase(node.id) }
                .logAndSwallowExceptions()
                .getOrNull()
                ?.let {
                    provider.viewModel.navigateWithNavKey(
                        StopBackupDialogNavKey(
                            syncId = it.syncId,
                            rootNodeId = node.id,
                            folderName = node.name,
                        )
                    )
                }
                ?: provider.viewModel.dismiss()
        }
    }
}

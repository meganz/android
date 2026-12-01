package mega.privacy.android.core.nodecomponents.action.clickhandler

import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveBackupFolderMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuitem.RemoveBackupFolderBottomSheetMenuItem.Companion.LOOKUP_TIMEOUT
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.backup.IsDeconfiguredBackupFolderUseCase
import mega.privacy.android.shared.nodes.dialog.stopbackup.StopBackupDialogNavKey
import javax.inject.Inject

/**
 * Checks the folder again before the dialog opens, because a backup can start to use it while
 * the sheet is open, and the dialog can delete it. A failed or slow check counts as in use.
 */
class RemoveBackupFolderActionClickHandler @Inject constructor(
    private val isDeconfiguredBackupFolderUseCase: IsDeconfiguredBackupFolderUseCase,
) : SingleNodeAction {

    override fun canHandle(action: MenuAction): Boolean = action is RemoveBackupFolderMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        provider.coroutineScope.launch {
            val isDeconfigured = withTimeoutOrNull(LOOKUP_TIMEOUT) {
                runCatching { isDeconfiguredBackupFolderUseCase(node) }
                    .logAndSwallowExceptions()
                    .getOrNull()
            } == true
            if (isDeconfigured) {
                provider.viewModel.navigateWithNavKey(
                    StopBackupDialogNavKey(
                        syncId = null,
                        rootNodeId = node.id,
                        folderName = node.name,
                    )
                )
            } else {
                provider.viewModel.dismiss()
            }
        }
    }
}

package mega.privacy.android.core.nodecomponents.action.clickhandler

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeSyncMenuAction
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.sync.ResumeSyncByNodeUseCase
import timber.log.Timber
import javax.inject.Inject

class ResumeSyncActionClickHandler @Inject constructor(
    private val resumeSyncByNodeUseCase: ResumeSyncByNodeUseCase,
) : SingleNodeAction {

    override fun canHandle(action: MenuAction): Boolean =
        action is ResumeSyncMenuAction || action is ResumeBackupMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        provider.coroutineScope.launch {
            withContext(NonCancellable) {
                runCatching { resumeSyncByNodeUseCase(node.id) }
                    .onFailure { Timber.e(it, "Error resuming the sync of node ${node.id}") }
            }
            provider.viewModel.dismiss()
        }
    }
}

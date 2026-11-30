package mega.privacy.android.core.nodecomponents.action.clickhandler

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseSyncMenuAction
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.sync.PauseSyncByNodeUseCase
import timber.log.Timber
import javax.inject.Inject

class PauseSyncActionClickHandler @Inject constructor(
    private val pauseSyncByNodeUseCase: PauseSyncByNodeUseCase,
) : SingleNodeAction {

    override fun canHandle(action: MenuAction): Boolean =
        action is PauseSyncMenuAction || action is PauseBackupMenuAction

    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        provider.coroutineScope.launch {
            withContext(NonCancellable) {
                runCatching { pauseSyncByNodeUseCase(node.id) }
                    .onFailure { Timber.e(it, "Error pausing the sync of node ${node.id}") }
            }
            provider.viewModel.dismiss()
        }
    }
}

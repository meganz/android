package mega.privacy.android.core.nodecomponents.menu.menuitem

import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseBackupMenuAction
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.usecase.sync.GetControllableSyncUseCase
import javax.inject.Inject

class PauseBackupBottomSheetMenuItem @Inject constructor(
    override val menuAction: PauseBackupMenuAction,
    private val getControllableSyncUseCase: GetControllableSyncUseCase,
) : NodeBottomSheetMenuItem<MenuActionWithIcon> {
    override suspend fun shouldDisplay(
        isNodeInRubbish: Boolean,
        accessPermission: AccessPermission?,
        isInBackups: Boolean,
        node: TypedNode,
        isConnected: Boolean,
        nodeSourceType: NodeSourceType,
    ): Boolean = !isNodeInRubbish &&
        runCatching { getControllableSyncUseCase(node) }
            .logAndSwallowExceptions()
            .getOrNull()
            ?.takeIf { it.type == SyncType.TYPE_BACKUP }
            ?.let { !it.isPausedByUser && it.canPause } == true

    override val groupId = 9
}

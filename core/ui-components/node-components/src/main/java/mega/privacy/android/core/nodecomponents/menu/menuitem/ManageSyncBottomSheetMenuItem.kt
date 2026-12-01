package mega.privacy.android.core.nodecomponents.menu.menuitem

import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.core.nodecomponents.menu.menuaction.ManageSyncMenuAction
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.usecase.sync.GetControllableSyncUseCase
import javax.inject.Inject

/**
 * Shows "Manage" on the root of a two-way sync of this device. It opens the exclusions of the
 * sync and the sync settings.
 */
class ManageSyncBottomSheetMenuItem @Inject constructor(
    override val menuAction: ManageSyncMenuAction,
    private val getControllableSyncUseCase: GetControllableSyncUseCase,
) : NodeBottomSheetMenuItem<MenuActionWithIcon> {
    override suspend fun shouldDisplay(
        isNodeInRubbish: Boolean,
        accessPermission: AccessPermission?,
        isInBackups: Boolean,
        node: TypedNode,
        isConnected: Boolean,
        nodeSourceType: NodeSourceType,
    ): Boolean = !isNodeInRubbish && !isInBackups &&
        runCatching { getControllableSyncUseCase(node) }
            .logAndSwallowExceptions()
            .getOrNull()?.type == SyncType.TYPE_TWOWAY

    override val groupId = 9
}

package mega.privacy.android.feature.devicecenter.ui.menu

import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER_OTHER_DEVICE
import javax.inject.Inject

/**
 * Shows "Remove connection" only on folder rows of another device. A folder that syncs on this
 * device never shows it, because the option would remove the record of a running sync.
 */
class RemoveConnectionBottomSheetMenuItem @Inject constructor(
    override val menuAction: RemoveConnectionMenuAction,
) : NodeBottomSheetMenuItem<MenuActionWithIcon> {
    override suspend fun shouldDisplay(
        isNodeInRubbish: Boolean,
        accessPermission: AccessPermission?,
        isInBackups: Boolean,
        node: TypedNode,
        isConnected: Boolean,
        nodeSourceType: NodeSourceType,
    ): Boolean = isConnected && !isNodeInRubbish &&
            nodeSourceType == NodeSourceType.DEVICE_CENTER_OTHER_DEVICE &&
            node is TypedFolderNode && !node.isSynced

    override val groupId = 9
}

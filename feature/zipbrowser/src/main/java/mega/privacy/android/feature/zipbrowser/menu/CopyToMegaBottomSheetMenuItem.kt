package mega.privacy.android.feature.zipbrowser.menu

import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import javax.inject.Inject

/**
 * Copy to MEGA bottom sheet menu item, offered for a file entry of a zip file. A folder entry
 * gets no Copy to MEGA, because only a file is extracted and uploaded.
 *
 * @param menuAction [CopyToMegaMenuAction]
 */
class CopyToMegaBottomSheetMenuItem @Inject constructor(
    override val menuAction: CopyToMegaMenuAction,
) : NodeBottomSheetMenuItem<MenuActionWithIcon> {
    override suspend fun shouldDisplay(
        isNodeInRubbish: Boolean,
        accessPermission: AccessPermission?,
        isInBackups: Boolean,
        node: TypedNode,
        isConnected: Boolean,
        nodeSourceType: NodeSourceType,
    ) = node is ZipEntryTypedFileNode

    override val groupId = 6
}

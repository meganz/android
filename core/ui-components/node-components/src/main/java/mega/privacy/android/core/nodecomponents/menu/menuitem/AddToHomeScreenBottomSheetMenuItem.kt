package mega.privacy.android.core.nodecomponents.menu.menuitem

import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToHomeScreenMenuAction
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import javax.inject.Inject

/**
 * Add to Home screen bottom sheet menu item
 *
 * @param menuAction [AddToHomeScreenMenuAction]
 */
class AddToHomeScreenBottomSheetMenuItem @Inject constructor(
    override val menuAction: AddToHomeScreenMenuAction,
    private val folderShortcutManager: FolderShortcutManager,
) : NodeBottomSheetMenuItem<MenuActionWithIcon> {
    override suspend fun shouldDisplay(
        isNodeInRubbish: Boolean,
        accessPermission: AccessPermission?,
        isInBackups: Boolean,
        node: TypedNode,
        isConnected: Boolean,
        nodeSourceType: NodeSourceType,
    ) = node is TypedFolderNode
            && node.isTakenDown.not()
            && isNodeInRubbish.not()
            && node.isNodeKeyDecrypted
            && folderShortcutManager.isPinSupported()

    override val groupId = 6
}

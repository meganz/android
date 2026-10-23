package mega.privacy.android.core.nodecomponents.action.clickhandler

import kotlinx.coroutines.launch
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.dialog.shortcut.HomeScreenShortcutPermissionDialogNavKey
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToHomeScreenMenuAction
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager
import mega.privacy.android.core.nodecomponents.shortcut.HomeScreenShortcutPermission
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.resources.R as SharedResR
import javax.inject.Inject

class AddToHomeScreenActionClickHandler @Inject constructor(
    private val folderShortcutManager: FolderShortcutManager,
    private val homeScreenShortcutPermission: HomeScreenShortcutPermission,
) : SingleNodeAction {

    override fun canHandle(action: MenuAction): Boolean = action is AddToHomeScreenMenuAction

    override fun handle(
        action: MenuAction,
        node: TypedNode,
        provider: SingleNodeActionProvider,
    ) {
        val folder = node as? TypedFolderNode ?: return
        if (!homeScreenShortcutPermission.isGranted()) {
            provider.viewModel.navigateWithNavKey(HomeScreenShortcutPermissionDialogNavKey)
            return
        }
        provider.coroutineScope.launch {
            val pinned = folderShortcutManager.requestPin(folder)
            if (!pinned) {
                provider.postMessage(
                    provider.context.getString(SharedResR.string.add_to_home_screen_error)
                )
            }
        }
    }
}

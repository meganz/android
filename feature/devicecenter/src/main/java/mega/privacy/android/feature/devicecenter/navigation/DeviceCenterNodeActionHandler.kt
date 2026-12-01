package mega.privacy.android.feature.devicecenter.navigation

import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.devicecenter.ui.menu.RemoveConnectionMenuAction

/**
 * Handles the actions of the Device centre node options. "Remove connection" never reaches
 * [baseHandler], because it needs the backup id of the row, which only Device centre knows.
 *
 * @param baseHandler Handles every other action
 * @param onRemoveConnection Removes the connection of the row of the node
 */
internal fun deviceCenterNodeActionHandler(
    baseHandler: SingleNodeActionHandler,
    onRemoveConnection: (NodeId) -> Unit,
) = SingleNodeActionHandler { action, node ->
    if (action is RemoveConnectionMenuAction) {
        onRemoveConnection(node.id)
    } else {
        baseHandler(action, node)
    }
}

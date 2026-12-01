package mega.privacy.android.feature.devicecenter.ui.model

import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * The menu that a folder row opens.
 */
sealed interface FolderMenu {

    /**
     * The node options sheet of the folder node.
     *
     * @property nodeHandle The handle of the folder node
     * @property nodeSourceType The Device centre source that selects the options
     */
    data class NodeOptions(
        val nodeHandle: Long,
        val nodeSourceType: NodeSourceType,
    ) : FolderMenu

    /**
     * The Device centre folder sheet, for a row whose folder has no node.
     */
    data object Fallback : FolderMenu
}

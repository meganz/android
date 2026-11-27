package mega.privacy.android.shared.nodes.dialog.stopbackup

import androidx.compose.ui.window.DialogProperties
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import kotlinx.serialization.Serializable
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.navigation.destination.SelectStopBackupDestinationNavKey
import mega.privacy.android.navigation.destination.SyncSelectStopBackupDestinationNavKey

/**
 * Asks the user to move the folder of a backup to Cloud drive or to delete it, then stops the
 * backup.
 *
 * @property syncId The id of the backup, or null for a backup folder that no sync uses any more.
 * @property rootNodeId The remote root folder of the backup.
 * @property folderName The name of [rootNodeId]. The destination picker uses it to block a folder
 * that already has a child with the same name.
 */
@Serializable
data class StopBackupDialogNavKey(
    val syncId: Long?,
    val rootNodeId: NodeId,
    val folderName: String?,
) : NavKey {
    override fun toString() = "StopBackupDialogNavKey(syncId=$syncId, rootNodeId=$rootNodeId)"
}

/**
 * Registers [StopBackupDialogNavKey].
 *
 * @param navigate Opens the destination picker on top of the dialog.
 * @param remove Removes the dialog from the back stack.
 */
fun EntryProviderScope<NavKey>.stopBackupDialog(
    navigate: (NavKey) -> Unit,
    remove: (NavKey) -> Unit,
) {
    entry<StopBackupDialogNavKey>(
        metadata = DialogSceneStrategy.dialog(DialogProperties(windowTitle = "Stop Backup Dialog"))
    ) { key ->
        StopBackupDialog(
            navKey = key,
            onSelectDestination = { useCloudExplorerPicker ->
                navigate(
                    if (useCloudExplorerPicker) {
                        SelectStopBackupDestinationNavKey(folderName = key.folderName)
                    } else {
                        SyncSelectStopBackupDestinationNavKey(folderName = key.folderName)
                    }
                )
            },
            onDismiss = { remove(key) },
        )
    }
}

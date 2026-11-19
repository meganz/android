package mega.privacy.android.shared.nodes.dialog.batchrename

import androidx.compose.ui.window.DialogProperties
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import kotlinx.serialization.Serializable

/**
 * Navigation key of the batch rename dialog.
 *
 * @property launchId Id under which the caller stored the node handles in
 * [BatchRenameLaunchSourceHolder]
 */
@Serializable
data class BatchRenameDialogNavKey(val launchId: String) : NavKey

/**
 * Adds the batch rename dialog to the navigation graph.
 *
 * @param onDismiss Called when the dialog closes
 */
fun EntryProviderScope<NavKey>.batchRenameDialog(
    onDismiss: () -> Unit,
) {
    entry<BatchRenameDialogNavKey>(
        metadata = DialogSceneStrategy.dialog(
            DialogProperties(windowTitle = "Batch Rename Dialog")
        )
    ) { key ->
        BatchRenameDialog(
            launchId = key.launchId,
            onDismiss = onDismiss,
        )
    }
}

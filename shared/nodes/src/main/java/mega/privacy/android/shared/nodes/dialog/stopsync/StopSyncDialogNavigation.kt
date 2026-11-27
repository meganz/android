package mega.privacy.android.shared.nodes.dialog.stopsync

import androidx.compose.ui.window.DialogProperties
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import kotlinx.serialization.Serializable

/**
 * Asks the user to confirm that the sync [syncId] must stop, then stops it.
 */
@Serializable
data class StopSyncDialogNavKey(val syncId: Long) : NavKey

/**
 * Registers [StopSyncDialogNavKey].
 *
 * @param remove Removes the dialog from the back stack.
 */
fun EntryProviderScope<NavKey>.stopSyncDialog(
    remove: (NavKey) -> Unit,
) {
    entry<StopSyncDialogNavKey>(
        metadata = DialogSceneStrategy.dialog(DialogProperties(windowTitle = "Stop Sync Dialog"))
    ) { key ->
        StopSyncDialog(syncId = key.syncId, onDismiss = { remove(key) })
    }
}

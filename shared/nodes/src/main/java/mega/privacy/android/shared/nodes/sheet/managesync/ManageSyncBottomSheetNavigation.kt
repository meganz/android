package mega.privacy.android.shared.nodes.sheet.managesync

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.bottomsheet.bottomSheetMetadata
import mega.privacy.android.navigation.destination.SyncExclusionsNavKey
import mega.privacy.android.navigation.destination.SyncSettingsNavKey

/**
 * The "Manage" options of the root of a sync.
 *
 * @property syncId The id of the sync
 */
@Serializable
data class ManageSyncBottomSheetNavKey(val syncId: Long) : NavKey

/**
 * Registers [ManageSyncBottomSheetNavKey].
 *
 * @param remove Removes the sheet from the back stack.
 * @param navigate Opens a destination.
 */
fun EntryProviderScope<NavKey>.manageSyncBottomSheet(
    remove: (NavKey) -> Unit,
    navigate: (NavKey) -> Unit,
) {
    entry<ManageSyncBottomSheetNavKey>(metadata = bottomSheetMetadata()) { navKey ->
        val viewModel = hiltViewModel<ManageSyncBottomSheetViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        (state as? ManageSyncSheetState.Loaded)?.let { loaded ->
            ManageSyncBottomSheetBody(
                isExclusionsEnabled = loaded.isExclusionsEnabled,
                onExclusionsClicked = {
                    openManageSyncOption(
                        sheet = navKey,
                        destination = SyncExclusionsNavKey(navKey.syncId),
                        remove = remove,
                        navigate = navigate,
                    )
                },
                onSyncSettingsClicked = {
                    openManageSyncOption(
                        sheet = navKey,
                        destination = SyncSettingsNavKey,
                        remove = remove,
                        navigate = navigate,
                    )
                },
            )
        }
    }
}

/**
 * Closes the sheet before it opens [destination], so that back from [destination] returns to the
 * screen under the sheet.
 */
internal fun openManageSyncOption(
    sheet: ManageSyncBottomSheetNavKey,
    destination: NavKey,
    remove: (NavKey) -> Unit,
    navigate: (NavKey) -> Unit,
) {
    remove(sheet)
    navigate(destination)
}

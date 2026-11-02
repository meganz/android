package mega.privacy.android.feature.sync.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Tab of the sync progress screen that is selected when the screen opens. */
enum class SyncProgressInitialTab { Active, Issues }

/**
 * Full-screen progress of one sync or backup.
 *
 * @param syncId id of the sync whose progress the screen shows
 * @param initialTab tab selected when the screen opens
 */
@Serializable
data class SyncProgressNavKey(
    val syncId: Long,
    val initialTab: SyncProgressInitialTab = SyncProgressInitialTab.Active,
) : NavKey

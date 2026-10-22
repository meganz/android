package mega.privacy.android.feature.sync.ui.synclist.folders

import androidx.annotation.StringRes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.ui.model.SyncUiItem

internal data class SyncFoldersUiState(
    val syncUiItems: ImmutableList<SyncUiItem>,
    val isRefreshing: Boolean = false,
    val isLowBatteryLevel: Boolean = false,
    val syncPauseReason: SyncPauseReason? = null,
    val isStorageOverQuota: Boolean = false,
    val isLoading: Boolean = false,
    val showConfirmRemoveSyncFolderDialog: Boolean = false,
    val isDisableBatteryOptimizationEnabled: Boolean = false,
    val syncUiItemToRemove: SyncUiItem? = null,
    val movedFolderName: String? = null,
    @StringRes val snackbarMessage: Int? = null,
    val stalledIssueCount: Int = 0,
    val isExclusionsEnabled: Boolean = false,
    /**
     * The card progress by sync id; a sync without an entry keeps the status of its [SyncUiItem].
     */
    val cardProgress: ImmutableMap<Long, SyncCardProgress> = persistentMapOf(),
) {
    val isWarningBannerDisplayed =
        (syncUiItems.isNotEmpty() && isLowBatteryLevel) || isStorageOverQuota
}

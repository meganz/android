package mega.privacy.android.feature.sync.ui.synclist.folders

import androidx.annotation.StringRes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.SyncUiItem

internal data class SyncFoldersUiState(
    val syncUiItems: ImmutableList<SyncUiItem>,
    val isRefreshing: Boolean = false,
    val isLowBatteryLevel: Boolean = false,
    val syncPauseReason: SyncPauseReason? = null,
    val isStorageOverQuota: Boolean = false,
    val isLoading: Boolean = false,
    val showConfirmRemoveSyncFolderDialog: Boolean = false,
    val isBatteryOptimisationBannerShown: Boolean = false,
    val isBackgroundRestricted: Boolean = false,
    val syncUiItemToRemove: SyncUiItem? = null,
    val movedFolderName: String? = null,
    @StringRes val snackbarMessage: Int? = null,
    val stalledIssueCount: Int = 0,
    val isExclusionsEnabled: Boolean = false,
    /**
     * The card progress by sync id; a sync without an entry keeps the status of its [SyncUiItem].
     */
    val cardProgress: ImmutableMap<Long, SyncCardProgress> = persistentMapOf(),
    val isSyncProgressEnabled: Boolean = false,
    /** The action a card shows from a tap until the card progress settles, by sync id. */
    val pauseTargets: ImmutableMap<Long, SyncPauseAction> = persistentMapOf(),
) {
    /**
     * The pause reason that the sync list shows in a banner, or null. The pause conditions apply
     * to SDK syncs only, so a list with only Camera Uploads or Media Uploads cards shows no banner.
     */
    val shownSyncPauseReason: SyncPauseReason? =
        syncPauseReason.takeIf { syncUiItems.any { it.isSdkSync() } }

    val isWarningBannerDisplayed = shownSyncPauseReason != null || isStorageOverQuota

    /**
     * The card progress that the cards may draw, with the [pauseTargets] applied. It is empty while
     * the flag is off.
     */
    val visibleCardProgress: ImmutableMap<Long, SyncCardProgress>
        get() = when {
            !isSyncProgressEnabled -> persistentMapOf()
            pauseTargets.isEmpty() -> cardProgress
            else -> cardProgress.mapValues { (syncId, progress) ->
                pauseTargets[syncId]?.let { progress.copy(pauseAction = it) } ?: progress
            }.toImmutableMap()
        }
}

/**
 * Returns the progress of [sync], or null when its card keeps the old status and pause rule. The
 * map holds SDK syncs only, so a Camera Uploads or Media Uploads card has no entry. The type check
 * keeps that true if the SDK list ever includes such a backup.
 */
internal fun Map<Long, SyncCardProgress>.progressOf(sync: SyncUiItem): SyncCardProgress? =
    this[sync.id].takeIf { sync.isSdkSync() }

private fun SyncUiItem.isSdkSync() =
    syncType == SyncType.TYPE_TWOWAY || syncType == SyncType.TYPE_BACKUP

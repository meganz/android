package mega.privacy.android.feature.sync.domain.entity.progress

import mega.privacy.android.domain.entity.sync.SyncError

/**
 * What the progress feature knows about one sync or backup.
 * [stats] is set only while Running, and is null until the first sample after entering Running.
 * [runningSinceMillis] is when this process saw the sync enter Running; null if unknown.
 * [error] is the error the SDK reports for the sync in any run state, or null when it reports none.
 * [localRoot] is the local folder the SDK reports, a path or a SAF content URI; null if unknown.
 */
internal data class SyncWorkState(
    val syncId: Long,
    val runState: SyncRunState,
    val isStorageOverQuota: Boolean,
    val stats: SyncStatsSample?,
    val runningSinceMillis: Long?,
    val error: SyncError? = null,
    val localRoot: String? = null,
) {
    /** True while the SDK reports an error for the sync, in any run state. */
    val hasError: Boolean
        get() = error != null

    /**
     * True when an SDK error stopped the sync. A storage quota stop is a pause instead, because an
     * upgrade resumes it.
     */
    val isStoppedByError: Boolean
        get() = hasError && !isStorageOverQuota &&
                (runState == SyncRunState.Suspended || runState == SyncRunState.Disabled)

    /**
     * Pending or Loading, or Running and scanning or with pending items.
     * The SDK reports isSyncing on idle syncs too, so it is not work on its own.
     */
    val hasWork: Boolean
        get() = runState == SyncRunState.Pending ||
                runState == SyncRunState.Loading ||
                (runState == SyncRunState.Running && stats != null &&
                        (stats.isScanning || stats.pendingItems > 0))
}

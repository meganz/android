package mega.privacy.android.feature.sync.domain.entity.progress

/** What a sync transfer row is doing, as the user should see it. */
internal enum class SyncTransferStatus {
    Starting,
    Transferring,
    Queued,
    OutOfStorageSpace,
    OutOfTransferQuota,
    Paused,
    PausedInQueue,
    Retrying,
    Completing,
    Completed,
}

/**
 * True when the row has sent bytes and still runs. A Starting row has sent none, so it is queued.
 * The Active tab's sections and header counts both read this, so they always agree.
 */
internal val SyncTransferStatus.isInProgress: Boolean
    get() = this == SyncTransferStatus.Transferring || this == SyncTransferStatus.Completing

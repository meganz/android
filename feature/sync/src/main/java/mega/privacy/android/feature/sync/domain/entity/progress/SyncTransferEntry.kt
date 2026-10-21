package mega.privacy.android.feature.sync.domain.entity.progress

import mega.privacy.android.domain.entity.transfer.TransferState

/**
 * One sync transfer as the SDK reported it, keyed by [tag].
 *
 * @property path The file path; a tracked entry drops it once [syncId] is set, a completed entry keeps it
 * @property location The name of the folder that holds the file, resolved once when the path is read
 * @property syncId The sync whose root holds the path; null until the path resolves to a root
 */
internal data class SyncTransferEntry(
    val tag: Int,
    val direction: SyncTransferDirection,
    val state: TransferState,
    val fileName: String,
    val totalBytes: Long,
    val transferredBytes: Long,
    val speed: Long,
    val meanSpeed: Long,
    val priority: Long,
    val notificationNumber: Long,
    val lastError: SyncTransferError?,
    val isForeignOverQuota: Boolean,
    val path: String?,
    val location: String? = null,
    val syncId: Long? = null,
)

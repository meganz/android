package mega.privacy.android.feature.sync.domain.entity.progress

/**
 * What the transfer store holds for one sync at one moment.
 *
 * @property completions Transfers of the sync that finished since the store started; never negative
 * @property pendingRows Transfers of the sync that the store still tracks as active
 */
internal data class SyncTransferStoreProgress(
    val completions: Long,
    val pendingRows: Int,
)

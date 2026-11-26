package mega.privacy.android.domain.entity.sync

/**
 * The sync or backup of this device whose remote root is a given node.
 *
 * @property syncId The id of the sync.
 * @property type The type of the sync.
 * @property isPausedByUser True when the user paused the sync, so it can be resumed.
 * @property canPause False while the SDK reports an error for the sync, because a pause then has no effect.
 */
data class NodeSync(
    val syncId: Long,
    val type: SyncType,
    val isPausedByUser: Boolean,
    val canPause: Boolean,
)

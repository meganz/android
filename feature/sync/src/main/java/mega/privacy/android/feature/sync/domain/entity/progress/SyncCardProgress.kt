package mega.privacy.android.feature.sync.domain.entity.progress

/**
 * What the card of one sync shows. [percent] is 0 to 99, and null while unknown, after a
 * restart while paused, or while paused after the run finished. [itemsLeft] counts the
 * interrupted files while the sync is suspended.
 * A speed is in bytes per second, and null when the sync has no active row in that direction.
 */
internal data class SyncCardProgress(
    val status: SyncCardStatus,
    val percent: Int?,
    val itemsLeft: Int,
    val uploadSpeed: Long?,
    val downloadSpeed: Long?,
    val pauseAction: SyncPauseAction,
)

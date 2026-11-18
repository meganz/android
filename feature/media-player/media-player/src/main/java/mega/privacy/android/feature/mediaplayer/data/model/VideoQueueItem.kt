package mega.privacy.android.feature.mediaplayer.data.model

/**
 * An item's fixed position in the player, which is what the seek APIs take.
 *
 * A separate type from the row's position in the queue the user sees. The two hold the same number
 * while the queue plays top to bottom, so code that confuses them is correct until the order is
 * shuffled, and then is wrong everywhere at once.
 */
@JvmInline
value class PlayerIndex(val value: Int)

/**
 * A single row of the video play queue, derived from what the player holds.
 *
 * @property name File name of the video, from the item's `displayTitle`; `null` for an item built
 * without one.
 * @property handle MEGA node handle, or `null` for an item that is not backed by a node.
 * @property durationMs Length of the video in milliseconds, or `null` when the item carries none.
 * @property playerIndex Where the item sits in the player.
 */
data class VideoQueueItem(
    val name: String?,
    val handle: Long?,
    val durationMs: Long?,
    val playerIndex: PlayerIndex,
)

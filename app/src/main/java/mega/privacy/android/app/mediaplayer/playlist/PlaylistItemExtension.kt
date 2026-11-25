package mega.privacy.android.app.mediaplayer.playlist

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Create a new instance with the specified index and item type,
 * and nullify thumbnail if it's not exist.
 *
 * @param index new index
 * @param type item type
 * @param isSelected Whether the item is selected
 * @param duration the duration of audio
 * @param headerIsVisible the header of item whether is visible.
 * @return the new instance
 */
fun PlaylistItem.finalizeItem(
    index: Int = this.index,
    type: Int,
    isSelected: Boolean = false,
    duration: Duration = 0.seconds,
    headerIsVisible: Boolean = false,
): PlaylistItem = copy(
    index = index,
    type = type,
    isSelected = isSelected,
    duration = duration,
    headerIsVisible = headerIsVisible
)

/**
 * Create a new instance with new node name.
 *
 * @param newName new node name
 * @return the new instance
 */
fun PlaylistItem.updateNodeName(newName: String) = copy(nodeName = newName)

package mega.privacy.android.domain.usecase.continuewhereleftoff

import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_NEAR_COMPLETION_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType
import javax.inject.Inject

/**
 * Records, on leaving an audio or video player, whether the item qualifies for the Continue
 * Where Left Off carousel based on how far it was played.
 *
 * An item played past [CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS] and still more than
 * [CWLO_NEAR_COMPLETION_THRESHOLD_MS] from its end qualifies and is saved as resumable.
 * Anything else was only briefly opened or is effectively played through, so any existing entry
 * is removed instead of being resurfaced. This is the time-based counterpart of
 * [SaveRecentlyUsedItemIfQualifiesUseCase], which measures documents by read-through fraction.
 */
class SaveRecentlyUsedMediaItemIfQualifiesUseCase @Inject constructor(
    private val saveRecentlyUsedItemUseCase: SaveRecentlyUsedItemUseCase,
    private val removeRecentlyUsedItemUseCase: RemoveRecentlyUsedItemUseCase,
) {
    /**
     * @param nodeHandle the item's node handle.
     * @param type the item's content type.
     * @param fileName the item's file name, stored for fast widget loading.
     * @param durationMs the item's length in milliseconds.
     * @param positionMs the playback position reached, in milliseconds.
     * @return true if the item was saved as resumable, false if it was removed or left untouched.
     */
    suspend operator fun invoke(
        nodeHandle: Long,
        type: RecentlyUsedType,
        fileName: String,
        durationMs: Long,
        positionMs: Long,
    ): Boolean {
        // Duration not yet known: the item cannot be evaluated, so the entry it may already
        // have must stay as it is rather than being removed on no evidence.
        if (durationMs <= 0L) return false
        val qualifies = positionMs > CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS &&
                durationMs - positionMs >= CWLO_NEAR_COMPLETION_THRESHOLD_MS
        if (!qualifies) {
            removeRecentlyUsedItemUseCase(nodeHandle)
            return false
        }
        saveRecentlyUsedItemUseCase(nodeHandle, type, fileName)
        return true
    }
}

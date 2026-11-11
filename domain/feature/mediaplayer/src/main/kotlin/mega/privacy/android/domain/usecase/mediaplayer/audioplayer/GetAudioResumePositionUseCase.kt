package mega.privacy.android.domain.usecase.mediaplayer.audioplayer

import mega.privacy.android.domain.entity.continuewhereleftoff.AUDIO_RESUME_FINISHED_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.AUDIO_RESUME_MINIMUM_DURATION_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_NEAR_COMPLETION_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.isPlayedThrough
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.usecase.mediaplayer.GetMediaPlaybackInfoUseCase
import javax.inject.Inject

/**
 * Resolves the position an audio item resumes from when it is opened, whether the app chose to
 * resume it or the user asked for it.
 *
 * Silent resume applies only to long-form audio: items whose recorded duration is not above
 * [AUDIO_RESUME_MINIMUM_DURATION_MS] (including records with an unknown duration) restart from
 * the beginning, as do saved positions within [AUDIO_RESUME_FINISHED_THRESHOLD_MS] of the end.
 * Both windows are lifted when the user asked for this item to continue; what is left is the
 * store's own rule, that a position within [CWLO_NEAR_COMPLETION_THRESHOLD_MS] of the end belongs
 * to an item already played through. A position past the recorded duration is a stale record
 * (e.g. the file was replaced by a shorter version) and always restarts.
 *
 * The playback info store is shared with the video player, so records of any other media type
 * are ignored rather than resumed under the audio rules.
 */
class GetAudioResumePositionUseCase @Inject constructor(
    private val getMediaPlaybackInfoUseCase: GetMediaPlaybackInfoUseCase,
) {
    /**
     * @param handle the audio item's media handle
     * @param continueRequested true when the user asked for this item to continue where they left
     * off, which offers whatever position the store kept, whatever the item's length.
     * @return the position in milliseconds to resume from, or null to start from the beginning
     */
    suspend operator fun invoke(handle: Long, continueRequested: Boolean = false): Long? {
        val info = getMediaPlaybackInfoUseCase(handle) ?: return null
        if (info.mediaType != MediaType.Audio) return null
        if (!continueRequested && info.totalDuration <= AUDIO_RESUME_MINIMUM_DURATION_MS) {
            return null
        }
        val remaining = info.totalDuration - info.currentPosition
        val isResumable = if (continueRequested) {
            !isPlayedThrough(remaining)
        } else {
            remaining > AUDIO_RESUME_FINISHED_THRESHOLD_MS
        }
        return info.currentPosition.takeIf { it >= 1 && isResumable }
    }
}

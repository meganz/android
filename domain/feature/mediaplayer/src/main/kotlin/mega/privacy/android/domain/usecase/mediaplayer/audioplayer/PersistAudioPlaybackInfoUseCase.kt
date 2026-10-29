package mega.privacy.android.domain.usecase.mediaplayer.audioplayer

import mega.privacy.android.domain.entity.continuewhereleftoff.AUDIO_RESUME_FINISHED_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_NEAR_COMPLETION_THRESHOLD_MS
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.repository.MediaPlayerRepository
import mega.privacy.android.domain.usecase.continuewhereleftoff.RemoveRecentlyUsedItemUseCase
import javax.inject.Inject

/**
 * Persists an audio playback snapshot to storage, or marks the item as played through.
 *
 * Snapshots with an unknown duration are ignored: they are taken before the player is
 * prepared (e.g. right after a resume seek), and writing them would overwrite a good record's
 * real duration with 0 — breaking the next resume, which requires a known duration.
 * Snapshots at or below [CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS] mean the listener has moved back to
 * the start, so the stored position is dropped rather than left pointing somewhere they have moved
 * away from. Within the last [AUDIO_RESUME_FINISHED_THRESHOLD_MS] of the duration the item
 * counts as finished and its playback info is deleted. Everything else is written straight to
 * storage so the position survives a process kill, crash, or device restart.
 *
 * Carousel membership runs on its own threshold, [CWLO_NEAR_COMPLETION_THRESHOLD_MS], matching
 * the video player and the legacy audio player: the wider resume window governs silent resume
 * only and must not decide what the carousel shows.
 */
class PersistAudioPlaybackInfoUseCase @Inject constructor(
    private val mediaPlayerRepository: MediaPlayerRepository,
    private val removeRecentlyUsedItemUseCase: RemoveRecentlyUsedItemUseCase,
) {
    /**
     * Persist audio playback info
     *
     * @param info the playback snapshot to persist
     */
    suspend operator fun invoke(info: MediaPlaybackInfo) {
        if (info.mediaHandle == -1L) return
        if (info.totalDuration <= 0) return

        val remaining = info.totalDuration - info.currentPosition
        val backAtTheStart = info.currentPosition <= CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS
        val resumeFinished = remaining <= AUDIO_RESUME_FINISHED_THRESHOLD_MS

        // Both run even when one fails: this is the session's last save, with no further tick
        // to retry whichever step was skipped.
        val positionWrite = runCatching {
            if (backAtTheStart || resumeFinished) {
                mediaPlayerRepository.deleteMediaPlaybackInfo(info.mediaHandle)
            } else {
                mediaPlayerRepository.updateAndPersistPlaybackInfo(info)
            }
        }
        val carouselWrite = runCatching {
            if (remaining < CWLO_NEAR_COMPLETION_THRESHOLD_MS) {
                removeRecentlyUsedItemUseCase(info.mediaHandle)
            }
        }
        positionWrite.exceptionOrNull()?.let { failure ->
            carouselWrite.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
        carouselWrite.getOrThrow()
    }
}

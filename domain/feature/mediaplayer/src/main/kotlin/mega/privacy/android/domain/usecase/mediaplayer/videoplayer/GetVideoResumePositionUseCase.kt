package mega.privacy.android.domain.usecase.mediaplayer.videoplayer

import kotlinx.coroutines.flow.firstOrNull
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.usecase.MonitorPlaybackTimesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.GetMediaPlaybackInfoUseCase
import javax.inject.Inject

/**
 * Gets the positions videos were left at, from the same stores the live video player reads, so
 * that every video player resumes from the same place.
 */
class GetVideoResumePositionUseCase @Inject constructor(
    private val getMediaPlaybackInfoUseCase: GetMediaPlaybackInfoUseCase,
    private val monitorPlaybackTimesUseCase: MonitorPlaybackTimesUseCase,
) {
    /**
     * Invoke
     *
     * @param handles the handles of the videos
     * @param fromDatabase whether to read the database rather than the DataStore record, as
     * `ApiFeatures.VideoPlaybackFromDatabase` decides. The caller resolves the flag once, because
     * resolving it can wait for the account flags.
     * @return the saved position in milliseconds by handle, for the videos that have one
     */
    suspend operator fun invoke(handles: List<Long>, fromDatabase: Boolean): Map<Long, Long> =
        if (fromDatabase) {
            handles.mapNotNull { handle ->
                // Local files are keyed by a hash of their name, so audio can share the handle.
                getMediaPlaybackInfoUseCase(handle)
                    ?.takeIf { it.mediaType == MediaType.Video }
                    ?.let { handle to it.currentPosition }
            }.toMap()
        } else {
            // One read for all of them: each read parses the whole record.
            val playbackTimes = monitorPlaybackTimesUseCase().firstOrNull().orEmpty()
            handles.mapNotNull { handle ->
                playbackTimes[handle]?.let { handle to it.currentPosition }
            }.toMap()
        }
}

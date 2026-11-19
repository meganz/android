package mega.privacy.android.domain.usecase.camerauploads

import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkLateness
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRecord
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * Counts a Camera Uploads run that started much later than its due time while media waited for
 * upload. A user without new media is never counted, because no upload was delayed.
 */
class CountCameraUploadsLongLatenessUseCase @Inject constructor(
    private val backgroundWorkRunTimingRepository: BackgroundWorkRunTimingRepository,
    private val environmentRepository: EnvironmentRepository,
) {

    /**
     * Invoke
     *
     * @param lateness The lateness of the run, as recorded at its start.
     * @param pendingRecords The media that the run found to upload.
     * @return True if the run was counted.
     */
    suspend operator fun invoke(
        lateness: BackgroundWorkLateness,
        pendingRecords: List<CameraUploadsRecord>,
    ): Boolean {
        val late = lateness.lateness ?: return false
        val reference = lateness.reference ?: return false
        val dueAt = lateness.dueAt ?: return false
        if (lateness.skipReasons.isNotEmpty() || late <= LONG_LATENESS) return false
        val runStart = dueAt + late.inWholeMilliseconds
        val waitedLongBefore = runStart - LONG_LATENESS.inWholeMilliseconds
        val hasDelayedMedia = pendingRecords.any {
            it.timestamp > reference && it.timestamp < waitedLongBefore
        }
        if (!hasDelayedMedia) return false
        backgroundWorkRunTimingRepository.incrementLongLateCount(environmentRepository.now)
        return true
    }

    private companion object {
        /**
         * Longer than the longest Doze maintenance window gap, so a normal night does not count.
         */
        val LONG_LATENESS: Duration = 8.hours
    }
}

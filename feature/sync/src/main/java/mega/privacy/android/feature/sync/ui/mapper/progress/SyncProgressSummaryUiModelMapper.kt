package mega.privacy.android.feature.sync.ui.mapper.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.entity.progress.batchProgress
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressSummaryUiModel
import javax.inject.Inject
import kotlin.math.floor

/**
 * Maps the episode status, the store counters and the aggregate speeds to [SyncProgressSummaryUiModel].
 * The percent and the batch pill come from different sources and never fill in for each other.
 */
internal class SyncProgressSummaryUiModelMapper @Inject constructor() {

    /** Returns the run summary, or null until the status and the store are seeded. */
    operator fun invoke(
        status: SyncProgressStatus,
        store: SyncTransferStoreState,
        speeds: SyncTransferSpeeds?,
    ): SyncProgressSummaryUiModel? {
        if (!status.isSeeded || !store.isSeeded) return null
        val counts = store.counts
        return SyncProgressSummaryUiModel(
            percent = if (status.phase == SyncProgressPhase.Completed) COMPLETED_PERCENT
            else status.progress.fraction?.toDisplayPercent(),
            batchProgress = counts.batchProgress(),
            batchArrow = when {
                counts.batchUploads.pending > 0 -> SyncTransferDirection.Upload
                counts.batchDownloads.pending > 0 -> SyncTransferDirection.Download
                else -> store.completed.firstOrNull()?.entry?.direction
            },
            // The speed reading can lag the store by one poll tick, so a finished direction
            // must not keep its last speed.
            uploadSpeed = speeds?.uploadSpeed?.takeIf { counts.lifetimeUploads.pending > 0 },
            downloadSpeed = speeds?.downloadSpeed?.takeIf { counts.lifetimeDownloads.pending > 0 },
        )
    }

    // Must stay identical to the widget ring's rule, so that the ring and the summary agree.
    private fun Float.toDisplayPercent(): Int = floor(this * 100).toInt().coerceIn(0, 99)

    private companion object {
        const val COMPLETED_PERCENT = 100
    }
}

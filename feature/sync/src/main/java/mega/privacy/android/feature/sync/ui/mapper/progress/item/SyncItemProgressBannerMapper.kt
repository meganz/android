package mega.privacy.android.feature.sync.ui.mapper.progress.item

import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBannerMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import javax.inject.Inject

/** Maps one sync's status, blockers and shown rows to its primary banner, including the user pause. */
internal class SyncItemProgressBannerMapper @Inject constructor(
    private val bannerMapper: SyncProgressBannerMapper,
) {

    /**
     * Returns the banner of [SyncProgressBannerMapper], except that a `User` pause cause shows
     * [SyncProgressBanner.PausedByUser] unless Offline or a quota banner applies. [status] must come
     * from [mega.privacy.android.feature.sync.domain.usecase.progress.ApplyUserPauseToSyncProgressUseCase].
     * Returns null until the status is seeded and the engine state is known.
     */
    operator fun invoke(
        status: SyncProgressStatus,
        blockers: SyncProgressBlockers,
        engine: SyncEngineState?,
        list: SyncTransferList?,
        rowStates: Map<Int, SyncTransferRowState>,
        isRetryingTransferOverQuota: Boolean,
    ): SyncProgressBanner? {
        val banner = bannerMapper(
            status = status,
            blockers = blockers,
            engine = engine,
            list = list,
            rowStates = rowStates,
            isRetryingTransferOverQuota = isRetryingTransferOverQuota,
        )
        val isPausedByUser = (status.phase as? SyncProgressPhase.Paused)?.cause == SyncPauseCause.User
        // Repeats the base gate so that a user pause shows nothing while the engine state is unknown.
        val isKnown = status.isSeeded && engine != null && engine.status != SyncEngineStatus.NotSeeded
        if (!isKnown || !isPausedByUser) return banner
        // A resume cannot lift Offline or a quota banner, so they stay first. The user pause ranks above the
        // condition and transfer pause banners because the user can undo it at once.
        return when (banner) {
            SyncProgressBanner.Offline,
            SyncProgressBanner.StorageOverQuota,
            SyncProgressBanner.TransferOverQuota -> banner

            else -> SyncProgressBanner.PausedByUser
        }
    }
}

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
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.sync.DeviceFolderUINodeErrorMessageMapper
import javax.inject.Inject

/** Maps one sync's status, blockers and shown rows to its primary banner, including the user pause and error stop. */
internal class SyncItemProgressBannerMapper @Inject constructor(
    private val bannerMapper: SyncProgressBannerMapper,
    private val errorMessageMapper: DeviceFolderUINodeErrorMessageMapper,
) {

    /**
     * Returns the banner of [SyncProgressBannerMapper], except that a `User` pause cause shows
     * [SyncProgressBanner.PausedByUser] and an `Error` phase shows [SyncProgressBanner.SyncError], unless
     * Offline or a quota banner applies. [status] must come from
     * [mega.privacy.android.feature.sync.domain.usecase.progress.ApplyUserPauseToSyncProgressUseCase].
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
        val phase = status.phase
        val ownBanner = when {
            phase is SyncProgressPhase.Error -> SyncProgressBanner.SyncError(
                errorMessageMapper(phase.error) ?: sharedR.string.general_sync_message_unknown_error
            )

            (phase as? SyncProgressPhase.Paused)?.cause == SyncPauseCause.User -> SyncProgressBanner.PausedByUser
            else -> null
        }
        // Repeats the base gate so that the banners of this sync show nothing while the engine state is unknown.
        val isKnown = status.isSeeded && engine != null && engine.status != SyncEngineStatus.NotSeeded
        if (!isKnown || ownBanner == null) return banner
        // A resume or an error fix cannot lift Offline or a quota banner, so they stay first. The banners of
        // this sync rank above the condition and transfer pause banners because they describe this sync.
        return when (banner) {
            SyncProgressBanner.Offline,
            SyncProgressBanner.StorageOverQuota,
            SyncProgressBanner.TransferOverQuota -> banner

            else -> ownBanner
        }
    }
}

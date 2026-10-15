package mega.privacy.android.feature.sync.ui.mapper.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilterCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressStatusLine
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressUiState
import javax.inject.Inject

/**
 * Assembles [SyncProgressUiState] from the inputs of the sync progress screen.
 */
internal class SyncProgressUiStateMapper @Inject constructor(
    private val bodyMapper: SyncProgressBodyMapper,
    private val bannerMapper: SyncProgressBannerMapper,
    private val summaryMapper: SyncProgressSummaryUiModelMapper,
) {

    /**
     * Maps the inputs to the screen state. [pendingList] is the selected pending tab's
     * projection; [rowStates] and [bands] are keyed by tag and go to [SyncProgressBodyMapper], and
     * [rowStates] also to [SyncProgressBannerMapper]. [engine] is null until it arrives.
     * [completedBody] comes mapped, because the Completed list changes far less often than the rest.
     */
    operator fun invoke(
        status: SyncProgressStatus,
        pendingList: SyncTransferList?,
        completedList: SyncTransferList?,
        completedBody: SyncProgressCompletedBody,
        blockers: SyncProgressBlockers,
        isRootNodeReady: Boolean,
        rowStates: Map<Int, SyncTransferRowState>,
        bands: Map<Int, Int>,
        isRetryingTransferOverQuota: Boolean,
        engine: SyncEngineState? = null,
        store: SyncTransferStoreState? = null,
        speeds: SyncTransferSpeeds? = null,
    ) = SyncProgressUiState(
        filesLeft = status.filesLeft,
        activeBody = bodyMapper(
            status = status,
            list = pendingList,
            blockers = blockers,
            isRootNodeReady = isRootNodeReady,
            rowStates = rowStates,
            bands = bands,
            isRetryingTransferOverQuota = isRetryingTransferOverQuota,
            engine = engine,
        ),
        completedBody = completedBody,
        areTransfersPaused = blockers.areTransfersPaused,
        // Every filter carries the same counters, so the Completed list fills them while the
        // pending projection is still on its way.
        filterCounts = (pendingList ?: completedList)?.counts ?: SyncTransferFilterCounts.Empty,
        engineStatus = engine?.status,
        banner = bannerMapper(
            status = status,
            blockers = blockers,
            engine = engine,
            list = pendingList,
            rowStates = rowStates,
            isRetryingTransferOverQuota = isRetryingTransferOverQuota,
        ),
        showIssuesBanner = (engine?.issueCount ?: 0) > 0,
        statusLine = statusLineOf(status = status, engine = engine),
        summary = store?.let { summaryMapper(status = status, store = it, speeds = speeds) },
    )

    private fun statusLineOf(
        status: SyncProgressStatus,
        engine: SyncEngineState?,
    ): SyncProgressStatusLine? = when {
        engine == null || engine.status == SyncEngineStatus.NotSeeded -> null
        // The engine does not report work that has no sync transfer (as on desktop), but the episode still
        // counts those files.
        engine.status is SyncEngineStatus.UpToDate && status.phase == SyncProgressPhase.Transferring ->
            SyncProgressStatusLine.Preparing(filesLeft = status.filesLeft)

        else -> SyncProgressStatusLine.Engine(engine.status)
    }
}

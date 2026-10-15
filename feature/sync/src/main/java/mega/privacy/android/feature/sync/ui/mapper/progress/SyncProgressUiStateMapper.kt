package mega.privacy.android.feature.sync.ui.mapper.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseToggle
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilterCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressStatusLine
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressUiState
import javax.inject.Inject

/**
 * Assembles [SyncProgressUiState] from the inputs of the sync progress screen.
 */
internal class SyncProgressUiStateMapper @Inject constructor(
    private val bodyMapper: SyncProgressBodyMapper,
    private val bannerMapper: SyncProgressBannerMapper,
    private val summaryMapper: SyncProgressSummaryUiModelMapper,
    private val filteredBodyMapper: SyncProgressFilteredBodyMapper,
) {

    /**
     * Maps the inputs to the screen state. [pendingList] is the selected pending tab's
     * projection; [rowStates] and [bands] are keyed by tag and go to [SyncProgressBodyMapper], and
     * [rowStates] also to [SyncProgressBannerMapper]. [engine] is null until it arrives.
     * [completedBody] comes mapped, because the Completed list changes far less often than the rest.
     * [filteredList] is the projection of [filter], or null until it arrives; the filtered body
     * stays null until the store is seeded, so that no filter reads as "no results" too early.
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
        pauseToggle: SyncPauseToggle = SyncPauseToggle.PauseAll,
        selectedTab: SyncProgressTab = SyncProgressTab.Active,
        filter: SyncTransferFilter? = null,
        filteredList: SyncTransferList? = null,
    ) = SyncProgressUiState(
        selectedTab = selectedTab,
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
            showMoreWaiting = selectedTab.showsMoreWaiting(),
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
        pauseToggle = pauseToggle,
        filter = filter,
        filteredBody = if (filter != null && filteredList?.isSeeded == true) {
            filteredBodyMapper(
                list = filteredList,
                blockers = blockers,
                rowStates = rowStates,
                bands = bands,
                isRetryingTransferOverQuota = isRetryingTransferOverQuota,
            )
        } else {
            null
        },
    )

    private fun SyncProgressTab.showsMoreWaiting(): Boolean = when (this) {
        SyncProgressTab.Active, SyncProgressTab.Completed -> true
        SyncProgressTab.Uploads, SyncProgressTab.Downloads -> false
    }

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

package mega.privacy.android.feature.sync.ui.progress

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseToggle
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearAllCompletedSyncTransfersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearCompletedSyncTransferUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearVisibleCompletedSyncTransfersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.GetSyncTransferRowStateUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorLoggedInRootNodeUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorRetryingSyncTransferOverQuotaUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncEngineStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncPauseToggleUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressBlockersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferListUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferSpeedsUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferStoreUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.PauseSyncTransferUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseAllSyncsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeAllSyncsUseCase
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncActiveTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncCompletedTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBannerMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBodyMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressCompletedBodyMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressFilteredBodyMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressSummaryUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressUiStateMapper
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

/**
 * Builds the real [SyncProgressUiStateMapper] chain. A test that needs its own mapper passes only
 * that one by name.
 */
internal fun createSyncProgressUiStateMapper(
    bodyMapper: SyncProgressBodyMapper = SyncProgressBodyMapper(SyncActiveTransferUiModelMapper()),
    bannerMapper: SyncProgressBannerMapper = SyncProgressBannerMapper(),
    summaryMapper: SyncProgressSummaryUiModelMapper = SyncProgressSummaryUiModelMapper(),
    filteredBodyMapper: SyncProgressFilteredBodyMapper = SyncProgressFilteredBodyMapper(
        activeMapper = SyncActiveTransferUiModelMapper(),
        completedMapper = SyncCompletedTransferUiModelMapper(),
    ),
): SyncProgressUiStateMapper = SyncProgressUiStateMapper(
    bodyMapper = bodyMapper,
    bannerMapper = bannerMapper,
    summaryMapper = summaryMapper,
    filteredBodyMapper = filteredBodyMapper,
)

/**
 * Builds a [SyncProgressViewModel] with neutral mocks and the real pure chain. A test passes by
 * name only the mocks it stubs or verifies. The status, blockers and store defaults emit at once
 * (the store seeded and empty), and the list, speeds and retrying over quota defaults emit
 * nothing, which the ViewModel must read as "not arrived". The root node is ready and the engine
 * is up to date.
 */
internal fun createSyncProgressViewModel(
    monitorSyncProgressStatusUseCase: MonitorSyncProgressStatusUseCase = mock {
        on { invoke() } doReturn MutableStateFlow(status(phase = SyncProgressPhase.UpToDate))
    },
    monitorSyncTransferListUseCase: MonitorSyncTransferListUseCase = mock {
        on { invoke(any(), any()) } doReturn emptyFlow()
    },
    monitorSyncProgressBlockersUseCase: MonitorSyncProgressBlockersUseCase = mock {
        on { invoke() } doReturn MutableStateFlow(blockers())
    },
    monitorSyncTransferSpeedsUseCase: MonitorSyncTransferSpeedsUseCase = mock {
        on { invoke() } doReturn emptyFlow()
    },
    getSyncTransferRowStateUseCase: GetSyncTransferRowStateUseCase = GetSyncTransferRowStateUseCase(),
    monitorRetryingSyncTransferOverQuotaUseCase: MonitorRetryingSyncTransferOverQuotaUseCase = mock {
        on { invoke() } doReturn emptyFlow()
    },
    monitorLoggedInRootNodeUseCase: MonitorLoggedInRootNodeUseCase = mock {
        on { invoke() } doReturn MutableStateFlow<NodeId?>(NodeId(1L))
    },
    monitorSyncEngineStatusUseCase: MonitorSyncEngineStatusUseCase = mock {
        on { invoke() } doReturn MutableStateFlow(engine())
    },
    syncProgressCompletedBodyMapper: SyncProgressCompletedBodyMapper =
        SyncProgressCompletedBodyMapper(SyncCompletedTransferUiModelMapper()),
    syncProgressUiStateMapper: SyncProgressUiStateMapper = createSyncProgressUiStateMapper(),
    defaultDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
    monitorSyncTransferStoreUseCase: MonitorSyncTransferStoreUseCase = mock {
        on { invoke() } doReturn flowOf(store())
    },
    monitorSyncPauseToggleUseCase: MonitorSyncPauseToggleUseCase = mock {
        on { invoke() } doReturn MutableStateFlow(SyncPauseToggle.PauseAll)
    },
    pauseAllSyncsUseCase: PauseAllSyncsUseCase = mock {
        on { invoke() } doReturn 0
    },
    resumeAllSyncsUseCase: ResumeAllSyncsUseCase = mock {
        on { invoke() } doReturn 0
    },
    pauseSyncTransferUseCase: PauseSyncTransferUseCase = mock {
        on { invoke(any(), any()) } doReturn true
    },
    clearCompletedSyncTransferUseCase: ClearCompletedSyncTransferUseCase = mock(),
    clearAllCompletedSyncTransfersUseCase: ClearAllCompletedSyncTransfersUseCase = mock(),
    clearVisibleCompletedSyncTransfersUseCase: ClearVisibleCompletedSyncTransfersUseCase = mock(),
): SyncProgressViewModel = SyncProgressViewModel(
    monitorSyncProgressStatusUseCase = monitorSyncProgressStatusUseCase,
    monitorSyncTransferListUseCase = monitorSyncTransferListUseCase,
    monitorSyncProgressBlockersUseCase = monitorSyncProgressBlockersUseCase,
    monitorSyncTransferSpeedsUseCase = monitorSyncTransferSpeedsUseCase,
    getSyncTransferRowStateUseCase = getSyncTransferRowStateUseCase,
    monitorRetryingSyncTransferOverQuotaUseCase = monitorRetryingSyncTransferOverQuotaUseCase,
    monitorLoggedInRootNodeUseCase = monitorLoggedInRootNodeUseCase,
    monitorSyncEngineStatusUseCase = monitorSyncEngineStatusUseCase,
    monitorSyncPauseToggleUseCase = monitorSyncPauseToggleUseCase,
    pauseAllSyncsUseCase = pauseAllSyncsUseCase,
    resumeAllSyncsUseCase = resumeAllSyncsUseCase,
    pauseSyncTransferUseCase = pauseSyncTransferUseCase,
    clearCompletedSyncTransferUseCase = clearCompletedSyncTransferUseCase,
    clearAllCompletedSyncTransfersUseCase = clearAllCompletedSyncTransfersUseCase,
    clearVisibleCompletedSyncTransfersUseCase = clearVisibleCompletedSyncTransfersUseCase,
    syncProgressCompletedBodyMapper = syncProgressCompletedBodyMapper,
    syncProgressUiStateMapper = syncProgressUiStateMapper,
    defaultDispatcher = defaultDispatcher,
    monitorSyncTransferStoreUseCase = monitorSyncTransferStoreUseCase,
)

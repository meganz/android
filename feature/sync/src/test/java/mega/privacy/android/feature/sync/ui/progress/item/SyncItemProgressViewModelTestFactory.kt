package mega.privacy.android.feature.sync.ui.progress.item

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.usecase.progress.ApplyUserPauseToSyncProgressUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearCompletedSyncTransferUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.ClearSyncCompletedTransfersOfSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.GetSyncPauseActionUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.GetSyncTransferRowStateUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.GroupSyncCompletedTransfersByDayUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorLoggedInRootNodeUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorRetryingSyncTransferOverQuotaUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncEngineStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncItemTransferListUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressBlockersUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncProgressStatusUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncRunSnapshotUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferSpeedsUseCase
import mega.privacy.android.feature.sync.domain.usecase.solvedissue.ClearSolvedIssueByIdUseCase
import mega.privacy.android.feature.sync.domain.usecase.solvedissue.MonitorSyncSolvedIssuesBySyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.GetFolderPairsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesBySyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseSyncByUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeSyncByUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorUserPausedSyncIdsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.SetSyncByWiFiUseCase
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncActiveTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncCompletedTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBannerMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBodyMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.item.SyncItemProgressBannerMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.item.SyncItemProgressStateMapper
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.engine
import mega.privacy.android.feature.sync.ui.progress.status
import mega.privacy.android.shared.sync.DeviceFolderUINodeErrorMessageMapper
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import timber.log.Timber

internal const val SYNC_ID = 42L
internal const val OTHER_SYNC_ID = 7L
internal const val NOW_MILLIS = 1_727_700_000_000L

/**
 * Builds a [SyncItemProgressViewModel] with neutral mocks and the real pure chain. A test passes by
 * name only the mocks it stubs or verifies. The status, engine, blockers, run snapshot (the sync
 * Running) and user-paused ids emit at once; the lists, speeds and retrying over quota emit nothing,
 * which the ViewModel must read as "not arrived". The issues and solved issues are empty.
 */
internal fun createSyncItemProgressViewModel(
    syncId: Long = SYNC_ID,
    monitorSyncProgressStatusUseCase: MonitorSyncProgressStatusUseCase = mock {
        on { invoke(any()) } doReturn MutableStateFlow(status(phase = SyncProgressPhase.UpToDate))
    },
    monitorSyncEngineStatusUseCase: MonitorSyncEngineStatusUseCase = mock {
        on { invoke(any()) } doReturn MutableStateFlow(engine())
    },
    monitorSyncItemTransferListUseCase: MonitorSyncItemTransferListUseCase = mock {
        on { invoke(any(), any(), any()) } doReturn emptyFlow()
    },
    monitorSyncProgressBlockersUseCase: MonitorSyncProgressBlockersUseCase = mock {
        on { invoke() } doReturn MutableStateFlow(blockers())
    },
    monitorSyncTransferSpeedsUseCase: MonitorSyncTransferSpeedsUseCase = mock {
        on { invoke() } doReturn emptyFlow()
    },
    monitorRetryingSyncTransferOverQuotaUseCase: MonitorRetryingSyncTransferOverQuotaUseCase = mock {
        on { invoke() } doReturn emptyFlow()
    },
    monitorLoggedInRootNodeUseCase: MonitorLoggedInRootNodeUseCase = mock {
        on { invoke() } doReturn MutableStateFlow<NodeId?>(NodeId(1L))
    },
    monitorSyncRunSnapshotUseCase: MonitorSyncRunSnapshotUseCase = mock {
        on { invoke() } doReturn MutableStateFlow(runSnapshot(syncWorkState(SYNC_ID, SyncRunState.Running)))
    },
    monitorUserPausedSyncIdsUseCase: MonitorUserPausedSyncIdsUseCase = mock {
        on { invoke() } doReturn MutableStateFlow(emptySet())
    },
    monitorSyncStalledIssuesBySyncUseCase: MonitorSyncStalledIssuesBySyncUseCase = mock {
        on { invoke(any()) } doReturn flowOf(emptyList())
    },
    monitorSyncSolvedIssuesBySyncUseCase: MonitorSyncSolvedIssuesBySyncUseCase = mock {
        on { invoke(any()) } doReturn flowOf(emptyList())
    },
    getFolderPairsUseCase: GetFolderPairsUseCase = mock {
        onBlocking { invoke() } doReturn listOf(folderPair())
    },
    getSyncTransferRowStateUseCase: GetSyncTransferRowStateUseCase = GetSyncTransferRowStateUseCase(),
    applyUserPauseToSyncProgressUseCase: ApplyUserPauseToSyncProgressUseCase =
        ApplyUserPauseToSyncProgressUseCase(),
    getSyncPauseActionUseCase: GetSyncPauseActionUseCase = GetSyncPauseActionUseCase(),
    groupSyncCompletedTransfersByDayUseCase: GroupSyncCompletedTransfersByDayUseCase =
        GroupSyncCompletedTransfersByDayUseCase(),
    pauseSyncByUserUseCase: PauseSyncByUserUseCase = mock {
        onBlocking { invoke(any()) } doReturn true
    },
    resumeSyncByUserUseCase: ResumeSyncByUserUseCase = mock {
        onBlocking { invoke(any()) } doReturn true
    },
    clearSyncCompletedTransfersOfSyncUseCase: ClearSyncCompletedTransfersOfSyncUseCase = mock(),
    clearCompletedSyncTransferUseCase: ClearCompletedSyncTransferUseCase = mock(),
    clearSolvedIssueByIdUseCase: ClearSolvedIssueByIdUseCase = mock(),
    setSyncByWiFiUseCase: SetSyncByWiFiUseCase = mock(),
    syncItemProgressBannerMapper: SyncItemProgressBannerMapper =
        SyncItemProgressBannerMapper(SyncProgressBannerMapper(), DeviceFolderUINodeErrorMessageMapper()),
    syncItemProgressStateMapper: SyncItemProgressStateMapper = SyncItemProgressStateMapper(
        bodyMapper = SyncProgressBodyMapper(activeMapper = SyncActiveTransferUiModelMapper()),
        completedMapper = SyncCompletedTransferUiModelMapper(),
    ),
    currentTimeProvider: () -> Long = { NOW_MILLIS },
    defaultDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
): SyncItemProgressViewModel = SyncItemProgressViewModel(
    syncId = syncId,
    monitorSyncProgressStatusUseCase = monitorSyncProgressStatusUseCase,
    monitorSyncEngineStatusUseCase = monitorSyncEngineStatusUseCase,
    monitorSyncItemTransferListUseCase = monitorSyncItemTransferListUseCase,
    monitorSyncProgressBlockersUseCase = monitorSyncProgressBlockersUseCase,
    monitorSyncTransferSpeedsUseCase = monitorSyncTransferSpeedsUseCase,
    monitorRetryingSyncTransferOverQuotaUseCase = monitorRetryingSyncTransferOverQuotaUseCase,
    monitorLoggedInRootNodeUseCase = monitorLoggedInRootNodeUseCase,
    monitorSyncRunSnapshotUseCase = monitorSyncRunSnapshotUseCase,
    monitorUserPausedSyncIdsUseCase = monitorUserPausedSyncIdsUseCase,
    monitorSyncStalledIssuesBySyncUseCase = monitorSyncStalledIssuesBySyncUseCase,
    monitorSyncSolvedIssuesBySyncUseCase = monitorSyncSolvedIssuesBySyncUseCase,
    getFolderPairsUseCase = getFolderPairsUseCase,
    getSyncTransferRowStateUseCase = getSyncTransferRowStateUseCase,
    applyUserPauseToSyncProgressUseCase = applyUserPauseToSyncProgressUseCase,
    getSyncPauseActionUseCase = getSyncPauseActionUseCase,
    groupSyncCompletedTransfersByDayUseCase = groupSyncCompletedTransfersByDayUseCase,
    pauseSyncByUserUseCase = pauseSyncByUserUseCase,
    resumeSyncByUserUseCase = resumeSyncByUserUseCase,
    clearSyncCompletedTransfersOfSyncUseCase = clearSyncCompletedTransfersOfSyncUseCase,
    clearCompletedSyncTransferUseCase = clearCompletedSyncTransferUseCase,
    clearSolvedIssueByIdUseCase = clearSolvedIssueByIdUseCase,
    setSyncByWiFiUseCase = setSyncByWiFiUseCase,
    syncItemProgressBannerMapper = syncItemProgressBannerMapper,
    syncItemProgressStateMapper = syncItemProgressStateMapper,
    currentTimeProvider = currentTimeProvider,
    defaultDispatcher = defaultDispatcher,
)

internal fun folderPair(
    id: Long = SYNC_ID,
    name: String = "Camera",
    syncType: SyncType = SyncType.TYPE_TWOWAY,
) = FolderPair(
    id = id,
    syncType = syncType,
    pairName = name,
    localFolderPath = "content://com.android.externalstorage.documents/tree/primary%3A$name",
    remoteFolder = RemoteFolder(NodeId(id), "/$name"),
    syncStatus = SyncStatus.SYNCING,
)

internal fun stalledIssue(id: String, syncId: Long = SYNC_ID) = StalledIssue(
    id = id,
    syncId = syncId,
    nodeIds = listOf(NodeId(1L)),
    localPaths = listOf("/storage/emulated/0/Sync/$id.jpg"),
    issueType = StallIssueType.LocalAndRemoteChangedSinceLastSyncedStateUserMustChoose,
    conflictName = "$id.jpg",
    nodeNames = listOf("$id.jpg"),
)

internal fun solvedIssue(id: Int, syncId: Long = SYNC_ID) = SolvedIssue(
    syncId = syncId,
    nodeIds = listOf(NodeId(id.toLong())),
    localPaths = listOf("/storage/emulated/0/Sync/$id.jpg"),
    resolutionExplanation = "Chose the local file",
    id = id,
    solvedAt = NOW_MILLIS - id,
)

internal fun syncWorkState(
    syncId: Long = SYNC_ID,
    runState: SyncRunState = SyncRunState.Running,
    error: SyncError? = null,
) = SyncWorkState(
    syncId = syncId,
    runState = runState,
    isStorageOverQuota = false,
    stats = null,
    runningSinceMillis = null,
    error = error,
)

internal fun runSnapshot(vararg syncs: SyncWorkState) = SyncRunSnapshot(
    isSeeded = true,
    syncs = syncs.sortedBy { it.syncId },
    progress = SyncEpisodeProgress.None,
)

/** Records the priority and the throwable of every log line. */
internal class RecordingTree : Timber.Tree() {
    val logs = mutableListOf<LogLine>()

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        logs += LogLine(priority, t)
    }

    data class LogLine(val priority: Int, val throwable: Throwable?)
}

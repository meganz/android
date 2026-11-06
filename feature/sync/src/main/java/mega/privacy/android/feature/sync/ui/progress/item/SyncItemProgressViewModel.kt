package mega.privacy.android.feature.sync.ui.progress.item

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.qualifier.SystemTime
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowContext
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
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
import mega.privacy.android.feature.sync.ui.mapper.progress.item.SyncItemProgressBannerMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.item.SyncItemProgressStateMapper
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssueTarget
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import mega.privacy.android.feature.sync.ui.progress.TOGGLE_SETTLE_TIMEOUT
import mega.privacy.android.feature.sync.ui.progress.TOGGLE_TAP_GUARD
import timber.log.Timber
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds

/**
 * Exposes the typed state of the progress screen of the sync [syncId]. The inputs are collected only
 * while [uiState] has subscribers, and the mapping runs on the default dispatcher. An input failure is
 * logged, and [uiState] then keeps its last value, while the events and their consume actions still work.
 */
@HiltViewModel(assistedFactory = SyncItemProgressViewModel.Factory::class)
internal class SyncItemProgressViewModel @AssistedInject constructor(
    @Assisted private val syncId: Long,
    private val monitorSyncProgressStatusUseCase: MonitorSyncProgressStatusUseCase,
    private val monitorSyncEngineStatusUseCase: MonitorSyncEngineStatusUseCase,
    private val monitorSyncItemTransferListUseCase: MonitorSyncItemTransferListUseCase,
    private val monitorSyncProgressBlockersUseCase: MonitorSyncProgressBlockersUseCase,
    private val monitorSyncTransferSpeedsUseCase: MonitorSyncTransferSpeedsUseCase,
    private val monitorRetryingSyncTransferOverQuotaUseCase: MonitorRetryingSyncTransferOverQuotaUseCase,
    private val monitorLoggedInRootNodeUseCase: MonitorLoggedInRootNodeUseCase,
    private val monitorSyncRunSnapshotUseCase: MonitorSyncRunSnapshotUseCase,
    private val monitorUserPausedSyncIdsUseCase: MonitorUserPausedSyncIdsUseCase,
    private val monitorSyncStalledIssuesBySyncUseCase: MonitorSyncStalledIssuesBySyncUseCase,
    private val monitorSyncSolvedIssuesBySyncUseCase: MonitorSyncSolvedIssuesBySyncUseCase,
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val getSyncTransferRowStateUseCase: GetSyncTransferRowStateUseCase,
    private val applyUserPauseToSyncProgressUseCase: ApplyUserPauseToSyncProgressUseCase,
    private val getSyncPauseActionUseCase: GetSyncPauseActionUseCase,
    private val groupSyncCompletedTransfersByDayUseCase: GroupSyncCompletedTransfersByDayUseCase,
    private val pauseSyncByUserUseCase: PauseSyncByUserUseCase,
    private val resumeSyncByUserUseCase: ResumeSyncByUserUseCase,
    private val clearSyncCompletedTransfersOfSyncUseCase: ClearSyncCompletedTransfersOfSyncUseCase,
    private val clearCompletedSyncTransferUseCase: ClearCompletedSyncTransferUseCase,
    private val clearSolvedIssueByIdUseCase: ClearSolvedIssueByIdUseCase,
    private val setSyncByWiFiUseCase: SetSyncByWiFiUseCase,
    private val syncItemProgressBannerMapper: SyncItemProgressBannerMapper,
    private val syncItemProgressStateMapper: SyncItemProgressStateMapper,
    @SystemTime private val currentTimeProvider: () -> Long,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(syncId: Long): SyncItemProgressViewModel
    }

    private val selectedTab = MutableStateFlow(SyncItemProgressTab.Active)
    private val openIssueEventChannel = Channel<StateEventWithContent<SyncItemIssueTarget>>(Channel.BUFFERED)
    private val openSettingsEventChannel = Channel<StateEventWithContent<Long>>(Channel.BUFFERED)
    private val openUpgradeEventChannel = Channel<StateEvent>(Channel.BUFFERED)

    // Carries only the consumption, because the trigger comes from the status.
    private val closedEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private var pauseJob: Job? = null
    private val pauseTarget = MutableStateFlow<SyncPauseAction?>(null)

    /** One subscription serves the state and the close rule, so that both read the same timeline. */
    private val monitoredStatus: StateFlow<SyncProgressStatus?> by lazy(LazyThreadSafetyMode.NONE) {
        monitorSyncProgressStatusUseCase(syncId)
            .flowOn(defaultDispatcher)
            // The sharing coroutine runs in viewModelScope, where an uncaught failure would crash.
            .catch { Timber.e(it, "Failed to monitor the status of one sync") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
    }

    /**
     * The narrowed work state of the sync, null until it is known. It emits on a change of the run state
     * or of the error stop only, because the stats change every second.
     */
    private val monitoredSyncWorkState: StateFlow<SyncWorkState?> by lazy(LazyThreadSafetyMode.NONE) {
        monitorSyncRunSnapshotUseCase()
            .map { it.narrowedTo(syncId).syncs.firstOrNull() }
            .distinctUntilChanged { old, new ->
                old?.runState == new?.runState && old?.isStoppedByError == new?.isStoppedByError
            }
            .flowOn(defaultDispatcher)
            .catch { Timber.e(it, "Failed to monitor the run state of one sync") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
    }

    /**
     * The derived pause action, null until the run state is known. The screen and the settle wait
     * share one subscription, so that both see the same value at the same time.
     */
    private val monitoredPauseAction: StateFlow<SyncPauseAction?> by lazy(LazyThreadSafetyMode.NONE) {
        combine(monitorIsPausedByUser(), monitoredSyncWorkState) { isPausedByUser, sync ->
            sync?.let { getSyncPauseActionUseCase(isPausedByUser, it) }
        }
            .flowOn(defaultDispatcher)
            .catch { Timber.e(it, "Failed to monitor the pause action of one sync") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
    }

    /** The one public state. Lazy; the inputs are collected only while it has subscribers. */
    val uiState: StateFlow<SyncItemProgressUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            // Caught here, so that `combine` keeps the last state and the events still reach the screen.
            monitorProgressInputs().map { it.toUiState() }
                .catch { Timber.e(it, "Failed to monitor the inputs of one sync") },
            openIssueEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            openSettingsEventChannel.receiveAsFlow().onStart { emit(consumed()) },
            openUpgradeEventChannel.receiveAsFlow().onStart { emit(consumed) },
            monitorClosedEvent(),
        ) { state, openIssue, openSettings, openUpgrade, closed ->
            state.copy(
                openIssueEvent = openIssue,
                openSettingsEvent = openSettings,
                openUpgradeEvent = openUpgrade,
                closedEvent = closed,
            )
        }
            .flowOn(defaultDispatcher)
            .catch { Timber.e(it, "Failed to monitor the progress of one sync") }
            .asUiStateFlow(viewModelScope, SyncItemProgressUiState())
    }

    fun handleAction(action: SyncItemProgressAction) {
        when (action) {
            is SyncItemProgressAction.SelectTab -> selectedTab.value = action.tab
            SyncItemProgressAction.TogglePause -> togglePause()
            SyncItemProgressAction.ClearCompleted ->
                launchLogged { clearSyncCompletedTransfersOfSyncUseCase(syncId) }

            is SyncItemProgressAction.ClearCompletedRow ->
                launchLogged { clearCompletedSyncTransferUseCase(action.tag) }

            is SyncItemProgressAction.ClearSolvedIssue ->
                launchLogged { clearSolvedIssueByIdUseCase(action.id) }

            // The app-wide condition monitor resumes the syncs, and the status shows the result.
            SyncItemProgressAction.AllowMobileData -> launchLogged { setSyncByWiFiUseCase(false) }
            is SyncItemProgressAction.OpenIssue ->
                openIssueEventChannel.trySend(triggered(SyncItemIssueTarget(syncId, action.issueId)))

            SyncItemProgressAction.OpenSettings -> openSettingsEventChannel.trySend(triggered(syncId))
            SyncItemProgressAction.OpenUpgrade -> openUpgradeEventChannel.trySend(triggered)
            SyncItemProgressAction.OpenIssueEventConsumed -> openIssueEventChannel.trySend(consumed())
            SyncItemProgressAction.OpenSettingsEventConsumed -> openSettingsEventChannel.trySend(consumed())
            SyncItemProgressAction.OpenUpgradeEventConsumed -> openUpgradeEventChannel.trySend(consumed)
            SyncItemProgressAction.ClosedEventConsumed -> closedEventChannel.trySend(consumed)
        }
    }

    /**
     * Reads the action the screen shows at the tap and shows the opposite at once, because the SDK
     * reports no result for a sync pause. A tap while a toggle runs or settles, or within
     * [TOGGLE_TAP_GUARD] of the previous tap, is ignored. A tap on a sync that an error stopped is
     * ignored too, because the pause use cases reject it.
     */
    private fun togglePause() {
        if (pauseJob?.isActive == true || !uiState.value.isPauseEnabled) return
        val action = uiState.value.pauseAction
        val target = action.opposite()
        pauseJob = viewModelScope.launch {
            // The child keeps pauseJob active, because the request and the settle can end in a few ms.
            launch { delay(TOGGLE_TAP_GUARD) }
            pauseTarget.value = target
            try {
                runCatching {
                    when (action) {
                        SyncPauseAction.Pause -> pauseSyncByUserUseCase(syncId)
                        SyncPauseAction.Resume -> resumeSyncByUserUseCase(syncId)
                    }
                }.onSuccess { isWritten ->
                    if (isWritten) {
                        awaitPauseAction(target)
                    } else {
                        Timber.d("The sync %s request wrote nothing", action)
                    }
                }.logAndSwallowExceptions()
            } finally {
                pauseTarget.value = null
            }
        }
    }

    /** Waits for the derived action; the request alone does not prove that the sync changed state. */
    private suspend fun awaitPauseAction(target: SyncPauseAction) {
        val settled = withTimeoutOrNull(TOGGLE_SETTLE_TIMEOUT) {
            monitoredPauseAction.first { it == target }
        }
        if (settled == null) Timber.w("The sync pause action did not settle within %s", TOGGLE_SETTLE_TIMEOUT)
    }

    private fun SyncPauseAction.opposite(): SyncPauseAction = when (this) {
        SyncPauseAction.Pause -> SyncPauseAction.Resume
        SyncPauseAction.Resume -> SyncPauseAction.Pause
    }

    private fun launchLogged(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() }.logAndSwallowExceptions() }
    }

    private fun monitorProgressInputs(): Flow<ProgressInputs> = combine(
        monitoredStatus.filterNotNull(),
        monitorSyncEngineStatusUseCase(syncId).nullUntilFirst(),
        monitorSyncItemTransferListUseCase(syncId, SyncTransferFilter.Pending).nullUntilFirst(),
        monitorSyncProgressBlockersUseCase(),
        monitorSyncTransferSpeedsUseCase().nullUntilFirst(),
    ) { status, engine, pendingList, blockers, speeds ->
        ProgressInputs(
            status = status,
            engine = engine,
            pendingList = pendingList,
            blockers = blockers,
            speeds = speeds,
        )
    }.combine(
        // No retrying row is known until the store emits, so `combine` must not wait for it.
        monitorRetryingSyncTransferOverQuotaUseCase().onStart { emit(false) }
    ) { inputs, value ->
        inputs.copy(isRetryingTransferOverQuota = value)
    }.combine(monitorRootNodeReady()) { inputs, isReady ->
        inputs.copy(isRootNodeReady = isReady)
    }.combine(monitorIsPausedByUser()) { inputs, isPausedByUser ->
        inputs.copy(isPausedByUser = isPausedByUser)
    }.combine(monitorPauseAction()) { inputs, pauseAction ->
        inputs.copy(pauseAction = pauseAction)
    }.combine(monitorIsPauseEnabled()) { inputs, isEnabled ->
        inputs.copy(isPauseEnabled = isEnabled)
    }.combine(monitorCompletedDays()) { inputs, days ->
        inputs.copy(completedDays = days)
    }.combine(monitorSyncStalledIssuesBySyncUseCase(syncId).nullUntilFirst()) { inputs, issues ->
        inputs.copy(issues = issues)
    }.combine(monitorSyncSolvedIssuesBySyncUseCase(syncId).nullUntilFirst()) { inputs, solved ->
        inputs.copy(solvedIssues = solved)
    }.combine(flow { emit(readTitle()) }.onStart { emit(null) }) { inputs, title ->
        inputs.copy(title = title)
    }.combine(selectedTab) { inputs, tab ->
        inputs.copy(selectedTab = tab)
    }

    /** Raises the closed event once the sync has been missing for [CLOSE_GRACE]; a cold start can hide it briefly. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorClosedEvent(): Flow<StateEvent> = merge(
        monitoredStatus.filterNotNull()
            .map { it.phase == SyncProgressPhase.NoSyncs }
            .distinctUntilChanged()
            .transformLatest { isGone ->
                if (isGone) {
                    delay(CLOSE_GRACE)
                    emit(triggered)
                }
            },
        closedEventChannel.receiveAsFlow(),
    ).onStart { emit(consumed) }

    /**
     * Shows the target of a tap until it settles, else the derived action. The lambda reads the
     * current derived value, not the one `combine` received, because the settle wait can clear the
     * target before `combine` receives the value that settled it.
     */
    private fun monitorPauseAction(): Flow<SyncPauseAction> = combine(
        pauseTarget,
        monitoredPauseAction,
    ) { target, _ -> target ?: monitoredPauseAction.value ?: SyncPauseAction.Pause }

    /** The pause use cases reject a sync that an error stopped, so its action is disabled. */
    private fun monitorIsPauseEnabled(): Flow<Boolean> =
        monitoredSyncWorkState.map { it?.isStoppedByError != true }.distinctUntilChanged()

    private fun monitorIsPausedByUser(): Flow<Boolean> =
        monitorUserPausedSyncIdsUseCase().map { syncId in it }.distinctUntilChanged()

    /** Groups only when the completed list emits, because the grouping reads the clock and every row. */
    private fun monitorCompletedDays(): Flow<List<Pair<SyncCompletedDay, List<SyncCompletedTransfer>>>?> =
        monitorSyncItemTransferListUseCase(syncId, SyncTransferFilter.Completed)
            .map { list ->
                if (list.isSeeded) {
                    groupSyncCompletedTransfersByDayUseCase(
                        rows = list.items.filterIsInstance<SyncTransferListItem.Finished>().map { it.transfer },
                        nowMillis = currentTimeProvider(),
                        zone = ZoneId.systemDefault(),
                    )
                } else {
                    null
                }
            }
            .onStart { emit(null) }

    /**
     * Emits false first, so that the status shows before the root node is known, then whether the
     * logged-in account's root node exists. It re-checks every [ROOT_RETRY_DELAY] after a failed read,
     * so that one failure does not keep the screen in Loading.
     */
    private fun monitorRootNodeReady(): Flow<Boolean> = monitorLoggedInRootNodeUseCase()
        .map { it != null }
        .retryWhen { cause, _ ->
            Timber.w(cause, "Root node check failed")
            delay(ROOT_RETRY_DELAY)
            true
        }
        .onStart { emit(false) }
        .distinctUntilChanged()

    private suspend fun readTitle(): SyncItemTitle? = runCatching {
        getFolderPairsUseCase().firstOrNull { pair -> pair.id == syncId }
            ?.let { SyncItemTitle(name = it.pairName, syncType = it.syncType) }
    }.logAndSwallowExceptions().getOrNull()

    private fun ProgressInputs.toUiState(): SyncItemProgressUiState {
        val userPause = applyUserPauseToSyncProgressUseCase(status, engine, isPausedByUser)
        val rowStates = rowStatesOf(pendingList, blockers, speeds)
        val banner = syncItemProgressBannerMapper(
            status = userPause.status,
            blockers = blockers,
            engine = userPause.engine,
            list = pendingList,
            rowStates = rowStates,
            isRetryingTransferOverQuota = isRetryingTransferOverQuota,
        )
        return syncItemProgressStateMapper(
            title = title,
            selectedTab = selectedTab,
            status = userPause.status,
            engine = userPause.engine,
            pendingList = pendingList,
            blockers = blockers,
            isRootNodeReady = isRootNodeReady,
            rowStates = rowStates,
            isRetryingTransferOverQuota = isRetryingTransferOverQuota,
            completedDays = completedDays,
            issues = issues,
            solvedIssues = solvedIssues,
            banner = banner,
            pauseAction = pauseAction,
        ).copy(isPauseEnabled = isPauseEnabled)
    }

    /**
     * Returns one state per active row of [list], which both mappers read by tag. The direction speed
     * is the value of the row's own direction, or null while it is not known, so the row speed is then
     * not capped.
     */
    private fun rowStatesOf(
        list: SyncTransferList?,
        blockers: SyncProgressBlockers,
        speeds: SyncTransferSpeeds?,
    ): Map<Int, SyncTransferRowState> {
        val context = SyncTransferRowContext(
            areTransfersPaused = blockers.areTransfersPaused,
            isStorageOverQuota = blockers.isStorageOverQuota,
            isTransferOverQuota = blockers.isTransferOverQuota,
        )
        return list?.items.orEmpty()
            .filterIsInstance<SyncTransferListItem.Active>()
            .associate { item ->
                val directionSpeed = when (item.row.entry.direction) {
                    SyncTransferDirection.Upload -> speeds?.uploadSpeed
                    SyncTransferDirection.Download -> speeds?.downloadSpeed
                }
                item.tag to getSyncTransferRowStateUseCase(item.row, context, directionSpeed)
            }
    }

    /** Emits null first, so that `combine` does not wait for a flow that has not emitted yet. */
    private fun <T : Any> Flow<T>.nullUntilFirst(): Flow<T?> = map<T, T?> { it }.onStart { emit(null) }

    private data class ProgressInputs(
        val status: SyncProgressStatus,
        val engine: SyncEngineState?,
        val pendingList: SyncTransferList?,
        val blockers: SyncProgressBlockers,
        val speeds: SyncTransferSpeeds?,
        val isRetryingTransferOverQuota: Boolean = false,
        val isRootNodeReady: Boolean = false,
        val isPausedByUser: Boolean = false,
        val pauseAction: SyncPauseAction = SyncPauseAction.Pause,
        val isPauseEnabled: Boolean = true,
        val completedDays: List<Pair<SyncCompletedDay, List<SyncCompletedTransfer>>>? = null,
        val issues: List<StalledIssue>? = null,
        val solvedIssues: List<SolvedIssue>? = null,
        val title: SyncItemTitle? = null,
        val selectedTab: SyncItemProgressTab = SyncItemProgressTab.Active,
    )

    internal companion object {
        /** How long the sync may be missing from the run snapshot before the closed event is raised. */
        val CLOSE_GRACE = 5.seconds
        val ROOT_RETRY_DELAY = 5.seconds
    }
}

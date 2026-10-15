package mega.privacy.android.feature.sync.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseToggle
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowContext
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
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
import mega.privacy.android.feature.sync.domain.usecase.progress.band
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseAllSyncsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeAllSyncsUseCase
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressCompletedBodyMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressUiStateMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressFilteredItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressUiState
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/**
 * Exposes the typed state of the sync progress screen. The inputs are collected only while
 * [uiState] has subscribers, and the mapping runs on the default dispatcher. An upstream failure is
 * logged, and [uiState] then keeps its last value and stops updating.
 */
@HiltViewModel
internal class SyncProgressViewModel @Inject constructor(
    private val monitorSyncProgressStatusUseCase: MonitorSyncProgressStatusUseCase,
    private val monitorSyncTransferListUseCase: MonitorSyncTransferListUseCase,
    private val monitorSyncProgressBlockersUseCase: MonitorSyncProgressBlockersUseCase,
    private val monitorSyncTransferSpeedsUseCase: MonitorSyncTransferSpeedsUseCase,
    private val getSyncTransferRowStateUseCase: GetSyncTransferRowStateUseCase,
    private val monitorRetryingSyncTransferOverQuotaUseCase: MonitorRetryingSyncTransferOverQuotaUseCase,
    private val monitorLoggedInRootNodeUseCase: MonitorLoggedInRootNodeUseCase,
    private val monitorSyncEngineStatusUseCase: MonitorSyncEngineStatusUseCase,
    private val monitorSyncTransferStoreUseCase: MonitorSyncTransferStoreUseCase,
    private val monitorSyncPauseToggleUseCase: MonitorSyncPauseToggleUseCase,
    private val pauseAllSyncsUseCase: PauseAllSyncsUseCase,
    private val resumeAllSyncsUseCase: ResumeAllSyncsUseCase,
    private val pauseSyncTransferUseCase: PauseSyncTransferUseCase,
    private val clearCompletedSyncTransferUseCase: ClearCompletedSyncTransferUseCase,
    private val clearAllCompletedSyncTransfersUseCase: ClearAllCompletedSyncTransfersUseCase,
    private val clearVisibleCompletedSyncTransfersUseCase: ClearVisibleCompletedSyncTransfersUseCase,
    private val syncProgressCompletedBodyMapper: SyncProgressCompletedBodyMapper,
    private val syncProgressUiStateMapper: SyncProgressUiStateMapper,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(SyncProgressTab.Active)
    private val extraFilter = MutableStateFlow<SyncTransferFilter?>(null)
    private val pauseToggleTarget = MutableStateFlow<SyncPauseToggle?>(null)
    private var pauseToggleJob: Job? = null

    /**
     * The derived toggle, null until the sync activity is seeded. The screen and the settle wait
     * share one subscription, so that both see the same value at the same time.
     */
    private val monitoredToggle: StateFlow<SyncPauseToggle?> by lazy(LazyThreadSafetyMode.NONE) {
        monitorSyncPauseToggleUseCase()
            .flowOn(defaultDispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
    }

    val uiState: StateFlow<SyncProgressUiState> by lazy(LazyThreadSafetyMode.NONE) {
        monitorProgressInputs()
            .map { it.toUiState() }
            .flowOn(defaultDispatcher)
            .catch { Timber.e(it, "Failed to monitor sync progress") }
            .asUiStateFlow(viewModelScope, SyncProgressUiState())
    }

    private fun monitorProgressInputs(): Flow<ProgressInputs> = combine(
        monitorSyncProgressStatusUseCase(),
        monitorPendingTabList(),
        monitorCompletedInputs(),
        monitorSyncProgressBlockersUseCase(),
        monitorSyncTransferSpeedsUseCase().nullUntilFirst(),
    ) { status, pendingList, completed, blockers, speeds ->
        ProgressInputs(
            status = status,
            pendingList = pendingList,
            completedList = completed.list,
            completedBody = completed.body,
            blockers = blockers,
            speeds = speeds,
            isRootNodeReady = completed.isRootNodeReady,
        )
    }.combine(
        // No retrying row is known until the store emits, so `combine` must not wait for it.
        monitorRetryingSyncTransferOverQuotaUseCase().onStart { emit(false) }
    ) { inputs, value ->
        inputs.copy(isRetryingTransferOverQuota = value)
    }.combine(monitorSyncEngineStatusUseCase().nullUntilFirst()) { inputs, engine ->
        inputs.copy(engine = engine)
    }.combine(monitorSummaryStore()) { inputs, store ->
        inputs.copy(store = store)
    }.combine(monitorTabInputs()) { inputs, tabs ->
        inputs.copy(selectedTab = tabs.selectedTab, filter = tabs.filter, filteredList = tabs.filteredList)
    }.combine(monitorPauseToggle()) { inputs, toggle ->
        inputs.copy(pauseToggle = toggle)
    }

    /**
     * Projects only the selected pending tab's filter. The Completed tab keeps the Pending
     * projection, so a switch between Active and Completed does not project again.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorPendingTabList(): Flow<PendingTabList?> = selectedTab
        .map { it.pendingFilter() }
        .distinctUntilChanged()
        .flatMapLatest { filter ->
            monitorSyncTransferListUseCase(filter).map { PendingTabList(filter = filter, list = it) }
        }
        .nullUntilFirst()

    /** The list travels with its filter, so that a new filter never shows the rows of the previous one. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorTabInputs(): Flow<TabInputs> = combine(
        selectedTab,
        extraFilter.flatMapLatest { filter ->
            if (filter == null) {
                flowOf(FilteredList(filter = null, list = null))
            } else {
                monitorSyncTransferListUseCase(filter)
                    .map { FilteredList(filter = filter, list = it) }
                    .onStart { emit(FilteredList(filter = filter, list = null)) }
            }
        },
    ) { tab, filtered ->
        TabInputs(selectedTab = tab, filter = filtered.filter, filteredList = filtered.list)
    }

    /**
     * Shows the target of a tap until it settles, else the derived toggle. The lambda reads the
     * current derived value, not the one `combine` received, because the settle wait can clear the
     * target before `combine` receives the value that settled it.
     */
    private fun monitorPauseToggle(): Flow<SyncPauseToggle> = combine(
        pauseToggleTarget,
        monitoredToggle,
    ) { target, _ -> target ?: monitoredToggle.value ?: SyncPauseToggle.PauseAll }

    /**
     * Maps the Completed body only when the Completed list or the root-node readiness changes, so
     * the other inputs, which emit far more often, do not remap up to the full window of completed
     * rows. The result also holds the root-node readiness, so the active body uses the same value.
     */
    private fun monitorCompletedInputs(): Flow<CompletedInputs> = combine(
        monitorSyncTransferListUseCase(SyncTransferFilter.Completed).nullUntilFirst(),
        monitorRootNodeReady(),
    ) { list, isRootNodeReady -> list to isRootNodeReady }
        .distinctUntilChanged()
        .map { (list, isRootNodeReady) ->
            CompletedInputs(
                list = list,
                isRootNodeReady = isRootNodeReady,
                body = syncProgressCompletedBodyMapper(list = list, isRootNodeReady = isRootNodeReady),
            )
        }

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

    private fun ProgressInputs.toUiState(): SyncProgressUiState {
        // A list of another tab's filter has not arrived for this tab yet, so the tab shows Loading
        // and the banners do not read the rows of another tab.
        val shownPendingList = pendingList?.takeIf { it.filter == selectedTab.pendingFilter() }?.list
        // The shown tab's list comes last, so that its snapshot of a row in both lists wins.
        val activeLists = listOfNotNull(filteredList, shownPendingList)
        return syncProgressUiStateMapper(
            status = status,
            pendingList = shownPendingList,
            completedList = completedList,
            completedBody = completedBody,
            blockers = blockers,
            isRootNodeReady = isRootNodeReady,
            rowStates = rowStatesOf(activeLists, blockers, speeds),
            bands = bandsOf(activeLists),
            isRetryingTransferOverQuota = isRetryingTransferOverQuota,
            engine = engine,
            store = store,
            speeds = speeds,
            pauseToggle = pauseToggle,
            selectedTab = selectedTab,
            filter = filter,
            filteredList = filteredList,
        )
    }

    /**
     * Returns one state per active row of every list the screen maps. The direction speed is the
     * value of the row's own direction, or null while it is not known, so the row speed is then
     * not capped.
     */
    private fun rowStatesOf(
        lists: List<SyncTransferList>,
        blockers: SyncProgressBlockers,
        speeds: SyncTransferSpeeds?,
    ): Map<Int, SyncTransferRowState> {
        val context = SyncTransferRowContext(
            areTransfersPaused = blockers.areTransfersPaused,
            isStorageOverQuota = blockers.isStorageOverQuota,
            isTransferOverQuota = blockers.isTransferOverQuota,
        )
        return lists.flatMap { it.items }
            .filterIsInstance<SyncTransferListItem.Active>()
            .associate { item ->
                val directionSpeed = when (item.row.entry.direction) {
                    SyncTransferDirection.Upload -> speeds?.uploadSpeed
                    SyncTransferDirection.Download -> speeds?.downloadSpeed
                }
                item.tag to getSyncTransferRowStateUseCase(item.row, context, directionSpeed)
            }
    }

    /** Returns the band of each active row of [lists]: `item.band`, the only status read here. */
    private fun bandsOf(lists: List<SyncTransferList>): Map<Int, Int> = lists.flatMap { it.items }
        .filterIsInstance<SyncTransferListItem.Active>()
        .associate { it.tag to it.band }

    /**
     * The summary reads only the seed flag, the counters and the newest completed direction. The
     * lists already re-emit on each store publish, so any other change must not map every row again.
     */
    private fun monitorSummaryStore(): Flow<SyncTransferStoreState?> = monitorSyncTransferStoreUseCase()
        .distinctUntilChanged { old, new ->
            old.isSeeded == new.isSeeded && old.counts == new.counts &&
                old.completed.firstOrNull()?.entry?.direction == new.completed.firstOrNull()?.entry?.direction
        }
        .nullUntilFirst()

    /** Selects a tab; its projection replaces the rows shown. */
    fun onTabSelected(tab: SyncProgressTab) {
        selectedTab.value = tab
    }

    /**
     * Sets the filter shown beside the tabs (media type or search); null clears it. A tab filter is
     * ignored, because the tabs already have their own projections.
     */
    fun onFilterChanged(filter: SyncTransferFilter?) {
        val isExtraFilter = when (filter) {
            null, is SyncTransferFilter.Media, is SyncTransferFilter.Search -> true
            SyncTransferFilter.Pending, is SyncTransferFilter.Direction, SyncTransferFilter.Completed -> false
        }
        if (isExtraFilter) extraFilter.value = filter
    }

    /**
     * Pauses every sync, or resumes the syncs the user paused, as the toggle shows; the same on every tab.
     * The toggle shows the opposite value at once, because the SDK reports no result for a sync pause.
     * A tap while a toggle runs is ignored.
     */
    fun onPauseToggle() {
        if (pauseToggleJob?.isActive == true) return
        val shown = uiState.value.pauseToggle
        val target = shown.opposite()
        pauseToggleJob = viewModelScope.launch {
            pauseToggleTarget.value = target
            try {
                val affected = when (shown) {
                    SyncPauseToggle.PauseAll -> pauseAllSyncsUseCase()
                    SyncPauseToggle.ResumeAll -> resumeAllSyncsUseCase()
                }
                if (affected > 0) awaitPauseToggle(target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Catch `Throwable` because a failed SDK request throws `MegaException`, which does
                // not extend `Exception`.
                Timber.e(e, "Failed to toggle the sync pause")
            } finally {
                pauseToggleTarget.value = null
            }
        }
    }

    /** Toggles the row's own pause; does nothing offline or for a row that is not shown. */
    fun onPauseOrResumeTransfer(tag: Int) {
        val isOwnPause = uiState.value.ownPauseOf(tag) ?: return
        launchLogged {
            if (monitorSyncProgressBlockersUseCase().first().isOffline) return@launchLogged
            if (!pauseSyncTransferUseCase(tag = tag, isPause = !isOwnPause)) {
                Timber.d("The sync transfer pause request was not applied")
            }
        }
    }

    fun onClearCompletedTransfer(tag: Int) =
        launchLogged { clearCompletedSyncTransferUseCase(tag) }

    fun onClearAllCompletedTransfers() =
        launchLogged { clearAllCompletedSyncTransfersUseCase() }

    /** Clears every completed row of the filter beside the tabs; does nothing without a filter. */
    fun onClearVisibleCompleted() {
        val filter = extraFilter.value ?: return
        launchLogged {
            clearVisibleCompletedSyncTransfersUseCase(filter)
        }
    }

    /** Waits for the derived toggle; the call alone does not prove that the syncs changed state. */
    private suspend fun awaitPauseToggle(target: SyncPauseToggle) {
        val settled = withTimeoutOrNull(TOGGLE_SETTLE_TIMEOUT) {
            monitoredToggle.first { it == target }
        }
        if (settled == null) Timber.w("The sync pause toggle did not settle within %s", TOGGLE_SETTLE_TIMEOUT)
    }

    private fun launchLogged(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() }.logAndSwallowExceptions() }
    }

    /** Returns the own pause of the shown row [tag] of either body, or null when no row shows it. */
    private fun SyncProgressUiState.ownPauseOf(tag: Int): Boolean? {
        val pendingRows = (activeBody as? SyncProgressBody.Transfers)?.items.orEmpty()
            .asSequence()
            .filterIsInstance<SyncActiveListItem.Row>()
            .map { it.model }
        val filteredRows = filteredBody?.items.orEmpty()
            .asSequence()
            .filterIsInstance<SyncProgressFilteredItem.Active>()
            .map { it.model }
        return (pendingRows + filteredRows).firstOrNull { it.tag == tag }?.isOwnPause
    }

    private fun SyncProgressTab.pendingFilter(): SyncTransferFilter = when (this) {
        SyncProgressTab.Active, SyncProgressTab.Completed -> SyncTransferFilter.Pending
        SyncProgressTab.Uploads -> SyncTransferFilter.Direction(SyncTransferDirection.Upload)
        SyncProgressTab.Downloads -> SyncTransferFilter.Direction(SyncTransferDirection.Download)
    }

    private fun SyncPauseToggle.opposite(): SyncPauseToggle = when (this) {
        SyncPauseToggle.PauseAll -> SyncPauseToggle.ResumeAll
        SyncPauseToggle.ResumeAll -> SyncPauseToggle.PauseAll
    }

    /** Emits null first, so that `combine` does not wait for a flow that has not emitted yet. */
    private fun <T : Any> Flow<T>.nullUntilFirst(): Flow<T?> = map<T, T?> { it }.onStart { emit(null) }

    private data class CompletedInputs(
        val list: SyncTransferList?,
        val isRootNodeReady: Boolean,
        val body: SyncProgressCompletedBody,
    )

    private data class PendingTabList(val filter: SyncTransferFilter, val list: SyncTransferList)

    private data class FilteredList(val filter: SyncTransferFilter?, val list: SyncTransferList?)

    private data class TabInputs(
        val selectedTab: SyncProgressTab,
        val filter: SyncTransferFilter?,
        val filteredList: SyncTransferList?,
    )

    private data class ProgressInputs(
        val status: SyncProgressStatus,
        val pendingList: PendingTabList?,
        val completedList: SyncTransferList?,
        val completedBody: SyncProgressCompletedBody,
        val blockers: SyncProgressBlockers,
        val speeds: SyncTransferSpeeds?,
        val isRetryingTransferOverQuota: Boolean = false,
        val isRootNodeReady: Boolean = false,
        val engine: SyncEngineState? = null,
        /** Filtered for the summary only, so it can lag the latest store. */
        val store: SyncTransferStoreState? = null,
        val selectedTab: SyncProgressTab = SyncProgressTab.Active,
        val filter: SyncTransferFilter? = null,
        val filteredList: SyncTransferList? = null,
        val pauseToggle: SyncPauseToggle = SyncPauseToggle.PauseAll,
    )

    internal companion object {
        val ROOT_RETRY_DELAY = 5.seconds

        /** How long a toggle tap keeps its optimistic value while the syncs change state. */
        val TOGGLE_SETTLE_TIMEOUT = 5.seconds
    }
}

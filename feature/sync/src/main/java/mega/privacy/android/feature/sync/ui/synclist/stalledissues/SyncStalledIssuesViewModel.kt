package mega.privacy.android.feature.sync.ui.synclist.stalledissues

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.extension.mapAsync
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.usecase.stalledIssue.resolution.ResolveStalledIssueUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesBySyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesUseCase
import mega.privacy.android.feature.sync.ui.mapper.stalledissue.StalledIssueItemMapper
import mega.privacy.android.feature.sync.ui.synclist.SyncListAction
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber

/**
 * Lists and resolves stalled issues.
 *
 * With a [syncId] it lists only the issues of that sync, so "apply to all" resolves only those.
 * Without one it lists the issues of every sync, as the Syncs tab does.
 */
@HiltViewModel(assistedFactory = SyncStalledIssuesViewModel.Factory::class)
internal class SyncStalledIssuesViewModel @AssistedInject constructor(
    @Assisted private val syncId: Long?,
    private val monitorSyncStalledIssuesUseCase: MonitorSyncStalledIssuesUseCase,
    private val monitorSyncStalledIssuesBySyncUseCase: MonitorSyncStalledIssuesBySyncUseCase,
    private val getNodeByHandleUseCase: GetNodeByHandleUseCase,
    private val resolveStalledIssueUseCase: ResolveStalledIssueUseCase,
    private val stalledIssueItemMapper: StalledIssueItemMapper,
) : ViewModel() {

    /** Creates the instance for [syncId]; null lists the issues of every sync. */
    @AssistedFactory
    interface Factory {
        fun create(syncId: Long?): SyncStalledIssuesViewModel
    }

    private val _state = MutableStateFlow(SyncStalledIssuesState(emptyList()))
    val state: StateFlow<SyncStalledIssuesState> = _state.asStateFlow()

    private var resolveStalledIssueJob: Job? = null

    init {
        viewModelScope.launch {
            monitorStalledIssues()
                .catch { Timber.e("Error monitoring stalled issues: $it") }
                .distinctUntilChanged()
                .map { stalledIssuesList ->
                    stalledIssuesList.map { stalledIssue ->
                        val nodes = stalledIssue.nodeIds.mapNotNull {
                            getNodeByHandleUseCase(it.longValue)
                        }
                        stalledIssueItemMapper(
                            nodes = nodes,
                            stalledIssueEntity = stalledIssue,
                        )
                    }
                }
                .collect { stalledIssues ->
                    _state.update {
                        it.copy(
                            stalledIssues = stalledIssues
                        )
                    }
                }
        }
    }

    private fun monitorStalledIssues(): Flow<List<StalledIssue>> =
        syncId?.let { monitorSyncStalledIssuesBySyncUseCase(it) }
            ?: monitorSyncStalledIssuesUseCase()

    fun handleAction(action: SyncListAction) {
        when (action) {
            is SyncListAction.ResolveStalledIssue -> {
                // A second tap on the confirmation dialog, before it leaves the composition,
                // would otherwise resolve the same issue twice.
                if (resolveStalledIssueJob?.isActive == true) return
                resolveStalledIssueJob = viewModelScope.launch {
                    if (action.isApplyToAll) {
                        val groupedIssues = _state.value.issuesResolvableWith(
                            action.uiItem,
                            action.selectedResolution.resolutionActionType,
                        )
                        val result = groupedIssues.mapAsync { issue ->
                            runCatching {
                                resolveStalledIssueUseCase(
                                    action.selectedResolution, stalledIssueItemMapper(issue)
                                )
                            }.onFailure {
                                Timber.e(it)
                            }
                        }
                        Timber.d("Resolved ${result.count { it.isSuccess }} stalled issues with action: ${action.selectedResolution}")
                        _state.update {
                            it.copy(
                                snackbarMessageContent = triggered(sharedR.string.sync_stalled_issues_resolved)
                            )
                        }
                    } else {
                        runCatching {
                            resolveStalledIssueUseCase(
                                action.selectedResolution, stalledIssueItemMapper(action.uiItem)
                            )
                        }.onFailure {
                            Timber.e(it)
                        }
                        _state.update {
                            it.copy(
                                snackbarMessageContent = triggered(sharedR.string.sync_stalled_issue_resolved)
                            )
                        }
                    }
                }
            }

            SyncListAction.SnackBarShown -> {
                _state.update { state ->
                    state.copy(snackbarMessageContent = consumed())
                }
            }
        }
    }
}

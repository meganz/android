package mega.privacy.android.feature.sync.ui.progress.item

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.usecase.GetNodePathByIdUseCase
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.feature.sync.domain.usecase.solvedissue.MonitorSyncSolvedIssuesBySyncUseCase
import mega.privacy.android.feature.sync.ui.mapper.solvedissue.SolvedIssueItemMapper
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemSolvedIssuesUiState
import timber.log.Timber

/**
 * Maps the solved issues of one sync to rows. [MonitorSyncSolvedIssuesBySyncUseCase] gives only
 * the issues of this sync, newest first.
 */
@HiltViewModel(assistedFactory = SyncItemSolvedIssuesViewModel.Factory::class)
internal class SyncItemSolvedIssuesViewModel @AssistedInject constructor(
    @Assisted private val syncId: Long,
    private val monitorSyncSolvedIssuesBySyncUseCase: MonitorSyncSolvedIssuesBySyncUseCase,
    private val getNodeByHandleUseCase: GetNodeByHandleUseCase,
    private val getNodePathByIdUseCase: GetNodePathByIdUseCase,
    private val solvedIssueItemMapper: SolvedIssueItemMapper,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(syncId: Long): SyncItemSolvedIssuesViewModel
    }

    val uiState: StateFlow<SyncItemSolvedIssuesUiState> by lazy(LazyThreadSafetyMode.NONE) {
        monitorSyncSolvedIssuesBySyncUseCase(syncId)
            .map { issues ->
                // A row without an id has no unique list key and cannot be cleared.
                val items = issues.filter { it.id != null }.map { issue ->
                    solvedIssueItemMapper(
                        solvedIssue = issue,
                        nodes = issue.nodeIds.mapNotNull { nodeOrNull(it.longValue) },
                        cloudPath = issue.nodeIds.firstOrNull()?.let { cloudPathOrNull(it) },
                    )
                }
                SyncItemSolvedIssuesUiState.Data(items.toImmutableList())
            }
            .catch { Timber.e(it, "Failed to monitor the solved issues of one sync") }
            .asUiStateFlow(viewModelScope, SyncItemSolvedIssuesUiState.Loading)
    }

    /**
     * The stored local path of a solved issue is a SAF document id, such as "primary:Sync/A",
     * so the row shows the cloud path of its node, as the needs-attention rows do.
     */
    private suspend fun cloudPathOrNull(nodeId: NodeId): String? = try {
        getNodePathByIdUseCase(nodeId).takeIf { it.isNotEmpty() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "Failed to get the cloud path of a solved issue")
        null
    }

    private suspend fun nodeOrNull(handle: Long): UnTypedNode? = try {
        getNodeByHandleUseCase(handle)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.w(e, "Failed to get the node of a solved issue")
        null
    }
}

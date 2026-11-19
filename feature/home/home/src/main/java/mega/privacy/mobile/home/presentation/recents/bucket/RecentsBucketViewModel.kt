package mega.privacy.mobile.home.presentation.recents.bucket

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.recentactions.GetRecentActionBucketByIdUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.mobile.home.presentation.recents.bucket.model.RecentsBucketUiState
import mega.privacy.mobile.home.presentation.recents.mapper.RecentsParentFolderNameMapper
import timber.log.Timber

/**
 * ViewModel for RecentsBucketScreen
 */
@HiltViewModel(assistedFactory = RecentsBucketViewModel.Factory::class)
class RecentsBucketViewModel @AssistedInject constructor(
    @Assisted val args: Args,
    private val getRecentActionBucketByIdUseCase: GetRecentActionBucketByIdUseCase,
    private val monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorOfflineModeUseCase: MonitorOfflineModeUseCase,
    private val nodeViewItemMapper: NodeViewItemMapper,
    private val recentsParentFolderNameMapper: RecentsParentFolderNameMapper,
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RecentsBucketUiState(
            isMediaBucket = args.isMediaBucket,
            fileCount = args.fileCount,
            timestamp = args.timestamp,
            parentFolderName = LocalizedText.Literal(args.folderName),
            parentFolderHandle = args.folderHandle,
            nodeSourceType = args.nodeSourceType,
            isSharedSource = nodeSourcePolicyRegistry[args.nodeSourceType].isShared,
        )
    )
    val uiState = _uiState.asStateFlow()

    private var loadBucketJob: Job? = null

    init {
        monitorHiddenNodesState()
        monitorNodeUpdates()
        monitorOfflineMode()
    }

    private fun monitorOfflineMode() {
        viewModelScope.launch {
            monitorOfflineModeUseCase()
                .catch { Timber.e(it, "Failed to monitor offline mode") }
                .collect { isOfflineMode ->
                    val wasOfflineMode = uiState.value.isOfflineMode
                    _uiState.update { it.copy(isOfflineMode = isOfflineMode) }
                    when {
                        isOfflineMode && uiState.value.isLoading -> loadBucket()
                        wasOfflineMode && !isOfflineMode && uiState.value.isEmpty -> {
                            _uiState.update { it.copy(isLoading = true) }
                            loadBucket()
                        }
                    }
                }
        }
    }

    private fun loadBucket(
        excludeSensitives: Boolean = uiState.value.excludeSensitives,
    ) {
        loadBucketJob?.cancel()
        loadBucketJob = viewModelScope.launch {
            runCatching {
                val bucket = getRecentActionBucketByIdUseCase(
                    id = args.identifier,
                    excludeSensitives = excludeSensitives,
                )
                if (bucket != null) {
                    val items = nodeViewItemMapper(
                        nodeList = bucket.nodes,
                        nodeSourceType = args.nodeSourceType,
                        highlightedNodeId = null,
                        isHiddenNodesEnabled = uiState.value.isHiddenNodesEnabled,
                        highlightedNames = null,
                        isContactVerificationOn = false,
                    )
                    val parentFolderName = recentsParentFolderNameMapper(bucket)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            items = items,
                            fileCount = bucket.nodes.size,
                            timestamp = bucket.timestamp,
                            parentFolderName = parentFolderName,
                        )
                    }
                } else {
                    setEmptyUiState()
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                Timber.e(throwable, "Failed to load recent action bucket")
                setEmptyUiState()
            }
        }
    }

    private fun setEmptyUiState() {
        _uiState.update {
            it.copy(
                items = emptyList(),
                fileCount = 0,
                isLoading = false,
            )
        }
    }

    private fun monitorNodeUpdates() {
        viewModelScope.launch {
            uiState.firstOrNull { !it.isLoading }
            monitorNodeUpdatesByIdUseCase(
                nodeId = NodeId(uiState.value.parentFolderHandle),
                nodeSourceType = uiState.value.nodeSourceType
            )
                .catch { Timber.e(it) }
                .collectLatest { change ->
                    if (change == NodeChanges.Remove) {
                        // If current folder is moved to rubbish bin, navigate back
                        _uiState.update {
                            it.copy(navigateBack = triggered)
                        }
                    } else {
                        loadBucket()
                    }
                }
        }
    }

    private fun monitorHiddenNodesState() {
        viewModelScope.launch {
            combine(
                monitorHiddenNodesEnabledUseCase(),
                monitorShowHiddenItemsUseCase()
            ) { isHiddenNodesEnabled, showHiddenNodes ->
                isHiddenNodesEnabled to showHiddenNodes
            }
                .catch {
                    Timber.e(it, "Failed to monitor hidden nodes state")
                }
                .collectLatest { (isHiddenNodesEnabled, showHiddenNodes) ->
                    _uiState.update {
                        it.copy(
                            isHiddenNodesEnabled = isHiddenNodesEnabled,
                            showHiddenNodes = showHiddenNodes,
                        )
                    }
                    loadBucket()
                }
        }
    }

    /**
     * Consume navigate back event
     */
    fun onNavigateBackEventConsumed() {
        _uiState.update { state ->
            state.copy(navigateBack = consumed)
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(args: Args): RecentsBucketViewModel
    }

    data class Args(
        val identifier: String,
        val isMediaBucket: Boolean,
        val folderName: String,
        val folderHandle: Long,
        val nodeSourceType: NodeSourceType,
        val timestamp: Long,
        val fileCount: Int,
    )
}
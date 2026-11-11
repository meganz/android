package mega.privacy.android.feature.cloudexplorer.presentation.favouritesexplorer

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.usecase.account.MonitorStorageStateUseCase
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.favourites.GetAllFavoritesUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.search.SearchUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.sortorder.MonitorSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.feature.cloudexplorer.presentation.nodesexplorer.NodeExplorerSharedViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.nodesexplorer.NodesResult
import mega.privacy.android.shared.nodes.mapper.NodeSourceTypeToSearchTargetMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = FavouritesExplorerViewModel.Factory::class)
class FavouritesExplorerViewModel @AssistedInject constructor(
    monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    monitorStorageStateUseCase: MonitorStorageStateUseCase,
    monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    nodeViewItemMapper: NodeViewItemMapper,
    getContactVerificationWarningUseCase: GetContactVerificationWarningUseCase,
    searchUseCase: SearchUseCase,
    nodeSourceTypeToSearchTargetMapper: NodeSourceTypeToSearchTargetMapper,
    private val getAllFavoritesUseCase: GetAllFavoritesUseCase,
    nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    monitorSortOrderByNodeSourceTypeUseCase: MonitorSortOrderByNodeSourceTypeUseCase,
    @Assisted private val args: Args,
) : NodeExplorerSharedViewModel(
    monitorNodeUpdatesByIdUseCase = monitorNodeUpdatesByIdUseCase,
    monitorStorageStateUseCase = monitorStorageStateUseCase,
    monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
    monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
    nodeViewItemMapper = nodeViewItemMapper,
    getContactVerificationWarningUseCase = getContactVerificationWarningUseCase,
    searchUseCase = searchUseCase,
    nodeSourceTypeToSearchTargetMapper = nodeSourceTypeToSearchTargetMapper,
    monitorSortOrderByNodeSourceTypeUseCase = monitorSortOrderByNodeSourceTypeUseCase,
    args = NodeExplorerSharedViewModel.Args(
        nodeId = NodeId(-1),
        nodeSourceType = NodeSourceType.FAVOURITES,
    ),
    sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.FAVOURITES].sortOptions,
    sortOrderNodeSourceType = NodeSourceType.FAVOURITES,
) {

    // Favourites are served by an already-reactive use case, so no SDK node-update monitoring.
    override val monitorsNodeUpdates: Boolean = false

    override val folderNameFlow: Flow<LocalizedText> = flowOf(LocalizedText.Literal(""))

    override val isRootNodeFlow: Flow<Boolean> = flowOf(true)

    override val nodesFlow: Flow<NodesResult> = refreshSignal
        .onStart { emit(Unit) }
        .flatMapLatest {
            getAllFavoritesUseCase()
                .map { nodes ->
                    NodesResult(
                        nodes = if (args.showFiles) {
                            nodes
                        } else {
                            nodes.filterIsInstance<TypedFolderNode>()
                        },
                        loadingState = NodesLoadingState.FullyLoaded,
                    )
                }
                .catch { Timber.e(it) }
        }

    @AssistedFactory
    interface Factory {
        fun create(args: Args): FavouritesExplorerViewModel
    }

    data class Args(
        val showFiles: Boolean,
    )
}

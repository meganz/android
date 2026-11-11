package mega.privacy.android.feature.cloudexplorer.presentation.incomingsharesexplorer

import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.MonitorStorageStateUseCase
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.search.SearchUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.shares.GetIncomingSharesChildrenNodeUseCase
import mega.privacy.android.domain.usecase.sortorder.GetSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.sortorder.MonitorSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.feature.cloudexplorer.presentation.nodesexplorer.NodeExplorerSharedViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.nodesexplorer.NodesResult
import mega.privacy.android.shared.nodes.mapper.NodeSourceTypeToSearchTargetMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.SharedItemsTabSortOrderMapper
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import timber.log.Timber
import javax.inject.Inject

/**
 * Lists the incoming shares at the root of the cloud explorer.
 *
 * When [ApiFeatures.SharedItemsSortOrder] is enabled, the list uses the one Shared Items order. If
 * the root does not offer that order in its sort options, the list uses name ascending and does not
 * save it, as the header does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class IncomingSharesExplorerViewModel @Inject constructor(
    monitorNodeUpdatesByIdUseCase: MonitorNodeUpdatesByIdUseCase,
    monitorStorageStateUseCase: MonitorStorageStateUseCase,
    monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase,
    monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    nodeViewItemMapper: NodeViewItemMapper,
    getContactVerificationWarningUseCase: GetContactVerificationWarningUseCase,
    searchUseCase: SearchUseCase,
    nodeSourceTypeToSearchTargetMapper: NodeSourceTypeToSearchTargetMapper,
    private val getIncomingSharesChildrenNodeUseCase: GetIncomingSharesChildrenNodeUseCase,
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val getSortOrderByNodeSourceTypeUseCase: GetSortOrderByNodeSourceTypeUseCase,
    private val sharedItemsTabSortOrderMapper: SharedItemsTabSortOrderMapper,
    monitorSortOrderByNodeSourceTypeUseCase: MonitorSortOrderByNodeSourceTypeUseCase,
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
    args = Args(
        nodeId = NodeId(-1),
        nodeSourceType = NodeSourceType.INCOMING_SHARES,
    ),
    sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.INCOMING_SHARES].sortOptions,
    sortOrderNodeSourceType = NodeSourceType.INCOMING_SHARES,
) {

    override val folderNameFlow: Flow<LocalizedText> = flowOf(LocalizedText.Literal(""))

    override val isRootNodeFlow: Flow<Boolean> = flowOf(true)

    override val nodesFlow: Flow<NodesResult> = refreshSignal
        .onStart { emit(Unit) }
        .flatMapLatest {
            flow {
                emit(
                    NodesResult(
                        nodes = getIncomingSharesChildrenNodeUseCase(
                            parentHandle = -1,
                            sortOrder = sharedItemsSortOrder(),
                        ),
                        loadingState = NodesLoadingState.FullyLoaded,
                    )
                )
            }.catch { Timber.e(it) }
        }

    /**
     * @return the Shared Items order to list the root by, or null when
     * [ApiFeatures.SharedItemsSortOrder] is disabled, so that the use case reads the others order
     */
    private suspend fun sharedItemsSortOrder(): SortOrder? =
        if (isSharedItemsSortOrderEnabled()) {
            sharedItemsTabSortOrderMapper(
                savedSortOrder = getSortOrderByNodeSourceTypeUseCase(NodeSourceType.INCOMING_SHARES),
                sortOptions = nodeSourceUiPolicyRegistry[NodeSourceType.INCOMING_SHARES].sortOptions,
            )
        } else {
            null
        }

    private suspend fun isSharedItemsSortOrderEnabled() = runCatching {
        getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)
    }.getOrDefault(false)
}

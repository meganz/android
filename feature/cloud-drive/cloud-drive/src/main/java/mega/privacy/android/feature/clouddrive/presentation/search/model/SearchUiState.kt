package mega.privacy.android.feature.clouddrive.presentation.search.model

import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.labelResId
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.titleResId
import mega.privacy.android.shared.search.presentation.model.SearchFilterOption
import mega.privacy.android.shared.search.presentation.model.SearchFilterOptions
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.TypeFilterOption

/**
 * UI state for search screen
 * @param searchText Current text in the search field
 * @param searchedQuery The last searched query
 * @param items The search results, without the sensitive nodes that the hidden nodes settings hide
 */
data class SearchUiState(
    val searchText: String = "",
    val searchedQuery: String = "",
    val nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    val items: List<NodeViewItem<TypedNode>> = emptyList(),
    val currentViewType: ViewType = ViewType.LIST,
    val nodesLoadingState: NodesLoadingState = NodesLoadingState.Idle,
    val isHiddenNodeSettingsLoading: Boolean = true,
    val isHiddenNodesEnabled: Boolean = false,
    val showHiddenNodes: Boolean = false,
    val isContactVerificationOn: Boolean = false,
    val showContactNotVerifiedBanner: Boolean = false,
    val typeFilterOption: TypeFilterOption? = null,
    val dateModifiedFilterOption: DateFilterOption? = null,
    val dateAddedFilterOption: DateFilterOption? = null,
    val folderLinkUrl: String? = null,
    val selectedSortOrder: SortOrder = SortOrder.ORDER_DEFAULT_ASC,
    val selectedSortConfiguration: NodeSortConfiguration = NodeSortConfiguration.default,
    val navigateBack: StateEvent = consumed,
    val placeholderText: LocalizedText = LocalizedText.Literal(""),
    val recentSearches: List<String> = emptyList(),
    val isRecentSearchesLoading: Boolean = true,
    val tags: List<String> = emptyList(),
    val tagFilterOption: String? = null,
) {
    /**
     * True if nodes or hidden node settings are loading
     */
    val isLoading = nodesLoadingState == NodesLoadingState.Loading || isHiddenNodeSettingsLoading

    /**
     * True if any type or date filter is active
     */
    val hasActiveFilters = typeFilterOption != null || dateModifiedFilterOption != null ||
            dateAddedFilterOption != null

    /**
     * True if there are no visible items and not loading
     */
    val isEmpty = items.isEmpty() && !isLoading &&
            (searchedQuery.isNotEmpty() || tagFilterOption != null || hasActiveFilters)

    /**
     * True when no search has been performed yet
     */
    val isPreSearch = nodesLoadingState == NodesLoadingState.Idle && tagFilterOption == null &&
            (searchText.isEmpty() || searchedQuery.isEmpty())

    /**
     * IDs of the visible image and video files in display order. The image viewer pages
     * through these IDs so that it follows the search results and not the parent folder.
     */
    val visibleMediaNodeIds: List<Long>
        get() = items.mapNotNull { item ->
            val node = item.node as? TypedFileNode
            val isMedia = node?.type is ImageFileTypeInfo || node?.type is VideoFileTypeInfo
            node?.id?.longValue?.takeIf { isMedia }
        }

    /**
     * True if search filters can be applied in the current node source type
     */
    val isFilterAllowed = nodeSourceType == NodeSourceType.CLOUD_DRIVE ||
            nodeSourceType == NodeSourceType.HOME ||
            nodeSourceType == NodeSourceType.FOLDER_LINK
}

/**
 * The options of one search filter chip, or null when [filterId] is not a known filter
 */
fun SearchUiState.filterOptionsFor(filterId: String): SearchFilterOptions? {
    val filterType =
        runCatching { SearchFilterType.valueOf(filterId) }.getOrNull() ?: return null
    return when (filterType) {
        SearchFilterType.TYPE -> SearchFilterOptions(
            id = filterId,
            title = LocalizedText.StringRes(filterType.titleResId),
            options = TypeFilterOption.entries.map {
                SearchFilterOption(it.name, LocalizedText.StringRes(it.labelResId))
            },
            selectedOptionId = typeFilterOption?.name,
        )

        SearchFilterType.LAST_MODIFIED ->
            dateFilterOptions(filterId, filterType, dateModifiedFilterOption)

        SearchFilterType.DATE_ADDED ->
            dateFilterOptions(filterId, filterType, dateAddedFilterOption)
    }
}

private fun dateFilterOptions(
    filterId: String,
    filterType: SearchFilterType,
    selected: DateFilterOption?,
) = SearchFilterOptions(
    id = filterId,
    title = LocalizedText.StringRes(filterType.titleResId),
    options = DateFilterOption.entries.map {
        SearchFilterOption(it.name, LocalizedText.StringRes(it.labelResId))
    },
    selectedOptionId = selected?.name,
)

package mega.privacy.android.feature.clouddrive.presentation.search.model

import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.labelResId
import mega.privacy.android.feature.clouddrive.presentation.search.mapper.titleResId
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.paging.PagedLoadState
import mega.privacy.android.shared.nodes.paging.PagedNodes
import mega.privacy.android.shared.search.presentation.model.SearchFilterChipState
import mega.privacy.android.shared.search.presentation.model.SearchFilterOption
import mega.privacy.android.shared.search.presentation.model.SearchFilterOptions
import mega.privacy.android.shared.search.presentation.model.SearchShellState

/**
 * UI state for search screen
 * @param searchText Current text in the search field
 * @param searchedQuery The last searched query
 * @param sortOptions The sort options of the node source type
 * @param searchesPublicNodes true if the results are the public nodes of a folder link, so that
 * a folder opens in the folder link and a file opens as a folder link node
 * @param paged The results loaded so far, without the sensitive nodes that the hidden nodes
 * settings hide; null before the first search. A search that loads every result at once holds
 * them as one page with no more rows.
 * @param isPaged true when the results load page by page, so that selection and the list follow
 * the loaded rows
 */
data class SearchUiState(
    val searchText: String = "",
    val searchedQuery: String = "",
    val nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    val paged: PagedNodes<TypedNode>? = null,
    val currentViewType: ViewType = ViewType.LIST,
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
    val sortOptions: List<NodeSortOption>,
    val searchesPublicNodes: Boolean,
    val navigateBack: StateEvent = consumed,
    val placeholderText: LocalizedText = LocalizedText.Literal(""),
    val recentSearches: List<String> = emptyList(),
    val isRecentSearchesLoading: Boolean = true,
    val tags: List<String> = emptyList(),
    val tagFilterOption: String? = null,
    val isPaged: Boolean = false,
) {
    /**
     * The results loaded so far
     */
    val items: List<TypedNodeItem<TypedNode>>
        get() = paged?.items.orEmpty()

    /**
     * Bumped each time a re-read replaced the loaded rows
     */
    val reconcileVersion: Int
        get() = paged?.reconcileVersion ?: 0

    /**
     * True while a page after the first is loading
     */
    val isNextPageLoading: Boolean
        get() = paged?.loadState == PagedLoadState.LoadingMore

    /**
     * True when a page after the first failed to load
     */
    val isNextPageFailed: Boolean
        get() = paged?.loadState == PagedLoadState.PageFailed

    /**
     * The load state that the legacy search view model and its selection read
     */
    val nodesLoadingState: NodesLoadingState
        get() = when (paged?.loadState) {
            null -> NodesLoadingState.Idle
            PagedLoadState.FirstPage -> NodesLoadingState.Loading
            PagedLoadState.LoadingMore -> NodesLoadingState.PartiallyLoaded
            PagedLoadState.Idle,
            PagedLoadState.FirstPageFailed,
            PagedLoadState.PageFailed,
                -> NodesLoadingState.FullyLoaded
        }

    /**
     * True if nodes or hidden node settings are loading
     */
    val isLoading = paged?.loadState == PagedLoadState.FirstPage || isHiddenNodeSettingsLoading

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
    val isPreSearch = paged == null && tagFilterOption == null &&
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
     * IDs of the visible audio files in display order. The audio player queues these IDs so
     * that it follows the search results and not the parent folder.
     */
    val visibleAudioNodeIds: List<Long>
        get() = items.mapNotNull { item ->
            val node = item.node as? TypedFileNode
            node?.id?.longValue?.takeIf { node.type is AudioFileTypeInfo }
        }

    /**
     * True if search filters can be applied in the current node source type
     */
    val isFilterAllowed = nodeSourceType == NodeSourceType.CLOUD_DRIVE ||
            nodeSourceType == NodeSourceType.HOME ||
            nodeSourceType == NodeSourceType.FOLDER_LINK
}

/**
 * The state the shared search shell shows
 */
internal fun SearchUiState.toShellState(): SearchShellState = SearchShellState(
    searchText = searchText,
    searchedQuery = searchedQuery,
    placeholder = placeholderText,
    isLoading = isLoading,
    isPreSearch = isPreSearch,
    isEmpty = isEmpty,
    recentSearches = recentSearches,
    isRecentSearchesLoading = isRecentSearchesLoading,
    filters = if (isFilterAllowed) toFilterChips() else emptyList(),
    tags = tags,
    selectedTag = tagFilterOption,
)

private fun SearchUiState.toFilterChips(): List<SearchFilterChipState> = listOf(
    SearchFilterChipState(
        id = SearchFilterType.TYPE.name,
        label = LocalizedText.StringRes(
            typeFilterOption?.labelResId ?: SearchFilterType.TYPE.titleResId
        ),
        isSelected = typeFilterOption != null,
    ),
    SearchFilterChipState(
        id = SearchFilterType.LAST_MODIFIED.name,
        label = LocalizedText.StringRes(
            dateModifiedFilterOption?.labelResId ?: SearchFilterType.LAST_MODIFIED.titleResId
        ),
        isSelected = dateModifiedFilterOption != null,
    ),
    SearchFilterChipState(
        id = SearchFilterType.DATE_ADDED.name,
        label = LocalizedText.StringRes(
            dateAddedFilterOption?.labelResId ?: SearchFilterType.DATE_ADDED.titleResId
        ),
        isSelected = dateAddedFilterOption != null,
    ),
)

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

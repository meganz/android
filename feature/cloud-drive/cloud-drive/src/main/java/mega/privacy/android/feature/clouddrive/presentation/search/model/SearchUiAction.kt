package mega.privacy.android.feature.clouddrive.presentation.search.model

import mega.privacy.android.shared.nodes.model.NodeSortConfiguration

/**
 * Search action
 * This interface defines the UI actions that can be performed in the search screen.
 */
sealed interface SearchUiAction {

    data class UpdateSearchText(val text: String) : SearchUiAction

    /**
     * A filter option picked in the search shell, which names the filter and the option by id
     *
     * @property filterId one of [SearchFilterType]
     * @property optionId the chosen option, null when the filter was cleared
     */
    data class SelectFilterOption(
        val filterId: String,
        val optionId: String?,
    ) : SearchUiAction

    data class SetSortOrder(val sortConfiguration: NodeSortConfiguration) : SearchUiAction

    data object ChangeViewTypeClicked : SearchUiAction

    data object NavigateBackEventConsumed : SearchUiAction

    data class SelectRecentSearch(val query: String) : SearchUiAction

    data object ClearRecentSearches : SearchUiAction

    data class SelectTag(val tag: String) : SearchUiAction

    data object ClearTagFilter : SearchUiAction

    /**
     * The item indices on screen changed, so that a paged list can load the rows ahead
     *
     * @property range the indices of the visible items
     */
    data class VisibleRangeChanged(val range: IntRange) : SearchUiAction

    /**
     * The user asked to load a page that failed again
     */
    data object RetryLoadClicked : SearchUiAction
}
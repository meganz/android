package mega.privacy.android.feature.clouddrive.presentation.search.model

import mega.privacy.android.shared.nodes.model.NodeSortConfiguration

/**
 * Search action
 * This interface defines the UI actions that can be performed in the search screen.
 */
sealed interface SearchUiAction {

    data class UpdateSearchText(val text: String) : SearchUiAction

    data class SelectFilter(val result: SearchFilterResult) : SearchUiAction

    data class SetSortOrder(val sortConfiguration: NodeSortConfiguration) : SearchUiAction

    data object ChangeViewTypeClicked : SearchUiAction

    data object NavigateBackEventConsumed : SearchUiAction

    data class SelectRecentSearch(val query: String) : SearchUiAction

    data object ClearRecentSearches : SearchUiAction

    data class SelectTag(val tag: String) : SearchUiAction

    data object ClearTagFilter : SearchUiAction
}
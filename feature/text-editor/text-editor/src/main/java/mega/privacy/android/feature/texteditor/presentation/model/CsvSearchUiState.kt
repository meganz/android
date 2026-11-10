package mega.privacy.android.feature.texteditor.presentation.model

import mega.privacy.android.feature.texteditor.components.csv.CellRef

/**
 * Search in the CSV table.
 *
 * @property isSearchActive true while the search top bar shows
 * @property query the text in the search field
 * @property matches the matching cells in reading order
 * @property matchedQuery the query [matches] were found for; [query] can already be newer
 * @property isTruncated true when more cells match than [matches] holds
 * @property currentMatchIndex the index in [matches] of the match the table shows
 * @property matchRequest changes each time the user moves to a match, so that the table
 *   scrolls to it again also when it is the same cell, the only match
 */
data class CsvSearchUiState(
    val isSearchActive: Boolean = false,
    val query: String = "",
    val matches: List<CellRef> = emptyList(),
    val matchedQuery: String = "",
    val isTruncated: Boolean = false,
    val currentMatchIndex: Int = 0,
    val matchRequest: Int = 0,
) {
    /** True when there is a match to show. */
    val hasResults: Boolean get() = matches.isNotEmpty()

    /** The match the table shows, or null when there are no matches. */
    val currentMatch: CellRef? get() = matches.getOrNull(currentMatchIndex)

    /** The counter of the results bar, for example "3/120", or "3/10000+" when truncated. */
    val label: String
        get() = "${currentMatchIndex + 1}/${matches.size}${if (isTruncated) "+" else ""}"
}

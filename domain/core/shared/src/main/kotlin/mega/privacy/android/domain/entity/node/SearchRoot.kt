package mega.privacy.android.domain.entity.node

/**
 * Identifies the root node that a search starts from when no parent node is given.
 */
enum class SearchRoot {
    /**
     * The root node of the Cloud Drive.
     */
    CloudRoot,

    /**
     * The root node of the Rubbish Bin.
     */
    RubbishRoot,

    /**
     * The root node of Backups.
     */
    BackupsRoot,

    /**
     * No root node. The search has no parent node, so the search target selects the nodes to search.
     */
    None,
}

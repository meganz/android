package mega.privacy.android.domain.entity.node.batchrename

/**
 * A rule that creates a new name for each node in a batch rename.
 */
sealed interface BatchRenameRule {

    /**
     * Replaces every occurrence of [find] in the full name with [replaceWith]. The match ignores
     * case, and it can change the extension of a file. Spaces at the start and the end of the new
     * name, and spaces before the extension, are removed.
     */
    data class ReplaceText(
        val find: String,
        val replaceWith: String,
    ) : BatchRenameRule

    /**
     * Add [text] before or after the base name. The extension of a file stays the same.
     */
    data class AddText(
        val text: String,
        val position: BatchRenameTextPosition,
    ) : BatchRenameRule
}

/**
 * Where [BatchRenameRule.AddText] puts the text.
 */
enum class BatchRenameTextPosition {
    BeforeName,
    AfterName,
}

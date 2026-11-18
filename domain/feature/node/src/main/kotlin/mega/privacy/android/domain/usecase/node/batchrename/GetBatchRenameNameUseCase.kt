package mega.privacy.android.domain.usecase.node.batchrename

import mega.privacy.android.domain.entity.node.batchrename.BatchRenameRule
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import javax.inject.Inject

/**
 * Creates the new name of one node in a batch rename.
 * A folder name has no extension.
 */
class GetBatchRenameNameUseCase @Inject constructor() {

    /**
     * Invoke
     *
     * @param name Current name of the node
     * @param isFolder True if the node is a folder
     * @param rule The rule that creates the new name
     * @return The new name, or [name] if the rule removes the whole base name or gives "." or
     * "..", because a node must not have these names
     */
    operator fun invoke(
        name: String,
        isFolder: Boolean,
        rule: BatchRenameRule,
    ): String {
        val newName = when (rule) {
            is BatchRenameRule.ReplaceText -> replaceText(name, isFolder, rule)
            is BatchRenameRule.AddText -> addText(name, isFolder, rule)
        }
        val removesBaseName = newName.hasNoBaseName(isFolder) && !name.hasNoBaseName(isFolder)
        val isDotName = newName == "." || newName == ".."
        return if (newName.isBlank() || removesBaseName || isDotName) name else newName
    }

    /**
     * Returns true for a blank name and for a file name with nothing before its last dot, such as
     * ".jpg". Unlike [splitBatchRenameName], this check does not count a leading dot as part of
     * the base name, so that a rule that changes "abc.jpg" to ".jpg" keeps the old name.
     */
    private fun String.hasNoBaseName(isFolder: Boolean) =
        isBlank() || (!isFolder && substringBeforeLast('.', this).isBlank())

    /**
     * Removes the spaces at the start and the end of the replaced name, and the spaces before the
     * extension, so that removing "copy" from "Photo copy.jpg" gives "Photo.jpg", not "Photo .jpg".
     */
    private fun replaceText(
        name: String,
        isFolder: Boolean,
        rule: BatchRenameRule.ReplaceText,
    ): String {
        if (rule.find.isEmpty()) return name
        val replaced = name.replace(rule.find, rule.replaceWith, ignoreCase = true).trim()
        val (baseName, extension) = splitBatchRenameName(replaced, isFolder)
        return baseName.trimEnd() + extension
    }

    private fun addText(
        name: String,
        isFolder: Boolean,
        rule: BatchRenameRule.AddText,
    ): String {
        val (baseName, extension) = splitBatchRenameName(name, isFolder)
        return when (rule.position) {
            BatchRenameTextPosition.BeforeName -> rule.text + baseName
            BatchRenameTextPosition.AfterName -> baseName + rule.text
        } + extension
    }
}

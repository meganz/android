package mega.privacy.android.shared.nodes.dialog.batchrename.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition

/**
 * Modes of the batch rename dialog, in the order of the mode menu.
 */
enum class BatchRenameMode {
    AddText,
    ReplaceText,
}

/**
 * Text fields of the batch rename dialog.
 */
enum class BatchRenameTextField {
    AddText,
    Find,
    ReplaceWith,
}

/**
 * Values that the user entered in the batch rename dialog.
 *
 * @property mode The selected mode
 * @property addText Text to add, for [BatchRenameMode.AddText]
 * @property addTextPosition Where to add [addText]
 * @property findText Text to find, for [BatchRenameMode.ReplaceText]
 * @property replaceWithText Replacement text, for [BatchRenameMode.ReplaceText]
 */
@Stable
data class BatchRenameInput(
    val mode: BatchRenameMode = BatchRenameMode.AddText,
    val addText: String = "",
    val addTextPosition: BatchRenameTextPosition = BatchRenameTextPosition.AfterName,
    val findText: String = "",
    val replaceWithText: String = "",
)

/**
 * UI state of the batch rename dialog.
 *
 * @property itemCount Number of nodes to rename
 * @property input Values that the user entered
 * @property example New name of the first node, or null when the input does not give a rule yet
 * @property fieldsWithInvalidCharacters Fields whose text contains characters that a name must not contain
 * @property extensionChangeCount Number of files whose extension the rename changes. The user must
 * confirm the change when the count is more than 0.
 * @property isRenameEnabled True if the Rename button is enabled
 * @property renameStartedEvent Triggered when the rename starts, so that the dialog closes. The
 * rename continues in the background, and a snackbar shows the result.
 */
@Stable
data class BatchRenameUiState(
    val itemCount: Int = 0,
    val input: BatchRenameInput = BatchRenameInput(),
    val example: String? = null,
    val fieldsWithInvalidCharacters: Set<BatchRenameTextField> = emptySet(),
    val extensionChangeCount: Int = 0,
    val isRenameEnabled: Boolean = false,
    val renameStartedEvent: StateEvent = consumed,
)

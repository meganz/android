package mega.privacy.android.feature.zipbrowser.presentation.search.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.feature.zipbrowser.model.ZipEntryOpenState
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode

/**
 * @property scopeName the archive or folder being searched, for the placeholder
 * @property archiveName the archive the user opened, named when the archive cannot be read
 * @property isPreSearch true while there is no query, when the landing state is shown
 * @property loadError why the archive could not be read for searching, null when it could
 * @property extractingEntry the result that is being extracted for a viewer, null when none is
 * @property entryOpenEvent the result that is ready for its viewer, or why it cannot be opened
 * @property passwordPromptEvent triggered while the archive password must be asked for. The content
 * is true when the archive rejected the previous password.
 * @property entryOptionsEvent the result whose options the screen must open now
 */
@Stable
internal data class ZipSearchUiState(
    val scopeName: String = "",
    val archiveName: String = "",
    val query: String = "",
    val isPreSearch: Boolean = true,
    val results: List<TypedNodeItem<TypedNode>> = emptyList(),
    val loadError: ZipArchiveException? = null,
    val extractingEntry: ZipEntryOpenState.Extracting? = null,
    val entryOpenEvent: StateEventWithContent<ZipEntryOpenState> = consumed(),
    val passwordPromptEvent: StateEventWithContent<Boolean> = consumed(),
    val entryOptionsEvent: StateEventWithContent<ZipEntryTypedFileNode> = consumed(),
) {
    val isEmpty: Boolean get() = !isPreSearch && results.isEmpty()

    /**
     * The image results in the order shown, which is what the preview pages through.
     */
    val imageResultPaths: List<String>
        get() = results.map { it.node }
            .filterIsInstance<ZipEntryTypedFileNode>()
            .filter { it.type is ImageFileTypeInfo && !it.isNestedArchive }
            .map { it.entryPath }
}

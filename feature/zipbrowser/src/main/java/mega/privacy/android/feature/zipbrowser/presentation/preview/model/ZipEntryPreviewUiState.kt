package mega.privacy.android.feature.zipbrowser.presentation.preview.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode

/**
 * @property entryPaths the entries the pager can page through, in listing order
 * @property initialPageIndex the page of the entry that was tapped
 * @property fileTypes the file type of each entry, which selects the viewer of its page
 * @property pages the state of each page near the settled page. A page without a state is pending.
 * @property entryNodes the node of each entry, which the top bar actions run on. An entry without
 * a node yet shows no actions.
 * @property damagedEntryEvent the name of the damaged entry on screen to explain in a dialog
 * @property passwordPromptEvent triggered while the archive password must be asked for
 */
@Stable
internal data class ZipEntryPreviewUiState(
    val entryPaths: List<String>,
    val initialPageIndex: Int,
    val fileTypes: Map<String, FileTypeInfo>,
    val pages: Map<String, ZipPreviewPageState> = emptyMap(),
    val entryNodes: Map<String, ZipEntryTypedFileNode> = emptyMap(),
    val damagedEntryEvent: StateEventWithContent<String> = consumed(),
    val passwordPromptEvent: StateEvent = consumed,
)

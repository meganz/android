package mega.privacy.android.feature.zipbrowser.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * @property listState the listing of the current folder
 * @property batchInProgress the selection that is being extracted now, null when no batch runs
 * @property batchFinishedEvent how the last batch ended, which the screen reports once
 * @property extractingEntry the entry that is being extracted for a viewer, null when none is
 * @property entryOpenEvent the entry that is ready for its viewer, or why it cannot be opened
 * @property folderPickerEvent triggered when the screen must open the device folder picker for a
 * save. It is consumed when the picker opens, so that a recreated screen does not open it again.
 * @property passwordPromptEvent triggered while the archive password must be asked for. The content
 * is true when the archive rejected the previous password.
 * @property entryOptionsEvent the entry whose options the screen must open now
 */
@Stable
internal data class ZipBrowserUiState(
    val listState: ZipBrowserListState,
    val batchInProgress: ZipBatchProgress? = null,
    val batchFinishedEvent: StateEventWithContent<ZipBatchProgress> = consumed(),
    val extractingEntry: ZipEntryOpenState.Extracting? = null,
    val entryOpenEvent: StateEventWithContent<ZipEntryOpenState> = consumed(),
    val folderPickerEvent: StateEvent = consumed,
    val passwordPromptEvent: StateEventWithContent<Boolean> = consumed(),
    val entryOptionsEvent: StateEventWithContent<TypedNode> = consumed(),
)

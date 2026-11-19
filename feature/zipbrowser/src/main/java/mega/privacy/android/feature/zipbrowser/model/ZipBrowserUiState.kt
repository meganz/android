package mega.privacy.android.feature.zipbrowser.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult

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
 * @property extractAllSheetEvent triggered when the screen must open the Extract all options
 * @property extractAllStartedEvent triggered when an Extract all is enqueued in the background
 * @property extractAllAlreadyRunningEvent triggered when Extract all is asked for while the archive
 * is already being extracted, so no second extraction starts
 * @property extractAllResult the result of the last Extract all. Every browser shares the result,
 * so the browser that is on screen when the extraction ends shows it.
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
    val extractAllSheetEvent: StateEvent = consumed,
    val extractAllStartedEvent: StateEvent = consumed,
    val extractAllAlreadyRunningEvent: StateEvent = consumed,
    val extractAllResult: ZipExtractAllResult? = null,
)

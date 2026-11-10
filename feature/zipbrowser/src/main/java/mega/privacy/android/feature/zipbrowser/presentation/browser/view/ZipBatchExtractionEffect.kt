package mega.privacy.android.feature.zipbrowser.presentation.browser.view

import android.content.res.Resources
import androidx.compose.runtime.Composable
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.StateEventWithContent
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.feature.zipbrowser.model.ZipBatchAction
import mega.privacy.android.feature.zipbrowser.model.ZipBatchProgress
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Reports how a batch ended. A batch that lost some entries still reports the ones that came out,
 * so the user is told what is missing rather than being left to guess.
 *
 * @param onExtractedForUpload receives the roots of an upload batch: the selected files and folders
 * as they are on disk. A folder must be uploaded as one item, so that the files below it keep their
 * structure and two files with the same name in different folders do not collide.
 */
@Composable
internal fun ZipBatchExtractionEffect(
    event: StateEventWithContent<ZipBatchProgress>,
    onConsumed: () -> Unit,
    onExtractedForUpload: (rootPaths: List<String>) -> Unit,
    showMessage: suspend (String) -> Unit,
    resources: Resources,
) {
    EventEffect(event = event, onConsumed = onConsumed) { progress ->
        when (val state = progress.state) {
            is ZipBatchExtractionState.Finished -> {
                when (val action = progress.action) {
                    // The upload starts after the user picks the destination folder, and the
                    // transfer reports its own start, so nothing is announced here.
                    is ZipBatchAction.UploadToMega ->
                        if (state.rootPaths.isNotEmpty()) {
                            onExtractedForUpload(state.rootPaths)
                        }

                    // A save has already put the files where the user asked for them, so the
                    // only thing left is to say how many arrived and where. The count is of the
                    // items the user selected, so a saved folder counts once however many files
                    // it holds.
                    is ZipBatchAction.SaveToDevice ->
                        if (state.rootPaths.isNotEmpty()) {
                            showMessage(
                                resources.getQuantityString(
                                    sharedR.plurals.zip_browser_downloaded_items,
                                    state.rootPaths.size,
                                    state.rootPaths.size,
                                    action.folderName,
                                )
                            )
                        }
                }
                if (state.hasFailures) {
                    showMessage(
                        resources.getQuantityString(
                            sharedR.plurals.zip_browser_items_not_extracted,
                            state.failures.size,
                            state.failures.size,
                        )
                    )
                }
            }

            is ZipBatchExtractionState.Failed -> {
                showMessage(
                    resources.getString(
                        when (state.cause) {
                            is ZipArchiveException.InsufficientStorage ->
                                sharedR.string.zip_browser_error_insufficient_storage_title

                            // The batch stopped at the first file the connection lost, so the
                            // files before it are where the user asked for them.
                            is ZipArchiveException.RemoteReadFailed ->
                                sharedR.string.zip_browser_extract_stopped_offline

                            else -> sharedR.string.zip_browser_error_damaged_title
                        }
                    )
                )
            }

            is ZipBatchExtractionState.InProgress -> Unit
        }
    }
}

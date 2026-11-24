package mega.privacy.android.app.presentation.provider

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE

/**
 * File Provider UI State
 *
 * @property startDownloadEvent event to start the needed downloads
 * @property cloudRootHandle the cloud drive root node handle, or [INVALID_HANDLE] if not yet
 * initialised.
 * @property isAttachInProgress true while the selected files are being prepared for the caller
 * @property attachResultEvent event with the files to return to the caller when the attach ends
 */
data class FileProviderUiState(
    val startDownloadEvent: StateEventWithContent<TransferTriggerEvent.StartDownloadForAttach> = consumed(),
    val cloudRootHandle: Long = INVALID_HANDLE,
    val isAttachInProgress: Boolean = false,
    val attachResultEvent: StateEventWithContent<AttachResult> = consumed(),
)

/**
 * Files to return to the caller of the file picker.
 *
 * @property filePaths Paths of the prepared files.
 * @property isSingleFile True if the user selected one file. The result then contains the file in
 * the intent data instead of the clip data.
 */
data class AttachResult(
    val filePaths: List<String>,
    val isSingleFile: Boolean,
)
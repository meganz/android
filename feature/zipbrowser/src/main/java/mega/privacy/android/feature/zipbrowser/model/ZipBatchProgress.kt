package mega.privacy.android.feature.zipbrowser.model

import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState

/**
 * What a selection is being taken out of the archive for.
 */
sealed interface ZipBatchAction {

    /**
     * Copy the files into a folder on the device the user picked. The archive is already a local
     * file, so this is a copy rather than a download.
     *
     * @property folderName the name of the folder, so the message that reports the copy can say
     * where the files went
     */
    data class SaveToDevice(val folderName: String) : ZipBatchAction

    /**
     * Upload the files to a folder of the user's MEGA account. Unlike a save this really is a
     * transfer: the user picks the destination folder after the extraction, and the extracted
     * files and folders are uploaded from where they are on disk.
     */
    data object UploadToMega : ZipBatchAction
}

/**
 * @property action what the selection is being taken out for, which decides what happens when it
 * has been
 */
data class ZipBatchProgress(
    val action: ZipBatchAction,
    val state: ZipBatchExtractionState,
)

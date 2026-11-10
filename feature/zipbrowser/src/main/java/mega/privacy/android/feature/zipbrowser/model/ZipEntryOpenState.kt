package mega.privacy.android.feature.zipbrowser.model

import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException

/**
 * How far an entry has got towards being opened by something other than the image pager.
 *
 * A text file, a document, a media file or an archive inside the archive is opened by a viewer that
 * reads a file, so unlike browsing a folder it has to wait for the bytes to be on disk.
 */
sealed interface ZipEntryOpenState {

    /**
     * @property name the entry being taken out, shown while it is being extracted
     */
    data class Extracting(val name: String) : ZipEntryOpenState

    /**
     * @property localPath where the entry was extracted to
     * @property isNestedArchive whether it opens as another level of the browser
     */
    data class Extracted(
        val localPath: String,
        val name: String,
        val size: Long,
        val type: FileTypeInfo,
        val isNestedArchive: Boolean,
    ) : ZipEntryOpenState

    /**
     * @property name the entry that could not be opened, null when the caller did not name it
     */
    data class Failed(
        val cause: ZipArchiveException,
        val name: String? = null,
    ) : ZipEntryOpenState {

        /**
         * Set when the entry did not fit on the device. That is something the user can fix, so it
         * is explained with how much to free rather than reported in passing.
         */
        val notEnoughSpace: ZipNotEnoughSpace?
            get() {
                val storage = cause as? ZipArchiveException.InsufficientStorage ?: return null
                val fileName = name ?: return null
                val shortfall = storage.requiredBytes - storage.availableBytes
                return ZipNotEnoughSpace(
                    fileName = fileName,
                    bytesToFree = if (shortfall > 0) shortfall else storage.requiredBytes,
                )
            }
    }
}

/**
 * @property bytesToFree how much more space the entry needs than the device has
 */
data class ZipNotEnoughSpace(
    val fileName: String,
    val bytesToFree: Long,
)

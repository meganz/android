package mega.privacy.android.feature.zipbrowser.presentation.preview.model

import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException

/**
 * What one page of the preview pager is showing. Each page owns its own state because its entry is
 * resolved out of the archive on its own, and one entry failing must not take the pager with it.
 */
sealed interface ZipPreviewPageState {

    data object Pending : ZipPreviewPageState

    data class Extracting(val progress: Float) : ZipPreviewPageState

    /**
     * @property sizeInBytes the size of the extracted file, read off the main thread
     */
    data class Ready(val localPath: String, val sizeInBytes: Long) : ZipPreviewPageState

    data class Failed(val cause: ZipArchiveException) : ZipPreviewPageState {

        /**
         * The entry's own bytes are bad, so retrying reads the same bytes again. Anything else,
         * a dropped connection or a full disk, may well work the next time.
         */
        val isDamaged: Boolean
            get() = cause is ZipArchiveException.EntryExtractionFailed ||
                    cause is ZipArchiveException.Corrupted
    }
}

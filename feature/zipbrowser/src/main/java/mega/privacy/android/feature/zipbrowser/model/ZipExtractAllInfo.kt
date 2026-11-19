package mega.privacy.android.feature.zipbrowser.model

/**
 * What the Extract all options sheet says about the archive.
 *
 * @property archiveName the name the user knows the archive by
 * @property fileCount how many files the archive holds, folders not counted
 * @property totalBytes the total uncompressed size of the files, in bytes
 */
internal data class ZipExtractAllInfo(
    val archiveName: String,
    val fileCount: Int,
    val totalBytes: Long,
)

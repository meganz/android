package mega.privacy.android.shared.nodes.namecollision

import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData

/**
 * Details of the two files of a file collision, shown on the duplicate items screen so that the
 * user can tell the files apart before choosing an option.
 *
 * @property existingFile The file that is already at the destination.
 * @property newFile      The file that is uploaded, copied, moved or imported.
 */
data class DuplicateFileDetails(
    val existingFile: DuplicateFileDetail,
    val newFile: DuplicateFileDetail,
)

/**
 * Details of one file of a file collision.
 *
 * @property name                  Name of the file, which selects the file type icon.
 * @property thumbnail             Thumbnail of the file, or null when the file type icon is shown.
 * @property sizeInBytes           Size of the file in bytes.
 * @property lastModifiedInSeconds Last modified time of the file, in seconds since the epoch.
 */
data class DuplicateFileDetail(
    val name: String,
    val thumbnail: ThumbnailData?,
    val sizeInBytes: Long,
    val lastModifiedInSeconds: Long,
)

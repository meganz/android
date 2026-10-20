package mega.privacy.android.domain.entity.node

/**
 * Counts of a folder's direct children, answered by one SDK query.
 *
 * @property total files and folders together
 * @property files direct child files
 * @property folders direct child folders
 * @property mediaFiles images and videos among [files], null when media counts were not requested
 */
data class FolderChildInfo(
    val total: Int,
    val files: Int,
    val folders: Int,
    val mediaFiles: Int? = null,
) {
    /**
     * Whether the folder holds at least one image or video, null when media counts were not
     * requested
     */
    val hasMedia: Boolean?
        get() = mediaFiles?.let { it > 0 }
}

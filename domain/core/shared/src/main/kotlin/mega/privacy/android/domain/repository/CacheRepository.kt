package mega.privacy.android.domain.repository

import java.io.File

/**
 * Cache Repository
 */
interface CacheRepository {
    /**
     * Get the cache size in bytes as reported by the system App info screen.
     */
    suspend fun getCacheSize(): Long

    /**
     * Clear Cache
     */
    suspend fun clearCache()

    /**
     * Get the [File] of the cache file
     *
     * @return the [File] of the cache file
     */
    fun getCacheFile(folderName: String, fileName: String): File?

    /**
     * Gets the file in the voice clip cache folder where a voice clip is recorded or downloaded.
     *
     * @param fileName The name of the voice clip file.
     * @return The file, or null when the voice clip cache folder is not available. The file does
     *         not exist until the voice clip is recorded or downloaded.
     */
    fun getVoiceClipCacheFile(fileName: String): File?

    /**
     * Get the folder [File] of the cache folder
     *
     * @return the folder [File] of the cache folder
     */
    suspend fun getCacheFolder(folderName: String): File?

    /**
     * Get the folder name for uploads
     * @param isForChat true if the folder is to upload chat files, false otherwise
     * @return the folder name to upload temporary files
     */
    fun getCacheFolderNameForTransfer(isForChat: Boolean): String

    /**
     * Get preview file, only if the cached copy still matches the current node.
     *
     * @param nodeHandle The handle of the node
     * @param fileName The name of the file
     * @param fileSize The size of the node, used to discard an outdated cached copy
     * @param lastModifiedDate The modification time (in seconds) of the node, used to discard an outdated cached copy
     * @return the cached file, or null when there is no matching copy or its path cannot be resolved
     */
    suspend fun getPreviewFile(
        nodeHandle: Long,
        fileName: String,
        fileSize: Long,
        lastModifiedDate: Long,
    ): File?

    /**
     * Get the path to download file for preview
     */
    suspend fun getPreviewDownloadPathForNode(): String

    /**
     * Get the path to download one version of a node for preview, and create the folder.
     *
     * Each node version has its own folder, so that two nodes with the same name do not share
     * a cache file.
     *
     * @param nodeHandle The handle of the node
     * @param modificationTime The modification time (in seconds) of the node
     * @return the folder path, with a trailing separator
     */
    suspend fun getPreviewDownloadPathForNode(nodeHandle: Long, modificationTime: Long): String

    /**
     * @return true if the path represents a file or folder in the device cache directory, false otherwise
     */
    suspend fun isFileInCacheDirectory(file: File): Boolean
}

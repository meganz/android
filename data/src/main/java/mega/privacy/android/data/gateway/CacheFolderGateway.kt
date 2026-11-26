package mega.privacy.android.data.gateway

import java.io.File

/**
 * Gateway class for caching operations
 */
interface CacheFolderGateway {

    /**
     * Creates a Cache Folder if it does not exists and returns the file
     *
     * @param folderName Name of the cache folder
     */
    fun getCacheFolder(folderName: String): File?

    /**
     * Creates a Cache Folder if it does not exists and returns the file
     *
     * @param folderName Name of the cache folder
     */
    suspend fun getCacheFolderAsync(folderName: String): File?

    /**
     * Clears the public cache folder of app
     */
    fun clearPublicCache()

    /**
     * Creates single cache folder
     *
     * @param name Name of the file/folder
     */
    fun createCacheFolder(name: String)

    /**
     * Returns a [File] reference in the cache folder and given subfolder and with the given file name, even if it does not exist.
     * If the folder does not exist it will be created.
     * If the file does not exist a [File] instance will be returned either but not created, so it can be used as path reference.
     * see [File.exists] to check whether the file exists or not if needed.
     *
     * @param folderName Name of the parent folder (a subfolder of cache folder)
     * @param fileName Name of the file
     * @return [File] pointing to the specified path. In case of an error creating the subfolder, if needed, or null [fileName], null will be returned
     */
    fun getCacheFile(folderName: String, fileName: String?): File?

    /**
     * Returns a [File] reference in the cache folder and given subfolder and with the given file name, even if it does not exist.
     * If the folder does not exist it will be created.
     * If the file does not exist a [File] instance will be returned either but not created, so it can be used as path reference.
     * see [File.exists] to check whether the file exists or not if needed.
     *
     * @param folderName Name of the parent folder (a subfolder of cache folder)
     * @param fileName Name of the file
     * @return [File] pointing to the specified path. In case of an error creating the subfolder, if needed, or null [fileName], null will be returned
     */
    suspend fun getCacheFileAsync(folderName: String, fileName: String?): File?

    /**
     * Calculates and returns the cache size for the app files in bytes
     */
    suspend fun getCacheSize(): Long

    /**
     * Clears the cache folder of app
     */
    suspend fun clearCache()

    /**
     *  Deletes the Cache folder if it is empty
     *
     *  @param folderName Name of the folder
     */
    fun deleteCacheFolderIfEmpty(folderName: String)

    /**
     * create a default download location file
     */
    suspend fun buildDefaultDownloadDir(): File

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
     * @param nodeHandle Handle of the node
     * @param modificationTime Modification time (in seconds) of the node
     * @return the folder path, with a trailing separator
     */
    suspend fun getPreviewDownloadPathForNode(nodeHandle: Long, modificationTime: Long): String

    /**
     * Get the file preview download, only if the cached copy still matches the current node.
     *
     * @param nodeHandle Handle of the node
     * @param fileName Name of the file
     * @param fileSize Size of the node, used to discard an outdated cached copy
     * @param lastModifiedDate Modification time (in seconds) of the node, used to discard an outdated cached copy
     * @return the cached file, or null when there is no matching copy or its path cannot be resolved
     */
    suspend fun getPreviewFile(
        nodeHandle: Long,
        fileName: String,
        fileSize: Long,
        lastModifiedDate: Long,
    ): File?

    /**
     * @return true if the path represents a file or folder in the device cache directory, false otherwise
     */
    fun isFileInCacheDirectory(file: File): Boolean
}

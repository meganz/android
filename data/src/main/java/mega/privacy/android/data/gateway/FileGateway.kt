package mega.privacy.android.data.gateway

import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.flow.Flow
import mega.privacy.android.data.filewrapper.ChildMetadata
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.document.DocumentFolder
import mega.privacy.android.domain.entity.document.DocumentMetadata
import mega.privacy.android.domain.entity.file.FileStorageType
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.entity.uri.UriPath
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * File gateway
 *
 * @constructor Create empty File gateway
 */
interface FileGateway {

    /**
     * The local DCIM Folder path
     */
    val localDCIMFolderPath: String

    /**
     * Get dir size
     *
     * @return total size of file or dir in bytes
     */
    suspend fun getTotalSize(file: File?): Long

    /**
     * Get total size of a document folder recursively including all subdirectories
     *
     * @param folderPath The URI path to the folder
     * @return total size of folder and all its contents in bytes
     */
    suspend fun getTotalSizeRecursive(folderPath: UriPath): Long

    /**
     * Delete folder and sub folders
     *
     */
    fun deleteFolderAndSubFolders(folder: File?): Boolean

    /**
     * Is file available
     *
     * @param file
     * @return
     */
    suspend fun isFileAvailable(file: File?): Boolean

    /**
     * Checks whether the passed [DocumentFile] is available or not
     *
     * @param documentFile A potentially nullable [DocumentFile]
     *
     * @return true if the [DocumentFile] is available, and false if otherwise
     */
    suspend fun isDocumentFileAvailable(documentFile: DocumentFile?): Boolean

    /**
     * Checks whether the External Storage Directory exists
     *
     * @return true if it exists, and false if otherwise
     */
    suspend fun doesExternalStorageDirectoryExists(): Boolean


    /**
     * Get External Storage Directory Path
     *
     */
    suspend fun getExternalStorageDirectoryPath(): String

    /**
     * Checks whether the [File] is available or not from the given [String] path
     *
     * @param fileString The [String] containing the file location
     *
     * @return true if the file exists, and false if otherwise
     */
    suspend fun isFileAvailable(fileString: String): Boolean

    /**
     * Build default download dir
     *
     */
    suspend fun buildDefaultDownloadDir(): File


    /**
     * Get the local files that MediaStore indexes with this name, size and modification date
     *
     * The name, size and modification date do not identify the content. The caller must verify
     * the content (for example with the node fingerprint) before it uses a file as a node's copy.
     *
     * @param fileName
     * @param fileSize
     * @param lastModifiedDate modification date in seconds
     * @return the existing files that match, external volume first
     */
    suspend fun getLocalFiles(
        fileName: String,
        fileSize: Long,
        lastModifiedDate: Long,
    ): List<File>

    /**
     * Get file by path if it exists
     */
    suspend fun getFileByPath(path: String): File?

    /**
     * Read text content from the file at the given path.
     *
     * @param path absolute path to the file
     * @return file content as string
     */
    suspend fun readTextFromPath(path: String): String

    /**
     * Read file content in chunks of lines. For gradual loading of large files.
     *
     * @param path absolute path to the file
     * @param chunkSizeLines maximum lines per emission
     * @param encoding how to decode the bytes, and how many bytes of byte order mark to skip
     * @return Flow of line lists; collect on a background dispatcher
     */
    fun readLinesFromPathInChunks(
        path: String,
        chunkSizeLines: Int,
        encoding: TextEncoding,
    ): Flow<List<String>>

    /**
     * Write text content to the file at the given path.
     *
     * @param path absolute path to the file
     * @param text content to write
     */
    suspend fun writeTextToPath(path: String, text: String)

    /**
     * Write text content to the file at the given path in [encoding].
     *
     * @param path absolute path to the file
     * @param text content to write
     * @param encoding the charset to write; a byte order mark is written first when
     *   [TextEncoding.bomLength] is not 0
     */
    suspend fun writeTextToPath(path: String, text: String, encoding: TextEncoding)

    /**
     * Read raw bytes from the file at the given path.
     *
     * @param path absolute path to the file
     * @return file content as ByteArray, or null if the file does not exist
     */
    suspend fun readBytesFromPath(path: String): ByteArray?

    /**
     * Read at most [length] bytes from the start of the file at the given path.
     *
     * @param path absolute path to the file
     * @param length maximum number of bytes to read
     * @return the read bytes, or null if the file does not exist
     */
    suspend fun readFirstBytesFromPath(path: String, length: Int): ByteArray?

    /**
     * Write raw bytes to the file at the given path.
     *
     * @param path absolute path to the file
     * @param bytes content to write
     */
    suspend fun writeBytesToPath(path: String, bytes: ByteArray)

    /**
     * Get offline files root path
     *
     * @return the root path of offline files
     */
    suspend fun getOfflineFilesRootPath(): String

    /**
     * Get offline files Backups root path
     *
     * @return the root path of Backups offline files
     */
    suspend fun getOfflineFilesBackupsRootPath(): String

    /**
     * remove GPS CoOrdinates from the file
     */
    suspend fun removeGPSCoordinates(filePath: String)

    /**
     * Copies a file from source to dest
     *
     * @param source Source file.
     * @param destination   Final copied file.
     * @throws IOException if some error happens while copying.
     */
    @Throws(IOException::class)
    suspend fun copyFile(source: File, destination: File)

    /**
     * Copy files allow to copy files from source folder to destination
     *
     * @param source
     * @param destination
     */
    suspend fun copyFileToFolder(source: File, destination: File): Int

    /**
     * creating a new temporary file in a root directory by copying the file from local path
     * to new path
     *
     * @param rootPath root path.
     * @param newPath new path of the file.
     * @param localPath  local path of the file.
     * @throws IOException if some error happens while creating.
     */
    @Throws(IOException::class)
    suspend fun createTempFile(rootPath: String, localPath: String, newPath: String)

    /**
     * check enough storage availability
     *
     * @param rootPath new Path of the file.
     * @param file file to be created.
     * @return [Boolean] whether enough storage available or not
     */
    suspend fun hasEnoughStorage(rootPath: String, file: File): Boolean

    /**
     * check enough storage availability
     *
     * @param rootPath new Path of the file.
     * @param length length of the file to be created.
     * @return [Boolean] whether enough storage available or not
     */
    suspend fun hasEnoughStorage(rootPath: String, length: Long): Boolean

    /**
     * Delete File
     *
     * @param file
     * @return [Boolean]
     */
    suspend fun deleteFile(file: File): Boolean


    /**
     * create directory on a specified path
     * @param path
     * @return [Boolean]
     */
    suspend fun createDirectory(path: String): File

    /**
     * remove directory recursively
     * @param path
     * @return [Boolean]
     */
    suspend fun deleteDirectory(path: String): Boolean

    /**
     * Scan media file to refresh media store
     * @param paths Array of paths to be scanned.
     * @param mimeTypes Optional array of MIME types for each path.
     */
    fun scanMediaFile(paths: Array<String>, mimeTypes: Array<String>)


    /**
     * Takes an Uri and creates an external storage path from it if possible.
     *
     * E.g. the following content Uri:
     * "content://com.android.externalstorage.documents/tree/primary%3ASync%2FsomeFolder"
     * will be converted to * "/storage/emulated/0/Sync/someFolder".
     * And the following file Uri:
     * "file:///storage/emulated/0/xyzrutazyx/.megaignore" will be converted to
     * "/storage/emulated/0/xyzrutazyx/.megaignore".
     *
     * Note that if a path is passed as uri, it will be returned as is.
     *
     * @param uriString The Uri to be converted
     */
    suspend fun getExternalPathByUri(uriString: String): String?

    /**
     * Takes an Uri and creates an external storage path from it if possible.
     *
     * E.g. the following content Uri:
     * "content://com.android.externalstorage.documents/tree/primary%3ASync%2FsomeFolder"
     * will be converted to * "/storage/emulated/0/Sync/someFolder".
     * And the following file Uri:
     * "file:///storage/emulated/0/xyzrutazyx/.megaignore" will be converted to
     * "/storage/emulated/0/xyzrutazyx/.megaignore".
     *
     * Note that if a path is passed as uri, it will be returned as is.
     *
     * @param uriString The Uri to be converted
     */
    fun getExternalPathByUriSync(uriString: String): String?

    /**
     * delete files in a directory
     *
     * @param directory the directory from which files are deleted
     * lists files in the directory and remove only files from the directory not folders
     */
    suspend fun deleteFilesInDirectory(directory: File)

    /**
     * Build external storage file
     *
     * @param filePath    Path of the file
     * @return            The external storage [File]
     */
    suspend fun buildExternalStorageFile(filePath: String): File

    /**
     * Rename file
     *
     * @param oldFile    [File] to be renamed
     * @param newName    New name for the file
     * @return           True if success or false otherwise
     */
    suspend fun renameFile(oldFile: File, newName: String): Boolean

    /**
     * Creates [destinationFolder] and moves [source] into it with the name [newFilename]. If the
     * move fails, [destinationFolder] is removed and a [java.io.IOException] is thrown.
     *
     * @return the moved file
     */
    suspend fun moveFileToNewFolder(source: File, destinationFolder: File, newFilename: String): File

    /**
     * Creates [destinationFolder] and copies [source] into it with the name [newFilename]. If the
     * copy fails, [destinationFolder] is removed and a [java.io.IOException] is thrown.
     *
     * @return the copied file
     */
    suspend fun copyFileToNewFolder(source: File, destinationFolder: File, newFilename: String): File

    /**
     * get absolute path of a file if exists
     *
     * @param path
     */
    suspend fun getAbsolutePath(path: String): String?

    /**
     * Sets the last-modified time of the file or directory named by this abstract pathname
     *
     * @param path
     * @param timestamp
     * @return true if and only if the operation succeeded; false otherwise, null if the file does not exist
     */
    suspend fun setLastModified(path: String, timestamp: Long): Boolean?

    /**
     * Saves the text in the given content uri
     *
     * @param uri content uri to be written in
     * @param text Text to write in the content uri
     */
    suspend fun saveTextOnContentUri(uri: String, text: String): Boolean

    /**
     * Get uri of the given file
     */
    suspend fun getUriForFile(file: File, authority: String): Uri

    /**
     * Get offline folder
     */
    suspend fun getOfflineFolder(): File

    /**
     * Get offline file
     */
    suspend fun createNewImageUri(fileName: String): Uri?

    /**
     * Create new video uri
     *
     * @param fileName
     */
    suspend fun createNewVideoUri(fileName: String): Uri?

    /**
     * @return true if the [uriString] represents a file Uri (`file:///...`)
     */
    suspend fun isFileUri(uriString: String): Boolean

    /**
     * @return true if the [uriString] represents a folder content uri (`content://com.android.externalstorage.documents/tree/...`)
     */
    suspend fun isFolderContentUri(uriString: String): Boolean

    /**
     * @return true if the [path] represents a file, not a folder
     */
    suspend fun isFilePath(path: String): Boolean

    /**
     * @return true if the [path] represents a folder
     */
    suspend fun isFolderPath(path: String): Boolean

    /**
     * Get the file represented by [uriString]
     *
     * @param uriString must be a file uri (file://...)
     */
    suspend fun getFileFromUriFile(uriString: String): File

    /**
     * @return true if the [uriString] represents a content Uri
     */
    suspend fun isContentUri(uriString: String): Boolean

    /**
     * Is document uri
     *
     * @param uri
     * @return
     */
    suspend fun isDocumentUri(uri: UriPath): Boolean

    /**
     * @return true if the [uriString] represents an external storage content Uri
     */
    suspend fun isExternalStorageContentUri(uriString: String): Boolean

    /**
     * @return the file name of the file identified by [uriString], or null if unknown
     */
    suspend fun getFileNameFromUri(uriString: String): String?

    /**
     * @return the file size of the file identified by [uriString], or null if unknown
     */
    suspend fun getFileSizeFromUri(uriString: String): Long?

    /**
     * Copies the file or folder represented by a content [sourceUri] to the destination File.
     * If [sourceUri] represents a file then [targetFile] must represent a file as well, same for folders.
     * Usually, it is to make a content file returned by a share intent usable by the SDK.
     * @param sourceUri the string representing the file or folder, it must be a "content" uri
     * @param targetFile the destination file or folder where the original file or folder will be copied
     */
    suspend fun copyContentUriToFile(sourceUri: UriPath, targetFile: File)

    /**
     * Creates a new image from [original] to [destination] with [maxPixels] pixels if the image has more than [maxPixels] pixels
     */
    suspend fun downscaleImage(original: UriPath, destination: File, maxPixels: Long)

    /**
     * Delete file by uri
     *
     * @param uri
     * @return
     */
    suspend fun deleteFileByUri(uri: Uri): Boolean

    /**
     * Get files in document folder
     *
     * @param folder
     * @return list of files in the folder
     */
    suspend fun getFilesInDocumentFolder(folder: UriPath): DocumentFolder

    /**
     * Search files in document folder recursive
     *
     * @param folder
     * @param query
     */
    fun searchFilesInDocumentFolderRecursive(
        folder: UriPath,
        query: String,
    ): Flow<DocumentFolder>

    /**
     * Copy files to document uri
     *
     * @param source
     * @param destination
     */
    suspend fun copyFilesToDocumentFolder(
        source: File,
        destination: DocumentFile,
    ): Int

    /**
     * Copy uri to document folder
     *
     * @param source uri
     * @param destination document folder
     */
    suspend fun copyUriToDocumentFolder(
        name: String,
        source: Uri,
        destination: DocumentFile,
    )

    /**
     * Find file/folder in a specific directory (not recursive)
     * @param directoryPath the directory to find the file in. The file should be the direct child of this directory
     * @param fileNameToFind the name of the file to find
     * @return the file if found, null otherwise
     */
    suspend fun findFileInDirectory(directoryPath: UriPath, fileNameToFind: String): DocumentFile?

    /**
     * Check if the path is malformed from an external app
     *
     * @param action
     * @param path
     * @return true if the path is malformed
     */
    fun isMalformedPathFromExternalApp(action: String?, path: String): Boolean

    /**
     * Check if the path is insecure
     *
     * @param path
     * @return true if the path is insecure
     */
    fun isPathInsecure(path: String): Boolean

    /**
     * Check if [uri] resolves into the app private storage
     *
     * @param uri
     * @return true if the uri resolves into the app private storage
     */
    fun isUriInAppPrivateStorage(uri: Uri): Boolean

    /**
     * Get a list of [DocumentEntity]s from a list of [Uri]s, non-existing documents are filtered out
     */
    suspend fun getDocumentEntities(uris: List<Uri>): List<DocumentEntity>

    /**
     * Checks whether [uriPath] is backed by a regular file. Content uris can also be served as a
     * pipe or a socket, which can only be read sequentially.
     *
     * @return false only when the uri can be opened and it is not a regular file
     */
    suspend fun isRegularFile(uriPath: UriPath): Boolean

    /**
     * Get a [DocumentEntity] from an [Uri] or null if the document doesn't exist
     *
     * Note that this fun is synchronous and must only be used in contexts where there is really
     * no other option. For all other cases, create an asynchronous version.
     */
    fun getDocumentMetadataSync(uri: Uri): DocumentMetadata?

    /**
     * Get the list of [Uri]s that are direct children of the given [Uri]
     *
     * Note that this fun is synchronous and must only be used in contexts where there is really
     * no other option. For all other cases, create an asynchronous version.
     *
     * @return the list of [Uri]s that are direct children of the [uri] or an empty list if [uri] doesn't represent a folder or it's empty
     */
    fun getFolderChildUrisSync(uri: Uri): List<Uri>

    /**
     * Batch-fetch metadata for all direct children of [parentUri] using a single
     * [android.content.ContentResolver.query] call.
     *
     * This is the high-performance replacement for calling [getFolderChildUrisSync] followed by
     * N calls to [getDocumentMetadataSync] and [getExternalPathByUriSync].  For a directory
     * with N files it reduces SAF IPC round-trips from O(N) to O(1).
     *
     * Note that this fun is synchronous and must only be used in contexts where there is really
     * no other option (i.e. from the C++ JNI scan thread).
     *
     * @param parentUri tree/document URI of the directory to list
     * @return list of [mega.privacy.android.data.filewrapper.ChildMetadata] for every direct child;
     *         empty list when the directory is legitimately empty; **null** when the
     *         directory cannot be resolved or the SAF query failed. The C++ caller relies
     *         on this distinction — empty list means "directory has zero children" and the
     *         sync engine deletes any cached children, while null means SCAN_INACCESSIBLE
     *         and the sync engine retries without deleting anything.
     */
    fun getChildrenWithMetadataSync(parentUri: Uri): List<ChildMetadata>?

    /**
     * Get file from uri
     *
     * @param uri uri of the file
     * @return file null if not found
     * or manage storage permission is not granted
     * or selected a file inside downloads folder sometimes it returns null
     */
    suspend fun getFileFromUri(uri: Uri): File?

    /**
     * Get [ParcelFileDescriptor] from uriPath
     *
     * Note that this fun is synchronous and must only be used in contexts where there is really
     * no other option. For all other cases, use the asynchronous version [getFileDescriptor].
     *
     * @param writePermission true if write permission is needed, false if only read permission is needed
     */
    fun getFileDescriptorSync(uriPath: UriPath, writePermission: Boolean): ParcelFileDescriptor?

    /**
     * Get [ParcelFileDescriptor] from uriPath
     * @param writePermission true if write permission is needed, false if only read permission is needed
     */
    suspend fun getFileDescriptor(uriPath: UriPath, writePermission: Boolean): ParcelFileDescriptor?

    /**
     * Get [InputStream] from an uriPath
     * @param uriPath the file represented by an Uri or a path
     */
    suspend fun getInputStream(uriPath: UriPath): InputStream?

    /**
     * Checks if an uri can be read
     *
     * The value must carry a scheme. A bare filesystem path resolves to no document and answers
     * false whether or not it is readable, so anything that may be a path belongs in the
     * [UriPath] overload.
     *
     * @param stringUri the uri to check
     * @return true if the uri can be read, false otherwise
     */
    suspend fun canReadUri(stringUri: String): Boolean

    /**
     * Checks if an uri path can be read
     *
     * Unlike the [String] overload this accepts a bare filesystem path as well as a uri, because
     * a [UriPath] is either, and resolves the missing scheme rather than failing on it.
     *
     * @param uriPath the file or folder represented by an Uri or a path
     * @return true if it can be read, false otherwise
     */
    suspend fun canReadUri(uriPath: UriPath): Boolean

    /**
     * Checks if an uri path can be written to
     *
     * Like the [UriPath] overload of `canReadUri` this accepts a bare filesystem path as well as a
     * uri and resolves the missing scheme, so a caller holding something that may be either does
     * not have to know which it has. There is no [String] overload: one would answer false for
     * every scheme-less path.
     *
     * @param uriPath the file or folder represented by an Uri or a path
     * @return true if it can be written to, false otherwise
     */
    suspend fun canWriteUri(uriPath: UriPath): Boolean

    /**
     * Checks if a specific folder has a child with a specific name
     */
    fun childFileExistsSync(parentFolder: UriPath, childName: String): Boolean


    /**
     * Get Child File by name
     * @param parentFolder the parent folder
     * @param name the name of the child file
     */
    fun getChildByName(parentFolder: UriPath, name: String): UriPath?

    /**
     * Creates a file as a child of a specific folder
     * @param parentFolder the folder where the child will be created
     * @param childName the name of the created child
     * @param asFolder if true, the child will be a folder, otherwise it will be a file
     * @return true if the child was created, false otherwise
     */
    fun createChildFileSync(parentFolder: UriPath, childName: String, asFolder: Boolean): UriPath?

    /**
     * Deletes a file if it's a regular file
     * @return true if the file was deleted, false otherwise
     */
    fun deleteIfItIsAFileSync(uriPath: UriPath): Boolean

    /**
     * Deletes a folder if it's a folder and it's empty
     * @return true if the folder was deleted, false otherwise
     */
    fun deleteIfItIsAnEmptyFolder(uriPath: UriPath): Boolean

    /**
     * Set the last modified time of a file or folder
     * @return true if the time was updated, false otherwise
     */
    fun setLastModifiedSync(uriPath: UriPath, newTime: Long): Boolean

    /**
     * Renames a file or folder
     * @return the new [UriPath] of the renamed file, null if the file wasn't renamed
     */
    fun renameFileSync(uriPath: UriPath, newName: String): UriPath?

    /**
     * Renames a file or folder with overwrite flag
     * @return the new [UriPath] of the renamed file, null if the file wasn't renamed
     */
    fun renameFileOverwriteSync(
        uriPath: UriPath,
        parentUriPath: UriPath,
        newName: String,
        overwrite: Boolean,
    ): UriPath?

    /**
     * Moves a document from [sourceParentUriPath] to [targetParentUriPath] within the same SAF
     * tree using [android.provider.DocumentsContract.moveDocument]. Avoids the byte-by-byte
     * copy fallback used by cross-parent renames in the SDK's Android filesystem layer.
     * The document keeps its original name; rename it separately at the target parent if needed.
     * @return the new [UriPath] of the moved document, or null if the provider does not support
     *   moves (no FLAG_SUPPORTS_MOVE) or the operation otherwise failed.
     */
    fun moveDocumentSync(
        uriPath: UriPath,
        sourceParentUriPath: UriPath,
        targetParentUriPath: UriPath,
    ): UriPath?

    /**
     * Returns device model or SD Card based on file location
     */
    suspend fun getFileStorageTypeName(path: String?): FileStorageType

    /**
     * Checks if an uri path exists
     *
     * @param uriPath the [UriPath] to check
     * @return true if the UriPath exists, false otherwise
     */
    suspend fun doesUriPathExist(uriPath: UriPath): Boolean

    /**
     * Remove persistent permission for the given uri
     *
     * @param uriPath the [UriPath] to check
     */
    suspend fun removePersistentPermission(uriPath: UriPath)

    /**
     * Checks if the uri has persisted permission
     *
     * @param uri
     * @param writePermission If true write permission will be checked as well, only read permission otherwise
     */
    fun hasPersistedPermission(uri: Uri, writePermission: Boolean): Boolean

    /**
     * Takes persisted permission of the given Uri, this may throw security exception if the permission has not been granted or it's outdated
     */
    fun takePersistablePermission(uri: Uri, writePermission: Boolean)

    /**
     * Get the last modified time of a file [UriPath]
     *
     * @param uriPath [UriPath] to be obtained from
     * @return the last modified time in milliseconds since epoch, or null if the time cannot be get
     */
    @ExperimentalTime
    suspend fun getLastModifiedTime(uriPath: UriPath): Instant?

    /**
     * Get the last modified time of a file [UriPath]
     *
     * @param uriPath [UriPath] to be obtained from
     * @return the last modified time in milliseconds since epoch, or null if the time cannot be get
     */
    @ExperimentalTime
    fun getLastModifiedTimeSync(uriPath: UriPath): Instant?


    /**
     * Get the last modified time of a Document File [UriPath]
     *
     * @param uriPath [UriPath] to be obtained from
     * @return the last modified time in milliseconds since epoch, or null if the time cannot be get
     */
    @ExperimentalTime
    suspend fun getLastModifiedTimeForSyncContentUri(uriPath: UriPath): Instant?

    fun createChildrenFilesSync(
        parentUri: UriPath,
        children: List<String>,
        createIfMissing: Boolean,
        lastAsFolder: Boolean
    ): UriPath?

    /**
     * Checks if there is at least one installed app able to open a file with the given [mimeType].
     *
     * @param mimeType the MIME type of the file to be opened
     * @return true if a suitable app is available, false otherwise
     */
    fun hasSuitableAppToOpenFile(mimeType: String): Boolean

    /**
     * The bytes that can be written under [directory], counting cached data the system would clear
     * to make room, so a write that would succeed is not refused for lack of space.
     */
    fun allocatableBytes(directory: File): Long

    /**
     * Makes [bytes] writable under [directory], asking the system to clear cached data to make
     * room. Writing a file does not clear that data, so space that only counts it is not there
     * when the bytes are written.
     *
     * @return the bytes that can be written under [directory]; less than [bytes] when the system
     * could not make that much room
     */
    fun allocateBytes(directory: File, bytes: Long): Long
}

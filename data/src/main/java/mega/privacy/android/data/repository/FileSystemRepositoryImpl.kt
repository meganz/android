package mega.privacy.android.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.net.toFile
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import mega.privacy.android.data.constant.CacheFolderConstant
import mega.privacy.android.data.extensions.toUri
import mega.privacy.android.data.gateway.CacheGateway
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.FileAttributeGateway
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.mapper.FileContentTypeMapper
import mega.privacy.android.data.mapper.FileTypeInfoMapper
import mega.privacy.android.data.mapper.file.DocumentFileMapper
import mega.privacy.android.data.mapper.getFileTypeInfoForExtension
import mega.privacy.android.data.model.MimeTypeList
import mega.privacy.android.data.repository.files.LocalNodeFileFinder
import mega.privacy.android.data.wrapper.DocumentFileWrapper
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.document.DocumentFolder
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.FileSystemRepository
import timber.log.Timber
import java.io.File
import java.io.FileNotFoundException
import java.net.URI
import java.net.URLConnection
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.ExperimentalTime

/**

 * Default implementation of [FileSystemRepository]
 *
 * @property context
 * @property ioDispatcher
 * @property cacheGateway
 * @property fileTypeInfoMapper
 * @property fileGateway
 * @property fileAttributeGateway
 * @property localNodeFileFinder
 */
@Singleton
internal class FileSystemRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val cacheGateway: CacheGateway,
    private val fileTypeInfoMapper: FileTypeInfoMapper,
    private val fileContentTypeMapper: FileContentTypeMapper,
    private val fileGateway: FileGateway,
    private val deviceGateway: DeviceGateway,
    private val fileAttributeGateway: FileAttributeGateway,
    private val documentFileWrapper: DocumentFileWrapper,
    private val documentFileMapper: DocumentFileMapper,
    private val localNodeFileFinder: LocalNodeFileFinder,
) : FileSystemRepository {

    override val localDCIMFolderPath: String
        get() = fileGateway.localDCIMFolderPath

    override suspend fun getOfflinePath() =
        withContext(ioDispatcher) { fileGateway.getOfflineFilesRootPath() }

    override suspend fun getOfflineBackupsPath() =
        withContext(ioDispatcher) { fileGateway.getOfflineFilesBackupsRootPath() }

    override suspend fun getLocalFile(fileNode: FileNode) = withContext(ioDispatcher) {
        localNodeFileFinder(
            name = fileNode.name,
            size = fileNode.size,
            modificationTime = fileNode.modificationTime,
            fingerprint = fileNode.fingerprint,
        )
    }

    override suspend fun getFileByPath(path: String): File? = withContext(ioDispatcher) {
        fileGateway.getFileByPath(path)
    }

    override suspend fun createTempFile(
        rootPath: String,
        localPath: String,
        destinationPath: String,
    ) = withContext(ioDispatcher) {
        fileGateway.createTempFile(rootPath, localPath, destinationPath)
        destinationPath
    }

    override suspend fun removeGPSCoordinates(filePath: String) = withContext(ioDispatcher) {
        fileGateway.removeGPSCoordinates(filePath)
    }

    override suspend fun getDiskSpaceBytes(path: String) = withContext(ioDispatcher) {
        deviceGateway.getDiskSpaceBytes(path)
    }

    override suspend fun deleteFile(file: File) = withContext(ioDispatcher) {
        fileGateway.deleteFile(file)
    }

    override suspend fun createDirectory(path: String) =
        withContext(ioDispatcher) {
            fileGateway.createDirectory(path)
        }

    override suspend fun deleteCameraUploadsTemporaryRootDirectory() =
        withContext(ioDispatcher + NonCancellable) {
            val cameraUploadsCacheFolder = cacheGateway.getCameraUploadsCacheFolder()
            fileGateway.deleteDirectory(path = "${cameraUploadsCacheFolder?.absolutePath}${File.separator}")
        }

    override suspend fun createCameraUploadsTemporaryRootDirectory() =
        withContext(ioDispatcher) {
            cacheGateway.getCameraUploadsCacheFolder()
        }

    override suspend fun doesFolderExists(folderPath: String) = withContext(ioDispatcher) {
        fileGateway.isFileAvailable(folderPath)
    }

    override suspend fun doesExternalStorageDirectoryExists() = withContext(ioDispatcher) {
        fileGateway.doesExternalStorageDirectoryExists()
    }

    override suspend fun getExternalStorageDirectoryPath(): String = withContext(ioDispatcher) {
        fileGateway.getExternalStorageDirectoryPath()
    }

    override suspend fun doesFileExist(path: String) = withContext(ioDispatcher) {
        File(path).exists()
    }

    override suspend fun readTextFromPath(path: String): String = withContext(ioDispatcher) {
        fileGateway.readTextFromPath(path)
    }

    override fun readLinesFromPathInChunks(
        path: String,
        chunkSizeLines: Int,
        encoding: TextEncoding,
    ): Flow<List<String>> =
        fileGateway.readLinesFromPathInChunks(path, chunkSizeLines, encoding).flowOn(ioDispatcher)

    override suspend fun writeTextToPath(path: String, text: String) = withContext(ioDispatcher) {
        fileGateway.writeTextToPath(path, text)
    }

    override suspend fun writeTextToPath(path: String, text: String, encoding: TextEncoding) =
        withContext(ioDispatcher) {
            fileGateway.writeTextToPath(path, text, encoding)
        }

    override suspend fun saveLargeBundle(key: String, bytes: ByteArray) =
        withContext(ioDispatcher) {
            val file = cacheGateway.getCacheFile(LARGE_BUNDLE_CACHE_FOLDER, key) ?: return@withContext
            fileGateway.writeBytesToPath(file.absolutePath, bytes)
        }

    override suspend fun readLargeBundle(key: String): ByteArray? = withContext(ioDispatcher) {
        val file = cacheGateway.getCacheFile(LARGE_BUNDLE_CACHE_FOLDER, key) ?: return@withContext null
        fileGateway.readBytesFromPath(file.absolutePath)
    }

    override suspend fun deleteLargeBundle(key: String) = withContext(ioDispatcher) {
        val file = cacheGateway.getCacheFile(LARGE_BUNDLE_CACHE_FOLDER, key) ?: return@withContext
        fileGateway.deleteFile(file)
        Unit
    }

    override suspend fun getParent(path: String): String = withContext(ioDispatcher) {
        File(path).parent ?: path
    }

    override fun scanMediaFile(paths: Array<String>, mimeTypes: Array<String>) =
        fileGateway.scanMediaFile(paths, mimeTypes)


    override suspend fun getExternalPathByUri(uriString: String): String? =
        withContext(ioDispatcher) {
            fileGateway.getExternalPathByUri(uriString)
        }

    override suspend fun getAbsolutePathByContentUri(uri: String): String? =
        withContext(ioDispatcher) {
            documentFileWrapper.getAbsolutePathFromContentUri(uri.toUri())
        }

    override suspend fun getGuessContentTypeFromName(localPath: String): String? =
        withContext(ioDispatcher) {
            URLConnection.guessContentTypeFromName(localPath)
        }

    override suspend fun getContentTypeFromContentUri(uriPath: UriPath): String? =
        withContext(ioDispatcher) {
            context.contentResolver.getType(uriPath.toUri())
        }

    override suspend fun getVideoGPSCoordinates(uriPath: UriPath): Pair<Double, Double>? =
        withContext(ioDispatcher) {
            if (uriPath.isPath()) {
                fileAttributeGateway.getVideoGPSCoordinates(uriPath.value)
            } else {
                fileAttributeGateway.getVideoGPSCoordinates(uriPath.toUri(), context)
            }
        }

    override suspend fun getPhotoGPSCoordinates(uriPath: UriPath): Pair<Double, Double>? =
        withContext(ioDispatcher) {
            if (uriPath.isPath()) {
                fileAttributeGateway.getPhotoGPSCoordinates(uriPath.value)
            } else {
                fileGateway.getInputStream(uriPath)?.let { inputStream ->
                    fileAttributeGateway.getPhotoGPSCoordinates(inputStream)
                }
            }
        }

    override suspend fun getAudioMetadata(filePath: String): AudioMetadata =
        withContext(ioDispatcher) { fileAttributeGateway.getAudioMetadata(filePath) }

    override suspend fun getAudioMetadataFromUrl(url: String): AudioMetadata =
        withContext(ioDispatcher) { fileAttributeGateway.getAudioMetadataFromUrl(url) }

    override suspend fun setLastModified(path: String, timestamp: Long) =
        withContext(ioDispatcher) {
            fileGateway.setLastModified(path, timestamp)
        }

    override suspend fun saveTextOnContentUri(uri: String, text: String) =
        withContext(ioDispatcher) {
            fileGateway.saveTextOnContentUri(uri, text)
        }

    override suspend fun getUriForFile(file: File, authority: String): String =
        withContext(ioDispatcher) {
            runCatching { fileGateway.getUriForFile(file, authority).toString() }
                .onFailure {
                    if (it !is IllegalArgumentException) {
                        throw it
                    }
                }.getOrNull() ?: Uri.fromFile(file).toString()
        }

    override suspend fun deleteFolderAndItsFiles(path: String) {
        withContext(ioDispatcher) {
            fileGateway.deleteFolderAndSubFolders(File(path))
        }
    }

    override suspend fun getOfflineFolder(): File =
        withContext(ioDispatcher) { fileGateway.getOfflineFolder() }

    override suspend fun getTotalSize(file: File?): Long =
        withContext(ioDispatcher) { fileGateway.getTotalSize(file) }

    override suspend fun checkFileExistsByUriPath(uriPath: String?): String? =
        withContext(ioDispatcher) {
            try {
                if (uriPath != null && File(URI.create(uriPath).path).exists()) {
                    uriPath
                } else {
                    null
                }
            } catch (e: Exception) {
                Timber.e(e)
                null
            }
        }

    override suspend fun copyFilesToDocumentUri(
        source: File,
        destinationUri: UriPath,
    ) = withContext(ioDispatcher) {
        val uri = destinationUri.value.toUri()
        val destination = documentFileWrapper.fromUri(uri)
            ?: throw FileNotFoundException("Content uri doesn't exist: $destinationUri")

        fileGateway.copyFilesToDocumentFolder(source, destination)
    }

    override suspend fun copyFiles(source: File, destination: File) = withContext(ioDispatcher) {
        fileGateway.copyFileToFolder(source, destination)
    }

    override fun getFileTypeInfoByName(name: String, duration: Int): FileTypeInfo =
        fileTypeInfoMapper(name, duration)

    override fun getFileTypeInfoFromContent(header: ByteArray, duration: Int): FileTypeInfo? =
        fileContentTypeMapper(header)?.let { mimeType ->
            getFileTypeInfoForExtension(mimeType = mimeType, extension = "", duration = duration)
        }

    override suspend fun readFirstBytesFromPath(path: String, length: Int): ByteArray? =
        withContext(ioDispatcher) {
            fileGateway.readFirstBytesFromPath(path, length)
        }

    override fun isNodeOpenableTextFile(node: FileNode) =
        MimeTypeList.typeForName(node.name).isOpenableTextFile(node.size)

    override suspend fun createNewImageUri(fileName: String): String? = withContext(ioDispatcher) {
        fileGateway.createNewImageUri(fileName)?.toString()
    }

    override suspend fun createNewVideoUri(fileName: String): String? = withContext(ioDispatcher) {
        fileGateway.createNewVideoUri(fileName)?.toString()
    }

    override suspend fun isFileUri(uriString: String) = withContext(ioDispatcher) {
        fileGateway.isFileUri(uriString)
    }

    override suspend fun isFilePath(path: String) = withContext(ioDispatcher) {
        fileGateway.isFilePath(path)
    }

    override suspend fun isFolderPath(path: String) = withContext(ioDispatcher) {
        fileGateway.isFolderPath(path)
    }

    override suspend fun isFolderContentUri(uri: String) = withContext(ioDispatcher) {
        fileGateway.isFolderContentUri(uri)
    }

    override suspend fun getFileFromFileUri(uriString: String) = withContext(ioDispatcher) {
        fileGateway.getFileFromUriFile(uriString)
    }

    override suspend fun isContentUri(uriString: String): Boolean = withContext(ioDispatcher) {
        fileGateway.isContentUri(uriString)
    }

    override suspend fun isDocumentUri(uri: UriPath): Boolean = withContext(ioDispatcher) {
        fileGateway.isDocumentUri(uri)
    }

    override suspend fun isExternalStorageContentUri(uriString: String): Boolean =
        withContext(ioDispatcher) {
            fileGateway.isExternalStorageContentUri(uriString)
        }

    override suspend fun getFileNameFromUri(uriString: String): String? =
        withContext(ioDispatcher) {
            fileGateway.getFileNameFromUri(uriString)
        }

    override suspend fun getFileSizeFromUri(uriString: String): Long? =
        withContext(ioDispatcher) {
            fileGateway.getFileSizeFromUri(uriString)
        }

    override suspend fun copyContentUriToFile(sourceUri: UriPath, targetFile: File) {
        withContext(ioDispatcher) {
            fileGateway.copyContentUriToFile(sourceUri, targetFile)
        }
    }

    override suspend fun isRegularFile(uriPath: UriPath): Boolean =
        withContext(ioDispatcher) {
            fileGateway.isRegularFile(uriPath)
        }

    override suspend fun getFileSiblingByUri(uriString: String) =
        withContext(ioDispatcher) {
            val currentFile = uriString.toUri().toFile()
            currentFile.parentFile?.listFiles()?.toList()?.filter {
                it.isFile && it.exists() && it.canRead()
            } ?: listOf(currentFile)
        }

    override suspend fun downscaleImage(original: UriPath, destination: File, maxPixels: Long) {
        fileGateway.downscaleImage(original, destination, maxPixels)
    }

    override suspend fun deleteVoiceClip(name: String): Boolean =
        withContext(ioDispatcher + NonCancellable) {
            cacheGateway.getVoiceClipFile(name)?.let { fileGateway.deleteFile(it) } ?: false
        }

    override suspend fun getFileTypeInfo(file: File) =
        withContext(ioDispatcher) {
            val duration = fileAttributeGateway.getVideoDuration(file.absolutePath)
            fileTypeInfoMapper(file.name, duration?.inWholeSeconds?.toInt() ?: 0)
        }

    override suspend fun getFileTypeInfo(uriPath: UriPath, fileName: String) =
        withContext(ioDispatcher) {
            val duration = fileAttributeGateway.getVideoDuration(uriPath.value)
            fileTypeInfoMapper(fileName, duration?.inWholeSeconds?.toInt() ?: 0)
        }

    override suspend fun deleteFileByUri(uri: String): Boolean = withContext(ioDispatcher) {
        fileGateway.deleteFileByUri(uri.toUri())
    }

    override suspend fun deleteSyncDocumentFileBySyncContentUri(uriPath: UriPath) =
        withContext(ioDispatcher) {
            documentFileWrapper.getDocumentFileForSyncContentUri(uriPath.value).let {
                Timber.d("Deleting document file: $uriPath, uri: ${it?.uri}")
                it?.delete() == true
            }
        }


    override suspend fun getFilesInDocumentFolder(uri: UriPath): DocumentFolder =
        withContext(ioDispatcher) {
            fileGateway.getFilesInDocumentFolder(uri)
        }

    override fun searchFilesInDocumentFolderRecursive(
        folder: UriPath,
        query: String,
    ): Flow<DocumentFolder> = fileGateway.searchFilesInDocumentFolderRecursive(folder, query)
        .flowOn(ioDispatcher)

    override suspend fun copyUri(name: String, source: UriPath, destination: File) =
        withContext(ioDispatcher) {
            fileGateway.copyUriToDocumentFolder(
                name = name,
                source = source.value.toUri(),
                destination = documentFileWrapper.fromFile(destination)
            )
        }

    override suspend fun copyUri(name: String, source: UriPath, destination: UriPath) =
        withContext(ioDispatcher) {
            val uri = destination.value.toUri()
            val destinationUri = documentFileWrapper.fromUri(uri)
                ?: throw FileNotFoundException("Content uri doesn't exist: $destination")

            fileGateway.copyUriToDocumentFolder(
                name = name,
                source = source.value.toUri(),
                destination = destinationUri
            )
        }

    override fun isPathInsecure(path: String): Boolean =
        fileGateway.isPathInsecure(path)

    override suspend fun isUriInAppPrivateStorage(uriPath: UriPath): Boolean =
        withContext(ioDispatcher) {
            fileGateway.isUriInAppPrivateStorage(uriPath.toUri())
        }

    override fun isMalformedPathFromExternalApp(action: String?, path: String): Boolean =
        fileGateway.isMalformedPathFromExternalApp(action, path)

    override suspend fun getDocumentFileName(uri: UriPath): String = withContext(ioDispatcher) {
        val rawUri = uri.value.toUri()
        val document = documentFileWrapper.fromUri(rawUri)
            ?: throw FileNotFoundException("Content uri doesn't exist: $rawUri")

        document.name.orEmpty()
    }

    override suspend fun getDocumentEntities(uris: List<UriPath>): List<DocumentEntity> =
        withContext(ioDispatcher) {
            fileGateway.getDocumentEntities(uris.map { it.value.toUri() })
        }

    override suspend fun getDocumentEntity(uri: UriPath): DocumentEntity? =
        getDocumentEntities(listOf(uri)).firstOrNull()

    override suspend fun getFileFromUri(uri: UriPath): File? = withContext(ioDispatcher) {
        fileGateway.getFileFromUri(uri.value.toUri())?.also {
            Timber.d("getFileFromUri uri: $uri, file path: $it")
        }
    }

    override suspend fun moveScanToUploadFolder(
        originalUriPath: UriPath,
        newFilename: String,
    ): File = withContext(ioDispatcher) {
        val scanUploadFolder = cacheGateway.getCacheFolder(CacheFolderConstant.SCAN_UPLOAD_FOLDER)
        val source = File(originalUriPath.value)
        val folder = File(scanUploadFolder, UUID.randomUUID().toString())
        // An earlier upload can still read a scan that is already in the scan upload folder,
        // so that scan is copied, not moved.
        if (source.startsWith(scanUploadFolder)) {
            fileGateway.copyFileToNewFolder(source, folder, newFilename)
        } else {
            fileGateway.moveFileToNewFolder(source, folder, newFilename)
        }
    }

    override suspend fun canReadUri(stringUri: String) =
        fileGateway.canReadUri(stringUri)

    override suspend fun getFileStorageTypeName(path: String?) = withContext(ioDispatcher) {
        fileGateway.getFileStorageTypeName(path)
    }

    override suspend fun doesUriPathExist(uriPath: UriPath) = withContext(ioDispatcher) {
        fileGateway.doesUriPathExist(uriPath)
    }

    override suspend fun removePersistentPermission(uriPath: UriPath) {
        fileGateway.removePersistentPermission(uriPath)
    }

    override suspend fun hasPersistedPermission(uriPath: UriPath, writePermission: Boolean) =
        withContext(ioDispatcher) {
            fileGateway.hasPersistedPermission(uriPath.toUri(), writePermission)
        }

    override suspend fun takePersistablePermission(uriPath: UriPath, writePermission: Boolean) {
        withContext(ioDispatcher) {
            fileGateway.takePersistablePermission(uriPath.toUri(), writePermission)
        }
    }

    override suspend fun getDocumentFileIfContentUri(uriString: String) =
        withContext(ioDispatcher) {
            documentFileWrapper.getDocumentFile(uriString)
                ?.let { parentDocumentFile ->
                    val childFiles =
                        if (parentDocumentFile.isDirectory) parentDocumentFile.listFiles()
                        else emptyArray()

                    documentFileMapper(
                        file = parentDocumentFile,
                        numFiles = childFiles.count { it.isFile },
                        numFolders = childFiles.count { it.isDirectory },
                    )
                }
        }

    override suspend fun getDocumentFileIfContentUri(uriString: String, fileName: String) =
        withContext(ioDispatcher) {
            documentFileWrapper.getDocumentFile(uriString, fileName)
                ?.let { documentFile ->
                    documentFileMapper(
                        file = documentFile,
                        numFiles = 0,
                        numFolders = 0,
                    )
                }
        }

    @OptIn(ExperimentalTime::class)
    override suspend fun getLastModifiedTime(uriPath: UriPath) = withContext(ioDispatcher) {
        fileGateway.getLastModifiedTime(uriPath)
    }

    @OptIn(ExperimentalTime::class)
    override suspend fun getLastModifiedTimeForSyncContentUri(uriPath: UriPath) =
        withContext(ioDispatcher) {
            fileGateway.getLastModifiedTimeForSyncContentUri(uriPath)
        }


    override suspend fun renameDocumentWithTheSameName(uriPaths: List<UriPath>) =
        withContext(ioDispatcher) {
            uriPaths.forEachIndexed { index, uriPath ->
                val uri = uriPath.value.toUri()
                val fileName = uri.lastPathSegment ?: return@forEachIndexed
                val documentFile =
                    documentFileWrapper.getDocumentFileForSyncContentUri(uriPath.value)
                        ?: return@forEachIndexed
                val counter = index + 1

                val newName = generateNewName(fileName, counter)
                if (!documentFile.renameTo(newName)) {
                    Timber.e("Failed to rename document file: ${documentFile.uri} to $newName")
                }
            }
        }

    override suspend fun hasSuitableAppToOpenFile(mimeType: String): Boolean =
        withContext(ioDispatcher) {
            fileGateway.hasSuitableAppToOpenFile(mimeType)
        }

    private fun generateNewName(fileName: String, counter: Int): String {
        val fileNameWithoutExtension = fileName.substringBeforeLast(".")
        val extension = fileName.substringAfterLast('.', missingDelimiterValue = "")
        val fullExtension = if (extension.isNotEmpty()) {
            ".$extension"
        } else {
            ""
        }
        return "$fileNameWithoutExtension ($counter)$fullExtension"
    }

    private companion object {
        const val LARGE_BUNDLE_CACHE_FOLDER = "large_bundle"
    }
}

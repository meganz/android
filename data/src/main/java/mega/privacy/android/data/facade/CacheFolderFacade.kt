package mega.privacy.android.data.facade

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Process
import android.os.storage.StorageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import mega.privacy.android.data.constant.CacheFolderConstant.CHAT_TEMPORARY_FOLDER
import mega.privacy.android.data.gateway.CacheFolderGateway
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Default implementation of [CacheFolderGateway]
 *
 * @property context [Context]
 * @property fileGateway [FileGateway]
 * @property appScope [CoroutineScope]
 * @property ioDispatcher [CoroutineDispatcher]
 */
internal class CacheFolderFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fileGateway: FileGateway,
    @ApplicationScope private val appScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CacheFolderGateway {

    override fun getCacheFolder(folderName: String): File? =
        runBlocking { getCacheFolderAsync(folderName) }

    override suspend fun getCacheFolderAsync(folderName: String) = withContext(ioDispatcher) {
        val cache =
            if (folderName == CHAT_TEMPORARY_FOLDER) context.filesDir else context.cacheDir
        File(cache, folderName).takeIf { it.exists() || it.mkdir() }
    }

    override fun clearPublicCache() {
        appScope.launch(ioDispatcher) {
            try {
                fileGateway.deleteFolderAndSubFolders(context.externalCacheDir)
            } catch (e: Exception) {
                Timber.e("Exception deleting external cache", e)
            }
        }
    }

    override fun createCacheFolder(name: String) {
        appScope.launch(ioDispatcher) {
            getCacheFolderAsync(name)?.takeIf {
                it.exists()
            }?.let { nonNullFile ->
                Timber.d("${nonNullFile.name} folder created: ${nonNullFile.absolutePath}")
            } ?: run {
                Timber.d("Create $name file failed")
            }
        }
    }

    override fun getCacheFile(folderName: String, fileName: String?): File? {
        return getCacheFolder(folderName)?.takeIf { it.exists() }?.let {
            fileName?.let { nonNullFileName ->
                File(it, nonNullFileName).takeIfInside(it)
            }
        }
    }

    override suspend fun getCacheFileAsync(folderName: String, fileName: String?) =
        getCacheFolderAsync(folderName)?.takeIf { it.exists() }?.let {
            fileName?.let { nonNullFileName ->
                File(it, nonNullFileName).takeIfInside(it)
            }
        }

    /**
     * Returns this file only if its canonical path is inside [folder], because the file name can
     * come from another app and can contain ".." segments or a symbolic link.
     */
    private fun File.takeIfInside(folder: File): File? = runCatching {
        val folderPath = folder.canonicalPath + File.separator
        takeIf { canonicalPath.startsWith(folderPath) }
    }.onFailure {
        Timber.w(it, "Unable to resolve the canonical path of the cache file")
    }.getOrNull()

    override suspend fun getCacheSize(): Long = withContext(ioDispatcher) {
        Timber.d("getCacheSize")
        runCatching {
            context.getSystemService(StorageStatsManager::class.java)
                .queryStatsForUid(StorageManager.UUID_DEFAULT, Process.myUid())
                .cacheBytes
        }.getOrElse { error ->
            Timber.w(error, "Unable to query cache size from StorageStatsManager")
            getCacheSizeFromFiles()
        }
    }

    private suspend fun getCacheSizeFromFiles(): Long {
        val cacheIntDir = context.cacheDir
        val cacheExtDir = context.externalCacheDir
        cacheIntDir?.let {
            Timber.d("Path to check internal: ${it.absolutePath}")
        }
        return fileGateway.getTotalSize(cacheIntDir).plus(fileGateway.getTotalSize(cacheExtDir))
    }

    override suspend fun clearCache() {
        Timber.d("clearCache")
        try {
            fileGateway.deleteFolderAndSubFolders(context.cacheDir)
        } catch (e: IOException) {
            Timber.e("Exception deleting private cache", e)
        }
        clearPublicCache()
    }

    override fun deleteCacheFolderIfEmpty(folderName: String) {
        appScope.launch(ioDispatcher) {
            getCacheFolderAsync(folderName)?.apply {
                if (fileGateway.isFileAvailable(this) && this.list().isNullOrEmpty()) {
                    this.delete()
                }
            }
        }
    }

    override suspend fun buildDefaultDownloadDir(): File = fileGateway.buildDefaultDownloadDir()

    override suspend fun getPreviewDownloadPathForNode(): String =
        (context.externalCacheDir ?: context.cacheDir).path + File.separator

    override suspend fun getPreviewDownloadPathForNode(
        nodeHandle: Long,
        modificationTime: Long,
    ): String {
        val folder = getPreviewFolderForNode(nodeHandle, modificationTime)
        if (!folder.mkdirs() && !folder.isDirectory) {
            throw IOException("Cannot create the preview folder ${folder.path}")
        }
        return folder.path + File.separator
    }

    override suspend fun getPreviewFile(
        nodeHandle: Long,
        fileName: String,
        fileSize: Long,
        lastModifiedDate: Long,
    ): File? {
        val folder = getPreviewFolderForNode(nodeHandle, lastModifiedDate)
        return File(folder, fileName).takeIf {
            it.isDirectlyIn(folder) && it.exists() && it.length() == fileSize &&
                    it.lastModified().milliseconds.inWholeSeconds == lastModifiedDate
        }
    }

    /**
     * A file name with "/" or ".." segments must not point to a file of another node. A path
     * that cannot be resolved is a cache miss, so that the caller downloads the file again.
     */
    private fun File.isDirectlyIn(folder: File): Boolean = try {
        canonicalFile.parentFile == folder.canonicalFile
    } catch (e: IOException) {
        Timber.w(e, "Cannot resolve the preview file path")
        false
    }

    private suspend fun getPreviewFolderForNode(nodeHandle: Long, modificationTime: Long) =
        File(getPreviewDownloadPathForNode(), "${nodeHandle}_$modificationTime")

    override fun isFileInCacheDirectory(file: File): Boolean {
        val cachePaths = context.externalCacheDirs.asSequence()
            // as [CHAT_TEMPORARY_FOLDER] in filesDir is returned by [getCacheFolderAsync] we consider it as a cache folder as well
            .plus(File(context.filesDir, CHAT_TEMPORARY_FOLDER))
            .plus(context.externalCacheDir)
            .plus(context.cacheDir)
            .filterNotNull()
        // Compare canonical paths because `file.absolutePath` can start with one of the `cachePaths`
        // and still point outside it when the file name contains ".." segments, for example
        // "<cacheDir>/../files/hello.txt".
        val filePath = file.canonicalPath
        return cachePaths
            .map { it.canonicalPath.plus(File.separator) }
            .any { filePath.startsWith(it) && filePath.length > it.length }
    }
}

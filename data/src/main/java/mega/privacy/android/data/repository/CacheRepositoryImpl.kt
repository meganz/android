package mega.privacy.android.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.data.constant.CacheFolderConstant
import mega.privacy.android.data.gateway.CacheFolderGateway
import mega.privacy.android.data.gateway.CacheGateway
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CacheRepository
import java.io.File
import javax.inject.Inject

/**
 * Implementation of [CacheRepository]
 */
internal class CacheRepositoryImpl @Inject constructor(
    private val cacheFolderGateway: CacheFolderGateway,
    private val cacheGateway: CacheGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CacheRepository {
    override suspend fun getCacheSize(): Long = withContext(ioDispatcher) {
        cacheFolderGateway.getCacheSize()
    }

    override suspend fun clearCache() = withContext(ioDispatcher) {
        cacheFolderGateway.clearCache()
        cacheGateway.clearPathCache()
    }

    override fun getCacheFile(folderName: String, fileName: String): File? =
        cacheFolderGateway.getCacheFile(folderName, fileName)

    override fun getVoiceClipCacheFile(fileName: String): File? =
        cacheFolderGateway.getCacheFile(CacheFolderConstant.VOICE_CLIP_FOLDER, fileName)

    override suspend fun getCacheFolder(folderName: String): File? = withContext(ioDispatcher) {
        cacheFolderGateway.getCacheFolderAsync(folderName)
    }

    override suspend fun getPreviewFile(
        nodeHandle: Long,
        fileName: String,
        fileSize: Long,
        lastModifiedDate: Long,
    ): File? = withContext(ioDispatcher) {
        cacheFolderGateway.getPreviewFile(nodeHandle, fileName, fileSize, lastModifiedDate)
    }

    override suspend fun getPreviewDownloadPathForNode(): String =
        cacheFolderGateway.getPreviewDownloadPathForNode()

    override suspend fun getPreviewDownloadPathForNode(
        nodeHandle: Long,
        modificationTime: Long,
    ): String = withContext(ioDispatcher) {
        cacheFolderGateway.getPreviewDownloadPathForNode(nodeHandle, modificationTime)
    }

    override suspend fun isFileInCacheDirectory(file: File) = withContext(ioDispatcher) {
        cacheFolderGateway.isFileInCacheDirectory(file)
    }

    override fun getCacheFolderNameForTransfer(isForChat: Boolean) =
        if (isForChat) {
            CacheFolderConstant.CHAT_TEMPORARY_FOLDER
        } else {
            CacheFolderConstant.TEMPORARY_FOLDER
        }
}
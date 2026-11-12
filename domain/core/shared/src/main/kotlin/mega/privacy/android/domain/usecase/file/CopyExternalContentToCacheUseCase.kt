package mega.privacy.android.domain.usecase.file

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CacheRepository
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.environment.GetCurrentTimeInMillisUseCase
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.days

/**
 * Use case to copy content that another app sends to MEGA into the app cache.
 *
 * The read grant that comes with the content uri is temporary: it is removed when the activity
 * that received it finishes. A viewer that runs in another activity, or that reads the file
 * later, must read a copy instead.
 *
 * Each copy is put in its own folder, so that a viewer that is still open keeps its copy when
 * another file is opened, and so that the folder contains only that copy. The viewer deletes its
 * copy with [DeleteExternalContentCopyUseCase] when it closes. Copies that are older than
 * [STALE_COPY_AGE] are deleted here, because a viewer that is killed with its process cannot
 * delete its copy.
 */
class CopyExternalContentToCacheUseCase @Inject constructor(
    private val cacheRepository: CacheRepository,
    private val fileSystemRepository: FileSystemRepository,
    private val getCurrentTimeInMillisUseCase: GetCurrentTimeInMillisUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Invoke
     *
     * @param uriPath the content uri to copy
     * @param fileName the name of the copy
     * @return the copy, or null if the copy cannot be created
     */
    suspend operator fun invoke(uriPath: UriPath, fileName: String): File? {
        val root = cacheRepository.getCacheFolder(EXTERNAL_CONTENT_FOLDER) ?: return null
        deleteStaleCopies(root)
        val folder = cacheRepository.getCacheFolder("$EXTERNAL_CONTENT_FOLDER/${UUID.randomUUID()}")
            ?: return null
        val target = File(folder, fileName.toSafeFileName())
        val copy = try {
            fileSystemRepository.copyContentUriToFile(uriPath, target)
            withContext(ioDispatcher) { target.takeIf { it.exists() } }
        } catch (e: Throwable) {
            // A cancelled or failed copy can leave part of the file. The caller does not get the
            // folder in that case, so the folder must be deleted here.
            withContext(NonCancellable) { deleteFolder(folder) }
            throw e
        }
        if (copy == null) deleteFolder(folder)
        return copy
    }

    // A failure to delete must not hide the result or the original error of the copy.
    private suspend fun deleteFolder(folder: File) {
        runCatching { fileSystemRepository.deleteFolderAndItsFiles(folder.path) }
    }

    private suspend fun deleteStaleCopies(root: File) {
        val oldestKeptTime = getCurrentTimeInMillisUseCase() - STALE_COPY_AGE.inWholeMilliseconds
        withContext(ioDispatcher) {
            root.listFiles().orEmpty().filter { it.lastModified() < oldestKeptTime }
        }.forEach { fileSystemRepository.deleteFolderAndItsFiles(it.path) }
    }

    // The file name comes from another app, so remove any path from it. Otherwise a name such as
    // "../x" can write the copy outside its folder.
    private fun String.toSafeFileName() =
        substringAfterLast('/').substringAfterLast('\\').trim()
            .takeUnless { it.isEmpty() || it == "." || it == ".." }
            ?: DEFAULT_FILE_NAME

    internal companion object {
        /**
         * Cache folder that contains one folder for each copy.
         */
        const val EXTERNAL_CONTENT_FOLDER = "external_content"

        private const val DEFAULT_FILE_NAME = "file"
        private val STALE_COPY_AGE = 1.days
    }
}

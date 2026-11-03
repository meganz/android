package mega.privacy.android.domain.usecase.file

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CacheRepository
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.file.CopyExternalContentToCacheUseCase.Companion.EXTERNAL_CONTENT_FOLDER
import java.io.File
import javax.inject.Inject

/**
 * Use case to delete a copy that [CopyExternalContentToCacheUseCase] created, when the viewer
 * that shows it closes.
 */
class DeleteExternalContentCopyUseCase @Inject constructor(
    private val cacheRepository: CacheRepository,
    private val fileSystemRepository: FileSystemRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Invoke
     *
     * @param copyPath the path of the copy
     */
    suspend operator fun invoke(copyPath: String) {
        val root = cacheRepository.getCacheFolder(EXTERNAL_CONTENT_FOLDER) ?: return
        val folder = File(copyPath).parentFile ?: return
        // Delete only a copy folder, so that a wrong path cannot delete other files.
        val isCopyFolder = withContext(ioDispatcher) {
            folder.parentFile?.canonicalPath == root.canonicalPath
        }
        if (isCopyFolder) fileSystemRepository.deleteFolderAndItsFiles(folder.path)
    }
}

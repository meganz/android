package mega.privacy.android.domain.usecase.transfers

import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.CacheRepository
import mega.privacy.android.domain.usecase.file.GetFileExtensionFromUriPathUseCase
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.days

/**
 * Returns a file in the chat temporary folder to save chat upload modifications to the original file, like media compression or rescale.
 *
 * Each call creates a new sub folder for the returned file, so that each compression writes to its own file
 * and the name of the original file is kept.
 */
class GetCacheFileForChatUploadUseCase @Inject constructor(
    private val cacheRepository: CacheRepository,
    private val getFileExtensionFromUriPathUseCase: GetFileExtensionFromUriPathUseCase,
    private val getFileNameFromStringUriUseCase: GetFileNameFromStringUriUseCase,
) {
    /**
     * Invoke
     *
     * @return a file that does not exist yet, in a new folder that only this call created, or null if not possible
     */
    suspend operator fun invoke(uriPath: UriPath): File? {
        val extension = getFileExtensionFromUriPathUseCase(uriPath)
        val name = if (uriPath.isPath()) {
            File(uriPath.value).name
        } else {
            getFileNameFromStringUriUseCase(uriPath.value)?.let { File(it).name }
        }?.takeUnless { it.isBlank() || it == "." || it == ".." } ?: "tempFile.$extension"
        val chatFolder = cacheRepository.getCacheFolder(
            cacheRepository.getCacheFolderNameForTransfer(true)
        ) ?: return null
        deleteOldEmptyFolders(chatFolder)
        // mkdir returns true only for the call that creates the folder, so no other compression can use it.
        val uniqueFolder = File(chatFolder, UUID.randomUUID().toString())
            .takeIf { it.mkdir() } ?: return null
        return File(uniqueFolder, name)
    }

    /**
     * The SDK deletes the uploaded file but not its folder. File.delete deletes a folder only
     * when it is empty, so a folder that still contains a file to upload is kept.
     */
    private fun deleteOldEmptyFolders(chatFolder: File) {
        val limit = System.currentTimeMillis() - OLD_FOLDER_AGE.inWholeMilliseconds
        chatFolder.listFiles { file -> file.isDirectory && file.lastModified() < limit }
            ?.forEach { it.delete() }
    }

    private companion object {
        val OLD_FOLDER_AGE = 1.days
    }
}

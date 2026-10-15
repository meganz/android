package mega.privacy.android.domain.usecase.file

import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.FileSystemRepository
import javax.inject.Inject

/**
 * Use Case that moves a scan to a new folder with a random name in the scan upload folder and
 * returns the moved File
 *
 * @param fileSystemRepository Repository containing all File handling operations
 */
class MoveScanToUploadFolderUseCase @Inject constructor(
    private val fileSystemRepository: FileSystemRepository,
) {

    /**
     * Invocation function
     *
     * @param originalUriPath The original File's Uri path
     * @param newFilename The File name to use for the moved File
     *
     * @return The moved File
     */
    suspend operator fun invoke(
        originalUriPath: UriPath,
        newFilename: String,
    ) = fileSystemRepository.moveScanToUploadFolder(originalUriPath, newFilename)
}

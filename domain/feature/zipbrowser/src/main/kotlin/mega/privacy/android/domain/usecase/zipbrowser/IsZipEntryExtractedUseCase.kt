package mega.privacy.android.domain.usecase.zipbrowser

import mega.privacy.android.domain.repository.ZipBrowserRepository
import javax.inject.Inject

/**
 * Check if a zip entry is extracted as a file inside the unzip root folder
 */
class IsZipEntryExtractedUseCase @Inject constructor(
    private val zipBrowserRepository: ZipBrowserRepository,
) {

    /**
     * Check if the zip entry is extracted
     *
     * @param unzipRootPath the folder that the zip file is extracted into
     * @param entryPath the path of the entry in the zip file
     * @return true if the file exists inside [unzipRootPath]
     */
    suspend operator fun invoke(unzipRootPath: String, entryPath: String): Boolean =
        zipBrowserRepository.isZipEntryExtracted(unzipRootPath, entryPath)
}

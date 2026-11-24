package mega.privacy.android.domain.usecase.zipbrowser

import mega.privacy.android.domain.repository.ZipBrowserRepository
import javax.inject.Inject

/**
 * Get the folder that the entries of a zip file are extracted into
 */
class GetZipUnzipRootPathUseCase @Inject constructor(
    private val zipBrowserRepository: ZipBrowserRepository,
) {

    /**
     * Get the unzip root path
     *
     * @param zipFullPath the zip file path
     * @return the folder path with a trailing separator
     */
    suspend operator fun invoke(zipFullPath: String): String =
        zipBrowserRepository.getUnzipRootPath(zipFullPath)
}

package mega.privacy.android.domain.usecase.zipbrowser

import mega.privacy.android.domain.repository.ZipArchiveRepository
import javax.inject.Inject

/**
 * Removes the partial local copies of cloud archives. Run on a cold start, because the record of
 * which byte ranges were downloaded did not survive the previous process.
 */
class ClearRemoteZipArchivesUseCase @Inject constructor(
    private val zipArchiveRepository: ZipArchiveRepository,
) {
    suspend operator fun invoke() = zipArchiveRepository.clearRemoteArchives()
}

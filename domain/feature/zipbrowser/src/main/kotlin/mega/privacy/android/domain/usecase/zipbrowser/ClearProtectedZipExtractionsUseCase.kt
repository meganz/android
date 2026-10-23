package mega.privacy.android.domain.usecase.zipbrowser

import mega.privacy.android.domain.repository.ZipArchiveRepository
import javax.inject.Inject

/**
 * Removes the entries decrypted out of password protected archives. Run on a cold start, since the
 * password that unlocked them lived only in the previous process.
 */
class ClearProtectedZipExtractionsUseCase @Inject constructor(
    private val zipArchiveRepository: ZipArchiveRepository,
) {

    suspend operator fun invoke() = zipArchiveRepository.clearProtectedExtractions()
}

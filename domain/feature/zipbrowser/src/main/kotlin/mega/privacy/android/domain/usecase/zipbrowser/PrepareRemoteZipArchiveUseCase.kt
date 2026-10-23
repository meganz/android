package mega.privacy.android.domain.usecase.zipbrowser

import mega.privacy.android.domain.entity.zipbrowser.RemoteZipArchiveSource
import mega.privacy.android.domain.repository.ZipArchiveRepository
import javax.inject.Inject

/**
 * Gets a cloud archive ready to browse without downloading it.
 */
class PrepareRemoteZipArchiveUseCase @Inject constructor(
    private val zipArchiveRepository: ZipArchiveRepository,
) {
    suspend operator fun invoke(source: RemoteZipArchiveSource): String =
        zipArchiveRepository.prepareRemoteArchive(source)
}

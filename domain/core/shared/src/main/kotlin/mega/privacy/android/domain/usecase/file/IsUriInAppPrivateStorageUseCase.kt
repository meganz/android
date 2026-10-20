package mega.privacy.android.domain.usecase.file

import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.FileSystemRepository
import javax.inject.Inject

/**
 * Use case to check if a uri resolves into the app private storage.
 *
 * A uri that another app sends to open must be rejected when this use case returns true,
 * so that the app does not show or upload its own private files.
 */
class IsUriInAppPrivateStorageUseCase @Inject constructor(
    private val fileSystemRepository: FileSystemRepository,
) {
    /**
     * Invoke
     *
     * @param uriPath the uri to check
     * @return true if the uri resolves into the app private storage
     */
    suspend operator fun invoke(uriPath: UriPath): Boolean =
        fileSystemRepository.isUriInAppPrivateStorage(uriPath)
}

package mega.privacy.android.domain.usecase.file

import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.FileSystemRepository
import javax.inject.Inject

/**
 * Use case to take a persisted read permission for a uri
 *
 * @property fileSystemRepository
 */
class TakePersistableReadPermissionUseCase @Inject constructor(
    private val fileSystemRepository: FileSystemRepository,
) {
    /**
     * Take a persisted read permission. Throws a security exception if the uri has no persistable grant.
     *
     * @param uri the uri to take the permission for
     */
    suspend operator fun invoke(uri: UriPath) =
        fileSystemRepository.takePersistablePermission(uri, writePermission = false)
}

package mega.privacy.android.domain.usecase.permisison

import mega.privacy.android.domain.repository.PermissionRepository
import javax.inject.Inject

/**
 * Checks if the app can record audio from the microphone.
 */
class HasRecordAudioPermissionUseCase @Inject constructor(
    private val permissionRepository: PermissionRepository,
) {
    /**
     * Invoke.
     *
     * @return True if the app can record audio from the microphone.
     */
    operator fun invoke(): Boolean = permissionRepository.hasRecordAudioPermission()
}

package mega.privacy.android.domain.usecase.transfers.downloads

import mega.privacy.android.domain.repository.EnvironmentRepository
import mega.privacy.android.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * Use case to get the local folder path where the app saves downloaded files.
 *
 * The logic is the same as the legacy FileUtil.getDownloadLocation(), so that the behavior does not change.
 */
class GetDownloadLocationOrDefaultUseCase @Inject constructor(
    private val environmentRepository: EnvironmentRepository,
    private val settingsRepository: SettingsRepository,
) {
    /**
     * Invoke
     *
     * @return the stored download location below Android 11 if it is not empty and the user
     * does not want to be asked for it, otherwise the default download folder path
     */
    suspend operator fun invoke(): String {
        if (environmentRepository.getDeviceSdkVersionInt() < ANDROID_11) {
            val storedLocation = settingsRepository.getDownloadLocation()
            if (!storedLocation.isNullOrEmpty() && !settingsRepository.isAskForDownloadLocation()) {
                return storedLocation
            }
        }
        return settingsRepository.buildDefaultDownloadDir().absolutePath
    }

    companion object {
        private const val ANDROID_11 = 30
    }
}

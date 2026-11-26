package mega.privacy.android.domain.usecase.login

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.entity.camerauploads.CameraUploadFolderType
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.AlbumRepository
import mega.privacy.android.domain.repository.BannerRepository
import mega.privacy.android.domain.repository.BillingRepository
import mega.privacy.android.domain.repository.CameraUploadsRepository
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.repository.PhotosRepository
import mega.privacy.android.domain.repository.PushesRepository
import mega.privacy.android.domain.repository.SettingsRepository
import mega.privacy.android.domain.repository.TransferRepository
import mega.privacy.android.domain.repository.files.PdfRepository
import mega.privacy.android.domain.repository.security.LoginRepository
import mega.privacy.android.domain.usecase.StopAudioService
import mega.privacy.android.domain.usecase.account.SetSecurityUpgradeInAppUseCase
import mega.privacy.android.domain.usecase.camerauploads.ClearCameraUploadsRecordUseCase
import mega.privacy.android.domain.usecase.psa.ClearPsaUseCase
import javax.inject.Inject

/**
 * Use case for logging out of the MEGA account without invalidating the session.
 */
class LocalLogoutAppUseCase @Inject constructor(
    private val loginRepository: LoginRepository,
    private val accountRepository: AccountRepository,
    private val transferRepository: TransferRepository,
    private val pushesRepository: PushesRepository,
    private val billingRepository: BillingRepository,
    private val cameraUploadsRepository: CameraUploadsRepository,
    private val clearCameraUploadsRecordUseCase: ClearCameraUploadsRecordUseCase,
    private val stopAudioService: StopAudioService,
    private val photosRepository: PhotosRepository,
    private val albumRepository: AlbumRepository,
    private val clearPsaUseCase: ClearPsaUseCase,
    private val settingsRepository: SettingsRepository,
    private val setSecurityUpgradeInAppUseCase: SetSecurityUpgradeInAppUseCase,
    private val bannerRepository: BannerRepository,
    private val pdfRepository: PdfRepository,
    private val clearRestoreDataAndOptInUseCase: ClearRestoreDataAndOptInUseCase,
    private val nodeRepository: NodeRepository,
    private val fileSystemRepository: FileSystemRepository,
) {

    /**
     * Invoke.
     *
     * Every step runs, also when an earlier step fails, so that one failure does not leave the
     * data of the account on the device. After all steps, the first failure is thrown, with the
     * other failures added as suppressed exceptions.
     *
     * For a logout, a pending clean-up is recorded before the first step and removed only when
     * all steps succeed, so that the next start can finish a clean-up that failed or was stopped.
     *
     * @param isAccountSwitch True for an account switch, which keeps the stored credentials until
     * the next account signs in. It also keeps the SDK cache, because the SDK has one cache for
     * each session.
     */
    suspend operator fun invoke(isAccountSwitch: Boolean = false) {
        val failures = mutableListOf<Throwable>()
        suspend fun step(action: suspend () -> Unit) {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Throwable, because the SDK errors (MegaException) are not Exceptions.
                Log.e("A logout clean-up step failed", e)
                failures.add(e)
            }
        }

        if (!isAccountSwitch) step { loginRepository.setLogoutCleanupPending(true) }
        // The offline files are plaintext copies of the account's files, so they are deleted
        // first. If the process stops during the clean-up, these files are then already gone.
        // clearAppDataAndCache and clearAccountPreferences delete them again later.
        step {
            fileSystemRepository.deleteFolderAndItsFiles(fileSystemRepository.getOfflineFolder().path)
        }
        step { nodeRepository.clearOffline() }
        clearRestoreData()
        step { pdfRepository.deleteAllLastPageViewedInPdf() }
        step { bannerRepository.clearCache() }
        // Do not use `StopCameraUploadsUseCase` here. With
        // `CameraUploadsRestartMode.StopAndDisable`, it updates the remote backup state, and that
        // update fails because the SDK is already logged out.
        step { cameraUploadsRepository.stopCameraUploadsAndBackupHeartbeat() }
        step { transferRepository.cancelTransfers() }
        step { transferRepository.deleteAllActiveTransfers() }
        step { transferRepository.resetPauseTransfers() }
        step { accountRepository.resetAccountAuth() }
        step { accountRepository.cancelAllNotifications() }
        step { accountRepository.clearAppDataAndCache(clearSdkCache = !isAccountSwitch) }
        step { accountRepository.clearAccountPreferences(clearCredentials = !isAccountSwitch) }
        step { accountRepository.clearSharedPreferences() }
        step { accountRepository.resetAccountInfo() }
        step { pushesRepository.clearPushToken() }
        step { billingRepository.clearCache() }
        step { albumRepository.clearCache() }
        step { photosRepository.clearCache() }
        step { settingsRepository.resetSetting() }
        step { loginRepository.broadcastLogout() }
        step {
            clearCameraUploadsRecordUseCase(
                listOf(CameraUploadFolderType.Primary, CameraUploadFolderType.Secondary)
            )
        }
        step { stopAudioService() }
        step { clearPsaUseCase() }
        step { setSecurityUpgradeInAppUseCase(false) }

        val firstFailure = failures.firstOrNull()
        if (firstFailure != null) {
            failures.drop(1).forEach { firstFailure.addSuppressed(it) }
            throw firstFailure
        }
        if (!isAccountSwitch) {
            try {
                loginRepository.setLogoutCleanupPending(false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e("Failed to remove the pending logout clean-up", e)
            }
        }
    }

    /**
     * A restore credential or restore material left behind would let a later device restore sign
     * the user back in, and a restore opt-in left behind would apply to the next account. Failing
     * to clear them must not stop the logout.
     */
    private suspend fun clearRestoreData() {
        try {
            clearRestoreDataAndOptInUseCase()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Failed to clear the restore data on logout", e)
        }
    }
}

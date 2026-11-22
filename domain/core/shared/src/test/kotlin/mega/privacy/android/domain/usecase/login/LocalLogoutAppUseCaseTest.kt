package mega.privacy.android.domain.usecase.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.camerauploads.CameraUploadFolderType
import mega.privacy.android.domain.exception.login.RestoreCredentialException
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.AlbumRepository
import mega.privacy.android.domain.repository.BannerRepository
import mega.privacy.android.domain.repository.BillingRepository
import mega.privacy.android.domain.repository.CameraUploadsRepository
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
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LocalLogoutAppUseCaseTest {

    private lateinit var underTest: LocalLogoutAppUseCase

    private val loginRepository = mock<LoginRepository>()
    private val accountRepository = mock<AccountRepository>()
    private val transferRepository = mock<TransferRepository>()
    private val pushesRepository = mock<PushesRepository>()
    private val billingRepository = mock<BillingRepository>()
    private val cameraUploadsRepository = mock<CameraUploadsRepository>()
    private val stopAudioService = mock<StopAudioService>()
    private val photosRepository = mock<PhotosRepository>()
    private val albumRepository = mock<AlbumRepository>()
    private val clearPsaUseCase = mock<ClearPsaUseCase>()
    private val settingsRepository = mock<SettingsRepository>()
    private val clearCameraUploadsRecordUseCase = mock<ClearCameraUploadsRecordUseCase>()
    private val setSecurityUpgradeInAppUseCase = mock<SetSecurityUpgradeInAppUseCase>()
    private val bannerRepository = mock<BannerRepository>()
    private val pdfRepository = mock<PdfRepository>()
    private val clearRestoreDataAndOptInUseCase = mock<ClearRestoreDataAndOptInUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = LocalLogoutAppUseCase(
            loginRepository = loginRepository,
            accountRepository = accountRepository,
            transferRepository = transferRepository,
            pushesRepository = pushesRepository,
            billingRepository = billingRepository,
            photosRepository = photosRepository,
            albumRepository = albumRepository,
            cameraUploadsRepository = cameraUploadsRepository,
            stopAudioService = stopAudioService,
            clearPsaUseCase = clearPsaUseCase,
            settingsRepository = settingsRepository,
            clearCameraUploadsRecordUseCase = clearCameraUploadsRecordUseCase,
            setSecurityUpgradeInAppUseCase = setSecurityUpgradeInAppUseCase,
            bannerRepository = bannerRepository,
            pdfRepository = pdfRepository,
            clearRestoreDataAndOptInUseCase = clearRestoreDataAndOptInUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            loginRepository,
            accountRepository,
            transferRepository,
            pushesRepository,
            billingRepository,
            cameraUploadsRepository,
            stopAudioService,
            clearPsaUseCase,
            clearCameraUploadsRecordUseCase,
            setSecurityUpgradeInAppUseCase,
            bannerRepository,
            pdfRepository,
            clearRestoreDataAndOptInUseCase,
        )
    }

    @Test
    fun `test that all required functionalities are invoked`() = runTest {
        underTest.invoke()

        verify(transferRepository).cancelTransfers()
        verify(transferRepository).deleteAllActiveTransfers()
        verify(transferRepository).resetPauseTransfers()
        verify(accountRepository).resetAccountAuth()
        verify(accountRepository).cancelAllNotifications()
        verify(accountRepository).clearAppDataAndCache()
        verify(accountRepository).clearAccountPreferences()
        verify(accountRepository).clearSharedPreferences()
        verify(accountRepository).resetAccountInfo()
        verify(pushesRepository).clearPushToken()
        verify(billingRepository).clearCache()
        verify(loginRepository).broadcastLogout()
        verify(cameraUploadsRepository).stopCameraUploadsAndBackupHeartbeat()
        verify(stopAudioService).invoke()
        verify(clearPsaUseCase).invoke()
        verify(settingsRepository).resetSetting()
        verify(clearCameraUploadsRecordUseCase)
            .invoke(listOf(CameraUploadFolderType.Primary, CameraUploadFolderType.Secondary))
        verify(setSecurityUpgradeInAppUseCase).invoke(false)
        verify(bannerRepository).clearCache()
        verify(pdfRepository).deleteAllLastPageViewedInPdf()
        verify(clearRestoreDataAndOptInUseCase).invoke()
    }

    @Test
    fun `test that invoke cancels the camera uploads work before it cancels the transfers and clears the preferences`() =
        runTest {
            underTest.invoke()

            inOrder(cameraUploadsRepository, transferRepository, accountRepository) {
                verify(cameraUploadsRepository).stopCameraUploadsAndBackupHeartbeat()
                verify(transferRepository).cancelTransfers()
                verify(accountRepository).clearAccountPreferences()
            }
        }

    @Test
    fun `test that invoke keeps the credentials and the SDK cache for an account switch`() =
        runTest {
            underTest.invoke(isAccountSwitch = true)

            verify(accountRepository).clearAppDataAndCache(clearSdkCache = false)
            verify(accountRepository).clearAccountPreferences(clearCredentials = false)
            verify(accountRepository).clearSharedPreferences()
            verify(transferRepository).cancelTransfers()
        }

    @Test
    fun `test that invoke completes the logout when clearing the restore data and opt-in fails`() =
        runTest {
            whenever(clearRestoreDataAndOptInUseCase()).thenThrow(
                RestoreCredentialException.Failed(RuntimeException("Clear failed"))
            )

            underTest.invoke()

            verify(clearRestoreDataAndOptInUseCase).invoke()
            verify(accountRepository).clearAppDataAndCache()
            verify(loginRepository).broadcastLogout()
            verify(setSecurityUpgradeInAppUseCase).invoke(false)
        }

    @Test
    fun `test that invoke rethrows the cancellation when clearing the restore data and opt-in is cancelled`() =
        runTest {
            val cancellation = CancellationException("Cancelled")
            whenever(clearRestoreDataAndOptInUseCase()).thenThrow(cancellation)

            val result = runCatching { underTest.invoke() }

            assertThat(result.exceptionOrNull()).isSameInstanceAs(cancellation)
        }
}

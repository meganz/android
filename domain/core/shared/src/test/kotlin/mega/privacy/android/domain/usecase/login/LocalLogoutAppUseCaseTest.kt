package mega.privacy.android.domain.usecase.login

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.camerauploads.CameraUploadFolderType
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.login.RestoreCredentialException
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
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.never
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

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
    private val nodeRepository = mock<NodeRepository>()
    private val fileSystemRepository = mock<FileSystemRepository>()

    private val offlineFolder = File("MEGA Offline")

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
            nodeRepository = nodeRepository,
            fileSystemRepository = fileSystemRepository,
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
            settingsRepository,
            albumRepository,
            photosRepository,
            nodeRepository,
            fileSystemRepository,
        )
        runBlocking { stubOfflineFolder() }
    }

    private suspend fun stubOfflineFolder() {
        whenever(fileSystemRepository.getOfflineFolder()).thenReturn(offlineFolder)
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

    @Test
    fun `test that invoke clears the offline files and rows before the other steps`() = runTest {
        underTest.invoke()

        inOrder(fileSystemRepository, nodeRepository, transferRepository, accountRepository) {
            verify(fileSystemRepository).deleteFolderAndItsFiles(offlineFolder.path)
            verify(nodeRepository).clearOffline()
            verify(transferRepository).cancelTransfers()
            verify(accountRepository).clearAppDataAndCache()
        }
    }

    @Test
    fun `test that invoke runs the remaining steps and rethrows the failure when a step fails`() =
        runTest {
            val failure = IllegalStateException("Cancel failed")
            whenever(transferRepository.cancelTransfers()).thenThrow(failure)

            val result = runCatching { underTest.invoke() }

            assertThat(result.exceptionOrNull()).isSameInstanceAs(failure)
            verify(accountRepository).clearAppDataAndCache()
            verify(accountRepository).clearAccountPreferences()
            verify(loginRepository).broadcastLogout()
            verify(setSecurityUpgradeInAppUseCase).invoke(false)
        }

    @Test
    fun `test that invoke runs the remaining steps when a step fails with an SDK error`() =
        runTest {
            val failure = MegaException(errorCode = -11, errorString = "Access denied")
            whenever(nodeRepository.clearOffline()).thenAnswer { throw failure }

            val result = runCatching { underTest.invoke() }

            assertThat(result.exceptionOrNull()).isSameInstanceAs(failure)
            verify(accountRepository).clearAppDataAndCache()
            verify(accountRepository).clearAccountPreferences()
        }

    @Test
    fun `test that invoke clears the other data when clearing the offline files fails`() =
        runTest {
            whenever(fileSystemRepository.deleteFolderAndItsFiles(offlineFolder.path))
                .thenThrow(IllegalStateException("Delete failed"))

            runCatching { underTest.invoke() }

            verify(nodeRepository).clearOffline()
            verify(accountRepository).clearAppDataAndCache()
            verify(accountRepository).clearAccountPreferences()
        }

    @Test
    fun `test that invoke adds the later failures to the first failure`() = runTest {
        val first = IllegalStateException("First")
        val second = IllegalStateException("Second")
        whenever(nodeRepository.clearOffline()).thenThrow(first)
        whenever(accountRepository.resetAccountAuth()).thenThrow(second)

        val result = runCatching { underTest.invoke() }

        assertThat(result.exceptionOrNull()).isSameInstanceAs(first)
        assertThat(first.suppressed.toList()).containsExactly(second)
    }

    @Test
    fun `test that invoke rethrows the cancellation without running the other steps when a step is cancelled`() =
        runTest {
            val cancellation = CancellationException("Cancelled")
            whenever(nodeRepository.clearOffline()).thenThrow(cancellation)

            val result = runCatching { underTest.invoke() }

            assertThat(result.exceptionOrNull()).isSameInstanceAs(cancellation)
            verify(transferRepository, never()).cancelTransfers()
        }

    @Test
    fun `test that invoke sets the logout cleanup pending marker first and clears it when all steps succeed`() =
        runTest {
            underTest.invoke()

            inOrder(loginRepository, fileSystemRepository) {
                verify(loginRepository).setLogoutCleanupPending(true)
                verify(fileSystemRepository).deleteFolderAndItsFiles(offlineFolder.path)
                verify(loginRepository).setLogoutCleanupPending(false)
            }
        }

    @Test
    fun `test that invoke clears the offline files when recording the pending marker fails`() =
        runTest {
            whenever(loginRepository.setLogoutCleanupPending(true))
                .thenThrow(IllegalStateException("Write failed"))

            runCatching { underTest.invoke() }

            verify(fileSystemRepository).deleteFolderAndItsFiles(offlineFolder.path)
            verify(nodeRepository).clearOffline()
            verify(accountRepository).clearAccountPreferences()
        }

    @Test
    fun `test that invoke keeps the logout cleanup pending marker when a step fails`() = runTest {
        whenever(accountRepository.clearAccountPreferences())
            .thenThrow(IllegalStateException("Clear failed"))

        runCatching { underTest.invoke() }

        verify(loginRepository).setLogoutCleanupPending(true)
        verify(loginRepository, never()).setLogoutCleanupPending(false)
    }

    @Test
    fun `test that invoke does not change the logout cleanup pending marker for an account switch`() =
        runTest {
            underTest.invoke(isAccountSwitch = true)

            verify(loginRepository, never()).setLogoutCleanupPending(true)
            verify(loginRepository, never()).setLogoutCleanupPending(false)
        }
}

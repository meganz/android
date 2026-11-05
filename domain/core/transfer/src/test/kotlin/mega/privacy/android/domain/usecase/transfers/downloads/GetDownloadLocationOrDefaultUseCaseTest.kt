package mega.privacy.android.domain.usecase.transfers.downloads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.EnvironmentRepository
import mega.privacy.android.domain.repository.SettingsRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetDownloadLocationOrDefaultUseCaseTest {

    private lateinit var underTest: GetDownloadLocationOrDefaultUseCase

    private val environmentRepository = mock<EnvironmentRepository>()
    private val settingsRepository = mock<SettingsRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetDownloadLocationOrDefaultUseCase(
            environmentRepository = environmentRepository,
            settingsRepository = settingsRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(environmentRepository, settingsRepository)
    }

    @Test
    fun `test that invoke returns default download dir when sdk is Android 11 or higher`() =
        runTest {
            stubDefaultDownloadDir()
            whenever(environmentRepository.getDeviceSdkVersionInt()).thenReturn(ANDROID_11)

            assertThat(underTest()).isEqualTo(DEFAULT_PATH)
            verify(settingsRepository, never()).getDownloadLocation()
        }

    @Test
    fun `test that invoke returns stored location when sdk is lower than Android 11 and ask for download location is false`() =
        runTest {
            stubDefaultDownloadDir()
            whenever(environmentRepository.getDeviceSdkVersionInt()).thenReturn(ANDROID_10)
            whenever(settingsRepository.getDownloadLocation()).thenReturn(STORED_PATH)
            whenever(settingsRepository.isAskForDownloadLocation()).thenReturn(false)

            assertThat(underTest()).isEqualTo(STORED_PATH)
        }

    @Test
    fun `test that invoke returns default download dir when ask for download location is true`() =
        runTest {
            stubDefaultDownloadDir()
            whenever(environmentRepository.getDeviceSdkVersionInt()).thenReturn(ANDROID_10)
            whenever(settingsRepository.getDownloadLocation()).thenReturn(STORED_PATH)
            whenever(settingsRepository.isAskForDownloadLocation()).thenReturn(true)

            assertThat(underTest()).isEqualTo(DEFAULT_PATH)
        }

    @ParameterizedTest(name = "stored location: \"{0}\"")
    @NullAndEmptySource
    fun `test that invoke returns default download dir when stored location is null or empty`(
        storedLocation: String?,
    ) = runTest {
        stubDefaultDownloadDir()
        whenever(environmentRepository.getDeviceSdkVersionInt()).thenReturn(ANDROID_10)
        whenever(settingsRepository.getDownloadLocation()).thenReturn(storedLocation)
        whenever(settingsRepository.isAskForDownloadLocation()).thenReturn(false)

        assertThat(underTest()).isEqualTo(DEFAULT_PATH)
    }

    @Test
    fun `test that invoke does not read ask for download location when stored location is null`() =
        runTest {
            stubDefaultDownloadDir()
            whenever(environmentRepository.getDeviceSdkVersionInt()).thenReturn(ANDROID_10)
            whenever(settingsRepository.getDownloadLocation()).thenReturn(null)

            underTest()

            verify(settingsRepository, never()).isAskForDownloadLocation()
        }

    private suspend fun stubDefaultDownloadDir() {
        whenever(settingsRepository.buildDefaultDownloadDir()).thenReturn(File(DEFAULT_PATH))
    }

    companion object {
        private const val ANDROID_10 = 29
        private const val ANDROID_11 = 30
        private const val DEFAULT_PATH = "/storage/emulated/0/Download/MEGA Downloads"
        private const val STORED_PATH = "/storage/emulated/0/MyDownloads"
    }
}

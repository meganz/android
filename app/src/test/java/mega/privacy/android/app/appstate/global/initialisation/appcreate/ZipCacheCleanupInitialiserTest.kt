package mega.privacy.android.app.appstate.global.initialisation.appcreate

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.zipbrowser.ClearProtectedZipExtractionsUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ClearRemoteZipArchivesUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ClearUnusedZipStagingFoldersUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipCacheCleanupInitialiserTest {

    private val clearProtectedZipExtractionsUseCase = mock<ClearProtectedZipExtractionsUseCase>()
    private val clearRemoteZipArchivesUseCase = mock<ClearRemoteZipArchivesUseCase>()
    private val clearUnusedZipStagingFoldersUseCase = mock<ClearUnusedZipStagingFoldersUseCase>()
    private lateinit var underTest: ZipCacheCleanupInitialiser

    @BeforeAll
    fun setUp() {
        underTest = ZipCacheCleanupInitialiser(
            clearProtectedZipExtractionsUseCase = clearProtectedZipExtractionsUseCase,
            clearRemoteZipArchivesUseCase = clearRemoteZipArchivesUseCase,
            clearUnusedZipStagingFoldersUseCase = clearUnusedZipStagingFoldersUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            clearProtectedZipExtractionsUseCase,
            clearRemoteZipArchivesUseCase,
            clearUnusedZipStagingFoldersUseCase,
        )
    }

    @Test
    fun `test that invoke clears the protected zip extractions`() = runTest {
        underTest()

        verify(clearProtectedZipExtractionsUseCase).invoke()
    }

    @Test
    fun `test that invoke also clears the remote archives`() = runTest {
        underTest()

        verify(clearRemoteZipArchivesUseCase).invoke()
    }

    @Test
    fun `test that invoke clears only the staging folders without files`() = runTest {
        underTest()

        verify(clearUnusedZipStagingFoldersUseCase).invoke(checksQueuedUploads = false)
    }

    @Test
    fun `test that invoke still clears the staging folders when clearing the remote archives fails`() =
        runTest {
            clearRemoteZipArchivesUseCase.stub {
                onBlocking { invoke() } doThrow RuntimeException("boom")
            }

            underTest()

            verify(clearUnusedZipStagingFoldersUseCase).invoke(checksQueuedUploads = false)
        }

    @Test
    fun `test that invoke still clears the remote archives when clearing the protected extractions fails`() =
        runTest {
            clearProtectedZipExtractionsUseCase.stub {
                onBlocking { invoke() } doThrow RuntimeException("boom")
            }

            underTest()

            verify(clearRemoteZipArchivesUseCase).invoke()
        }

    @Test
    fun `test that invoke still clears the protected extractions when clearing the remote archives fails`() =
        runTest {
            clearRemoteZipArchivesUseCase.stub {
                onBlocking { invoke() } doThrow RuntimeException("boom")
            }

            underTest()

            verify(clearProtectedZipExtractionsUseCase).invoke()
        }

    @Test
    fun `test that invoke rethrows a cancellation while clearing the protected extractions`() =
        runTest {
            clearProtectedZipExtractionsUseCase.stub {
                onBlocking { invoke() } doThrow CancellationException("stopped")
            }

            assertThrows<CancellationException> { underTest() }
        }

    @Test
    fun `test that invoke rethrows a cancellation while clearing the remote archives`() =
        runTest {
            clearRemoteZipArchivesUseCase.stub {
                onBlocking { invoke() } doThrow CancellationException("stopped")
            }

            assertThrows<CancellationException> { underTest() }
        }
}

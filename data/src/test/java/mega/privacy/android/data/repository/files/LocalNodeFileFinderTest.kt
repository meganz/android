package mega.privacy.android.data.repository.files

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LocalNodeFileFinderTest {
    private lateinit var underTest: LocalNodeFileFinder

    private val fileGateway = mock<FileGateway>()
    private val megaApiGateway = mock<MegaApiGateway>()

    private val first = File("/storage/emulated/0/Download/$NAME")
    private val second = File("/storage/emulated/0/Documents/$NAME")

    @BeforeAll
    fun setUp() {
        underTest = LocalNodeFileFinder(
            fileGateway = fileGateway,
            megaApiGateway = megaApiGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(fileGateway, megaApiGateway)
    }

    @ParameterizedTest(name = "fingerprint: \"{0}\"")
    @NullAndEmptySource
    fun `test that invoke returns null without a lookup when the node has no fingerprint`(
        fingerprint: String?,
    ) = runTest {
        assertThat(underTest(NAME, SIZE, MODIFICATION_TIME, fingerprint)).isNull()
        verifyNoInteractions(fileGateway, megaApiGateway)
    }

    @Test
    fun `test that invoke returns null when no local file matches the metadata`() = runTest {
        stubCandidates()

        assertThat(underTest(NAME, SIZE, MODIFICATION_TIME, FINGERPRINT)).isNull()
    }

    @Test
    fun `test that invoke returns null when the local file has a different fingerprint`() =
        runTest {
            stubCandidates(first)
            whenever(megaApiGateway.getFingerprint(first.absolutePath)).thenReturn("other")

            assertThat(underTest(NAME, SIZE, MODIFICATION_TIME, FINGERPRINT)).isNull()
        }

    @Test
    fun `test that invoke returns the local file whose fingerprint matches the node`() = runTest {
        stubCandidates(first, second)
        whenever(megaApiGateway.getFingerprint(first.absolutePath)).thenReturn("other")
        whenever(megaApiGateway.getFingerprint(second.absolutePath)).thenReturn(FINGERPRINT)

        assertThat(underTest(NAME, SIZE, MODIFICATION_TIME, FINGERPRINT)).isEqualTo(second)
    }

    @Test
    fun `test that invoke returns null when the fingerprint of the local file cannot be read`() =
        runTest {
            stubCandidates(first)
            whenever(megaApiGateway.getFingerprint(any())).thenReturn(null)

            assertThat(underTest(NAME, SIZE, MODIFICATION_TIME, FINGERPRINT)).isNull()
        }

    private suspend fun stubCandidates(vararg files: File) {
        whenever(fileGateway.getLocalFiles(NAME, SIZE, MODIFICATION_TIME))
            .thenReturn(files.toList())
    }

    private companion object {
        const val NAME = "report.pdf"
        const val SIZE = 1024L
        const val MODIFICATION_TIME = 1767225600L
        const val FINGERPRINT = "node-fingerprint"
    }
}

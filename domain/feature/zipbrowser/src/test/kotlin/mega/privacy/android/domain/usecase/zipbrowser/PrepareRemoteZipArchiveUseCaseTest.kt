package mega.privacy.android.domain.usecase.zipbrowser

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.zipbrowser.RemoteZipArchiveSource
import mega.privacy.android.domain.repository.ZipArchiveRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PrepareRemoteZipArchiveUseCaseTest {

    private val zipArchiveRepository = mock<ZipArchiveRepository>()
    private lateinit var underTest: PrepareRemoteZipArchiveUseCase

    @BeforeAll
    fun setUp() {
        underTest = PrepareRemoteZipArchiveUseCase(zipArchiveRepository = zipArchiveRepository)
    }

    @BeforeEach
    fun resetMocks() = reset(zipArchiveRepository)

    @Test
    fun `test that invoke returns the local path the repository prepared`() = runTest {
        val source = RemoteZipArchiveSource(
            nodeId = NodeId(1),
            isFolderLinkNode = false,
            name = "a.zip",
            size = 10L,
            modificationTime = 20L,
        )
        whenever(zipArchiveRepository.prepareRemoteArchive(source)).thenReturn("/cache/a.zip")

        assertThat(underTest(source)).isEqualTo("/cache/a.zip")
    }
}

package mega.privacy.android.domain.usecase.imagepreview

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.favourites.GetOfflineFileUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByNodeIdUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetOfflineImageResultUseCaseTest {
    private lateinit var underTest: GetOfflineImageResultUseCase

    private val getOfflineNodeInformationByNodeIdUseCase =
        mock<GetOfflineNodeInformationByNodeIdUseCase>()
    private val getOfflineFileUseCase = mock<GetOfflineFileUseCase>()
    private val fileSystemRepository = mock<FileSystemRepository>()
    private val getImageFromFileUseCase = mock<GetImageFromFileUseCase>()

    private val nodeId = NodeId(123L)
    private val offlineInformation = mock<OtherOfflineNodeInformation>()
    private val file = File("/data/user/0/app/files/MEGA Offline/image.jpg")

    @BeforeAll
    fun setUp() {
        underTest = GetOfflineImageResultUseCase(
            getOfflineNodeInformationByNodeIdUseCase = getOfflineNodeInformationByNodeIdUseCase,
            getOfflineFileUseCase = getOfflineFileUseCase,
            fileSystemRepository = fileSystemRepository,
            getImageFromFileUseCase = getImageFromFileUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            getOfflineNodeInformationByNodeIdUseCase,
            getOfflineFileUseCase,
            fileSystemRepository,
            getImageFromFileUseCase,
        )
    }

    @Test
    fun `test that invoke returns the image result of the offline file when the file exists`() =
        runTest {
            val expected = ImageResult(fullSizeUri = file.toURI().toString(), isFullyLoaded = true)
            whenever(getOfflineNodeInformationByNodeIdUseCase(nodeId)).thenReturn(offlineInformation)
            whenever(getOfflineFileUseCase(offlineInformation)).thenReturn(file)
            whenever(fileSystemRepository.doesFileExist(file.path)).thenReturn(true)
            whenever(getImageFromFileUseCase(file)).thenReturn(expected)

            assertThat(underTest(nodeId)).isEqualTo(expected)
        }

    @Test
    fun `test that invoke returns null when the node has no offline information`() = runTest {
        whenever(getOfflineNodeInformationByNodeIdUseCase(nodeId)).thenReturn(null)

        assertThat(underTest(nodeId)).isNull()
        verifyNoInteractions(getOfflineFileUseCase, getImageFromFileUseCase)
    }

    @Test
    fun `test that invoke returns null when the offline file does not exist`() = runTest {
        whenever(getOfflineNodeInformationByNodeIdUseCase(nodeId)).thenReturn(offlineInformation)
        whenever(getOfflineFileUseCase(offlineInformation)).thenReturn(file)
        whenever(fileSystemRepository.doesFileExist(any())).thenReturn(false)

        assertThat(underTest(nodeId)).isNull()
        verifyNoInteractions(getImageFromFileUseCase)
    }
}

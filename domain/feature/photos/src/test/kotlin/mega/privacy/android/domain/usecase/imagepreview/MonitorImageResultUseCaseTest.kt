package mega.privacy.android.domain.usecase.imagepreview

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedImageNode
import mega.privacy.android.domain.usecase.node.AddImageTypeUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorImageResultUseCaseTest {
    private lateinit var underTest: MonitorImageResultUseCase

    private val getOfflineImageResultUseCase = mock<GetOfflineImageResultUseCase>()
    private val addImageTypeUseCase = mock<AddImageTypeUseCase>()
    private val getImageUseCase = mock<GetImageUseCase>()

    private val nodeId = NodeId(123L)
    private val typedNode = mock<TypedImageNode>()
    private val downloadedResult = ImageResult(previewUri = "file:///cache/preview.jpg")
    private val offlineResult =
        ImageResult(fullSizeUri = "file:///offline/image.jpg", isFullyLoaded = true)

    @BeforeAll
    fun setUp() {
        underTest = MonitorImageResultUseCase(
            getOfflineImageResultUseCase = getOfflineImageResultUseCase,
            addImageTypeUseCase = addImageTypeUseCase,
            getImageUseCase = getImageUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getOfflineImageResultUseCase, addImageTypeUseCase, getImageUseCase)
    }

    @Test
    fun `test that invoke emits the offline image when the node is available offline`() =
        runTest {
            val imageNode = imageNode(isAvailableOffline = true)
            whenever(getOfflineImageResultUseCase(nodeId)).thenReturn(offlineResult)

            assertThat(underTest(imageNode).toList()).containsExactly(offlineResult)
            verifyNoInteractions(addImageTypeUseCase, getImageUseCase)
        }

    @Test
    fun `test that invoke downloads the image when the node is not available offline`() =
        runTest {
            val imageNode = imageNode(isAvailableOffline = false)
            stubDownload(imageNode)

            assertThat(underTest(imageNode).toList()).containsExactly(downloadedResult)
            verifyNoInteractions(getOfflineImageResultUseCase)
        }

    @Test
    fun `test that invoke downloads the image when the offline file is not found`() = runTest {
        val imageNode = imageNode(isAvailableOffline = true)
        whenever(getOfflineImageResultUseCase(nodeId)).thenReturn(null)
        stubDownload(imageNode)

        assertThat(underTest(imageNode).toList()).containsExactly(downloadedResult)
    }

    @Test
    fun `test that invoke downloads the image when reading the offline file fails`() = runTest {
        val imageNode = imageNode(isAvailableOffline = true)
        whenever(getOfflineImageResultUseCase(nodeId)).thenThrow(IllegalArgumentException())
        stubDownload(imageNode)

        assertThat(underTest(imageNode).toList()).containsExactly(downloadedResult)
    }

    @Test
    fun `test that invoke passes skipThumbnail to the download`() = runTest {
        val imageNode = imageNode(isAvailableOffline = false)
        stubDownload(imageNode)

        underTest(imageNode, skipThumbnail = true).toList()

        verify(getImageUseCase).invoke(
            node = eq(typedNode),
            fullSize = eq(true),
            highPriority = eq(true),
            skipThumbnail = eq(true),
            resetDownloads = any(),
        )
    }

    private suspend fun stubDownload(imageNode: ImageNode) {
        whenever(addImageTypeUseCase(imageNode)).thenReturn(typedNode)
        whenever(getImageUseCase(any(), any(), any(), any(), any()))
            .thenReturn(flowOf(downloadedResult))
    }

    private fun imageNode(isAvailableOffline: Boolean): ImageNode = mock {
        on { id } doReturn nodeId
        on { this.isAvailableOffline } doReturn isAvailableOffline
    }
}

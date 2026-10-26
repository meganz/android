package mega.privacy.android.core.nodecomponents.sheet.options.loader

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.mapper.ZipFileTypedNodeMapper
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.file.GetFileByPathUseCase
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
class ZipFileNodeOptionsNodeLoaderTest {

    private lateinit var underTest: ZipFileNodeOptionsNodeLoader

    private val cloudNodeOptionsNodeLoader = mock<CloudNodeOptionsNodeLoader>()
    private val getFileByPathUseCase = mock<GetFileByPathUseCase>()
    private val zipFileTypedNodeMapper = mock<ZipFileTypedNodeMapper>()

    private val localFilePath = "/data/app/test.mp4"

    @BeforeAll
    fun setUp() {
        underTest = ZipFileNodeOptionsNodeLoader(
            cloudNodeOptionsNodeLoader = cloudNodeOptionsNodeLoader,
            getFileByPathUseCase = getFileByPathUseCase,
            zipFileTypedNodeMapper = zipFileTypedNodeMapper,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(cloudNodeOptionsNodeLoader, getFileByPathUseCase, zipFileTypedNodeMapper)
    }

    @Test
    fun `test that supportedSourceTypes returns media player zip file`() {
        assertThat(underTest.supportedSourceTypes)
            .containsExactly(NodeSourceType.MEDIA_PLAYER_ZIP_FILE)
    }

    @Test
    fun `test that load returns the cloud node when the cloud loader finds it`() = runTest {
        val request = request(localFilePath)
        val cloudNode = NodeOptionsNode(node = mock<TypedFileNode>(), isOwnedByAnotherUser = false)
        whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(cloudNode)

        assertThat(underTest.load(request)).isEqualTo(cloudNode)
        verifyNoInteractions(getFileByPathUseCase)
    }

    @Test
    fun `test that load returns the zip file node when the cloud loader returns null`() =
        runTest {
            val request = request(localFilePath)
            val file = File(localFilePath)
            val zipNode = ZipFileTypedNode(file)
            whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(null)
            whenever(getFileByPathUseCase(localFilePath)).thenReturn(file)
            whenever(zipFileTypedNodeMapper(file)).thenReturn(zipNode)

            assertThat(underTest.load(request))
                .isEqualTo(NodeOptionsNode(node = zipNode, isOwnedByAnotherUser = false))
        }

    @Test
    fun `test that load returns null without the file lookup when localFilePath is null`() =
        runTest {
            val request = request(localFilePath = null)
            whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(null)

            assertThat(underTest.load(request)).isNull()
            verifyNoInteractions(getFileByPathUseCase)
        }

    @Test
    fun `test that load returns null when getFileByPathUseCase returns null`() = runTest {
        val request = request(localFilePath)
        whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(null)
        whenever(getFileByPathUseCase(localFilePath)).thenReturn(null)

        assertThat(underTest.load(request)).isNull()
        verifyNoInteractions(zipFileTypedNodeMapper)
    }

    @Test
    fun `test that load returns null when getFileByPathUseCase throws`() = runTest {
        val request = request(localFilePath)
        whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(null)
        whenever(getFileByPathUseCase(any())).thenThrow(RuntimeException())

        assertThat(underTest.load(request)).isNull()
        verifyNoInteractions(zipFileTypedNodeMapper)
    }

    private fun request(localFilePath: String?) = NodeOptionsNodeRequest(
        nodeId = NodeId(1L),
        chatId = null,
        msgId = null,
        publicLinkUrl = null,
        localFilePath = localFilePath,
        serializedData = null,
    )
}

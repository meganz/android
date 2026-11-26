package mega.privacy.android.domain.usecase.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.DefaultTypedFileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.repository.CacheRepository
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.usecase.favourites.GetOfflineFileUseCase
import mega.privacy.android.domain.usecase.filenode.IsValidNodeFileUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByNodeIdUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetNodePreviewFileUseCaseTest {
    private val fileSystemRepository: FileSystemRepository = mock()
    private val cacheRepository: CacheRepository = mock()
    private val getOfflineNodeInformationByNodeIdUseCase: GetOfflineNodeInformationByNodeIdUseCase = mock()
    private val getOfflineFileUseCase: GetOfflineFileUseCase = mock()
    private val isValidNodeFileUseCase: IsValidNodeFileUseCase = mock()

    private val underTest = GetNodePreviewFileUseCase(
        fileSystemRepository = fileSystemRepository,
        cacheRepository = cacheRepository,
        getOfflineNodeInformationByNodeIdUseCase = getOfflineNodeInformationByNodeIdUseCase,
        getOfflineFileUseCase = getOfflineFileUseCase,
        isValidNodeFileUseCase = isValidNodeFileUseCase,
    )

    @BeforeEach
    fun resetMocks() {
        reset(
            fileSystemRepository,
            cacheRepository,
            getOfflineNodeInformationByNodeIdUseCase,
            getOfflineFileUseCase,
            isValidNodeFileUseCase,
        )
    }

    @ParameterizedTest(name = "test path for file is expected {0}")
    @MethodSource("provideParams")
    fun `test that file path is same as expected and actual`(
        node: TypedFileNode,
        expected: File,
    ) = runTest {
        if (node.id.longValue == 1234L)
            whenever(fileSystemRepository.getLocalFile(node)).thenReturn(expected)
        else {
            whenever(fileSystemRepository.getLocalFile(node)).thenReturn(null)
        }
        whenever(
            cacheRepository.getPreviewFile(
                node.id.longValue,
                node.name,
                node.size,
                node.modificationTime,
            )
        )
            .thenReturn(expected)
        whenever(isValidNodeFileUseCase(node, expected)).thenReturn(true)
        val actual = underTest(node)
        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that invoke returns null when the cache preview file does not match the node`() =
        runTest {
            val node = mock<DefaultTypedFileNode> {
                whenever(it.id).thenReturn(NodeId(NODE_HANDLE))
                whenever(it.name).thenReturn(NODE_NAME)
                whenever(it.size).thenReturn(NODE_SIZE)
                whenever(it.modificationTime).thenReturn(NODE_MODIFICATION_TIME)
            }
            val preview = File("cached path")
            whenever(fileSystemRepository.getLocalFile(node)).thenReturn(null)
            whenever(
                cacheRepository.getPreviewFile(
                    NODE_HANDLE,
                    NODE_NAME,
                    NODE_SIZE,
                    NODE_MODIFICATION_TIME,
                )
            ).thenReturn(preview)
            whenever(isValidNodeFileUseCase(node, preview)).thenReturn(false)

            assertThat(underTest(node)).isNull()
        }

    @Test
    fun `test that cache preview file is requested with the node handle, size and modification time`() =
        runTest {
            val node = mock<DefaultTypedFileNode> {
                whenever(it.id).thenReturn(NodeId(NODE_HANDLE))
                whenever(it.name).thenReturn(NODE_NAME)
                whenever(it.size).thenReturn(NODE_SIZE)
                whenever(it.modificationTime).thenReturn(NODE_MODIFICATION_TIME)
            }
            whenever(fileSystemRepository.getLocalFile(node)).thenReturn(null)

            underTest(node)

            verify(cacheRepository).getPreviewFile(
                NODE_HANDLE,
                NODE_NAME,
                NODE_SIZE,
                NODE_MODIFICATION_TIME,
            )
        }

    @Test
    fun `test that offline local file is returned when node is available offline`() = runTest {
        val node = mock<DefaultTypedFileNode> {
            whenever(it.isAvailableOffline).thenReturn(true)
            whenever(it.id).thenReturn(NodeId(1234))
        }
        val file = mock<File>()
        val offlineNode = mock<OtherOfflineNodeInformation>()
        whenever(getOfflineNodeInformationByNodeIdUseCase(node.id)).thenReturn(offlineNode)
        whenever(getOfflineFileUseCase(offlineNode)).thenReturn(file)
        val actual = underTest(node)
        assertThat(actual).isEqualTo(file)
    }

    companion object {
        private const val NODE_HANDLE = 5678L
        private const val NODE_NAME = "some name"
        private const val NODE_SIZE = 1024L
        private const val NODE_MODIFICATION_TIME = 1_700_000_000L
    }

    private fun provideParams() = Stream.of(
        Arguments.of(mock<DefaultTypedFileNode> {
            whenever(it.name).thenReturn("some name")
        }, File("cached path")),
        Arguments.of(mock<DefaultTypedFileNode> {
            whenever(it.id).thenReturn(NodeId(1234))
            whenever(it.name).thenReturn("some name")
        }, File("local path")),
    )
}
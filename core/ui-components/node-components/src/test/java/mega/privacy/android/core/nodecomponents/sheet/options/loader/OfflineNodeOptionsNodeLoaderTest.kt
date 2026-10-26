package mega.privacy.android.core.nodecomponents.sheet.options.loader

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.mapper.OfflineTypedNodeMapper
import mega.privacy.android.core.nodecomponents.model.OfflineTypedFileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.usecase.offline.GetOfflineFileInformationByIdUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OfflineNodeOptionsNodeLoaderTest {

    private lateinit var underTest: OfflineNodeOptionsNodeLoader

    private val cloudNodeOptionsNodeLoader = mock<CloudNodeOptionsNodeLoader>()
    private val getOfflineFileInformationByIdUseCase =
        mock<GetOfflineFileInformationByIdUseCase>()
    private val offlineTypedNodeMapper = mock<OfflineTypedNodeMapper>()

    private val nodeId = NodeId(1L)
    private val request = NodeOptionsNodeRequest(
        nodeId = nodeId,
        chatId = null,
        msgId = null,
        publicLinkUrl = null,
        localFilePath = null,
        serializedData = null,
    )

    @BeforeAll
    fun setUp() {
        underTest = OfflineNodeOptionsNodeLoader(
            cloudNodeOptionsNodeLoader = cloudNodeOptionsNodeLoader,
            getOfflineFileInformationByIdUseCase = getOfflineFileInformationByIdUseCase,
            offlineTypedNodeMapper = offlineTypedNodeMapper,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            cloudNodeOptionsNodeLoader,
            getOfflineFileInformationByIdUseCase,
            offlineTypedNodeMapper,
        )
    }

    @Test
    fun `test that supportedSourceTypes returns offline`() {
        assertThat(underTest.supportedSourceTypes).containsExactly(NodeSourceType.OFFLINE)
    }

    @Test
    fun `test that load returns the cloud node when the cloud loader finds it`() = runTest {
        val cloudNode = NodeOptionsNode(node = mock<TypedFileNode>(), isOwnedByAnotherUser = false)
        whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(cloudNode)

        assertThat(underTest.load(request)).isEqualTo(cloudNode)
        verifyNoInteractions(getOfflineFileInformationByIdUseCase)
    }

    @Test
    fun `test that load returns the offline node when the cloud loader returns null`() = runTest {
        val offlineInformation = mock<OfflineFileInformation>()
        val offlineNode = OfflineTypedFileNode(offlineInformation)
        whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(null)
        whenever(getOfflineFileInformationByIdUseCase(nodeId)).thenReturn(offlineInformation)
        whenever(offlineTypedNodeMapper(offlineInformation)).thenReturn(offlineNode)

        assertThat(underTest.load(request))
            .isEqualTo(NodeOptionsNode(node = offlineNode, isOwnedByAnotherUser = false))
    }

    @Test
    fun `test that load returns null when no offline information is found`() = runTest {
        whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(null)
        whenever(getOfflineFileInformationByIdUseCase(nodeId)).thenReturn(null)

        assertThat(underTest.load(request)).isNull()
        verifyNoInteractions(offlineTypedNodeMapper)
    }

    @Test
    fun `test that load returns null when getOfflineFileInformationByIdUseCase throws`() =
        runTest {
            whenever(cloudNodeOptionsNodeLoader.load(request)).thenReturn(null)
            whenever(getOfflineFileInformationByIdUseCase(any(), any()))
                .thenThrow(RuntimeException())

            assertThat(underTest.load(request)).isNull()
            verifyNoInteractions(offlineTypedNodeMapper)
        }
}

package mega.privacy.android.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.FileTypeInfoMapper
import mega.privacy.android.data.mapper.FolderInfoMapper
import mega.privacy.android.data.mapper.FolderLoginStatusMapper
import mega.privacy.android.data.mapper.SortOrderIntMapper
import mega.privacy.android.data.mapper.node.FolderChildInfoMapper
import mega.privacy.android.data.mapper.node.ImageNodeMapper
import mega.privacy.android.data.mapper.node.NodeMapper
import mega.privacy.android.data.mapper.node.TypedNodeMapper
import mega.privacy.android.data.mapper.search.MegaSearchFilterMapper
import mega.privacy.android.data.mapper.search.MegaSearchPageMapper
import mega.privacy.android.domain.entity.FolderInfo
import mega.privacy.android.domain.entity.RawFileTypeInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.folderlink.FolderLoginStatus
import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedImageNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.SynchronisationException
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaCancelToken
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaFolderChildInfo
import nz.mega.sdk.MegaFolderInfo
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaSearchFilter
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.contracts.ExperimentalContracts

@OptIn(ExperimentalCoroutinesApi::class)
@ExperimentalContracts
class FolderLinkRepositoryImplTest {

    private lateinit var underTest: FolderLinkRepositoryImpl
    private val testCoroutineDispatcher = StandardTestDispatcher()
    private val megaApiFolderGateway = mock<MegaApiFolderGateway>()
    private val megaApiGateway: MegaApiGateway = mock()
    private val folderLoginStatusMapper = mock<FolderLoginStatusMapper>()
    private val megaLocalStorageGateway = mock<MegaLocalStorageGateway>()
    private val untypedNode = mock<FolderNode>()
    private val nodeMapper: NodeMapper = mock()
    private val folderInfoMapper: FolderInfoMapper = FolderInfoMapper()
    private val fileTypeInfoMapper: FileTypeInfoMapper = mock()
    private val imageNodeMapper: ImageNodeMapper = mock()
    private val megaSearchFilterMapper = mock<MegaSearchFilterMapper>()
    private val sortOrderIntMapper = SortOrderIntMapper()
    private val cancelTokenProvider = mock<CancelTokenProvider>()
    private val typedNodeMapper = mock<TypedNodeMapper>()
    private val megaSearchPageMapper = mock<MegaSearchPageMapper> {
        on { invoke(any(), any()) } doReturn mock()
    }
    private val folderChildInfoMapper = FolderChildInfoMapper()

    @Before
    fun setup() {
        Dispatchers.setMain(testCoroutineDispatcher)
        underTest =
            FolderLinkRepositoryImpl(
                megaApiFolderGateway = megaApiFolderGateway,
                megaApiGateway = megaApiGateway,
                folderLoginStatusMapper = folderLoginStatusMapper,
                megaLocalStorageGateway = megaLocalStorageGateway,
                nodeMapper = nodeMapper,
                typedNodeMapper = typedNodeMapper,
                megaNodePaging = MegaNodePaging(megaSearchPageMapper),
                folderChildInfoMapper = folderChildInfoMapper,
                folderInfoMapper = folderInfoMapper,
                fileTypeInfoMapper = fileTypeInfoMapper,
                imageNodeMapper = imageNodeMapper,
                megaSearchFilterMapper = megaSearchFilterMapper,
                sortOrderIntMapper = sortOrderIntMapper,
                cancelTokenProvider = cancelTokenProvider,
                ioDispatcher = UnconfinedTestDispatcher()
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `test that status is returned correctly`() = runTest {
        val folderLink = "test"
        val megaError = mock<MegaError> { on { errorCode }.thenReturn(MegaError.API_OK) }
        val expectedResult = FolderLoginStatus.SUCCESS

        whenever(folderLoginStatusMapper(megaError)).thenReturn(expectedResult)

        whenever(megaApiFolderGateway.loginToFolder(any(), any())).thenAnswer {
            ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                megaError
            )
        }

        assertThat(underTest.loginToFolder(folderLink)).isEqualTo(expectedResult)
    }

    @Test
    fun `test that on getting null megaNode SynchronisationException is thrown`() = runTest {
        val nodeId = NodeId(123)
        whenever(megaApiFolderGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(null)

        Assert.assertThrows(SynchronisationException::class.java) {
            runBlocking { underTest.getParentNode(nodeId) }
        }
    }

    @Test
    fun `test that on getting null parentNode SynchronisationException is thrown`() = runTest {
        val nodeId = NodeId(123)
        val megaNode = mock<MegaNode>()
        whenever(megaApiFolderGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
        whenever(megaApiFolderGateway.getParentNode(megaNode)).thenReturn(null)

        Assert.assertThrows(SynchronisationException::class.java) {
            runBlocking { underTest.getParentNode(nodeId) }
        }
    }

    @Test
    fun `test that valid untyped node is returned`() = runTest {
        val nodeId = NodeId(123)
        val megaNode = mock<MegaNode>()
        val parentNode = mock<MegaNode>()
        whenever(megaApiFolderGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
        whenever(megaApiFolderGateway.getParentNode(megaNode)).thenReturn(parentNode)
        whenever(nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull())).thenReturn(untypedNode)

        assertThat(underTest.getParentNode(nodeId)).isEqualTo(untypedNode)
    }

    @Test
    fun `test that on getting null folderLinkNode SynchronisationException is thrown`() = runTest {
        val base64Handle = "123"
        val handle = 1234L
        whenever(megaApiGateway.base64ToHandle(base64Handle)).thenReturn(handle)
        whenever(megaApiFolderGateway.getMegaNodeByHandle(handle)).thenReturn(null)

        Assert.assertThrows(SynchronisationException::class.java) {
            runBlocking { underTest.getFolderLinkNode(base64Handle) }
        }
    }

    @Test
    fun `test that valid folderLinkNode is returned`() = runTest {
        val base64Handle = "123"
        val handle = 1234L
        val megaNode = mock<MegaNode>()
        whenever(megaApiGateway.base64ToHandle(base64Handle)).thenReturn(handle)
        whenever(megaApiFolderGateway.getMegaNodeByHandle(handle)).thenReturn(megaNode)
        whenever(nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull())).thenReturn(untypedNode)

        assertThat(underTest.getFolderLinkNode(base64Handle)).isEqualTo(untypedNode)
    }

    @Test
    fun `test that valid folder info of public link is returned`() = runTest {
        val expectedResult = FolderInfo(
            id = NodeId(123L),
            currentSize = 1000L,
            numVersions = 1,
            numFiles = 2,
            numFolders = 3,
            versionsSize = 4,
            folderName = "folder_name",
        )

        val mockMegaFolderInfo = mock<MegaFolderInfo> {
            on { numFolders }.thenReturn(expectedResult.numFolders)
            on { numVersions }.thenReturn(expectedResult.numVersions)
            on { currentSize }.thenReturn(expectedResult.currentSize)
            on { numFiles }.thenReturn(expectedResult.numFiles)
            on { versionsSize }.thenReturn(expectedResult.versionsSize)
        }

        val mockMegaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_OK)
        }

        val mockMegaRequest = mock<MegaRequest> {
            on { megaFolderInfo }.thenReturn(mockMegaFolderInfo)
            on { text }.thenReturn(expectedResult.folderName)
            on { nodeHandle }.thenReturn(123L)
        }

        whenever(megaApiFolderGateway.getPublicLinkInformation(any(), any())).thenAnswer {
            ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mockMegaRequest,
                mockMegaError
            )
        }

        val folderLink = "folder_link"
        assertThat(underTest.getPublicLinkInformation(folderLink)).isEqualTo(expectedResult)
    }

    @Test
    fun `test that exception is thrown when failure to get folder info of public link`() = runTest {
        val mockMegaError = mock<MegaError> {
            on { errorCode }.thenReturn(MegaError.API_ENOENT)
        }

        whenever(megaApiFolderGateway.getPublicLinkInformation(any(), any())).thenAnswer {
            ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                mockMegaError
            )
        }

        assertThrows<MegaException> {
            val folderLink = "folder_link"
            underTest.getPublicLinkInformation(folderLink)
        }
    }

    @Test
    fun `test that correct node from gateway is returned when getChildNode is invoked`() = runTest {
        val megaNode = mock<MegaNode>()
        val id = 1L
        whenever(megaApiFolderGateway.getMegaNodeByHandle(id)).thenReturn(megaNode)
        whenever(megaApiFolderGateway.authorizeNode(megaNode)).thenReturn(megaNode)
        whenever(nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull())).thenReturn(untypedNode)
        val actual = underTest.getChildNode(NodeId(id))
        assertThat(actual).isEqualTo(untypedNode)
    }

    @Test
    fun `test that node is authorized when getChildNode is invoked`() = runTest {
        val megaNode = mock<MegaNode>()
        val id = 1L
        whenever(megaApiFolderGateway.getMegaNodeByHandle(id)).thenReturn(megaNode)
        whenever(megaApiFolderGateway.authorizeNode(megaNode)).thenReturn(megaNode)
        whenever(nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull())).thenReturn(untypedNode)
        underTest.getChildNode(NodeId(id))
        verify(megaApiFolderGateway).authorizeNode(megaNode)
    }

    @Test
    fun `test that node is mapped with correct parameters when getChildNode is invoked`() =
        runTest {
            val megaNode = mock<MegaNode>()
            val id = 1L
            whenever(megaApiFolderGateway.getMegaNodeByHandle(id)).thenReturn(megaNode)
            whenever(megaApiFolderGateway.authorizeNode(megaNode)).thenReturn(megaNode)
            whenever(nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull())).thenReturn(untypedNode)
            underTest.getChildNode(NodeId(id))
            verify(nodeMapper).invoke(
                megaNode,
                fromFolderLink = true,
                requireSerializedData = false,
                offline = null,
                syncedNodeIds = null
            )
        }

    @Test
    fun `test that untyped nodes from gateway are returned when getNodeChildren is invoked`() =
        runTest {
            val megaNode = mock<MegaNode> {
                on { handle }.thenReturn(1L)
            }
            val expectedOrder = MegaApiJava.ORDER_NONE
            val token = mock<MegaCancelToken>()
            val filter = mock<MegaSearchFilter>()
            whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
            whenever(megaSearchFilterMapper(NodeId(megaNode.handle))).thenReturn(filter)
            val child = mock<MegaNode>()
            megaApiFolderGateway.stub {
                on { getChildren(filter, expectedOrder, token) }.thenReturn(listOf(child))
            }
            whenever(nodeMapper(child, fromFolderLink = true, requireSerializedData = false, offline = null, syncedNodeIds = null)).thenReturn(untypedNode)
            val id = 1L
            val order = SortOrder.ORDER_NONE
            whenever(megaApiFolderGateway.authorizeNode(megaNode)).thenReturn(megaNode)
            val actual = underTest.getNodeChildren(id, order)
            assertThat(actual).containsExactly(untypedNode)
        }

    @Test
    fun `test that getTypedChildrenPage asks the folder link api for one row more than the page limit`() =
        runTest {
            stubChildrenPage(sdkNodes = emptyList())

            underTest.getTypedChildrenPage(
                parentId = NodeId(1L),
                order = SortOrder.ORDER_NONE,
                page = PageRequest(offset = 80, limit = 40),
            )

            verify(megaSearchPageMapper).invoke(offset = 80L, limit = 41L)
        }

    @Test
    fun `test that getTypedChildrenPage reports more rows when the folder link api returns more than the page limit`() =
        runTest {
            val typedNode = mock<TypedNode>()
            stubChildrenPage(sdkNodes = listOf(mock(), mock()), typedNode = typedNode)

            val actual = underTest.getTypedChildrenPage(
                parentId = NodeId(1L),
                order = SortOrder.ORDER_NONE,
                page = PageRequest(offset = 5, limit = 1),
            )

            assertThat(actual.nodes).containsExactly(typedNode)
            assertThat(actual.hasMore).isTrue()
            assertThat(actual.nextOffset).isEqualTo(6)
        }

    @Test
    fun `test that getTypedChildrenPage maps the rows as folder link nodes`() = runTest {
        stubChildrenPage(sdkNodes = listOf(mock()))

        underTest.getTypedChildrenPage(
            parentId = NodeId(1L),
            order = SortOrder.ORDER_NONE,
            page = PageRequest(offset = 0, limit = 20),
        )

        verify(typedNodeMapper).invoke(
            megaNodes = any(),
            folderTypeData = anyOrNull(),
            offlineItems = anyOrNull(),
            fromFolderLink = eq(true),
        )
    }

    @Test
    fun `test that getTypedChildrenPage passes a cancel token of its own to the sdk`() = runTest {
        val callToken = mock<MegaCancelToken>()
        stubChildrenPage(sdkNodes = emptyList(), callToken = callToken)

        underTest.getTypedChildrenPage(
            parentId = NodeId(1L),
            order = SortOrder.ORDER_NONE,
            page = PageRequest(offset = 0, limit = 20),
        )

        verify(megaApiFolderGateway).getChildren(
            filter = anyOrNull(),
            order = any(),
            megaCancelToken = eq(callToken),
            megaSearchPage = any(),
        )
    }

    @Test
    fun `test that getFolderChildInfo returns the counts of the folder with the media count when asked`() =
        runTest {
            val node = mock<MegaNode>()
            val info = mock<MegaFolderChildInfo> {
                on { error } doReturn MegaError.API_OK
                on { totalNum } doReturn 10
                on { numFiles } doReturn 7
                on { numFolders } doReturn 3
                on { getNumByMimeType(MegaApiJava.FILE_TYPE_ALL_VISUAL_MEDIA) } doReturn 2
            }
            whenever(megaApiFolderGateway.getMegaNodeByHandle(1L)).thenReturn(node)
            whenever(megaApiFolderGateway.getFolderDirectChildInfo(node, true)).thenReturn(info)

            val actual = underTest.getFolderChildInfo(NodeId(1L), includeMediaCount = true)

            assertThat(actual).isEqualTo(
                FolderChildInfo(total = 10, files = 7, folders = 3, mediaFiles = 2)
            )
        }

    @Test
    fun `test that getFolderChildInfo returns null when the folder is not in the folder link`() =
        runTest {
            whenever(megaApiFolderGateway.getMegaNodeByHandle(1L)).thenReturn(null)

            val actual = underTest.getFolderChildInfo(NodeId(1L), includeMediaCount = false)

            assertThat(actual).isNull()
            verify(megaApiFolderGateway, never()).getFolderDirectChildInfo(any(), any())
        }

    private suspend fun stubChildrenPage(
        sdkNodes: List<MegaNode>,
        typedNode: TypedNode = mock(),
        callToken: MegaCancelToken = mock(),
    ) {
        cancelTokenProvider.stubCallToken(callToken)
        whenever(megaSearchFilterMapper(parentHandle = NodeId(1L))).thenReturn(mock())
        whenever(
            megaApiFolderGateway.getChildren(
                filter = anyOrNull(),
                order = any(),
                megaCancelToken = any(),
                megaSearchPage = any(),
            )
        ).thenReturn(sdkNodes)
        whenever(
            typedNodeMapper(
                megaNodes = any(),
                folderTypeData = anyOrNull(),
                offlineItems = anyOrNull(),
                fromFolderLink = any(),
            )
        ).thenAnswer { invocation ->
            @Suppress("UNCHECKED_CAST")
            (invocation.arguments.first() as List<MegaNode>).map { typedNode }
        }
    }

    @Test
    fun `test that image nodes are returned when getFolderLinkImageNodes is invoked`() =
        runTest {
            val megaNode = mock<MegaNode> {
                on { handle }.thenReturn(1L)
            }
            val expectedOrder = MegaApiJava.ORDER_NONE
            val token = mock<MegaCancelToken>()
            val filter = mock<MegaSearchFilter>()
            val imageNode = mock<TypedImageNode>()
            whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
            whenever(megaSearchFilterMapper(NodeId(megaNode.handle))).thenReturn(filter)

            val child = mock<MegaNode>() {
                on { name }.thenReturn("name")
                on { duration }.thenReturn(0)
            }
            megaApiFolderGateway.stub {
                on { getChildren(filter, expectedOrder, token) }.thenReturn(listOf(child))
                on { authorizeNode(child.handle) }.thenReturn(child)
            }
            whenever(
                fileTypeInfoMapper(
                    child.name,
                    child.duration
                )
            ).thenReturn(mock<RawFileTypeInfo>())
            whenever(nodeMapper(child, fromFolderLink = true, requireSerializedData = false, offline = null, syncedNodeIds = null)).thenReturn(untypedNode)
            whenever(imageNodeMapper(any(), any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(imageNode)
            val id = 1L
            val order = 0
            val actual = underTest.getFolderLinkImageNodes(id, order)
            assertThat(actual).containsExactly(imageNode)

            verify(megaApiFolderGateway).authorizeNode(child.handle)
        }
}
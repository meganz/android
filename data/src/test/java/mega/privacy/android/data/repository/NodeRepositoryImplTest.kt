package mega.privacy.android.data.repository

import android.content.Context
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.data.constant.SortOrderSource
import mega.privacy.android.data.gateway.CacheGateway
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.MegaLocalStorageGateway
import mega.privacy.android.data.gateway.WorkManagerGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.data.gateway.api.StreamingGateway
import mega.privacy.android.data.listener.OptionalMegaRequestListenerInterface
import mega.privacy.android.data.mapper.ChatFilesFolderUserAttributeMapper
import mega.privacy.android.data.mapper.FileTypeInfoMapper
import mega.privacy.android.data.mapper.MegaExceptionMapper
import mega.privacy.android.data.mapper.NodeUpdateMapper
import mega.privacy.android.data.mapper.OfflineInformationMapper
import mega.privacy.android.data.mapper.OfflineNodeInformationMapper
import mega.privacy.android.data.mapper.SortOrderIntMapper
import mega.privacy.android.data.mapper.StringListMapper
import mega.privacy.android.data.mapper.node.FileNodeMapper
import mega.privacy.android.data.mapper.node.FolderChildInfoMapper
import mega.privacy.android.data.mapper.node.FolderTypeMapper
import mega.privacy.android.data.mapper.node.MegaNodeMapper
import mega.privacy.android.data.mapper.node.NodeListMapper
import mega.privacy.android.data.mapper.node.NodeMapper
import mega.privacy.android.data.mapper.node.NodePathMapper
import mega.privacy.android.data.mapper.node.NodeShareKeyResultMapper
import mega.privacy.android.data.mapper.node.OfflineAvailabilityMapper
import mega.privacy.android.data.mapper.node.TypedNodeMapper
import mega.privacy.android.data.mapper.node.label.NodeLabelIntMapper
import mega.privacy.android.data.mapper.node.label.NodeLabelMapper
import mega.privacy.android.data.mapper.search.MegaSearchFilterMapper
import mega.privacy.android.data.mapper.search.MegaSearchPageMapper
import mega.privacy.android.data.mapper.shares.AccessPermissionIntMapper
import mega.privacy.android.data.mapper.shares.AccessPermissionMapper
import mega.privacy.android.data.mapper.shares.ShareDataMapper
import mega.privacy.android.data.model.GlobalUpdate
import mega.privacy.android.data.model.node.DefaultFileNode
import mega.privacy.android.domain.entity.FolderTreeInfo
import mega.privacy.android.domain.entity.FolderType
import mega.privacy.android.domain.entity.FolderTypeData
import mega.privacy.android.domain.entity.NodeLabel
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.ShareData
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeInfo
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedImageNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFolder
import mega.privacy.android.domain.entity.offline.OfflineFolderInfo
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.entity.search.SensitivityFilterOption
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.exception.node.ForeignNodeException
import mega.privacy.android.domain.exception.node.NodeDoesNotExistsException
import mega.privacy.android.domain.repository.NodeRepository
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaCancelToken
import nz.mega.sdk.MegaChatMessage
import nz.mega.sdk.MegaChatRoom
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaFolderChildInfo
import nz.mega.sdk.MegaFolderInfo
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaNodeList
import nz.mega.sdk.MegaRequest
import nz.mega.sdk.MegaRequestListenerInterface
import nz.mega.sdk.MegaSearchFilter
import nz.mega.sdk.MegaSearchPage
import nz.mega.sdk.MegaShare
import nz.mega.sdk.MegaShare.ACCESS_READ
import nz.mega.sdk.MegaShare.ACCESS_READWRITE
import nz.mega.sdk.MegaStringList
import nz.mega.sdk.MegaSync
import nz.mega.sdk.MegaSyncList
import nz.mega.sdk.MegaUser
import nz.mega.sdk.ownedCopy
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.concurrent.atomic.AtomicLong
import java.util.stream.Stream
import kotlin.test.Ignore

/**
 * Test class for [NodeRepositoryImpl]
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class NodeRepositoryImplTest {

    private lateinit var underTest: NodeRepository

    private val context = mock<Context>()
    private val megaApiGateway = mock<MegaApiGateway>()
    private val megaApiFolderGateway = mock<MegaApiFolderGateway>()
    private val megaChatApiGateway = mock<MegaChatApiGateway>()
    private val megaLocalStorageGateway = mock<MegaLocalStorageGateway>()
    private val shareDataMapper = mock<ShareDataMapper>()
    private val megaExceptionMapper = mock<MegaExceptionMapper>()
    private val sortOrderIntMapper = mock<SortOrderIntMapper>()
    private val cacheGateway = mock<CacheGateway>()
    private val fileTypeInfoMapper = mock<FileTypeInfoMapper>()
    private val offlineNodeInformationMapper = mock<OfflineNodeInformationMapper>()
    private val offlineInformationMapper = mock<OfflineInformationMapper>()
    private val fileGateway = mock<FileGateway>()
    private val chatFilesFolderUserAttributeMapper = mock<ChatFilesFolderUserAttributeMapper>()
    private val streamingGateway = mock<StreamingGateway>()
    private val nodeUpdateMapper = mock<NodeUpdateMapper>()
    private val folderNode = mock<TypedFolderNode>()
    private val publicLinkFolder = mock<PublicLinkFolder>()
    private val accessPermissionMapper = mock<AccessPermissionMapper>()
    private val accessPermissionIntMapper: AccessPermissionIntMapper = AccessPermissionIntMapper()
    private val nodeShareKeyResultMapper = mock<NodeShareKeyResultMapper>()
    private val megaLocalRoomGateway: MegaLocalRoomGateway = mock()
    private val offlineAvailabilityMapper: OfflineAvailabilityMapper = mock()
    private val megaNodeMapper = mock<MegaNodeMapper>()
    private val cancelTokenProvider = mock<CancelTokenProvider>()
    private val megaSearchFilterMapper = mock<MegaSearchFilterMapper>()
    private val megaSearchPageMapper = mock<MegaSearchPageMapper>()
    private val stringListMapper = mock<StringListMapper>()
    private val workManagerGateway = mock<WorkManagerGateway>()
    private val nodeLabelMapper = mock<NodeLabelMapper>()
    private val typedNodeMapper = mock<TypedNodeMapper>()
    private val folderTypeMapper = mock<FolderTypeMapper>()

    private val fileNodeMapper = mock<FileNodeMapper>()
    private val nodeMapper = mock<NodeMapper>()
    private val folderChildInfoMapper = mock<FolderChildInfoMapper>()

    private val nodeListMapper = mock<NodeListMapper>()
    private val nodePathMapper = mock<NodePathMapper>()

    val offline: Offline = mock()
    private val tag = "tag"
    private val nodeLabelIntMapper = NodeLabelIntMapper()
    private val testCaller = "testCaller"

    @BeforeAll
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        underTest = NodeRepositoryImpl(
            context = context,
            megaApiGateway = megaApiGateway,
            megaApiFolderGateway = megaApiFolderGateway,
            megaChatApiGateway = megaChatApiGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
            defaultDispatcher = UnconfinedTestDispatcher(),
            megaLocalStorageGateway = megaLocalStorageGateway,
            shareDataMapper = shareDataMapper,
            megaExceptionMapper = megaExceptionMapper,
            sortOrderIntMapper = sortOrderIntMapper,
            nodeMapper = nodeMapper,
            folderChildInfoMapper = folderChildInfoMapper,
            nodeListMapper = nodeListMapper,
            fileNodeMapper = fileNodeMapper,
            fileTypeInfoMapper = fileTypeInfoMapper,
            offlineNodeInformationMapper = offlineNodeInformationMapper,
            offlineInformationMapper = offlineInformationMapper,
            fileGateway = fileGateway,
            chatFilesFolderUserAttributeMapper = chatFilesFolderUserAttributeMapper,
            streamingGateway = streamingGateway,
            nodeUpdateMapper = nodeUpdateMapper,
            accessPermissionMapper = accessPermissionMapper,
            nodeShareKeyResultMapper = nodeShareKeyResultMapper,
            accessPermissionIntMapper = accessPermissionIntMapper,
            megaLocalRoomGateway = megaLocalRoomGateway,
            megaNodeMapper = megaNodeMapper,
            nodeLabelIntMapper = nodeLabelIntMapper,
            cancelTokenProvider = cancelTokenProvider,
            megaSearchFilterMapper = megaSearchFilterMapper,
            megaNodePaging = MegaNodePaging(megaSearchPageMapper),
            workManagerGateway = workManagerGateway,
            stringListMapper = stringListMapper,
            nodeLabelMapper = nodeLabelMapper,
            typedNodeMapper = typedNodeMapper,
            folderTypeMapper = folderTypeMapper,
            nodePathMapper = nodePathMapper,
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
    }

    @AfterAll
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            megaApiGateway,
            folderChildInfoMapper,
            megaApiFolderGateway,
            megaChatApiGateway,
            megaLocalStorageGateway,
            shareDataMapper,
            megaExceptionMapper,
            sortOrderIntMapper,
            fileTypeInfoMapper,
            offlineNodeInformationMapper,
            offlineInformationMapper,
            fileGateway,
            chatFilesFolderUserAttributeMapper,
            streamingGateway,
            nodeUpdateMapper,
            accessPermissionMapper,
            nodeShareKeyResultMapper,
            accessPermissionMapper,
            megaLocalStorageGateway,
            megaNodeMapper,
            workManagerGateway,
            nodePathMapper,
            folderTypeMapper,
            megaSearchPageMapper,
            megaLocalRoomGateway,
        )
    }

    @Test
    fun `test that base64ToHandle returns properly`() =
        runTest {
            val base64 = "a base 64 value"
            val expectedHandle = 1234L
            whenever(megaApiGateway.base64ToHandle(base64)).thenReturn(expectedHandle)
            assertThat(underTest.convertBase64ToHandle(base64)).isEqualTo(expectedHandle)
        }

    @Test
    fun `test that handleToBase64 returns properly`() =
        runTest {
            val handle = 1234L
            val expectedBase64 = "a base 64 value"
            whenever(megaApiGateway.handleToBase64(handle)).thenReturn(expectedBase64)
            assertThat(underTest.convertHandleToBase64(handle)).isEqualTo(expectedBase64)
        }

    @Test
    fun `test getFolderVersionInfo queries megaApiGateway`() =
        runTest {
            mockFolderInfoResponse()
            underTest.getFolderTreeInfo(folderNode)
            verify(megaApiGateway).getFolderInfo(any(), any())
            verifyNoInteractions(megaApiFolderGateway)
        }

    @Test
    fun `test getFolderVersionInfo is returning correct info from megaApiGateway`() =
        runTest {
            mockFolderInfoResponse()
            val result = underTest.getFolderTreeInfo(folderNode)
            assertThat(result).isEqualTo(folderInfo)
        }

    @Test
    fun `test getFolderVersionInfo queries megaApiFolderGateway when the node is a PublicLinkFolder`() =
        runTest {
            mockPublicLinkFolderInfoResponse()
            underTest.getFolderTreeInfo(publicLinkFolder)
            verify(megaApiFolderGateway).getFolderInfo(any(), any())
            verifyNoInteractions(megaApiGateway)
        }

    @Test
    fun `test getFolderVersionInfo is returning correct info from megaApiFolderGateway when the node is a PublicLinkFolder`() =
        runTest {
            mockPublicLinkFolderInfoResponse()
            val result = underTest.getFolderTreeInfo(publicLinkFolder)
            assertThat(result).isEqualTo(folderInfo)
        }

    @Test
    fun `test access is fetched from mega api gateway`() = runTest {
        val node = mock<MegaNode>()
        whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(node)
        whenever(megaApiGateway.getAccess(node)).thenReturn(ACCESS_READ)
        whenever(accessPermissionMapper.invoke(ACCESS_READ)).thenReturn(AccessPermission.READ)
        underTest.getNodeAccessPermission(nodeId)
        verify(megaApiGateway).getAccess(node)
    }

    @Test
    fun `test that doesChildExistByName returns true when gateway getChildNode returns a node`() =
        runTest {
            val name = "child"
            val parent = mock<MegaNode>()
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(parent)
            whenever(megaApiGateway.getChildNode(parent, name)).thenReturn(mock())

            val actual = underTest.doesChildExistByName(nodeId, name)

            assertThat(actual).isTrue()
        }

    @Test
    fun `test that doesChildExistByName returns false when gateway getChildNode returns null`() =
        runTest {
            val name = "child"
            val parent = mock<MegaNode>()
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(parent)
            whenever(megaApiGateway.getChildNode(parent, name)).thenReturn(null)

            val actual = underTest.doesChildExistByName(nodeId, name)

            assertThat(actual).isFalse()
        }

    @Test
    fun `test when stopSharingNode is called then api gateway stopSharingNode is called with the proper node`() =
        runTest {
            val megaNode = mock<MegaNode>()
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            underTest.stopSharingNode(nodeId)
            verify(megaApiGateway).stopSharingNode(megaNode)
        }

    @Ignore
    @Test
    fun `test when setShareAccess is called then nodeShareKeyResultMapper is called with the meganode returned by megaApiGateway`() =
        runTest {
            val megaNode = mock<MegaNode>()
            val email = "example@example.com"
            val mapperResultBlock = mock<(suspend (AccessPermission, String) -> Unit)>()
            whenever(nodeShareKeyResultMapper.invoke(megaNode)).thenReturn(mapperResultBlock)
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)

            underTest.setShareAccess(nodeId, AccessPermission.READ, email)
            verify(mapperResultBlock).invoke(AccessPermission.READ, email)
        }

    @Test
    fun `test when createShareKey is called then api gateway openShareDialog is called and the result of the mapper returned`() =
        runTest {
            val megaNode = mock<MegaNode>()
            val expected = mock<(suspend (AccessPermission, String) -> Unit)>()
            whenever(folderNode.id).thenReturn(nodeId)
            whenever(nodeShareKeyResultMapper.invoke(megaNode)).thenReturn(expected)
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            whenever(megaApiGateway.openShareDialog(any(), any())).thenAnswer {
                ((it.arguments[1]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = mock {
                        on { errorCode }.thenReturn(
                            MegaError.API_OK
                        )
                    },
                )
            }

            val actual = underTest.createShareKey(folderNode)
            verify(megaApiGateway).openShareDialog(eq(megaNode), any())
            assertThat(actual).isEqualTo(expected)
        }

    @Test
    fun `test when getInShare called with valid email node list is returned`() = runTest {
        val testEmail = "test@mega.io"
        val user = mock<MegaUser> {
            on { email }.thenReturn(testEmail)
        }
        val megaNode = mockMegaNodeForConversion()
        val nodeList = listOf(megaNode)
        val typedNode = mock<TypedImageNode>()
        val expected = listOf(typedNode)

        whenever(offlineAvailabilityMapper(megaNode, offline)).thenReturn(true)
        whenever(megaApiGateway.getContact(testEmail)).thenReturn(user)
        whenever(megaApiGateway.getInShares(user)).thenReturn(nodeList)
        whenever(nodeMapper(megaNode = megaNode, offline = null)) doReturn typedNode

        assertThat(underTest.getInShares(testEmail)).isEqualTo(expected)
    }

    @Test
    fun `test that when getMegaNodeByHandle returns null then getNodeOutgoingShares returns an empty list`() =
        runTest {
            whenever(megaApiGateway.getMegaNodeByHandle(NODE_HANDLE)).thenReturn(null)
            val actual = underTest.getNodeOutgoingShares(nodeId)
            assertThat(actual).isEmpty()
        }

    @Test
    fun `test that when getMegaNodeByHandle returns a node and getOutShares returns an empty list then getNodeOutgoingShares returns an empty list`() =
        runTest {
            val node: MegaNode = mock()
            whenever(megaApiGateway.getMegaNodeByHandle(NODE_HANDLE)).thenReturn(node)
            whenever(megaApiGateway.getOutShares(node)).thenReturn(emptyList())
            val actual = underTest.getNodeOutgoingShares(nodeId)
            assertThat(actual).isEmpty()
        }

    @Test
    fun `test that when getMegaNodeByHandle returns a node and getOutShares returns a list of shares then getNodeOutgoingShares returns the mapped list`() =
        runTest {
            val node: MegaNode = mock()
            val megaShare: MegaShare = mock()
            val share: ShareData = mock()
            whenever(megaApiGateway.getMegaNodeByHandle(NODE_HANDLE)).thenReturn(node)
            whenever(megaApiGateway.getOutShares(node)).thenReturn(listOf(megaShare))
            whenever(shareDataMapper(megaShare)).thenReturn(share)
            val actual = underTest.getNodeOutgoingShares(nodeId)
            assertThat(actual).containsExactly(share)
        }

    @Test
    fun `test that getFolderType returns the type from folderTypeMapper`() = runTest {
        val folderTypeData = FolderTypeData(
            primarySyncHandle = null,
            secondarySyncHandle = null,
            chatFilesFolderId = null,
            backupFolderId = null,
            backupFolderPath = null,
            syncedNodeIds = emptySet(),
        )
        whenever(folderTypeMapper(folderNode, folderTypeData))
            .thenReturn(FolderType.ChatFilesFolder)

        val actual = underTest.getFolderType(folderNode, folderTypeData)

        assertThat(actual).isEqualTo(FolderType.ChatFilesFolder)
    }

    @Test
    fun `test that getNodePathById returns an empty node path if getNodePathByHandle returns null`() =
        runTest {
            whenever(megaApiGateway.getMegaNodeByHandle(any())).thenReturn(null)
            val nodePath = underTest.getNodePathById(NodeId(123456))
            assertThat(nodePath).isEmpty()
            verify(megaApiGateway, times(0)).getNodePath(any())
        }

    @ParameterizedTest(name = "when getNodePath returns {0}, then getNodePathById returns {1}")
    @MethodSource("mockGetNodePathById")
    fun `test that getNodePathById returns the correct node path`(
        nodePath: String?,
        expectedNodePath: String,
    ) = runTest {
        val nodeHandle = 123456L
        megaApiGateway.stub {
            on { getNodePathByHandle(nodeHandle) }.thenReturn(nodePath)
        }
        val actualNodePath = underTest.getNodePathById(NodeId(nodeHandle))
        assertThat(actualNodePath).isEqualTo(expectedNodePath)
    }

    private fun mockGetNodePathById() = Stream.of(
        Arguments.of(null, ""),
        Arguments.of("", ""),
        Arguments.of("test/path", "test/path")
    )

    @Test
    fun `test that getUnverifiedIncomingShares calls api gateway getUnverifiedIncomingShares with mapped sort order`() =
        runTest {
            val sortOrder = SortOrder.ORDER_NONE
            whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
            whenever(megaApiGateway.getUnverifiedIncomingShares(any())).thenReturn(listOf(mock()))

            underTest.getUnverifiedIncomingShares(sortOrder)

            verify(megaApiGateway).getUnverifiedIncomingShares(sortOrderIntMapper(sortOrder))
        }

    @Test
    fun `test that getUnverifiedIncomingShares returns mapped result from api gateway`() =
        runTest {
            val sortOrder = SortOrder.ORDER_NONE
            whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
            val megaShare1 = mock<MegaShare>()
            val megaShare2 = mock<MegaShare>()
            val megaShares = listOf(megaShare1, megaShare2)
            whenever(megaApiGateway.getUnverifiedIncomingShares(any())).thenReturn(megaShares)
            val share1 = mock<ShareData>()
            val share2 = mock<ShareData>()
            whenever(shareDataMapper(megaShare1)).thenReturn(share1)
            whenever(shareDataMapper(megaShare2)).thenReturn(share2)

            val expected = listOf(share1, share2)
            val actual = underTest.getUnverifiedIncomingShares(sortOrder)

            assertThat(actual).isEqualTo(expected)
        }

    @Test
    fun `test that getUnverifiedOutgoingShares calls api gateway getOutgoingSharesNode`() =
        runTest {
            val sortOrder = SortOrder.ORDER_NONE
            whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
            whenever(megaApiGateway.getOutgoingSharesNode(any())).thenReturn(listOf(mock()))

            underTest.getUnverifiedOutgoingShares(sortOrder)

            verify(megaApiGateway).getOutgoingSharesNode(sortOrderIntMapper(sortOrder))
        }

    @Test
    fun `test that getUnverifiedOutgoingShares returns mapped result from api gateway with filtered result`() =
        runTest {
            val sortOrder = SortOrder.ORDER_NONE
            whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
            val megaShare1 = mock<MegaShare> {
                on { isVerified }.thenReturn(true)
            }
            val megaShare2 = mock<MegaShare> {
                on { isVerified }.thenReturn(false)
            }
            val megaShares = listOf(megaShare1, megaShare2)
            whenever(megaApiGateway.getOutgoingSharesNode(any())).thenReturn(megaShares)
            val share1 = mock<ShareData>()
            val share2 = mock<ShareData>()
            whenever(shareDataMapper(megaShare1)).thenReturn(share1)
            whenever(shareDataMapper(megaShare2)).thenReturn(share2)

            val expected = listOf(share2)
            val actual = underTest.getUnverifiedOutgoingShares(sortOrder)

            assertThat(actual).isEqualTo(expected)
        }

    @Test
    fun `test that getAllOutgoingShares returns correctly mapped result from api gateway`() =
        runTest {
            val sortOrder = SortOrder.ORDER_NONE
            val sortOrderInt = 0
            whenever(
                sortOrderIntMapper(
                    eq(sortOrder),
                    eq(SortOrderSource.OutgoingShares)
                )
            ).thenReturn(sortOrderInt)

            val megaShare1 = mock<MegaShare> {
                on { isVerified } doReturn false
                on { nodeHandle } doReturn 1
                on { user } doReturn "user1"
            }
            val megaShare2 = mock<MegaShare> {
                on { isVerified } doReturn true
                on { nodeHandle } doReturn 2
                on { user } doReturn "user2"
            }
            val megaShare3 = mock<MegaShare> {
                on { isVerified } doReturn true
                on { nodeHandle } doReturn 3
                on { user } doReturn "user3"
            }
            val megaShare4 = mock<MegaShare> {
                on { isVerified } doReturn true
                on { nodeHandle } doReturn 2
                on { user } doReturn null
            }
            val megaShare5 = mock<MegaShare> {
                on { isVerified } doReturn true
                on { nodeHandle } doReturn 2
                on { user } doReturn "user4"
            }

            val megaShares = listOf(megaShare1, megaShare2, megaShare3, megaShare4, megaShare5)

            whenever(megaApiGateway.getInvalidHandle()).thenReturn(-1L)
            whenever(megaApiGateway.getMegaNodeByHandle(any())).thenReturn(mock())
            whenever(megaApiGateway.getOutgoingSharesNode(sortOrderInt)).thenReturn(megaShares)

            val share1 = mock<ShareData>()
            val share2 = mock<ShareData>()
            val share3 = mock<ShareData>()
            whenever(shareDataMapper(megaShare1, 0)).thenReturn(share1)
            whenever(shareDataMapper(megaShare2, 2)).thenReturn(share2)
            whenever(shareDataMapper(megaShare3, 1)).thenReturn(share3)

            val expected = listOf(share1, share2, share3)
            val actual = underTest.getAllOutgoingShares(sortOrder)

            assertThat(actual).isEqualTo(expected)
        }

    @Test
    fun `test that getAllIncomingShares returns correctly mapped result from api gateway`() =
        runTest {
            val sortOrder = SortOrder.ORDER_NONE
            val sortOrderInt = 0
            whenever(sortOrderIntMapper(sortOrder)).thenReturn(sortOrderInt)

            val megaShare1 = mock<MegaShare> {
                on { isVerified } doReturn false
                on { nodeHandle } doReturn 1
                on { user } doReturn "user1"
            }
            val megaShare2 = mock<MegaShare> {
                on { isVerified } doReturn false
                on { nodeHandle } doReturn 2
                on { user } doReturn null
            }
            val megaShare3 = mock<MegaShare> {
                on { isVerified } doReturn true
                on { nodeHandle } doReturn 3
                on { user } doReturn "user3"
            }

            whenever(megaApiGateway.getInvalidHandle()).thenReturn(-1L)
            whenever(megaApiGateway.getMegaNodeByHandle(any())).thenReturn(mock())
            whenever(megaApiGateway.getUnverifiedIncomingShares(sortOrderInt)).thenReturn(
                listOf(megaShare1, megaShare2)
            )
            whenever(megaApiGateway.getVerifiedIncomingShares(sortOrderInt)).thenReturn(
                listOf(megaShare3)
            )

            val share1 = mock<ShareData>()
            val share3 = mock<ShareData>()
            whenever(shareDataMapper(megaShare1, 0)).thenReturn(share1)
            whenever(shareDataMapper(megaShare3, 1)).thenReturn(share3)

            val expected = listOf(share1, share3)
            val actual = underTest.getAllIncomingShares(sortOrder)

            assertThat(actual).isEqualTo(expected)
        }

    @Test
    fun `test that getContactIncomingSharesSortedByOrder returns empty list when contact is not found`() =
        runTest {
            val email = "contact@mega.co.nz"
            whenever(megaApiGateway.getContact(email)).thenReturn(null)

            val actual = underTest.getContactIncomingSharesSortedByOrder(
                email = email,
                order = SortOrder.ORDER_NONE,
            )

            assertThat(actual).isEmpty()
        }

    @Test
    fun `test that getContactIncomingSharesSortedByOrder maps each in share with its own access and the contact verification state`() =
        runTest {
            val email = "contact@mega.co.nz"
            val sortOrderInt = 5
            val user = mock<MegaUser>()
            val node1 = mock<MegaNode>()
            val node2 = mock<MegaNode>()
            val share1 = mock<ShareData>()
            val share2 = mock<ShareData>()
            whenever(sortOrderIntMapper(SortOrder.ORDER_SIZE_ASC)).thenReturn(sortOrderInt)
            whenever(megaApiGateway.getContact(email)).thenReturn(user)
            whenever(megaApiGateway.areCredentialsVerified(user)).thenReturn(true)
            whenever(megaApiGateway.getInShares(user, sortOrderInt))
                .thenReturn(listOf(node1, node2))
            whenever(megaApiGateway.getAccess(node1)).thenReturn(ACCESS_READ)
            whenever(megaApiGateway.getAccess(node2)).thenReturn(ACCESS_READWRITE)
            whenever(shareDataMapper(email, node1, ACCESS_READ, true)).thenReturn(share1)
            whenever(shareDataMapper(email, node2, ACCESS_READWRITE, true)).thenReturn(share2)

            val actual = underTest.getContactIncomingSharesSortedByOrder(
                email = email,
                order = SortOrder.ORDER_SIZE_ASC,
            )

            assertThat(actual).containsExactly(share1, share2).inOrder()
            verify(megaApiGateway).getInShares(user, sortOrderInt)
        }

    @Test
    fun `test that getContactIncomingSharesSortedByOrder maps in shares as unverified when the contact credentials are not verified`() =
        runTest {
            val email = "contact@mega.co.nz"
            val sortOrderInt = 0
            val user = mock<MegaUser>()
            val node = mock<MegaNode>()
            val share = mock<ShareData>()
            whenever(sortOrderIntMapper(SortOrder.ORDER_NONE)).thenReturn(sortOrderInt)
            whenever(megaApiGateway.getContact(email)).thenReturn(user)
            whenever(megaApiGateway.areCredentialsVerified(user)).thenReturn(false)
            whenever(megaApiGateway.getInShares(user, sortOrderInt)).thenReturn(listOf(node))
            whenever(megaApiGateway.getAccess(node)).thenReturn(ACCESS_READ)
            whenever(shareDataMapper(email, node, ACCESS_READ, false)).thenReturn(share)

            val actual = underTest.getContactIncomingSharesSortedByOrder(
                email = email,
                order = SortOrder.ORDER_NONE,
            )

            assertThat(actual).containsExactly(share)
        }

    @Test
    fun `test that saveOfflineNodeInformation calls api gateway saveOfflineNodeInformation with the mapped data and correct parent id`() =
        runTest {
            val parentOfflineInfoId = 2L
            val offlineNodeInformation = mock<OtherOfflineNodeInformation>()
            val mapped = mock<Offline>()

            whenever(
                offlineInformationMapper(
                    offlineNodeInformation,
                    parentOfflineInfoId.toInt(),
                    true,
                )
            ).thenReturn(mapped)

            underTest.saveOfflineNodeInformation(
                offlineNodeInformation,
                parentOfflineInfoId,
                isOfflineRoot = true,
            )

            verify(megaLocalRoomGateway).saveOfflineInformation(mapped)
        }


    @Test
    fun `test that throw IllegalArgumentException when call moveNode and can not find node by handle`() =
        runTest {
            val node = NodeId(1L)
            val destinationNode = NodeId(2L)
            whenever(megaApiGateway.getMegaNodeByHandle(any())).thenReturn(null)
            try {
                underTest.moveNode(node, destinationNode, null)
            } catch (e: Exception) {
                assertThat(e).isInstanceOf(IllegalArgumentException::class.java)
            }
        }

    @Test
    fun `test that move node success when call to SDK successfully`() = runTest {
        val node = NodeId(1L)
        val destinationNode = NodeId(2L)
        val megaNode = mock<MegaNode>()
        val destinationMegaNode = mock<MegaNode>()
        whenever(megaApiGateway.getMegaNodeByHandle(node.longValue)).thenReturn(megaNode)
        whenever(megaApiGateway.getMegaNodeByHandle(destinationNode.longValue)).thenReturn(
            destinationMegaNode
        )
        whenever(megaApiGateway.moveNode(any(), any(), anyOrNull(), any())).thenAnswer {
            ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock {
                    on { nodeHandle }.thenReturn(node.longValue)
                },
                error = mock {
                    on { errorCode }.thenReturn(
                        MegaError.API_OK
                    )
                },
            )
        }

        assertThat(underTest.moveNode(node, destinationNode, null)).isEqualTo(node)
    }

    @Test
    fun `test that move node throw ForeignNodeException when call to SDK returns API_EOVERQUOTA`() =
        runTest {
            val node = NodeId(1L)
            val destinationNode = NodeId(2L)
            val megaNode = mock<MegaNode>()
            val destinationMegaNode = mock<MegaNode> {
                on { handle }.thenReturn(destinationNode.longValue)
            }
            whenever(megaApiGateway.getMegaNodeByHandle(node.longValue)).thenReturn(megaNode)
            whenever(megaApiGateway.getMegaNodeByHandle(destinationNode.longValue)).thenReturn(
                destinationMegaNode
            )
            whenever(megaApiGateway.moveNode(any(), any(), anyOrNull(), any())).thenAnswer {
                ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock {
                        on { nodeHandle }.thenReturn(node.longValue)
                    },
                    error = mock {
                        on { errorCode }.thenReturn(
                            MegaError.API_EOVERQUOTA
                        )
                    },
                )
            }
            whenever(megaApiGateway.isForeignNode(destinationNode.longValue)).thenReturn(true)

            try {
                underTest.moveNode(node, destinationNode, null)
            } catch (e: Exception) {
                assertThat(e).isInstanceOf(ForeignNodeException::class.java)
            }
        }

    @Test
    fun `test that restoreNodeVersion throws NodeDoesNotExistsException when the version is not found`() =
        runTest {
            whenever(megaApiGateway.getMegaNodeByHandle(any())).thenReturn(null)

            assertThrows<NodeDoesNotExistsException> {
                underTest.restoreNodeVersion(NodeId(1L))
            }
        }

    @Test
    fun `test that restoreNodeVersion restores the version when the SDK returns API_OK`() =
        runTest {
            val version = mock<MegaNode>()
            whenever(megaApiGateway.getMegaNodeByHandle(1L)).thenReturn(version)
            stubRestoreVersion(MegaError.API_OK)

            underTest.restoreNodeVersion(NodeId(1L))

            verify(megaApiGateway).restoreVersion(eq(version), any())
        }

    @Test
    fun `test that restoreNodeVersion throws MegaException when the SDK returns an error`() =
        runTest {
            whenever(megaApiGateway.getMegaNodeByHandle(1L)).thenReturn(mock())
            stubRestoreVersion(MegaError.API_EACCESS)

            assertThrows<MegaException> {
                underTest.restoreNodeVersion(NodeId(1L))
            }
        }

    private fun stubRestoreVersion(errorCode: Int) {
        whenever(megaApiGateway.restoreVersion(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                mock(),
                mock(),
                mock { on { this.errorCode }.thenReturn(errorCode) },
            )
        }
    }

    @Test
    fun `test that copy node returns the copied node id when the SDK returns API_OK`() = runTest {
        val node = NodeId(1L)
        val destination = NodeId(2L)
        val copiedNode = NodeId(3L)
        stubCopyNode(node, destination, MegaError.API_OK, copiedNode.longValue)

        assertThat(underTest.copyNode(node, destination, null)).isEqualTo(copiedNode)
    }

    @ParameterizedTest(name = "when the SDK returns {0} and the target is foreign: {1}")
    @MethodSource("provideCopyNodeErrors")
    fun `test that copy node throws the exception matching the SDK error and the target ownership`(
        errorCode: Int,
        isForeignTarget: Boolean,
        expected: Class<out Throwable>,
    ) = runTest {
        val node = NodeId(1L)
        val destination = NodeId(2L)
        stubCopyNode(node, destination, errorCode)
        whenever(megaApiGateway.isForeignNode(destination.longValue)).thenReturn(isForeignTarget)

        val exception = assertThrows<Throwable> {
            underTest.copyNode(node, destination, null)
        }

        assertThat(exception).isInstanceOf(expected)
    }

    private fun provideCopyNodeErrors() = Stream.of(
        Arguments.of(MegaError.API_EOVERQUOTA, true, ForeignNodeException::class.java),
        Arguments.of(MegaError.API_EOVERQUOTA, false, QuotaExceededMegaException::class.java),
        Arguments.of(MegaError.API_EACCESS, false, MegaException::class.java),
    )

    private suspend fun stubCopyNode(
        node: NodeId,
        destination: NodeId,
        errorCode: Int,
        copiedNodeHandle: Long = 0L,
    ) {
        val destinationMegaNode = mock<MegaNode> {
            on { handle }.thenReturn(destination.longValue)
        }
        whenever(megaApiGateway.getMegaNodeByHandle(node.longValue)).thenReturn(mock())
        whenever(megaApiGateway.getMegaNodeByHandle(destination.longValue))
            .thenReturn(destinationMegaNode)
        whenever(megaApiGateway.copyNode(any(), any(), anyOrNull(), any())).thenAnswer {
            ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock { on { nodeHandle }.thenReturn(copiedNodeHandle) },
                error = mock { on { this.errorCode }.thenReturn(errorCode) },
            )
        }
    }

    @Test
    fun `test that getNodesByHandle invokes correct function`() = runTest {
        val handle = 1L
        val megaNode = mockMegaNodeForConversion()
        val typedNode = mock<TypedImageNode>()

        whenever(offlineAvailabilityMapper(megaNode, offline)).thenReturn(false)
        whenever(megaApiGateway.getMegaNodeByHandle(handle)).thenReturn(megaNode)
        whenever(nodeMapper(megaNode = megaNode, offline = null)) doReturn typedNode

        assertThat(underTest.getNodeByHandle(handle)).isEqualTo(typedNode)
    }

    private suspend fun mockFolderInfoResponse() {
        val fileNode: MegaNode = mock()
        whenever(folderNode.id).thenReturn(nodeId)
        whenever(fileNode.isFolder).thenReturn(true)
        whenever(megaNodeMapper(any())).thenReturn(fileNode)
        val response = mock<MegaRequest>()
        val megaFolderInfo = mock<MegaFolderInfo>()
        whenever(response.megaFolderInfo).thenReturn(megaFolderInfo)
        whenever(megaFolderInfo.numVersions).thenReturn(folderInfo.numberOfVersions)
        whenever(megaFolderInfo.versionsSize).thenReturn(folderInfo.sizeOfPreviousVersionsInBytes)
        whenever(megaFolderInfo.currentSize).thenReturn(folderInfo.totalCurrentSizeInBytes)
        whenever(megaFolderInfo.numFolders).thenReturn(folderInfo.numberOfFolders)
        whenever(megaFolderInfo.numFiles).thenReturn(folderInfo.numberOfFiles)
        whenever(megaApiGateway.getFolderInfo(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                mock(), response, mock()
            )
        }
    }

    private suspend fun mockPublicLinkFolderInfoResponse() {
        val fileNode: MegaNode = mock()
        whenever(publicLinkFolder.id).thenReturn(nodeId)
        whenever(fileNode.isFolder).thenReturn(true)
        whenever(megaNodeMapper(any())).thenReturn(fileNode)
        val response = mock<MegaRequest>()
        val megaFolderInfo = mock<MegaFolderInfo>()
        whenever(response.megaFolderInfo).thenReturn(megaFolderInfo)
        whenever(megaFolderInfo.numVersions).thenReturn(folderInfo.numberOfVersions)
        whenever(megaFolderInfo.versionsSize).thenReturn(folderInfo.sizeOfPreviousVersionsInBytes)
        whenever(megaFolderInfo.currentSize).thenReturn(folderInfo.totalCurrentSizeInBytes)
        whenever(megaFolderInfo.numFolders).thenReturn(folderInfo.numberOfFolders)
        whenever(megaFolderInfo.numFiles).thenReturn(folderInfo.numberOfFiles)
        whenever(megaApiFolderGateway.getFolderInfo(any(), any())).thenAnswer {
            (it.arguments[1] as MegaRequestListenerInterface).onRequestFinish(
                mock(), response, mock()
            )
        }
    }

    private suspend fun mockMegaNodeForConversion(): MegaNode {
        val megaNode = mock<MegaNode> {
            on { handle }.thenReturn(987L)
            on { name }.thenReturn("name")
            on { size }.thenReturn(8)
            on { label }.thenReturn(10)
            on { parentHandle }.thenReturn(123456)
            on { base64Handle }.thenReturn("base64Handle")
            on { creationTime }.thenReturn(123456789)
            on { modificationTime }.thenReturn(1234567890)
            on { isFavourite }.thenReturn(true)
            on { isMarkedSensitive }.thenReturn(false)
            on { isExported }.thenReturn(true)
            on { publicLink }.thenReturn("public_link")
            on { publicLinkCreationTime }.thenReturn(1234567)
            on { isTakenDown }.thenReturn(true)
            on { isInShare }.thenReturn(true)
            on { fingerprint }.thenReturn("finger_print")
            on { isNodeKeyDecrypted }.thenReturn(true)
            on { hasPreview() }.thenReturn(true)
        }
        whenever(cacheGateway.getThumbnailCacheFolderPath()).thenReturn("thumbnail_path")
        whenever(megaApiGateway.hasVersion(megaNode)).thenReturn(true)
        whenever(megaApiGateway.getNumVersions(megaNode)).thenReturn(2)
        whenever(megaApiGateway.isPendingShare(megaNode)).thenReturn(true)
        whenever(megaApiGateway.isInRubbish(megaNode)).thenReturn(true)
        whenever(fileTypeInfoMapper.invoke(megaNode.name, megaNode.duration))
            .thenReturn(PdfFileTypeInfo)
        whenever(megaApiGateway.isSensitiveInherited(megaNode)).thenReturn(false)
        return megaNode
    }

    @Test
    fun `test that exportNode throws IllegalArgumentException when node is not found`() =
        runTest {
            val node = NodeId(1L)
            whenever(megaApiGateway.getMegaNodeByHandle(any())).thenReturn(null)
            assertThrows<IllegalArgumentException> {
                underTest.exportNode(node, null, testCaller)
            }
        }

    @Test
    fun `test that exportNode throws IllegalArgumentException when node is taken down`() =
        runTest {
            val node = NodeId(1L)
            val megaNode = mock<MegaNode> {
                on { isTakenDown }.thenReturn(true)
            }
            whenever(megaApiGateway.getMegaNodeByHandle(any())).thenReturn(megaNode)
            assertThrows<IllegalArgumentException> {
                underTest.exportNode(node, null, testCaller)
            }
        }


    @Test
    fun `test that exportNode returns publicLink as result when node is exported but not expired and expireTime matches`() =
        runTest {
            val node = NodeId(1L)
            val expireTime = 2L
            val expected = "public_link"
            val megaNode = mock<MegaNode> {
                on { isTakenDown }.thenReturn(false)
                on { isExported }.thenReturn(true)
                on { isExpired }.thenReturn(false)
                on { expirationTime }.thenReturn(expireTime)
                on { publicLink }.thenReturn(expected)
            }
            whenever(megaApiGateway.getMegaNodeByHandle(any())).thenReturn(megaNode)
            val actual = underTest.exportNode(node, expireTime, testCaller)
            assertThat(actual).isEqualTo(expected)
        }


    @Test
    fun `test that exportNode is successful when SDK call is successful`() = runTest {

        val node = NodeId(1L)
        val expireTime = 2L
        val expected = "result_link"
        val megaNode = mock<MegaNode> {
            on { isTakenDown }.thenReturn(false)
        }
        whenever(megaApiGateway.getMegaNodeByHandle(node.longValue)).thenReturn(megaNode)

        whenever(megaApiGateway.exportNode(any(), any(), any())).thenAnswer {
            ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock {
                    on { link }.thenReturn(expected)
                },
                error = mock {
                    on { errorCode }.thenReturn(
                        MegaError.API_OK
                    )
                },
            )
        }
        assertThat(underTest.exportNode(node, expireTime, testCaller)).isEqualTo(expected)
    }

    @Test
    fun `test that exportNode by typed node is successful when SDK call is successful`() = runTest {
        val typedNode = mock<TypedImageNode>()
        val megaNode = mock<MegaNode> {
            on { isTakenDown }.thenReturn(false)
        }
        whenever(megaNodeMapper(typedNode)).thenReturn(megaNode)
        val expected = "result_link"
        whenever(megaApiGateway.exportNode(any(), anyOrNull(), any())).thenAnswer {
            ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock {
                    on { link }.thenReturn(expected)
                },
                error = mock {
                    on { errorCode }.thenReturn(
                        MegaError.API_OK
                    )
                },
            )
        }
        assertThat(underTest.exportNode(typedNode, testCaller)).isEqualTo(expected)
    }

    @Test
    fun `test that exportNode throws MegaException when SDK returns error`() =
        runTest {
            val node = NodeId(1L)
            val expireTime = 2L
            val megaNode = mock<MegaNode> {
                on { isTakenDown }.thenReturn(false)
            }
            whenever(megaApiGateway.getMegaNodeByHandle(node.longValue)).thenReturn(megaNode)

            whenever(megaApiGateway.exportNode(any(), any(), any())).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = mock {
                        on { errorCode }.thenReturn(
                            MegaError.API_EINTERNAL
                        )
                    },
                )
            }
            assertThrows<MegaException> {
                underTest.exportNode(node, expireTime, testCaller)
            }
        }

    @Test
    fun `test that checkIfNodeHasTheRequiredAccessLevelPermission when the method execute successfully`() =
        runTest {
            val nodeId = NodeId(1L)
            val megaNode = mock<MegaNode>()
            val permission = AccessPermission.FULL
            val error = mock<MegaError> {
                on { errorCode }.thenReturn(MegaError.API_OK)
            }
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            whenever(
                megaApiGateway.checkAccessErrorExtended(
                    node = megaNode,
                    level = accessPermissionIntMapper(accessPermission = permission)
                )
            ).thenReturn(error)
            val response =
                underTest.checkIfNodeHasTheRequiredAccessLevelPermission(nodeId, permission)
            assertThat(response).isTrue()
        }

    @Test
    fun `test that checkIfNodeHasTheRequiredAccessLevelPermission return false when getMegaNode returns null`() =
        runTest {
            val nodeId = NodeId(1L)
            val permission = AccessPermission.FULL
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(null)
            whenever(megaApiFolderGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(null)
            val response =
                underTest.checkIfNodeHasTheRequiredAccessLevelPermission(nodeId, permission)
            assertThat(response).isFalse()
        }

    @Test
    fun `test that exception is returned when moveNodeToRubbishBinByHandle is invoked and rubbish bin is not found`() =
        runTest {
            val nodeId = NodeId(1L)
            whenever(megaApiGateway.getRubbishBinNode()).thenReturn(null)
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(mock())
            assertThrows<IllegalArgumentException> {
                underTest.moveNodeToRubbishBinByHandle(NodeId(1L))
            }
        }

    @Test
    fun `test that exception is returned when moveNodeToRubbishBinByHandle is invoked and node is not found`() =
        runTest {
            whenever(megaApiGateway.getRubbishBinNode()).thenReturn(null)
            assertThrows<IllegalArgumentException> {
                underTest.moveNodeToRubbishBinByHandle(NodeId(1L))
            }
        }

    @Test
    fun `test that moveNodeToRubbishBinByHandle success when sdk success`() = runTest {
        val node = NodeId(1L)
        val result = NodeId(2L)
        val megaNode = mock<MegaNode>()
        val rubbishBinNode = mock<MegaNode>()
        whenever(megaApiGateway.getMegaNodeByHandle(node.longValue)).thenReturn(megaNode)
        whenever(megaApiGateway.getRubbishBinNode()).thenReturn(rubbishBinNode)
        whenever(megaApiGateway.moveNode(any(), any(), anyOrNull(), any())).thenAnswer {
            ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock {
                    on { nodeHandle }.thenReturn(result.longValue)
                },
                error = mock {
                    on { errorCode }.thenReturn(
                        MegaError.API_OK
                    )
                },
            )
        }
        assertDoesNotThrow {
            underTest.moveNodeToRubbishBinByHandle(node)
        }
    }

    @Test
    fun `test that getNodeFromChatMessage returns correct node from gateway`() = runTest {
        val chatId = 11L
        val messageId = 22L
        val megaNode = mockMegaNodeForConversion()
        val megaChatMessage = mock<MegaChatMessage>()
        val megaNodeList = mock<MegaNodeList>()
        val typedNode = mock<TypedImageNode>()

        val sourceNode = mock<MegaNode> { on { ownedCopy() }.thenReturn(megaNode) }
        whenever(megaNodeList.get(0)).thenReturn(sourceNode)
        whenever(megaChatMessage.megaNodeList).thenReturn(megaNodeList)
        whenever(megaChatApiGateway.getMessage(chatId, messageId)).thenReturn(megaChatMessage)
        whenever(fileNodeMapper(megaNode, false, null))
            .thenReturn(typedNode)

        assertThat(underTest.getNodeFromChatMessage(chatId, messageId))
            .isEqualTo(typedNode)
    }

    @Test
    fun `test that getNodeFromChatMessage maps the node with its offline information`() =
        runTest {
            val chatId = 11L
            val messageId = 22L
            val megaNode = mockMegaNodeForConversion()
            val megaChatMessage = mock<MegaChatMessage>()
            val megaNodeList = mock<MegaNodeList>()
            val typedNode = mock<TypedImageNode>()
            val offline = offlineNode(id = 3, isOfflineRoot = true, parentId = -1)

            val sourceNode = mock<MegaNode> { on { ownedCopy() }.thenReturn(megaNode) }
            whenever(megaNodeList.get(0)).thenReturn(sourceNode)
            whenever(megaChatMessage.megaNodeList).thenReturn(megaNodeList)
            whenever(megaChatApiGateway.getMessage(chatId, messageId)).thenReturn(megaChatMessage)
            whenever(megaLocalRoomGateway.getOfflineInformation(megaNode.handle))
                .thenReturn(offline)
            whenever(fileNodeMapper(megaNode, false, offline)).thenReturn(typedNode)

            assertThat(underTest.getNodeFromChatMessage(chatId, messageId))
                .isEqualTo(typedNode)
        }

    @Test
    fun `test that chat node history is used as a fallback when node is not found`() = runTest {
        val chatId = 11L
        val messageId = 22L
        val megaNode = mockMegaNodeForConversion()
        val megaChatMessage = mock<MegaChatMessage>()
        val megaNodeList = mock<MegaNodeList>()
        val typedNode = mock<TypedImageNode>()

        val sourceNode = mock<MegaNode> { on { ownedCopy() }.thenReturn(megaNode) }
        whenever(megaNodeList.get(0)).thenReturn(sourceNode)
        whenever(megaChatMessage.megaNodeList).thenReturn(megaNodeList)
        whenever(megaChatApiGateway.getMessage(chatId, messageId)).thenReturn(null)
        whenever(megaChatApiGateway.getMessageFromNodeHistory(chatId, messageId))
            .thenReturn(megaChatMessage)
        whenever(fileNodeMapper(megaNode, false, null))
            .thenReturn(typedNode)

        assertThat(
            underTest.getNodeFromChatMessage(chatId, messageId)
        ).isEqualTo(typedNode)
    }

    @Test
    fun `test that chat node is authorized if is in chat preview`() = runTest {
        val chatId = 11L
        val messageId = 22L
        val authorizationToken = "authorizationToken"
        val megaNode = mockMegaNodeForConversion()
        val megaNode2 = mock<MegaNode>()
        val copiedNode = mock<MegaNode>()
        val megaChatMessage = mock<MegaChatMessage>()
        val megaNodeList = mock<MegaNodeList>()
        val chat = mock<MegaChatRoom>()
        val typedNode = mock<TypedImageNode>()

        whenever(megaNodeList.get(0)).thenReturn(megaNode2)
        whenever(megaNode2.ownedCopy()).thenReturn(copiedNode)
        whenever(megaChatMessage.megaNodeList).thenReturn(megaNodeList)
        whenever(megaChatApiGateway.getMessage(chatId, messageId)).thenReturn(megaChatMessage)
        whenever(megaChatApiGateway.getChatRoom(chatId)).thenReturn(chat)
        whenever(chat.isPreview).thenReturn(true)
        whenever(chat.authorizationToken).thenReturn(authorizationToken)
        whenever(megaApiGateway.authorizeChatNode(copiedNode, chat.authorizationToken))
            .thenReturn(megaNode)
        whenever(fileNodeMapper(megaNode, false, null))
            .thenReturn(typedNode)

        underTest.getNodeFromChatMessage(chatId, messageId)

        verify(megaApiGateway).authorizeChatNode(copiedNode, chat.authorizationToken)
    }

    @Test
    fun `test that getNodesFromChatMessage returns correct nodes from gateway`() = runTest {
        val chatId = 11L
        val messageId = 22L
        val megaNode = mockMegaNodeForConversion()
        val megaChatMessage = mock<MegaChatMessage>()
        val megaNodeList = mock<MegaNodeList>()
        val typedNode = mock<TypedImageNode>()

        val sourceNode = mock<MegaNode> { on { ownedCopy() }.thenReturn(megaNode) }
        whenever(megaNodeList.get(0)).thenReturn(sourceNode)
        whenever(megaNodeList.size()).thenReturn(1)
        whenever(megaChatMessage.megaNodeList).thenReturn(megaNodeList)
        whenever(megaChatApiGateway.getMessage(chatId, messageId)).thenReturn(megaChatMessage)
        whenever(fileNodeMapper(megaNode, false, null))
            .thenReturn(typedNode)

        assertThat(underTest.getNodesFromChatMessage(chatId, messageId).firstOrNull())
            .isEqualTo(typedNode)
    }

    @Test
    fun `test that getNodesFromChatMessage returns non-null nodes from gateway`() = runTest {
        val chatId = 11L
        val messageId = 22L
        val megaNode = mockMegaNodeForConversion()
        val megaChatMessage = mock<MegaChatMessage>()
        val megaNodeList = mock<MegaNodeList>()
        val typedNode = mock<TypedImageNode>()

        val sourceNode = mock<MegaNode> { on { ownedCopy() }.thenReturn(megaNode) }
        whenever(megaNodeList.get(0)).thenReturn(sourceNode)
        whenever(megaNodeList.get(1)).thenReturn(null)
        whenever(megaNodeList.size()).thenReturn(2)
        whenever(megaChatMessage.megaNodeList).thenReturn(megaNodeList)
        whenever(megaChatApiGateway.getMessage(chatId, messageId)).thenReturn(megaChatMessage)
        whenever(fileNodeMapper(megaNode, false, null))
            .thenReturn(typedNode)

        val result = underTest.getNodesFromChatMessage(chatId, messageId)
        assertThat(result.size).isEqualTo(1)
    }

    @Test
    fun `test that chat node history is used as a fallback when nodes are not found`() = runTest {
        val chatId = 11L
        val messageId = 22L
        val megaNode = mockMegaNodeForConversion()
        val megaChatMessage = mock<MegaChatMessage>()
        val megaNodeList = mock<MegaNodeList>()
        val typedNode = mock<TypedImageNode>()

        val sourceNode = mock<MegaNode> { on { ownedCopy() }.thenReturn(megaNode) }
        whenever(megaNodeList.get(0)).thenReturn(sourceNode)
        whenever(megaNodeList.size()).thenReturn(1)
        whenever(megaChatMessage.megaNodeList).thenReturn(megaNodeList)
        whenever(megaChatApiGateway.getMessage(chatId, messageId)).thenReturn(null)
        whenever(megaChatApiGateway.getMessageFromNodeHistory(chatId, messageId))
            .thenReturn(megaChatMessage)
        whenever(fileNodeMapper(megaNode, false, null))
            .thenReturn(typedNode)

        assertThat(
            underTest.getNodesFromChatMessage(chatId, messageId).firstOrNull()
        ).isEqualTo(typedNode)
    }

    @Test
    fun `test that chat nodes are authorized if nodes are in chat preview`() = runTest {
        val chatId = 11L
        val messageId = 22L
        val authorizationToken = "authorizationToken"
        val megaNode = mockMegaNodeForConversion()
        val megaNode2 = mock<MegaNode>()
        val copiedNode = mock<MegaNode>()
        val megaChatMessage = mock<MegaChatMessage>()
        val megaNodeList = mock<MegaNodeList>()
        val chat = mock<MegaChatRoom>()
        val typedNode = mock<TypedImageNode>()

        whenever(megaNodeList.get(0)).thenReturn(megaNode2)
        whenever(megaNode2.ownedCopy()).thenReturn(copiedNode)
        whenever(megaNodeList.size()).thenReturn(1)
        whenever(megaChatMessage.megaNodeList).thenReturn(megaNodeList)
        whenever(megaChatApiGateway.getMessage(chatId, messageId)).thenReturn(megaChatMessage)
        whenever(megaChatApiGateway.getChatRoom(chatId)).thenReturn(chat)
        whenever(chat.isPreview).thenReturn(true)
        whenever(chat.authorizationToken).thenReturn(authorizationToken)
        whenever(megaApiGateway.authorizeChatNode(copiedNode, chat.authorizationToken))
            .thenReturn(megaNode)
        whenever(fileNodeMapper(megaNode, false, null))
            .thenReturn(typedNode)

        underTest.getNodesFromChatMessage(chatId, messageId)

        verify(megaApiGateway).authorizeChatNode(copiedNode, chat.authorizationToken)
    }

    @Test
    fun `test that getOfflineFolderInfo should return correct OfflineFolderInfo`() = runTest {
        val parentId = 1
        val offlineNodes = listOf(
            Offline(
                1,
                "56",
                "path1",
                "name1",
                parentId,
                Offline.FOLDER,
                Offline.OTHER,
                "handleIncoming1",
                12345
            ),
            Offline(
                2,
                "67",
                "path2",
                "name2",
                parentId,
                Offline.FILE,
                Offline.INCOMING,
                "handleIncoming2",
                67890
            ),
        )
        whenever(megaLocalRoomGateway.getOfflineInfoByParentId(parentId)).thenReturn(offlineNodes)

        val expected = OfflineFolderInfo(1, 1)
        val actual = underTest.getOfflineFolderInfo(parentId)
        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that getOfflineNodesByParentId returns the offline roots when the parent id is the root one`() =
        runTest {
            val offline = mock<Offline>()
            val mapped = mock<OtherOfflineNodeInformation>()
            whenever(megaLocalRoomGateway.getOfflineRoots()).thenReturn(listOf(offline))
            whenever(offlineNodeInformationMapper(offline)).thenReturn(mapped)

            val actual = underTest.getOfflineNodesByParentId(-1)

            assertThat(actual).containsExactly(mapped)
            verify(megaLocalRoomGateway, never()).getOfflineInfoByParentId(-1)
        }

    @Test
    fun `test that getOfflineNodesByParentId returns the children when the parent id is not the root one`() =
        runTest {
            val parentId = 12
            val offline = mock<Offline>()
            val mapped = mock<OtherOfflineNodeInformation>()
            whenever(megaLocalRoomGateway.getOfflineInfoByParentId(parentId))
                .thenReturn(listOf(offline))
            whenever(offlineNodeInformationMapper(offline)).thenReturn(mapped)

            val actual = underTest.getOfflineNodesByParentId(parentId)

            assertThat(actual).containsExactly(mapped)
            verify(megaLocalRoomGateway, never()).getOfflineRoots()
        }

    @Test
    fun `test that isOfflineRootNode returns true when the stored offline node is an offline root`() =
        runTest {
            val id = 8
            val offline = offlineNode(id = id, isOfflineRoot = true)
            whenever(megaLocalRoomGateway.getOfflineLineById(id)).thenReturn(offline)

            assertThat(underTest.isOfflineRootNode(id)).isTrue()
        }

    @Test
    fun `test that isOfflineRootNode returns false when the stored offline node is not an offline root`() =
        runTest {
            val id = 8
            val offline = offlineNode(id = id, isOfflineRoot = false)
            whenever(megaLocalRoomGateway.getOfflineLineById(id)).thenReturn(offline)

            assertThat(underTest.isOfflineRootNode(id)).isFalse()
        }

    @Test
    fun `test that isNodeUnderOfflineRoot returns true when the gateway finds an offline root`() =
        runTest {
            val handle = 55L
            val offline = offlineNode(id = 3, isOfflineRoot = false, parentId = 2)
            whenever(megaLocalRoomGateway.getOfflineInformation(handle)).thenReturn(offline)
            whenever(megaLocalRoomGateway.isUnderOfflineRoot(offline)).thenReturn(true)

            assertThat(underTest.isNodeUnderOfflineRoot(NodeId(handle))).isTrue()
        }

    @Test
    fun `test that isNodeUnderOfflineRoot returns false when the gateway finds no offline root`() =
        runTest {
            val handle = 55L
            val offline = offlineNode(id = 2, isOfflineRoot = false, parentId = 1)
            whenever(megaLocalRoomGateway.getOfflineInformation(handle)).thenReturn(offline)
            whenever(megaLocalRoomGateway.isUnderOfflineRoot(offline)).thenReturn(false)

            assertThat(underTest.isNodeUnderOfflineRoot(NodeId(handle))).isFalse()
        }

    @Test
    fun `test that isNodeUnderOfflineRoot returns false when the node is not stored offline`() =
        runTest {
            val handle = 55L
            whenever(megaLocalRoomGateway.getOfflineInformation(handle)).thenReturn(null)

            assertThat(underTest.isNodeUnderOfflineRoot(NodeId(handle))).isFalse()
        }

    private fun offlineNode(id: Int, isOfflineRoot: Boolean, parentId: Int = -1) = Offline(
        id = id,
        handle = "$id",
        path = "path",
        name = "name",
        parentId = parentId,
        type = Offline.FOLDER,
        origin = Offline.OTHER,
        handleIncoming = "",
        isOfflineRoot = isOfflineRoot,
    )

    @Test
    fun `test that isOfflineRootNode returns false when the offline node is not stored`() = runTest {
        val id = 8
        whenever(megaLocalRoomGateway.getOfflineLineById(id)).thenReturn(null)

        assertThat(underTest.isOfflineRootNode(id)).isFalse()
    }

    @Test
    fun `test that getNodeFromSerializedData returns mapped node from gateway with correct serialized data`() =
        runTest {
            val serializedData = "serialized Data"
            val megaNode = mockMegaNodeForConversion()
            val typedNode = mock<TypedImageNode> {
                on { this.serializedData } doReturn serializedData
            }

            whenever(megaNode.serialize()).thenReturn(serializedData)
            whenever(megaApiGateway.unSerializeNode(serializedData)).thenReturn(megaNode)
            whenever(megaApiGateway.getNumVersions(megaNode)).thenReturn(1)
            whenever(nodeMapper(megaNode = megaNode, requireSerializedData = true))
                .thenReturn(typedNode)

            assertThat(underTest.getNodeFromSerializedData(serializedData)?.serializedData)
                .isEqualTo(serializedData)
        }

    @Test
    fun `test that does node exist returns true when node is found`() = runTest {
        val node = NodeId(1L)
        val megaNode = mock<MegaNode>()
        whenever(megaApiGateway.getMegaNodeByHandle(node.longValue)).thenReturn(megaNode)
        assertThat(underTest.doesNodeExist(node)).isTrue()
    }

    @Test
    fun `test that does node exist returns false when node is not found`() = runTest {
        val node = NodeId(1L)
        whenever(megaApiGateway.getMegaNodeByHandle(node.longValue)).thenReturn(null)
        assertThat(underTest.doesNodeExist(node)).isFalse()
    }

    @ParameterizedTest(name = "when parentNode handle is {0}")
    @MethodSource("provideNodeId")
    fun `test that the NodeId of the node is returned when createFolder is called`(
        parentNodeId: NodeId?,
    ) = runTest {
        val folderName = "folderName"
        val result = NodeId(1L)
        val parentMegaNode = mock<MegaNode>()
        when (parentNodeId) {
            null -> whenever(megaApiGateway.getRootNode()).thenReturn(parentMegaNode)
            else -> whenever(megaApiGateway.getMegaNodeByHandle(parentNodeId.longValue))
                .thenReturn(parentMegaNode)
        }
        val accessOk = mock<MegaError> { on { errorCode } doReturn MegaError.API_OK }
        whenever(megaApiGateway.checkAccessErrorExtended(parentMegaNode, ACCESS_READWRITE))
            .thenReturn(accessOk)
        whenever(megaApiGateway.createFolder(eq(folderName), eq(parentMegaNode), any()))
            .thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock {
                        on { nodeHandle }.thenReturn(result.longValue)
                    },
                    error = mock {
                        on { errorCode }.thenReturn(
                            MegaError.API_OK
                        )
                    },
                )
            }

        val actual = underTest.createFolder(folderName, parentNodeId)

        assertThat(actual).isEqualTo(result)
    }

    @ParameterizedTest(name = "when parentNode handle is {0}")
    @MethodSource("provideNodeId")
    fun `test that an illegal argument exception is thrown when the parent node cannot be found`(
        parentNodeId: NodeId?,
    ) = runTest {
        val folderName = "folderName"
        when (parentNodeId) {
            null -> whenever(megaApiGateway.getRootNode()).thenReturn(null)
            else -> whenever(megaApiGateway.getMegaNodeByHandle(parentNodeId.longValue))
                .thenReturn(null)
        }
        assertThrows<IllegalArgumentException> {
            underTest.createFolder(folderName, parentNodeId)
        }
    }

    @Test
    fun `test that createFolder throws and sends no request when the parent is not writable`() =
        runTest {
            val parentNodeId = NodeId(2L)
            val parentMegaNode = mock<MegaNode>()
            val accessDenied = mock<MegaError> { on { errorCode } doReturn MegaError.API_EACCESS }
            whenever(megaApiGateway.getMegaNodeByHandle(parentNodeId.longValue))
                .thenReturn(parentMegaNode)
            whenever(megaApiGateway.checkAccessErrorExtended(parentMegaNode, ACCESS_READWRITE))
                .thenReturn(accessDenied)

            assertThrows<IllegalStateException> {
                underTest.createFolder("folderName", parentNodeId)
            }
            verify(megaApiGateway, never()).createFolder(any(), any(), any())
        }

    @Test
    fun `test that get parent id returns the correct parent id`() = runTest {
        val nodeId = NodeId(1L)
        val megaNode = mock<MegaNode> {
            on { parentHandle }.thenReturn(2L)
        }
        whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
        val actual = underTest.getParentNodeId(nodeId)
        assertThat(actual).isEqualTo(NodeId(2L))
    }

    @Test
    fun `test that isEmptyFolder returns true when folder is empty`() = runTest {
        val typedNode = mock<TypedFolderNode> {
            on { id }.thenReturn(NodeId(1L))
        }
        val parentNode = mock<MegaNode> {
            on { handle }.thenReturn(1L)
            on { isFolder }.thenReturn(true)
        }
        val childNode1 = mock<MegaNode> {
            on { handle }.thenReturn(2L)
            on { isFolder }.thenReturn(true)
        }
        val childNode2 = mock<MegaNode> {
            on { handle }.thenReturn(3L)
            on { isFolder }.thenReturn(true)
        }
        val childNodes = listOf(childNode1, childNode2)
        val parentFilter = mock<MegaSearchFilter>()
        val childFilter1 = mock<MegaSearchFilter>()
        val childFilter2 = mock<MegaSearchFilter>()
        val token = mock<MegaCancelToken>()
        whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
        whenever(megaSearchFilterMapper(NodeId(parentNode.handle))).thenReturn(parentFilter)
        whenever(megaSearchFilterMapper(NodeId(childNode1.handle))).thenReturn(childFilter1)
        whenever(megaSearchFilterMapper(NodeId(childNode2.handle))).thenReturn(childFilter2)
        whenever(megaApiGateway.getMegaNodeByHandle(1L)).thenReturn(parentNode)
        whenever(megaApiGateway.getMegaNodeByHandle(2L)).thenReturn(childNode1)
        whenever(megaApiGateway.getMegaNodeByHandle(3L)).thenReturn(childNode2)
        whenever(
            megaApiGateway.getChildren(
                parentFilter,
                sortOrderIntMapper(SortOrder.ORDER_NONE),
                token
            )
        ).thenReturn(childNodes)
        whenever(
            megaApiGateway.getChildren(
                childFilter1,
                sortOrderIntMapper(SortOrder.ORDER_NONE),
                token
            )
        ).thenReturn(emptyList())
        whenever(
            megaApiGateway.getChildren(
                childFilter2,
                sortOrderIntMapper(SortOrder.ORDER_NONE),
                token
            )
        ).thenReturn(emptyList())

        val actual = underTest.isEmptyFolder(typedNode)
        assertThat(actual).isTrue()
    }

    @Test
    fun `test when addNodeTag is called then api gateway addNodeTag is called`() =
        runTest {
            val megaNode = mock<MegaNode>()
            whenever(folderNode.id).thenReturn(nodeId)
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            whenever(megaApiGateway.addNodeTag(eq(megaNode), eq(tag), any())).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = mock {
                        on { errorCode }.thenReturn(
                            MegaError.API_OK
                        )
                    },
                )
            }

            underTest.addNodeTag(nodeHandle = folderNode.id, tag = tag)
            verify(megaApiGateway).addNodeTag(eq(megaNode), eq(tag), any())
        }

    @Test
    fun `test when removeNodeTag is called then api gateway removeNodeTag is called`() =
        runTest {
            val megaNode = mock<MegaNode>()
            whenever(folderNode.id).thenReturn(nodeId)
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            whenever(megaApiGateway.removeNodeTag(eq(megaNode), eq(tag), any())).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = mock {
                        on { errorCode }.thenReturn(
                            MegaError.API_OK
                        )
                    },
                )
            }

            underTest.removeNodeTag(nodeHandle = folderNode.id, tag = tag)
            verify(megaApiGateway).removeNodeTag(eq(megaNode), eq(tag), any())
        }

    @Test
    fun `test that when updateNodeTag is called then api gateway updateNodeTag is called`() =
        runTest {
            val megaNode = mock<MegaNode>()
            whenever(folderNode.id).thenReturn(nodeId)
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            val oldTag = "oldTag"
            val newTag = "newTag"
            whenever(
                megaApiGateway.updateNodeTag(
                    eq(megaNode),
                    eq(oldTag),
                    eq(newTag),
                    any()
                )
            ).thenAnswer {
                ((it.arguments[3]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = mock {
                        on { errorCode }.thenReturn(
                            MegaError.API_OK
                        )
                    },
                )
            }

            underTest.updateNodeTag(
                nodeHandle = folderNode.id,
                oldTag = oldTag,
                newTag = newTag
            )
            verify(megaApiGateway).updateNodeTag(eq(megaNode), eq(oldTag), eq(newTag), any())
        }

    @Test
    fun `test that when setNodeDescription is called then api gateway setNodeDescription is called`() =
        runTest {
            val megaNode = mock<MegaNode>()
            val description = "description"
            whenever(folderNode.id).thenReturn(nodeId)
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            whenever(
                megaApiGateway.setNodeDescription(
                    eq(megaNode),
                    eq(description),
                    any()
                )
            ).thenAnswer {
                ((it.arguments[2]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = mock {
                        on { errorCode }.thenReturn(
                            MegaError.API_OK
                        )
                    },
                )
            }

            underTest.setNodeDescription(
                nodeHandle = folderNode.id,
                description = description
            )
            verify(megaApiGateway).setNodeDescription(eq(megaNode), eq(description), any())
        }

    @Test
    fun `test that sensitive descendant is checked properly`() = runTest {
        val node = mock<MegaNode>()
        val nodeId = NodeId(node.handle)
        val filter = mock<MegaSearchFilter>()
        val token = mock<MegaCancelToken>()

        whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
        whenever(sortOrderIntMapper(SortOrder.ORDER_NONE)).thenReturn(MegaApiJava.ORDER_NONE)
        whenever(
            megaSearchFilterMapper(
                parentHandle = nodeId,
                sensitivityFilter = SensitivityFilterOption.SensitiveOnly,
            )
        ).thenReturn(filter)
        whenever(
            megaApiGateway.searchWithFilter(
                filter,
                sortOrderIntMapper(SortOrder.ORDER_NONE),
                token,
            )
        ).thenReturn(listOf(node))

        assertThat(underTest.hasSensitiveDescendant(nodeId)).isTrue()
    }

    @Test
    fun `test that sensitive inheritance is checked properly`() = runTest {
        val node = mock<MegaNode>()
        val nodeId = NodeId(node.handle)

        whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue))
            .thenReturn(node)
        whenever(megaApiGateway.isSensitiveInherited(node))
            .thenReturn(true)

        assertThat(underTest.hasSensitiveInherited(nodeId)).isTrue()
    }

    @Test
    fun `test that all offline nodes are fetched when getOfflineNodesByQuery is called with parent id -1`() =
        runTest {
            val query = "test"
            val parentId = -1
            val firstNodeName = "TeSt file name"

            val offlineNode1 = mock<Offline> {
                on { name }.thenReturn(firstNodeName)
            }
            val offlineNodeInformation1 = mock<OtherOfflineNodeInformation> {
                on { name }.thenReturn(firstNodeName)

            }
            whenever(megaLocalRoomGateway.getAllOfflineInfo()).thenReturn(
                listOf(offlineNode1)
            )
            whenever(offlineNodeInformationMapper(offlineNode1)).thenReturn(offlineNodeInformation1)

            val result = underTest.getOfflineNodesByQuery(query, parentId)
            assertThat(result.size).isEqualTo(1)
            assertThat(result.first().name).isEqualTo(firstNodeName)
        }

    @Test
    fun `test that getOfflineNodesByQuery filters nodes by case-insensitive name when invoked with query`() =
        runTest {
            val query = "test"
            val parentId = 123
            val firstNodeName = "TeSt file name"

            val offlineNode1 = mock<Offline> {
                on { name }.thenReturn(firstNodeName)
            }
            val offlineNodeInformation1 = mock<OtherOfflineNodeInformation> {
                on { name }.thenReturn(firstNodeName)

            }
            val offlineNode2 = mock<Offline> {
                on { name }.thenReturn("file name")
            }
            whenever(megaLocalRoomGateway.getOfflineInfoByParentId(parentId)).thenReturn(
                listOf(
                    offlineNode1,
                    offlineNode2
                )
            )
            whenever(offlineNodeInformationMapper(offlineNode1)).thenReturn(offlineNodeInformation1)

            val result = underTest.getOfflineNodesByQuery(query, parentId)
            assertThat(result.size).isEqualTo(1)
            assertThat(result.first().name).isEqualTo(firstNodeName)
        }

    @Test
    fun `test that getAllNodeTags returns all tags from gateway`() = runTest {
        val searchString = "searchString"
        val tags = listOf("tag1", "tag2")
        val token = mock<MegaCancelToken>()
        val megaStringList = mock<MegaStringList>()
        whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
        whenever(megaApiGateway.getAllNodeTags(searchString, token)).thenReturn(megaStringList)
        whenever(stringListMapper(megaStringList)).thenReturn(tags)
        val actual = underTest.getAllNodeTags(searchString)
        assertThat(actual).isEqualTo(tags)
    }

    @Test
    fun `test that getNodeChildrenFileTypes return the correct file types`() = runTest {
        val node = mock<MegaNode> {
            on { name }.thenReturn("123.jpg")
            on { duration }.thenReturn(0)
        }
        val nodeId = NodeId(node.handle)
        val filter = mock<MegaSearchFilter>()
        val token = mock<MegaCancelToken>()
        val targetFileType = StaticImageFileTypeInfo("", "")

        whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
        whenever(sortOrderIntMapper(SortOrder.ORDER_NONE)).thenReturn(MegaApiJava.ORDER_NONE)
        whenever(
            megaSearchFilterMapper(
                parentHandle = nodeId,
            )
        ).thenReturn(filter)
        whenever(
            megaApiGateway.getChildren(
                filter,
                sortOrderIntMapper(SortOrder.ORDER_NONE),
                token
            )
        ).thenReturn(
            listOf(node)
        )
        whenever(fileTypeInfoMapper.invoke(node.name, node.duration))
            .thenReturn(targetFileType)

        val fileTypes = underTest.getNodeChildrenFileTypes(nodeId)
        assertThat(fileTypes.first()).isEqualTo(targetFileType)
    }

    @Test
    fun `test that isNodeSynced returns the correct value`() = runTest {
        val sync = mock<MegaSync> {
            on { megaHandle }.thenReturn(1234L)
        }
        val syncList = mock<MegaSyncList> {
            on { size() }.thenReturn(1)
            on { get(0) }.thenReturn(sync)
        }
        whenever(megaApiGateway.getSyncs()).thenReturn(syncList)
        assertThat(underTest.isNodeSynced(NodeId(1234L))).isTrue()
        assertThat(underTest.isNodeSynced(NodeId(4321L))).isFalse()
    }

    @Test
    fun `test that getAllSyncedNodeIds returns all synced node IDs`() = runTest {
        val sync1 = mock<MegaSync> {
            on { megaHandle }.thenReturn(1234L)
        }
        val sync2 = mock<MegaSync> {
            on { megaHandle }.thenReturn(5678L)
        }
        val sync3 = mock<MegaSync> {
            on { megaHandle }.thenReturn(9012L)
        }
        val syncList = mock<MegaSyncList> {
            on { size() }.thenReturn(3)
            on { get(0) }.thenReturn(sync1)
            on { get(1) }.thenReturn(sync2)
            on { get(2) }.thenReturn(sync3)
        }
        whenever(megaApiGateway.getSyncs()).thenReturn(syncList)

        val actual = underTest.getAllSyncedNodeIds()

        assertThat(actual).containsExactly(
            NodeId(1234L),
            NodeId(5678L),
            NodeId(9012L)
        )
    }

    @Test
    fun `test that getAllSyncedNodeIds returns empty set when no syncs exist`() = runTest {
        val syncList = mock<MegaSyncList> {
            on { size() }.thenReturn(0)
        }
        whenever(megaApiGateway.getSyncs()).thenReturn(syncList)

        val actual = underTest.getAllSyncedNodeIds()

        assertThat(actual).isEmpty()
    }

    @Test
    fun `test that getAllSyncedNodeIds handles null sync nodes`() = runTest {
        val sync1 = mock<MegaSync> {
            on { megaHandle }.thenReturn(1234L)
        }
        val syncList = mock<MegaSyncList> {
            on { size() }.thenReturn(2)
            on { get(0) }.thenReturn(sync1)
            on { get(1) }.thenReturn(null) // null sync node
        }
        whenever(megaApiGateway.getSyncs()).thenReturn(syncList)

        val actual = underTest.getAllSyncedNodeIds()

        assertThat(actual).containsExactly(NodeId(1234L))
    }

    @Test
    fun `test that removeAllVersions triggers correctly`() = runTest {
        whenever(megaApiGateway.removeVersions(any())).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock(),
                error = mock {
                    on { errorCode }.thenReturn(
                        MegaError.API_OK
                    )
                },
            )
        }
        underTest.removeAllVersions()
        verify(megaApiGateway).removeVersions(any())
    }

    @Test
    fun `test that cleanRubbishBin triggers correctly`() = runTest {
        whenever(megaApiGateway.cleanRubbishBin(any())).thenAnswer {
            ((it.arguments[0]) as OptionalMegaRequestListenerInterface).onRequestFinish(
                api = mock(),
                request = mock(),
                error = mock {
                    on { errorCode }.thenReturn(
                        MegaError.API_OK
                    )
                },
            )
        }
        underTest.cleanRubbishBin()
        verify(megaApiGateway).cleanRubbishBin(any())
    }

    @Test
    fun `test that getNodeLabel returns correct value`() = runTest {
        val mockResult = mock<NodeLabel>()
        whenever(nodeLabelMapper(any())).thenReturn(mockResult)

        assertThat(underTest.getNodeLabel(1)).isEqualTo(mockResult)
    }

    @Test
    fun `test that getNodeInfoById returns node info when node exists`() = runTest {
        val nodeId = NodeId(123L)
        val expectedName = "TestNode.txt"
        val expectedNodeInfo = mock<NodeInfo> {
            on { name }.thenReturn(expectedName)
            on { isNodeKeyDecrypted }.thenReturn(true)
        }
        val megaNode = mock<MegaNode> {
            on { name }.thenReturn(expectedName)
            on { isNodeKeyDecrypted }.thenReturn(true)
        }
        whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)

        val actual = underTest.getNodeInfoByIdUseCase(nodeId)

        assertThat(actual?.name).isEqualTo(expectedNodeInfo.name)
        assertThat(actual?.isNodeKeyDecrypted).isEqualTo(expectedNodeInfo.isNodeKeyDecrypted)
    }

    @Test
    fun `test that getNodeInfoById returns null when node does not exist`() = runTest {
        val nodeId = NodeId(123L)
        whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(null)

        val actual = underTest.getNodeInfoByIdUseCase(nodeId)

        assertThat(actual).isNull()
    }

    @Test
    fun `test that getRootNodeId returns node id when root node exists`() = runTest {
        val expectedNodeId = NodeId(456L)
        val megaNode = mock<MegaNode> {
            on { handle }.thenReturn(expectedNodeId.longValue)
        }
        whenever(megaApiGateway.getRootNode()).thenReturn(megaNode)

        val actual = underTest.getRootNodeId()

        assertThat(actual).isEqualTo(expectedNodeId)
    }

    @Test
    fun `test that getRootNodeId returns null when root node does not exist`() = runTest {
        whenever(megaApiGateway.getRootNode()).thenReturn(null)

        val actual = underTest.getRootNodeId()

        assertThat(actual).isNull()
    }

    @Test
    fun `test that getRootParentNode returns correct value`() = runTest {
        val nodeId = NodeId(123)
        val node = mock<MegaNode>()
        val parentNode = mock<MegaNode>()
        val typedNode = mock<TypedImageNode>()

        whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)) doReturn node
        whenever(megaApiGateway.getParentNode(node)) doReturn parentNode
        whenever(megaApiGateway.getParentNode(parentNode)) doReturn null
        whenever(nodeMapper(megaNode = parentNode, offline = null)) doReturn typedNode

        assertThat(underTest.getRootParentNode(nodeId)).isEqualTo(typedNode)
    }

    @Test
    fun `test that getRootParentNode returns null`() = runTest {
        val nodeId = NodeId(123)

        whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)) doReturn null

        assertThat(underTest.getRootParentNode(nodeId)).isNull()
    }

    @Test
    fun `test that getFullNodePathById returns correct value`() = runTest {
        val nodeId = NodeId(123)
        val node = mock<MegaNode> {
            on { handle } doReturn nodeId.longValue
        }
        val path = "/folder"
        val parentNode = mock<MegaNode>()
        val expected = "Cloud drive$path"

        whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)) doReturn node
        whenever(megaApiGateway.getNodePath(node)) doReturn path
        whenever(megaApiGateway.getParentNode(node)) doReturn parentNode
        whenever(
            nodePathMapper(
                node = any(),
                rootParent = any(),
                getRootNode = any(),
                getRubbishBinNode = any(),
                nodePath = any(),
            )
        ) doReturn expected

        assertThat(underTest.getFullNodePathById(nodeId)).isEqualTo(expected)
    }

    @Test
    fun `test that checkNodeAccessibility completes successfully when API_OK is returned`() =
        runTest {
            val megaNode = mock<MegaNode>()
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            whenever(megaApiGateway.getDownloadUrl(any(), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = mock { on { errorCode }.thenReturn(MegaError.API_OK) },
                )
            }

            assertDoesNotThrow { underTest.checkNodeAccessibility(nodeId) }
        }

    @Test
    fun `test that checkNodeAccessibility throws IllegalArgumentException when node is not found`() =
        runTest {
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(null)
            whenever(megaApiFolderGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(null)

            assertThrows<IllegalArgumentException> { underTest.checkNodeAccessibility(nodeId) }
        }

    @Test
    fun `test that checkNodeAccessibility throws exception when API returns non-OK error`() =
        runTest {
            val megaNode = mock<MegaNode>()
            val expectedException = MegaException(MegaError.API_EBLOCKED, "blocked")
            whenever(megaApiGateway.getMegaNodeByHandle(nodeId.longValue)).thenReturn(megaNode)
            whenever(megaExceptionMapper(any(), anyOrNull(), anyOrNull())).thenReturn(
                expectedException
            )
            whenever(megaApiGateway.getDownloadUrl(any(), any())).thenAnswer {
                (it.arguments[1] as OptionalMegaRequestListenerInterface).onRequestFinish(
                    api = mock(),
                    request = mock(),
                    error = mock { on { errorCode }.thenReturn(MegaError.API_EBLOCKED) },
                )
            }

            assertThrows<MegaException> { underTest.checkNodeAccessibility(nodeId) }
        }

    @Nested
    inner class MonitorNodeUpdates {

        private val updateMegaNode = mock<MegaNode>()

        @Test
        fun `test that monitorNodeUpdates emits multiple updates covering all nodes when the update exceeds the chunk size`() =
            runTest {
                stubNodeMapping()
                val updatesFlow = MutableSharedFlow<GlobalUpdate>()
                val underTest = createUnderTest(updatesFlow)
                val total = NodeRepositoryImpl.NODE_UPDATES_CHUNK_SIZE + 1

                underTest.monitorNodeUpdates().test {
                    updatesFlow.emit(GlobalUpdate.OnNodesUpdate(ArrayList(List(total) { updateMegaNode })))
                    assertThat(awaitItem().changes).hasSize(NodeRepositoryImpl.NODE_UPDATES_CHUNK_SIZE)
                    assertThat(awaitItem().changes).hasSize(1)
                    expectNoEvents()
                    cancelAndIgnoreRemainingEvents()
                }
            }

        @Test
        fun `test that monitorNodeUpdates emits a single update when the update is within the chunk size`() =
            runTest {
                stubNodeMapping()
                val updatesFlow = MutableSharedFlow<GlobalUpdate>()
                val underTest = createUnderTest(updatesFlow)

                underTest.monitorNodeUpdates().test {
                    updatesFlow.emit(GlobalUpdate.OnNodesUpdate(ArrayList(List(3) { updateMegaNode })))
                    val update = awaitItem()
                    assertThat(update.changes).hasSize(3)
                    assertThat(update.changes.values.toSet())
                        .containsExactly(listOf(NodeChanges.New))
                    expectNoEvents()
                    cancelAndIgnoreRemainingEvents()
                }
            }

        @Test
        fun `test that monitorNodeUpdates emits an empty update when no node can be mapped`() =
            runTest {
                whenever(nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull(), any()))
                    .thenReturn(null)
                val updatesFlow = MutableSharedFlow<GlobalUpdate>()
                val underTest = createUnderTest(updatesFlow)

                underTest.monitorNodeUpdates().test {
                    updatesFlow.emit(GlobalUpdate.OnNodesUpdate(arrayListOf(updateMegaNode)))
                    assertThat(awaitItem().changes).isEmpty()
                    expectNoEvents()
                    cancelAndIgnoreRemainingEvents()
                }
            }

        @Test
        fun `test that monitorNodeUpdates emits nothing when the update has no node list`() =
            runTest {
                stubNodeMapping()
                val updatesFlow = MutableSharedFlow<GlobalUpdate>()
                val underTest = createUnderTest(updatesFlow)

                underTest.monitorNodeUpdates().test {
                    updatesFlow.emit(GlobalUpdate.OnNodesUpdate(null))
                    expectNoEvents()
                    cancelAndIgnoreRemainingEvents()
                }
            }

        @Test
        fun `test that monitorNodeUpdates keeps remaining nodes when mapping one node fails`() =
            runTest {
                val failingMegaNode = mock<MegaNode>()
                val counter = AtomicLong(1)
                whenever(nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull(), any()))
                    .thenAnswer { invocation ->
                        if (invocation.getArgument<MegaNode>(0) === failingMegaNode) {
                            throw RuntimeException("mapping failed")
                        }
                        createFileNode(counter.getAndIncrement())
                    }
                whenever(nodeUpdateMapper(any())).thenReturn(listOf(NodeChanges.New))
                val updatesFlow = MutableSharedFlow<GlobalUpdate>()
                val underTest = createUnderTest(updatesFlow)

                underTest.monitorNodeUpdates().test {
                    updatesFlow.emit(
                        GlobalUpdate.OnNodesUpdate(
                            arrayListOf(
                                updateMegaNode,
                                failingMegaNode,
                                updateMegaNode,
                                updateMegaNode,
                                updateMegaNode,
                            )
                        )
                    )
                    assertThat(awaitItem().changes).hasSize(4)

                    updatesFlow.emit(GlobalUpdate.OnNodesUpdate(arrayListOf(updateMegaNode)))
                    assertThat(awaitItem().changes).hasSize(1)
                    expectNoEvents()
                    cancelAndIgnoreRemainingEvents()
                }
            }

        private suspend fun stubNodeMapping() {
            val counter = AtomicLong(1)
            whenever(nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull(), any()))
                .thenAnswer { createFileNode(counter.getAndIncrement()) }
            whenever(nodeUpdateMapper(any())).thenReturn(listOf(NodeChanges.New))
        }

        private fun createFileNode(handle: Long) = DefaultFileNode(
            id = NodeId(handle),
            name = "node$handle",
            parentId = NodeId(-1L),
            base64Id = "base64Id",
            restoreId = null,
            size = 0L,
            label = 0,
            nodeLabel = null,
            creationTime = 0L,
            modificationTime = 0L,
            type = PdfFileTypeInfo,
            isFavourite = false,
            isMarkedSensitive = false,
            isSensitiveInherited = false,
            exportedData = null,
            isTakenDown = false,
            isIncomingShare = false,
            fingerprint = null,
            originalFingerprint = null,
            isNodeKeyDecrypted = false,
            hasThumbnail = false,
            hasPreview = false,
            serializedData = null,
            isAvailableOffline = false,
            versionCount = 0,
            tags = null,
        )

        private fun TestScope.createUnderTest(updates: Flow<GlobalUpdate>): NodeRepository {
            whenever(megaApiGateway.globalUpdates).thenReturn(updates)
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            return NodeRepositoryImpl(
                context = context,
                megaApiGateway = megaApiGateway,
                megaApiFolderGateway = megaApiFolderGateway,
                megaChatApiGateway = megaChatApiGateway,
                ioDispatcher = dispatcher,
                defaultDispatcher = dispatcher,
                megaLocalStorageGateway = megaLocalStorageGateway,
                shareDataMapper = shareDataMapper,
                megaExceptionMapper = megaExceptionMapper,
                sortOrderIntMapper = sortOrderIntMapper,
                nodeMapper = nodeMapper,
                folderChildInfoMapper = folderChildInfoMapper,
                nodeListMapper = nodeListMapper,
                fileNodeMapper = fileNodeMapper,
                fileTypeInfoMapper = fileTypeInfoMapper,
                offlineNodeInformationMapper = offlineNodeInformationMapper,
                offlineInformationMapper = offlineInformationMapper,
                fileGateway = fileGateway,
                chatFilesFolderUserAttributeMapper = chatFilesFolderUserAttributeMapper,
                streamingGateway = streamingGateway,
                nodeUpdateMapper = nodeUpdateMapper,
                accessPermissionMapper = accessPermissionMapper,
                nodeShareKeyResultMapper = nodeShareKeyResultMapper,
                accessPermissionIntMapper = accessPermissionIntMapper,
                megaLocalRoomGateway = megaLocalRoomGateway,
                megaNodeMapper = megaNodeMapper,
                nodeLabelIntMapper = nodeLabelIntMapper,
                cancelTokenProvider = cancelTokenProvider,
                megaSearchFilterMapper = megaSearchFilterMapper,
                megaNodePaging = MegaNodePaging(megaSearchPageMapper),
                workManagerGateway = workManagerGateway,
                stringListMapper = stringListMapper,
                nodeLabelMapper = nodeLabelMapper,
                typedNodeMapper = typedNodeMapper,
                folderTypeMapper = folderTypeMapper,
                nodePathMapper = nodePathMapper,
                applicationScope = CoroutineScope(dispatcher),
            )
        }
    }

    private fun provideNodeId() = Stream.of(
        Arguments.of(null),
        Arguments.of(NodeId(2L)),
    )

    companion object {
        private const val NODE_HANDLE = 1L
        private val nodeId = NodeId(NODE_HANDLE)
        private val folderInfo = FolderTreeInfo(
            numberOfVersions = 2,
            sizeOfPreviousVersionsInBytes = 1000L,
            numberOfFiles = 4,
            numberOfFolders = 2,
            totalCurrentSizeInBytes = 2000L,
        )
    }

    @Test
    fun `test that getTypedChildrenPage requests one row beyond the page and reports more when it is returned`() =
        runTest {
            val page = PageRequest(offset = 10, limit = 2)
            stubChildrenPage(megaNodes = (1L..3L).map { mockMegaNode(it) })

            val actual = underTest.getTypedChildrenPage(
                nodeId = NodeId(1L),
                order = SortOrder.ORDER_DEFAULT_ASC,
                page = page,
                folderTypeData = null,
                sensitivityFilter = null,
            )

            verify(megaSearchPageMapper).invoke(offset = 10L, limit = 3L)
            assertThat(actual.hasMore).isTrue()
            assertThat(actual.nodes).hasSize(2)
            assertThat(actual.nextOffset).isEqualTo(12)
        }

    @Test
    fun `test that getTypedChildrenPage reports no more rows when the SDK returns fewer than requested`() =
        runTest {
            val page = PageRequest(offset = 10, limit = 5)
            stubChildrenPage(megaNodes = listOf(mockMegaNode(1L)))

            val actual = underTest.getTypedChildrenPage(
                nodeId = NodeId(1L),
                order = SortOrder.ORDER_DEFAULT_ASC,
                page = page,
                folderTypeData = null,
                sensitivityFilter = null,
            )

            assertThat(actual.hasMore).isFalse()
            assertThat(actual.nodes).hasSize(1)
            assertThat(actual.nextOffset).isEqualTo(11)
        }

    @Test
    fun `test that getTypedChildrenPage passes the sensitivity filter to the search filter`() =
        runTest {
            stubChildrenPage(megaNodes = emptyList())

            underTest.getTypedChildrenPage(
                nodeId = NodeId(1L),
                order = SortOrder.ORDER_DEFAULT_ASC,
                page = PageRequest(offset = 0, limit = 5),
                folderTypeData = null,
                sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
            )

            verify(megaSearchFilterMapper).invoke(
                parentHandle = eq(NodeId(1L)),
                searchQuery = any(),
                searchTarget = any(),
                searchCategory = anyOrNull(),
                modificationDate = anyOrNull(),
                creationDate = anyOrNull(),
                description = anyOrNull(),
                tag = anyOrNull(),
                useAndForTextQuery = any(),
                sensitivityFilter = eq(SensitivityFilterOption.NonSensitiveOnly),
                favouriteOnly = eq(false),
            )
        }

    @Test
    fun `test that getTypedChildrenPage leaves sensitive children out of the folder counts when the filter leaves them out`() =
        runTest {
            stubChildrenPage(megaNodes = listOf(mock<MegaNode>()))

            underTest.getTypedChildrenPage(
                nodeId = NodeId(1L),
                order = SortOrder.ORDER_DEFAULT_ASC,
                page = PageRequest(offset = 0, limit = 5),
                folderTypeData = null,
                sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
            )

            verify(typedNodeMapper).invoke(
                megaNodes = any(),
                folderTypeData = anyOrNull(),
                offlineItems = anyOrNull(),
                fromFolderLink = any(),
                excludeSensitives = eq(true),
            )
        }

    @Test
    fun `test that getTypedChildrenPage keeps sensitive children in the folder counts when the filter is disabled`() =
        runTest {
            stubChildrenPage(megaNodes = listOf(mock<MegaNode>()))

            underTest.getTypedChildrenPage(
                nodeId = NodeId(1L),
                order = SortOrder.ORDER_DEFAULT_ASC,
                page = PageRequest(offset = 0, limit = 5),
                folderTypeData = null,
                sensitivityFilter = SensitivityFilterOption.Disabled,
            )

            verify(typedNodeMapper).invoke(
                megaNodes = any(),
                folderTypeData = anyOrNull(),
                offlineItems = anyOrNull(),
                fromFolderLink = any(),
                excludeSensitives = eq(false),
            )
        }

    @Test
    fun `test that getTypedNodesById leaves sensitive children out of the folder counts when the filter leaves them out`() =
        runTest {
            val megaNode = stubChildrenQuery()

            underTest.getTypedNodesById(
                nodeId = NodeId(1L),
                order = null,
                folderTypeData = null,
                sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
            )

            verify(typedNodeMapper).invoke(
                megaNode = eq(megaNode),
                folderTypeData = anyOrNull(),
                offline = anyOrNull(),
                fromFolderLink = any(),
                requireSerializedData = any(),
                excludeSensitives = eq(true),
            )
        }

    @Test
    fun `test that getTypedNodesById keeps sensitive children in the folder counts without a sensitivity filter`() =
        runTest {
            val megaNode = stubChildrenQuery()

            underTest.getTypedNodesById(
                nodeId = NodeId(1L),
                order = null,
                folderTypeData = null,
                sensitivityFilter = null,
            )

            verify(typedNodeMapper).invoke(
                megaNode = eq(megaNode),
                folderTypeData = anyOrNull(),
                offline = anyOrNull(),
                fromFolderLink = any(),
                requireSerializedData = any(),
                excludeSensitives = eq(false),
            )
        }

    @Test
    fun `test that getTypedNodesByIdInChunks leaves sensitive children out of the folder counts when the filter leaves them out`() =
        runTest {
            val megaNode = stubChildrenQuery()

            underTest.getTypedNodesByIdInChunks(
                nodeId = NodeId(1L),
                order = null,
                initialBatchSize = 10,
                folderTypeData = null,
                sensitivityFilter = SensitivityFilterOption.NonSensitiveOnly,
            ).first()

            verify(typedNodeMapper).invoke(
                megaNode = eq(megaNode),
                folderTypeData = anyOrNull(),
                offline = anyOrNull(),
                fromFolderLink = any(),
                requireSerializedData = any(),
                excludeSensitives = eq(true),
            )
        }

    @Test
    fun `test that getTypedChildrenPage returns an empty page without a mapping context when the folder is empty`() =
        runTest {
            stubChildrenPage(megaNodes = emptyList())

            val actual = underTest.getTypedChildrenPage(
                nodeId = NodeId(1L),
                order = SortOrder.ORDER_DEFAULT_ASC,
                page = PageRequest(offset = 20, limit = 5),
                folderTypeData = null,
                sensitivityFilter = null,
            )

            assertThat(actual.nodes).isEmpty()
            assertThat(actual.hasMore).isFalse()
            assertThat(actual.nextOffset).isEqualTo(20)
        }

    @Test
    fun `test that getFolderChildInfo maps the SDK counts of the folder`() = runTest {
        val megaNode = mockMegaNode(1L)
        val info = mock<MegaFolderChildInfo>()
        val expected = FolderChildInfo(total = 213_456, files = 200_000, folders = 13_456)
        whenever(megaApiGateway.getMegaNodeByHandle(1L)).thenReturn(megaNode)
        whenever(
            megaApiGateway.getFolderDirectChildInfo(
                node = megaNode,
                excludeSensitives = true,
                queryMimeTypeNum = false,
            )
        ).thenReturn(info)
        whenever(folderChildInfoMapper(info = info, hasMediaCounts = false)).thenReturn(expected)

        val actual = underTest.getFolderChildInfo(
            nodeId = NodeId(1L),
            excludeSensitives = true,
            includeMediaCount = false,
        )

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that getFolderChildInfo asks the SDK for the media counts when they are wanted`() =
        runTest {
            val megaNode = mockMegaNode(1L)
            whenever(megaApiGateway.getMegaNodeByHandle(1L)).thenReturn(megaNode)
            whenever(
                megaApiGateway.getFolderDirectChildInfo(
                    node = any(),
                    excludeSensitives = any(),
                    queryMimeTypeNum = any(),
                )
            ).thenReturn(null)

            underTest.getFolderChildInfo(
                nodeId = NodeId(1L),
                excludeSensitives = false,
                includeMediaCount = true,
            )

            verify(megaApiGateway).getFolderDirectChildInfo(
                node = megaNode,
                excludeSensitives = false,
                queryMimeTypeNum = true,
            )
            verify(folderChildInfoMapper).invoke(info = null, hasMediaCounts = true)
        }

    @Test
    fun `test that getFolderChildInfo returns null when the node does not exist`() = runTest {
        whenever(megaApiGateway.getMegaNodeByHandle(1L)).thenReturn(null)

        val actual = underTest.getFolderChildInfo(
            nodeId = NodeId(1L),
            excludeSensitives = false,
            includeMediaCount = false,
        )

        assertThat(actual).isNull()
        verifyNoInteractions(folderChildInfoMapper)
    }

    private fun mockMegaNode(handle: Long) = mock<MegaNode> { on { this.handle } doReturn handle }

    @Test
    fun `test that getNodeById leaves sensitive children out of the folder counts when asked`() =
        runTest {
            val megaNode = mock<MegaNode> { on { handle } doReturn 1L }
            whenever(megaApiGateway.getMegaNodeByHandle(1L)).thenReturn(megaNode)

            underTest.getNodeById(NodeId(1L), excludeSensitives = true)

            verify(nodeMapper).invoke(
                megaNode = eq(megaNode),
                fromFolderLink = any(),
                requireSerializedData = any(),
                offline = anyOrNull(),
                syncedNodeIds = anyOrNull(),
                excludeSensitives = eq(true),
            )
        }

    @Test
    fun `test that getNodeById keeps sensitive children in the folder counts by default`() =
        runTest {
            val megaNode = mock<MegaNode> { on { handle } doReturn 1L }
            whenever(megaApiGateway.getMegaNodeByHandle(1L)).thenReturn(megaNode)

            underTest.getNodeById(NodeId(1L))

            verify(nodeMapper).invoke(
                megaNode = eq(megaNode),
                fromFolderLink = any(),
                requireSerializedData = any(),
                offline = anyOrNull(),
                syncedNodeIds = anyOrNull(),
                excludeSensitives = eq(false),
            )
        }

    /**
     * Stubs a children query that returns one SDK node, which the typed node mapper maps to a
     * typed node, and returns that SDK node
     */
    private suspend fun stubChildrenQuery(): MegaNode {
        val megaNode = mock<MegaNode> { on { handle } doReturn 7L }
        val filter = mock<MegaSearchFilter>()
        val token = mock<MegaCancelToken>()
        clearInvocations(typedNodeMapper)
        whenever(
            megaSearchFilterMapper(
                parentHandle = anyOrNull(),
                searchQuery = any(),
                searchTarget = any(),
                searchCategory = anyOrNull(),
                modificationDate = anyOrNull(),
                creationDate = anyOrNull(),
                description = anyOrNull(),
                tag = anyOrNull(),
                useAndForTextQuery = any(),
                sensitivityFilter = anyOrNull(),
                favouriteOnly = eq(false),
            )
        ).thenReturn(filter)
        whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
        whenever(cancelTokenProvider.getOrCreateCancelToken()).thenReturn(token)
        whenever(
            megaApiGateway.getChildren(
                filter = eq(filter),
                order = any(),
                megaCancelToken = eq(token),
                megaSearchPage = anyOrNull(),
            )
        ).thenReturn(listOf(megaNode))
        whenever(megaLocalRoomGateway.getAllOfflineInfo()).thenReturn(emptyList())
        whenever(
            typedNodeMapper(
                megaNode = any(),
                folderTypeData = anyOrNull(),
                offline = anyOrNull(),
                fromFolderLink = any(),
                requireSerializedData = any(),
                excludeSensitives = any(),
            )
        ).thenReturn(mock<TypedNode>())
        return megaNode
    }

    private suspend fun stubChildrenPage(megaNodes: List<MegaNode>) {
        val filter = mock<MegaSearchFilter>()
        val searchPage = mock<MegaSearchPage>()
        val token = mock<MegaCancelToken>()
        clearInvocations(megaSearchFilterMapper, typedNodeMapper)
        whenever(
            megaSearchFilterMapper(
                parentHandle = anyOrNull(),
                searchQuery = any(),
                searchTarget = any(),
                searchCategory = anyOrNull(),
                modificationDate = anyOrNull(),
                creationDate = anyOrNull(),
                description = anyOrNull(),
                tag = anyOrNull(),
                useAndForTextQuery = any(),
                sensitivityFilter = anyOrNull(),
                favouriteOnly = eq(false),
            )
        ).thenReturn(filter)
        whenever(megaSearchPageMapper(any(), any())).thenReturn(searchPage)
        whenever(sortOrderIntMapper(any(), any())).thenReturn(0)
        cancelTokenProvider.stubCallToken(token)
        whenever(
            megaApiGateway.getChildren(
                filter = eq(filter),
                order = any(),
                megaCancelToken = eq(token),
                megaSearchPage = eq(searchPage),
            )
        ).thenReturn(megaNodes)
        whenever(megaLocalRoomGateway.getAllOfflineInfo()).thenReturn(emptyList())
        whenever(
            typedNodeMapper(
                megaNodes = any(),
                folderTypeData = anyOrNull(),
                offlineItems = anyOrNull(),
                fromFolderLink = any(),
                excludeSensitives = any(),
            )
        ).thenAnswer { invocation ->
            @Suppress("UNCHECKED_CAST")
            (invocation.arguments.first() as List<MegaNode>).map { mock<TypedNode>() }
        }
    }
}

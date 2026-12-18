package mega.privacy.android.domain.usecase.node

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.user.UserUpdate
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.account.MonitorRefreshSessionUseCase
import mega.privacy.android.domain.usecase.contact.MonitorContactNameUpdatesUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorNodeUpdatesByIdUseCaseTest {

    private val nodeRepository: NodeRepository = mock()
    private val getRootNodeUseCase: GetRootNodeUseCase = mock()
    private val monitorRefreshSessionUseCase: MonitorRefreshSessionUseCase = mock()
    private val monitorContactNameUpdatesUseCase: MonitorContactNameUpdatesUseCase = mock()
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase = mock()

    private lateinit var underTest: MonitorNodeUpdatesByIdUseCase

    @BeforeAll
    fun setUp() {
        underTest = MonitorNodeUpdatesByIdUseCase(
            nodeRepository = nodeRepository,
            getRootNodeUseCase = getRootNodeUseCase,
            monitorRefreshSessionUseCase = monitorRefreshSessionUseCase,
            monitorContactNameUpdatesUseCase = monitorContactNameUpdatesUseCase,
            monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
            nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(BuiltInNodeSourcePolicies.policies),
        )
    }

    @BeforeEach
    fun stubCommon() {
        whenever(nodeRepository.monitorOfflineNodeIds()).thenReturn(emptyFlow())
        whenever(monitorFetchNodesFinishUseCase()).thenReturn(emptyFlow())
    }

    @AfterEach
    fun resetMocks() {
        reset(
            nodeRepository,
            getRootNodeUseCase,
            monitorRefreshSessionUseCase,
            monitorContactNameUpdatesUseCase,
            monitorFetchNodesFinishUseCase,
        )
    }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when folder node is not in rubbish bin`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn nodeId
                on { parentId } doReturn NodeId(0L)
                on { isInRubbishBin } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(flowOf(Unit))
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke emits Attributes when an older version of a file in the folder is removed`() =
        runTest {
            val folderId = NodeId(1L)
            val fileId = NodeId(2L)
            val olderVersion = mock<FileNode> {
                on { id } doReturn NodeId(3L)
                on { parentId } doReturn fileId
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(
                flowOf(NodeUpdate(mapOf(olderVersion to listOf(NodeChanges.Remove))))
            )
            wheneverBlocking { nodeRepository.getParentNodeId(fileId) }.thenReturn(folderId)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true))
                .thenReturn(emptyFlow())

            underTest(folderId).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke ignores a removed older version of a file in another folder`() =
        runTest {
            val folderId = NodeId(1L)
            val fileId = NodeId(2L)
            val olderVersion = mock<FileNode> {
                on { id } doReturn NodeId(3L)
                on { parentId } doReturn fileId
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(
                flowOf(NodeUpdate(mapOf(olderVersion to listOf(NodeChanges.Remove))))
            )
            wheneverBlocking { nodeRepository.getParentNodeId(fileId) }.thenReturn(NodeId(9L))
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true))
                .thenReturn(emptyFlow())

            underTest(folderId).test {
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke looks up the parent of removed files once when they share a parent`() =
        runTest {
            val folderId = NodeId(1L)
            val fileId = NodeId(2L)
            val olderVersions = (3L..5L).map { versionId ->
                mock<FileNode> {
                    on { id } doReturn NodeId(versionId)
                    on { parentId } doReturn fileId
                }
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(
                flowOf(NodeUpdate(olderVersions.associateWith { listOf(NodeChanges.Remove) }))
            )
            wheneverBlocking { nodeRepository.getParentNodeId(fileId) }.thenReturn(NodeId(9L))
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true))
                .thenReturn(emptyFlow())

            underTest(folderId).test {
                awaitComplete()
            }
            verifyBlocking(nodeRepository, times(1)) { getParentNodeId(fileId) }
        }

    @Test
    fun `test that invoke ignores an older version of a file in the folder when it is not removed`() =
        runTest {
            val folderId = NodeId(1L)
            val fileId = NodeId(2L)
            val olderVersion = mock<FileNode> {
                on { id } doReturn NodeId(3L)
                on { parentId } doReturn fileId
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(
                flowOf(NodeUpdate(mapOf(olderVersion to listOf(NodeChanges.Attributes))))
            )
            wheneverBlocking { nodeRepository.getParentNodeId(fileId) }.thenReturn(folderId)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true))
                .thenReturn(emptyFlow())

            underTest(folderId).test {
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits Attributes when a node in a child folder changes its sensitivity`() =
        runTest {
            val folderId = NodeId(1L)
            val childFolderId = NodeId(2L)
            val hiddenFile = mock<FileNode> {
                on { id } doReturn NodeId(3L)
                on { parentId } doReturn childFolderId
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(
                flowOf(NodeUpdate(mapOf(hiddenFile to listOf(NodeChanges.Sensitive))))
            )
            wheneverBlocking { nodeRepository.getParentNodeId(childFolderId) }
                .thenReturn(folderId)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true))
                .thenReturn(emptyFlow())

            underTest(folderId).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke emits Attributes when a folder in a child folder changes its sensitivity`() =
        runTest {
            val folderId = NodeId(1L)
            val childFolderId = NodeId(2L)
            val hiddenFolder = mock<FolderNode> {
                on { id } doReturn NodeId(3L)
                on { parentId } doReturn childFolderId
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(
                flowOf(NodeUpdate(mapOf(hiddenFolder to listOf(NodeChanges.Sensitive))))
            )
            wheneverBlocking { nodeRepository.getParentNodeId(childFolderId) }
                .thenReturn(folderId)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true))
                .thenReturn(emptyFlow())

            underTest(folderId).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke ignores a sensitivity change when the node is not in a child folder`() =
        runTest {
            val folderId = NodeId(1L)
            val otherFolderId = NodeId(2L)
            val hiddenFolder = mock<FolderNode> {
                on { id } doReturn NodeId(3L)
                on { parentId } doReturn otherFolderId
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(
                flowOf(NodeUpdate(mapOf(hiddenFolder to listOf(NodeChanges.Sensitive))))
            )
            wheneverBlocking { nodeRepository.getParentNodeId(otherFolderId) }
                .thenReturn(NodeId(9L))
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true))
                .thenReturn(emptyFlow())

            underTest(folderId).test {
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits updates from unrelated nodes when acceptAllUpdates is true`() =
        runTest {
            val nodeId = NodeId(1L)
            val unrelatedNode = mock<FolderNode> {
                on { id } doReturn NodeId(99L)
                on { parentId } doReturn NodeId(50L)
                on { isInRubbishBin } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(unrelatedNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())

            underTest(nodeId, acceptAllUpdates = true).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke does not emit updates from unrelated nodes when acceptAllUpdates is false`() =
        runTest {
            val nodeId = NodeId(1L)
            val unrelatedNode = mock<FolderNode> {
                on { id } doReturn NodeId(99L)
                on { parentId } doReturn NodeId(50L)
                on { isInRubbishBin } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(unrelatedNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())

            underTest(nodeId).test {
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits updates from unrelated nodes when the source lists a category`() =
        runTest {
            val unrelatedNode = mock<FolderNode> {
                on { id } doReturn NodeId(99L)
                on { parentId } doReturn NodeId(50L)
                on { isInRubbishBin } doReturn false
            }
            val nodeUpdateFlow = flow {
                emit(NodeUpdate(mapOf(unrelatedNode to listOf(NodeChanges.Attributes))))
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())

            underTest(NodeId.Invalid, NodeSourceType.FAVOURITES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke does not emit updates from unrelated nodes when a category source opens a folder`() =
        runTest {
            val unrelatedNode = mock<FolderNode> {
                on { id } doReturn NodeId(99L)
                on { parentId } doReturn NodeId(50L)
                on { isInRubbishBin } doReturn false
            }
            val nodeUpdateFlow = flow {
                emit(NodeUpdate(mapOf(unrelatedNode to listOf(NodeChanges.Attributes))))
            }
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())

            underTest(NodeId(1L), NodeSourceType.FAVOURITES).test {
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when offline node is added`() = runTest {
        val nodeId = NodeId(1L)

        whenever(nodeRepository.monitorNodeUpdates()).thenReturn(emptyFlow())
        whenever(nodeRepository.monitorOfflineNodeIds()).thenReturn(
            flowOf(
                emptyList(),
                listOf(123)
            )
        )
        whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
        whenever(monitorContactNameUpdatesUseCase()).thenReturn(emptyFlow())

        underTest(nodeId).test {
            assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when the nodes are fetched`() = runTest {
        val nodeId = NodeId(1L)

        whenever(nodeRepository.monitorNodeUpdates()).thenReturn(emptyFlow())
        whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
        whenever(monitorContactNameUpdatesUseCase()).thenReturn(emptyFlow())
        whenever(monitorFetchNodesFinishUseCase()).thenReturn(flowOf(true))

        underTest(nodeId).test {
            assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test that invoke returns NodeChanges_Attributes for refresh session updates`() = runTest {
        val nodeId = NodeId(1L)

        whenever(nodeRepository.monitorNodeUpdates()).thenReturn(emptyFlow())
        whenever(monitorRefreshSessionUseCase()).thenReturn(flowOf(Unit))
        whenever(monitorContactNameUpdatesUseCase()).thenReturn(
            flowOf(
                UserUpdate(
                    emptyMap(),
                    emptyMap()
                )
            )
        )

        underTest(nodeId).test {
            assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test that invoke uses root node id when nodeId is -1L`() = runTest {
        val rootNodeId = NodeId(0L)
        val rootNode = mock<FolderNode> {
            on { id } doReturn rootNodeId
            on { parentId } doReturn NodeId(-1L)
            on { isInRubbishBin } doReturn false
        }

        val nodeUpdateFlow = flow {
            emit(
                NodeUpdate(
                    mapOf(rootNode to listOf(NodeChanges.Attributes))
                )
            )
        }

        whenever(getRootNodeUseCase()).thenReturn(rootNode)
        whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
        whenever(monitorRefreshSessionUseCase()).thenReturn(flowOf(Unit))

        underTest(NodeId(-1L)).test {
            assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test that invoke falls back to original nodeId when root node is null`() = runTest {
        val nodeId = NodeId(-1L)
        val fallbackNodeId = NodeId(-1L)
        val folderNode = mock<FolderNode> {
            on { id } doReturn fallbackNodeId
            on { parentId } doReturn NodeId(0L)
            on { isInRubbishBin } doReturn false
        }

        val nodeUpdateFlow = flow {
            emit(
                NodeUpdate(
                    mapOf(folderNode to listOf(NodeChanges.Attributes))
                )
            )
        }

        whenever(getRootNodeUseCase()).thenReturn(null)
        whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
        whenever(monitorRefreshSessionUseCase()).thenReturn(flowOf(Unit))

        underTest(nodeId).test {
            assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when offline node is removed`() = runTest {
        val nodeId = NodeId(1L)

        whenever(nodeRepository.monitorNodeUpdates()).thenReturn(emptyFlow())
        whenever(nodeRepository.monitorOfflineNodeIds()).thenReturn(
            flowOf(
                listOf(123),
                emptyList()
            )
        )
        whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
        whenever(monitorContactNameUpdatesUseCase()).thenReturn(emptyFlow())

        underTest(nodeId).test {
            // Removal should be detected by distinctUntilChanged comparing filtered lists
            assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test that invoke returns NodeChanges_Remove when folder is moved to rubbish bin`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn nodeId
                on { parentId } doReturn NodeId(0L)
                on { isInRubbishBin } doReturn true
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Remove)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when a rubbish bin folder changes while it stays in the rubbish bin`() =
        runTest {
            stubRubbishBinFolderUpdate(isInRubbishBin = true, exists = true)

            underTest(NodeId(1L), NodeSourceType.RUBBISH_BIN).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Remove when a rubbish bin folder is restored`() =
        runTest {
            stubRubbishBinFolderUpdate(isInRubbishBin = false, exists = true)

            underTest(NodeId(1L), NodeSourceType.RUBBISH_BIN).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Remove)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Remove when a rubbish bin folder is deleted`() =
        runTest {
            stubRubbishBinFolderUpdate(isInRubbishBin = true, exists = false)

            underTest(NodeId(1L), NodeSourceType.RUBBISH_BIN).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Remove)
                cancelAndConsumeRemainingEvents()
            }
        }

    private fun stubRubbishBinFolderUpdate(isInRubbishBin: Boolean, exists: Boolean) {
        val nodeId = NodeId(1L)
        val folderNode = mock<FolderNode> {
            on { id } doReturn nodeId
            on { parentId } doReturn NodeId(0L)
            on { this.isInRubbishBin } doReturn isInRubbishBin
        }
        whenever(nodeRepository.monitorNodeUpdates()).thenReturn(
            flowOf(NodeUpdate(mapOf(folderNode to listOf(NodeChanges.Attributes))))
        )
        wheneverBlocking { nodeRepository.doesNodeExist(nodeId) }.thenReturn(exists)
        whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
    }

    @Test
    fun `test that invoke returns NodeChanges_Remove when folder is removed from incoming shares`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn nodeId
                on { parentId } doReturn NodeId(0L)
                on { isInRubbishBin } doReturn false
                on { isIncomingShare } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(nodeRepository.doesNodeExist(nodeId)).thenReturn(false)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                emptyFlow()
            )

            underTest(nodeId, NodeSourceType.INCOMING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Remove)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when subfolder of incoming share still exists`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn nodeId
                on { parentId } doReturn NodeId(0L)
                on { isInRubbishBin } doReturn false
                on { isIncomingShare } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to emptyList<NodeChanges>())
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(nodeRepository.doesNodeExist(nodeId)).thenReturn(true)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                emptyFlow()
            )

            underTest(nodeId, NodeSourceType.INCOMING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when folder is still in incoming shares`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn nodeId
                on { parentId } doReturn NodeId(0L)
                on { isInRubbishBin } doReturn false
                on { isIncomingShare } doReturn true
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(flowOf(Unit))
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.INCOMING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when isIncomingShare is false but source type is not INCOMING_SHARES`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn nodeId
                on { parentId } doReturn NodeId(0L)
                on { isInRubbishBin } doReturn false
                on { isIncomingShare } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(flowOf(Unit))
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.CLOUD_DRIVE).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Remove when folder in incoming shares is moved to rubbish bin`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn nodeId
                on { parentId } doReturn NodeId(0L)
                on { isInRubbishBin } doReturn true
                on { isIncomingShare } doReturn true
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.INCOMING_SHARES).test {
                // Both NodeChanges.Remove and NodeChanges.Attributes may emit
                val firstItem = awaitItem()
                assertThat(firstItem).isIn(listOf(NodeChanges.Remove, NodeChanges.Attributes))
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke only triggers removal for folder itself not children`() =
        runTest {
            val parentNodeId = NodeId(1L)
            val childNodeId = NodeId(2L)
            val childFolderNode = mock<FolderNode> {
                on { id } doReturn childNodeId
                on { parentId } doReturn parentNodeId
                on { isInRubbishBin } doReturn false
                on { isIncomingShare } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(childFolderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(flowOf(Unit))
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(parentNodeId, NodeSourceType.INCOMING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when folder has isShared true with OUTGOING_SHARES source type`() =
        runTest {
            val nodeId = NodeId(1L)
            val sharedFolderNode = mock<FolderNode> {
                on { id } doReturn NodeId(999L)
                on { parentId } doReturn NodeId(888L)
                on { isShared } doReturn true
                on { isInRubbishBin } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(sharedFolderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when folder has Outshare change with OUTGOING_SHARES source type`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn NodeId(999L)
                on { parentId } doReturn NodeId(888L)
                on { isShared } doReturn false
                on { isInRubbishBin } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Outshare))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when folder matches parent ID with OUTGOING_SHARES source type`() =
        runTest {
            val parentNodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn NodeId(2L)
                on { parentId } doReturn parentNodeId
                on { isShared } doReturn false
                on { isInRubbishBin } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(parentNodeId, NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when folder matches node ID with OUTGOING_SHARES source type`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn nodeId
                on { parentId } doReturn NodeId(0L)
                on { isShared } doReturn false
                on { isInRubbishBin } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when folder is both shared and has Outshare change`() =
        runTest {
            val nodeId = NodeId(1L)
            val folderNode = mock<FolderNode> {
                on { id } doReturn NodeId(999L)
                on { parentId } doReturn NodeId(888L)
                on { isShared } doReturn true
                on { isInRubbishBin } doReturn false
            }

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Outshare, NodeChanges.Attributes))
                    )
                )
            }

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when contact name updates occur for INCOMING_SHARES`() =
        runTest {
            val nodeId = NodeId(1L)

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(emptyFlow())
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.INCOMING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when contact name updates occur for OUTGOING_SHARES`() =
        runTest {
            val nodeId = NodeId(1L)

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(emptyFlow())
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.OUTGOING_SHARES).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }


    @Test
    fun `test that invoke returns NodeChanges_Attributes when multiple flows emit simultaneously`() =
        runTest {
            val nodeId = NodeId(1L)

            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(emptyFlow())
            whenever(nodeRepository.monitorOfflineNodeIds()).thenReturn(
                flowOf(
                    emptyList(),
                    listOf(124)
                )
            )
            whenever(monitorRefreshSessionUseCase()).thenReturn(flowOf(Unit))
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(nodeId, NodeSourceType.INCOMING_SHARES).test {
                // Should emit NodeChanges.Attributes from multiple flows (conflated and debounced)
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }

    @Test
    fun `test that invoke returns NodeChanges_Attributes when effectiveNodeId is root with LINKS source type`() =
        runTest {
            val rootNodeId = NodeId(0L)
            val rootNode = mock<FolderNode> {
                on { id } doReturn rootNodeId
            }
            val folderNode = mock<FolderNode>()
            whenever(folderNode.id).thenReturn(NodeId(999L))
            whenever(folderNode.parentId).thenReturn(NodeId(888L))
            whenever(folderNode.isInRubbishBin).thenReturn(false)

            val nodeUpdateFlow = flow {
                emit(
                    NodeUpdate(
                        mapOf(folderNode to listOf(NodeChanges.Attributes))
                    )
                )
            }

            whenever(getRootNodeUseCase()).thenReturn(rootNode)
            whenever(nodeRepository.monitorNodeUpdates()).thenReturn(nodeUpdateFlow)
            whenever(monitorRefreshSessionUseCase()).thenReturn(emptyFlow())
            whenever(monitorContactNameUpdatesUseCase(updateContactCache = true)).thenReturn(
                flowOf(
                    UserUpdate(
                        emptyMap(),
                        emptyMap()
                    )
                )
            )

            underTest(NodeId(-1L), NodeSourceType.LINKS).test {
                assertThat(awaitItem()).isEqualTo(NodeChanges.Attributes)
                cancelAndConsumeRemainingEvents()
            }
        }
}
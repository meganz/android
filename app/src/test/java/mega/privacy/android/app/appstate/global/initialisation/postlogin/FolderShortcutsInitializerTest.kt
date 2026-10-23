package mega.privacy.android.app.appstate.global.initialisation.postlogin

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager
import mega.privacy.android.core.nodecomponents.shortcut.PinnedFolderShortcut
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class FolderShortcutsInitializerTest {

    private lateinit var underTest: FolderShortcutsInitializer

    private val folderShortcutManager = mock<FolderShortcutManager>()
    private val rootNodeExistsUseCase = mock<RootNodeExistsUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()
    private val nodeUpdates = MutableSharedFlow<NodeUpdate>()
    private val fetchNodesFinish = MutableSharedFlow<Boolean>()

    @BeforeAll
    fun setUp() {
        val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase> {
            whenever(it()).thenReturn(nodeUpdates)
        }
        val monitorFetchNodesFinishUseCase = mock<MonitorFetchNodesFinishUseCase> {
            whenever(it()).thenReturn(fetchNodesFinish)
        }
        underTest = FolderShortcutsInitializer(
            folderShortcutManager = folderShortcutManager,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
            rootNodeExistsUseCase = rootNodeExistsUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() = runTest {
        reset(folderShortcutManager, rootNodeExistsUseCase, getNodeByIdUseCase, getMyUserHandleUseCase)
        whenever(rootNodeExistsUseCase()).thenReturn(true)
        whenever(getMyUserHandleUseCase()).thenReturn(MY_ACCOUNT)
    }

    @Test
    fun `test that invoke does nothing when no folder shortcut is pinned`() = runTest {
        whenever(folderShortcutManager.pinnedFolders()).thenReturn(emptyList())

        val job = launch { underTest("session", false) }
        advanceUntilIdle()

        verifyNoInteractions(getNodeByIdUseCase, getMyUserHandleUseCase)
        verify(folderShortcutManager, never()).disable(any())
        verify(folderShortcutManager, never()).enable(any())
        job.cancel()
    }

    @Test
    fun `test that invoke reconciles a folder pinned after login when it is removed`() = runTest {
        val folder = folderNode()
        whenever(folderShortcutManager.pinnedFolders()).thenReturn(emptyList(), listOf(enabledShortcut))
        whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(null)

        val job = launch { underTest("session", false) }
        advanceUntilIdle()
        verify(folderShortcutManager, never()).disable(any())

        nodeUpdates.emit(NodeUpdate(mapOf(folder to listOf(NodeChanges.Remove))))
        advanceUntilIdle()

        verify(folderShortcutManager).disable(FOLDER_ID)
        job.cancel()
    }

    @Test
    fun `test that invoke waits for fetch nodes to finish when root node does not exist yet`() =
        runTest {
            whenever(rootNodeExistsUseCase()).thenReturn(false)
            whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(enabledShortcut))
            whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(null)

            val job = launch { underTest("session", false) }
            advanceUntilIdle()
            verifyNoInteractions(getNodeByIdUseCase)
            verify(folderShortcutManager, never()).disable(any())

            fetchNodesFinish.emit(true)
            advanceUntilIdle()

            verify(folderShortcutManager).disable(FOLDER_ID)
            job.cancel()
        }

    @Test
    fun `test that invoke disables pinned shortcut when folder does not exist`() = runTest {
        whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(enabledShortcut))
        whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(null)

        val job = launch { underTest("session", false) }
        advanceUntilIdle()

        verify(folderShortcutManager).disable(FOLDER_ID)
        job.cancel()
    }

    @Test
    fun `test that invoke keeps a shortcut from another account untouched`() = runTest {
        whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(otherAccountShortcut))
        whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(null)

        val job = launch { underTest("session", false) }
        advanceUntilIdle()

        verifyNoInteractions(getNodeByIdUseCase)
        verify(folderShortcutManager, never()).disable(any())
        verify(folderShortcutManager, never()).enable(any())
        job.cancel()
    }

    @Test
    fun `test that invoke reconciles a shortcut pinned before accounts were recorded`() =
        runTest {
            val folder = folderNode()
            whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(untaggedShortcut))
            whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(folder)

            val job = launch { underTest("session", false) }
            advanceUntilIdle()

            verify(folderShortcutManager).syncLabel(folder)
            job.cancel()
        }

    @Test
    fun `test that invoke does not disable again when shortcut is already disabled`() = runTest {
        whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(disabledShortcut))
        whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(null)

        val job = launch { underTest("session", false) }
        advanceUntilIdle()

        verify(folderShortcutManager, never()).disable(any())
        job.cancel()
    }

    @Test
    fun `test that invoke re-enables disabled shortcut and syncs label when folder is available`() =
        runTest {
            val folder = folderNode()
            whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(disabledShortcut))
            whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(folder)

            val job = launch { underTest("session", false) }
            advanceUntilIdle()

            verify(folderShortcutManager).enable(folder)
            verify(folderShortcutManager).syncLabel(folder)
            verify(folderShortcutManager, never()).disable(any())
            job.cancel()
        }

    @Test
    fun `test that invoke reconciles again when a folder is removed`() = runTest {
        val folder = folderNode()
        whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(enabledShortcut))
        whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(folder, null)

        val job = launch { underTest("session", false) }
        advanceUntilIdle()
        verify(folderShortcutManager, never()).disable(any())

        nodeUpdates.emit(NodeUpdate(mapOf(folder to listOf(NodeChanges.Remove))))
        advanceUntilIdle()

        verify(folderShortcutManager).disable(FOLDER_ID)
        job.cancel()
    }

    @Test
    fun `test that invoke ignores node updates that only touch files`() = runTest {
        val folder = folderNode()
        whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(enabledShortcut))
        whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(folder)

        val job = launch { underTest("session", false) }
        advanceUntilIdle()

        nodeUpdates.emit(NodeUpdate(mapOf(mock<TypedFileNode>() to listOf(NodeChanges.Remove))))
        advanceUntilIdle()

        verify(folderShortcutManager, times(1)).pinnedFolders()
        job.cancel()
    }

    @Test
    fun `test that invoke ignores folder updates that do not affect shortcuts`() = runTest {
        val folder = folderNode()
        whenever(folderShortcutManager.pinnedFolders()).thenReturn(listOf(enabledShortcut))
        whenever(getNodeByIdUseCase(FOLDER_ID)).thenReturn(folder)

        val job = launch { underTest("session", false) }
        advanceUntilIdle()

        nodeUpdates.emit(NodeUpdate(mapOf(folder to listOf(NodeChanges.Parent))))
        advanceUntilIdle()

        verify(folderShortcutManager, times(1)).pinnedFolders()
        job.cancel()
    }

    private fun folderNode(): TypedFolderNode = mock<TypedFolderNode> {
        on { id } doReturn FOLDER_ID
        on { name } doReturn "Documents"
    }

    private companion object {
        const val MY_ACCOUNT = 42L
        const val OTHER_ACCOUNT = 43L
        val FOLDER_ID = NodeId(1234L)
        val enabledShortcut = PinnedFolderShortcut(
            folderId = FOLDER_ID,
            accountHandle = MY_ACCOUNT,
            isEnabled = true,
        )
        val disabledShortcut = PinnedFolderShortcut(
            folderId = FOLDER_ID,
            accountHandle = MY_ACCOUNT,
            isEnabled = false,
        )
        val otherAccountShortcut = PinnedFolderShortcut(
            folderId = FOLDER_ID,
            accountHandle = OTHER_ACCOUNT,
            isEnabled = true,
        )
        val untaggedShortcut = PinnedFolderShortcut(
            folderId = FOLDER_ID,
            accountHandle = null,
            isEnabled = true,
        )
    }
}

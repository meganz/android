package mega.privacy.android.core.nodecomponents.menu.menuitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.SyncMenuAction
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.camerauploads.GetPrimarySyncHandleUseCase
import mega.privacy.android.domain.usecase.camerauploads.GetSecondaryFolderNodeUseCase
import mega.privacy.android.domain.usecase.chat.GetMyChatsFilesFolderIdUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncBottomSheetMenuItemTest {

    private val getPrimarySyncHandleUseCase = mock<GetPrimarySyncHandleUseCase>()
    private val getSecondaryFolderNodeUseCase = mock<GetSecondaryFolderNodeUseCase>()
    private val getMyChatsFilesFolderIdUseCase = mock<GetMyChatsFilesFolderIdUseCase>()
    private val underTest = SyncBottomSheetMenuItem(
        menuAction = SyncMenuAction(),
        getCameraUploadsFolderHandleUseCase = getPrimarySyncHandleUseCase,
        getMediaUploadsFolderHandleUseCase = getSecondaryFolderNodeUseCase,
        getMyChatsFilesFolderIdUseCase = getMyChatsFilesFolderIdUseCase,
    )

    @BeforeEach
    fun resetMocks() = runTest {
        reset(getPrimarySyncHandleUseCase, getSecondaryFolderNodeUseCase, getMyChatsFilesFolderIdUseCase)
        whenever(getPrimarySyncHandleUseCase()).thenReturn(-1L)
        whenever(getSecondaryFolderNodeUseCase()).thenReturn(null)
        whenever(getMyChatsFilesFolderIdUseCase()).thenReturn(null)
    }

    @Test
    fun `test that shouldDisplay returns true for a folder that is not synced`() = runTest {
        assertThat(shouldDisplay(node = folder())).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false when the folder is in Backups`() = runTest {
        assertThat(shouldDisplay(node = folder(), isInBackups = true)).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when the folder is already synced`() = runTest {
        assertThat(shouldDisplay(node = folder(isSynced = true))).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when the folder is the camera uploads folder`() =
        runTest {
            whenever(getPrimarySyncHandleUseCase()).thenReturn(FOLDER_HANDLE)

            assertThat(shouldDisplay(node = folder())).isFalse()
        }

    @Test
    fun `test that shouldDisplay returns false for a file`() = runTest {
        assertThat(shouldDisplay(node = mock<TypedFileNode>())).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when offline`() = runTest {
        assertThat(shouldDisplay(node = folder(), isConnected = false)).isFalse()
    }

    private fun folder(isSynced: Boolean = false) = mock<TypedFolderNode> {
        on { id }.thenReturn(NodeId(FOLDER_HANDLE))
        on { this.isSynced }.thenReturn(isSynced)
        on { isTakenDown }.thenReturn(false)
        on { isNodeKeyDecrypted }.thenReturn(true)
        on { isS4Container }.thenReturn(false)
    }

    private suspend fun shouldDisplay(
        node: TypedNode,
        isInBackups: Boolean = false,
        isConnected: Boolean = true,
    ) = underTest.shouldDisplay(
        isNodeInRubbish = false,
        accessPermission = null,
        isInBackups = isInBackups,
        node = node,
        isConnected = isConnected,
        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
    )

    companion object {
        private const val FOLDER_HANDLE = 123L
    }
}

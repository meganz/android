package mega.privacy.android.core.nodecomponents.menu.menuitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToHomeScreenMenuAction
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AddToHomeScreenBottomSheetMenuItemTest {

    private val folderShortcutManager = mock<FolderShortcutManager>()

    private val underTest = AddToHomeScreenBottomSheetMenuItem(
        menuAction = mock<AddToHomeScreenMenuAction>(),
        folderShortcutManager = folderShortcutManager,
    )

    @BeforeEach
    fun resetMocks() {
        reset(folderShortcutManager)
        whenever(folderShortcutManager.isPinSupported()).thenReturn(true)
    }

    @Test
    fun `test that shouldDisplay returns true when node is a folder that can be pinned`() =
        runTest {
            val result = underTest.shouldDisplay(
                isNodeInRubbish = false,
                accessPermission = null,
                isInBackups = false,
                node = folderNode(),
                isConnected = true,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            )

            assertThat(result).isTrue()
        }

    @Test
    fun `test that shouldDisplay returns false when node is a file`() = runTest {
        val node = mock<TypedFileNode> {
            on { isTakenDown } doReturn false
            on { isNodeKeyDecrypted } doReturn true
        }

        val result = underTest.shouldDisplay(
            isNodeInRubbish = false,
            accessPermission = null,
            isInBackups = false,
            node = node,
            isConnected = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when node is in rubbish`() = runTest {
        val result = underTest.shouldDisplay(
            isNodeInRubbish = true,
            accessPermission = null,
            isInBackups = false,
            node = folderNode(),
            isConnected = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when node is taken down`() = runTest {
        val result = underTest.shouldDisplay(
            isNodeInRubbish = false,
            accessPermission = null,
            isInBackups = false,
            node = folderNode(isTakenDown = true),
            isConnected = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when node key is not decrypted`() = runTest {
        val result = underTest.shouldDisplay(
            isNodeInRubbish = false,
            accessPermission = null,
            isInBackups = false,
            node = folderNode(isNodeKeyDecrypted = false),
            isConnected = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when launcher does not support pinning`() =
        runTest {
            whenever(folderShortcutManager.isPinSupported()).thenReturn(false)

            val result = underTest.shouldDisplay(
                isNodeInRubbish = false,
                accessPermission = null,
                isInBackups = false,
                node = folderNode(),
                isConnected = true,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            )

            assertThat(result).isFalse()
        }

    private fun folderNode(
        isTakenDown: Boolean = false,
        isNodeKeyDecrypted: Boolean = true,
    ) = mock<TypedFolderNode> {
        on { this.isTakenDown } doReturn isTakenDown
        on { this.isNodeKeyDecrypted } doReturn isNodeKeyDecrypted
    }
}

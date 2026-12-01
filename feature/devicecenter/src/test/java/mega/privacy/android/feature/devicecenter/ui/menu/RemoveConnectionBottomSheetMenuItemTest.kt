package mega.privacy.android.feature.devicecenter.ui.menu

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER_OTHER_DEVICE
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class RemoveConnectionBottomSheetMenuItemTest {

    private val underTest = RemoveConnectionBottomSheetMenuItem(RemoveConnectionMenuAction())

    @Test
    fun `test that shouldDisplay returns true for a folder of another device`() = runTest {
        assertThat(shouldDisplay()).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false for a folder of this device`() = runTest {
        assertThat(shouldDisplay(sourceType = NodeSourceType.DEVICE_CENTER)).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false for a folder that syncs on this device`() =
        runTest {
            assertThat(shouldDisplay(node = folder(isSynced = true))).isFalse()
        }

    @Test
    fun `test that shouldDisplay returns false when offline`() = runTest {
        assertThat(shouldDisplay(isConnected = false)).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when the folder is in the rubbish bin`() =
        runTest {
            assertThat(shouldDisplay(isNodeInRubbish = true)).isFalse()
        }

    @Test
    fun `test that shouldDisplay returns false for a file`() = runTest {
        assertThat(shouldDisplay(node = mock<TypedFileNode>())).isFalse()
    }

    private fun folder(isSynced: Boolean = false) = mock<TypedFolderNode> {
        on { this.isSynced }.thenReturn(isSynced)
    }

    private suspend fun shouldDisplay(
        node: TypedNode = folder(),
        isConnected: Boolean = true,
        isNodeInRubbish: Boolean = false,
        sourceType: NodeSourceType = NodeSourceType.DEVICE_CENTER_OTHER_DEVICE,
    ) = underTest.shouldDisplay(
        isNodeInRubbish = isNodeInRubbish,
        accessPermission = null,
        isInBackups = true,
        node = node,
        isConnected = isConnected,
        nodeSourceType = sourceType,
    )
}

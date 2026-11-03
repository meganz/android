package mega.privacy.android.feature.zipbrowser.menu

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.SaveToMegaMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CopyToMegaBottomSheetMenuItemTest {

    private val underTest = CopyToMegaBottomSheetMenuItem(menuAction = CopyToMegaMenuAction())

    @Test
    fun `test that shouldDisplay returns true for a file entry of a zip file`() = runTest {
        assertThat(shouldDisplay(mock<ZipEntryTypedFileNode>())).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false for a folder entry of a zip file`() = runTest {
        assertThat(shouldDisplay(mock<ZipEntryTypedFolderNode>())).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false for a cloud file`() = runTest {
        assertThat(shouldDisplay(mock<TypedFileNode>())).isFalse()
    }

    @Test
    fun `test that the menu action is handled as a save to MEGA action`() {
        assertThat(underTest.menuAction).isInstanceOf(SaveToMegaMenuAction::class.java)
    }

    @Test
    fun `test that the menu action has its own test tag`() {
        assertThat(underTest.menuAction.testTag).isNotEqualTo(SaveToMegaMenuAction().testTag)
    }

    private suspend fun shouldDisplay(node: TypedNode) = underTest.shouldDisplay(
        isNodeInRubbish = false,
        accessPermission = null,
        isInBackups = false,
        node = node,
        isConnected = true,
        nodeSourceType = NodeSourceType.ZIP_BROWSER,
    )
}

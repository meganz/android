package mega.privacy.android.core.nodecomponents.menu.menuitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.di.NodeActionsBottomSheetModule
import mega.privacy.android.core.nodecomponents.menu.menuaction.ShareMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OfflineShareBottomSheetMenuItemTest {

    private val underTest = OfflineShareBottomSheetMenuItem(menuAction = mock<ShareMenuAction>())

    @ParameterizedTest(name = "node {0} - isConnected {1} - expected {2}")
    @MethodSource("provideTestParameters")
    fun `test that shouldDisplay returns the expected visibility`(
        node: TypedNode,
        isConnected: Boolean,
        expected: Boolean,
    ) = runTest {
        val result = underTest.shouldDisplay(
            isNodeInRubbish = false,
            accessPermission = null,
            isInBackups = false,
            node = node,
            isConnected = isConnected,
            nodeSourceType = NodeSourceType.OFFLINE,
        )

        assertThat(result).isEqualTo(expected)
    }

    private fun provideTestParameters() = Stream.of(
        Arguments.of(fileNode(isTakenDown = false), false, true),
        Arguments.of(fileNode(isTakenDown = false), true, true),
        Arguments.of(fileNode(isTakenDown = true), true, false),
        Arguments.of(folderNode(isTakenDown = false), true, true),
        Arguments.of(folderNode(isTakenDown = false), false, false),
        Arguments.of(folderNode(isTakenDown = true), true, false),
    )

    @Test
    fun `test that the offline bottom sheet options contain the offline share item and not the cloud share item`() {
        val options = NodeActionsBottomSheetModule.provideOfflineBottomSheetOptions(
            infoMenuAction = mock(),
            openWithMenuAction = mock(),
            shareMenuAction = underTest,
            downloadMenuAction = mock(),
            removeOfflineMenuAction = mock(),
        )

        assertThat(options).contains(underTest)
        assertThat(options.filterIsInstance<ShareBottomSheetMenuItem>()).isEmpty()
    }

    private fun fileNode(isTakenDown: Boolean) = mock<TypedFileNode> {
        on { this.isTakenDown } doReturn isTakenDown
    }

    private fun folderNode(isTakenDown: Boolean) = mock<TypedFolderNode> {
        on { this.isTakenDown } doReturn isTakenDown
    }
}

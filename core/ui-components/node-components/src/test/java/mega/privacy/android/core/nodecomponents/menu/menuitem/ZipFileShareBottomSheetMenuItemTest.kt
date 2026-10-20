package mega.privacy.android.core.nodecomponents.menu.menuitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.di.NodeActionsBottomSheetModule
import mega.privacy.android.core.nodecomponents.menu.menuaction.ShareMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipFileShareBottomSheetMenuItemTest {

    private val underTest = ZipFileShareBottomSheetMenuItem(menuAction = mock<ShareMenuAction>())

    @ParameterizedTest(name = "isTakenDown {0}")
    @ValueSource(booleans = [true, false])
    fun `test that shouldDisplay returns true only when the node is not taken down`(
        isTakenDown: Boolean,
    ) = runTest {
        val node = mock<TypedFileNode> {
            on { this.isTakenDown } doReturn isTakenDown
        }

        val result = underTest.shouldDisplay(
            isNodeInRubbish = false,
            accessPermission = null,
            isInBackups = false,
            node = node,
            isConnected = false,
            nodeSourceType = NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
        )

        assertThat(result).isEqualTo(!isTakenDown)
    }

    @Test
    fun `test that the zip file bottom sheet options contain the zip file share item and not the cloud share item`() {
        val options = NodeActionsBottomSheetModule.provideVideoPlayerZipFileOptions(
            downloadMenuAction = mock(),
            shareMenuAction = underTest,
        )

        assertThat(options).contains(underTest)
        assertThat(options.filterIsInstance<ShareBottomSheetMenuItem>()).isEmpty()
    }
}

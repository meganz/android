package mega.privacy.android.core.nodecomponents.action.eventhandler

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.nodecomponents.menu.menuaction.CopyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.MoveMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.mobile.analytics.event.CloudDriveCopyMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionMoveMenuToolbarEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeOptionsActionEventSenderTest {

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()
    }

    private lateinit var underTest: NodeOptionsActionEventSender
    private val nodeOptionsActionEventMapper = mock<NodeOptionsActionEventMapper>()

    @BeforeEach
    fun setUp() {
        underTest = NodeOptionsActionEventSender(nodeOptionsActionEventMapper)
    }

    @AfterEach
    fun resetMocks() {
        reset(nodeOptionsActionEventMapper)
    }

    @Test
    fun `test that invoke tracks the mapped event when the mapper returns an event`() {
        val action = mock<CopyMenuAction>()
        whenever(
            nodeOptionsActionEventMapper(
                action,
                NodeSourceType.CLOUD_DRIVE,
                NodeMenuActionSource.BottomSheet
            )
        ).thenReturn(CloudDriveCopyMenuItemEvent)

        underTest(action, NodeSourceType.CLOUD_DRIVE, NodeMenuActionSource.BottomSheet)

        assertThat(analyticsExtension.events).containsExactly(CloudDriveCopyMenuItemEvent)
    }

    @Test
    fun `test that invoke does not track an event when the mapper returns null`() {
        val action = mock<CopyMenuAction>()
        whenever(
            nodeOptionsActionEventMapper(
                action,
                NodeSourceType.HOME,
                NodeMenuActionSource.BottomSheet
            )
        ).thenReturn(null)

        underTest(action, NodeSourceType.HOME, NodeMenuActionSource.BottomSheet)

        assertThat(analyticsExtension.events).isEmpty()
    }

    @Test
    fun `test that invoke tracks each event in order when it is called more than once`() {
        val copyAction = mock<CopyMenuAction>()
        val moveAction = mock<MoveMenuAction>()
        whenever(
            nodeOptionsActionEventMapper(
                copyAction,
                NodeSourceType.CLOUD_DRIVE,
                NodeMenuActionSource.BottomSheet
            )
        ).thenReturn(CloudDriveCopyMenuItemEvent)
        whenever(
            nodeOptionsActionEventMapper(
                moveAction,
                NodeSourceType.CLOUD_DRIVE,
                NodeMenuActionSource.SelectionToolbar
            )
        ).thenReturn(CloudDriveSelectionMoveMenuToolbarEvent)

        underTest(copyAction, NodeSourceType.CLOUD_DRIVE, NodeMenuActionSource.BottomSheet)
        underTest(moveAction, NodeSourceType.CLOUD_DRIVE, NodeMenuActionSource.SelectionToolbar)

        assertThat(analyticsExtension.events)
            .containsExactly(CloudDriveCopyMenuItemEvent, CloudDriveSelectionMoveMenuToolbarEvent)
            .inOrder()
    }
}

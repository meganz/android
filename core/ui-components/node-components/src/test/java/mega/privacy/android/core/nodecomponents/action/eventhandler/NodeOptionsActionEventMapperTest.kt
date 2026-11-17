package mega.privacy.android.core.nodecomponents.action.eventhandler

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.nodecomponents.action.eventhandler.mapper.CloudDriveActionEventMapper
import mega.privacy.android.core.nodecomponents.menu.menuaction.CopyMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.mobile.analytics.event.CloudDriveCopyMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionCopyMenuToolbarEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeOptionsActionEventMapperTest {

    private lateinit var underTest: NodeOptionsActionEventMapper
    private val cloudDriveActionEventMapper = mock<CloudDriveActionEventMapper>()

    @BeforeEach
    fun setUp() {
        underTest = NodeOptionsActionEventMapper(cloudDriveActionEventMapper)
    }

    @AfterEach
    fun resetMocks() {
        reset(cloudDriveActionEventMapper)
    }

    @Test
    fun `test that invoke returns the Cloud Drive bottom sheet event when the node source is CLOUD_DRIVE and the source is BottomSheet`() {
        val action = mock<CopyMenuAction>()
        whenever(cloudDriveActionEventMapper(action, NodeMenuActionSource.BottomSheet))
            .thenReturn(CloudDriveCopyMenuItemEvent)

        val result =
            underTest(action, NodeSourceType.CLOUD_DRIVE, NodeMenuActionSource.BottomSheet)

        assertThat(result).isEqualTo(CloudDriveCopyMenuItemEvent)
    }

    @Test
    fun `test that invoke returns the Cloud Drive selection toolbar event when the node source is CLOUD_DRIVE and the source is SelectionToolbar`() {
        val action = mock<CopyMenuAction>()
        whenever(cloudDriveActionEventMapper(action, NodeMenuActionSource.SelectionToolbar))
            .thenReturn(CloudDriveSelectionCopyMenuToolbarEvent)

        val result =
            underTest(action, NodeSourceType.CLOUD_DRIVE, NodeMenuActionSource.SelectionToolbar)

        assertThat(result).isEqualTo(CloudDriveSelectionCopyMenuToolbarEvent)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(NodeMenuActionSource::class)
    fun `test that invoke returns null when the node source is HOME`(
        source: NodeMenuActionSource,
    ) {
        val action = mock<CopyMenuAction>()
        whenever(cloudDriveActionEventMapper(action, source))
            .thenReturn(CloudDriveCopyMenuItemEvent)

        assertThat(underTest(action, NodeSourceType.HOME, source)).isNull()
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(NodeMenuActionSource::class)
    fun `test that invoke returns null when the node source is null`(
        source: NodeMenuActionSource,
    ) {
        val action = mock<CopyMenuAction>()
        whenever(cloudDriveActionEventMapper(action, source))
            .thenReturn(CloudDriveCopyMenuItemEvent)

        assertThat(underTest(action, null, source)).isNull()
    }
}

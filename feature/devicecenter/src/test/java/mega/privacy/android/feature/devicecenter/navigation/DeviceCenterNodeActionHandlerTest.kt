package mega.privacy.android.feature.devicecenter.navigation

import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.menu.menuaction.InfoMenuAction
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.feature.devicecenter.ui.menu.RemoveConnectionMenuAction
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class DeviceCenterNodeActionHandlerTest {

    private val base = mock<(MenuAction, TypedNode) -> Unit>()
    private val onRemoveConnection = mock<(NodeId) -> Unit>()
    private val node = mock<TypedFolderNode> { on { id } doReturn NodeId(42L) }
    private val underTest = deviceCenterNodeActionHandler(
        baseHandler = SingleNodeActionHandler(base),
        onRemoveConnection = onRemoveConnection,
    )

    @Test
    fun `test that Remove connection is sent to Device centre and never to the base handler`() {
        underTest(RemoveConnectionMenuAction(), node)

        verify(onRemoveConnection).invoke(NodeId(42L))
        verify(base, never()).invoke(any(), any())
    }

    @Test
    fun `test that another action is sent to the base handler`() {
        val action = InfoMenuAction()

        underTest(action, node)

        verify(base).invoke(action, node)
        verify(onRemoveConnection, never()).invoke(any())
    }
}

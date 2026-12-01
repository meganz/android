package mega.privacy.android.core.nodecomponents.menu.menuitem

import kotlinx.coroutines.withTimeoutOrNull
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveBackupFolderMenuAction
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.usecase.backup.IsDeconfiguredBackupFolderUseCase
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Shows the option only when the check gives a clear "not in use", because the dialog it opens
 * can delete the folder permanently. Offline, a failed check or a timeout hides the option. The
 * timeout is necessary because the sheet waits for each item and the check reads the server.
 */
class RemoveBackupFolderBottomSheetMenuItem @Inject constructor(
    override val menuAction: RemoveBackupFolderMenuAction,
    private val isDeconfiguredBackupFolderUseCase: IsDeconfiguredBackupFolderUseCase,
) : NodeBottomSheetMenuItem<MenuActionWithIcon> {
    override suspend fun shouldDisplay(
        isNodeInRubbish: Boolean,
        accessPermission: AccessPermission?,
        isInBackups: Boolean,
        node: TypedNode,
        isConnected: Boolean,
        nodeSourceType: NodeSourceType,
    ): Boolean = isConnected && !isNodeInRubbish && isInBackups &&
        withTimeoutOrNull(LOOKUP_TIMEOUT) {
            runCatching { isDeconfiguredBackupFolderUseCase(node) }
                .logAndSwallowExceptions()
                .getOrNull()
        } == true

    override val groupId = 9

    companion object {
        internal val LOOKUP_TIMEOUT = 2.seconds
    }
}

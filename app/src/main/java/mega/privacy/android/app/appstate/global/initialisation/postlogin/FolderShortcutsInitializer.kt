package mega.privacy.android.app.appstate.global.initialisation.postlogin

import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import mega.privacy.android.core.nodecomponents.shortcut.FolderShortcutManager
import mega.privacy.android.core.nodecomponents.shortcut.PinnedFolderShortcut
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.navigation.contract.initialisation.initialisers.PostLoginInitialiser
import timber.log.Timber
import javax.inject.Inject

/**
 * Keeps the Home screen folder shortcuts of the logged-in account in sync with the node tree:
 * disables shortcuts whose folder no longer exists, enables them again when the folder exists
 * again, and refreshes their labels after a rename. Shortcuts pinned from another account are
 * not changed, because their folders still exist in that account. Runs once the node tree is
 * available, then on every relevant node update, so a folder pinned later in the session is
 * also reconciled.
 */
class FolderShortcutsInitializer @Inject constructor(
    private val folderShortcutManager: FolderShortcutManager,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    private val rootNodeExistsUseCase: RootNodeExistsUseCase,
    private val getNodeByIdUseCase: GetNodeByIdUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
) : PostLoginInitialiser {

    override suspend fun invoke(session: String, isFastLogin: Boolean) {
        awaitNodeTree()
        reconcile()
        monitorNodeUpdatesUseCase()
            .filter { it.touchesFolders() }
            .catch { Timber.e(it, "Error monitoring node updates in FolderShortcutsInitializer") }
            .collectLatest { reconcile() }
    }

    /**
     * Post-login initialisers can start before fetch nodes completes, and a node lookup on an
     * empty tree would wrongly disable every shortcut.
     */
    private suspend fun awaitNodeTree() {
        monitorFetchNodesFinishUseCase()
            .onStart { emit(rootNodeExistsUseCase()) }
            .filter { it }
            .first()
    }

    private fun NodeUpdate.touchesFolders() = changes.any { (node, nodeChanges) ->
        node is FolderNode && nodeChanges.any { it in relevantChanges }
    }

    private suspend fun reconcile() {
        val pinned = folderShortcutManager.pinnedFolders().ifEmpty { return }
        val myAccount = runCatching { getMyUserHandleUseCase() }
            .onFailure { Timber.e(it, "Error reading the account for folder shortcuts") }
            .getOrNull() ?: return
        pinned
            .filter { it.accountHandle == null || it.accountHandle == myAccount }
            .forEach { shortcut ->
                runCatching { reconcile(shortcut) }
                    .onFailure { Timber.e(it, "Error reconciling folder shortcut $shortcut") }
            }
    }

    private suspend fun reconcile(shortcut: PinnedFolderShortcut) {
        val folder = getNodeByIdUseCase(shortcut.folderId) as? TypedFolderNode
        if (folder == null) {
            if (shortcut.isEnabled) folderShortcutManager.disable(shortcut.folderId)
            return
        }
        if (!shortcut.isEnabled) folderShortcutManager.enable(folder)
        folderShortcutManager.syncLabel(folder)
    }

    private companion object {
        val relevantChanges = setOf(
            NodeChanges.Remove,
            NodeChanges.Name,
            NodeChanges.Inshare,
        )
    }
}

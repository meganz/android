package mega.privacy.android.shared.nodes.dialog.batchrename

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-local handoff for the handles of the nodes to rename. The handles are not in
 * [BatchRenameDialogNavKey], because a selection of thousands of nodes in the saved back stack can
 * cause a `TransactionTooLargeException`.
 *
 * The caller must [put] the handles under a launch id before it navigates to
 * [BatchRenameDialogNavKey] with that id. [BatchRenameViewModel] [consume]s them when it is
 * created. The holder is in memory only, so it is empty after process death and the dialog then
 * closes.
 */
@Singleton
class BatchRenameLaunchSourceHolder @Inject constructor() {
    private val sources = ConcurrentHashMap<String, List<Long>>()

    /**
     * Stores [nodeIds] under [launchId]. Replaces the handles that are stored under the same id.
     */
    fun put(launchId: String, nodeIds: List<Long>) {
        sources[launchId] = nodeIds
    }

    /**
     * Removes and returns the handles that are stored under [launchId], or null when there are none.
     */
    fun consume(launchId: String): List<Long>? = sources.remove(launchId)
}

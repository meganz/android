package mega.privacy.android.domain.usecase.node.batchrename

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameResult
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameRule
import mega.privacy.android.domain.usecase.node.NodeExistsInCurrentLocationUseCase
import mega.privacy.android.domain.usecase.node.RenameNodeUseCase
import javax.inject.Inject

/**
 * Renames a list of nodes with one [BatchRenameRule].
 *
 * If a new name is already used in the same folder, the use case adds a counter to the base
 * name ("Holiday (1).jpg"), as the other rename conflicts in the app do.
 *
 * The use case sends all renames at the same time, because the SDK puts the requests that wait
 * into one server request. In a test, 100 nodes took about 1 s this way and 74 s one by one.
 * A name that another node in the batch has now is free only after that node is renamed. For this
 * reason, a node that takes such a name waits for the rename of the other node, so that "x.jpg"
 * can become "x_1.jpg" while "x_1.jpg" becomes "x_1_1.jpg". If the other rename fails, the node
 * gets a counter.
 */
class BatchRenameNodesUseCase @Inject constructor(
    private val getBatchRenameNameUseCase: GetBatchRenameNameUseCase,
    private val nodeExistsInCurrentLocationUseCase: NodeExistsInCurrentLocationUseCase,
    private val renameNodeUseCase: RenameNodeUseCase,
) {

    /**
     * Invoke
     *
     * @param nodes Nodes to rename
     * @param rule The rule that creates the new names
     * @return Number of renamed, failed and unchanged nodes
     */
    suspend operator fun invoke(
        nodes: List<Node>,
        rule: BatchRenameRule,
    ): BatchRenameResult = coroutineScope {
        val candidates = nodes.map { node ->
            node to getBatchRenameNameUseCase(
                name = node.name,
                isFolder = node is FolderNode,
                rule = rule,
            )
        }
        val (unchanged, changed) = candidates.partition { (node, newName) -> node.name == newName }
        val names = BatchNames(unchanged.map { it.first }, changed.map { it.first })

        val renames = mutableMapOf<NodeId, Deferred<Outcome>>()
        orderByNameDependency(changed).forEach { (node, newName) ->
            val planned = runCatchingNonCancellation { names.claimPlannedName(node, newName) }
            val holderRename = planned?.holderId?.let { renames[it] }
            renames[node.id] = async {
                planned ?: return@async Outcome.Failed
                runCatchingNonCancellation {
                    val isNameFree = holderRename == null || holderRename.await() == Outcome.Renamed
                    val name = if (isNameFree) {
                        planned.name
                    } else {
                        names.claimNameWithCounter(node, planned.name)
                    }
                    if (name == node.name) {
                        Outcome.Unchanged
                    } else {
                        renameNodeUseCase(node.id.longValue, name)
                        Outcome.Renamed
                    }
                } ?: Outcome.Failed
            }
        }
        val outcomes = renames.values.awaitAll()
        BatchRenameResult(
            renamedCount = outcomes.count { it == Outcome.Renamed },
            failedCount = outcomes.count { it == Outcome.Failed },
            unchangedCount = unchanged.size + outcomes.count { it == Outcome.Unchanged },
        )
    }

    /**
     * [Unchanged] is for a node whose only free name is its current name, for example when the
     * new name is used and the counter gives the current name.
     */
    private enum class Outcome { Renamed, Failed, Unchanged }

    /**
     * Puts a node after the node that has its new name now, so that this name is free when the
     * node is renamed. In a cycle, such as two nodes that swap names, one node gets a counter.
     */
    private fun orderByNameDependency(
        changed: List<Pair<Node, String>>,
    ): List<Pair<Node, String>> {
        val byCurrentName = changed.associateBy { (node, _) -> node.parentId to node.name }
        val ordered = mutableListOf<Pair<Node, String>>()
        val visited = mutableSetOf<NodeId>()
        changed.forEach { start ->
            val chain = mutableListOf<Pair<Node, String>>()
            var current: Pair<Node, String>? = start
            while (current != null && visited.add(current.first.id)) {
                chain.add(current)
                val (node, newName) = current
                current = byCurrentName[node.parentId to newName]?.takeIf { it.first.id != node.id }
            }
            ordered.addAll(chain.asReversed())
        }
        return ordered
    }

    private suspend fun <T> runCatchingNonCancellation(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /**
     * @property name The name that the node gets.
     * @property holderId The node in the batch that has [name] now, or null if no node has it.
     */
    private class PlannedName(val name: String, val holderId: NodeId?)

    /**
     * Keeps the names that the batch uses in each folder, so that two nodes never get the same
     * name. The [mutex] is necessary because the renames run at the same time, and a failed
     * rename can make a node claim a new name.
     */
    private inner class BatchNames(unchanged: List<Node>, changed: List<Node>) {
        private val mutex = Mutex()
        private val claimed = unchanged
            .groupBy({ it.parentId }, { it.name })
            .mapValues { it.value.toMutableSet() }
            .toMutableMap()
        private val holderIds = changed.associate { (it.parentId to it.name) to it.id }
        private val plannedIds = mutableSetOf<NodeId>()

        /**
         * A name that a node in the batch has now is free only if that node is planned first,
         * because then the node that takes the name can wait for its rename.
         */
        suspend fun claimPlannedName(node: Node, newName: String): PlannedName = mutex.withLock {
            val parentId = node.parentId
            val name = findFreeName(newName, node is FolderNode) { name ->
                val holderId = holderIds[parentId to name]
                when {
                    name in claimedIn(parentId) -> true
                    holderId == node.id -> false
                    holderId != null -> holderId !in plannedIds
                    else -> nodeExistsInCurrentLocationUseCase(parentId, name)
                }
            }
            claimedIn(parentId).add(name)
            plannedIds.add(node.id)
            PlannedName(name, holderIds[parentId to name]?.takeIf { it != node.id })
        }

        /**
         * Returns a name with a counter for a node whose planned name is still used, because the
         * rename of the node that has this name failed.
         */
        suspend fun claimNameWithCounter(node: Node, usedName: String): String = mutex.withLock {
            val parentId = node.parentId
            val name = findFreeName(usedName, node is FolderNode) { name ->
                when {
                    name == usedName || name in claimedIn(parentId) -> true
                    name == node.name -> false
                    else -> nodeExistsInCurrentLocationUseCase(parentId, name)
                }
            }
            claimedIn(parentId).add(name)
            name
        }

        private fun claimedIn(parentId: NodeId) = claimed.getOrPut(parentId) { mutableSetOf() }
    }

    private suspend fun findFreeName(
        name: String,
        isFolder: Boolean,
        isUsed: suspend (String) -> Boolean,
    ): String {
        if (!isUsed(name)) return name
        val (baseName, extension) = splitBatchRenameName(name, isFolder)
        var counter = 1
        while (isUsed("$baseName ($counter)$extension")) counter++
        return "$baseName ($counter)$extension"
    }
}

package mega.privacy.android.feature.sync.domain.entity

import mega.privacy.android.domain.entity.node.NodeId

/**
 * Entity representing a solved stalled issue
 * @property syncId - id of the sync
 * @property nodeIds - list of node ids
 * @property localPaths - list of local paths
 * @property resolutionExplanation - explanation of the resolution
 * @property id - database id, null until the issue is stored; the key to clear one issue
 * @property solvedAt - epoch milliseconds when the issue was stored as solved, 0 when unknown
 */
internal data class SolvedIssue(
    val syncId: Long,
    val nodeIds: List<NodeId>,
    val localPaths: List<String>,
    val resolutionExplanation: String,
    val id: Int? = null,
    val solvedAt: Long = 0L,
)

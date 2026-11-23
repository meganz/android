package mega.privacy.android.feature.sync.ui.model

import androidx.annotation.DrawableRes
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay

/**
 * @property cloudFolderPath The cloud folder of the first node, as the user sees it; null when the
 * node is not known
 */
internal data class SolvedIssueUiItem(
    val nodeIds: List<NodeId>,
    val nodeNames: List<String>,
    val localPaths: List<String>,
    val resolutionExplanation: String,
    @DrawableRes val icon: Int,
    val id: Int? = null,
    val day: SyncCompletedDay? = null,
    val cloudFolderPath: String? = null,
)

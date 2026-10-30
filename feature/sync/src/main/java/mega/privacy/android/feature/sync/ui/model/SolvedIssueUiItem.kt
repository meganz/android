package mega.privacy.android.feature.sync.ui.model

import androidx.annotation.DrawableRes
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay

internal data class SolvedIssueUiItem(
    val nodeIds: List<NodeId>,
    val nodeNames: List<String>,
    val localPaths: List<String>,
    val resolutionExplanation: String,
    @DrawableRes val icon: Int,
    val id: Int? = null,
    val day: SyncCompletedDay? = null,
)

package mega.privacy.android.core.nodecomponents.menu.menuitem.selectionmode

import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.extension.isNotS4Container
import mega.privacy.android.core.nodecomponents.menu.menuaction.RenameMenuAction
import mega.privacy.android.core.nodecomponents.model.NodeSelectionMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

class RenameSelectionMenuItem @Inject constructor(
    override val menuAction: RenameMenuAction,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) : NodeSelectionMenuItem<MenuActionWithIcon> {
    override suspend fun shouldDisplay(
        hasNodeAccessPermission: Boolean,
        selectedNodes: List<TypedNode>,
        canBeMovedToTarget: Boolean,
        noNodeInBackups: Boolean,
        noNodeTakenDown: Boolean,
        nodeSourceType: NodeSourceType,
    ): Boolean =
        hasNodeAccessPermission &&
                noNodeInBackups &&
                selectedNodes.isNotEmpty() &&
                selectedNodes.all { it.isNotS4Container() } &&
                (selectedNodes.size == 1 || isBatchRenameEnabled())

    private suspend fun isBatchRenameEnabled() =
        runCatching { getFeatureFlagValueUseCase(ApiFeatures.BatchRenameNodes) }.getOrDefault(false)
}

package mega.privacy.android.feature.cloudexplorer.presentation.explorer

import mega.privacy.android.domain.entity.node.NodeId

/**
 * Of [selectableNodeIds], the ids to disable because [maxSelectableCount] nodes are already
 * selected. Empty while the limit is not reached or when there is no limit.
 */
internal fun selectionLimitRestrictedIds(
    selectableNodeIds: Set<NodeId>,
    selectedNodeIds: Set<NodeId>,
    maxSelectableCount: Int?,
): Set<NodeId> = when {
    maxSelectableCount == null || selectedNodeIds.size < maxSelectableCount -> emptySet()
    else -> selectableNodeIds - selectedNodeIds
}

package mega.privacy.android.feature.cloudexplorer.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.GifFileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.NodeLabel
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.shared.nodes.components.NodeGridViewItem
import mega.privacy.android.shared.nodes.components.NodeListViewItem
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.model.text
import mega.privacy.android.shared.nodes.selection.NodeSelectionState

/**
 * Cloud explorer list row: forwards to [NodeListViewItem] with cloud explorer defaults
 */
@Composable
internal fun CloudExplorerListViewItem(
    title: String,
    subtitle: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    description: String? = null,
    tags: List<String>? = null,
    thumbnailData: ThumbnailData? = null,
    titleColor: TextColor = TextColor.Primary,
    titleMaxLines: Int = 1,
    titleTextStyle: TextStyle = AppTheme.typography.bodyLarge,
    subtitleColor: TextColor = TextColor.Secondary,
    highlightText: String = "",
    isSelected: Boolean = false,
    isInSelectionMode: Boolean = false,
    showIsVerified: Boolean = false,
    isTakenDown: Boolean = false,
    label: NodeLabel? = null,
    showLink: Boolean = false,
    isSensitive: Boolean = false,
    enabled: Boolean = true,
    showBlurEffect: Boolean = false,
    isHighlighted: Boolean = false,
    enableClick: Boolean = enabled,
    onSelectionCheckedChange: ((Boolean) -> Unit)? = null,
    onItemClicked: () -> Unit,
) {
    NodeListViewItem(
        title = title,
        subtitle = subtitle,
        icon = icon,
        modifier = modifier,
        description = description,
        tags = tags,
        thumbnailData = thumbnailData,
        titleColor = titleColor,
        titleMaxLines = titleMaxLines,
        titleTextStyle = titleTextStyle,
        subtitleColor = subtitleColor,
        highlightText = highlightText,
        showOffline = false,
        showVersion = false,
        isSelected = isSelected,
        isInSelectionMode = isInSelectionMode,
        showIsVerified = showIsVerified,
        isTakenDown = isTakenDown,
        label = label,
        showLink = showLink,
        isSensitive = isSensitive,
        enabled = enabled,
        showBlurEffect = showBlurEffect,
        isHighlighted = isHighlighted,
        enableClick = enableClick,
        onSelectionCheckedChange = onSelectionCheckedChange,
        onItemClicked = onItemClicked,
    )
}

/**
 * Cloud explorer grid cell: forwards to [mega.privacy.android.shared.nodes.components.NodeGridViewItem] with cloud explorer defaults
 */
@Composable
internal fun CloudExplorerGridViewItem(
    name: String,
    @DrawableRes iconRes: Int,
    thumbnailData: ThumbnailData?,
    isTakenDown: Boolean,
    modifier: Modifier = Modifier,
    duration: String? = null,
    isSelected: Boolean = false,
    isInSelectionMode: Boolean = false,
    isFolderNode: Boolean = false,
    isVideoNode: Boolean = false,
    highlightText: String = "",
    onClick: () -> Unit = {},
    enabled: Boolean = true,
    isSensitive: Boolean = false,
    showBlurEffect: Boolean = false,
    isHighlighted: Boolean = false,
    showLink: Boolean = false,
    label: NodeLabel? = null,
) {
    NodeGridViewItem(
        name = name,
        iconRes = iconRes,
        thumbnailData = thumbnailData,
        isTakenDown = isTakenDown,
        modifier = modifier,
        duration = duration,
        isSelected = isSelected,
        isInSelectionMode = isInSelectionMode,
        isFolderNode = isFolderNode,
        isVideoNode = isVideoNode,
        highlightText = highlightText,
        onClick = onClick,
        enabled = enabled,
        isSensitive = isSensitive,
        showBlurEffect = showBlurEffect,
        isHighlighted = isHighlighted,
        showLink = showLink,
        label = label,
    )
}

/**
 * List row for a browsed node, shared by the cloud-drive and favourites sources. Pre-added nodes
 * ([disabledNodeIds]) render checked-but-disabled, and in video-only or image-only mode files of
 * other types are disabled. Image-only mode shows no checkbox, because a tap picks the image.
 * [showLink] is opted into per source.
 */
@Composable
internal fun ExplorerNodeListItem(
    item: NodeViewItem<TypedNode>,
    isSelected: Boolean,
    isSelectionModeEnabled: Boolean,
    isHiddenNodesEnabled: Boolean,
    videosOnly: Boolean,
    imagesOnly: Boolean = false,
    disabledNodeIds: Set<NodeId>,
    onItemClicked: () -> Unit,
    showLink: Boolean = false,
    restrictedNodeIds: Set<NodeId> = emptySet(),
    allowsFolderSelection: Boolean = false,
    onSelectionCheckedChange: ((Boolean) -> Unit)? = null,
) {
    val isAlreadyAdded = item.id in disabledNodeIds
    val isUnsupportedFile = !item.isFolderNode && item.isRejectedFile(videosOnly, imagesOnly)
    val isRestricted = item.id in restrictedNodeIds
    val isDisabled = isAlreadyAdded || isUnsupportedFile || isRestricted
    val isSelectable =
        item.node is FileNode || (allowsFolderSelection && item.isFolderNode)
    CloudExplorerListViewItem(
        title = item.title.text,
        subtitle = item.subtitle.text(),
        icon = item.iconRes,
        description = item.formattedDescription?.text,
        tags = item.tags,
        thumbnailData = item.thumbnailData,
        isSelected = isSelected || isAlreadyAdded,
        isInSelectionMode = isSelectionModeEnabled && isSelectable && !imagesOnly,
        showIsVerified = item.showIsVerified,
        isTakenDown = item.isTakenDown,
        label = item.nodeLabel,
        showLink = showLink,
        isSensitive = item.isSensitive && isHiddenNodesEnabled,
        showBlurEffect = item.showBlurEffect && isHiddenNodesEnabled,
        isHighlighted = item.isHighlighted,
        onSelectionCheckedChange = onSelectionCheckedChange
            ?.takeIf { allowsFolderSelection && item.isFolderNode && !isDisabled },
        onItemClicked = onItemClicked,
        enabled = (item.isFolderNode || isSelectionModeEnabled) && !isDisabled,
        enableClick = ((item.isFolderNode || isSelectionModeEnabled) && !isDisabled) || isRestricted,
    )
}

/**
 * Grid cell counterpart of [ExplorerNodeListItem].
 */
@Composable
internal fun ExplorerNodeGridItem(
    item: NodeViewItem<TypedNode>,
    isSelected: Boolean,
    isSelectionModeEnabled: Boolean,
    isHiddenNodesEnabled: Boolean,
    videosOnly: Boolean,
    imagesOnly: Boolean = false,
    disabledNodeIds: Set<NodeId>,
    onItemClicked: () -> Unit,
    showLink: Boolean = false,
    restrictedNodeIds: Set<NodeId> = emptySet(),
) {
    val isAlreadyAdded = item.id in disabledNodeIds
    val isUnsupportedFile = !item.isFolderNode && item.isRejectedFile(videosOnly, imagesOnly)
    val isRestricted = item.id in restrictedNodeIds
    val isDisabled = isAlreadyAdded || isUnsupportedFile || isRestricted
    CloudExplorerGridViewItem(
        name = item.title.text,
        iconRes = item.iconRes,
        thumbnailData = item.thumbnailData,
        isTakenDown = item.isTakenDown,
        duration = item.duration,
        isSelected = isSelected || isAlreadyAdded,
        isInSelectionMode = isSelectionModeEnabled && item.node is FileNode && !imagesOnly,
        isFolderNode = item.isFolderNode,
        isVideoNode = item.isVideoNode,
        onClick = onItemClicked,
        isSensitive = item.isSensitive && isHiddenNodesEnabled,
        showBlurEffect = item.showBlurEffect && isHiddenNodesEnabled,
        isHighlighted = item.isHighlighted,
        showLink = showLink,
        label = item.nodeLabel,
        enabled = (item.isFolderNode || isSelectionModeEnabled) && !isDisabled,
    )
}

/**
 * Items actually shown after the hidden-nodes filter: sensitive nodes are dropped unless the user
 * opted to show them or the feature is off. Single source of truth for both the rendered list
 * ([rememberVisibleItems]) and "select all".
 */
internal fun visibleNodeItems(
    items: List<NodeViewItem<TypedNode>>,
    showHiddenNodes: Boolean,
    isHiddenNodesEnabled: Boolean,
): List<NodeViewItem<TypedNode>> =
    if (showHiddenNodes || !isHiddenNodesEnabled) items
    else items.filterNot { it.isSensitive }

/**
 * Of the already-visible [items], the ids the user can actually select, mirroring
 * [explorerNodeClick]: file nodes that are not pre-added ([disabledNodeIds]) and, in video-only
 * or image-only mode, only videos or images. Drives "select all".
 */
internal fun selectableNodeIds(
    items: List<NodeViewItem<TypedNode>>,
    disabledNodeIds: Set<NodeId>,
    videosOnly: Boolean,
    imagesOnly: Boolean = false,
    allowsFolderSelection: Boolean = false,
): Set<NodeId> = items.asSequence()
    .filterNot { !allowsFolderSelection && it.isFolderNode }
    .filterNot { it.id in disabledNodeIds }
    .filterNot { it.isRejectedFile(videosOnly, imagesOnly) }
    .map { it.id }
    .toSet()

/**
 * Tap handler shared by the cloud-drive and favourites lists: folders open, pre-added nodes and
 * unsupported (wrong type, in video-only or image-only mode) files ignore taps, and files toggle
 * selection when selection is enabled.
 */
internal fun explorerNodeClick(
    selectionState: NodeSelectionState,
    disabledNodeIds: Set<NodeId>,
    videosOnly: Boolean,
    imagesOnly: Boolean = false,
    isSelectionModeEnabled: Boolean,
    onFolderClick: (NodeId) -> Unit,
    restrictedNodeIds: Set<NodeId> = emptySet(),
    onRestrictedNodeClick: (NodeId) -> Unit = {},
): (NodeViewItem<TypedNode>) -> Unit = { item ->
    when {
        item.id in disabledNodeIds -> Unit

        item.id in restrictedNodeIds -> onRestrictedNodeClick(item.id)

        item.isFolderNode -> onFolderClick(item.id)

        item.isRejectedFile(videosOnly, imagesOnly) -> Unit

        isSelectionModeEnabled -> selectionState.toggleSelection(item.id)
    }
}

private fun NodeViewItem<TypedNode>.isRejectedFile(videosOnly: Boolean, imagesOnly: Boolean) =
    (videosOnly && !isVideoNode) || (imagesOnly && !isStillImage())

// A GIF cannot be the profile picture, because the profile picture is a still image.
private fun NodeViewItem<TypedNode>.isStillImage() =
    (node as? FileNode)?.type.let { it is ImageFileTypeInfo && it !is GifFileTypeInfo }

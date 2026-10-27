package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.navigation.Flagged
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.home.HomeWidget
import mega.privacy.android.navigation.contract.home.HomeWidgetOrder
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.PinToHomeNavKey
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.resources.R as sharedR
import javax.inject.Inject

/**
 * Home widget that displays the files and folders the user pinned to Home.
 */
class PinnedItemsWidget @Inject constructor() : HomeWidget, Flagged {
    override val identifier: String = "PinnedItemsWidget"
    override val defaultOrder: HomeWidgetOrder = HomeWidgetOrder.Pinned
    override val canDelete: Boolean = true
    override val isConfigurable: Boolean = true
    override val isDraggable: Boolean = true
    override val feature: Feature = ApiFeatures.PinnedHomeItems

    override suspend fun getWidgetName() =
        LocalizedText.Literal(PINNED_SECTION_HEADER)

    @Composable
    override fun DisplayWidget(
        modifier: Modifier,
        navigationHandler: NavigationHandler,
        transferHandler: TransferHandler,
    ) {
        FeatureFlagGate(feature) {
            PinnedItemsContent(
                modifier = modifier,
                navigationHandler = navigationHandler,
                transferHandler = transferHandler,
            )
        }
    }

    @Composable
    private fun PinnedItemsContent(
        modifier: Modifier,
        navigationHandler: NavigationHandler,
        transferHandler: TransferHandler,
    ) {
        val viewModel: PinnedItemsViewModel = hiltViewModel()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        var openedFileNode by remember { mutableStateOf<TypedFileNode?>(null) }
        val coroutineScope = rememberCoroutineScope()

        val pickedNodeIds by navigationHandler
            .monitorResult<List<NodeId>>(PinToHomeNavKey.RESULT)
            .collectAsStateWithLifecycle(null)

        LaunchedEffect(pickedNodeIds) {
            pickedNodeIds?.let {
                viewModel.onItemsPicked(it)
                navigationHandler.clearResult(PinToHomeNavKey.RESULT)
            }
        }

        PinnedItemsView(
            uiState = uiState,
            onAddClicked = { navigationHandler.navigate(PinToHomeNavKey) },
            onItemClicked = { item ->
                when (val node = item.node) {
                    is TypedFolderNode -> navigationHandler.navigate(
                        CloudDriveNavKey(nodeHandle = node.id.longValue, nodeName = node.name)
                    )

                    is TypedFileNode -> openedFileNode = node
                    else -> Unit
                }
            },
            onUnpinClicked = { viewModel.onUnpinClicked(it.nodeId) },
            modifier = modifier,
        )

        openedFileNode?.let { node ->
            HandleNodeAction3(
                typedFileNode = node,
                onActionHandled = { openedFileNode = null },
                nodeSourceData = NodeSourceData.Default(NodeSourceType.CLOUD_DRIVE),
                onDownloadEvent = transferHandler::setTransferEvent,
                onNavigate = navigationHandler::navigate,
                coroutineScope = coroutineScope,
            )
        }
    }
}

@Composable
internal fun PinnedItemsView(
    uiState: PinnedItemsUiState,
    onAddClicked: () -> Unit,
    onItemClicked: (PinnedItemUiItem) -> Unit,
    onUnpinClicked: (PinnedItemUiItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        PinnedItemsHeader(onAddClicked = onAddClicked)

        when {
            uiState.isLoading -> Unit
            uiState.items.isEmpty() -> PinnedItemsEmptyView(onAddClicked = onAddClicked)
            else -> uiState.items.forEach { item ->
                GenericListItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (item.isAccessible) 1f else DISABLED_ALPHA)
                        .testTag(PINNED_ITEMS_ITEM_TEST_TAG),
                    leadingElement = {
                        NodeThumbnailView(
                            modifier = Modifier.size(32.dp),
                            layoutType = ThumbnailLayoutType.List,
                            data = null,
                            defaultImage = item.iconRes,
                            contentDescription = null,
                        )
                    },
                    title = {
                        MegaText(
                            text = item.node.name,
                            overflow = TextOverflow.MiddleEllipsis,
                            maxLines = 1,
                            style = AppTheme.typography.bodyLarge,
                        )
                    },
                    subtitle = {},
                    trailingElement = {
                        IconButton(
                            onClick = { onUnpinClicked(item) },
                            modifier = Modifier.testTag(PINNED_ITEMS_UNPIN_TEST_TAG),
                        ) {
                            MegaIcon(
                                imageVector = IconPack.Medium.Thin.Outline.MinusCircle,
                                contentDescription = PINNED_UNPIN,
                                tint = IconColor.Secondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                    onClickListener = { if (item.isAccessible) onItemClicked(item) },
                )
            }
        }
    }
}

@Composable
private fun PinnedItemsHeader(onAddClicked: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MegaText(
            text = PINNED_SECTION_HEADER,
            style = AppTheme.typography.titleMedium.copy(fontSize = 18.sp),
            modifier = Modifier
                .weight(1f)
                .testTag(PINNED_ITEMS_TITLE_TEST_TAG),
        )
        IconButton(
            onClick = onAddClicked,
            modifier = Modifier.testTag(PINNED_ITEMS_ADD_TEST_TAG),
        ) {
            MegaIcon(
                imageVector = IconPack.Medium.Thin.Outline.Plus,
                contentDescription = stringResource(sharedR.string.home_pinned_choose_files_and_folders),
                tint = IconColor.Secondary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun PinnedItemsEmptyView(onAddClicked: () -> Unit) {
    MegaText(
        text = stringResource(sharedR.string.home_pinned_choose_files_and_folders),
        style = AppTheme.typography.titleSmall,
        textColor = TextColor.Accent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAddClicked)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(PINNED_ITEMS_EMPTY_TEST_TAG),
    )
}

private const val DISABLED_ALPHA = 0.38f

// TODO AND-23931: replace with strings_shared entries once the copy is confirmed
private const val PINNED_SECTION_HEADER = "Pinned"

// TODO AND-23931: replace with a strings_shared entry once the copy is confirmed
private const val PINNED_UNPIN = "Unpin"

internal const val PINNED_ITEMS_TITLE_TEST_TAG = "pinned_items_widget:title"
internal const val PINNED_ITEMS_ADD_TEST_TAG = "pinned_items_widget:add"
internal const val PINNED_ITEMS_EMPTY_TEST_TAG = "pinned_items_widget:empty"
internal const val PINNED_ITEMS_ITEM_TEST_TAG = "pinned_items_widget:item"
internal const val PINNED_ITEMS_UNPIN_TEST_TAG = "pinned_items_widget:unpin"

package mega.privacy.mobile.home.presentation.continuewhereleftoff

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.indicators.LargeInfiniteSpinnerIndicator
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.SupportColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.core.nodecomponents.list.NodeActionListTile
import mega.privacy.android.domain.entity.continuewhereleftoff.ContinueWhereLeftOffItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.feature.home.R
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.shared.nodes.components.NodeHeaderItem
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.rememberDynamicSpanCount
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.nodes.dialog.TakeDownDialog
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.ContinueWhereLeftOffClearHistoryDialogConfirmedEvent
import mega.privacy.mobile.analytics.event.ContinueWhereLeftOffClearHistoryMenuItemEvent
import mega.privacy.mobile.analytics.event.ContinueWhereLeftOffListItemPressedEvent
import mega.privacy.mobile.analytics.event.ContinueWhereLeftOffMoreButtonPressedEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContinueWhereLeftOffListScreen(
    viewModel: ContinueWhereLeftOffListViewModel,
    onNavigate: (NavKey) -> Unit,
    transferHandler: TransferHandler,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var openedFileNode by remember { mutableStateOf<TypedFileNode?>(null) }
    val sortSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val optionsSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val isListView = uiState.currentViewType == ViewType.LIST
    // Same responsive span count the Cloud Drive grids use (CloudDriveContent), so the CWLO
    // grid matches the rest of the app: phone 2/4, tablet 3-8 by size and orientation. Cards
    // keep a consistent size and a wider screen simply adds columns (AND-23926).
    val gridSpanCount = rememberDynamicSpanCount(isListView = isListView)
    val coroutineScope = rememberCoroutineScope()
    var showClearConfirmationDialog by rememberSaveable { mutableStateOf(false) }
    var showTakenDownDialog by rememberSaveable { mutableStateOf(false) }
    val onItemClicked = { item: ContinueWhereLeftOffItem ->
        if (item.isTakenDown) {
            showTakenDownDialog = true
        } else {
            Analytics.tracker.trackEvent(ContinueWhereLeftOffListItemPressedEvent)
            viewModel.onItemClicked(item.nodeHandle, item.type)
        }
    }

    EventEffect(
        event = uiState.openNodeEvent,
        onConsumed = viewModel::onOpenNodeEventConsumed,
    ) { node ->
        openedFileNode = node
    }

    EventEffect(
        event = uiState.clearHistoryCompletedEvent,
        onConsumed = viewModel::onClearHistoryCompletedEventConsumed,
    ) {
        // The list is now empty after clearing, so return to the previous screen.
        onBack()
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        topBar = {
            MegaTopAppBar(
                title = stringResource(sharedR.string.home_widget_continue_where_left_off),
                navigationType = AppBarNavigationType.Back { onBack() },
                actions = listOf(
                    MenuActionWithClick(CommonMenuAction.More) {
                        Analytics.tracker.trackEvent(ContinueWhereLeftOffMoreButtonPressedEvent)
                        viewModel.showOptionsSheet()
                    }
                ),
            )
        },
    ) { paddingValues ->
        when {
            !uiState.isConnected -> {
                EmptyStateView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    imagePainter = painterResource(id = IconPackR.drawable.ic_no_cloud),
                    title = stringResource(sharedR.string.sync_no_network_state),
                )
            }

            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) {
                    LargeInfiniteSpinnerIndicator()
                }
            }

            uiState.items.isEmpty() -> {
                EmptyStateView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    imagePainter = painterResource(id = R.drawable.ic_cwlo_empty_state),
                    title = stringResource(sharedR.string.home_cwlo_empty_state),
                )
            }

            isListView -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                ) {
                    item(key = "sort_header") {
                        NodeHeaderItem(
                            onSortOrderClick = viewModel::showSortSheet,
                            onChangeViewTypeClick = viewModel::onChangeViewTypeClicked,
                            sortConfiguration = uiState.sortConfiguration,
                            isListView = true,
                            showSortOrder = true,
                            showChangeViewType = true,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 16.dp),
                        )
                    }
                    items(
                        items = uiState.items,
                        key = { it.nodeHandle },
                        contentType = { it.type },
                    ) { item ->
                        ContinueWhereLeftOffListItem(
                            title = item.title,
                            nodeHandle = item.nodeHandle,
                            icon = iconForType(item.type),
                            isSensitive = item.isSensitive,
                            isTakenDown = item.isTakenDown,
                            onItemClicked = { onItemClicked(item) },
                        )
                    }
                }
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridSpanCount),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(
                        key = "sort_header",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        NodeHeaderItem(
                            onSortOrderClick = viewModel::showSortSheet,
                            onChangeViewTypeClick = viewModel::onChangeViewTypeClicked,
                            sortConfiguration = uiState.sortConfiguration,
                            isListView = false,
                            showSortOrder = true,
                            showChangeViewType = true,
                        )
                    }
                    items(
                        items = uiState.items,
                        key = { it.nodeHandle },
                        contentType = { it.type },
                    ) { item ->
                        ContinueWhereLeftOffGridItem(
                            title = item.title,
                            nodeHandle = item.nodeHandle,
                            duration = item.duration,
                            icon = iconForType(item.type),
                            isSensitive = item.isSensitive,
                            isTakenDown = item.isTakenDown,
                            onItemClicked = { onItemClicked(item) },
                        )
                    }
                }
            }
        }
    }

    if (uiState.showSortSheet) {
        SortBottomSheet(
            title = stringResource(sharedR.string.action_sort_by_header),
            options = uiState.sortOptions,
            sheetState = sortSheetState,
            selectedSort = SortBottomSheetResult(
                sortOptionItem = uiState.sortConfiguration.sortOption,
                sortDirection = uiState.sortConfiguration.sortDirection,
            ),
            onDismissRequest = viewModel::dismissSortSheet,
            onSortOptionSelected = { result ->
                if (result != null) {
                    viewModel.updateSortConfiguration(
                        NodeSortConfiguration(
                            sortOption = result.sortOptionItem,
                            sortDirection = result.sortDirection,
                        )
                    )
                } else {
                    viewModel.dismissSortSheet()
                }
            },
        )
    }

    if (uiState.showOptionsSheet) {
        MegaModalBottomSheet(
            bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
            sheetState = optionsSheetState,
            onDismissRequest = viewModel::dismissOptionsSheet,
        ) {
            NodeActionListTile(
                text = stringResource(sharedR.string.home_cwlo_clear_history),
                icon = rememberVectorPainter(IconPack.Medium.Thin.Outline.Eraser),
                onActionClicked = {
                    Analytics.tracker.trackEvent(ContinueWhereLeftOffClearHistoryMenuItemEvent)
                    viewModel.dismissOptionsSheet()
                    showClearConfirmationDialog = true
                },
                modifier = Modifier.testTag(CLEAR_HISTORY_TAG),
            )
        }
    }

    if (showClearConfirmationDialog) {
        BasicDialog(
            modifier = Modifier.testTag(CLEAR_HISTORY_DIALOG_TAG),
            title = stringResource(sharedR.string.home_cwlo_clear_history_dialog_title),
            description = stringResource(sharedR.string.home_cwlo_clear_history_dialog_message),
            positiveButtonText = stringResource(sharedR.string.general_clear),
            negativeButtonText = stringResource(sharedR.string.general_dismiss_dialog),
            onPositiveButtonClicked = {
                Analytics.tracker.trackEvent(ContinueWhereLeftOffClearHistoryDialogConfirmedEvent)
                showClearConfirmationDialog = false
                viewModel.clearAll()
            },
            onDismiss = { showClearConfirmationDialog = false },
            onNegativeButtonClicked = { showClearConfirmationDialog = false },
        )
    }

    if (showTakenDownDialog) {
        TakeDownDialog(
            isFolder = false,
            onDismiss = { showTakenDownDialog = false },
        )
    }

    openedFileNode?.let { node ->
        HandleNodeAction3(
            typedFileNode = node,
            onActionHandled = { openedFileNode = null },
            nodeSourceData = NodeSourceData.Default(NodeSourceType.CLOUD_DRIVE),
            onDownloadEvent = transferHandler::setTransferEvent,
            onNavigate = onNavigate,
            coroutineScope = coroutineScope,
            // The user asked to continue this item, so a short audio resumes too.
            resumeFromSavedPosition = true,
        )
    }
}

@Composable
private fun ContinueWhereLeftOffListItem(
    title: String,
    nodeHandle: Long,
    @DrawableRes icon: Int,
    isSensitive: Boolean,
    isTakenDown: Boolean,
    onItemClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // Dim the whole row for hidden items so icon-only files (e.g. text) are also
            // visibly marked, mirroring the carousel; the thumbnail blur below only affects
            // real image previews.
            .alpha(if (isSensitive) 0.5f else 1f)
            .clickable { onItemClicked() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NodeThumbnailView(
            // Taken-down nodes must not show their original thumbnail; passing null data
            // falls back to the generic file-type icon, mirroring the node lists.
            data = ThumbnailRequest(NodeId(nodeHandle)).takeIf { !isTakenDown },
            defaultImage = icon,
            contentDescription = title,
            layoutType = ThumbnailLayoutType.List,
            blurImage = isSensitive,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        MegaText(
            text = title,
            // Taken-down nodes are marked in error red, mirroring the node lists.
            textColor = if (isTakenDown) TextColor.Error else TextColor.Primary,
            style = AppTheme.typography.bodyMedium,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        )
        if (isTakenDown) {
            MegaIcon(
                imageVector = IconPack.Medium.Thin.Outline.AlertTriangle,
                contentDescription = "Dispute taken down",
                tint = SupportColor.Error,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(16.dp),
            )
        }
    }
}

@Composable
private fun ContinueWhereLeftOffGridItem(
    title: String,
    nodeHandle: Long,
    duration: String?,
    @DrawableRes icon: Int,
    isSensitive: Boolean,
    isTakenDown: Boolean,
    onItemClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            // Dim the whole card for hidden items so icon-only files (e.g. text) are also
            // visibly marked, mirroring the carousel; the thumbnail blur below only affects
            // real image previews.
            .alpha(if (isSensitive) 0.5f else 1f)
            .clickable { onItemClicked() },
    ) {
        BoxSurface(
            surfaceColor = SurfaceColor.Surface1,
            modifier = Modifier
                .fillMaxWidth()
                // Match the Cloud Drive grid item aspect ratio (NodeGridViewItem) so CWLO grid
                // cards keep the same proportions as the rest of the app instead of a fixed
                // height whose ratio drifts as the column count changes in landscape (AND-23926).
                .aspectRatio(5f / 4f)
                .clip(RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            NodeThumbnailView(
                // Taken-down nodes must not show their original thumbnail; passing null data
                // falls back to the generic file-type icon, mirroring the node lists.
                data = ThumbnailRequest(NodeId(nodeHandle)).takeIf { !isTakenDown },
                defaultImage = icon,
                contentDescription = title,
                layoutType = ThumbnailLayoutType.Grid,
                blurImage = isSensitive,
                // Center the thumbnail rather than forcing it to match the box: a real
                // thumbnail still fills the box (NodeThumbnailView applies fillMaxSize on
                // success), while a file-type icon stays at its intended placeholder size
                // instead of being stretched to the box width in landscape (AND-23926).
                modifier = Modifier.align(Alignment.Center),
            )
            if (!duration.isNullOrEmpty()) {
                DurationBadge(
                    duration = duration,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp),
                )
            }
        }
        Row(
            modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MegaText(
                text = title,
                // Taken-down nodes are marked in error red, mirroring the node lists.
                textColor = if (isTakenDown) TextColor.Error else TextColor.Primary,
                style = AppTheme.typography.bodySmall,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isTakenDown) {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Outline.AlertTriangle,
                    contentDescription = "Dispute taken down",
                    tint = SupportColor.Error,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

internal const val CLEAR_HISTORY_TAG = "cwlo_list:clear_history"
internal const val CLEAR_HISTORY_DIALOG_TAG = "cwlo_list:clear_history_dialog"

@CombinedThemePreviews
@Composable
private fun ContinueWhereLeftOffListItemPreview() {
    AndroidThemeForPreviews {
        Column {
            ContinueWhereLeftOffListItem(
                title = "Falastin36_press_trailer.mov",
                nodeHandle = 1L,
                icon = IconPackR.drawable.ic_video_medium_solid,
                isSensitive = false,
                isTakenDown = false,
                onItemClicked = {},
            )
            ContinueWhereLeftOffListItem(
                title = "Interview Agnes Varda.pdf",
                nodeHandle = 2L,
                icon = IconPackR.drawable.ic_pdf_medium_solid,
                isSensitive = true,
                isTakenDown = true,
                onItemClicked = {},
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun ContinueWhereLeftOffGridItemPreview() {
    AndroidThemeForPreviews {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ContinueWhereLeftOffGridItem(
                title = "Falastin36_press_trailer.mov",
                nodeHandle = 1L,
                duration = "1:34",
                icon = IconPackR.drawable.ic_video_medium_solid,
                isSensitive = false,
                isTakenDown = false,
                onItemClicked = {},
                modifier = Modifier.width(140.dp),
            )
            ContinueWhereLeftOffGridItem(
                title = "Interview Agnes Varda.pdf",
                nodeHandle = 2L,
                duration = null,
                icon = IconPackR.drawable.ic_pdf_medium_solid,
                isSensitive = true,
                isTakenDown = true,
                onItemClicked = {},
                modifier = Modifier.width(140.dp),
            )
        }
    }
}

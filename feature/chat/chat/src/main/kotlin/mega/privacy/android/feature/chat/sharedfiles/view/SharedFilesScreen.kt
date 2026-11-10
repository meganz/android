package mega.privacy.android.feature.chat.sharedfiles.view

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaFloatingToolbar
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.MegaSpanStyle
import mega.android.core.ui.model.SpanIndicator
import mega.android.core.ui.model.SpanStyleWithAnnotation
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.spacing.LocalSpacing
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.node.thumbnail.ChatThumbnailRequest
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileMessage
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileSender
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.nodes.components.NodeListViewItem
import mega.privacy.android.shared.nodes.components.NodeListViewItemSkeleton
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.components.NodesViewSkeleton
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.resources.R as sharedR
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Lists the files sent to a chat, one row for each attachment message, and lets the user act on
 * one file from its options sheet or on several files in selection mode.
 *
 * The selection is kept here, not in the ViewModel, because only this screen uses it.
 *
 * @param uiState State to render.
 * @param onBackClick Called when the user navigates back.
 * @param onLoadMore Called when the list nears its end and older messages can still be loaded.
 * @param onFileClick Called when the user opens the file of a message.
 * @param onDownload Called with the messages whose files the user downloads to the device.
 * @param onSaveOffline Called with the message whose file the user makes available offline.
 * @param onRemoveOffline Called with the message whose file the user removes from offline.
 * @param onImport Called with the messages whose files the user adds to the cloud drive.
 * @param onForward Called with the messages the user forwards to other chats.
 * @param onRemove Called with the messages the user confirmed to remove from the chat.
 * @param modifier [Modifier]
 * @param requestedOptionsMessageId Message whose options the host asks to show, because no
 * viewer can open its file.
 * @param onOptionsRequestHandled Called when the options of [requestedOptionsMessageId] show.
 * @param zoneId Time zone of the send dates.
 */
@Composable
internal fun SharedFilesScreen(
    uiState: SharedFilesUiState,
    onBackClick: () -> Unit,
    onLoadMore: () -> Unit,
    onFileClick: (SharedFileMessage) -> Unit,
    onDownload: (messageIds: List<Long>) -> Unit,
    onSaveOffline: (messageId: Long) -> Unit,
    onRemoveOffline: (messageId: Long) -> Unit,
    onImport: (messageIds: List<Long>) -> Unit,
    onForward: (messageIds: List<Long>) -> Unit,
    onRemove: (messageIds: List<Long>) -> Unit,
    modifier: Modifier = Modifier,
    requestedOptionsMessageId: Long? = null,
    onOptionsRequestHandled: () -> Unit = {},
    zoneId: ZoneId = ZoneId.systemDefault(),
) {
    var selectedIds by rememberSaveable(stateSaver = messageIdsSaver) {
        mutableStateOf(emptySet<Long>())
    }
    var optionsMessageId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(requestedOptionsMessageId) {
        if (requestedOptionsMessageId != null) {
            optionsMessageId = requestedOptionsMessageId
            onOptionsRequestHandled()
        }
    }
    var pendingRemoval by rememberSaveable(stateSaver = messageIdsSaver) {
        mutableStateOf(emptySet<Long>())
    }
    val data = uiState as? SharedFilesUiState.Data
    val visibleSelection = remember(selectedIds, data?.items) {
        val loadedIds = data?.items.orEmpty().mapTo(mutableSetOf()) { it.messageId }
        selectedIds.filterTo(linkedSetOf()) { it in loadedIds }
    }

    BackHandler(enabled = visibleSelection.isNotEmpty()) {
        selectedIds = emptySet()
    }

    SharedFilesContent(
        uiState = uiState,
        selectedIds = visibleSelection,
        onSelectionChange = { selectedIds = it },
        onBackClick = onBackClick,
        onLoadMore = onLoadMore,
        onFileClick = onFileClick,
        onMoreClick = { optionsMessageId = it },
        onSelectionAction = { action ->
            val ids = visibleSelection.toList()
            when (action) {
                SharedFilesSelectionAction.Download -> onDownload(ids)
                SharedFilesSelectionAction.SaveOffline -> ids.singleOrNull()?.let(onSaveOffline)
                SharedFilesSelectionAction.Import -> onImport(ids)
                SharedFilesSelectionAction.Forward -> onForward(ids)
                SharedFilesSelectionAction.Remove -> pendingRemoval = ids.toSet()
            }
            if (action != SharedFilesSelectionAction.Remove) selectedIds = emptySet()
        },
        modifier = modifier,
        zoneId = zoneId,
    )

    val optionsMessage = data?.items?.firstOrNull { it.messageId == optionsMessageId }
    if (data != null && optionsMessage != null) {
        val ids = listOf(optionsMessage.messageId)
        SharedFileOptionsBottomSheet(
            message = optionsMessage,
            availableActions = data.availableActions,
            canRemove = data.canDelete(ids),
            onDismiss = { optionsMessageId = null },
            onImport = { onImport(ids) },
            onDownload = { onDownload(ids) },
            onAvailableOfflineChange = { isAvailableOffline ->
                if (isAvailableOffline) {
                    onSaveOffline(optionsMessage.messageId)
                } else {
                    onRemoveOffline(optionsMessage.messageId)
                }
            },
            onForward = { onForward(ids) },
            onRemove = { pendingRemoval = ids.toSet() },
        )
    }

    if (pendingRemoval.isNotEmpty()) {
        RemoveSharedFilesDialog(
            count = pendingRemoval.size,
            onConfirm = {
                onRemove(pendingRemoval.toList())
                selectedIds = selectedIds - pendingRemoval
                pendingRemoval = emptySet()
            },
            onDismiss = { pendingRemoval = emptySet() },
        )
    }
}

/**
 * Stateless body of [SharedFilesScreen] for a given selection.
 *
 * @param uiState State to render.
 * @param selectedIds Ids of the selected messages. The screen is in selection mode while this is
 * not empty.
 * @param onSelectionChange Called with the new selection.
 * @param onBackClick Called when the user navigates back.
 * @param onLoadMore Called when the list nears its end and older messages can still be loaded.
 * @param onFileClick Called when the user opens the file of a message.
 * @param onMoreClick Called with the message whose options the user opens.
 * @param onSelectionAction Called with the action the user picks for the selected messages.
 * @param modifier [Modifier]
 * @param zoneId Time zone of the send dates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SharedFilesContent(
    uiState: SharedFilesUiState,
    selectedIds: Set<Long>,
    onSelectionChange: (Set<Long>) -> Unit,
    onBackClick: () -> Unit,
    onLoadMore: () -> Unit,
    onFileClick: (SharedFileMessage) -> Unit,
    onMoreClick: (messageId: Long) -> Unit,
    onSelectionAction: (SharedFilesSelectionAction) -> Unit,
    modifier: Modifier = Modifier,
    zoneId: ZoneId = ZoneId.systemDefault(),
) {
    val data = uiState as? SharedFilesUiState.Data
    val isInSelectionMode = selectedIds.isNotEmpty()
    val selectionActions = remember(data, selectedIds) {
        data?.selectionActions(selectedIds).orEmpty()
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = modifier
            .fillMaxSize()
            .testTag(SHARED_FILES_SCREEN_TAG),
        topBar = {
            if (data != null && isInSelectionMode) {
                NodeSelectionModeAppBar(
                    modifier = Modifier.testTag(SHARED_FILES_SELECTION_APP_BAR_TAG),
                    count = selectedIds.size,
                    isAllSelected = selectedIds.size == data.items.size,
                    isSelecting = false,
                    onSelectAllClicked = {
                        onSelectionChange(data.items.mapTo(linkedSetOf()) { it.messageId })
                    },
                    onCancelSelectionClicked = { onSelectionChange(emptySet()) },
                )
            } else {
                MegaTopAppBar(
                    modifier = Modifier.testTag(SHARED_FILES_APP_BAR_TAG),
                    title = stringResource(sharedR.string.title_chat_shared_files_info),
                    navigationType = AppBarNavigationType.Back(onBackClick),
                )
            }
        },
        bottomBar = {
            if (isInSelectionMode && selectionActions.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = LocalSpacing.current.x16),
                ) {
                    MegaFloatingToolbar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .testTag(SHARED_FILES_SELECTION_TOOLBAR_TAG),
                        actions = selectionActions,
                        onActionPressed = { action ->
                            (action as? SharedFilesSelectionAction)?.let(onSelectionAction)
                        },
                    )
                }
            }
        },
    ) { paddingValues ->
        when {
            uiState is SharedFilesUiState.Loading ||
                    (data != null && data.items.isEmpty() && data.isLoadingMore) ->
                NodesViewSkeleton(
                    modifier = Modifier.testTag(SHARED_FILES_LOADING_TAG),
                    contentPadding = paddingValues,
                )

            data == null -> Unit

            data.items.isEmpty() -> SharedFilesEmptyView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            )

            else -> SharedFilesList(
                data = data,
                selectedIds = selectedIds,
                contentPadding = paddingValues,
                zoneId = zoneId,
                onLoadMore = onLoadMore,
                onItemClick = { message ->
                    if (isInSelectionMode) {
                        onSelectionChange(selectedIds.toggle(message.messageId))
                    } else {
                        onFileClick(message)
                    }
                },
                onItemLongClick = { message ->
                    onSelectionChange(selectedIds.toggle(message.messageId))
                },
                onMoreClick = onMoreClick,
            )
        }
    }
}

@Composable
private fun SharedFilesList(
    data: SharedFilesUiState.Data,
    selectedIds: Set<Long>,
    contentPadding: PaddingValues,
    zoneId: ZoneId,
    onLoadMore: () -> Unit,
    onItemClick: (SharedFileMessage) -> Unit,
    onItemLongClick: (SharedFileMessage) -> Unit,
    onMoreClick: (messageId: Long) -> Unit,
) {
    val listState = rememberLazyListState()
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    val isNearEnd by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            // The layout info is empty before the first layout pass, and that must not count as
            // the end of the list, because the next page would then load before any row shows.
            layoutInfo.totalItemsCount > 0 &&
                    lastVisibleIndex >= layoutInfo.totalItemsCount - LOAD_MORE_THRESHOLD
        }
    }
    LaunchedEffect(isNearEnd, data.hasMore, data.isLoadingMore, data.items.size) {
        if (isNearEnd && data.hasMore && !data.isLoadingMore) currentOnLoadMore()
    }

    val fileTypeIconMapper = remember { FileTypeIconMapper() }
    val locale = LocalConfiguration.current.locales[0]
    val dateFormatter = remember(locale, zoneId) { sendDateFormatter(locale, zoneId) }
    val isInSelectionMode = selectedIds.isNotEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(SHARED_FILES_LIST_TAG),
        state = listState,
        contentPadding = contentPadding,
    ) {
        items(items = data.items, key = { it.messageId }) { message ->
            val file = message.file
            NodeListViewItem(
                modifier = Modifier.testTag(sharedFileRowTag(message.messageId)),
                title = file.name,
                subtitle = stringResource(
                    sharedR.string.chat_shared_files_item_subtitle,
                    senderName(message.sender),
                    dateFormatter.format(Instant.ofEpochSecond(message.timestamp)),
                ),
                icon = fileTypeIconMapper(file.type.extension),
                thumbnailData = message.thumbnailData(),
                showOffline = file.isAvailableOffline,
                isTakenDown = file.isTakenDown,
                isSelected = message.messageId in selectedIds,
                isInSelectionMode = isInSelectionMode,
                onMoreClicked = { onMoreClick(message.messageId) },
                onLongClicked = { onItemLongClick(message) },
                onSelectionCheckedChange = { onItemClick(message) },
                onItemClicked = { onItemClick(message) },
            )
        }
        if (data.isLoadingMore) {
            item(key = LOADING_MORE_KEY) {
                Box(modifier = Modifier.testTag(SHARED_FILES_LOADING_MORE_TAG)) {
                    NodeListViewItemSkeleton()
                }
            }
        }
    }
}

@Composable
private fun SharedFilesEmptyView(modifier: Modifier = Modifier) {
    EmptyStateView(
        modifier = modifier.testTag(SHARED_FILES_EMPTY_TAG),
        illustration = iconPackR.drawable.ic_files_glass,
        description = stringResource(sharedR.string.context_empty_shared_files),
        descriptionSpanStyles = mapOf(
            SpanIndicator('A') to SpanStyleWithAnnotation(
                megaSpanStyle = MegaSpanStyle.TextColorStyle(
                    SpanStyle(),
                    TextColor.Primary,
                ),
                annotation = null,
            ),
            SpanIndicator('B') to SpanStyleWithAnnotation(
                megaSpanStyle = MegaSpanStyle.TextColorStyle(
                    SpanStyle(),
                    TextColor.Secondary,
                ),
                annotation = null,
            ),
        ),
    )
}

@Composable
private fun senderName(sender: SharedFileSender): String = when (sender) {
    SharedFileSender.Me -> stringResource(sharedR.string.chat_last_message_sender_me)
    is SharedFileSender.Participant -> sender.name?.takeIf { it.isNotBlank() }
        ?: stringResource(sharedR.string.chat_last_message_sender_unknown)
}

/**
 * Thumbnail of the file of the message, or null when the file has no thumbnail, so that the file
 * type icon is shown instead.
 */
internal fun SharedFileMessage.thumbnailData(): ThumbnailData? =
    if (file.hasThumbnail) ChatThumbnailRequest(file.chatId, file.messageId) else null

private fun SharedFilesUiState.Data.selectionActions(
    selectedIds: Set<Long>,
): List<SharedFilesSelectionAction> = buildList {
    if (selectedIds.isEmpty()) return@buildList
    if (availableActions.canDownload) add(SharedFilesSelectionAction.Download)
    // The ViewModel makes one file at a time available offline.
    if (availableActions.canSaveOffline && selectedIds.size == 1) {
        add(SharedFilesSelectionAction.SaveOffline)
    }
    if (availableActions.canImport) add(SharedFilesSelectionAction.Import)
    if (availableActions.canForward) add(SharedFilesSelectionAction.Forward)
    if (canDelete(selectedIds)) add(SharedFilesSelectionAction.Remove)
}

private fun Set<Long>.toggle(messageId: Long): Set<Long> =
    if (messageId in this) this - messageId else this + messageId

private fun sendDateFormatter(locale: Locale, zoneId: ZoneId): DateTimeFormatter =
    DateTimeFormatter
        .ofPattern(DateFormat.getBestDateTimePattern(locale, SEND_DATE_SKELETON), locale)
        .withZone(zoneId)

private val messageIdsSaver = Saver<Set<Long>, LongArray>(
    save = { it.toLongArray() },
    restore = { it.toSet() },
)

/**
 * Number of rows from the end of the list at which the next page is requested.
 */
private const val LOAD_MORE_THRESHOLD = 5
private const val SEND_DATE_SKELETON = "d MMM yyyy HH:mm"
private const val LOADING_MORE_KEY = "loading_more"

internal const val SHARED_FILES_SCREEN_TAG = "shared_files_screen:screen"
internal const val SHARED_FILES_APP_BAR_TAG = "shared_files_screen:app_bar"
internal const val SHARED_FILES_SELECTION_APP_BAR_TAG = "shared_files_screen:selection_app_bar"
internal const val SHARED_FILES_SELECTION_TOOLBAR_TAG = "shared_files_screen:selection_toolbar"
internal const val SHARED_FILES_LOADING_TAG = "shared_files_screen:loading"
internal const val SHARED_FILES_LOADING_MORE_TAG = "shared_files_screen:loading_more"
internal const val SHARED_FILES_EMPTY_TAG = "shared_files_screen:empty"
internal const val SHARED_FILES_LIST_TAG = "shared_files_screen:list"

/**
 * Test tag of the row of the message with the given id.
 */
internal fun sharedFileRowTag(messageId: Long) = "shared_files_screen:row_$messageId"

@CombinedThemePreviews
@Composable
private fun SharedFilesScreenPreview() {
    AndroidThemeForPreviews {
        SharedFilesContent(
            uiState = SharedFilesPreviewData.data(),
            selectedIds = emptySet(),
            onSelectionChange = {},
            onBackClick = {},
            onLoadMore = {},
            onFileClick = {},
            onMoreClick = {},
            onSelectionAction = {},
            zoneId = ZoneId.of("UTC"),
        )
    }
}

@CombinedThemePreviews
@Composable
private fun SharedFilesScreenSelectionPreview() {
    AndroidThemeForPreviews {
        SharedFilesContent(
            uiState = SharedFilesPreviewData.data(),
            selectedIds = setOf(1L),
            onSelectionChange = {},
            onBackClick = {},
            onLoadMore = {},
            onFileClick = {},
            onMoreClick = {},
            onSelectionAction = {},
            zoneId = ZoneId.of("UTC"),
        )
    }
}

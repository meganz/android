package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.MegaReorderableLazyColumn
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaSearchTopAppBar
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionString
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.model.menu.MenuActionWithoutIcon
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.feature.mediaplayer.components.formatPlaybackTime
import mega.privacy.android.feature.mediaplayer.data.model.VideoQueueItem
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

internal data object VideoPlayerQueueSelectMenuAction : MenuActionWithoutIcon(
    descriptionRes = sharedR.string.general_select,
    testTag = VIDEO_PLAYER_QUEUE_SELECT_ACTION_TEST_TAG,
)

internal data object VideoPlayerQueueRemoveMenuAction : MenuActionString(
    icon = IconPack.Medium.Thin.Outline.X,
    descriptionRes = sharedR.string.general_remove,
    testTag = VIDEO_PLAYER_QUEUE_REMOVE_ACTION_TEST_TAG,
)

/**
 * The play queue, drawn over the player rather than as a destination of its own so that it shares
 * the screen's player. Laid out as the live queue is: what has played, what is playing and what
 * is next, each under its own header.
 *
 * The playing row always reads as paused, as the live queue's does. A row still to play moves
 * with a drag after a long press, as in the live queue.
 *
 * @param items The queue, in play order.
 * @param currentIndex Which row is playing.
 * @param currentPositionMs How far into the playing item playback is.
 * @param currentDurationMs Length of the playing item as the player reports it, used when the
 * item carries none.
 * @param isSelectMode Whether a tap on a row selects it.
 * @param selectedHandles Node handles of the selected rows.
 * @param searchQuery What the queue is searched for; null when the search is closed. The
 * results are the rows whose name holds it, listed without the headers.
 */
@Composable
internal fun VideoPlayerQueueContent(
    title: String,
    items: List<VideoQueueItem>,
    currentIndex: Int,
    currentPositionMs: Long,
    currentDurationMs: Long,
    isSelectMode: Boolean,
    selectedHandles: Set<Long>,
    searchQuery: String?,
    onBackClick: () -> Unit,
    onSelectClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onItemClick: (VideoQueueItem) -> Unit,
    onItemMove: (from: Int, to: Int) -> Unit,
    onSearchModeChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
    )

    val isSearching = searchQuery != null
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(currentIndex, isSearching) {
        if (!isSearching && currentIndex in items.indices) {
            listState.animateScrollToItem(currentIndex)
        }
    }
    LaunchedEffect(searchQuery) {
        if (searchQuery != null) listState.scrollToItem(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(QUEUE_PLAYED_BACKGROUND)
            // A tap that reaches the player under the queue would toggle its controls.
            .pointerInput(Unit) { detectTapGestures { } }
            .testTag(VIDEO_PLAYER_QUEUE_TEST_TAG),
    ) {
        if (isSelectMode) {
            MegaTopAppBar(
                title = if (selectedHandles.isEmpty()) {
                    stringResource(sharedR.string.video_player_queue_select_title)
                } else {
                    selectedHandles.size.toString()
                },
                navigationType = AppBarNavigationType.Back(onBackClick),
                actions = if (selectedHandles.isEmpty()) {
                    emptyList()
                } else {
                    listOf(VideoPlayerQueueRemoveMenuAction)
                },
                onActionPressed = { if (it == VideoPlayerQueueRemoveMenuAction) onRemoveClick() },
            )
        } else {
            MegaSearchTopAppBar(
                navigationType = AppBarNavigationType.Back(onBackClick),
                title = title,
                query = searchQuery.orEmpty(),
                onQueryChanged = onSearchQueryChange,
                isSearchingMode = isSearching,
                onSearchingModeChanged = onSearchModeChange,
                searchPlaceholder = stringResource(sharedR.string.search_bar_placeholder_text),
                onSearchAction = { keyboardController?.hide() },
                actions = if (isSearching) {
                    emptyList()
                } else {
                    listOf(MenuActionWithClick(VideoPlayerQueueSelectMenuAction, onSelectClick))
                },
            )
        }
        val hasUniqueHandles = remember(items) {
            items.all { it.handle != null } && items.distinctBy { it.handle }.size == items.size
        }
        // A move is by player index, which is a move by row only when the two orders agree.
        val canReorder = !isSearching && hasUniqueHandles && remember(items) {
            items.zipWithNext().all { (a, b) -> a.playerIndex.value < b.playerIndex.value }
        }
        // Reordered at once on each step of a drag. The next queue from the player replaces it.
        var localItems by remember(items, currentIndex) { mutableStateOf(items) }
        val rows = remember(localItems, currentIndex, searchQuery) {
            localItems.mapIndexed { index, item ->
                QueueRowModel.Video(
                    item = item,
                    section = when {
                        index < currentIndex -> QueueSection.Previous
                        index == currentIndex -> QueueSection.Playing
                        else -> QueueSection.Next
                    },
                    isFirst = index == 0,
                    isLast = index == localItems.lastIndex,
                )
            }.filter { it.matches(searchQuery) } + QueueRowModel.BottomInset
        }
        MegaReorderableLazyColumn(
            items = rows,
            // A handle stays with its row through a move and a player index does not, so a queue
            // that cannot be keyed on handles is not reordered.
            key = { row ->
                when (row) {
                    is QueueRowModel.Video ->
                        row.item.handle.takeIf { hasUniqueHandles } ?: row.item.playerIndex.value

                    QueueRowModel.BottomInset -> BOTTOM_INSET_KEY
                }
            },
            lazyListState = listState,
            modifier = Modifier.fillMaxWidth(),
            onMove = { from, to ->
                val upcoming = currentIndex + 1..localItems.lastIndex
                if (from.index in upcoming && to.index in upcoming) {
                    localItems = localItems.toMutableList().apply {
                        add(to.index, removeAt(from.index))
                    }
                    onItemMove(from.index, to.index)
                }
            },
            dragEnabled = {
                canReorder && it is QueueRowModel.Video && it.section == QueueSection.Next
            },
            // The rows of the live queue change places without an animation.
            itemAnimationEnabled = false,
        ) { row ->
            when (row) {
                is QueueRowModel.Video -> {
                    val isCurrent = row.section == QueueSection.Playing
                    QueueRow(
                        item = row.item,
                        section = row.section,
                        isFirst = row.isFirst,
                        isLast = row.isLast,
                        isSearchResult = isSearching,
                        isDraggable = canReorder && row.section == QueueSection.Next,
                        isSelectable = isSelectMode && !isCurrent && row.item.handle != null,
                        isSelected = row.item.handle in selectedHandles,
                        subtitle = if (isCurrent) {
                            val duration =
                                row.item.durationMs ?: currentDurationMs.takeIf { it > 0 } ?: 0L
                            "${formatPlaybackTime(currentPositionMs)} / ${formatPlaybackTime(duration)}"
                        } else {
                            row.item.durationMs?.let { formatPlaybackTime(it) }.orEmpty()
                        },
                        onClick = { onItemClick(row.item) },
                    )
                }

                // The last row ends above the navigation bar, and the rows scroll under it.
                QueueRowModel.BottomInset -> Spacer(
                    modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars),
                )
            }
        }
    }
}

private enum class QueueSection { Previous, Playing, Next }

private fun QueueRowModel.Video.matches(query: String?): Boolean =
    query == null || item.name.orEmpty().contains(query, ignoreCase = true)

private sealed interface QueueRowModel {
    data class Video(
        val item: VideoQueueItem,
        val section: QueueSection,
        val isFirst: Boolean,
        val isLast: Boolean,
    ) : QueueRowModel

    data object BottomInset : QueueRowModel
}

@Composable
private fun QueueRow(
    item: VideoQueueItem,
    section: QueueSection,
    isFirst: Boolean,
    isLast: Boolean,
    isSearchResult: Boolean,
    isDraggable: Boolean,
    isSelectable: Boolean,
    isSelected: Boolean,
    subtitle: String,
    onClick: () -> Unit,
) {
    val isCurrent = section == QueueSection.Playing
    // A search result has no section: no header, no footer, and the background of a played row.
    val isUpcoming = section == QueueSection.Next && !isSearchResult
    val rowBackground = if (isUpcoming) QUEUE_UPCOMING_BACKGROUND else QUEUE_PLAYED_BACKGROUND
    Column(modifier = Modifier.fillMaxWidth().background(rowBackground)) {
        if (!isSearchResult && (isCurrent || (isFirst && section == QueueSection.Previous))) {
            MegaText(
                text = stringResource(
                    if (isCurrent) {
                        sharedR.string.video_player_queue_now_playing_paused_header
                    } else {
                        sharedR.string.video_player_queue_previous_header
                    }
                ),
                textColor = TextColor.Accent,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(start = TEXT_START, top = HEADER_TOP_PADDING)
                    .testTag(VIDEO_PLAYER_QUEUE_HEADER_TEST_TAG),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ROW_MIN_HEIGHT)
                .clickable(onClick = onClick)
                .semantics { if (isSelectable) selected = isSelected }
                .testTag(VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelected) {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Solid.CheckCircle,
                    tint = IconColor.OnColor,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = ROW_HORIZONTAL_PADDING)
                        .size(THUMBNAIL_SIZE)
                        .padding(SELECTED_ICON_INSET)
                        .testTag(VIDEO_PLAYER_QUEUE_SELECTED_ICON_TEST_TAG),
                )
            } else {
                QueueThumbnail(item = item, showsPausedBadge = isCurrent)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = TEXT_SPACING),
            ) {
                MegaText(
                    text = item.name.orEmpty(),
                    textColor = TextColor.Primary,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                )
                MegaText(
                    text = subtitle,
                    textColor = TextColor.Secondary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
            if (isDraggable) {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Outline.Menu01,
                    tint = IconColor.OnColor,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = ROW_HORIZONTAL_PADDING)
                        .size(REORDER_ICON_SIZE)
                        .testTag(VIDEO_PLAYER_QUEUE_REORDER_TEST_TAG),
                )
            }
        }
        if (isCurrent && !isLast && !isSearchResult) {
            Box(modifier = Modifier.fillMaxWidth().background(QUEUE_UPCOMING_BACKGROUND)) {
                MegaText(
                    text = stringResource(sharedR.string.video_player_queue_next_header),
                    textColor = TextColor.Accent,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .padding(horizontal = TEXT_START, vertical = FOOTER_VERTICAL_PADDING)
                        .testTag(VIDEO_PLAYER_QUEUE_FOOTER_TEST_TAG),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (section == QueueSection.Previous || isSearchResult) {
                        QUEUE_PLAYED_BACKGROUND
                    } else {
                        QUEUE_UPCOMING_BACKGROUND
                    }
                )
                .padding(start = TEXT_START)
                .height(DIVIDER_THICKNESS)
                .background(QUEUE_DIVIDER),
        )
    }
}

@Composable
private fun QueueThumbnail(item: VideoQueueItem, showsPausedBadge: Boolean) {
    Box(
        modifier = Modifier
            .padding(start = ROW_HORIZONTAL_PADDING)
            .size(THUMBNAIL_SIZE)
            .clip(RoundedCornerShape(THUMBNAIL_CORNER_RADIUS)),
        contentAlignment = Alignment.Center,
    ) {
        NodeThumbnailView(
            data = item.handle?.let { ThumbnailRequest.fromHandle(it) },
            contentDescription = null,
            defaultImage = iconPackR.drawable.ic_video_medium_solid,
            layoutType = ThumbnailLayoutType.List,
            modifier = Modifier.fillMaxSize(),
        )
        if (showsPausedBadge) {
            Box(
                modifier = Modifier
                    .size(PAUSED_BADGE_SIZE)
                    .clip(CircleShape)
                    .background(Color.DarkGray)
                    .testTag(VIDEO_PLAYER_QUEUE_PAUSED_BADGE_TEST_TAG),
                contentAlignment = Alignment.Center,
            ) {
                MegaIcon(
                    imageVector = IconPack.Medium.Thin.Outline.Pause,
                    tint = IconColor.OnColor,
                    contentDescription = null,
                    modifier = Modifier.size(PAUSED_ICON_SIZE),
                )
            }
        }
    }
}

/** `dark_grey` in the live queue: the rows that have played, and the one playing. */
private val QUEUE_PLAYED_BACKGROUND = Color(0xFF151616)

/** `grey_800` in the live queue: the rows still to play. */
private val QUEUE_UPCOMING_BACKGROUND = Color(0xFF2E2E2E)

/** `white_alpha_012` in the live queue. */
private val QUEUE_DIVIDER = Color(0x1FFFFFFF)

/** Where the live queue starts its headers and dividers. */
private val TEXT_START = 72.dp

private val HEADER_TOP_PADDING = 20.dp

private val FOOTER_VERTICAL_PADDING = 10.dp

private val ROW_MIN_HEIGHT = 72.dp

private val ROW_HORIZONTAL_PADDING = 24.dp

private val TEXT_SPACING = 12.dp

private val THUMBNAIL_SIZE = 48.dp

private val THUMBNAIL_CORNER_RADIUS = 5.dp

/** Leaves the circle of the icon at the 40 dp of the live queue's. */
private val SELECTED_ICON_INSET = 1.5.dp

private val PAUSED_BADGE_SIZE = 24.dp

private val PAUSED_ICON_SIZE = 12.dp

private val REORDER_ICON_SIZE = 24.dp

private val DIVIDER_THICKNESS = 1.dp

/** Test tag for the play queue drawn over the player. */
const val VIDEO_PLAYER_QUEUE_TEST_TAG = "video_player:queue"

/** Test tag for the select option in the menu of the queue's top bar. */
const val VIDEO_PLAYER_QUEUE_SELECT_ACTION_TEST_TAG = "video_player:queue_select_action"

/** Test tag for the remove action of the queue's top bar in select mode. */
const val VIDEO_PLAYER_QUEUE_REMOVE_ACTION_TEST_TAG = "video_player:queue_remove_action"

/** Test tag for the icon that replaces the thumbnail of a selected row. */
const val VIDEO_PLAYER_QUEUE_SELECTED_ICON_TEST_TAG = "video_player:queue_selected_icon"

/** Test tag for a section header of the queue. */
const val VIDEO_PLAYER_QUEUE_HEADER_TEST_TAG = "video_player:queue_header"

/** Test tag for the "Next" footer under the playing row. */
const val VIDEO_PLAYER_QUEUE_FOOTER_TEST_TAG = "video_player:queue_footer"

/** Test tag for a row of the queue. */
const val VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG = "video_player:queue_item"

/** Test tag for the reorder handle of a row still to play. */
const val VIDEO_PLAYER_QUEUE_REORDER_TEST_TAG = "video_player:queue_reorder"

/** Test tag for the paused badge on the current row's thumbnail. */
const val VIDEO_PLAYER_QUEUE_PAUSED_BADGE_TEST_TAG = "video_player:queue_paused_badge"

private const val BOTTOM_INSET_KEY = "bottom_inset"

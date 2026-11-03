package mega.privacy.android.feature.mediaplayer.presentation

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.MegaReorderableLazyColumn
import mega.android.core.ui.components.toggle.Toggle
import mega.android.core.ui.theme.AndroidTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailData
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.feature.mediaplayer.components.AudioQueueWaveform
import mega.privacy.android.feature.mediaplayer.components.MediaPlayerLoadingIndicator
import mega.privacy.android.feature.mediaplayer.components.formatPlaybackTime
import mega.privacy.android.feature.mediaplayer.data.model.AudioQueueItem
import mega.privacy.android.feature.mediaplayer.presentation.model.AudioPlayerQueueUiState
import mega.privacy.android.feature.mediaplayer.presentation.model.PlayingFromSection
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.original.core.ui.controls.text.MegaSpannedText
import mega.privacy.android.shared.original.core.ui.model.MegaSpanStyle
import mega.privacy.android.shared.original.core.ui.model.SpanIndicator
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Queue list without a top bar or background of its own.
 *
 * The audio player renders it either as the right-hand pane in landscape or as a full-screen
 * overlay in portrait, and owns the background, top bar and window insets for both.
 *
 * @param lazyListState owned by the player, because the pane and the overlay are different
 * positions in the composition and a state remembered here would not survive a rotation.
 */
@Composable
internal fun AudioPlayerQueueContent(
    uiState: AudioPlayerQueueUiState,
    isPhaseTwoEnabled: Boolean,
    lazyListState: LazyListState,
    onQueueItemClick: (Int) -> Unit,
    onQueueItemMoved: (fromIndex: Int, toIndex: Int) -> Unit,
    onSetContinuousPlayback: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        AudioPlayerQueueUiState.Loading -> Box(
            modifier = modifier.testTag(AUDIO_PLAYER_QUEUE_LOADING_TAG),
            contentAlignment = Alignment.Center,
        ) {
            MediaPlayerLoadingIndicator(modifier = Modifier.size(48.dp))
        }

        is AudioPlayerQueueUiState.Data -> QueueContent(
            uiState = uiState,
            isPhaseTwoEnabled = isPhaseTwoEnabled,
            lazyListState = lazyListState,
            onQueueItemClick = onQueueItemClick,
            onQueueItemMoved = onQueueItemMoved,
            onSetContinuousPlayback = onSetContinuousPlayback,
            modifier = modifier.testTag(AUDIO_PLAYER_QUEUE_CONTENT_TAG),
        )
    }
}

/**
 * Test tag for the audio player queue list content
 */
internal const val AUDIO_PLAYER_QUEUE_CONTENT_TAG = "audio_player:queue_content"

/**
 * Test tag for the waveform that marks the current item in the audio player queue
 */
internal const val AUDIO_PLAYER_QUEUE_WAVEFORM_TAG = "audio_player:queue_waveform"

/**
 * Test tag for the audio player queue loading placeholder
 */
internal const val AUDIO_PLAYER_QUEUE_LOADING_TAG = "audio_player:queue_loading"

/**
 * Rows of the queue list. The headers and the bottom inset participate in the same lazy list as
 * the tracks so everything scrolls together, but only [Track] rows are draggable.
 */
private sealed interface QueueRowModel {
    val key: String

    data object ContinuousPlayback : QueueRowModel {
        override val key = "row_continuous_playback"
    }

    data object HeaderDivider : QueueRowModel {
        override val key = "row_header_divider"
    }

    data object NowPlaying : QueueRowModel {
        override val key = "row_now_playing"
    }

    data object PlayingFrom : QueueRowModel {
        override val key = "row_playing_from"
    }

    data class Track(val item: AudioQueueItem) : QueueRowModel {
        override val key get() = item.mediaId
    }

    data object BottomInset : QueueRowModel {
        override val key = "row_bottom_inset"
    }
}

@Composable
private fun QueueContent(
    uiState: AudioPlayerQueueUiState.Data,
    isPhaseTwoEnabled: Boolean,
    lazyListState: LazyListState,
    onQueueItemClick: (Int) -> Unit,
    onQueueItemMoved: (fromIndex: Int, toIndex: Int) -> Unit,
    onSetContinuousPlayback: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(uiState.items) {
        buildList {
            add(QueueRowModel.ContinuousPlayback)
            add(QueueRowModel.HeaderDivider)
            add(QueueRowModel.NowPlaying)
            add(QueueRowModel.PlayingFrom)
            uiState.items.forEach { add(QueueRowModel.Track(it)) }
            add(QueueRowModel.BottomInset)
        }
    }
    // Local working copy so each drag step reorders instantly; every step is committed to the
    // player, whose state emission rebuilds [rows] in the same order and resets this copy.
    var localRows by remember(rows) { mutableStateOf(rows) }
    val currentMediaId = uiState.items.getOrNull(uiState.currentQueueIndex)?.mediaId
    // Row index of the first track == number of header rows; derived so it can never drift
    // from the buildList block above.
    val headerRowCount = remember(rows) { rows.indexOfFirst { it is QueueRowModel.Track } }

    MegaReorderableLazyColumn(
        items = localRows,
        key = { it.key },
        lazyListState = lazyListState,
        modifier = modifier,
        onMove = { from, to ->
            val fromRow = localRows.getOrNull(from.index)
            val toRow = localRows.getOrNull(to.index)
            // Tracks can only swap with other tracks, which keeps them below the headers
            // and above the bottom inset.
            if (fromRow is QueueRowModel.Track && toRow is QueueRowModel.Track) {
                localRows = localRows.toMutableList().apply {
                    add(to.index, removeAt(from.index))
                }
                onQueueItemMoved(
                    from.index - headerRowCount,
                    to.index - headerRowCount,
                )
            }
        },
        // Dragging is timeline reordering; under shuffle the displayed order is the playback
        // order, which Media3 cannot reorder directly, so dragging is disabled.
        dragEnabled = { it is QueueRowModel.Track && !uiState.isShuffleEnabled },
        // Modifier.animateItem() leaves the rows unpainted after a fast fling at the end of the
        // list in landscape. See AND-25785.
        itemAnimationEnabled = false,
    ) { row ->
        when (row) {
            QueueRowModel.ContinuousPlayback -> ContinuousPlaybackRow(
                isEnabled = uiState.isContinuousPlayback,
                // Ignore toggle changes mid-scroll — they are almost always
                // accidental touches while flinging the list.
                onToggle = { enabled ->
                    if (!lazyListState.isScrollInProgress) {
                        onSetContinuousPlayback(enabled)
                    }
                },
            )

            QueueRowModel.HeaderDivider -> SubtleDivider()

            QueueRowModel.NowPlaying -> CurrentlyPlayingRow(
                title = uiState.currentTitle,
                artist = uiState.currentArtist,
                durationMs = uiState.currentDurationMs,
                artworkUri = uiState.currentArtworkUri,
                thumbnailData = uiState.currentThumbnailData,
            )

            QueueRowModel.PlayingFrom -> PlayingFromHeader(
                playingFromName = uiState.playingFromName,
                playingFromSection = uiState.playingFromSection,
            )

            is QueueRowModel.Track -> {
                val isCurrentItem = row.item.mediaId == currentMediaId
                QueueItemRow(
                    item = row.item,
                    isCurrentItem = isCurrentItem,
                    // Only the current row reads these, so the others stay stable across
                    // play/pause and across the position advancing.
                    isPlaying = isCurrentItem && uiState.isPlaying,
                    positionMs = uiState.currentPositionMs.takeIf { isCurrentItem },
                    isPhaseTwoEnabled = isPhaseTwoEnabled,
                    onClick = { onQueueItemClick(row.item.playerIndex) },
                )
            }

            QueueRowModel.BottomInset -> Spacer(
                modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars),
            )
        }
    }
}

@Composable
private fun ContinuousPlaybackRow(
    isEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MegaText(
                text = stringResource(sharedR.string.audio_player_continuous_playback_title),
                style = MaterialTheme.typography.bodyLarge,
                textColor = TextColor.Primary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            MegaText(
                text = stringResource(sharedR.string.audio_player_continuous_playback_description),
                style = MaterialTheme.typography.bodyMedium,
                textColor = TextColor.Secondary,
            )
        }
        Toggle(
            isChecked = isEnabled,
            onCheckedChange = { onToggle(it) },
        )
    }
}

@Composable
private fun CurrentlyPlayingRow(
    title: String?,
    artist: String?,
    durationMs: Long,
    artworkUri: String?,
    thumbnailData: ThumbnailData?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (artworkUri != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(artworkUri)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    error = painterResource(iconPackR.drawable.ic_audio_medium_solid),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                NodeThumbnailView(
                    data = thumbnailData,
                    contentDescription = null,
                    defaultImage = iconPackR.drawable.ic_audio_medium_solid,
                    layoutType = ThumbnailLayoutType.FullSize,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            MegaText(
                text = title ?: "",
                style = MaterialTheme.typography.titleLarge,
                textColor = TextColor.Primary,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            SecondaryLine(
                artist = artist,
                trailingText = formatPlaybackTime(durationMs).takeIf { durationMs > 0 },
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/**
 * Second line of a queue row: the artist, followed by the track length, which for the row of the
 * item being played is preceded by the position reached within it.
 *
 * The artist yields its width first so a long one never pushes the time off the row, and either
 * part may be missing: items built without a node have no length until they are played, and not
 * every track carries an artist tag.
 */
@Composable
private fun SecondaryLine(
    artist: String?,
    trailingText: String?,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val hasArtist = !artist.isNullOrBlank()
    if (!hasArtist && trailingText == null) return
    Spacer(modifier = Modifier.height(2.dp))
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasArtist) {
            MegaText(
                text = artist.orEmpty(),
                style = style,
                textColor = TextColor.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (trailingText != null) {
            MegaText(
                text = if (hasArtist) " • $trailingText" else trailingText,
                style = style,
                textColor = TextColor.Secondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlayingFromHeader(
    playingFromName: String?,
    playingFromSection: PlayingFromSection?,
    modifier: Modifier = Modifier,
) {
    val sourceName = when (playingFromSection) {
        PlayingFromSection.CloudDrive -> stringResource(sharedR.string.general_section_cloud_drive)
        PlayingFromSection.RubbishBin -> stringResource(sharedR.string.general_section_rubbish_bin)
        null -> playingFromName
    }
    if (sourceName.isNullOrBlank()) return
    MegaSpannedText(
        value = stringResource(sharedR.string.audio_player_playing_from_label, sourceName),
        baseStyle = MaterialTheme.typography.titleMedium,
        styles = mapOf(SpanIndicator('A') to MegaSpanStyle(color = TextColor.Primary)),
        color = TextColor.Secondary,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        maxLines = 1,
    )
}

@Composable
private fun QueueItemRow(
    item: AudioQueueItem,
    isCurrentItem: Boolean,
    isPlaying: Boolean,
    positionMs: Long?,
    isPhaseTwoEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            NodeThumbnailView(
                data = item.handle?.let { ThumbnailRequest.fromHandle(it) },
                contentDescription = null,
                defaultImage = iconPackR.drawable.ic_audio_medium_solid,
                layoutType = ThumbnailLayoutType.FullSize,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isCurrentItem) {
                    if (isPhaseTwoEnabled) {
                        AudioQueueWaveform(
                            isAnimating = isPlaying,
                            modifier = Modifier.testTag(AUDIO_PLAYER_QUEUE_WAVEFORM_TAG),
                        )
                    } else {
                        MegaIcon(
                            painter = rememberVectorPainter(IconPack.Small.Thin.Outline.Waveform),
                            tint = IconColor.Primary,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                MegaText(
                    text = item.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    textColor = TextColor.Primary,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
            }
            SecondaryLine(
                artist = item.artist,
                trailingText = item.durationMs?.let { duration ->
                    val length = formatPlaybackTime(duration)
                    if (positionMs == null) {
                        length
                    } else {
                        "${formatPlaybackTime(positionMs)}/$length"
                    }
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        MegaIcon(
            painter = rememberVectorPainter(IconPack.Small.Thin.Outline.QueueLine),
            tint = IconColor.Secondary,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Preview
@Composable
private fun AudioPlayerQueueContentPreview() {
    AndroidTheme(isDark = true) {
        AudioPlayerQueueContent(
            isPhaseTwoEnabled = true,
            lazyListState = rememberLazyListState(),
            uiState = AudioPlayerQueueUiState.Data(
                currentTitle = "Track A",
                currentArtist = "Artist A",
                isPlaying = true,
                playingFromName = "My Music",
                isContinuousPlayback = true,
                currentQueueIndex = 0,
                currentArtworkUri = null,
                currentPositionMs = 13_000L,
                currentDurationMs = 295_000L,
                currentThumbnailData = null,
                items = listOf(
                    AudioQueueItem(
                        mediaId = "a",
                        title = "Track A",
                        artist = "Artist A",
                        durationMs = 295_000L,
                    ),
                    AudioQueueItem(
                        mediaId = "b",
                        title = "Track B",
                        artist = "An artist with a name long enough to run out of room",
                        durationMs = 184_000L,
                    ),
                    AudioQueueItem(mediaId = "c", title = "Track C", artist = null),
                ),
            ),
            onQueueItemClick = {},
            onQueueItemMoved = { _, _ -> },
            onSetContinuousPlayback = {},
        )
    }
}

@Preview
@Composable
private fun QueueItemRowPlayingPreview() {
    AndroidTheme(isDark = true) {
        QueueItemRow(
            item = AudioQueueItem(
                mediaId = "a",
                title = "Track A",
                artist = "Artist A",
                durationMs = 295_000L,
            ),
            isCurrentItem = true,
            isPlaying = true,
            positionMs = 20_000L,
            isPhaseTwoEnabled = true,
            onClick = {},
        )
    }
}

@Preview
@Composable
private fun QueueItemRowIdlePreview() {
    AndroidTheme(isDark = true) {
        QueueItemRow(
            item = AudioQueueItem(mediaId = "b", title = "Track B", artist = null),
            isCurrentItem = false,
            isPlaying = false,
            positionMs = null,
            isPhaseTwoEnabled = true,
            onClick = {},
        )
    }
}

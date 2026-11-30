package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.mediaplayer.data.model.PlayerIndex
import mega.privacy.android.feature.mediaplayer.data.model.VideoQueueItem
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerMoreOption
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerUiState
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoQueueTitle

/**
 * Baseline screenshots for [VideoPlayerScreen].
 *
 * The picture itself cannot be captured — the surface is a `TextureView` with no video behind it
 * in a preview — so these goldens are about the controls and the black they sit on, which is the
 * whole of what this screen draws itself.
 *
 * Recorded in both themes although the player is always dark, and **the two goldens of a state
 * must be byte for byte the same**. The screen applies a dark theme to its own subtree, as the
 * live player gets from forcing night mode on its activity, so nothing inside it may vary with
 * the app theme. Any difference between the pair is the signal that something started following
 * the app theme when it should not.
 */
class VideoPlayerScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerLoading() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = true),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerPlaying() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false, playWhenReady = true),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerPaused() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false, playWhenReady = false),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    /**
     * A title longer than the bar, which is what most recordings and downloads carry.
     *
     * The golden holds the truncation: the title must end in an ellipsis between the back arrow
     * and the overflow button, and must not push either of them off the bar or wrap to a second
     * line.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerLongTitle() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(
                    isLoading = false,
                    playWhenReady = true,
                    title = "A recording with a title far longer than the bar can show.mp4",
                ),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    /**
     * A video that another app sent to MEGA. It has no node, so the bar shows "Save to MEGA" where
     * a MEGA video shows the more actions button. It is a single file, so there is no previous or next.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerExternalFile() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false, playWhenReady = true, isPlaylist = false),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
                onSaveToMegaClick = {},
            )
        }
    }

    /**
     * Every transport button dimmed, which is what the player draws before it has a queue and
     * what the next button keeps on the last item of one.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerTransportControlsDisabled() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(
                    isLoading = false,
                    playWhenReady = true,
                    transportEnabled = false,
                ),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    @PreviewTest
    @Preview(device = "spec:width=854dp,height=384dp")
    @Composable
    fun VideoPlayerLandscape() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false, playWhenReady = true),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerFullScreen() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false, playWhenReady = true)
                    .copy(isFullScreen = true, isZoomChipShown = true),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    /**
     * The more options rows. Rendered without the sheet, which draws in a window of its own that
     * the screenshot engine cannot reach.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerMoreOptions() {
        AndroidThemeForPreviews {
            VideoPlayerMoreOptionsContent(
                options = VideoPlayerMoreOption.entries,
                onOptionClick = {},
            )
        }
    }

    /** The play queue with all three sections, paused part way through the middle item. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerQueue() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false).copy(
                    queueItems = List(5) { index ->
                        VideoQueueItem(
                            name = "video$index.mp4",
                            handle = index.toLong(),
                            durationMs = 225_000L,
                            playerIndex = PlayerIndex(index),
                        )
                    },
                    currentQueueIndex = 2,
                    queueTitle = VideoQueueTitle.Text("Videos"),
                    isQueueShown = true,
                ),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    /** The play queue in select mode before a video is selected. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerQueueSelectMode() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false).copy(
                    queueItems = List(5) { index ->
                        VideoQueueItem(
                            name = "video$index.mp4",
                            handle = index.toLong(),
                            durationMs = 225_000L,
                            playerIndex = PlayerIndex(index),
                        )
                    },
                    currentQueueIndex = 2,
                    queueTitle = VideoQueueTitle.Text("Videos"),
                    isQueueShown = true,
                    isQueueInSelectMode = true,
                    selectedQueueHandles = emptySet(),
                ),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    /**
     * The results of a queue search, without the headers. The search field fades in, so it is
     * not drawn.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerQueueSearch() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false).copy(
                    queueItems = List(5) { index ->
                        VideoQueueItem(
                            name = "video$index.mp4",
                            handle = index.toLong(),
                            durationMs = 225_000L,
                            playerIndex = PlayerIndex(index),
                        )
                    },
                    currentQueueIndex = 2,
                    queueTitle = VideoQueueTitle.Text("Videos"),
                    isQueueShown = true,
                    queueSearchQuery = "video",
                ),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }

    /** The play queue in select mode with a video selected on each side of the playing one. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VideoPlayerQueueSelectedItems() {
        AndroidThemeForPreviews {
            VideoPlayerScreen(
                uiState = videoState(isLoading = false).copy(
                    queueItems = List(5) { index ->
                        VideoQueueItem(
                            name = "video$index.mp4",
                            handle = index.toLong(),
                            durationMs = 225_000L,
                            playerIndex = PlayerIndex(index),
                        )
                    },
                    currentQueueIndex = 2,
                    queueTitle = VideoQueueTitle.Text("Videos"),
                    isQueueShown = true,
                    isQueueInSelectMode = true,
                    selectedQueueHandles = setOf(0L, 3L),
                ),
                onSurfaceReady = {},
                onSurfaceReleased = {},
                onPlayPauseClick = {},
                onSeekTo = {},
                onPreviousClick = {},
                onRewindClick = {},
                onFastForwardClick = {},
                onNextClick = {},
                onPlayerTap = {},
                onBackClick = {},
                onMoreActionsClick = {},
                onShuffleClick = {},
                onRotateClick = {},
                onFullScreenClick = {},
                onMoreOptionsClick = {},
                onMoreOptionsDismiss = {},
                onPlayQueueClick = {},
                onQueueBackClick = {},
                onQueueSelectClick = {},
                onQueueRemoveClick = {},
                onQueueItemMove = { _, _ -> },
                onQueueSearchModeChange = {},
                onQueueSearchQueryChange = {},
                onQueueItemClick = {},
            )
        }
    }
}

private fun videoState(
    isLoading: Boolean,
    playWhenReady: Boolean = false,
    title: String = "video.mp4",
    isPlaylist: Boolean = true,
    transportEnabled: Boolean = true,
) = VideoPlayerUiState.Data(
    currentPlayingHandle = 1L,
    currentPlayingItemName = "video.mp4",
    launchSourceType = VideoPlayerLaunchSourceType.VideoBrowse,
    videoWidth = 1920,
    videoHeight = 1080,
    isLoading = isLoading,
    playWhenReady = playWhenReady,
    // A position partway through, so the scrub bar's played and unplayed halves are both in the
    // golden and a colour that stopped being applied would show up as a change.
    currentPositionMs = 72_000L,
    durationMs = 225_000L,
    isPlaying = playWhenReady && !isLoading,
    currentPlayingItemTitle = title,
    areControlsVisible = true,
    isPlaylist = isPlaylist,
    hasNext = transportEnabled,
    hasPrevious = transportEnabled,
    canRewind = transportEnabled,
    canFastForward = transportEnabled,
    isShuffleEnabled = false,
    canShuffle = false,
    isFullScreen = false,
    isZoomChipShown = false,
    requestedOrientation = null,
    queueItems = emptyList(),
    currentQueueIndex = 0,
    queueTitle = null,
    isMoreOptionsShown = false,
    isQueueShown = false,
    isQueueInSelectMode = false,
    selectedQueueHandles = emptySet(),
    queueSearchQuery = null,
)

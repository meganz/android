package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import android.content.res.Configuration
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidTheme
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.mediaplayer.components.MediaPlayerLoadingIndicator
import mega.privacy.android.feature.mediaplayer.components.VideoPlayerOverlayChip
import mega.privacy.android.feature.mediaplayer.components.VideoPlayerOverlayChipState
import mega.privacy.android.feature.mediaplayer.components.VideoPlayerSeekBar
import mega.privacy.android.feature.mediaplayer.data.model.VideoQueueItem
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.LARGEST_QUEUE_WITHOUT_PLAYLIST_ROW
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerMoreOption
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerUiState
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoQueueTitle

/**
 * Screen of the revamped video player.
 *
 * Shows the picture, the play/pause button and the scrub bar with the playback times; the queue,
 * subtitles, gestures and the rest arrive one feature at a time against
 * `.ref/video-player-feature-inventory.md`, each bringing the state and callbacks it needs.
 *
 * The controls and their scrim fade in and out together, driven by [VideoPlayerUiState.Data]
 * rather than by state held here, so the countdown that hides them can be tested.
 *
 * Stateless by convention — it never takes the ViewModel or a nav key.
 */
@Composable
internal fun VideoPlayerScreen(
    uiState: VideoPlayerUiState,
    onSurfaceReady: (TextureView) -> Unit,
    onSurfaceReleased: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPreviousClick: () -> Unit,
    onRewindClick: () -> Unit,
    onFastForwardClick: () -> Unit,
    onNextClick: () -> Unit,
    onPlayerTap: () -> Unit,
    onBackClick: () -> Unit,
    onMoreActionsClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onRotateClick: (isLandscape: Boolean) -> Unit,
    onFullScreenClick: () -> Unit,
    onMoreOptionsClick: () -> Unit,
    onMoreOptionsDismiss: () -> Unit,
    onPlayQueueClick: () -> Unit,
    onQueueBackClick: () -> Unit,
    onQueueSelectClick: () -> Unit,
    onQueueRemoveClick: () -> Unit,
    onQueueItemMove: (from: Int, to: Int) -> Unit,
    onQueueSearchModeChange: (Boolean) -> Unit,
    onQueueSearchQueryChange: (String) -> Unit,
    onQueueItemClick: (VideoQueueItem) -> Unit,
    modifier: Modifier = Modifier,
    onSaveToMegaClick: (() -> Unit)? = null,
) {
    // The picture is black whatever theme the app is in, and the controls are drawn white
    // for it. The live player gets this by forcing night mode on its own activity; this one
    // shares an activity with the rest of the app, so it takes the theme for its own subtree
    // instead. Same call the rebuilt audio player makes, including the legacy status bar
    // colour being left off, which AND-24916 showed puts a grey band behind the bars.
    AndroidTheme(isDark = true, useLegacyStatusBarColor = false) {
        VideoPlayerContent(
            uiState = uiState,
            onSurfaceReady = onSurfaceReady,
            onSurfaceReleased = onSurfaceReleased,
            onPlayPauseClick = onPlayPauseClick,
            onSeekTo = onSeekTo,
            onPreviousClick = onPreviousClick,
            onRewindClick = onRewindClick,
            onFastForwardClick = onFastForwardClick,
            onNextClick = onNextClick,
            onPlayerTap = onPlayerTap,
            onBackClick = onBackClick,
            onMoreActionsClick = onMoreActionsClick,
            onShuffleClick = onShuffleClick,
            onRotateClick = onRotateClick,
            onFullScreenClick = onFullScreenClick,
            onMoreOptionsClick = onMoreOptionsClick,
            onMoreOptionsDismiss = onMoreOptionsDismiss,
            onPlayQueueClick = onPlayQueueClick,
            onQueueBackClick = onQueueBackClick,
            onQueueSelectClick = onQueueSelectClick,
            onQueueRemoveClick = onQueueRemoveClick,
            onQueueItemMove = onQueueItemMove,
            onQueueSearchModeChange = onQueueSearchModeChange,
            onQueueSearchQueryChange = onQueueSearchQueryChange,
            onQueueItemClick = onQueueItemClick,
            modifier = modifier,
            onSaveToMegaClick = onSaveToMegaClick,
        )
    }
}

@Composable
private fun VideoPlayerContent(
    uiState: VideoPlayerUiState,
    onSurfaceReady: (TextureView) -> Unit,
    onSurfaceReleased: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPreviousClick: () -> Unit,
    onRewindClick: () -> Unit,
    onFastForwardClick: () -> Unit,
    onNextClick: () -> Unit,
    onPlayerTap: () -> Unit,
    onBackClick: () -> Unit,
    onMoreActionsClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onRotateClick: (isLandscape: Boolean) -> Unit,
    onFullScreenClick: () -> Unit,
    onMoreOptionsClick: () -> Unit,
    onMoreOptionsDismiss: () -> Unit,
    onPlayQueueClick: () -> Unit,
    onQueueBackClick: () -> Unit,
    onQueueSelectClick: () -> Unit,
    onQueueRemoveClick: () -> Unit,
    onQueueItemMove: (from: Int, to: Int) -> Unit,
    onQueueSearchModeChange: (Boolean) -> Unit,
    onQueueSearchQueryChange: (String) -> Unit,
    onQueueItemClick: (VideoQueueItem) -> Unit,
    modifier: Modifier = Modifier,
    onSaveToMegaClick: (() -> Unit)? = null,
) {
    val currentOnPlayerTap by rememberUpdatedState(onPlayerTap)

    // The same three insets the live player combines in `updateControllerViewPadding`. The host
    // draws edge to edge, so without this the seek bar sits under the navigation bar wherever
    // that bar is 3 buttons rather than a gesture area. The gesture inset also keeps a value
    // while the bars are hidden, which holds the bar still through most of the fade.
    val controlsBottomInset = WindowInsets.systemBars
        .union(WindowInsets.systemGestures)
        .union(WindowInsets.tappableElement)
        .asPaddingValues()
        .calculateBottomPadding()
    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            // The whole picture toggles the controls, as in the live player. A raw pointer
            // handler rather than `clickable`: that one merges the semantics of everything
            // inside it, which would hide the controls and the spinner from the semantics tree
            // and read as one node to TalkBack. The picture is also not a button, so it wants
            // neither a ripple nor a click action of its own.
            //
            // Keyed on Unit so the handler is never torn down: the position ticks while the
            // video plays, so a key that changed with it could cancel a gesture mid-tap.
            .pointerInput(Unit) {
                detectTapGestures { currentOnPlayerTap() }
            }
            // A pointer handler produces no semantics, so without this there is no node to
            // activate once the controls are hidden and a screen reader has no way to bring
            // them back. Declared on its own rather than through `clickable` so that the
            // controls below keep their own semantics.
            .semantics {
                onClick {
                    currentOnPlayerTap()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (uiState is VideoPlayerUiState.Data) {
            VideoSurface(
                videoWidth = uiState.videoWidth,
                videoHeight = uiState.videoHeight,
                isFullScreen = uiState.isFullScreen,
                onSurfaceReady = onSurfaceReady,
                onSurfaceReleased = onSurfaceReleased,
            )
            // The queue covers the controls but leaves them composed, so a screen reader could
            // still focus them.
            val coveredByQueue =
                if (uiState.isQueueShown) Modifier.clearAndSetSemantics { } else Modifier
            AnimatedVisibility(
                visible = uiState.areControlsVisible,
                enter = fadeIn(tween(CONTROLS_FADE_DURATION_MS)),
                exit = fadeOut(tween(CONTROLS_FADE_DURATION_MS)),
                modifier = coveredByQueue,
            ) {
                Box(
                    // The scrim is what keeps the white controls legible over a bright frame. In
                    // the live player the control layout is itself the scrim, which is why it
                    // appears and disappears with the strip rather than standing on its own.
                    modifier = Modifier.fillMaxSize().background(CONTROLS_SCRIM_COLOR),
                    contentAlignment = Alignment.Center,
                ) {
                    // Centred on the picture, with play/pause where the live player's spinner
                    // sits. That button swaps to a spinner while the player works towards a
                    // picture, so the screen never carries two at once.
                    VideoPlayerTransportControls(
                        isPlaying = uiState.playWhenReady,
                        isLoading = uiState.isLoading,
                        showsQueueButtons = uiState.isPlaylist,
                        hasNext = uiState.hasNext,
                        hasPrevious = uiState.hasPrevious,
                        canRewind = uiState.canRewind,
                        canFastForward = uiState.canFastForward,
                        isLandscape = isLandscape,
                        onPreviousClick = onPreviousClick,
                        onRewindClick = onRewindClick,
                        onPlayPauseClick = onPlayPauseClick,
                        onFastForwardClick = onFastForwardClick,
                        onNextClick = onNextClick,
                    )
                    val seekBar: @Composable (Modifier) -> Unit = { barModifier ->
                        VideoPlayerSeekBar(
                            currentPositionMs = uiState.currentPositionMs,
                            durationMs = uiState.durationMs,
                            onSeekTo = onSeekTo,
                            isLandscape = isLandscape,
                            modifier = barModifier,
                        )
                    }
                    val toolbar: @Composable (Modifier) -> Unit = { toolbarModifier ->
                        VideoPlayerToolbar(
                            isShuffleEnabled = uiState.isShuffleEnabled,
                            canShuffle = uiState.canShuffle,
                            isFullScreen = uiState.isFullScreen,
                            onShuffleClick = onShuffleClick,
                            onRotateClick = { onRotateClick(isLandscape) },
                            onFullScreenClick = onFullScreenClick,
                            onMoreOptionsClick = onMoreOptionsClick,
                            isLandscape = isLandscape,
                            modifier = toolbarModifier,
                        )
                    }
                    // The strip sits directly on the insets. The live layout declares margins and
                    // a padding around it, but `updateControllerViewPadding` replaces them with
                    // the insets at runtime, so the margins and the padding are never on screen.
                    if (isLandscape) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                // The live player's side insets: the largest of the system bars,
                                // system gestures, tappable element and display cutout insets.
                                .windowInsetsPadding(
                                    WindowInsets.systemBars
                                        .union(WindowInsets.systemGestures)
                                        .union(WindowInsets.tappableElement)
                                        .union(WindowInsets.displayCutout)
                                        .only(WindowInsetsSides.Horizontal)
                                )
                                .padding(bottom = controlsBottomInset),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            seekBar(
                                Modifier
                                    .weight(1f)
                                    .padding(bottom = LANDSCAPE_SEEK_BAR_BOTTOM_MARGIN)
                            )
                            toolbar(Modifier)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = controlsBottomInset),
                        ) {
                            seekBar(Modifier)
                            toolbar(Modifier.padding(top = TOOLBAR_TOP_MARGIN))
                        }
                    }
                }
            }
            if (uiState.isZoomChipShown) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (isLandscape) {
                                ZOOM_CHIP_BOTTOM_MARGIN_LANDSCAPE
                            } else {
                                ZOOM_CHIP_BOTTOM_MARGIN_PORTRAIT
                            }
                        )
                        .testTag(VIDEO_PLAYER_ZOOM_CHIP_TEST_TAG),
                ) {
                    VideoPlayerOverlayChip(
                        state = if (uiState.isFullScreen) {
                            VideoPlayerOverlayChipState.Zoom.FillScreen
                        } else {
                            VideoPlayerOverlayChipState.Zoom.FitToScreen
                        }
                    )
                }
            }
            // Declared after the controls so it paints over their scrim. The scrim fills the
            // whole picture, so a bar drawn before it reads at half strength. Its own block
            // rather than part of theirs because the live player fades its top bar on a
            // linear curve and its control strip on the default one: same trigger, same
            // duration, different curve.
            AnimatedVisibility(
                visible = uiState.areControlsVisible,
                enter = fadeIn(tween(CONTROLS_FADE_DURATION_MS, easing = LinearEasing)),
                exit = fadeOut(tween(CONTROLS_FADE_DURATION_MS, easing = LinearEasing)),
                modifier = Modifier.align(Alignment.TopCenter).then(coveredByQueue),
            ) {
                VideoPlayerTopBar(
                    title = uiState.currentPlayingItemTitle,
                    onBackPressed = onBackClick,
                    onMoreActionsClicked = onMoreActionsClick,
                    onSaveToMegaClicked = onSaveToMegaClick,
                    // The bar insets itself by the system bars and the cutout, so only the
                    // landscape navigation bar column is left to clear. In landscape the bar
                    // stops before it rather than running under it, as the live player's does.
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)
                    ),
                )
            }
            if (uiState.isQueueShown) {
                BackHandler(onBack = onQueueBackClick)
                VideoPlayerQueueContent(
                    title = when (val title = uiState.queueTitle) {
                        is VideoQueueTitle.Resource -> stringResource(title.id)
                        is VideoQueueTitle.Text -> title.value
                        null -> ""
                    },
                    items = uiState.queueItems,
                    currentIndex = uiState.currentQueueIndex,
                    currentPositionMs = uiState.currentPositionMs,
                    currentDurationMs = uiState.durationMs,
                    isSelectMode = uiState.isQueueInSelectMode,
                    selectedHandles = uiState.selectedQueueHandles,
                    searchQuery = uiState.queueSearchQuery,
                    onBackClick = onQueueBackClick,
                    onSelectClick = onQueueSelectClick,
                    onRemoveClick = onQueueRemoveClick,
                    onItemMove = onQueueItemMove,
                    onSearchModeChange = onQueueSearchModeChange,
                    onSearchQueryChange = onQueueSearchQueryChange,
                    onItemClick = onQueueItemClick,
                )
            }
            if (uiState.isMoreOptionsShown) {
                val offersQueue = uiState.queueItems.size > LARGEST_QUEUE_WITHOUT_PLAYLIST_ROW
                VideoPlayerMoreOptionsBottomSheet(
                    options = remember(offersQueue) { moreOptionsFor(offersQueue) },
                    // Only the play queue has behaviour yet; the other rows just close the sheet.
                    onOptionClick = { option ->
                        onMoreOptionsDismiss()
                        if (option == VideoPlayerMoreOption.Playlist) onPlayQueueClick()
                    },
                    onDismiss = onMoreOptionsDismiss,
                )
            }
        } else if (uiState.showsLoadingIndicator) {
            // Only before the launch resolves: from then on the play/pause button carries the
            // spinner, as the live player's does.
            MediaPlayerLoadingIndicator(
                modifier = Modifier
                    .size(LOADING_INDICATOR_SIZE)
                    .testTag(VIDEO_PLAYER_LOADING_TEST_TAG)
            )
        }
    }
}

/** The rows the sheet shows. Only the play queue is conditional so far. */
private fun moreOptionsFor(offersQueue: Boolean): List<VideoPlayerMoreOption> =
    VideoPlayerMoreOption.entries.filter { it != VideoPlayerMoreOption.Playlist || offersQueue }

@CombinedThemePreviews
@Composable
private fun VideoPlayerScreenExternalFilePreview() {
    AndroidThemeForPreviews {
        VideoPlayerScreen(
            uiState = VideoPlayerUiState.Data(
                currentPlayingHandle = 0L,
                currentPlayingItemName = "video.mp4",
                launchSourceType = VideoPlayerLaunchSourceType.External,
                videoWidth = 1920,
                videoHeight = 1080,
                isLoading = false,
                playWhenReady = true,
                currentPositionMs = 72_000L,
                durationMs = 225_000L,
                isPlaying = true,
                currentPlayingItemTitle = "video.mp4",
                areControlsVisible = true,
                isPlaylist = false,
                hasNext = false,
                hasPrevious = true,
                canRewind = true,
                canFastForward = true,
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
            onSaveToMegaClick = {},
        )
    }
}

private val LOADING_INDICATOR_SIZE = 48.dp

/** Where the live player places the zoom chip above the bottom of the picture. */
private val ZOOM_CHIP_BOTTOM_MARGIN_PORTRAIT = 145.dp
private val ZOOM_CHIP_BOTTOM_MARGIN_LANDSCAPE = 110.dp

/**
 * Centres the bar on the buttons beside it in landscape, as the live layout does: half of the
 * 52dp button height minus half of the bar's 26dp touch target.
 */
private val LANDSCAPE_SEEK_BAR_BOTTOM_MARGIN = 13.dp

/** What the live layout leaves between the scrub bar and the row of buttons under it. */
private val TOOLBAR_TOP_MARGIN = 4.dp

/**
 * How long the controls take to fade, matching the live player's `CONTROLLER_FADE_DURATION_MS`.
 *
 * The duration only. The live player fades its control strip with `View.animate().alpha()` and so
 * takes that animator's default curve, which Compose has no exact equivalent of; the default curve
 * here is close enough at this duration that the two are not told apart side by side.
 */
private const val CONTROLS_FADE_DURATION_MS = 300

/**
 * Black at 50%, the live player's `grey_alpha_050`. A fixed value rather than a theme colour
 * because the live player has no night variant for it: the picture is dark whatever the app
 * theme is, and the controls above it are white either way.
 */
private val CONTROLS_SCRIM_COLOR = Color.Black.copy(alpha = 0.5f)

/** The chip that names the zoom mode after the full screen button is pressed. */
const val VIDEO_PLAYER_ZOOM_CHIP_TEST_TAG = "video_player:zoom_chip"

/** The spinner shown while the launch is still being resolved. */
const val VIDEO_PLAYER_LOADING_TEST_TAG = "video_player:loading"

/** The play/pause toggle, which also carries the spinner once playback has started. */
const val VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG = "video_player:play_pause"

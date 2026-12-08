package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.mediaplayer.components.VIDEO_PLAYER_SEEK_BAR_TEST_TAG
import mega.privacy.android.feature.mediaplayer.components.VIDEO_PLAYER_TIME_TEST_TAG
import mega.android.core.ui.components.menu.TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.feature.mediaplayer.data.model.PlayerIndex
import mega.privacy.android.feature.mediaplayer.data.model.VideoQueueItem
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerMoreOption
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerUiState
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoQueueTitle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import mega.privacy.android.shared.resources.R as sharedR

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class VideoPlayerScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun data(
        videoWidth: Int = 1920,
        videoHeight: Int = 1080,
        isLoading: Boolean = false,
        playWhenReady: Boolean = false,
        currentPositionMs: Long = 0L,
        durationMs: Long = 0L,
        isPlaying: Boolean = false,
        currentPlayingItemTitle: String = "video.mp4",
        areControlsVisible: Boolean = true,
        isPlaylist: Boolean = true,
        hasNext: Boolean = true,
        hasPrevious: Boolean = true,
        canRewind: Boolean = true,
        canFastForward: Boolean = true,
        isShuffleEnabled: Boolean = false,
        canShuffle: Boolean = true,
        isFullScreen: Boolean = false,
        isZoomChipShown: Boolean = false,
        isMoreOptionsShown: Boolean = false,
        queueItems: List<VideoQueueItem> = emptyList(),
        currentQueueIndex: Int = 0,
        isQueueShown: Boolean = false,
        queueTitle: VideoQueueTitle? = VideoQueueTitle.Text(QUEUE_TITLE),
        isQueueInSelectMode: Boolean = false,
        selectedQueueHandles: Set<Long> = emptySet(),
        queueSearchQuery: String? = null,
    ) = VideoPlayerUiState.Data(
        currentPlayingHandle = 1L,
        currentPlayingItemName = "video.mp4",
        launchSourceType = VideoPlayerLaunchSourceType.VideoBrowse,
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        isLoading = isLoading,
        playWhenReady = playWhenReady,
        currentPositionMs = currentPositionMs,
        durationMs = durationMs,
        isPlaying = isPlaying,
        currentPlayingItemTitle = currentPlayingItemTitle,
        areControlsVisible = areControlsVisible,
        isPlaylist = isPlaylist,
        hasNext = hasNext,
        hasPrevious = hasPrevious,
        canRewind = canRewind,
        canFastForward = canFastForward,
        isShuffleEnabled = isShuffleEnabled,
        canShuffle = canShuffle,
        isFullScreen = isFullScreen,
        isZoomChipShown = isZoomChipShown,
        requestedOrientation = null,
        queueItems = queueItems,
        currentQueueIndex = currentQueueIndex,
        queueTitle = queueTitle,
        isMoreOptionsShown = isMoreOptionsShown,
        isQueueShown = isQueueShown,
        isQueueInSelectMode = isQueueInSelectMode,
        selectedQueueHandles = selectedQueueHandles,
        queueSearchQuery = queueSearchQuery,
    )

    private fun queue(size: Int, durationMs: Long? = 60_000L) = List(size) { index ->
        VideoQueueItem(
            name = "video$index.mp4",
            handle = (index + 1).toLong(),
            durationMs = durationMs,
            playerIndex = PlayerIndex(index),
        )
    }

    /**
     * Rendered inside a fixed box rather than the whole screen, so the bounds the picture is laid
     * out to are a known number instead of whatever the test device reports.
     */
    private fun setScreen(
        uiState: VideoPlayerUiState,
        onPlayPauseClick: () -> Unit = {},
        onSeekTo: (Long) -> Unit = {},
        onPreviousClick: () -> Unit = {},
        onRewindClick: () -> Unit = {},
        onFastForwardClick: () -> Unit = {},
        onNextClick: () -> Unit = {},
        onPlayerTap: () -> Unit = {},
        onBackClick: () -> Unit = {},
        onMoreActionsClick: () -> Unit = {},
        onShuffleClick: () -> Unit = {},
        onRotateClick: (Boolean) -> Unit = {},
        onFullScreenClick: () -> Unit = {},
        onMoreOptionsClick: () -> Unit = {},
        onMoreOptionsDismiss: () -> Unit = {},
        onPlayQueueClick: () -> Unit = {},
        onQueueBackClick: () -> Unit = {},
        onQueueSelectClick: () -> Unit = {},
        onQueueRemoveClick: () -> Unit = {},
        onQueueItemMove: (Int, Int) -> Unit = { _, _ -> },
        onQueueSearchModeChange: (Boolean) -> Unit = {},
        onQueueSearchQueryChange: (String) -> Unit = {},
        onQueueItemClick: (VideoQueueItem) -> Unit = {},
        onSaveToMegaClick: (() -> Unit)? = null,
        containerWidth: Dp = CONTAINER_WIDTH,
        containerHeight: Dp = CONTAINER_HEIGHT,
    ) {
        composeTestRule.setContent {
            Box(modifier = Modifier.size(containerWidth, containerHeight)) {
                VideoPlayerScreen(
                    uiState = uiState,
                    onSurfaceReady = {},
                    onSurfaceReleased = {},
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
                    onSaveToMegaClick = onSaveToMegaClick,
                )
            }
        }
    }

    @Test
    fun `test that no picture is shown while the launch is being resolved`() {
        setScreen(VideoPlayerUiState.Loading)

        composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that no picture is shown when the launch source is unusable`() {
        setScreen(VideoPlayerUiState.InvalidLaunchSource)

        composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the picture fills the container before the video size is known`() {
        setScreen(data(videoWidth = 0, videoHeight = 0))

        val bounds = composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG)
            .assertIsDisplayed()
            .getBoundsInRoot()

        assertThat((bounds.right.value - bounds.left.value)).isWithin(TOLERANCE).of(CONTAINER_WIDTH.value)
        assertThat((bounds.bottom.value - bounds.top.value)).isWithin(TOLERANCE).of(CONTAINER_HEIGHT.value)
    }

    @Test
    fun `test that the picture is laid out to the video aspect ratio`() {
        // 16:9 inside a 4:3 container: the width is taken and the height derived, which is what
        // letterboxing a landscape video looks like.
        setScreen(data(videoWidth = 1920, videoHeight = 1080))

        val bounds = composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG)
            .assertIsDisplayed()
            .getBoundsInRoot()

        assertThat((bounds.right.value - bounds.left.value)).isWithin(TOLERANCE).of(CONTAINER_WIDTH.value)
        assertThat((bounds.bottom.value - bounds.top.value)).isWithin(TOLERANCE).of(CONTAINER_WIDTH.value * 1080f / 1920f)
    }

    @Test
    fun `test that the picture covers the container in full screen`() {
        // 16:9 inside a 4:3 container, which leaves bars above and below until it is zoomed.
        setScreen(data(videoWidth = 1920, videoHeight = 1080, isFullScreen = true))

        val bounds = composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG).getBoundsInRoot()

        assertThat((bounds.bottom.value - bounds.top.value)).isWithin(TOLERANCE).of(CONTAINER_HEIGHT.value)
    }

    @Test
    fun `test that a portrait video is laid out to the container height`() {
        // 9:16 inside a 4:3 container: taking the width would overflow, so the height is taken
        // instead and the width derived.
        setScreen(data(videoWidth = 1080, videoHeight = 1920))

        val bounds = composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG)
            .assertIsDisplayed()
            .getBoundsInRoot()

        assertThat((bounds.bottom.value - bounds.top.value)).isWithin(TOLERANCE).of(CONTAINER_HEIGHT.value)
        assertThat((bounds.right.value - bounds.left.value))
            .isWithin(TOLERANCE).of(CONTAINER_HEIGHT.value * 1080f / 1920f)
    }

    @Test
    fun `test that the loading indicator is shown while the launch is being resolved`() {
        setScreen(VideoPlayerUiState.Loading)

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_LOADING_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that no loading indicator is shown when the launch source is unusable`() {
        setScreen(VideoPlayerUiState.InvalidLaunchSource)

        // The screen is closing, so a spinner would flash on the way out.
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_LOADING_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the launch spinner gives way to the play pause button once the launch resolves`() {
        // Two spinners at once is what this guards against: from Data onwards the one inside the
        // play/pause button is the only one, matching the live player.
        setScreen(data(isLoading = true))

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_LOADING_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the play pause button shows no icon while the player works towards a picture`() {
        setScreen(data(isLoading = true, playWhenReady = true))

        composeTestRule.onNodeWithContentDescription(PAUSE_DESCRIPTION).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(PLAY_DESCRIPTION).assertDoesNotExist()
    }

    @Test
    fun `test that the play pause button shows pause while playback is running`() {
        setScreen(data(isLoading = false, playWhenReady = true))

        composeTestRule.onNodeWithContentDescription(PAUSE_DESCRIPTION).assertIsDisplayed()
    }

    @Test
    fun `test that the play pause button shows play while playback is paused`() {
        setScreen(data(isLoading = false, playWhenReady = false))

        composeTestRule.onNodeWithContentDescription(PLAY_DESCRIPTION).assertIsDisplayed()
    }

    @Test
    fun `test that tapping the play pause button reports the click`() {
        var clicks = 0
        setScreen(data(isLoading = false, playWhenReady = true), onPlayPauseClick = { clicks++ })

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG).performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `test that the scrub bar and the playback times are shown once the launch resolves`() {
        setScreen(data(currentPositionMs = 12_000L, durationMs = 225_000L))

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SEEK_BAR_TEST_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_TIME_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that no controls are shown while the launch is being resolved`() {
        setScreen(VideoPlayerUiState.Loading)

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SEEK_BAR_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_TIME_TEST_TAG).assertDoesNotExist()
        TRANSPORT_TEST_TAGS.forEach {
            composeTestRule.onNodeWithTag(it).assertDoesNotExist()
        }
    }

    @Test
    fun `test that the transport controls are shown once the launch resolves`() {
        setScreen(data(), containerWidth = TRANSPORT_CONTAINER_WIDTH, containerHeight = TRANSPORT_CONTAINER_HEIGHT)

        TRANSPORT_TEST_TAGS.forEach {
            composeTestRule.onNodeWithTag(it).assertIsDisplayed()
        }
    }

    @Test
    fun `test that previous and next are not shown when the launch is not a playlist`() {
        setScreen(data(isPlaylist = false), containerWidth = TRANSPORT_CONTAINER_WIDTH, containerHeight = TRANSPORT_CONTAINER_HEIGHT)

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_PREVIOUS_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_NEXT_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_REWIND_TEST_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_FAST_FORWARD_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that a transport control the player would refuse is not usable`() {
        setScreen(
            data(hasNext = false, hasPrevious = false, canRewind = false, canFastForward = false),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        // Still drawn, as the live player draws them: dimmed and inert rather than removed, so
        // the row keeps its layout and play/pause stays on centre.
        TRANSPORT_TEST_TAGS.forEach {
            composeTestRule.onNodeWithTag(it).assertIsDisplayed().assertIsNotEnabled()
        }
    }

    @Test
    fun `test that a refused transport control reports no click`() {
        val pressed = mutableListOf<String>()
        setScreen(
            data(hasNext = false),
            onNextClick = { pressed += VIDEO_PLAYER_NEXT_TEST_TAG },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_NEXT_TEST_TAG).performClick()

        assertThat(pressed).isEmpty()
    }

    @Test
    fun `test that each transport control reports its own click`() {
        val pressed = mutableListOf<String>()
        setScreen(
            data(),
            onPreviousClick = { pressed += VIDEO_PLAYER_PREVIOUS_TEST_TAG },
            onRewindClick = { pressed += VIDEO_PLAYER_REWIND_TEST_TAG },
            onFastForwardClick = { pressed += VIDEO_PLAYER_FAST_FORWARD_TEST_TAG },
            onNextClick = { pressed += VIDEO_PLAYER_NEXT_TEST_TAG },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        // Pressed in layout order, which is not the order the callbacks are declared in: the
        // live player puts rewind outside previous, and this guards the wiring against that.
        TRANSPORT_TEST_TAGS.forEach { composeTestRule.onNodeWithTag(it).performClick() }

        assertThat(pressed).isEqualTo(TRANSPORT_TEST_TAGS)
    }

    @Test
    fun `test that no controls are shown when they are hidden`() {
        setScreen(data(areControlsVisible = false), containerWidth = TRANSPORT_CONTAINER_WIDTH, containerHeight = TRANSPORT_CONTAINER_HEIGHT)

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SEEK_BAR_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_TIME_TEST_TAG).assertDoesNotExist()
        TRANSPORT_TEST_TAGS.forEach {
            composeTestRule.onNodeWithTag(it).assertDoesNotExist()
        }
    }

    @Test
    fun `test that the picture is still shown when the controls are hidden`() {
        setScreen(data(areControlsVisible = false))

        composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that tapping the picture reports the tap`() {
        var taps = 0
        setScreen(data(areControlsVisible = false), onPlayerTap = { taps++ })

        composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG).performClick()

        assertThat(taps).isEqualTo(1)
    }

    @Test
    fun `test that tapping the scrim beside the controls reports the tap`() {
        var taps = 0
        setScreen(data(), onPlayerTap = { taps++ }, containerWidth = TRANSPORT_CONTAINER_WIDTH, containerHeight = TRANSPORT_CONTAINER_HEIGHT)

        // Putting the controls away by tapping past them is the common gesture, and the scrim
        // covers the whole picture while they are up. It takes no pointer input of its own, so
        // the tap has to reach the picture underneath. Aimed near the top edge rather than at
        // the node's centre, where the play/pause button sits and would take the tap itself.
        composeTestRule.onNodeWithTag(VIDEO_SURFACE_TEST_TAG).performTouchInput {
            click(Offset(centerX, 4f))
        }

        assertThat(taps).isEqualTo(1)
    }

    @Test
    fun `test that tapping a control does not report a tap on the picture`() {
        var taps = 0
        setScreen(
            data(),
            onPlayerTap = { taps++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        // The whole picture takes taps, and the controls sit on top of it. A control press that
        // also reached the picture would toggle the controls away under the user's finger.
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG).performClick()
        TRANSPORT_TEST_TAGS.forEach { composeTestRule.onNodeWithTag(it).performClick() }

        assertThat(taps).isEqualTo(0)
    }

    @Test
    fun `test that the top bar shows what is playing once the launch resolves`() {
        setScreen(
            data(currentPlayingItemTitle = "holiday.mp4"),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_TOP_BAR_TEST_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText("holiday.mp4").assertIsDisplayed()
    }

    @Test
    fun `test that no top bar is shown when the controls are hidden`() {
        setScreen(
            data(areControlsVisible = false),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_TOP_BAR_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that tapping back reports the click`() {
        var clicks = 0
        setScreen(
            data(),
            onBackClick = { clicks++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithContentDescription(BACK_DESCRIPTION).performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `test that tapping more actions reports the click`() {
        var clicks = 0
        setScreen(
            data(),
            onMoreActionsClick = { clicks++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_MORE_ACTIONS_BUTTON_TEST_TAG).performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `test that save to mega replaces more actions when the screen gets a save callback`() {
        setScreen(
            data(),
            onSaveToMegaClick = {},
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SAVE_TO_MEGA_BUTTON_TEST_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_MORE_ACTIONS_BUTTON_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that save to mega is not shown when the screen gets no save callback`() {
        setScreen(data(), containerWidth = TRANSPORT_CONTAINER_WIDTH, containerHeight = TRANSPORT_CONTAINER_HEIGHT)

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SAVE_TO_MEGA_BUTTON_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that tapping save to mega reports the click`() {
        var clicks = 0
        setScreen(
            data(),
            onSaveToMegaClick = { clicks++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SAVE_TO_MEGA_BUTTON_TEST_TAG).performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `test that no controls are shown when the launch source is unusable`() {
        setScreen(VideoPlayerUiState.InvalidLaunchSource)

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SEEK_BAR_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_TIME_TEST_TAG).assertDoesNotExist()
        TRANSPORT_TEST_TAGS.forEach {
            composeTestRule.onNodeWithTag(it).assertDoesNotExist()
        }
    }

    @Test
    @Config(qualifiers = "land")
    fun `test that the toolbar buttons are 52dp squares in landscape`() {
        setScreen(
            data(),
            containerWidth = LANDSCAPE_CONTAINER_WIDTH,
            containerHeight = LANDSCAPE_CONTAINER_HEIGHT,
        )

        val speed = composeTestRule.onNodeWithTag(VIDEO_PLAYER_SPEED_TEST_TAG).getBoundsInRoot()
        assertThat((speed.right - speed.left).value).isWithin(TOLERANCE).of(52f)
        assertThat((speed.bottom - speed.top).value).isWithin(TOLERANCE).of(52f)
    }

    @Test
    @Config(qualifiers = "land")
    fun `test that the scrub bar ends where the toolbar starts in landscape`() {
        setScreen(
            data(),
            containerWidth = LANDSCAPE_CONTAINER_WIDTH,
            containerHeight = LANDSCAPE_CONTAINER_HEIGHT,
        )

        val bar = composeTestRule.onNodeWithTag(VIDEO_PLAYER_SEEK_BAR_TEST_TAG).getBoundsInRoot()
        val speed = composeTestRule.onNodeWithTag(VIDEO_PLAYER_SPEED_TEST_TAG).getBoundsInRoot()
        assertThat(bar.right.value).isWithin(TOLERANCE).of(speed.left.value)
    }

    @Test
    @Config(qualifiers = "land")
    fun `test that the scrub bar is centred on the toolbar buttons in landscape`() {
        setScreen(
            data(),
            containerWidth = LANDSCAPE_CONTAINER_WIDTH,
            containerHeight = LANDSCAPE_CONTAINER_HEIGHT,
        )

        val bar = composeTestRule.onNodeWithTag(VIDEO_PLAYER_SEEK_BAR_TEST_TAG).getBoundsInRoot()
        val speed = composeTestRule.onNodeWithTag(VIDEO_PLAYER_SPEED_TEST_TAG).getBoundsInRoot()
        assertThat(((bar.top + bar.bottom) / 2).value)
            .isWithin(TOLERANCE)
            .of(((speed.top + speed.bottom) / 2).value)
    }

    @Test
    @Config(qualifiers = "land")
    fun `test that the toolbar buttons are 5dp apart and end 5dp from the edge in landscape`() {
        setScreen(
            data(),
            containerWidth = LANDSCAPE_CONTAINER_WIDTH,
            containerHeight = LANDSCAPE_CONTAINER_HEIGHT,
        )

        val speed = composeTestRule.onNodeWithTag(VIDEO_PLAYER_SPEED_TEST_TAG).getBoundsInRoot()
        val shuffle = composeTestRule.onNodeWithTag(VIDEO_PLAYER_SHUFFLE_TEST_TAG).getBoundsInRoot()
        val moreOptions = composeTestRule.onNodeWithTag(VIDEO_PLAYER_MORE_OPTIONS_BUTTON_TEST_TAG)
            .getBoundsInRoot()
        assertThat((shuffle.left - speed.right).value).isWithin(TOLERANCE).of(5f)
        assertThat((LANDSCAPE_CONTAINER_WIDTH - moreOptions.right).value)
            .isWithin(TOLERANCE)
            .of(5f)
    }

    @Test
    @Config(qualifiers = "land")
    fun `test that the transport controls are grouped around play pause in landscape`() {
        setScreen(
            data(),
            containerWidth = LANDSCAPE_CONTAINER_WIDTH,
            containerHeight = LANDSCAPE_CONTAINER_HEIGHT,
        )

        fun bounds(tag: String) = composeTestRule.onNodeWithTag(tag).getBoundsInRoot()
        val rewind = bounds(VIDEO_PLAYER_REWIND_TEST_TAG)
        val previous = bounds(VIDEO_PLAYER_PREVIOUS_TEST_TAG)
        val playPause = bounds(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG)
        val next = bounds(VIDEO_PLAYER_NEXT_TEST_TAG)
        val fastForward = bounds(VIDEO_PLAYER_FAST_FORWARD_TEST_TAG)
        assertThat(((playPause.left + playPause.right) / 2).value)
            .isWithin(TOLERANCE)
            .of(LANDSCAPE_CONTAINER_WIDTH.value / 2)
        assertThat((previous.left - rewind.right).value).isWithin(TOLERANCE).of(20f)
        assertThat((playPause.left - previous.right).value).isWithin(TOLERANCE).of(15f)
        assertThat((next.left - playPause.right).value).isWithin(TOLERANCE).of(20f)
        assertThat((fastForward.left - next.right).value).isWithin(TOLERANCE).of(20f)
    }

    @Test
    @Config(qualifiers = "land")
    fun `test that rewind and fast forward sit beside play pause in landscape without a queue`() {
        setScreen(
            data(isPlaylist = false),
            containerWidth = LANDSCAPE_CONTAINER_WIDTH,
            containerHeight = LANDSCAPE_CONTAINER_HEIGHT,
        )

        fun bounds(tag: String) = composeTestRule.onNodeWithTag(tag).getBoundsInRoot()
        val rewind = bounds(VIDEO_PLAYER_REWIND_TEST_TAG)
        val playPause = bounds(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG)
        val fastForward = bounds(VIDEO_PLAYER_FAST_FORWARD_TEST_TAG)
        assertThat(((playPause.left + playPause.right) / 2).value)
            .isWithin(TOLERANCE)
            .of(LANDSCAPE_CONTAINER_WIDTH.value / 2)
        assertThat((playPause.left - rewind.right).value).isWithin(TOLERANCE).of(20f)
        assertThat((fastForward.left - playPause.right).value).isWithin(TOLERANCE).of(20f)
    }

    private companion object {
        /**
         * 4:3, and small enough to fit the default Robolectric screen — a container wider than
         * the screen is clipped by the root constraints and the measured bounds stop matching
         * what was asked for.
         */
        val CONTAINER_WIDTH = 240.dp
        val CONTAINER_HEIGHT = 180.dp
        const val TOLERANCE = 1f

        /**
         * The transport row needs 312dp — five buttons at 52dp, 56dp for play/pause, and the
         * live player's 24dp margin at each end — so the container the picture tests use is too
         * narrow for it. 320dp is the narrowest screen the app ships on, and the Robolectric
         * default, so this is also the tightest real fit.
         */
        val TRANSPORT_CONTAINER_WIDTH = 320.dp

        /**
         * Tall enough that the strip along the bottom clears the transport row in the middle, as
         * it does on any real screen. At the 180dp the picture tests use, the two overlap and a
         * press on a transport button lands on the strip instead.
         */
        val TRANSPORT_CONTAINER_HEIGHT = 460.dp

        /** Fits the default Robolectric screen turned to landscape, which is 470dp by 320dp. */
        val LANDSCAPE_CONTAINER_WIDTH = 460.dp
        val LANDSCAPE_CONTAINER_HEIGHT = 300.dp

        /** What `AppBarNavigationType.Back` labels its affordance with in the core-ui top bar. */
        const val BACK_DESCRIPTION = "Navigation Icon"

        /** What `VideoPlayerPlayPauseButton` labels its icon with; it carries no string resource. */
        const val PLAY_DESCRIPTION = "Play"
        const val PAUSE_DESCRIPTION = "Pause"
        const val QUEUE_TITLE = "Videos"

        /** The four buttons flanking play/pause, in the order the live player lays them out. */
        val TRANSPORT_TEST_TAGS = listOf(
            VIDEO_PLAYER_REWIND_TEST_TAG,
            VIDEO_PLAYER_PREVIOUS_TEST_TAG,
            VIDEO_PLAYER_NEXT_TEST_TAG,
            VIDEO_PLAYER_FAST_FORWARD_TEST_TAG,
        )
    }
    @Test
    fun `test that the control strip shows its row of buttons`() {
        setScreen(data())

        listOf(
            VIDEO_PLAYER_SPEED_TEST_TAG,
            VIDEO_PLAYER_REPEAT_TEST_TAG,
            VIDEO_PLAYER_ROTATE_TEST_TAG,
            VIDEO_PLAYER_FULL_SCREEN_TEST_TAG,
            VIDEO_PLAYER_MORE_OPTIONS_BUTTON_TEST_TAG,
        ).forEach { composeTestRule.onNodeWithTag(it).assertIsDisplayed() }
    }

    @Test
    fun `test that a tap on an unwired button does not reach the picture`() {
        var taps = 0
        setScreen(
            data(),
            onPlayerTap = { taps++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        listOf(
            VIDEO_PLAYER_SPEED_TEST_TAG,
            VIDEO_PLAYER_REPEAT_TEST_TAG,
        ).forEach { composeTestRule.onNodeWithTag(it).performClick() }

        // The picture hides the controls on any tap that reaches it.
        assertThat(taps).isEqualTo(0)
    }

    @Test
    fun `test that the shuffle button asks to switch shuffle`() {
        var clicks = 0
        setScreen(data(isShuffleEnabled = true), onShuffleClick = { clicks++ })

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SHUFFLE_TEST_TAG)
            .assertIsSelected()
            .performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `test that the rotate button reports portrait when the screen is in portrait`() {
        val reported = mutableListOf<Boolean>()
        setScreen(data(), onRotateClick = { reported += it })

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_ROTATE_TEST_TAG).performClick()

        assertThat(reported).containsExactly(false)
    }

    @Test
    @Config(qualifiers = "land")
    fun `test that the rotate button reports landscape when the screen is in landscape`() {
        val reported = mutableListOf<Boolean>()
        setScreen(
            data(),
            containerWidth = LANDSCAPE_CONTAINER_WIDTH,
            containerHeight = LANDSCAPE_CONTAINER_HEIGHT,
            onRotateClick = { reported += it },
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_ROTATE_TEST_TAG).performClick()

        assertThat(reported).containsExactly(true)
    }

    @Test
    fun `test that the full screen button asks to switch full screen`() {
        var clicks = 0
        setScreen(data(isFullScreen = true), onFullScreenClick = { clicks++ })

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_FULL_SCREEN_TEST_TAG)
            .assertIsSelected()
            .performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `test that the full screen button is not selected outside full screen`() {
        setScreen(data(isFullScreen = false))

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_FULL_SCREEN_TEST_TAG).assertIsNotSelected()
    }

    @Test
    fun `test that the zoom chip names fill screen in full screen`() {
        setScreen(data(isFullScreen = true, isZoomChipShown = true))

        composeTestRule.onNodeWithText(sharedR.string.video_player_zoom_fill_screen)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the zoom chip names fit to screen outside full screen`() {
        setScreen(data(isFullScreen = false, isZoomChipShown = true))

        composeTestRule.onNodeWithText(sharedR.string.video_player_zoom_fit_to_screen)
            .assertIsDisplayed()
    }

    @Test
    fun `test that no zoom chip is shown when it is not asked for`() {
        setScreen(data(isFullScreen = true, isZoomChipShown = false))

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_ZOOM_CHIP_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the shuffle button does nothing when the queue is too short`() {
        var clicks = 0
        var taps = 0
        setScreen(
            data(canShuffle = false),
            onShuffleClick = { clicks++ },
            onPlayerTap = { taps++ },
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_SHUFFLE_TEST_TAG)
            .assertIsNotEnabled()
            .performClick()

        assertThat(clicks).isEqualTo(0)
        assertThat(taps).isEqualTo(0)
    }

    @Test
    fun `test that the more options button asks for the sheet`() {
        var opened = 0
        var nodeActions = 0
        setScreen(
            data(),
            onMoreOptionsClick = { opened++ },
            onMoreActionsClick = { nodeActions++ },
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_MORE_OPTIONS_BUTTON_TEST_TAG).performClick()

        assertThat(opened).isEqualTo(1)
        // The top bar's button is the node actions, which is a different menu.
        assertThat(nodeActions).isEqualTo(0)
    }

    @Test
    fun `test that the more options sheet shows its four rows`() {
        setScreen(data(isMoreOptionsShown = true, queueItems = queue(3)))

        VideoPlayerMoreOption.entries.forEach { option ->
            composeTestRule.onNodeWithTag(option.testTag, useUnmergedTree = true).assertExists()
        }
    }

    @Test
    fun `test that the more options sheet is absent until it is opened`() {
        setScreen(data(isMoreOptionsShown = false))

        composeTestRule.onNodeWithTag(
            VideoPlayerMoreOption.Playlist.testTag,
            useUnmergedTree = true,
        ).assertDoesNotExist()
    }

    @Test
    fun `test that tapping a more options row closes the sheet`() {
        var dismissed = 0
        setScreen(data(isMoreOptionsShown = true), onMoreOptionsDismiss = { dismissed++ })

        composeTestRule.onNodeWithTag(
            VideoPlayerMoreOption.Lock.testTag,
            useUnmergedTree = true,
        ).performClick()
        composeTestRule.waitForIdle()

        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun `test that the more options sheet has no playlist row when the queue is two items or fewer`() {
        setScreen(data(isMoreOptionsShown = true, queueItems = queue(2)))

        composeTestRule.onNodeWithTag(
            VideoPlayerMoreOption.Playlist.testTag,
            useUnmergedTree = true,
        ).assertDoesNotExist()
        composeTestRule.onNodeWithTag(
            VideoPlayerMoreOption.Lock.testTag,
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `test that tapping the playlist row asks for the queue`() {
        var opened = 0
        var dismissed = 0
        setScreen(
            data(isMoreOptionsShown = true, queueItems = queue(3)),
            onMoreOptionsDismiss = { dismissed++ },
            onPlayQueueClick = { opened++ },
        )

        composeTestRule.onNodeWithTag(
            VideoPlayerMoreOption.Playlist.testTag,
            useUnmergedTree = true,
        ).performClick()
        composeTestRule.waitForIdle()

        assertThat(dismissed).isEqualTo(1)
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun `test that the queue is absent until it is opened`() {
        setScreen(data(queueItems = queue(3)))

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_QUEUE_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the queue shows the section name when its title is a resource`() {
        setScreen(
            data(
                queueItems = queue(3),
                isQueueShown = true,
                queueTitle = VideoQueueTitle.Resource(sharedR.string.section_recents),
            ),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithText(sharedR.string.section_recents).assertExists()
    }

    @Test
    fun `test that the queue shows its title and a header for each section`() {
        setScreen(
            data(queueItems = queue(3), currentQueueIndex = 1, isQueueShown = true),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithText(QUEUE_TITLE).assertExists()
        composeTestRule.onNodeWithText(sharedR.string.video_player_queue_previous_header)
            .assertExists()
        composeTestRule.onNodeWithText(sharedR.string.video_player_queue_now_playing_paused_header)
            .assertExists()
        composeTestRule.onNodeWithText(sharedR.string.video_player_queue_next_header).assertExists()
        composeTestRule.onAllNodesWithTag(VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG).assertCountEquals(3)
    }

    @Test
    fun `test that the paused playing row shows its position, a badge and no reorder handle`() {
        setScreen(
            data(
                queueItems = queue(3),
                currentQueueIndex = 1,
                isQueueShown = true,
                currentPositionMs = 30_000L,
                durationMs = 225_000L,
            ),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        // The row's own duration, not the one the player reports.
        composeTestRule.onNodeWithText("0:30 / 1:00").assertExists()
        composeTestRule.onAllNodesWithText("1:00").assertCountEquals(2)
        composeTestRule.onNodeWithTag(
            VIDEO_PLAYER_QUEUE_PAUSED_BADGE_TEST_TAG,
            useUnmergedTree = true,
        ).assertExists()
        // One row is still to play, and only that one can be reordered.
        composeTestRule.onAllNodesWithTag(
            VIDEO_PLAYER_QUEUE_REORDER_TEST_TAG,
            useUnmergedTree = true,
        ).assertCountEquals(1)
    }

    @Test
    fun `test that no row shows a reorder handle when two rows share a handle`() {
        assertNoReorderHandle(queue(3).map { it.copy(handle = 1L) })
    }

    @Test
    fun `test that no row shows a reorder handle when a row has no handle`() {
        assertNoReorderHandle(queue(3).map { it.copy(handle = null) })
    }

    @Test
    fun `test that no row shows a reorder handle when the queue is shuffled`() {
        assertNoReorderHandle(queue(3).reversed())
    }

    @Test
    fun `test that the search shows the matching rows without headers or reorder handles`() {
        setScreen(
            data(
                queueItems = queue(5),
                currentQueueIndex = 1,
                isQueueShown = true,
                queueSearchQuery = "VIDEO",
            ),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onAllNodesWithTag(VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG, useUnmergedTree = true)
            .assertCountEquals(5)
        listOf(
            VIDEO_PLAYER_QUEUE_HEADER_TEST_TAG,
            VIDEO_PLAYER_QUEUE_FOOTER_TEST_TAG,
            VIDEO_PLAYER_QUEUE_REORDER_TEST_TAG,
        ).forEach { tag ->
            composeTestRule.onAllNodesWithTag(tag, useUnmergedTree = true).assertCountEquals(0)
        }
    }

    @Test
    fun `test that the search shows only the rows whose name holds the query`() {
        setScreen(
            data(
                queueItems = queue(5),
                currentQueueIndex = 1,
                isQueueShown = true,
                queueSearchQuery = "video3",
            ),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onAllNodesWithTag(VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG, useUnmergedTree = true)
            .assertCountEquals(1)
        composeTestRule.onNodeWithText("video3.mp4").assertExists()
    }

    @Test
    fun `test that the search shows no rows when no name holds the query`() {
        setScreen(
            data(queueItems = queue(5), isQueueShown = true, queueSearchQuery = "zzz"),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onAllNodesWithTag(VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG, useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `test that typing in the search field reports the query`() {
        var query: String? = null
        setScreen(
            data(queueItems = queue(3), isQueueShown = true, queueSearchQuery = ""),
            onQueueSearchQueryChange = { query = it },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNode(hasSetTextAction()).performTextInput("vid")
        composeTestRule.waitForIdle()

        assertThat(query).isEqualTo("vid")
    }

    private fun assertNoReorderHandle(queueItems: List<VideoQueueItem>) {
        setScreen(
            data(
                queueItems = queueItems,
                currentQueueIndex = 0,
                isQueueShown = true,
            ),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onAllNodesWithTag(
            VIDEO_PLAYER_QUEUE_REORDER_TEST_TAG,
            useUnmergedTree = true,
        ).assertCountEquals(0)
    }

    @Test
    fun `test that the playing row takes the duration from the player when its item has none`() {
        setScreen(
            data(
                queueItems = queue(3, durationMs = null),
                isQueueShown = true,
                currentPositionMs = 72_000L,
                durationMs = 225_000L,
            ),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithText("1:12 / 3:45").assertExists()
    }

    @Test
    fun `test that system back closes the queue and not the player`() {
        var queueClosed = 0
        var playerClosed = 0
        setScreen(
            data(queueItems = queue(3), isQueueShown = true),
            onBackClick = { playerClosed++ },
            onQueueBackClick = { queueClosed++ },
        )

        composeTestRule.runOnUiThread {
            composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        assertThat(queueClosed).isEqualTo(1)
        assertThat(playerClosed).isEqualTo(0)
    }

    @Test
    fun `test that the select option of the queue menu asks for the select mode`() {
        var selected = 0
        setScreen(
            data(queueItems = queue(3), isQueueShown = true),
            onQueueSelectClick = { selected++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithTag(TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE).performClick()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_QUEUE_SELECT_ACTION_TEST_TAG).performClick()

        assertThat(selected).isEqualTo(1)
    }

    @Test
    fun `test that the queue in select mode shows its title and no remove action when nothing is selected`() {
        setScreen(
            data(queueItems = queue(3), isQueueShown = true, isQueueInSelectMode = true),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithText(sharedR.string.video_player_queue_select_title)
            .assertExists()
        composeTestRule.onNodeWithText(QUEUE_TITLE).assertDoesNotExist()
        composeTestRule.onNodeWithTag(VIDEO_PLAYER_QUEUE_REMOVE_ACTION_TEST_TAG)
            .assertDoesNotExist()
        composeTestRule
            .onNodeWithTag(VIDEO_PLAYER_QUEUE_SELECTED_ICON_TEST_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the queue in select mode shows the count and marks the selected rows`() {
        setScreen(
            data(
                queueItems = queue(4),
                isQueueShown = true,
                isQueueInSelectMode = true,
                selectedQueueHandles = setOf(2L, 4L),
            ),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithText("2").assertExists()
        composeTestRule
            .onAllNodesWithTag(VIDEO_PLAYER_QUEUE_SELECTED_ICON_TEST_TAG, useUnmergedTree = true)
            .assertCountEquals(2)
        composeTestRule.onAllNodes(isSelected()).assertCountEquals(2)
        // The playing row is the first of the four, and it cannot be selected.
        composeTestRule.onAllNodes(isNotSelected()).assertCountEquals(1)
    }

    @Test
    fun `test that a row without a handle is not selectable in select mode`() {
        setScreen(
            data(
                queueItems = queue(3).map { it.copy(handle = null) },
                isQueueShown = true,
                isQueueInSelectMode = true,
            ),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onAllNodes(isNotSelected()).assertCountEquals(0)
    }

    @Test
    fun `test that the remove action of the queue asks to remove the selected rows`() {
        var removed = 0
        setScreen(
            data(
                queueItems = queue(3),
                isQueueShown = true,
                isQueueInSelectMode = true,
                selectedQueueHandles = setOf(2L),
            ),
            onQueueRemoveClick = { removed++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithTag(VIDEO_PLAYER_QUEUE_REMOVE_ACTION_TEST_TAG).performClick()

        assertThat(removed).isEqualTo(1)
    }

    @Test
    fun `test that the back arrow of the queue asks to close it`() {
        var closed = 0
        setScreen(
            data(queueItems = queue(3), isQueueShown = true),
            onQueueBackClick = { closed++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        // A single node: the player's own bar under the queue is out of the semantics tree.
        composeTestRule.onNodeWithContentDescription(BACK_DESCRIPTION).performClick()

        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `test that a tap on a queue row reports that item`() {
        val items = queue(3)
        var tapped: VideoQueueItem? = null
        setScreen(
            data(queueItems = items, currentQueueIndex = 0, isQueueShown = true),
            onQueueItemClick = { tapped = it },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onAllNodesWithTag(VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG)[2].performClick()

        assertThat(tapped).isEqualTo(items[2])
    }

    @Test
    fun `test that a tap on a search result reports that item`() {
        val items = queue(5)
        var tapped: VideoQueueItem? = null
        setScreen(
            data(
                queueItems = items,
                currentQueueIndex = 0,
                isQueueShown = true,
                queueSearchQuery = "video3",
            ),
            onQueueItemClick = { tapped = it },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onAllNodesWithTag(VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG)[0].performClick()

        assertThat(tapped).isEqualTo(items[3])
    }

    @Test
    fun `test that the playing row reads as paused whatever the player is doing`() {
        setScreen(
            data(queueItems = queue(3), isQueueShown = true, playWhenReady = true),
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onNodeWithText(sharedR.string.video_player_queue_now_playing_paused_header)
            .assertExists()
        composeTestRule.onNodeWithTag(
            VIDEO_PLAYER_QUEUE_PAUSED_BADGE_TEST_TAG,
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `test that a tap on a queue row does not reach the picture`() {
        var taps = 0
        setScreen(
            data(queueItems = queue(3), isQueueShown = true),
            onPlayerTap = { taps++ },
            containerWidth = TRANSPORT_CONTAINER_WIDTH,
            containerHeight = TRANSPORT_CONTAINER_HEIGHT,
        )

        composeTestRule.onAllNodesWithTag(VIDEO_PLAYER_QUEUE_ITEM_TEST_TAG)[0].performClick()

        assertThat(taps).isEqualTo(0)
    }
}

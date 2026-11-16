package mega.privacy.android.feature.mediaplayer.presentation

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.feature.mediaplayer.components.AUDIO_PLAYER_ARTWORK_TAG
import mega.privacy.android.feature.mediaplayer.components.AUDIO_PLAYER_CURRENT_ARTWORK_TAG
import mega.privacy.android.feature.mediaplayer.components.AUDIO_PLAYER_NEIGHBOUR_ARTWORK_TAG
import mega.privacy.android.feature.mediaplayer.components.AudioMetadataSection
import mega.privacy.android.feature.mediaplayer.components.AUDIO_PLAYER_DOUBLE_TAP_SEEK_AREA_TAG
import mega.privacy.android.feature.mediaplayer.components.DoubleTapSeekArea
import mega.privacy.android.feature.mediaplayer.components.AUDIO_PLAYER_DOUBLE_TAP_SEEK_OVERLAY_TAG
import mega.privacy.android.feature.mediaplayer.presentation.model.AudioPlayerUiState
import mega.privacy.android.feature.mediaplayer.presentation.model.DoubleTapSeekFeedback
import mega.privacy.android.feature.mediaplayer.presentation.model.TrackArtwork
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class AudioPlayerScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    // Analytics.tracker throws when uninitialised, and the gesture callbacks track events.
    @Before
    fun setUp() {
        Analytics.initialise(mock<AnalyticsTracker>())
    }

    @After
    fun tearDown() {
        Analytics.initialise(null as AnalyticsTracker?)
    }

    private fun defaultData(
        isPlaying: Boolean = false,
        isLoading: Boolean = false,
        title: String? = null,
        artist: String? = null,
        currentPlayingItemName: String? = null,
        repeatMode: Int = Player.REPEAT_MODE_OFF,
        shuffleEnabled: Boolean = false,
        hasNext: Boolean = true,
        previousArtwork: TrackArtwork? = null,
        nextArtwork: TrackArtwork? = null,
    ) = AudioPlayerUiState.Data(
        isPlaying = isPlaying,
        isLoading = isLoading,
        currentPosition = 0L,
        duration = 0L,
        title = title,
        artist = artist,
        artworkUri = null,
        repeatMode = repeatMode,
        shuffleEnabled = shuffleEnabled,
        currentPlayingHandle = -1L,
        currentPlayingItemName = currentPlayingItemName,
        hasPlaylist = false,
        hasNext = hasNext,
        currentAdapterType = -1,
        thumbnailData = null,
        previewData = null,
        nodeSourceType = NodeSourceType.MEDIA_PLAYER_DEFAULT,
        fileLinkUrl = null,
        localFilePath = null,
        chatId = null,
        msgId = null,
        currentPlaybackSpeed = 1f,
        currentMediaItemId = "media-item",
        artwork = null,
        previousArtwork = previousArtwork,
        nextArtwork = nextArtwork,
    )

    /**
     * A track that has an image to draw. The carousel only moves towards a neighbour it can
     * show, so a swipe test needs one on the side it swipes towards.
     */
    private fun neighbourArtwork() =
        TrackArtwork(
            artworkUri = "file:///neighbour.jpg",
            thumbnailData = null,
            previewData = null,
            embeddedArtwork = null,
        )

    private fun setContent(
        uiState: AudioPlayerUiState = defaultData(),
        // The production configuration. Phase two only changes how the artwork is drawn, which
        // these assertions do not reach, so no case here overrides it.
        isPhaseTwoEnabled: Boolean = false,
        isInCall: Boolean = false,
        isPodcastMode: Boolean = true,
        onPlayPauseClicked: () -> Unit = {},
        onSeekTo: (Long) -> Unit = {},
        onNextClicked: () -> Unit = {},
        onPreviousClicked: () -> Unit = {},
        onShuffleClicked: () -> Unit = {},
        onRepeatClicked: () -> Unit = {},
        onPlaylistClicked: () -> Unit = {},
        onBackPressed: () -> Unit = {},
        onMoreActionsClicked: () -> Unit = {},
        onToggleMode: () -> Unit = {},
        onSeekForward15: () -> Unit = {},
        onSeekBackward15: () -> Unit = {},
        onDoubleTapSeekForward: () -> Unit = {},
        onDoubleTapSeekBackward: () -> Unit = {},
        onSpeedClicked: () -> Unit = {},
        onSleepTimerClicked: () -> Unit = {},
        onSwipeToNext: () -> Unit = {},
        onSwipeToPrevious: () -> Unit = {},
        onArtworkLoaded: (Bitmap?) -> Unit = {},
        doubleTapSeekFeedback: DoubleTapSeekFeedback? = null,
        queueContent: (@Composable (Modifier, LazyListState) -> Unit)? = null,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        // A restoration test has to set the content through its own tester instead.
        setter: (@Composable () -> Unit) -> Unit = composeTestRule::setContent,
    ) {
        setter {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                AudioPlayerScreen(
                    isPhaseTwoEnabled = isPhaseTwoEnabled,
                    isInCall = isInCall,
                    artworkGlowColor = null,
                    onArtworkLoaded = onArtworkLoaded,
                    uiState = uiState,
                    isPodcastMode = isPodcastMode,
                    onPlayPauseClicked = onPlayPauseClicked,
                    onSeekTo = onSeekTo,
                    onNextClicked = onNextClicked,
                    onPreviousClicked = onPreviousClicked,
                    onShuffleClicked = onShuffleClicked,
                    onRepeatClicked = onRepeatClicked,
                    onPlaylistClicked = onPlaylistClicked,
                    onBackPressed = onBackPressed,
                    onMoreActionsClicked = onMoreActionsClicked,
                    onToggleMode = onToggleMode,
                    onSeekForward15 = onSeekForward15,
                    onSeekBackward15 = onSeekBackward15,
                    onDoubleTapSeekForward = onDoubleTapSeekForward,
                    onDoubleTapSeekBackward = onDoubleTapSeekBackward,
                    onSpeedClicked = onSpeedClicked,
                    onSleepTimerClicked = onSleepTimerClicked,
                    onSwipeToNext = onSwipeToNext,
                    onSwipeToPrevious = onSwipeToPrevious,
                    doubleTapSeekFeedback = doubleTapSeekFeedback,
                    queueContent = queueContent,
                )
            }
        }
    }

    private fun setContentWithQueue(
        onPlaylistClicked: () -> Unit = {},
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) = setContent(
        onPlaylistClicked = onPlaylistClicked,
        queueContent = { queueModifier, _ ->
            Box(modifier = queueModifier.testTag(QUEUE_TAG))
        },
        layoutDirection = layoutDirection,
    )

    // region Loading state

    @Test
    fun `test that player content is shown when uiState is Loading`() {
        setContent(uiState = AudioPlayerUiState.Loading)

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_CONTENT_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that loader throbber is shown when uiState is Loading`() {
        setContent(uiState = AudioPlayerUiState.Loading)

        composeTestRule.onNodeWithContentDescription("Loading").assertIsDisplayed()
    }

    @Test
    fun `test that play pause button is disabled when uiState is Loading`() {
        setContent(uiState = AudioPlayerUiState.Loading)

        composeTestRule.onNodeWithContentDescription("Loading").assertIsNotEnabled()
    }

    @Test
    fun `test that play pause button stays enabled when uiState is Data with isLoading true`() {
        setContent(uiState = defaultData(isLoading = true))

        composeTestRule.onNodeWithContentDescription("Loading").assertIsEnabled()
    }

    @Test
    fun `test that previous button is disabled when uiState is Loading`() {
        setContent(uiState = AudioPlayerUiState.Loading, isPodcastMode = false)

        composeTestRule.onNodeWithContentDescription("Previous").assertIsNotEnabled()
    }

    @Test
    fun `test that next button is disabled when uiState is Loading`() {
        setContent(uiState = AudioPlayerUiState.Loading, isPodcastMode = false)

        composeTestRule.onNodeWithContentDescription("Next").assertIsNotEnabled()
    }

    @Test
    fun `test that next button is enabled when uiState is Data with isLoading true`() {
        setContent(uiState = defaultData(isLoading = true), isPodcastMode = false)

        composeTestRule.onNodeWithContentDescription("Next").assertIsEnabled()
    }

    @Test
    fun `test that next button is disabled when uiState is Data with hasNext false`() {
        setContent(uiState = defaultData(hasNext = false), isPodcastMode = false)

        composeTestRule.onNodeWithContentDescription("Next").assertIsNotEnabled()
    }

    @Test
    fun `test that previous button stays enabled when uiState is Data with hasNext false`() {
        setContent(uiState = defaultData(hasNext = false), isPodcastMode = false)

        composeTestRule.onNodeWithContentDescription("Previous").assertIsEnabled()
    }

    @Test
    fun `test that previous button is enabled when uiState is Data with isLoading true`() {
        setContent(uiState = defaultData(isLoading = true), isPodcastMode = false)

        composeTestRule.onNodeWithContentDescription("Previous").assertIsEnabled()
    }

    @Test
    fun `test that seek forward button is enabled when uiState is Data with isLoading true`() {
        setContent(uiState = defaultData(isLoading = true), isPodcastMode = true)

        composeTestRule.onNodeWithContentDescription("Seek forward 15 seconds").assertIsEnabled()
    }

    // endregion

    // region Data state – content visibility

    @Test
    fun `test that player content is shown when uiState is Data`() {
        setContent(uiState = defaultData())

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_CONTENT_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that loader throbber is shown when uiState is Data with isLoading true`() {
        setContent(uiState = defaultData(isLoading = true))

        composeTestRule.onNodeWithContentDescription("Loading").assertIsDisplayed()
    }

    @Test
    fun `test that title is displayed when uiState has title`() {
        setContent(uiState = defaultData(title = "Bohemian Rhapsody"))

        composeTestRule
            .onNodeWithText("Bohemian Rhapsody", substring = true, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that item name is displayed as title when title is null`() {
        setContent(
            uiState = defaultData(
                title = null,
                currentPlayingItemName = "podcast_episode_42.mp3"
            )
        )

        composeTestRule
            .onNodeWithText("podcast_episode_42.mp3", substring = true, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that artist is displayed when uiState has artist`() {
        setContent(uiState = defaultData(artist = "Queen"))

        composeTestRule
            .onNodeWithText("Queen", substring = true, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that play button is shown when not playing and not loading`() {
        setContent(uiState = defaultData(isPlaying = false, isLoading = false))

        composeTestRule.onNodeWithContentDescription("Play").assertIsDisplayed()
    }

    @Test
    fun `test that pause button is shown when playing`() {
        setContent(uiState = defaultData(isPlaying = true, isLoading = false))

        composeTestRule.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    // endregion

    // region Data state – callbacks

    @Test
    fun `test that onPlayPauseClicked is invoked when play button is clicked`() {
        val onPlayPauseClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isPlaying = false, isLoading = false),
            onPlayPauseClicked = onPlayPauseClicked,
        )

        composeTestRule.onNodeWithContentDescription("Play").performClick()

        verify(onPlayPauseClicked).invoke()
    }

    @Test
    fun `test that onPlayPauseClicked is invoked when pause button is clicked`() {
        val onPlayPauseClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isPlaying = true, isLoading = false),
            onPlayPauseClicked = onPlayPauseClicked,
        )

        composeTestRule.onNodeWithContentDescription("Pause").performClick()

        verify(onPlayPauseClicked).invoke()
    }

    @Test
    fun `test that onNextClicked is invoked when next button is clicked`() {
        val onNextClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPodcastMode = false,
            onNextClicked = onNextClicked,
        )

        composeTestRule.onNodeWithContentDescription("Next").performClick()

        verify(onNextClicked).invoke()
    }

    @Test
    fun `test that onPreviousClicked is invoked when previous button is clicked`() {
        val onPreviousClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPodcastMode = false,
            onPreviousClicked = onPreviousClicked,
        )

        composeTestRule.onNodeWithContentDescription("Previous").performClick()

        verify(onPreviousClicked).invoke()
    }

    @Test
    fun `test that onShuffleClicked is invoked when shuffle button is clicked`() {
        val onShuffleClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(),
            isPodcastMode = false,
            onShuffleClicked = onShuffleClicked,
        )

        composeTestRule.onNodeWithContentDescription("Shuffle").performClick()

        verify(onShuffleClicked).invoke()
    }

    @Test
    fun `test that onRepeatClicked is invoked when repeat button is clicked`() {
        val onRepeatClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(repeatMode = Player.REPEAT_MODE_OFF),
            isPodcastMode = false,
            onRepeatClicked = onRepeatClicked,
        )

        composeTestRule.onNodeWithContentDescription("Repeat").performClick()

        verify(onRepeatClicked).invoke()
    }

    @Test
    fun `test that onPlaylistClicked is invoked when playlist button is clicked without queue content`() {
        val onPlaylistClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(),
            onPlaylistClicked = onPlaylistClicked,
        )

        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        verify(onPlaylistClicked).invoke()
    }

    // endregion

    // region Podcast mode – content visibility

    @Test
    fun `test that seek backward 15 button is shown in podcast mode`() {
        setContent(uiState = defaultData(), isPodcastMode = true)

        composeTestRule.onNodeWithContentDescription("Seek backward 15 seconds").assertIsDisplayed()
    }

    @Test
    fun `test that seek forward 15 button is shown in podcast mode`() {
        setContent(uiState = defaultData(), isPodcastMode = true)

        composeTestRule.onNodeWithContentDescription("Seek forward 15 seconds").assertIsDisplayed()
    }

    @Test
    fun `test that sleep timer button is shown in podcast mode`() {
        setContent(uiState = defaultData(), isPodcastMode = true)

        composeTestRule.onNodeWithContentDescription("Sleep timer").assertIsDisplayed()
    }

    @Test
    fun `test that speed indicator is shown in podcast mode`() {
        setContent(uiState = defaultData(), isPodcastMode = true)

        composeTestRule.onNodeWithText("1x", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that seek backward 15 button is enabled when isLoading is true in podcast mode`() {
        setContent(uiState = defaultData(isLoading = true), isPodcastMode = true)

        composeTestRule.onNodeWithContentDescription("Seek backward 15 seconds")
            .assertIsEnabled()
    }

    // endregion

    // region Double tap to seek

    @Test
    fun `test that onDoubleTapSeekForward is invoked when the right half is double tapped`() {
        val onDoubleTapSeekForward = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = true,
            onDoubleTapSeekForward = onDoubleTapSeekForward,
        )

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_AREA_TAG).performTouchInput {
            doubleClick(centerRight)
        }

        verify(onDoubleTapSeekForward).invoke()
    }

    @Test
    fun `test that onDoubleTapSeekBackward is invoked when the left half is double tapped`() {
        val onDoubleTapSeekBackward = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = true,
            onDoubleTapSeekBackward = onDoubleTapSeekBackward,
        )

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_AREA_TAG).performTouchInput {
            doubleClick(centerLeft)
        }

        verify(onDoubleTapSeekBackward).invoke()
    }

    @Test
    fun `test that onDoubleTapSeekForward is invoked when the artwork is double tapped`() {
        val onDoubleTapSeekForward = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = true,
            onDoubleTapSeekForward = onDoubleTapSeekForward,
        )

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_ARTWORK_TAG, useUnmergedTree = true)
            .performTouchInput { doubleClick(centerRight) }

        verify(onDoubleTapSeekForward).invoke()
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that onDoubleTapSeekForward is invoked when the right half is double tapped in landscape`() {
        val onDoubleTapSeekForward = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = true,
            onDoubleTapSeekForward = onDoubleTapSeekForward,
        )

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_AREA_TAG, useUnmergedTree = true)
            .performTouchInput { doubleClick(centerRight) }

        verify(onDoubleTapSeekForward).invoke()
    }

    @Test
    fun `test that the seek overlay is not shown when no run of taps is reported`() {
        setContent(uiState = defaultData(isLoading = false), isPhaseTwoEnabled = true)

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_OVERLAY_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the seek overlay reports the run of taps`() {
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = true,
            doubleTapSeekFeedback = DoubleTapSeekFeedback(forward = true, seconds = 20),
        )

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_OVERLAY_TAG)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("+20s").assertIsDisplayed()
    }

    @Test
    fun `test that the seek overlay reports a backward run with its own label`() {
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = true,
            doubleTapSeekFeedback = DoubleTapSeekFeedback(forward = false, seconds = 10),
        )

        composeTestRule.onNodeWithText("-10s").assertIsDisplayed()
    }

    @Test
    fun `test that the seek overlay stays on the tapped side in a right to left layout`() {
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = true,
            doubleTapSeekFeedback = DoubleTapSeekFeedback(forward = true, seconds = 10),
            layoutDirection = LayoutDirection.Rtl,
        )

        // The gesture reads the tapped half in absolute coordinates, so the report must not
        // move to the other side with the layout direction.
        val screen = composeTestRule.onRoot().getBoundsInRoot()
        val label = composeTestRule.onNodeWithText("+10s").getBoundsInRoot()
        assertThat(label.left.value)
            .isGreaterThan((screen.left.value + screen.right.value) / 2)
    }

    @Test
    fun `test that the seek overlay is not drawn while the gesture is switched off`() {
        composeTestRule.setContent {
            AndroidTheme(isDark = true) {
                DoubleTapSeekArea(
                    enabled = false,
                    onDoubleTapForward = {},
                    onDoubleTapBackward = {},
                    modifier = Modifier.fillMaxSize(),
                    feedback = DoubleTapSeekFeedback(forward = true, seconds = 10),
                ) {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_OVERLAY_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun `test that a double tap still seeks while the overlay is on screen`() {
        val onDoubleTapSeekForward = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = true,
            onDoubleTapSeekForward = onDoubleTapSeekForward,
            doubleTapSeekFeedback = DoubleTapSeekFeedback(forward = true, seconds = 10),
        )

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_AREA_TAG).performTouchInput {
            doubleClick(centerRight)
        }

        verify(onDoubleTapSeekForward).invoke()
    }

    @Test
    fun `test that a double tap does nothing when the phase two flag is off`() {
        val onDoubleTapSeekForward = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPhaseTwoEnabled = false,
            onDoubleTapSeekForward = onDoubleTapSeekForward,
        )

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_AREA_TAG).performTouchInput {
            doubleClick(centerRight)
        }

        verifyNoInteractions(onDoubleTapSeekForward)
    }

    // endregion

    // region Podcast mode – callbacks

    @Test
    fun `test that onSeekBackward15 is invoked when seek backward 15 button is clicked`() {
        val onSeekBackward15 = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPodcastMode = true,
            onSeekBackward15 = onSeekBackward15,
        )

        composeTestRule.onNodeWithContentDescription("Seek backward 15 seconds").performClick()

        verify(onSeekBackward15).invoke()
    }

    @Test
    fun `test that onSeekForward15 is invoked when seek forward 15 button is clicked`() {
        val onSeekForward15 = mock<() -> Unit>()
        setContent(
            uiState = defaultData(isLoading = false),
            isPodcastMode = true,
            onSeekForward15 = onSeekForward15,
        )

        composeTestRule.onNodeWithContentDescription("Seek forward 15 seconds").performClick()

        verify(onSeekForward15).invoke()
    }

    @Test
    fun `test that onSleepTimerClicked is invoked when sleep timer button is clicked`() {
        val onSleepTimerClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(),
            isPodcastMode = true,
            onSleepTimerClicked = onSleepTimerClicked,
        )

        composeTestRule.onNodeWithContentDescription("Sleep timer").performClick()

        verify(onSleepTimerClicked).invoke()
    }

    @Test
    fun `test that onSpeedClicked is invoked when speed indicator is clicked`() {
        val onSpeedClicked = mock<() -> Unit>()
        setContent(
            uiState = defaultData(),
            isPodcastMode = true,
            onSpeedClicked = onSpeedClicked,
        )

        composeTestRule.onNodeWithText("1x", useUnmergedTree = true).performClick()

        verify(onSpeedClicked).invoke()
    }

    // endregion

    // region Mode toggle – callbacks

    @Test
    fun `test that onToggleMode is invoked when podcast mode button is clicked`() {
        val onToggleMode = mock<() -> Unit>()
        setContent(
            uiState = defaultData(),
            isPodcastMode = true,
            onToggleMode = onToggleMode,
        )

        composeTestRule.onNodeWithText("Podcast mode", useUnmergedTree = true).performClick()

        verify(onToggleMode).invoke()
    }

    @Test
    fun `test that onToggleMode is invoked when music mode button is clicked`() {
        val onToggleMode = mock<() -> Unit>()
        setContent(
            uiState = defaultData(),
            isPodcastMode = false,
            onToggleMode = onToggleMode,
        )

        composeTestRule.onNodeWithText("Music mode", useUnmergedTree = true).performClick()

        verify(onToggleMode).invoke()
    }

    // endregion

    // region Play queue

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that queue is not shown before playlist button is clicked in landscape`() {
        setContentWithQueue()

        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that queue is shown when playlist button is clicked in landscape`() {
        setContentWithQueue()

        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that queue is shown when playlist button is clicked in portrait`() {
        setContentWithQueue()

        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that onPlaylistClicked is not invoked when queue content is supplied`() {
        val onPlaylistClicked = mock<() -> Unit>()
        setContentWithQueue(onPlaylistClicked = onPlaylistClicked)

        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        verifyNoInteractions(onPlaylistClicked)
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that queue is hidden when playlist button is clicked twice in landscape`() {
        setContentWithQueue()

        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that queue is hidden when back is pressed in landscape`() {
        setContentWithQueue()
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.waitForIdle()

        pressBack()

        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `test that queue is hidden when back is pressed in portrait`() {
        setContentWithQueue()
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.waitForIdle()

        pressBack()

        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `test that onBackPressed is called when back is pressed`() {
        val onBackPressed = mock<() -> Unit>()
        setContent(onBackPressed = onBackPressed)

        pressBack()

        verify(onBackPressed).invoke()
    }

    @Test
    fun `test that onBackPressed is not called when back is pressed while the queue is shown`() {
        val onBackPressed = mock<() -> Unit>()
        setContent(
            onBackPressed = onBackPressed,
            queueContent = { queueModifier, _ -> Box(modifier = queueModifier.testTag(QUEUE_TAG)) },
        )
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertIsDisplayed()

        pressBack()

        verifyNoInteractions(onBackPressed)
    }

    @Test
    fun `test that onMoreActionsClicked is invoked when more actions is clicked in queue overlay`() {
        val onMoreActionsClicked = mock<() -> Unit>()
        setContent(
            onMoreActionsClicked = onMoreActionsClicked,
            queueContent = { queueModifier, _ ->
                Box(modifier = queueModifier.testTag(QUEUE_TAG))
            },
        )
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.waitForIdle()

        // The overlay carries its own top bar; its more-actions must reach the player's handler,
        // which the queue's own nav entry used to own before the queue moved inline.
        composeTestRule.onNodeWithTag(AUDIO_PLAYER_MORE_ACTIONS_BUTTON_TEST_TAG).performClick()

        verify(onMoreActionsClicked).invoke()
    }

    @Test
    fun `test that player is hidden from accessibility when queue overlay is shown in portrait`() {
        setContentWithQueue()

        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        composeTestRule.onNodeWithContentDescription("Playlist").assertDoesNotExist()
    }

    @Test
    fun `test that player is reachable by accessibility again when queue overlay is dismissed`() {
        setContentWithQueue()
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.waitForIdle()

        pressBack()

        composeTestRule.onNodeWithContentDescription("Playlist").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that queue occupies the right half in landscape`() {
        setContentWithQueue()
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        val bounds = composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true)
            .getBoundsInRoot()

        assertThat(bounds.left.value).isEqualTo(LANDSCAPE_WIDTH_DP / 2)
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that queue occupies the left half in landscape when layout is RTL`() {
        setContentWithQueue(layoutDirection = LayoutDirection.Rtl)
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        // The row lays its children out along the layout direction, so under RTL the pane borders
        // the left screen edge. The navigation-bar inset it applies must follow suit.
        val bounds = composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true)
            .getBoundsInRoot()

        assertThat(bounds.left.value).isEqualTo(0f)
    }

    @Test
    fun `test that queue stays visible when state is restored`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            AudioPlayerScreen(
                uiState = defaultData(),
                isPhaseTwoEnabled = false,
                isInCall = false,
                artworkGlowColor = null,
                onArtworkLoaded = {},
                isPodcastMode = true,
                onPlayPauseClicked = {},
                onSeekTo = {},
                onNextClicked = {},
                onPreviousClicked = {},
                onShuffleClicked = {},
                onRepeatClicked = {},
                onBackPressed = {},
                onMoreActionsClicked = {},
                onToggleMode = {},
                onSeekForward15 = {},
                onSeekBackward15 = {},
                onDoubleTapSeekForward = {},
                onDoubleTapSeekBackward = {},
                onSpeedClicked = {},
                onSleepTimerClicked = {},
                queueContent = { queueModifier, _ ->
                    Box(modifier = queueModifier.testTag(QUEUE_TAG))
                },
            )
        }
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertIsDisplayed()

        // The KDoc promises the queue survives rotation; that rests on isQueueVisible being
        // rememberSaveable, which only matters once the state is actually restored.
        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(QUEUE_TAG, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that top bar is shown when queue is visible in landscape`() {
        setContentWithQueue()

        composeTestRule.onNodeWithContentDescription("Playlist").performClick()

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_TOP_BAR_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    // endregion

    // region Drag down to collapse

    @Test
    fun `test that onBackPressed is called when the player is dragged down past the threshold`() {
        val onBackPressed = mock<() -> Unit>()
        setContent(onBackPressed = onBackPressed)

        dragPlayerDown(COLLAPSE_DISTANCE_FRACTION + DRAG_MARGIN_FRACTION)

        verify(onBackPressed).invoke()
    }

    @Test
    fun `test that onBackPressed is not called when the player is dragged down short of the threshold`() {
        val onBackPressed = mock<() -> Unit>()
        setContent(onBackPressed = onBackPressed)

        dragPlayerDown(COLLAPSE_DISTANCE_FRACTION - DRAG_MARGIN_FRACTION)

        verifyNoInteractions(onBackPressed)
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that onBackPressed is not called when the player is dragged down in landscape`() {
        val onBackPressed = mock<() -> Unit>()
        setContent(onBackPressed = onBackPressed)

        dragPlayerDown(COLLAPSE_DISTANCE_FRACTION + DRAG_MARGIN_FRACTION)

        verifyNoInteractions(onBackPressed)
    }

    @Test
    fun `test that onBackPressed is not called when the player is dragged down while the queue is shown`() {
        val onBackPressed = mock<() -> Unit>()
        setContent(
            onBackPressed = onBackPressed,
            queueContent = { queueModifier, _ -> Box(modifier = queueModifier.testTag(QUEUE_TAG)) },
        )

        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        // The queue overlay consumes the pointer events, so this test passes with or without
        // the enabled guard on the gesture. It covers the behaviour, not the guard.
        dragPlayerDown(COLLAPSE_DISTANCE_FRACTION + DRAG_MARGIN_FRACTION)

        verifyNoInteractions(onBackPressed)
    }

    // endregion

    // region Swipe to change track

    @Test
    fun `test that onSwipeToPrevious is called when the artwork is swiped right 112dp`() {
        val onSwipeToPrevious = mock<() -> Unit>()
        setContent(
            uiState = defaultData(previousArtwork = neighbourArtwork()),
            isPhaseTwoEnabled = true,
            onSwipeToPrevious = onSwipeToPrevious,
        )

        swipeArtwork(PAST_THRESHOLD)

        verify(onSwipeToPrevious).invoke()
    }

    @Test
    fun `test that no track change is called when the artwork is swiped short of the threshold`() {
        val onSwipeToNext = mock<() -> Unit>()
        val onSwipeToPrevious = mock<() -> Unit>()
        setContent(
            uiState = defaultData(
                previousArtwork = neighbourArtwork(),
                nextArtwork = neighbourArtwork(),
            ),
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
            onSwipeToPrevious = onSwipeToPrevious,
        )

        swipeArtwork(-SHORT_OF_THRESHOLD)

        verifyNoInteractions(onSwipeToNext, onSwipeToPrevious)
    }

    @Test
    fun `test that onSwipeToNext is not called when phase two is off`() {
        val onSwipeToNext = mock<() -> Unit>()
        setContent(
            uiState = defaultData(nextArtwork = neighbourArtwork()),
            onSwipeToNext = onSwipeToNext,
        )

        swipeArtwork(-PAST_THRESHOLD)

        verifyNoInteractions(onSwipeToNext)
    }

    @Test
    fun `test that onSwipeToNext is not called when uiState is Loading`() {
        // Loading carries no neighbour either, so a swipe has nowhere to go regardless of the
        // gate. It is the screen being composed at all that this covers.
        val onSwipeToNext = mock<() -> Unit>()
        setContent(
            uiState = AudioPlayerUiState.Loading,
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
        )

        swipeArtwork(-PAST_THRESHOLD)

        verifyNoInteractions(onSwipeToNext)
    }

    @Test
    fun `test that onSwipeToNext is not called when the artwork is swiped while the queue is shown`() {
        val onSwipeToNext = mock<() -> Unit>()
        setContent(
            uiState = defaultData(nextArtwork = neighbourArtwork()),
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
            queueContent = { queueModifier, _ -> Box(modifier = queueModifier.testTag(QUEUE_TAG)) },
        )
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.waitForIdle()

        swipeArtwork(-PAST_THRESHOLD)

        verifyNoInteractions(onSwipeToNext)
    }

    @Test
    fun `test that onSwipeToNext is not called when there is no next artwork`() {
        val onSwipeToNext = mock<() -> Unit>()
        setContent(isPhaseTwoEnabled = true, onSwipeToNext = onSwipeToNext)

        swipeArtwork(-PAST_THRESHOLD)

        verifyNoInteractions(onSwipeToNext)
    }

    @Test
    @Config(qualifiers = LANDSCAPE_QUALIFIERS)
    fun `test that no track change is called when the content is swiped in landscape`() {
        val onSwipeToNext = mock<() -> Unit>()
        val onSwipeToPrevious = mock<() -> Unit>()
        setContent(
            uiState = defaultData(
                previousArtwork = neighbourArtwork(),
                nextArtwork = neighbourArtwork(),
            ),
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
            onSwipeToPrevious = onSwipeToPrevious,
        )

        composeTestRule.onNodeWithTag(AUDIO_PLAYER_CONTENT_TAG, useUnmergedTree = true)
            .performTouchInput {
                val distancePx = PAST_THRESHOLD.toPx()
                val y = top + height * DRAG_START_FRACTION
                swipe(
                    start = Offset(center.x + distancePx / 2f, y),
                    end = Offset(center.x - distancePx / 2f, y),
                    durationMillis = SLOW_DRAG_DURATION_MS,
                )
            }
        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_SETTLE_MS)
        composeTestRule.waitForIdle()

        verifyNoInteractions(onSwipeToNext, onSwipeToPrevious)
    }

    @Test
    fun `test that onSwipeToNext is called when the artwork is swiped left 112dp`() {
        val onSwipeToNext = mock<() -> Unit>()
        setContent(
            uiState = defaultData(nextArtwork = neighbourArtwork()),
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
        )

        swipeArtwork(-PAST_THRESHOLD)

        verify(onSwipeToNext).invoke()
    }

    @Test
    fun `test that onSwipeToNext is called when the artwork is flicked short of the threshold`() {
        val onSwipeToNext = mock<() -> Unit>()
        setContent(
            uiState = defaultData(nextArtwork = neighbourArtwork()),
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
        )

        // Short of the distance, but fast enough that the release names the track anyway.
        swipeArtwork(-SHORT_OF_THRESHOLD, FLICK_DURATION_MS)

        verify(onSwipeToNext).invoke()
    }

    @Test
    fun `test that no track change is called when a swipe is taken back before it settles`() {
        val onSwipeToNext = mock<() -> Unit>()
        setContent(
            uiState = defaultData(
                previousArtwork = neighbourArtwork(),
                nextArtwork = neighbourArtwork(),
            ),
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
        )

        // The clock is driven by hand so that the second gesture lands inside the first one's
        // travel; a swipe injected over a duration would advance past it before the finger moved.
        composeTestRule.mainClock.autoAdvance = false

        // Past the threshold and released, so the card starts travelling towards the next track.
        artworkNode().performTouchInput {
            down(center)
            moveBy(Offset(-PAST_THRESHOLD.toPx(), 0f))
            up()
        }

        // Part way through that travel the finger comes down again and barely moves, which is
        // how the gesture is taken back.
        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_INTERRUPT_MS)
        artworkNode().performTouchInput { down(center) }
        composeTestRule.mainClock.advanceTimeBy(FRAME_MS)
        artworkNode().performTouchInput { moveBy(Offset(-SHORT_OF_THRESHOLD.toPx(), 0f)) }
        composeTestRule.mainClock.advanceTimeBy(SLOW_DRAG_DURATION_MS)
        artworkNode().performTouchInput { up() }

        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_SETTLE_MS)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        verifyNoInteractions(onSwipeToNext)
    }

    @Test
    fun `test that onSwipeToNext is called once when the track does not change`() {
        // The state here never changes track, which is what a refused change looks like to the
        // strip: it asks once and waits.
        val onSwipeToNext = mock<() -> Unit>()
        setContent(
            uiState = defaultData(nextArtwork = neighbourArtwork()),
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
        )

        swipeArtwork(-PAST_THRESHOLD)
        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_SETTLE_MS)
        composeTestRule.waitForIdle()

        verify(onSwipeToNext, times(1)).invoke()
        // The strip stays on the card it travelled to until the new track arrives.
        assertCurrentArtworkOffCentre()
    }

    @Test
    fun `test that the artwork does not move and no track is asked for when a call is ongoing`() {
        val onSwipeToNext = mock<() -> Unit>()
        setContent(
            uiState = defaultData(nextArtwork = neighbourArtwork()),
            isPhaseTwoEnabled = true,
            isInCall = true,
            onSwipeToNext = onSwipeToNext,
        )

        swipeArtwork(-PAST_THRESHOLD)
        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_SETTLE_MS)
        composeTestRule.waitForIdle()

        verifyNoInteractions(onSwipeToNext)
        assertCurrentArtworkCentred()
    }

    @Test
    fun `test that a left swipe calls onSwipeToPrevious under a right to left layout`() {
        val onSwipeToNext = mock<() -> Unit>()
        val onSwipeToPrevious = mock<() -> Unit>()
        // Only the previous track has a card. Under a mirrored strip it is drawn on the right,
        // so a drag to the left is the one that reaches it; a half-mirrored strip fails here.
        setContent(
            uiState = defaultData(previousArtwork = neighbourArtwork()),
            isPhaseTwoEnabled = true,
            onSwipeToNext = onSwipeToNext,
            onSwipeToPrevious = onSwipeToPrevious,
            layoutDirection = LayoutDirection.Rtl,
        )

        // The strip mirrors, so the card on the right is the previous track and a drag to the
        // left brings it to the centre.
        swipeArtwork(-PAST_THRESHOLD)

        verify(onSwipeToPrevious).invoke()
        verifyNoInteractions(onSwipeToNext)
    }

    @Test
    fun `test that onSwipeToNext is not called when the track changes during the travel`() {
        val onSwipeToNext = mock<() -> Unit>()
        val uiState = setChangingContent(
            initial = defaultData(nextArtwork = neighbourArtwork()),
            onSwipeToNext = onSwipeToNext,
        )

        composeTestRule.mainClock.autoAdvance = false
        artworkNode().performTouchInput {
            down(center)
            moveBy(Offset(-PAST_THRESHOLD.toPx(), 0f))
            up()
        }

        // The track the gesture named arrives on its own, as one ending does. The release has
        // been overtaken and must not ask for a second change.
        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_INTERRUPT_MS)
        composeTestRule.runOnUiThread {
            uiState.value = defaultData(nextArtwork = neighbourArtwork())
                .copy(currentMediaItemId = "the-next-item")
        }
        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_SETTLE_MS)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        verifyNoInteractions(onSwipeToNext)
    }

    @Test
    fun `test that a card is composed for both neighbours beside the current track`() {
        setContent(
            uiState = defaultData(
                previousArtwork = neighbourArtwork(),
                nextArtwork = neighbourArtwork(),
            ),
            isPhaseTwoEnabled = true,
        )

        composeTestRule.onAllNodesWithTag(AUDIO_PLAYER_NEIGHBOUR_ARTWORK_TAG, useUnmergedTree = true)
            .assertCountEquals(2)
        composeTestRule.onNodeWithTag(AUDIO_PLAYER_CURRENT_ARTWORK_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that no previous artwork is on screen at the head of the queue`() {
        setContent(
            uiState = defaultData(nextArtwork = neighbourArtwork()),
            isPhaseTwoEnabled = true,
        )

        composeTestRule.onAllNodesWithTag(AUDIO_PLAYER_NEIGHBOUR_ARTWORK_TAG, useUnmergedTree = true)
            .assertCountEquals(1)
    }

    @Test
    fun `test that the artwork returns to the centre when the gesture is switched off mid drag`() {
        val onSwipeToNext = mock<() -> Unit>()
        // The screen folds the phase two flag into the swipe gate, so turning the flag off is how
        // a test switches the gesture off. In the app the gate closes for other reasons too, the
        // queue overlay being the one a user meets.
        val phaseTwoEnabled = mutableStateOf(true)
        setChangingContent(
            initial = defaultData(nextArtwork = neighbourArtwork()),
            onSwipeToNext = onSwipeToNext,
            phaseTwoEnabled = phaseTwoEnabled,
        )
        composeTestRule.mainClock.autoAdvance = false
        artworkNode().performTouchInput {
            down(center)
            moveBy(Offset(-PAST_THRESHOLD.toPx(), 0f))
        }
        // Something covers the player while the finger is still down, as the queue does. The drag
        // is cancelled and still reports a release, with the neighbour still beside it.
        composeTestRule.runOnUiThread { phaseTwoEnabled.value = false }
        artworkNode().performTouchInput { up() }
        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_SETTLE_MS)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        verifyNoInteractions(onSwipeToNext)
        assertCurrentArtworkCentred()
    }

    @Test
    fun `test that both neighbours rest off screen beside the current artwork`() {
        setContent(
            uiState = defaultData(
                previousArtwork = neighbourArtwork(),
                nextArtwork = neighbourArtwork(),
            ),
            isPhaseTwoEnabled = true,
        )

        // Composed, so a drag brings them in without a load, but clear of the screen until then.
        assertCurrentArtworkCentred()
        val neighbours = composeTestRule
            .onAllNodesWithTag(AUDIO_PLAYER_NEIGHBOUR_ARTWORK_TAG, useUnmergedTree = true)
        neighbours[0].assertIsNotDisplayed()
        neighbours[1].assertIsNotDisplayed()
    }

    @Test
    fun `test that the artwork keeps its size while the player is buffering`() {
        val uiState = setChangingContent(
            initial = defaultData(isPlaying = true, nextArtwork = neighbourArtwork()),
        )
        val playing = currentArtworkBounds()

        composeTestRule.runOnUiThread {
            uiState.value = defaultData(isPlaying = false, isLoading = true, nextArtwork = neighbourArtwork())
        }
        composeTestRule.waitForIdle()

        // A track change buffers for a moment. Shrinking the artwork across it would read as a
        // pause the user did not ask for.
        val buffering = currentArtworkBounds()
        assertThat(buffering.right.value - buffering.left.value)
            .isWithin(1f)
            .of(playing.right.value - playing.left.value)
    }

    @Test
    fun `test that the playing track reports no artwork for the background colour when it has none`() {
        val reported = mutableListOf<Bitmap?>()

        setContent(
            isPhaseTwoEnabled = true,
            onArtworkLoaded = { reported += it },
        )

        // A track with no image settles without loading anything, so the strip reports straight
        // away rather than leaving the previous track's colour up. Nothing here loads an image,
        // so this is also what proves the carousel is wired to the callback at all.
        assertThat(reported).containsExactly(null)
    }

    @Test
    fun `test that no artwork is reported for the background colour when phase two is off`() {
        val reported = mutableListOf<Bitmap?>()

        setContent(
            isPhaseTwoEnabled = false,
            onArtworkLoaded = { reported += it },
        )

        assertThat(reported).containsExactly(null)
    }

    // endregion

    /** Composes the screen over state the test can change part way through a gesture. */
    private fun setChangingContent(
        initial: AudioPlayerUiState,
        onSwipeToNext: () -> Unit = {},
        phaseTwoEnabled: MutableState<Boolean> = mutableStateOf(true),
    ): MutableState<AudioPlayerUiState> {
        val holder = mutableStateOf(initial)
        composeTestRule.setContent {
            AudioPlayerScreen(
                uiState = holder.value,
                isPhaseTwoEnabled = phaseTwoEnabled.value,
                isInCall = false,
                isPodcastMode = true,
                onPlayPauseClicked = {},
                onSeekTo = {},
                onNextClicked = {},
                onPreviousClicked = {},
                onShuffleClicked = {},
                onRepeatClicked = {},
                onBackPressed = {},
                onMoreActionsClicked = {},
                onToggleMode = {},
                onSeekForward15 = {},
                onSeekBackward15 = {},
                onDoubleTapSeekForward = {},
                onDoubleTapSeekBackward = {},
                onSpeedClicked = {},
                onSleepTimerClicked = {},
                onSwipeToNext = onSwipeToNext,
                artworkGlowColor = null,
                onArtworkLoaded = {},
            )
        }
        return holder
    }

    /**
     * Asserts that the card for the playing track is the one in the centre of the screen.
     *
     * The card is named rather than counted, because a neighbour left stuck in the centre fills
     * the screen just as convincingly as the right card does.
     */
    private fun currentArtworkBounds() = composeTestRule
        .onNodeWithTag(AUDIO_PLAYER_CURRENT_ARTWORK_TAG, useUnmergedTree = true)
        .getBoundsInRoot()

    private fun assertCurrentArtworkOffCentre() {
        val screen = composeTestRule.onRoot().getBoundsInRoot()
        val card = currentArtworkBounds()
        assertThat((card.left.value + card.right.value) / 2)
            .isNotWithin(1f)
            .of((screen.left.value + screen.right.value) / 2)
    }

    private fun assertCurrentArtworkCentred() {
        val screen = composeTestRule.onRoot().getBoundsInRoot()
        val card = currentArtworkBounds()
        assertThat((card.left.value + card.right.value) / 2)
            .isWithin(1f)
            .of((screen.left.value + screen.right.value) / 2)
    }

    private fun artworkNode() =
        composeTestRule.onNodeWithTag(AUDIO_PLAYER_ARTWORK_TAG, useUnmergedTree = true)

    /**
     * Swipes across the artwork by [distance], negative towards the physical left whatever the
     * layout direction. The swipe is slow by default, so that the release speed stays below the
     * velocity threshold and only the distance decides the outcome.
     */
    private fun swipeArtwork(distance: Dp, durationMillis: Long = SLOW_DRAG_DURATION_MS) {
        artworkNode()
            .performTouchInput {
                val distancePx = distance.toPx()
                swipe(
                    start = Offset(center.x - distancePx / 2f, center.y),
                    end = Offset(center.x + distancePx / 2f, center.y),
                    durationMillis = durationMillis,
                )
            }
        // The track changes only once the card has finished travelling, so the clock has to run
        // past that animation before the callback can have been invoked.
        composeTestRule.mainClock.advanceTimeBy(CARD_TRAVEL_SETTLE_MS)
        composeTestRule.waitForIdle()
    }

    private fun pressBack() {
        composeTestRule.runOnUiThread {
            composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
    }

    /**
     * Drags the player down by [fraction] of the screen height, which is what the collapse
     * distance is a fraction of. The drag is slow, so that the release speed stays below the
     * velocity threshold and only the drag distance decides the outcome.
     *
     * The drag runs along the side of the screen, where the player draws its background. The
     * playback controls consume their own pointer events, so a drag that starts on one of them
     * never reaches the player.
     */
    private fun dragPlayerDown(fraction: Float) {
        composeTestRule.onRoot().performTouchInput {
            val startY = top + height * DRAG_START_FRACTION
            swipe(
                start = Offset(left + DRAG_X_PX, startY),
                end = Offset(left + DRAG_X_PX, startY + height * fraction),
                durationMillis = SLOW_DRAG_DURATION_MS,
            )
        }
    }

    @Test
    fun `test that the metadata section is the same height with and without an artist`() {
        composeTestRule.setContent {
            AndroidTheme(isDark = true) {
                Column {
                    AudioMetadataSection(
                        title = "A file name.mp3",
                        artist = null,
                        modifier = Modifier.testTag(NO_ARTIST_TAG),
                    )
                    AudioMetadataSection(
                        title = "A track title",
                        artist = "An artist",
                        modifier = Modifier.testTag(WITH_ARTIST_TAG),
                    )
                }
            }
        }

        val withoutArtist = composeTestRule.onNodeWithTag(NO_ARTIST_TAG, useUnmergedTree = true)
            .getBoundsInRoot()
        val withArtist = composeTestRule.onNodeWithTag(WITH_ARTIST_TAG, useUnmergedTree = true)
            .getBoundsInRoot()

        // The artwork above takes the height this leaves, so it would move when the tags arrive
        // and the artist line appeared.
        assertThat(withoutArtist.bottom - withoutArtist.top)
            .isEqualTo(withArtist.bottom - withArtist.top)
    }

    // region Restoration

    @Test
    fun `test that the queue stays open when the state is restored`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        setRestorableContent(restorationTester)
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(QUEUE_TAG).assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(QUEUE_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the queue keeps its scroll position when the state is restored`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        setRestorableContent(restorationTester)
        composeTestRule.onNodeWithContentDescription("Playlist").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(QUEUE_TAG).performScrollToIndex(RESTORED_SCROLL_INDEX)
        composeTestRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()

        // The pane and the overlay are different positions in the composition, so a state the
        // queue remembered for itself would come back at the top.
        composeTestRule.onNodeWithTag(queueItemTag(RESTORED_SCROLL_INDEX)).assertIsDisplayed()
    }

    /**
     * Renders the player with a queue long enough to scroll, inside [restorationTester] so that
     * the test can emulate the Activity being recreated.
     */
    private fun setRestorableContent(restorationTester: StateRestorationTester) = setContent(
        setter = restorationTester::setContent,
        queueContent = { queueModifier, queueListState ->
            LazyColumn(
                state = queueListState,
                modifier = queueModifier.testTag(QUEUE_TAG),
            ) {
                items(QUEUE_ITEM_COUNT) { index ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(QUEUE_ITEM_HEIGHT)
                            .testTag(queueItemTag(index))
                    )
                }
            }
        },
    )

    private fun queueItemTag(index: Int) = "$QUEUE_TAG:item:$index"

    // endregion

    private companion object {
        const val LANDSCAPE_QUALIFIERS = "w800dp-h400dp-land"
        const val LANDSCAPE_WIDTH_DP = 800f
        const val QUEUE_TAG = "test:queue"
        const val NO_ARTIST_TAG = "test:metadata_no_artist"
        const val WITH_ARTIST_TAG = "test:metadata_with_artist"

        /**
         * Distance each drag test stays clear of the threshold, as a fraction of the height. The
         * margin must also absorb the touch slop, which the drag loses before it moves the player.
         */
        const val DRAG_MARGIN_FRACTION = 0.2f

        /** Where the drag starts, below the top bar, as a fraction of the height. */
        const val DRAG_START_FRACTION = 0.2f

        const val SLOW_DRAG_DURATION_MS = 1_000L

        /** Comfortably past the card's travel animation, so the release has fully resolved. */
        const val CARD_TRAVEL_SETTLE_MS = 500L

        /** Short enough that the release speed carries the gesture on its own. */
        const val FLICK_DURATION_MS = 50L

        /** Part way through the card's travel, so the next gesture interrupts it. */
        const val CARD_TRAVEL_INTERRUPT_MS = 50L

        const val FRAME_MS = 16L


        /**
         * Literal distances either side of the gesture's threshold, so that a change to the
         * production constant fails here rather than moving the tests' threshold with it. Both
         * clear the touch slop the swipe loses before the artwork starts to move.
         */
        val PAST_THRESHOLD = 112.dp
        val SHORT_OF_THRESHOLD = 40.dp

        /** Horizontal position of the drag, clear of the playback controls. */
        const val DRAG_X_PX = 10f

        /** Long enough that the index below is well off screen. */
        const val QUEUE_ITEM_COUNT = 60
        const val RESTORED_SCROLL_INDEX = 40
        val QUEUE_ITEM_HEIGHT = 48.dp
    }
}

package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowSettingViewState
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class SlideshowSettingsContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val onVideosChanged = mock<(Boolean) -> Unit>()
    private val onVideoSoundChanged = mock<(Boolean) -> Unit>()

    @Test
    fun `test that the videos switch is shown when the video playback feature is enabled`() {
        setContent(SlideshowSettingViewState(isVideoPlaybackFeatureEnabled = true))

        composeRule.onNodeWithTag(SLIDESHOW_SETTINGS_VIDEOS_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(sharedR.string.media_videos_tab_title).assertIsDisplayed()
    }

    @Test
    fun `test that the videos switch is not shown when the video playback feature is disabled`() {
        setContent(SlideshowSettingViewState(isVideoPlaybackFeatureEnabled = false))

        composeRule.onNodeWithTag(SLIDESHOW_SETTINGS_VIDEOS_TAG).assertDoesNotExist()
        composeRule.onNodeWithText(sharedR.string.media_videos_tab_title).assertDoesNotExist()
    }

    @Test
    fun `test that tapping the videos switch turns videos on when they are off`() {
        setContent(
            SlideshowSettingViewState(isVideoPlaybackFeatureEnabled = true, videos = false)
        )

        composeRule.onNodeWithText(sharedR.string.media_videos_tab_title).performClick()

        verify(onVideosChanged).invoke(true)
    }

    @Test
    fun `test that tapping the videos switch turns videos off when they are on`() {
        setContent(
            SlideshowSettingViewState(isVideoPlaybackFeatureEnabled = true, videos = true)
        )

        composeRule.onNodeWithText(sharedR.string.media_videos_tab_title).performClick()

        verify(onVideosChanged).invoke(false)
    }

    @Test
    fun `test that the video sound switch is shown when videos are on`() {
        setContent(
            SlideshowSettingViewState(isVideoPlaybackFeatureEnabled = true, videos = true)
        )

        composeRule.onNodeWithTag(SLIDESHOW_SETTINGS_VIDEO_SOUND_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the video sound switch is not shown when videos are off`() {
        setContent(
            SlideshowSettingViewState(isVideoPlaybackFeatureEnabled = true, videos = false)
        )

        composeRule.onNodeWithTag(SLIDESHOW_SETTINGS_VIDEO_SOUND_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the video sound switch is not shown when the video playback feature is disabled`() {
        setContent(
            SlideshowSettingViewState(isVideoPlaybackFeatureEnabled = false, videos = true)
        )

        composeRule.onNodeWithTag(SLIDESHOW_SETTINGS_VIDEO_SOUND_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that tapping the video sound switch turns sound off when it is on`() {
        setContent(
            SlideshowSettingViewState(
                isVideoPlaybackFeatureEnabled = true,
                videos = true,
                videoSound = true,
            )
        )

        composeRule.onNodeWithText(VIDEO_SOUND_LABEL).performClick()

        verify(onVideoSoundChanged).invoke(false)
    }

    @Test
    fun `test that tapping the video sound switch turns sound on when it is off`() {
        setContent(
            SlideshowSettingViewState(
                isVideoPlaybackFeatureEnabled = true,
                videos = true,
                videoSound = false,
            )
        )

        composeRule.onNodeWithText(VIDEO_SOUND_LABEL).performClick()

        verify(onVideoSoundChanged).invoke(true)
    }

    private fun setContent(state: SlideshowSettingViewState) {
        composeRule.setContent {
            OriginalTheme(isDark = true) {
                SlideshowSettingsContent(
                    state = state,
                    onSpeedSelected = {},
                    onOrderSelected = {},
                    onRepeatChanged = {},
                    onVideosChanged = onVideosChanged,
                    onVideoSoundChanged = onVideoSoundChanged,
                    topPadding = 0.dp,
                )
            }
        }
    }
}

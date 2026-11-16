package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.app.R
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class SlideshowBottomBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val onToggleVideoSound = mock<() -> Unit>()

    @Test
    fun `test that the video sound button is not shown when videos are not included`() {
        setContent(isVideoSoundVisible = false)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_SOUND_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the video sound button is enabled when the current item is a video`() {
        setContent(isCurrentItemVideo = true)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_SOUND_BUTTON_TAG).assertIsEnabled()
    }

    @Test
    fun `test that the video sound button is disabled when the current item is a photo`() {
        setContent(isCurrentItemVideo = false)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_SOUND_BUTTON_TAG)
            .assertIsNotEnabled()
            .performClick()

        verify(onToggleVideoSound, never()).invoke()
    }

    @Test
    fun `test that the video sound button offers to mute when the sound is on`() {
        setContent(isVideoSoundEnabled = true)

        composeRule.onNodeWithContentDescription(fromId(R.string.general_mute)).assertExists()
    }

    @Test
    fun `test that the video sound button offers to unmute when the sound is off`() {
        setContent(isVideoSoundEnabled = false)

        composeRule.onNodeWithContentDescription(fromId(R.string.general_unmute)).assertExists()
    }

    @Test
    fun `test that tapping the video sound button toggles the sound`() {
        setContent(isCurrentItemVideo = true)

        composeRule.onNodeWithTag(SLIDESHOW_VIDEO_SOUND_BUTTON_TAG).performClick()

        verify(onToggleVideoSound).invoke()
    }

    private fun setContent(
        isVideoSoundVisible: Boolean = true,
        isVideoSoundEnabled: Boolean = true,
        isCurrentItemVideo: Boolean = true,
    ) {
        composeRule.setContent {
            OriginalTheme(isDark = true) {
                SlideshowBottomBar(
                    isPlaying = true,
                    isVideoSoundVisible = isVideoSoundVisible,
                    isVideoSoundEnabled = isVideoSoundEnabled,
                    isCurrentItemVideo = isCurrentItemVideo,
                    onToggleVideoSound = onToggleVideoSound,
                    onPlayOrPauseSlideshow = {},
                )
            }
        }
    }
}

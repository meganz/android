package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowMenuAction.Companion.TEST_TAG_VIDEO_SOUND_ACTION
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class SlideshowTopBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val onToggleVideoSound = mock<() -> Unit>()

    @Test
    fun `test that the video sound action is not shown when the slideshow has no videos`() {
        setContent(isVideoSoundVisible = false)

        composeRule.onNodeWithTag(TEST_TAG_VIDEO_SOUND_ACTION).assertDoesNotExist()
    }

    @Test
    fun `test that the video sound action offers to mute when the sound is on`() {
        setContent(isVideoSoundEnabled = true)

        composeRule.onNodeWithContentDescription(fromId(R.string.general_mute)).assertExists()
    }

    @Test
    fun `test that the video sound action offers to unmute when the sound is off`() {
        setContent(isVideoSoundEnabled = false)

        composeRule.onNodeWithContentDescription(fromId(R.string.general_unmute)).assertExists()
    }

    @Test
    fun `test that tapping the video sound action toggles the sound`() {
        setContent()

        composeRule.onNodeWithTag(TEST_TAG_VIDEO_SOUND_ACTION).performClick()

        verify(onToggleVideoSound).invoke()
    }

    private fun setContent(
        isVideoSoundVisible: Boolean = true,
        isVideoSoundEnabled: Boolean = true,
    ) {
        composeRule.setContent {
            OriginalTheme(isDark = true) {
                SlideshowTopBar(
                    isVideoSoundVisible = isVideoSoundVisible,
                    isVideoSoundEnabled = isVideoSoundEnabled,
                    onToggleVideoSound = onToggleVideoSound,
                    onClickBack = {},
                    onClickSettingMenu = {},
                    onClickTutorialMenu = {},
                )
            }
        }
    }
}

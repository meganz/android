package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Screenshot baselines for the slideshow bottom bar, covering the states of the video sound
 * button.
 */
class SlideshowBottomBarScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SlideshowBottomBarWithoutVideos() {
        BottomBar(isVideoSoundVisible = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SlideshowBottomBarVideoWithSound() {
        BottomBar(isVideoSoundEnabled = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SlideshowBottomBarVideoMuted() {
        BottomBar(isVideoSoundEnabled = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SlideshowBottomBarPhoto() {
        BottomBar(isCurrentItemVideo = false)
    }

    @Composable
    private fun BottomBar(
        isVideoSoundVisible: Boolean = true,
        isVideoSoundEnabled: Boolean = true,
        isCurrentItemVideo: Boolean = true,
    ) {
        OriginalTheme(isDark = isSystemInDarkTheme()) {
            Surface(color = MaterialTheme.colors.background) {
                SlideshowBottomBar(
                    isPlaying = false,
                    isVideoSoundVisible = isVideoSoundVisible,
                    isVideoSoundEnabled = isVideoSoundEnabled,
                    isCurrentItemVideo = isCurrentItemVideo,
                    onToggleVideoSound = {},
                    onPlayOrPauseSlideshow = {},
                )
            }
        }
    }
}

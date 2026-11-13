package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowSettingViewState
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Screenshot baselines for the slideshow options, covering the rows that depend on the video
 * playback feature and on the videos setting.
 */
class SlideshowSettingsContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SlideshowSettingsVideoPlaybackFeatureDisabled() {
        SlideshowSettings(
            SlideshowSettingViewState(
                order = SlideshowOrder.Shuffle,
                speed = SlideshowSpeed.Normal,
                isVideoPlaybackFeatureEnabled = false,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SlideshowSettingsVideosOff() {
        SlideshowSettings(
            SlideshowSettingViewState(
                order = SlideshowOrder.Shuffle,
                speed = SlideshowSpeed.Normal,
                videos = false,
                isVideoPlaybackFeatureEnabled = true,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SlideshowSettingsVideosOnWithSound() {
        SlideshowSettings(
            SlideshowSettingViewState(
                order = SlideshowOrder.Shuffle,
                speed = SlideshowSpeed.Normal,
                videos = true,
                videoSound = true,
                isVideoPlaybackFeatureEnabled = true,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SlideshowSettingsVideosOnWithoutSound() {
        SlideshowSettings(
            SlideshowSettingViewState(
                order = SlideshowOrder.Shuffle,
                speed = SlideshowSpeed.Normal,
                videos = true,
                videoSound = false,
                isVideoPlaybackFeatureEnabled = true,
            )
        )
    }

    @Composable
    private fun SlideshowSettings(state: SlideshowSettingViewState) {
        OriginalTheme(isDark = isSystemInDarkTheme()) {
            Surface(color = MaterialTheme.colors.background) {
                SlideshowSettingsContent(
                    state = state,
                    onSpeedSelected = {},
                    onOrderSelected = {},
                    onRepeatChanged = {},
                    onVideosChanged = {},
                    onVideoSoundChanged = {},
                    topPadding = 0.dp,
                )
            }
        }
    }
}

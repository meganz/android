package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot test for [AudioQueueWaveform] in its resting state, which is what the queue shows
 * while playback is paused.
 *
 * Only the resting state is covered: the animated one draws a different frame every time, so a
 * golden of it would never match. Resting still pins everything the two states share — the bar
 * count, their widths and gaps, the corner radius and the icon colour — against a token or
 * sizing change.
 */
class AudioQueueWaveformScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun WaveformResting() {
        AndroidThemeForPreviews {
            AudioQueueWaveform(isAnimating = false)
        }
    }
}

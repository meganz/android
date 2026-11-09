package mega.privacy.android.feature.photos.presentation.component

import android.content.res.Configuration
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.photos.presentation.timeline.model.MediaTimePeriod

/**
 * Screenshot tests for [MediaTimePeriodSelector] with all four periods at font scale 2, the
 * largest system font size, on a 360 dp wide phone. At this scale the chips are wider than the
 * screen, so one test shows the row at the start and one test shows it scrolled to the end.
 */
class MediaTimePeriodSelectorScreenshotTest {

    @PreviewTest
    @MaximumFontScalePreviews
    @Composable
    fun MediaTimePeriodSelectorMaximumFontScale() {
        AndroidThemeForPreviews {
            MediaTimePeriodSelector(
                isVisible = true,
                selectedTimePeriod = MediaTimePeriod.All,
                onMediaTimePeriodSelected = {},
            )
        }
    }

    @PreviewTest
    @MaximumFontScalePreviews
    @Composable
    fun MediaTimePeriodSelectorMaximumFontScaleScrolledToEnd() {
        AndroidThemeForPreviews {
            MediaTimePeriodSelector(
                isVisible = true,
                selectedTimePeriod = MediaTimePeriod.All,
                onMediaTimePeriodSelected = {},
                // ScrollState limits the value to maxValue, so Int.MAX_VALUE shows the last chip.
                scrollState = rememberScrollState(initial = Int.MAX_VALUE),
            )
        }
    }
}

@Preview(
    name = "Light",
    showBackground = true,
    fontScale = 2f,
    device = "spec:width=360dp,height=800dp",
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
    name = "Dark",
    showBackground = true,
    backgroundColor = 0xFF000000,
    fontScale = 2f,
    device = "spec:width=360dp,height=800dp",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
private annotation class MaximumFontScalePreviews

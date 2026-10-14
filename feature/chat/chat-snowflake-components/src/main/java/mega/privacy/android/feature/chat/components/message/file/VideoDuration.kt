package mega.privacy.android.feature.chat.components.message.file

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor

/**
 * Small pill that shows the duration of a playable chat attachment, for example a video.
 *
 * The pill is shown on top of media, so it uses a fixed dark scrim in both themes.
 *
 * @param duration Formatted duration, for example "01:34".
 * @param modifier [Modifier]
 */
@Composable
fun VideoDuration(
    duration: String,
    modifier: Modifier = Modifier,
) = MegaText(
    modifier = modifier
        .background(Color.Black.copy(alpha = 0.7f), shape = CircleShape)
        .padding(horizontal = 6.dp, vertical = 3.5.dp)
        .testTag(VIDEO_DURATION_TAG),
    text = duration,
    textColor = TextColor.OnColor,
    style = AppTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
)

@CombinedThemePreviews
@Composable
private fun VideoDurationPreview() {
    AndroidThemeForPreviews {
        VideoDuration(duration = "01:34")
    }
}

/**
 * Test tag for the video duration pill.
 */
const val VIDEO_DURATION_TAG = "chat_video_duration:text"

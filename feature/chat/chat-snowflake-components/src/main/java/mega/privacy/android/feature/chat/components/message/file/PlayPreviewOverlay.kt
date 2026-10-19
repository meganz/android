package mega.privacy.android.feature.chat.components.message.file

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Overlay for the preview of a playable file, usually a video, to show that the file can be played.
 *
 * It draws a dark scrim, a play icon in the centre and the [duration] at the bottom end. The
 * overlay is shown on top of media, so the scrim does not change with the theme.
 *
 * @param duration Formatted duration of the file, for example "01:34".
 * @param modifier [Modifier]. Give it the same size as the preview it covers.
 */
@Composable
fun PlayPreviewOverlay(
    duration: String,
    modifier: Modifier = Modifier,
) = Box(
    modifier = modifier
        .background(Color.Black.copy(alpha = 0.5f))
        .testTag(PLAY_PREVIEW_OVERLAY_TAG),
) {
    MegaIcon(
        imageVector = IconPack.Medium.Thin.Solid.PlayCircle,
        tint = IconColor.OnColor,
        contentDescription = stringResource(
            sharedR.string.chat_file_message_play_video_content_description
        ),
        modifier = Modifier
            .align(Alignment.Center)
            .padding(4.dp)
            .size(32.dp)
            .testTag(PLAY_PREVIEW_OVERLAY_ICON_TAG),
    )
    VideoDuration(
        duration = duration,
        modifier = Modifier
            .padding(8.dp)
            .align(Alignment.BottomEnd),
    )
}

@CombinedThemePreviews
@Composable
private fun PlayPreviewOverlayPreview() {
    AndroidThemeForPreviews {
        PlayPreviewOverlay(
            modifier = Modifier
                .background(Color.Gray)
                .size(212.dp),
            duration = "01:34",
        )
    }
}

/**
 * Test tag for the play preview overlay.
 */
const val PLAY_PREVIEW_OVERLAY_TAG = "chat_play_preview_overlay:overlay"

/**
 * Test tag for the play icon of the play preview overlay.
 */
const val PLAY_PREVIEW_OVERLAY_ICON_TAG = "chat_play_preview_overlay:play_icon"

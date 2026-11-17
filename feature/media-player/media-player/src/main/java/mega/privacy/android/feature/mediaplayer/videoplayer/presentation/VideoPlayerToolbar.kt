package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.IconPack

/**
 * The row of buttons under the scrub bar, laid out as the live player has it: playback speed,
 * repeat, rotate, full screen and more options, in equal columns across the full width.
 *
 * Only more options does anything so far. The rest are drawn so the strip is laid out once, and
 * each is wired up with the feature it belongs to. Shuffle is absent: the live player keeps that
 * button gone until its feature flag is on.
 */
@Composable
internal fun VideoPlayerToolbar(
    onMoreOptionsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(TOOLBAR_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarCell(testTag = VIDEO_PLAYER_SPEED_TEST_TAG) {
            MegaText(
                text = DEFAULT_SPEED_LABEL,
                textColor = TextColor.OnColor,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }
        ToolbarIcon(
            icon = IconPack.Medium.Regular.Solid.Repeat,
            contentDescription = "Repeat",
            testTag = VIDEO_PLAYER_REPEAT_TEST_TAG,
        )
        ToolbarIcon(
            icon = IconPack.Medium.Thin.Outline.DeviceRotateCw,
            contentDescription = "Rotate",
            testTag = VIDEO_PLAYER_ROTATE_TEST_TAG,
        )
        ToolbarIcon(
            icon = IconPack.Medium.Thin.Outline.Maximize02,
            contentDescription = "Full screen",
            testTag = VIDEO_PLAYER_FULL_SCREEN_TEST_TAG,
        )
        ToolbarIcon(
            icon = IconPack.Medium.Thin.Outline.MoreHorizontalCircle,
            contentDescription = "More options",
            testTag = VIDEO_PLAYER_MORE_OPTIONS_BUTTON_TEST_TAG,
            onClick = onMoreOptionsClick,
        )
    }
}

@Composable
private fun RowScope.ToolbarIcon(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: (() -> Unit)? = null,
) {
    ToolbarCell(testTag = testTag, onClick = onClick) {
        MegaIcon(
            imageVector = icon,
            tint = IconColor.OnColor,
            contentDescription = contentDescription,
            modifier = Modifier.size(TOOLBAR_ICON_SIZE),
        )
    }
}

/**
 * One equal column of the strip. Without [onClick] the cell still takes the tap and does nothing
 * with it: left to fall through, it would reach the picture and hide the controls.
 */
@Composable
private fun RowScope.ToolbarCell(
    testTag: String,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(TOOLBAR_HEIGHT)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier.pointerInput(Unit) { detectTapGestures { } }
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** What the speed button reads until playback speed is built. */
private const val DEFAULT_SPEED_LABEL = "1x"

/** The height the live layout gives every button in this row. */
private val TOOLBAR_HEIGHT = 52.dp

/** The live buttons are 52dp with 16dp of padding all round, which leaves the glyph 20dp. */
private val TOOLBAR_ICON_SIZE = 20.dp

/** Playback speed. */
const val VIDEO_PLAYER_SPEED_TEST_TAG = "video_player:speed"

/** Repeat. */
const val VIDEO_PLAYER_REPEAT_TEST_TAG = "video_player:repeat"

/** Rotate the screen. */
const val VIDEO_PLAYER_ROTATE_TEST_TAG = "video_player:rotate"

/** Full screen. */
const val VIDEO_PLAYER_FULL_SCREEN_TEST_TAG = "video_player:full_screen"

/** Opens the more options sheet. */
const val VIDEO_PLAYER_MORE_OPTIONS_BUTTON_TEST_TAG = "video_player:more_options_button"

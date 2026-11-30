package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
 * The row of buttons under the scrub bar, or beside it in landscape, laid out as the live player
 * has it: playback speed, shuffle, repeat, rotate, full screen and more options, in equal columns
 * across the full width in portrait.
 *
 * Only shuffle, rotate, full screen and more options do anything so far. The rest are drawn so
 * the strip is laid out once, and each is wired up with the feature it belongs to.
 *
 * @param isShuffleEnabled Whether the queue plays in shuffle order, which tints the button.
 * @param canShuffle Whether the queue is long enough to shuffle. When it is not, the button is
 * greyed out and does nothing, as in the live player.
 * @param isFullScreen Whether the picture fills the screen, which selects the button's icon.
 * @param isLandscape Whether to use the live player's landscape layout: fixed 52dp buttons, 5dp
 * apart, at the end of the row the scrub bar shares, with the counter-clockwise rotate icon.
 */
@Composable
internal fun VideoPlayerToolbar(
    isShuffleEnabled: Boolean,
    canShuffle: Boolean,
    isFullScreen: Boolean,
    isLandscape: Boolean,
    onShuffleClick: () -> Unit,
    onRotateClick: () -> Unit,
    onFullScreenClick: () -> Unit,
    onMoreOptionsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = if (isLandscape) {
            modifier.height(TOOLBAR_HEIGHT).padding(end = LANDSCAPE_BUTTON_GAP)
        } else {
            modifier.fillMaxWidth().height(TOOLBAR_HEIGHT)
        },
        horizontalArrangement = if (isLandscape) {
            Arrangement.spacedBy(LANDSCAPE_BUTTON_GAP)
        } else {
            Arrangement.Start
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarCell(testTag = VIDEO_PLAYER_SPEED_TEST_TAG, isFixedWidth = isLandscape) {
            MegaText(
                text = DEFAULT_SPEED_LABEL,
                textColor = TextColor.OnColor,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }
        ToolbarIcon(
            icon = IconPack.Medium.Regular.Solid.Shuffle,
            contentDescription = "Shuffle",
            testTag = VIDEO_PLAYER_SHUFFLE_TEST_TAG,
            isFixedWidth = isLandscape,
            tint = if (canShuffle && isShuffleEnabled) IconColor.Brand else IconColor.OnColor,
            modifier = Modifier
                .alpha(if (canShuffle) 1f else DISABLED_ALPHA)
                .semantics {
                    selected = canShuffle && isShuffleEnabled
                    if (!canShuffle) disabled()
                },
            onClick = onShuffleClick.takeIf { canShuffle },
        )
        ToolbarIcon(
            icon = IconPack.Medium.Regular.Solid.Repeat,
            contentDescription = "Repeat",
            testTag = VIDEO_PLAYER_REPEAT_TEST_TAG,
            isFixedWidth = isLandscape,
        )
        ToolbarIcon(
            icon = if (isLandscape) {
                IconPack.Medium.Thin.Outline.DeviceRotateCcw
            } else {
                IconPack.Medium.Thin.Outline.DeviceRotateCw
            },
            contentDescription = "Rotate",
            testTag = VIDEO_PLAYER_ROTATE_TEST_TAG,
            isFixedWidth = isLandscape,
            onClick = onRotateClick,
        )
        ToolbarIcon(
            icon = if (isFullScreen) {
                IconPack.Medium.Thin.Outline.Minimize02
            } else {
                IconPack.Medium.Thin.Outline.Maximize02
            },
            contentDescription = "Full screen",
            testTag = VIDEO_PLAYER_FULL_SCREEN_TEST_TAG,
            isFixedWidth = isLandscape,
            modifier = Modifier.semantics { selected = isFullScreen },
            onClick = onFullScreenClick,
        )
        ToolbarIcon(
            icon = IconPack.Medium.Thin.Outline.MoreHorizontalCircle,
            contentDescription = "More options",
            testTag = VIDEO_PLAYER_MORE_OPTIONS_BUTTON_TEST_TAG,
            isFixedWidth = isLandscape,
            onClick = onMoreOptionsClick,
        )
    }
}

@Composable
private fun RowScope.ToolbarIcon(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    isFixedWidth: Boolean,
    tint: IconColor = IconColor.OnColor,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    ToolbarCell(
        testTag = testTag,
        isFixedWidth = isFixedWidth,
        modifier = modifier,
        onClick = onClick,
    ) {
        MegaIcon(
            imageVector = icon,
            tint = tint,
            contentDescription = contentDescription,
            modifier = Modifier.size(TOOLBAR_ICON_SIZE),
        )
    }
}

/**
 * One equal column of the strip, or a square button when [isFixedWidth]. Without [onClick] the
 * cell still takes the tap and does nothing with it: left to fall through, it would reach the
 * picture and hide the controls.
 */
@Composable
private fun RowScope.ToolbarCell(
    testTag: String,
    isFixedWidth: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .then(if (isFixedWidth) Modifier.width(TOOLBAR_HEIGHT) else Modifier.weight(1f))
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

/** Between the buttons, and after the last one, in the live player's landscape layout. */
private val LANDSCAPE_BUTTON_GAP = 5.dp

/** The live buttons are 52dp with 16dp of padding all round, which leaves the glyph 20dp. */
private val TOOLBAR_ICON_SIZE = 20.dp

/** The live player greys a button out with this alpha. */
private const val DISABLED_ALPHA = 0.38f

/** Playback speed. */
const val VIDEO_PLAYER_SPEED_TEST_TAG = "video_player:speed"

/** Shuffle. */
const val VIDEO_PLAYER_SHUFFLE_TEST_TAG = "video_player:shuffle"

/** Repeat. */
const val VIDEO_PLAYER_REPEAT_TEST_TAG = "video_player:repeat"

/** Rotate the screen. */
const val VIDEO_PLAYER_ROTATE_TEST_TAG = "video_player:rotate"

/** Full screen. */
const val VIDEO_PLAYER_FULL_SCREEN_TEST_TAG = "video_player:full_screen"

/** Opens the more options sheet. */
const val VIDEO_PLAYER_MORE_OPTIONS_BUTTON_TEST_TAG = "video_player:more_options_button"

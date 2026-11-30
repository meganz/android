package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.icon.pack.IconPack

/**
 * The row of transport controls across the middle of the picture, laid out as the live player
 * has it: rewind and fast-forward on the outside, previous and next inside them, play/pause in
 * the centre.
 *
 * The order is the live player's and is worth noting because it is the opposite of the usual —
 * `exo_rew` is pinned to the start edge and `exo_prev` sits between it and the button.
 *
 * `SpaceBetween` places the middle child exactly on centre because the pairs either side are the
 * same width as each other, which is what the live layout achieves by constraining play/pause to
 * the parent and chaining the rest off it.
 *
 * @param showsQueueButtons Whether to show previous and next. Without them, play/pause stays in
 * the centre because rewind and fast-forward are the same width.
 * @param hasNext Whether the next button is usable. A button the player would refuse is drawn
 * dimmed and ignores taps, as Media3's own control view draws the live player's.
 * @param hasPrevious Whether the previous button is usable.
 * @param canRewind Whether the rewind button is usable.
 * @param canFastForward Whether the fast-forward button is usable.
 * @param isLandscape Whether to group the buttons around play/pause with fixed gaps, as the live
 * player's landscape layout does, rather than spread them across the width.
 */
@Composable
internal fun VideoPlayerTransportControls(
    isPlaying: Boolean,
    isLoading: Boolean,
    showsQueueButtons: Boolean,
    hasNext: Boolean,
    hasPrevious: Boolean,
    canRewind: Boolean,
    canFastForward: Boolean,
    isLandscape: Boolean,
    onPreviousClick: () -> Unit,
    onRewindClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onFastForwardClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = if (isLandscape) {
            modifier
        } else {
            modifier.fillMaxWidth().padding(horizontal = ROW_HORIZONTAL_MARGIN)
        },
        horizontalArrangement = if (isLandscape) Arrangement.Center else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Adds the 5dp that the gap beside the previous button lacks, so that play/pause stays on
        // the centre line.
        if (isLandscape && showsQueueButtons) {
            Spacer(Modifier.width(LANDSCAPE_GAP - LANDSCAPE_GAP_BESIDE_PREVIOUS))
        }
        TransportButton(
            icon = IconPack.Medium.Regular.Outline.FifteenBackward,
            contentDescription = "Rewind $SEEK_SECONDS seconds",
            enabled = canRewind,
            onClick = onRewindClick,
            testTag = VIDEO_PLAYER_REWIND_TEST_TAG,
        )
        if (isLandscape) Spacer(Modifier.width(LANDSCAPE_GAP))
        if (showsQueueButtons) {
            TransportButton(
                icon = IconPack.Medium.Regular.Outline.SkipBack,
                contentDescription = "Previous",
                enabled = hasPrevious,
                onClick = onPreviousClick,
                testTag = VIDEO_PLAYER_PREVIOUS_TEST_TAG,
            )
            if (isLandscape) Spacer(Modifier.width(LANDSCAPE_GAP_BESIDE_PREVIOUS))
        }
        VideoPlayerPlayPauseButton(
            isPlaying = isPlaying,
            isLoading = isLoading,
            onClick = onPlayPauseClick,
            modifier = Modifier.testTag(VIDEO_PLAYER_PLAY_PAUSE_TEST_TAG),
        )
        if (isLandscape) Spacer(Modifier.width(LANDSCAPE_GAP))
        if (showsQueueButtons) {
            TransportButton(
                icon = IconPack.Medium.Regular.Outline.SkipForward,
                contentDescription = "Next",
                enabled = hasNext,
                onClick = onNextClick,
                testTag = VIDEO_PLAYER_NEXT_TEST_TAG,
            )
            if (isLandscape) Spacer(Modifier.width(LANDSCAPE_GAP))
        }
        TransportButton(
            icon = IconPack.Medium.Regular.Outline.FifteenForward,
            contentDescription = "Fast forward $SEEK_SECONDS seconds",
            enabled = canFastForward,
            onClick = onFastForwardClick,
            testTag = VIDEO_PLAYER_FAST_FORWARD_TEST_TAG,
        )
    }
}

@Composable
private fun TransportButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(BUTTON_SIZE).testTag(testTag),
    ) {
        MegaIcon(
            imageVector = icon,
            tint = IconColor.OnColor,
            contentDescription = contentDescription,
            // Dimmed through alpha rather than a paler tint: these icons are drawn on the
            // picture, so a tint that reads as grey over black vanishes over a bright frame.
            modifier = Modifier.size(ICON_SIZE).alpha(if (enabled) 1f else DISABLED_ALPHA),
        )
    }
}

/**
 * The fifteen the icons draw and the labels say is the increment `VideoPlayerService` builds the
 * player with (`SEEK_INCREMENT`). Nothing couples them, so a change there has to be mirrored in
 * the two icons and the two content descriptions above.
 */
private const val SEEK_SECONDS = 15

/** What the live player keeps between the outermost buttons and the screen edges. */
private val ROW_HORIZONTAL_MARGIN = 24.dp

/**
 * The gaps of the live player's landscape layout. Previous sits 15dp from play/pause, every other
 * pair 20dp apart; without previous and next, rewind and fast-forward are 20dp from play/pause.
 */
private val LANDSCAPE_GAP = 20.dp
private val LANDSCAPE_GAP_BESIDE_PREVIOUS = 15.dp

/** `AudioPlayerButton`, the style the live player gives all four of these. */
private val BUTTON_SIZE = 52.dp

/**
 * What the live player's four transport vectors declare — `ic_player_prev` and the rest are
 * 24dp wide inside the 52dp touch target, and `ImageButton` draws them at that size rather than
 * filling the button.
 */
private val ICON_SIZE = 24.dp

/**
 * What Media3 draws a disabled control at — `exo_media_button_opacity_percentage_disabled`, which
 * the live player does not override.
 */
private const val DISABLED_ALPHA = 0.33f

/** Rewind fifteen seconds. */
const val VIDEO_PLAYER_REWIND_TEST_TAG = "video_player:rewind"

/** Previous item, or a restart of the current one. */
const val VIDEO_PLAYER_PREVIOUS_TEST_TAG = "video_player:previous"

/** Next item. */
const val VIDEO_PLAYER_NEXT_TEST_TAG = "video_player:next"

/** Fast forward fifteen seconds. */
const val VIDEO_PLAYER_FAST_FORWARD_TEST_TAG = "video_player:fast_forward"

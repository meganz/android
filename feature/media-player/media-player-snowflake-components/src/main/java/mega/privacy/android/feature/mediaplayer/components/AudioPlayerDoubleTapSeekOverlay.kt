package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.theme.AndroidTheme
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as SharedR

/**
 * Reports how far a run of double taps has moved the playback position, as a shaded area over
 * the half of the player that was tapped.
 *
 * Fills the space its parent offers and draws nothing that takes touches, so the gesture
 * underneath keeps working while this is on screen.
 *
 * @param seconds How far the run has moved the position so far, always positive.
 * @param isForward Whether the run is moving towards the end of the track, which also decides
 * the half the shaded area is drawn on.
 */
@Composable
fun AudioPlayerDoubleTapSeekOverlay(
    seconds: Int,
    isForward: Boolean,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Capped at half the height so that the two radii meet there and the arc is a true
        // half circle. Without the cap a landscape screen stretches it into a wide ellipse.
        val arcWidth = minOf(maxWidth * SHADED_WIDTH_FRACTION, maxHeight / 2)
        Box(
            modifier = Modifier
                .align(if (isForward) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft)
                .fillMaxHeight()
                .width(arcWidth)
                .background(
                    color = DSTokens.colors.background.surfaceTransparent,
                    shape = SeekArcShape(pointsLeft = isForward),
                ),
        ) {
            // Laid out left to right whichever way the rest of the screen reads: the gesture
            // itself is not mirrored, so the chevron must keep pointing the way the tap seeks.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    // Kept out of the system bars on the side it is pinned to, and measured
                    // without a width limit so that it spills inwards rather than being cut.
                    modifier = Modifier
                        .align(
                            if (isForward) {
                                AbsoluteAlignment.CenterRight
                            } else {
                                AbsoluteAlignment.CenterLeft
                            }
                        )
                        .wrapContentWidth(
                            align = if (isForward) {
                                AbsoluteAlignment.Right
                            } else {
                                AbsoluteAlignment.Left
                            },
                            unbounded = true,
                        )
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                if (isForward) {
                                    WindowInsetsSides.Right
                                } else {
                                    WindowInsetsSides.Left
                                }
                            )
                        )
                        .padding(horizontal = LABEL_EDGE_PADDING),
                    horizontalArrangement = Arrangement.spacedBy(LABEL_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isForward) {
                        SeekChevron(isForward = false)
                    }
                    MegaText(
                        text = stringResource(
                            SharedR.string.audio_player_double_tap_seek_label,
                            if (isForward) seconds else -seconds,
                        ),
                        textColor = TextColor.Primary,
                        style = AppTheme.typography.bodyLarge,
                        maxLines = 1,
                    )
                    if (isForward) {
                        SeekChevron(isForward = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekChevron(isForward: Boolean) {
    MegaIcon(
        painter = rememberVectorPainter(
            if (isForward) {
                IconPack.Medium.Thin.Outline.ChevronsRight
            } else {
                IconPack.Medium.Thin.Outline.ChevronsLeft
            }
        ),
        contentDescription = null,
        tint = IconColor.Accent,
        modifier = Modifier.size(CHEVRON_SIZE),
    )
}

/**
 * The shaded area: a straight outer edge with the opposite edge bowed out into half an ellipse
 * whose furthest point is halfway down.
 *
 * The horizontal radius is the box width and the vertical radius is half its height, so a box
 * half as wide as it is tall draws a half circle.
 *
 * @param pointsLeft Whether the arc bows towards the left, which is the case when the straight
 * edge is the screen's right edge.
 */
private class SeekArcShape(private val pointsLeft: Boolean) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        // The oval is centred on the straight edge and twice the box wide, so the box holds
        // exactly the half of it that bows inwards.
        val oval = if (pointsLeft) {
            Rect(left = 0f, top = 0f, right = 2 * size.width, bottom = size.height)
        } else {
            Rect(left = -size.width, top = 0f, right = size.width, bottom = size.height)
        }
        val path = Path().apply {
            if (pointsLeft) {
                moveTo(size.width, size.height)
                arcTo(oval, 90f, 180f, false)
            } else {
                moveTo(0f, 0f)
                arcTo(oval, 270f, 180f, false)
            }
            close()
        }
        return Outline.Generic(path)
    }
}

@Preview
@Composable
private fun AudioPlayerDoubleTapSeekOverlayForwardPreview() {
    AndroidTheme(isDark = true) {
        AudioPlayerDoubleTapSeekOverlay(seconds = 10, isForward = true)
    }
}

@Preview
@Composable
private fun AudioPlayerDoubleTapSeekOverlayBackwardPreview() {
    AndroidTheme(isDark = true) {
        AudioPlayerDoubleTapSeekOverlay(seconds = 30, isForward = false)
    }
}

/** Deliberately narrower than the design's 157 of its 360dp-wide frame. */
private const val SHADED_WIDTH_FRACTION = 0.38f

private val LABEL_EDGE_PADDING = 24.dp

private val LABEL_GAP = 16.dp

private val CHEVRON_SIZE = 24.dp

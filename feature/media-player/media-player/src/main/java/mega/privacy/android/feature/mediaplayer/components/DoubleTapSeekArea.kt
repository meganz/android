package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.feature.mediaplayer.presentation.model.DoubleTapSeekFeedback

/**
 * Lays [content] under a double tap that seeks backward on the left half and forward on the
 * right half, and reports the run of taps over it.
 *
 * Fills the space its parent offers, whatever [modifier] asks for.
 *
 * @param feedback How far the current run of taps has moved the position, or `null` to report
 * nothing.
 */
@Composable
internal fun DoubleTapSeekArea(
    enabled: Boolean,
    onDoubleTapForward: () -> Unit,
    onDoubleTapBackward: () -> Unit,
    feedback: DoubleTapSeekFeedback? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val currentOnForward by rememberUpdatedState(onDoubleTapForward)
    val currentOnBackward by rememberUpdatedState(onDoubleTapBackward)

    // On a node of its own, so that a test tag the caller already put on [modifier] is not
    // replaced by this one.
    Box(modifier = modifier) {
        // On the parent of [content], not beside it: a sibling behind it is never hit over a
        // child that reads pointer input of its own, such as the artwork strip.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_AREA_TAG)
                .then(
                    if (enabled) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures(
                                // Not mirrored for right-to-left layouts, matching the video
                                // player: the right half always seeks towards the end.
                                onDoubleTap = { offset ->
                                    if (offset.x < size.width / 2) {
                                        currentOnBackward()
                                    } else {
                                        currentOnForward()
                                    }
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
            content = content,
        )

        // Above the content and without pointer input of its own, so that it reports the run
        // without taking the taps that continue it.
        feedback?.takeIf { enabled }?.let { run ->
            AudioPlayerDoubleTapSeekOverlay(
                seconds = run.seconds,
                isForward = run.forward,
                modifier = Modifier.testTag(AUDIO_PLAYER_DOUBLE_TAP_SEEK_OVERLAY_TAG),
            )
        }
    }
}

@Preview
@Composable
private fun DoubleTapSeekAreaPreview() {
    AndroidTheme(isDark = true) {
        DoubleTapSeekArea(
            enabled = true,
            onDoubleTapForward = {},
            onDoubleTapBackward = {},
            feedback = DoubleTapSeekFeedback(forward = true, seconds = 20),
            modifier = Modifier.size(320.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }
}

internal const val AUDIO_PLAYER_DOUBLE_TAP_SEEK_AREA_TAG = "audio_player:double_tap_seek_area"

internal const val AUDIO_PLAYER_DOUBLE_TAP_SEEK_OVERLAY_TAG =
    "audio_player:double_tap_seek_overlay"

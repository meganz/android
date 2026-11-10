package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.theme.AndroidTheme

/**
 * Screenshot tests for [AudioPlayerDoubleTapSeekOverlay].
 *
 * Each golden draws the overlay over a flat colour, because the shaded area is translucent and
 * its edge is invisible against a plain background. Only the dark theme is drawn: the player is
 * always dark, so a light golden would pin a rendering no one ever sees.
 *
 * The box decides the shape. A box taller than it is wide draws a flattened arc; a short one
 * hits the cap at half the height and draws a half circle. The short boxes take the width of the
 * device rather than a fixed one, because a width larger than the device is silently reduced to
 * it and would leave the cap untested.
 */
class AudioPlayerDoubleTapSeekOverlayScreenshotTest {

    @PreviewTest
    @Preview
    @Composable
    fun SeekForwardInATallBox() {
        AndroidTheme(isDark = true) {
            Box(modifier = Modifier.size(360.dp, 800.dp).background(Color.Red)) {
                AudioPlayerDoubleTapSeekOverlay(
                    seconds = 10,
                    isForward = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    @PreviewTest
    @Preview
    @Composable
    fun SeekBackwardInATallBox() {
        AndroidTheme(isDark = true) {
            Box(modifier = Modifier.size(360.dp, 800.dp).background(Color.Red)) {
                AudioPlayerDoubleTapSeekOverlay(
                    seconds = 30,
                    isForward = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    @PreviewTest
    @Preview
    @Composable
    fun SeekForwardInAShortBox() {
        AndroidTheme(isDark = true) {
            Box(modifier = Modifier.fillMaxWidth().height(240.dp).background(Color.Red)) {
                AudioPlayerDoubleTapSeekOverlay(
                    seconds = 10,
                    isForward = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    @PreviewTest
    @Preview
    @Composable
    fun SeekBackwardInAShortBox() {
        AndroidTheme(isDark = true) {
            Box(modifier = Modifier.fillMaxWidth().height(240.dp).background(Color.Red)) {
                AudioPlayerDoubleTapSeekOverlay(
                    seconds = 120,
                    isForward = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    /**
     * The worst case for the label: the narrowest phone this app supports, carrying the longest
     * run a user can build up. The arc cannot hold it, so this pins that the label spills over
     * the player rather than losing its text or its chevron.
     */
    @PreviewTest
    @Preview
    @Composable
    fun SeekForwardWithALongRunOnANarrowScreen() {
        AndroidTheme(isDark = true) {
            Box(modifier = Modifier.size(320.dp, 640.dp).background(Color.Red)) {
                AudioPlayerDoubleTapSeekOverlay(
                    seconds = 120,
                    isForward = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for [AudioPlayerGradientBackground].
 *
 * The gradient is an overlay, so each golden draws it over a flat colour: against a plain
 * background the opaque and translucent variants are hard to tell apart, and the direction the
 * gradient runs in is not visible at all.
 *
 * The glow variants render at full strength: the colour animates only when it changes, and the
 * first composition starts at its target.
 */
class AudioPlayerGradientBackgroundScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GradientOpaqueReversed() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.size(200.dp).background(Color.Red)) {
                AudioPlayerGradientBackground(
                    modifier = Modifier.fillMaxSize(),
                    reversed = true,
                    opaque = true,
                )
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GradientTranslucentReversed() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.size(200.dp).background(Color.Red)) {
                AudioPlayerGradientBackground(
                    modifier = Modifier.fillMaxSize(),
                    reversed = true,
                )
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GradientWithGlow() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.size(200.dp).background(Color.Red)) {
                AudioPlayerGradientBackground(
                    modifier = Modifier.fillMaxSize(),
                    glowColor = Color(0xFF0082D6),
                )
            }
        }
    }

    /**
     * The opacity a glow is drawn at falls as its colour gets lighter, so that the white text a
     * host puts over it stays readable. This golden pins that calculation, not the readability
     * itself: the component draws no text, so a change to the penalty shows up here as different
     * pixels rather than as a contrast failure.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GradientWithLightGlow() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.size(200.dp).background(Color.Red)) {
                AudioPlayerGradientBackground(
                    modifier = Modifier.fillMaxSize(),
                    glowColor = Color(0xFFFFE9A8),
                )
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GradientTranslucentForward() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.size(200.dp).background(Color.Red)) {
                AudioPlayerGradientBackground(modifier = Modifier.fillMaxSize())
            }
        }
    }
}

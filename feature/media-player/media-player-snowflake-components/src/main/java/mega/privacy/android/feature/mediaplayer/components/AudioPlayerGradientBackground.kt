package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mega.android.core.ui.theme.AndroidTheme
import mega.android.core.ui.tokens.theme.DSTokens

/**
 * @param reversed When `true`, the gradient runs from [mega.android.core.ui.tokens.theme.DSTokens.colors.background.pageBackground]
 *   (top) to [mega.android.core.ui.tokens.theme.DSTokens.colors.brand.containerDefault] (bottom),
 *   inverting the default direction.
 * @param opaque When `true`, an opaque page background is painted beneath the gradient. The
 *   gradient colours are partly translucent, so anything drawn underneath shows through unless
 *   this is set — required when the background covers other content rather than the window.
 * @param glowColor Colour of a soft radial glow painted over the gradient, centred where the
 *   artwork sits. `null` leaves the plain gradient. The colour fades when it changes, so a
 *   caller can pass the colour of the track that is playing and let this handle the transition.
 */
@Composable
fun AudioPlayerGradientBackground(
    modifier: Modifier = Modifier,
    reversed: Boolean = false,
    opaque: Boolean = false,
    glowColor: Color? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val colors = if (reversed) {
        listOf(
            DSTokens.colors.background.pageBackground,
            DSTokens.colors.brand.containerDefault,
        )
    } else {
        listOf(
            DSTokens.colors.brand.containerDefault,
            DSTokens.colors.background.pageBackground,
        )
    }
    // Fading the colour rather than swapping it keeps the background from jumping when the queue
    // moves to a track whose artwork has a very different hue. Transparent stands for no glow, so
    // a track without artwork fades the previous one out instead of cutting it.
    val animatedGlow by animateColorAsState(
        targetValue = glowColor ?: Color.Transparent,
        animationSpec = tween(durationMillis = GLOW_COLOR_DURATION_MS),
        label = "audioPlayerGlow",
    )
    Box(
        modifier = modifier
            .then(
                if (opaque) {
                    Modifier.background(DSTokens.colors.background.pageBackground)
                } else {
                    Modifier
                }
            )
            .background(Brush.verticalGradient(colors = colors))
            // The lambda reads the animated colour in the draw phase, so a frame of the fade
            // repaints without recomposing.
            .drawBehind {
                // A zero radius makes the platform gradient throw, which a zero width
                // node would otherwise reach before anything is visible.
                if (animatedGlow.alpha == 0f || size.width <= 0f) return@drawBehind
                // A light colour competes with the white text over it, so the peak opacity falls
                // as the colour gets lighter.
                val alpha = GLOW_PEAK_ALPHA *
                        (1f - GLOW_LUMINANCE_PENALTY * animatedGlow.luminance()) *
                        animatedGlow.alpha
                drawRect(
                    brush = Brush.radialGradient(
                        // The artwork covers the middle of the glow, so the colour has to still
                        // be at full strength where it clears the artwork edge. It holds the
                        // peak out to that edge and fades over the rest.
                        colorStops = arrayOf(
                            0f to animatedGlow.copy(alpha = alpha),
                            GLOW_PLATEAU_STOP to animatedGlow.copy(alpha = alpha),
                            1f to Color.Transparent,
                        ),
                        center = Offset(
                            x = size.width / 2f,
                            y = size.height * GLOW_CENTER_Y_FRACTION,
                        ),
                        radius = size.width * GLOW_RADIUS_FRACTION,
                    )
                )
            },
        content = content,
    )
}

private const val GLOW_PEAK_ALPHA = 0.4f

private const val GLOW_COLOR_DURATION_MS = 600

// Removes up to 60% of the peak opacity for a white artwork, and nothing for a black one.
private const val GLOW_LUMINANCE_PENALTY = 0.6f

// The artwork sits in the upper half of the player, so the glow is centred on it rather than on
// the middle of the screen.
private const val GLOW_CENTER_Y_FRACTION = 0.38f

// Design draws the glow as a blurred copy of the artwork, which spreads well past its edges.
// Modifier.blur needs API 31, so the soft edge comes from the gradient falloff instead.
private const val GLOW_RADIUS_FRACTION = 0.95f

// The artwork reaches about half the glow radius, so the peak holds that far out.
private const val GLOW_PLATEAU_STOP = 0.5f

@Preview(name = "Opaque over content", widthDp = 200, heightDp = 200)
@Composable
private fun PreviewAudioPlayerGradientBackgroundOpaque() {
    AndroidTheme(isDark = true) {
        Box(modifier = Modifier.size(200.dp).background(Color.Red)) {
            AudioPlayerGradientBackground(
                modifier = Modifier.fillMaxSize(),
                reversed = true,
                opaque = true,
            )
        }
    }
}

@Preview(name = "Translucent over content", widthDp = 200, heightDp = 200)
@Composable
private fun PreviewAudioPlayerGradientBackgroundTranslucent() {
    AndroidTheme(isDark = true) {
        Box(modifier = Modifier.size(200.dp).background(Color.Red)) {
            AudioPlayerGradientBackground(
                modifier = Modifier.fillMaxSize(),
                reversed = true,
            )
        }
    }
}

package mega.privacy.android.feature.mediaplayer.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens

// Square, and the same size as the static waveform icon it replaces, so that toggling the
// phase two flag does not shift the row it sits in.
private val WaveformSize = 16.dp
private val BarGap = 2.dp
private val BarCorner = 1.dp

// Bar height while playback is paused, as a fraction of [WaveformSize].
private const val RESTING_FRACTION = 0.4f

private const val MIN_FRACTION = 0.25f
private const val MAX_FRACTION = 1f

// One duration per bar, in milliseconds. The values are deliberately not multiples of each
// other, so the bars drift apart as they run instead of settling into a single pulse. They do
// start together.
private val BarDurationsMs = listOf(520, 390, 610, 450)

// A constant in State form, so the paused branch feeds the same draw code as the animated one.
private val RestingFraction = object : State<Float> {
    override val value = RESTING_FRACTION
}

private val RestingFractions = List(BarDurationsMs.size) { RestingFraction }

/**
 * Bars that rise and fall to mark the track the queue is currently playing.
 *
 * Lives in the snowflake module because it paints raw design tokens.
 *
 * @param isAnimating Whether the bars move. Pass `false` while playback is paused: the bars then
 * hold a fixed fraction of the full height and no animation runs.
 * @param modifier Modifier.
 */
@Composable
fun AudioQueueWaveform(
    isAnimating: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = DSTokens.colors.icon.primary
    // Held as State and read inside the draw lambda below, so that a running animation repaints
    // without recomposing this composable on every frame.
    val fractions = if (isAnimating) animatedFractions() else RestingFractions

    Canvas(modifier = modifier.size(WaveformSize)) {
        val gap = BarGap.toPx()
        // Derived from the measured width rather than declared per bar, so the bars always fill
        // the box exactly: rounding each bar and gap to whole pixels on its own overflows it.
        val barWidth = (size.width - gap * (fractions.size - 1)) / fractions.size
        val corner = CornerRadius(BarCorner.toPx())

        fractions.forEachIndexed { index, fraction ->
            val barHeight = size.height * fraction.value
            drawRoundRect(
                color = color,
                topLeft = Offset(
                    x = index * (barWidth + gap),
                    y = (size.height - barHeight) / 2f,
                ),
                size = Size(barWidth, barHeight),
                cornerRadius = corner,
            )
        }
    }
}

@Composable
private fun animatedFractions(): List<State<Float>> {
    val transition = rememberInfiniteTransition(label = "audioQueueWaveform")
    return BarDurationsMs.mapIndexed { index, durationMs ->
        transition.animateFloat(
            initialValue = MIN_FRACTION,
            targetValue = MAX_FRACTION,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "audioQueueWaveformBar$index",
        )
    }
}

@Preview
@Composable
private fun AudioQueueWaveformAnimatingPreview() {
    AndroidThemeForPreviews {
        AudioQueueWaveform(isAnimating = true)
    }
}

@Preview
@Composable
private fun AudioQueueWaveformRestingPreview() {
    AndroidThemeForPreviews {
        AudioQueueWaveform(isAnimating = false)
    }
}

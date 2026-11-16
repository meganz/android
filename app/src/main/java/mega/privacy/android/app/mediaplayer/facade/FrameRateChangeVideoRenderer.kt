package mega.privacy.android.app.mediaplayer.facade

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import kotlin.math.abs
import kotlin.math.max

/**
 * Creates a new video decoder instead of reusing the current one when the frame rate changes
 * between queue items, because some H.264 decoders stop producing output after such a reuse and
 * leave the player buffering forever.
 *
 * Adaptive format changes keep the default behaviour, so the media3 exemptions that apply to them
 * (secure codecs in particular) are preserved.
 *
 * Every video codec is covered, not only H.264 where the defect was seen.
 */
@OptIn(UnstableApi::class)
internal class FrameRateChangeVideoRenderer(
    builder: MediaCodecVideoRenderer.Builder,
) : MediaCodecVideoRenderer(builder) {

    override fun canReuseCodec(
        codecInfo: MediaCodecInfo,
        oldFormat: Format,
        newFormat: Format,
        isAdaptiveFormatChange: Boolean,
    ): DecoderReuseEvaluation {
        val evaluation =
            super.canReuseCodec(codecInfo, oldFormat, newFormat, isAdaptiveFormatChange)
        if (!shouldForceNewCodecForFrameRate(
                evaluation.result,
                isAdaptiveFormatChange,
                oldFormat.frameRate,
                newFormat.frameRate,
            )
        ) {
            return evaluation
        }
        return DecoderReuseEvaluation(
            evaluation.decoderName,
            oldFormat,
            newFormat,
            DecoderReuseEvaluation.REUSE_RESULT_NO,
            DecoderReuseEvaluation.DISCARD_REASON_VIDEO_FRAME_RATE_CHANGED,
        )
    }
}

/**
 * Whether the decoder must be replaced rather than reused. Only the mp4 extractor reports a frame
 * rate, so every other container gives [Format.NO_VALUE] and keeps the default behaviour.
 */
@OptIn(UnstableApi::class)
internal fun shouldForceNewCodecForFrameRate(
    reuseResult: Int,
    isAdaptiveFormatChange: Boolean,
    oldFrameRate: Float,
    newFrameRate: Float,
): Boolean {
    if (reuseResult == DecoderReuseEvaluation.REUSE_RESULT_NO || isAdaptiveFormatChange) return false
    if (oldFrameRate <= 0f || newFrameRate <= 0f) return false
    return abs(newFrameRate - oldFrameRate) >
            max(newFrameRate, oldFrameRate) * FRAME_RATE_TOLERANCE_RATIO
}

// Must stay above the NTSC gap, which is 1/1001 of the nominal rate and not a real change.
private const val FRAME_RATE_TOLERANCE_RATIO = 0.005f

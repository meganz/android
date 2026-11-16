package mega.privacy.android.app.mediaplayer.facade

import androidx.media3.common.Format
import androidx.media3.exoplayer.DecoderReuseEvaluation
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FrameRateChangeVideoRendererTest {

    private fun shouldForceNewCodec(
        oldFrameRate: Float,
        newFrameRate: Float,
        reuseResult: Int = DecoderReuseEvaluation.REUSE_RESULT_YES_WITHOUT_RECONFIGURATION,
        isAdaptiveFormatChange: Boolean = false,
    ) = shouldForceNewCodecForFrameRate(
        reuseResult = reuseResult,
        isAdaptiveFormatChange = isAdaptiveFormatChange,
        oldFrameRate = oldFrameRate,
        newFrameRate = newFrameRate,
    )

    @Test
    fun `test that shouldForceNewCodecForFrameRate returns false when media3 already refuses reuse`() {
        assertThat(
            shouldForceNewCodec(
                oldFrameRate = 30f,
                newFrameRate = 60f,
                reuseResult = DecoderReuseEvaluation.REUSE_RESULT_NO,
            )
        ).isFalse()
    }

    @Test
    fun `test that shouldForceNewCodecForFrameRate returns false for an adaptive format change`() {
        assertThat(
            shouldForceNewCodec(oldFrameRate = 30f, newFrameRate = 60f, isAdaptiveFormatChange = true)
        ).isFalse()
    }

    @Test
    fun `test that shouldForceNewCodecForFrameRate returns false when the old frame rate is unknown`() {
        assertThat(
            shouldForceNewCodec(oldFrameRate = Format.NO_VALUE.toFloat(), newFrameRate = 30f)
        ).isFalse()
    }

    @Test
    fun `test that shouldForceNewCodecForFrameRate returns false when the new frame rate is unknown`() {
        assertThat(
            shouldForceNewCodec(oldFrameRate = 30f, newFrameRate = Format.NO_VALUE.toFloat())
        ).isFalse()
    }

    /**
     * One iPhone recording session reports the same nominal 30 fps as both of these, so the
     * difference must not count as a frame rate change.
     */
    @Test
    fun `test that shouldForceNewCodecForFrameRate returns false for the variation within one nominal rate`() {
        assertThat(shouldForceNewCodec(oldFrameRate = 30.000002f, newFrameRate = 30.003275f))
            .isFalse()
    }

    /**
     * Recordings of one nominal rate carry both the NTSC rate and the integer rate. A queue of
     * twelve short clips reported 30.0 and 29.977861 for the same nominal 30 fps, so the decoder
     * must be reused across them.
     */
    @Test
    fun `test that shouldForceNewCodecForFrameRate returns false for NTSC and integer rates`() {
        assertThat(shouldForceNewCodec(oldFrameRate = 30f, newFrameRate = 29.977861f)).isFalse()
        assertThat(shouldForceNewCodec(oldFrameRate = 29.97f, newFrameRate = 30f)).isFalse()
        assertThat(shouldForceNewCodec(oldFrameRate = 23.976f, newFrameRate = 24f)).isFalse()
        assertThat(shouldForceNewCodec(oldFrameRate = 59.94f, newFrameRate = 60f)).isFalse()
        assertThat(shouldForceNewCodec(oldFrameRate = 119.88f, newFrameRate = 120f)).isFalse()
        assertThat(shouldForceNewCodec(oldFrameRate = 239.76f, newFrameRate = 240f)).isFalse()
    }

    @Test
    fun `test that shouldForceNewCodecForFrameRate switches at the tolerance`() {
        assertThat(shouldForceNewCodec(oldFrameRate = 30f, newFrameRate = 30.15f)).isFalse()
        assertThat(shouldForceNewCodec(oldFrameRate = 30f, newFrameRate = 30.16f)).isTrue()
    }

    @Test
    fun `test that shouldForceNewCodecForFrameRate returns true for film and PAL rates`() {
        assertThat(shouldForceNewCodec(oldFrameRate = 24f, newFrameRate = 25f)).isTrue()
    }

    @Test
    fun `test that shouldForceNewCodecForFrameRate returns true for the slow motion rate`() {
        assertThat(shouldForceNewCodec(oldFrameRate = 30.003275f, newFrameRate = 68.59337f))
            .isTrue()
    }

    /**
     * media3 keeps the codec when the new rate is a multiple of the old one, because the display
     * refresh rate still matches. The decoder defect this works around is not about the display,
     * so a multiple is treated as a change too.
     */
    @Test
    fun `test that shouldForceNewCodecForFrameRate returns true when the new rate is a multiple`() {
        assertThat(shouldForceNewCodec(oldFrameRate = 30f, newFrameRate = 60f)).isTrue()
    }
}

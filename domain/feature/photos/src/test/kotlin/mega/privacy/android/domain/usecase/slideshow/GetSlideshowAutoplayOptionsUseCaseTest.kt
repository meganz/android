package mega.privacy.android.domain.usecase.slideshow

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.slideshow.SlideshowAutoplayOptions
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

class GetSlideshowAutoplayOptionsUseCaseTest {

    private val underTest = GetSlideshowAutoplayOptionsUseCase()

    @ParameterizedTest(name = "autoplay: {0}")
    @MethodSource("cases")
    fun `test that invoke returns the options of the autoplay value`(
        autoplay: String,
        expected: SlideshowAutoplayOptions,
    ) {
        assertThat(underTest(autoplay)).isEqualTo(expected)
    }

    companion object {
        @JvmStatic
        private fun cases() = Stream.of(
            Arguments.of("1", SlideshowAutoplayOptions()),
            Arguments.of("random,pace=10", SlideshowAutoplayOptions()),
            Arguments.of("slow", SlideshowAutoplayOptions(speed = SlideshowSpeed.Slow)),
            Arguments.of("fast", SlideshowAutoplayOptions(speed = SlideshowSpeed.Fast)),
            Arguments.of("slow,normal", SlideshowAutoplayOptions(speed = SlideshowSpeed.Normal)),
            Arguments.of("shuffle", SlideshowAutoplayOptions(order = SlideshowOrder.Shuffle)),
            Arguments.of("newest", SlideshowAutoplayOptions(order = SlideshowOrder.Newest)),
            Arguments.of("newest,oldest", SlideshowAutoplayOptions(order = SlideshowOrder.Oldest)),
            Arguments.of("norepeat", SlideshowAutoplayOptions(isRepeat = false)),
            Arguments.of("playvideo", SlideshowAutoplayOptions(isVideoIncluded = true)),
            Arguments.of("autostart", SlideshowAutoplayOptions(isAutoStart = true)),
            Arguments.of("newest,playvideo", SlideshowAutoplayOptions(
                order = SlideshowOrder.Newest,
                isVideoIncluded = true,
            )),
            Arguments.of("randomstart", SlideshowAutoplayOptions(isRandomStart = true)),
            Arguments.of("NoRepeat,FAST", SlideshowAutoplayOptions(
                speed = SlideshowSpeed.Fast,
                isRepeat = false,
            )),
            Arguments.of("startat=Ab_d-f12", SlideshowAutoplayOptions(startHandle = "Ab_d-f12")),
            Arguments.of("startat=short", SlideshowAutoplayOptions()),
            Arguments.of("fast, shuffle;autostart", SlideshowAutoplayOptions(
                speed = SlideshowSpeed.Fast,
            )),
            Arguments.of(
                "fast,shuffle,norepeat,playvideo,autostart,randomstart,startat=12345678",
                SlideshowAutoplayOptions(
                    speed = SlideshowSpeed.Fast,
                    order = SlideshowOrder.Shuffle,
                    isRepeat = false,
                    isVideoIncluded = true,
                    isAutoStart = true,
                    isRandomStart = true,
                    startHandle = "12345678",
                ),
            ),
        )
    }
}

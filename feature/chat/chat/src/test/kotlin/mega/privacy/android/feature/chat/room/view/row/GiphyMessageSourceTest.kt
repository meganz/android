package mega.privacy.android.feature.chat.room.view.row

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class GiphyMessageSourceTest {

    @Test
    fun `test that calculateGiphyDisplaySize scales down to the max width keeping the aspect ratio`() {
        assertThat(calculateGiphyDisplaySize(width = 480, height = 270)).isEqualTo(256 to 144)
    }

    @Test
    fun `test that calculateGiphyDisplaySize keeps the size when the giphy is narrower than the max width`() {
        assertThat(calculateGiphyDisplaySize(width = 200, height = 100)).isEqualTo(200 to 100)
    }

    @ParameterizedTest(name = "width {0}")
    @ValueSource(ints = [0, -100, Int.MIN_VALUE])
    fun `test that calculateGiphyDisplaySize returns a square when the width is not positive`(
        width: Int,
    ) {
        assertThat(calculateGiphyDisplaySize(width = width, height = 200)).isEqualTo(256 to 256)
    }

    @ParameterizedTest(name = "height {0}")
    @ValueSource(ints = [0, -100, Int.MIN_VALUE])
    fun `test that calculateGiphyDisplaySize returns a square when the height is not positive`(
        height: Int,
    ) {
        assertThat(calculateGiphyDisplaySize(width = 200, height = height)).isEqualTo(256 to 256)
    }

    @Test
    fun `test that calculateGiphyDisplaySize caps the height when the height is huge`() {
        assertThat(calculateGiphyDisplaySize(width = 1, height = Int.MAX_VALUE))
            .isEqualTo(1 to 1024)
        assertThat(calculateGiphyDisplaySize(width = 256, height = Int.MAX_VALUE))
            .isEqualTo(256 to 1024)
    }

    @Test
    fun `test that calculateGiphyDisplaySize keeps a height of at least 1 when the giphy is very wide`() {
        assertThat(calculateGiphyDisplaySize(width = 100_000, height = 1)).isEqualTo(256 to 1)
    }

    @Test
    fun `test that giphyUrlOrNull replaces the giphy scheme with the MEGA giphy endpoint`() {
        assertThat(giphyUrlOrNull("giphy://media/abc/200.webp"))
            .isEqualTo("https://giphy.mega.nz/media/abc/200.webp")
    }

    @Test
    fun `test that giphyUrlOrNull keeps a URL that is already on the MEGA giphy endpoint`() {
        assertThat(giphyUrlOrNull("https://giphy.mega.nz/media/abc/200.webp"))
            .isEqualTo("https://giphy.mega.nz/media/abc/200.webp")
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "http://192.168.1.10:8000/webp.gif",
            "https://evil.example.com/?a=giphy://media/abc.webp",
            "https://giphy.mega.nz.evil.example.com/abc.webp",
            "https://giphy.mega.nz@evil.example.com/abc.webp",
            "https://giphy.mega.nz:8443/abc.webp",
            "http://giphy.mega.nz/media/abc.webp",
            "HTTPS://evil.example.com/giphy.mega.nz/abc.webp",
            " giphy://media/abc.webp",
            "",
        ]
    )
    fun `test that giphyUrlOrNull returns null when the source is not on the MEGA giphy endpoint`(
        src: String,
    ) {
        assertThat(giphyUrlOrNull(src)).isNull()
    }

    @Test
    fun `test that giphyUrlOrNull returns null when the source is null`() {
        assertThat(giphyUrlOrNull(null)).isNull()
    }
}

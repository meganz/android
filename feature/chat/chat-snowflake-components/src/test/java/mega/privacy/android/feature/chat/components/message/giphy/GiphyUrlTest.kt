package mega.privacy.android.feature.chat.components.message.giphy

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GiphyUrlTest {

    @Test
    fun `test that giphyUrl replaces the giphy scheme with the MEGA giphy endpoint`() {
        assertThat(giphyUrl("giphy://media/abc/200.webp"))
            .isEqualTo("https://giphy.mega.nz/media/abc/200.webp")
    }

    @Test
    fun `test that giphyUrl keeps a URL already on the MEGA giphy endpoint`() {
        assertThat(giphyUrl("https://giphy.mega.nz/media/abc/200.webp"))
            .isEqualTo("https://giphy.mega.nz/media/abc/200.webp")
    }

    @Test
    fun `test that giphyUrl returns null when the URL points to another host`() {
        assertThat(giphyUrl("http://192.168.1.10:8000/webp.gif")).isNull()
    }

    @Test
    fun `test that giphyUrl returns null when the giphy scheme is not a prefix`() {
        assertThat(giphyUrl("https://evil.example.com/?a=giphy://media/abc.webp")).isNull()
    }

    @Test
    fun `test that giphyUrl returns null when the host only starts with the MEGA giphy host`() {
        assertThat(giphyUrl("https://giphy.mega.nz.evil.example.com/abc.webp")).isNull()
    }

    @Test
    fun `test that giphyUrl returns null when the MEGA giphy host is not using https`() {
        assertThat(giphyUrl("http://giphy.mega.nz/media/abc.webp")).isNull()
    }

    @Test
    fun `test that giphyUrl returns null when the URL is empty`() {
        assertThat(giphyUrl("")).isNull()
    }

    @Test
    fun `test that giphyUrl returns null when the source is null`() {
        assertThat(giphyUrl(null)).isNull()
    }
}

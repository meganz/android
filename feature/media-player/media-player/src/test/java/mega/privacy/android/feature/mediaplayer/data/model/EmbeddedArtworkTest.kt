package mega.privacy.android.feature.mediaplayer.data.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class EmbeddedArtworkTest {

    @Test
    fun `test that two artworks with equal contents are equal`() {
        val first = EmbeddedArtwork(mediaId = "a", bytes = byteArrayOf(1, 2, 3))
        val second = EmbeddedArtwork(mediaId = "a", bytes = byteArrayOf(1, 2, 3))

        assertThat(first).isEqualTo(second)
        assertThat(first.hashCode()).isEqualTo(second.hashCode())
    }

    @Test
    fun `test that two artworks with different contents are not equal`() {
        val first = EmbeddedArtwork(mediaId = "a", bytes = byteArrayOf(1, 2, 3))
        val second = EmbeddedArtwork(mediaId = "a", bytes = byteArrayOf(4, 5, 6))

        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `test that two artworks of different tracks are not equal`() {
        val bytes = byteArrayOf(1, 2, 3)
        val first = EmbeddedArtwork(mediaId = "a", bytes = bytes)
        val second = EmbeddedArtwork(mediaId = "b", bytes = bytes)

        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `test that an artwork is not equal to null or to another type`() {
        val underTest = EmbeddedArtwork(mediaId = "a", bytes = byteArrayOf(1, 2))

        assertThat(underTest).isNotEqualTo(null)
        assertThat(underTest).isNotEqualTo("a")
    }
}

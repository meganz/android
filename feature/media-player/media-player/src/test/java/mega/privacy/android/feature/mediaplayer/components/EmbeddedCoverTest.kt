package mega.privacy.android.feature.mediaplayer.components

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.mediaplayer.data.model.EmbeddedArtwork
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class EmbeddedCoverTest {

    private val artwork = EmbeddedArtwork(mediaId = "a", bytes = byteArrayOf(1, 2))

    @ParameterizedTest(name = "hasTopImage={0} topSettled={1} topLoaded={2} -> drawn={3}")
    @CsvSource(
        // Nothing above the thumbnail to wait for, so the cover is drawn at once.
        "false, false, false, true",
        // The image above the thumbnail is still being fetched.
        "true,  false, false, false",
        // It failed, so the cover takes its place.
        "true,  true,  false, true",
        // It loaded, so the cover must not replace it. This covers the image the loader did not
        // decode into a bitmap too, which is loaded all the same.
        "true,  true,  true,  false",
    )
    fun `test that the cover is drawn only once the image above the thumbnail will not arrive`(
        hasTopImage: Boolean,
        topSettled: Boolean,
        topLoaded: Boolean,
        drawn: Boolean,
    ) {
        val result = embeddedCoverToDraw(artwork, hasTopImage, topSettled, topLoaded)

        if (drawn) assertThat(result).isSameInstanceAs(artwork) else assertThat(result).isNull()
    }

    /**
     * The same cover must keep its key across a queue rebuild, and a replacement must not be
     * served the previous one.
     */
    @Test
    fun `test that the cache key follows the bytes and not the media id`() {
        val sameCoverNewId = EmbeddedArtwork(mediaId = "b", bytes = byteArrayOf(1, 2))
        val newCoverSameId = EmbeddedArtwork(mediaId = "a", bytes = byteArrayOf(3, 4))

        assertThat(sameCoverNewId.memoryCacheKey()).isEqualTo(artwork.memoryCacheKey())
        assertThat(newCoverSameId.memoryCacheKey()).isNotEqualTo(artwork.memoryCacheKey())
    }
}

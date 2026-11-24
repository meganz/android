package mega.privacy.android.app.fetcher

import com.google.common.truth.Truth.assertThat
import coil3.request.Options
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailUriRequest
import mega.privacy.android.domain.entity.uri.UriPath
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ThumbnailContentUriMapperTest {
    private val underTest = ThumbnailContentUriMapper
    private val options = mock<Options>()

    @Test
    fun `test that map returns the content uri when the request has a content uri`() {
        val uri = "content://com.android.providers.media.documents/document/image%3A42"

        val result = underTest.map(ThumbnailUriRequest(UriPath(uri)), options)

        assertThat(result?.toString()).isEqualTo(uri)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "file:///data/user/0/mega.privacy.android.app/cache/thumbnails/a.jpg",
            "/storage/emulated/0/DCIM/image.jpg",
        ]
    )
    fun `test that map returns null when the request does not have a content uri`(uri: String) {
        val result = underTest.map(ThumbnailUriRequest(UriPath(uri)), options)

        assertThat(result).isNull()
    }
}

package mega.privacy.android.feature.mediaplayer.data.mapper

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MediaCacheKeyMapperTest {

    private lateinit var underTest: MediaCacheKeyMapper

    @BeforeEach
    fun setUp() {
        underTest = MediaCacheKeyMapper()
    }

    @ParameterizedTest(name = "scheme {0}")
    @ValueSource(strings = ["http", "https"])
    fun `test that invoke returns a key when the uri streams the node`(scheme: String) {
        val result = underTest(handle = 123L, uri = uriWith(scheme = scheme))

        assertThat(result).isNotNull()
    }

    @ParameterizedTest(name = "scheme {0}")
    @ValueSource(strings = ["file", "content"])
    fun `test that invoke returns null when the uri is a local file`(scheme: String) {
        val result = underTest(handle = 123L, uri = uriWith(scheme = scheme))

        assertThat(result).isNull()
    }

    @Test
    fun `test that invoke returns null when the uri has no scheme`() {
        val result = underTest(handle = 123L, uri = uriWith(scheme = null))

        assertThat(result).isNull()
    }

    @Test
    fun `test that invoke returns the same key for one handle when the streaming urls differ`() {
        val first = underTest(handle = 123L, uri = uriWith(scheme = "http"))
        val second = underTest(handle = 123L, uri = uriWith(scheme = "http"))

        assertThat(first).isEqualTo(second)
    }

    @Test
    fun `test that invoke returns different keys when the handles differ`() {
        val first = underTest(handle = 123L, uri = uriWith(scheme = "http"))
        val second = underTest(handle = 456L, uri = uriWith(scheme = "http"))

        assertThat(first).isNotEqualTo(second)
    }

    private fun uriWith(scheme: String?): Uri = mock<Uri>().also {
        whenever(it.scheme).thenReturn(scheme)
    }
}

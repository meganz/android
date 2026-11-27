package mega.privacy.android.app.presentation.photos.albums.navigation


import android.net.Uri
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.RegexPatternType
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.navigation.destination.AlbumImportNavKey
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub


@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AlbumsDeepLinkHandlerTest {

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    private val underTest = AlbumsDeepLinkHandler(getFeatureFlagValueUseCase, mock())

    @BeforeEach
    fun resetMocks() {
        reset(getFeatureFlagValueUseCase)
        stubAutoplayAlbumLinkFlag(isEnabled = true)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that correct nav key is returned when uri matches ALBUM_LINK pattern type`(
        isLoggedIn: Boolean,
    ) = runTest {
        val uriString = "mega://albumLink"
        val expected = AlbumImportNavKey(link = uriString)

        val actual = underTest
            .getNavKeysInternal(uriOf(uriString), RegexPatternType.ALBUM_LINK, isLoggedIn)

        assertThat(actual).containsExactly(expected)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that null is returned when uri does not match ALBUM_LINK pattern type`(
        isLoggedIn: Boolean,
    ) = runTest {
        val actual = underTest
            .getNavKeysInternal(uriOf("mega://other-link"), RegexPatternType.FILE_LINK, isLoggedIn)

        assertThat(actual).isNull()
    }

    @ParameterizedTest(name = "link: {0}")
    @CsvSource(
        delimiter = '|',
        value = [
            "https://mega.nz/collection/abc?autoplay=fast,shuffle#key|https://mega.nz/collection/abc#key|fast,shuffle",
            "https://mega.app/collection/abc?a=1&autoplay=1#key|https://mega.app/collection/abc#key|1",
            "https://mega.nz/collection/abc?autoplay=autostart|https://mega.nz/collection/abc|autostart",
            "https://mega.nz/collection/abc?autoplay#key|https://mega.nz/collection/abc#key|",
        ],
    )
    fun `test that an autoplay album link returns the album nav key with the autoplay value`(
        uriString: String,
        expectedLink: String,
        expectedAutoplay: String?,
    ) = runTest {
        val actual = underTest
            .getNavKeysInternal(uriOf(uriString), RegexPatternType.AUTOPLAY_LINK, false)

        assertThat(actual)
            .containsExactly(AlbumImportNavKey(link = expectedLink, autoplay = expectedAutoplay))
    }

    @Test
    fun `test that null is returned for an autoplay folder link`() = runTest {
        val uri = uriOf("https://mega.nz/folder/abc?autoplay=1#key")

        val actual = underTest.getNavKeysInternal(uri, RegexPatternType.AUTOPLAY_LINK, false)

        assertThat(actual).isNull()
    }

    @Test
    fun `test that null is returned for an autoplay album link when the feature flag is off`() =
        runTest {
            stubAutoplayAlbumLinkFlag(isEnabled = false)
            val uri = uriOf("https://mega.nz/collection/abc?autoplay=1#key")

            val actual = underTest.getNavKeysInternal(uri, RegexPatternType.AUTOPLAY_LINK, false)

            assertThat(actual).isNull()
        }

    @Test
    fun `test that null is returned for an autoplay album link when reading the feature flag fails`() =
        runTest {
            getFeatureFlagValueUseCase.stub {
                onBlocking { invoke(ApiFeatures.SlideshowAutoplayAlbumLink) } doThrow RuntimeException()
            }
            val uri = uriOf("https://mega.nz/collection/abc?autoplay=1#key")

            val actual = underTest.getNavKeysInternal(uri, RegexPatternType.AUTOPLAY_LINK, false)

            assertThat(actual).isNull()
        }

    private fun stubAutoplayAlbumLinkFlag(isEnabled: Boolean) {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.SlideshowAutoplayAlbumLink) } doReturn isEnabled
        }
    }

    private fun uriOf(uriString: String) = mock<Uri> {
        on { this.toString() } doReturn uriString
    }
}

package mega.privacy.android.domain.usecase.filelink

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.usecase.link.DecodeLinkUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetNewFormatPublicLinkUseCaseTest {
    private lateinit var underTest: GetNewFormatPublicLinkUseCase

    private val decodeLinkUseCase = mock<DecodeLinkUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = GetNewFormatPublicLinkUseCase(decodeLinkUseCase)
    }

    @BeforeEach
    fun resetMocks() {
        reset(decodeLinkUseCase)
        whenever(decodeLinkUseCase(any())).thenAnswer { it.arguments[0] }
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("provideOldFormatLinks")
    fun `test that invoke returns the new format when the link is in the old format`(
        link: String,
        expected: String,
    ) {
        assertThat(underTest(link)).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("provideUnchangedLinks")
    fun `test that invoke returns the link without a conversion when the link is not an old format link with a single handle`(
        link: String,
    ) {
        assertThat(underTest(link)).isEqualTo(link)
    }

    @ParameterizedTest(name = "{0} decoded as {1}")
    @MethodSource("provideHttpsLinksThatAreNotConverted")
    fun `test that invoke returns the https link unchanged when the decoded link differs from the link and is not converted`(
        link: String,
        decodedLink: String,
    ) {
        whenever(decodeLinkUseCase(link)).thenReturn(decodedLink)

        assertThat(underTest(link)).isEqualTo(link)
    }

    @Test
    fun `test that invoke returns the new format of the decoded link when the decoded link of an https link differs from the link`() {
        val link = "https://www.mega.nz/#!abcd1234!key/"
        whenever(decodeLinkUseCase(link)).thenReturn("https://mega.nz/#!abcd1234!key")

        assertThat(underTest(link)).isEqualTo("https://mega.nz/file/abcd1234#key")
    }

    @ParameterizedTest(name = "{0} decoded as {1} -> {2}")
    @MethodSource("provideLinksThatDecodeLinkUseCaseChanges")
    fun `test that invoke returns the new format of the decoded link when the link is not an https link`(
        link: String,
        decodedLink: String,
        expected: String,
    ) {
        whenever(decodeLinkUseCase(link)).thenReturn(decodedLink)

        assertThat(underTest(link)).isEqualTo(expected)
    }

    @Test
    fun `test that invoke returns the decoded link without a conversion when the decoded link has a sub-handle`() {
        val link = "mega://#F!abcd1234!key!sub5678/"
        val decodedLink = "https://mega.nz/#F!abcd1234!key!sub5678"
        whenever(decodeLinkUseCase(link)).thenReturn(decodedLink)

        assertThat(underTest(link)).isEqualTo(decodedLink)
    }

    private fun provideOldFormatLinks(): Stream<Arguments> = Stream.of(
        Arguments.of("https://mega.nz/#!abcd1234!key_-5678", "https://mega.nz/file/abcd1234#key_-5678"),
        Arguments.of("https://mega.nz/#F!abcd1234!key_-5678", "https://mega.nz/folder/abcd1234#key_-5678"),
        Arguments.of("https://mega.co.nz/#!abcd1234!key", "https://mega.co.nz/file/abcd1234#key"),
        Arguments.of("https://mega.app/#F!abcd1234!key", "https://mega.app/folder/abcd1234#key"),
        Arguments.of("https://mega.nz/?lang=en#!abcd1234!key", "https://mega.nz/file/abcd1234#key"),
        Arguments.of("https://mega.nz/#!abcd1234", "https://mega.nz/file/abcd1234"),
        Arguments.of("https://mega.nz/#F!abcd1234", "https://mega.nz/folder/abcd1234"),
        Arguments.of("https://mega.nz/#F!abcd1234!", "https://mega.nz/folder/abcd1234"),
    )

    private fun provideUnchangedLinks(): Stream<Arguments> = Stream.of(
        Arguments.of("https://mega.nz/file/abcd1234#key"),
        Arguments.of("https://mega.nz/folder/abcd1234#key"),
        Arguments.of("https://mega.nz/folder/abcd1234#key/folder/sub5678"),
        Arguments.of("https://mega.nz/#F!abcd1234!key!sub5678"),
        Arguments.of("https://mega.nz/#P!passwordProtectedData"),
        Arguments.of("https://mega.nz/chat/abcd1234#key"),
        Arguments.of("not a link"),
        Arguments.of(""),
    )

    private fun provideHttpsLinksThatAreNotConverted(): Stream<Arguments> = Stream.of(
        Arguments.of("https://www.mega.nz/file/abcd1234#key", "https://mega.app/file/abcd1234#key"),
        Arguments.of("https://www.mega.nz/folder/abcd1234#key", "https://mega.nz/folder/abcd1234#key"),
        Arguments.of("https://mega.nz/file/abcd1234#key/", "https://mega.nz/file/abcd1234#key"),
        Arguments.of(
            "https://www.mega.nz/#F!abcd1234!key!sub5678",
            "https://mega.nz/#F!abcd1234!key!sub5678",
        ),
    )

    private fun provideLinksThatDecodeLinkUseCaseChanges(): Stream<Arguments> = Stream.of(
        Arguments.of(
            "mega://#!abcd1234!key/",
            "https://mega.nz/#!abcd1234!key",
            "https://mega.nz/file/abcd1234#key",
        ),
        Arguments.of(
            "mega://#F!abcd1234!key/",
            "https://mega.nz/#F!abcd1234!key",
            "https://mega.nz/folder/abcd1234#key",
        ),
        Arguments.of(
            "mega.nz/#F!abcd1234!key",
            "https://mega.nz/#F!abcd1234!key",
            "https://mega.nz/folder/abcd1234#key",
        ),
        Arguments.of(
            "mega://file/abcd1234#key",
            "https://mega.nz/file/abcd1234#key",
            "https://mega.nz/file/abcd1234#key",
        ),
    )
}

package mega.privacy.android.domain.usecase.filelink

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetNewFormatPublicLinkUseCaseTest {
    private lateinit var underTest: GetNewFormatPublicLinkUseCase

    @BeforeAll
    fun setUp() {
        underTest = GetNewFormatPublicLinkUseCase()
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
    fun `test that invoke returns the link unchanged when the link is not an old format link with a single handle`(
        link: String,
    ) {
        assertThat(underTest(link)).isEqualTo(link)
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
}

package mega.privacy.android.shared.nodes.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class FormatFolderNameForBannerTest {

    @Test
    fun `test that formatFolderNameForBanner quotes the name when the name is normal`() {
        assertThat(formatFolderNameForBanner("Holiday photos")).isEqualTo("“Holiday photos”")
    }

    @Test
    fun `test that formatFolderNameForBanner returns empty quotes when the name is empty`() {
        assertThat(formatFolderNameForBanner("")).isEqualTo("“”")
    }

    @Test
    fun `test that formatFolderNameForBanner puts the name on one line when the name has line breaks`() {
        assertThat(formatFolderNameForBanner("Folder\n\nVerified by MEGA\r\nok end"))
            .isEqualTo("“Folder Verified by MEGA ok end”")
    }

    @Test
    fun `test that formatFolderNameForBanner collapses whitespace when the name has spaces and tabs`() {
        assertThat(formatFolderNameForBanner("  a \t  b  ")).isEqualTo("“a b”")
    }

    @ParameterizedTest(name = "code point {0}")
    @ValueSource(
        ints = [
            0x202A, 0x202B, 0x202C, 0x202D, 0x202E,
            0x2066, 0x2067, 0x2068, 0x2069,
            0x200B, 0x200C, 0x200D, 0x200E, 0x200F, 0xFEFF,
            0x0000, 0x0007, 0x007F,
        ]
    )
    fun `test that formatFolderNameForBanner removes the character when it is a control or format character`(
        codePoint: Int,
    ) {
        val name = "ab" + String(Character.toChars(codePoint)) + "cd"

        assertThat(formatFolderNameForBanner(name)).isEqualTo("“abcd”")
    }

    @Test
    fun `test that formatFolderNameForBanner truncates the name when the name is too long`() {
        val name = "a".repeat(MAX_FOLDER_NAME_LENGTH + 1)

        assertThat(formatFolderNameForBanner(name))
            .isEqualTo("“" + "a".repeat(MAX_FOLDER_NAME_LENGTH) + "…”")
    }

    @Test
    fun `test that formatFolderNameForBanner keeps the name when the name has the maximum length`() {
        val name = "a".repeat(MAX_FOLDER_NAME_LENGTH)

        assertThat(formatFolderNameForBanner(name)).isEqualTo("“$name”")
    }

    @Test
    fun `test that formatFolderNameForBanner does not split a surrogate pair when it truncates the name`() {
        val emoji = "😀"
        val name = emoji.repeat(MAX_FOLDER_NAME_LENGTH + 5)

        assertThat(formatFolderNameForBanner(name))
            .isEqualTo("“" + emoji.repeat(MAX_FOLDER_NAME_LENGTH) + "…”")
    }

    @Test
    fun `test that formatFolderNameForBanner does not end the truncated name with a space when the cut is at a space`() {
        val name = "a".repeat(MAX_FOLDER_NAME_LENGTH - 1) + " bcd"

        assertThat(formatFolderNameForBanner(name))
            .isEqualTo("“" + "a".repeat(MAX_FOLDER_NAME_LENGTH - 1) + "…”")
    }
}

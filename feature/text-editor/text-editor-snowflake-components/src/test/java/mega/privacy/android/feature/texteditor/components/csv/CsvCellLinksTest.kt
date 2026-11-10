package mega.privacy.android.feature.texteditor.components.csv

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvCellLinksTest {

    @Test
    fun `test that findCellLinks finds web addresses with and without a scheme`() {
        val text = "see http://a.com and https://mega.io/help?x=1#top or mega.io"

        assertThat(findCellLinks(text)).containsExactly(
            CellLink(4, 16, "http://a.com"),
            CellLink(21, 49, "https://mega.io/help?x=1#top"),
            CellLink(53, 60, "https://mega.io"),
        ).inOrder()
    }

    @Test
    fun `test that findCellLinks finds an email address as one mailto link`() {
        assertThat(findCellLinks("mail support@mega.io now")).containsExactly(
            CellLink(5, 20, "mailto:support@mega.io"),
        )
    }

    @Test
    fun `test that findCellLinks finds web and email links in one value in order`() {
        assertThat(findCellLinks("a@b.com, www.mega.io").map { it.url })
            .containsExactly("mailto:a@b.com", "https://www.mega.io")
            .inOrder()
    }

    @Test
    fun `test that findCellLinks leaves out punctuation that ends the sentence`() {
        assertThat(findCellLinks("go to https://mega.io/help.").single().url)
            .isEqualTo("https://mega.io/help")
        assertThat(findCellLinks("(https://mega.io)").single().url).isEqualTo("https://mega.io")
    }

    @Test
    fun `test that findCellLinks keeps a closing parenthesis that the address opens`() {
        assertThat(findCellLinks("https://en.wikipedia.org/wiki/CSV_(file_format)").single().url)
            .isEqualTo("https://en.wikipedia.org/wiki/CSV_(file_format)")
    }

    @Test
    fun `test that findCellLinks finds no link in text without an address`() {
        assertThat(findCellLinks("Alice, 10.5")).isEmpty()
        assertThat(findCellLinks("report.csv")).isEmpty()
        assertThat(findCellLinks("no dots here")).isEmpty()
    }
}

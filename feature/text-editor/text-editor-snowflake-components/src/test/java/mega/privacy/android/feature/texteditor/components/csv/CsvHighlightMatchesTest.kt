package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvHighlightMatchesTest {

    private val style = SpanStyle(background = Color.Yellow)

    @Test
    fun `test that highlightMatches styles every occurrence ignoring case`() {
        val result = highlightMatches("Anna and ANNE", "an", style)

        assertThat(result?.text).isEqualTo("Anna and ANNE")
        assertThat(result?.spanStyles?.map { it.start until it.end })
            .containsExactly(0 until 2, 5 until 7, 9 until 11)
            .inOrder()
        assertThat(result?.spanStyles?.map { it.item }?.distinct()).containsExactly(style)
    }

    @Test
    fun `test that highlightMatches does not overlap occurrences`() {
        assertThat(highlightMatches("aaaa", "aa", style)?.spanStyles?.map { it.start until it.end })
            .containsExactly(0 until 2, 2 until 4)
            .inOrder()
    }

    @Test
    fun `test that highlightMatches returns null when the text does not contain the query`() {
        assertThat(highlightMatches("Paris", "zz", style)).isNull()
    }

    @Test
    fun `test that highlightMatches returns null when the query is shorter than the minimum length`() {
        assertThat(highlightMatches("aaa", "a", style)).isNull()
        assertThat(highlightMatches("aaa", "", style)).isNull()
    }

    @Test
    fun `test that matchSnippet keeps the text when the match fits`() {
        assertThat(matchSnippet("a long value with key", "key") { true })
            .isEqualTo("a long value with key")
    }

    @Test
    fun `test that matchSnippet starts shortly before the match when the match does not fit`() {
        var measured: String? = null

        val result = matchSnippet("0123456789abcdefKEY rest", "key") { measured = it; false }

        assertThat(measured).isEqualTo("0123456789abcdefKEY")
        assertThat(result).isEqualTo("…89abcdefKEY rest")
    }

    @Test
    fun `test that matchSnippet keeps the text when a match that does not fit is near the start`() {
        assertThat(matchSnippet("abKEY", "key") { false }).isEqualTo("abKEY")
    }

    @Test
    fun `test that matchSnippet starts at the line of a match after a line break`() {
        assertThat(matchSnippet("first\nsecond key", "key") { true }).isEqualTo("…second key")
        assertThat(matchSnippet("first\r\nkey", "key") { true }).isEqualTo("…key")
    }

    @Test
    fun `test that matchSnippet keeps the text when it does not contain the query`() {
        assertThat(matchSnippet("first\nsecond", "zz") { false }).isEqualTo("first\nsecond")
        assertThat(matchSnippet("first\nsecond", "s") { false }).isEqualTo("first\nsecond")
    }
}

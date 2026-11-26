package mega.privacy.android.shared.original.core.ui.controls.chat.messages

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MessageTextFormattedTextTest {

    @Test
    fun `test that toFormattedText annotates each copy of a link when the link appears more than once`() {
        val text = "see www.mega.io and again www.mega.io"
            .toFormattedText(listOf("www.mega.io", "www.mega.io"))

        assertThat(text.text).isEqualTo("see www.mega.io and again www.mega.io")
        assertThat(text.linkAnnotationRanges()).containsExactly(
            (4 until 15) to "www.mega.io",
            (26 until 37) to "www.mega.io",
        ).inOrder()
    }

    @Test
    fun `test that toFormattedText keeps the format tags in a link when the link contains them`() {
        val link = "https://mega.nz/folder/OigXyLAQ#ECcPD_-F01ul_KPfW6sw4A"

        val text = "Open $link now".toFormattedText(listOf(link))

        assertThat(text.text).isEqualTo("Open $link now")
        assertThat(text.linkAnnotationRanges().map { it.second }).containsExactly(link)
        assertThat(text.spanStyles.map { it.item.fontStyle }).doesNotContain(FontStyle.Italic)
    }

    @Test
    fun `test that toFormattedText applies italic to the link when the tags around the link close after it`() {
        val link = "www.mega.io/a_b"

        val text = "_see $link now_".toFormattedText(listOf(link))

        assertThat(text.text).isEqualTo("see $link now")
        assertThat(text.linkAnnotationRanges().map { it.second }).containsExactly(link)
        val linkStart = text.text.indexOf(link)
        assertThat(
            text.spanStyles.filter { linkStart in it.start until it.end }
                .map { it.item.fontStyle }
        ).contains(FontStyle.Italic)
    }

    private fun AnnotatedString.linkAnnotationRanges() =
        getStringAnnotations(URL_ANNOTATION_TAG, 0, length).map { (it.start until it.end) to it.item }
}

private const val URL_ANNOTATION_TAG = "URL"

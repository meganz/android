package mega.privacy.android.feature.chat.components.message.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertTimeoutPreemptively
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.Duration
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MessageTextFormatterTest {

    @ParameterizedTest(name = " if input text is {0} and links is {1}: {2} ")
    @MethodSource("provideFormatTextArguments")
    fun `test that toFormattedText removes the format tags when the input contains them`(
        inputText: String,
        links: List<String>,
        expectedText: String,
    ) {
        assertThat(inputText.toFormattedText(links).text).isEqualTo(expectedText)
    }

    @ParameterizedTest(name = " if the message repeats {0}")
    @ValueSource(strings = ["`a *b` c* ", "*a _b_ c* "])
    fun `test that toFormattedText completes in time when the message has many overlapping or nested formats`(
        formattedPart: String,
    ) {
        val message = formattedPart.repeat(MANY_FORMATS_REPEAT_COUNT)

        assertTimeoutPreemptively(MANY_FORMATS_TIMEOUT) { message.toFormattedText() }
    }

    @Test
    fun `test that toFormattedText applies bold when the text is wrapped in asterisks`() {
        val style = "*bold*".toFormattedText().spanStyles.single().item

        assertThat(style.fontWeight).isEqualTo(FontWeight.Bold)
    }

    @Test
    fun `test that toFormattedText applies italic when the text is wrapped in underscores`() {
        val style = "_italic_".toFormattedText().spanStyles.single().item

        assertThat(style.fontStyle).isEqualTo(FontStyle.Italic)
    }

    @Test
    fun `test that toFormattedText applies line through when the text is wrapped in tildes`() {
        val style = "~strike~".toFormattedText().spanStyles.single().item

        assertThat(style.textDecoration).isEqualTo(TextDecoration.LineThrough)
    }

    @Test
    fun `test that toFormattedText applies monospace when the text is wrapped in a backtick`() {
        val style = "`quote`".toFormattedText().spanStyles.single().item

        assertThat(style.fontFamily).isEqualTo(messageMonospaceFontFamily)
    }

    @Test
    fun `test that toFormattedText applies monospace when the text is wrapped in three backticks`() {
        val style = "```multi\nquote```".toFormattedText().spanStyles.single().item

        assertThat(style.fontFamily).isEqualTo(messageMonospaceFontFamily)
    }

    @Test
    fun `test that toFormattedText combines styles when the tags are nested`() {
        val style = "*_~all~_*".toFormattedText().spanStyles.single().item

        assertThat(style.fontWeight).isEqualTo(FontWeight.Bold)
        assertThat(style.fontStyle).isEqualTo(FontStyle.Italic)
        assertThat(style.textDecoration).isEqualTo(TextDecoration.LineThrough)
    }

    @Test
    fun `test that toFormattedText underlines and annotates the link when links contain it`() {
        val text = "Go to www.mega.io now".toFormattedText(listOf("www.mega.io"))

        assertThat(text.spanStyles.single().item.textDecoration)
            .isEqualTo(TextDecoration.Underline)
        assertThat(text.getStringAnnotations(MESSAGE_TEXT_URL_TAG, 0, text.length).single().item)
            .isEqualTo("www.mega.io")
    }

    @Test
    fun `test that toFormattedText applies bold and annotates the link when a bold tag wraps it`() {
        val text = "*www.mega.io*".toFormattedText(listOf("www.mega.io"))

        assertThat(text.spanStyles.single().item.fontWeight).isEqualTo(FontWeight.Bold)
        assertThat(text.getStringAnnotations(MESSAGE_TEXT_URL_TAG, 0, text.length).single().item)
            .isEqualTo("www.mega.io")
    }

    @Test
    fun `test that toFormattedText keeps the text order when a format follows a link`() {
        val text = "www.mega.io *bold*".toFormattedText(listOf("www.mega.io"))

        assertThat(text.text).isEqualTo("www.mega.io bold")
        assertThat(text.styleAt(0, 11).textDecoration).isEqualTo(TextDecoration.Underline)
        assertThat(text.styleAt(12, 16).fontWeight).isEqualTo(FontWeight.Bold)
        assertThat(text.linkAnnotations()).containsExactly("www.mega.io")
    }

    @Test
    fun `test that toFormattedText keeps the text order when a link follows a format`() {
        val text = "*bold* www.mega.io".toFormattedText(listOf("www.mega.io"))

        assertThat(text.text).isEqualTo("bold www.mega.io")
        assertThat(text.styleAt(0, 4).fontWeight).isEqualTo(FontWeight.Bold)
        assertThat(text.styleAt(5, 16).textDecoration).isEqualTo(TextDecoration.Underline)
        assertThat(text.linkAnnotations()).containsExactly("www.mega.io")
    }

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
    fun `test that toFormattedText annotates the other links when one link appears more than once`() {
        val text = "www.mega.io www.example.com www.mega.io"
            .toFormattedText(listOf("www.mega.io", "www.example.com", "www.mega.io"))

        assertThat(text.linkAnnotations())
            .containsExactly("www.mega.io", "www.example.com", "www.mega.io").inOrder()
    }

    @Test
    fun `test that toFormattedText keeps the format tags in a link when the link contains them`() {
        val link = "https://mega.nz/folder/OigXyLAQ#ECcPD_-F01ul_KPfW6sw4A"

        val text = "Open $link now".toFormattedText(listOf(link))

        assertThat(text.text).isEqualTo("Open $link now")
        assertThat(text.linkAnnotations()).containsExactly(link)
        assertThat(text.spanStyles.map { it.item.fontStyle }).doesNotContain(FontStyle.Italic)
    }

    @Test
    fun `test that toFormattedText applies italic to the link when the tags around the link close after it`() {
        val link = "www.mega.io/a_b"

        val text = "_see $link now_".toFormattedText(listOf(link))

        assertThat(text.text).isEqualTo("see $link now")
        assertThat(text.linkAnnotations()).containsExactly(link)
        assertThat(text.mergedStyleAt(text.text.indexOf(link)).fontStyle)
            .isEqualTo(FontStyle.Italic)
    }

    @Test
    fun `test that toFormattedText applies bold and annotates the link when a bold tag wraps it and other formats follow`() {
        val text = "*www.mega.io* _italic_ ~strike~".toFormattedText(listOf("www.mega.io"))

        assertThat(text.text).isEqualTo("www.mega.io italic strike")
        with(text.styleAt(0, 11)) {
            assertThat(fontWeight).isEqualTo(FontWeight.Bold)
            assertThat(textDecoration).isEqualTo(TextDecoration.Underline)
        }
        assertThat(text.styleAt(12, 18).fontStyle).isEqualTo(FontStyle.Italic)
        assertThat(text.styleAt(19, 25).textDecoration).isEqualTo(TextDecoration.LineThrough)
        assertThat(text.linkAnnotations()).containsExactly("www.mega.io")
    }

    @Test
    fun `test that toFormattedText applies bold and annotates both links when a bold tag wraps one link and another link follows`() {
        val text = "*www.mega.io* www.mega.nz"
            .toFormattedText(listOf("www.mega.io", "www.mega.nz"))

        assertThat(text.text).isEqualTo("www.mega.io www.mega.nz")
        with(text.styleAt(0, 11)) {
            assertThat(fontWeight).isEqualTo(FontWeight.Bold)
            assertThat(textDecoration).isEqualTo(TextDecoration.Underline)
        }
        assertThat(text.styleAt(12, 23).textDecoration).isEqualTo(TextDecoration.Underline)
        assertThat(text.linkAnnotations()).containsExactly("www.mega.io", "www.mega.nz").inOrder()
    }

    @Test
    fun `test that toFormattedText combines the nested styles with the link when nested tags wrap it after a format`() {
        val text = "*bold* _`*www.mega.io*`_".toFormattedText(listOf("www.mega.io"))

        assertThat(text.text).isEqualTo("bold www.mega.io")
        assertThat(text.styleAt(0, 4).fontWeight).isEqualTo(FontWeight.Bold)
        with(text.styleAt(5, 16)) {
            assertThat(fontStyle).isEqualTo(FontStyle.Italic)
            assertThat(fontWeight).isEqualTo(FontWeight.Bold)
            assertThat(fontFamily).isEqualTo(messageMonospaceFontFamily)
            assertThat(textDecoration).isEqualTo(TextDecoration.Underline)
        }
        assertThat(text.linkAnnotations()).containsExactly("www.mega.io")
    }

    @Test
    fun `test that toFormattedText keeps the text order when nested tags follow a link`() {
        val text = "www.mega.io _*bold italic*_".toFormattedText(listOf("www.mega.io"))

        assertThat(text.text).isEqualTo("www.mega.io bold italic")
        assertThat(text.styleAt(0, 11).textDecoration).isEqualTo(TextDecoration.Underline)
        with(text.styleAt(12, 23)) {
            assertThat(fontStyle).isEqualTo(FontStyle.Italic)
            assertThat(fontWeight).isEqualTo(FontWeight.Bold)
        }
        assertThat(text.linkAnnotations()).containsExactly("www.mega.io")
    }

    @Test
    fun `test that toFormattedText keeps the bold sentence around the link when the link is inside a longer bold sentence and a format follows`() {
        val text = "*Go to www.mega.io now* _italic_".toFormattedText(listOf("www.mega.io"))

        assertThat(text.text).isEqualTo("Go to www.mega.io now italic")
        assertThat(text.styleAt(0, 6).fontWeight).isEqualTo(FontWeight.Bold)
        with(text.styleAt(6, 17)) {
            assertThat(fontWeight).isEqualTo(FontWeight.Bold)
            assertThat(textDecoration).isEqualTo(TextDecoration.Underline)
        }
        assertThat(text.styleAt(17, 21).fontWeight).isEqualTo(FontWeight.Bold)
        assertThat(text.styleAt(22, 28).fontStyle).isEqualTo(FontStyle.Italic)
        assertThat(text.linkAnnotationRanges()).containsExactly(6 until 17 to "www.mega.io")
    }

    @Test
    fun `test that toFormattedText removes the closing tags of the parent when nested tags wrap only the link and a format follows`() {
        val text = "_`*www.mega.io*`_ *bold*".toFormattedText(listOf("www.mega.io"))

        assertThat(text.text).isEqualTo("www.mega.io bold")
        with(text.styleAt(0, 11)) {
            assertThat(fontStyle).isEqualTo(FontStyle.Italic)
            assertThat(fontWeight).isEqualTo(FontWeight.Bold)
            assertThat(fontFamily).isEqualTo(messageMonospaceFontFamily)
            assertThat(textDecoration).isEqualTo(TextDecoration.Underline)
        }
        assertThat(text.styleAt(12, 16).fontWeight).isEqualTo(FontWeight.Bold)
        assertThat(text.linkAnnotationRanges()).containsExactly(0 until 11 to "www.mega.io")
    }

    @ParameterizedTest(name = " if input text is {0}: {1} ")
    @MethodSource("provideLinkInsideFormattedSentenceArguments")
    fun `test that toFormattedText applies the parent styles to the full sentence when the link is inside a longer formatted sentence`(
        inputText: String,
        expectedText: String,
        sentence: String,
        expectedStyle: SpanStyle,
    ) {
        val text = inputText.toFormattedText(listOf(LINK))
        val sentenceStart = expectedText.indexOf(sentence)
        val sentenceRange = sentenceStart until sentenceStart + sentence.length
        val linkStart = expectedText.indexOf(LINK)
        val linkRange = linkStart until linkStart + LINK.length

        assertThat(text.text).isEqualTo(expectedText)
        expectedText.indices.forEach { index ->
            val style = text.mergedStyleAt(index)
            val expectedAtIndex = if (index in sentenceRange) expectedStyle else SpanStyle()
            assertThat(style.fontWeight).isEqualTo(expectedAtIndex.fontWeight)
            assertThat(style.fontStyle).isEqualTo(expectedAtIndex.fontStyle)
            assertThat(style.fontFamily).isEqualTo(expectedAtIndex.fontFamily)
            if (index in linkRange) {
                assertThat(style.textDecoration).isEqualTo(
                    expectedAtIndex.textDecoration ?: TextDecoration.Underline
                )
            } else {
                assertThat(style.textDecoration).isEqualTo(expectedAtIndex.textDecoration)
            }
        }
        val annotation = text.getStringAnnotations(MESSAGE_TEXT_URL_TAG, 0, text.length).single()
        assertThat(annotation.item).isEqualTo(LINK)
        assertThat(annotation.start until annotation.end).isEqualTo(linkRange)
    }

    @ParameterizedTest(name = " if input text is {0} ")
    @MethodSource("provideLinkInsideFormattedSentenceInputs")
    fun `test that toFormattedText does not throw when the link is inside a longer formatted sentence`(
        inputText: String,
    ) {
        assertDoesNotThrow { inputText.toFormattedText(listOf(LINK)) }
    }

    @ParameterizedTest(name = " if input text is {0} and links is {1}: {2} ")
    @MethodSource("provideLinkAndFormatArguments")
    fun `test that toFormattedText shows each part once in order when the message mixes links and formats`(
        inputText: String,
        links: List<String>,
        expectedText: String,
    ) {
        assertThat(inputText.toFormattedText(links).text).isEqualTo(expectedText)
    }

    @ParameterizedTest(name = " if input text is {0} and links is {1} ")
    @MethodSource("provideLinkAndFormatArguments")
    fun `test that toFormattedText adds a link annotation for each link when the message mixes links and formats`(
        inputText: String,
        links: List<String>,
    ) {
        val text = inputText.toFormattedText(links)
        val linkAnnotations = text.getStringAnnotations(MESSAGE_TEXT_URL_TAG, 0, text.length)
            .map { text.text.substring(it.start, it.end) to it.item }

        assertThat(linkAnnotations).containsExactlyElementsIn(links.map { it to it }).inOrder()
    }

    @Test
    fun `test that toFormattedText shows the tags as typed when two formats start at the same position without other formats`() {
        assertThat("_~text_~".toFormattedText().text).isEqualTo("_~text_~")
        assertThat("_*bold* text_".toFormattedText().text).isEqualTo("_*bold* text_")
    }

    @Test
    fun `test that toFormattedText applies no style when the text has no tags`() {
        assertThat("plain".toFormattedText().spanStyles).isEmpty()
    }

    @ParameterizedTest(name = " if input text is {0} and link is {1} ")
    @MethodSource("provideLinkWithoutTextInputs")
    fun `test that toFormattedText does not throw when a link has no text other than format tags`(
        inputText: String,
        link: String,
    ) {
        assertDoesNotThrow { inputText.toFormattedText(listOf(link)) }
    }

    @ParameterizedTest(name = " if input text is {0} and link is {1} ")
    @MethodSource("provideLinkWithoutTextInputs")
    fun `test that toFormattedText adds no link annotation when a link has no text other than format tags`(
        inputText: String,
        link: String,
    ) {
        assertThat(inputText.toFormattedText(listOf(link)).linkAnnotations()).isEmpty()
    }

    @ParameterizedTest(name = " if input text is {0} and link is {1}: {2} ")
    @MethodSource("provideLinkWithoutTextArguments")
    fun `test that toFormattedText does not change the text when a link has no text other than format tags`(
        inputText: String,
        link: String,
        expectedText: String,
    ) {
        assertThat(inputText.toFormattedText(listOf(link)).text).isEqualTo(expectedText)
    }

    private fun AnnotatedString.styleAt(start: Int, end: Int): SpanStyle =
        spanStyles.single { it.start == start && it.end == end }.item

    private fun AnnotatedString.mergedStyleAt(index: Int): SpanStyle =
        spanStyles.filter { index in it.start until it.end }
            .fold(SpanStyle()) { style, range -> style.merge(range.item) }

    private fun AnnotatedString.linkAnnotationRanges() =
        getStringAnnotations(MESSAGE_TEXT_URL_TAG, 0, length).map { (it.start until it.end) to it.item }

    private fun AnnotatedString.linkAnnotations() =
        getStringAnnotations(MESSAGE_TEXT_URL_TAG, 0, length).map { it.item }

    private fun provideLinkWithoutTextInputs() = provideLinkWithoutTextArguments().map {
        Arguments.of(it.get()[0], it.get()[1])
    }

    private fun provideLinkWithoutTextArguments() = Stream.of(
        Arguments.of("plain text", "", "plain text"),
        Arguments.of("plain text", "***", "plain text"),
        Arguments.of("plain text", "*_~`", "plain text"),
        Arguments.of("Hello *bold* world", "", "Hello bold world"),
        Arguments.of("Hello *bold* world", "***", "Hello bold world"),
        Arguments.of("Hello *bold* world", "*_~`", "Hello bold world"),
    )

    private fun provideLinkInsideFormattedSentenceArguments() = Stream.of(
        Arguments.of(
            "Hi *www.mega.io is new* there",
            "Hi www.mega.io is new there",
            "www.mega.io is new",
            SpanStyle(fontWeight = FontWeight.Bold),
        ),
        Arguments.of(
            "Hi *Go to www.mega.io now* there",
            "Hi Go to www.mega.io now there",
            "Go to www.mega.io now",
            SpanStyle(fontWeight = FontWeight.Bold),
        ),
        Arguments.of(
            "Hi *Go to www.mega.io* there",
            "Hi Go to www.mega.io there",
            "Go to www.mega.io",
            SpanStyle(fontWeight = FontWeight.Bold),
        ),
        Arguments.of(
            "Hi _*Go to www.mega.io now*_ there",
            "Hi Go to www.mega.io now there",
            "Go to www.mega.io now",
            SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
        ),
        Arguments.of(
            "Hi ~_*Go to www.mega.io now*_~ there",
            "Hi Go to www.mega.io now there",
            "Go to www.mega.io now",
            SpanStyle(
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                textDecoration = TextDecoration.LineThrough,
            ),
        ),
        Arguments.of(
            "Hi _*www.mega.io*_ there",
            "Hi www.mega.io there",
            "www.mega.io",
            SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
        ),
        Arguments.of(
            "Hi ~_*www.mega.io*_~ there",
            "Hi www.mega.io there",
            "www.mega.io",
            SpanStyle(
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                textDecoration = TextDecoration.LineThrough,
            ),
        ),
    )

    private fun provideLinkInsideFormattedSentenceInputs() = Stream.of(
        "*Go to www.mega.io now* _italic_",
        "_`*www.mega.io*`_ *bold*",
        "Hi *www.mega.io is new* there",
        "Hi *Go to www.mega.io now* there",
        "Hi *Go to www.mega.io* there",
        "Hi _*Go to www.mega.io now*_ there",
        "Hi ~_*Go to www.mega.io now*_~ there",
        "Hi _*www.mega.io*_ there",
        "Hi ~_*www.mega.io*_~ there",
        "```Go to www.mega.io now```",
    )

    private fun provideLinkAndFormatArguments() = Stream.of(
        Arguments.of(
            "www.mega.io *bold*",
            listOf("www.mega.io"),
            "www.mega.io bold"
        ),
        Arguments.of(
            "www.mega.io *bold* text",
            listOf("www.mega.io"),
            "www.mega.io bold text"
        ),
        Arguments.of(
            "www.mega.io _italic_ and ~strike~",
            listOf("www.mega.io"),
            "www.mega.io italic and strike"
        ),
        Arguments.of(
            "*bold* www.mega.io",
            listOf("www.mega.io"),
            "bold www.mega.io"
        ),
        Arguments.of(
            "*bold* www.mega.io _italic_",
            listOf("www.mega.io"),
            "bold www.mega.io italic"
        ),
        Arguments.of(
            "*www.mega.io*",
            listOf("www.mega.io"),
            "www.mega.io"
        ),
        Arguments.of(
            "*www.mega.io* and _italic_ and ~strike~",
            listOf("www.mega.io"),
            "www.mega.io and italic and strike"
        ),
        Arguments.of(
            "_italic_ and *www.mega.io* and ~strike~",
            listOf("www.mega.io"),
            "italic and www.mega.io and strike"
        ),
        Arguments.of(
            "*www.mega.io* www.example.com",
            listOf("www.mega.io", "www.example.com"),
            "www.mega.io www.example.com"
        ),
        Arguments.of(
            "www.mega.io *bold _italic_ text*",
            listOf("www.mega.io"),
            "www.mega.io bold italic text"
        ),
        Arguments.of(
            "www.mega.io *a _b_ c* *d _e_ f*",
            listOf("www.mega.io"),
            "www.mega.io a b c d e f"
        ),
        Arguments.of(
            "www.example.com *www.mega.io* _italic_",
            listOf("www.example.com", "www.mega.io"),
            "www.example.com www.mega.io italic"
        ),
        Arguments.of(
            "_`*www.mega.io*`_ *bold*",
            listOf("www.mega.io"),
            "www.mega.io bold"
        ),
        Arguments.of(
            "*Go to www.mega.io now* _italic_",
            listOf("www.mega.io"),
            "Go to www.mega.io now italic"
        ),
        Arguments.of(
            "*www.mega.io is the site* text",
            listOf("www.mega.io"),
            "www.mega.io is the site text"
        ),
        Arguments.of(
            "*Go to www.mega.io now* text",
            listOf("www.mega.io"),
            "Go to www.mega.io now text"
        ),
        Arguments.of(
            "*Go to www.mega.io* text",
            listOf("www.mega.io"),
            "Go to www.mega.io text"
        ),
        Arguments.of(
            "_`*Go to www.mega.io now*`_ *bold*",
            listOf("www.mega.io"),
            "Go to www.mega.io now bold"
        ),
        Arguments.of(
            "```Go to www.mega.io now``` text",
            listOf("www.mega.io"),
            "Go to www.mega.io now text"
        ),
        Arguments.of(
            "*Go _www.mega.io_ now* text",
            listOf("www.mega.io"),
            "Go www.mega.io now text"
        ),
        Arguments.of(
            "*www.mega.io* _www.example.com_ *a _b_ c*",
            listOf("www.mega.io", "www.example.com"),
            "www.mega.io www.example.com a b c"
        ),
        Arguments.of(
            "*a www.mega.io b www.example.com c* _italic_",
            listOf("www.mega.io", "www.example.com"),
            "a www.mega.io b www.example.com c italic"
        )
    )

    private fun provideFormatTextArguments() = Stream.of(
        Arguments.of(
            "Text without format",
            emptyList<String>(),
            "Text without format"
        ),
        Arguments.of(
            "*Text with bold format*",
            emptyList<String>(),
            "Text with bold format"
        ),
        Arguments.of(
            "* Text with bold format*",
            emptyList<String>(),
            " Text with bold format"
        ),
        Arguments.of(
            "* Text with bold format *",
            emptyList<String>(),
            " Text with bold format "
        ),
        Arguments.of(
            "*Text with bold format *",
            emptyList<String>(),
            "Text with bold format "
        ),
        Arguments.of(
            "*\nText with bold format*",
            emptyList<String>(),
            "*\nText with bold format*",
        ),
        Arguments.of(
            "*\nText with bold format\n*",
            emptyList<String>(),
            "*\nText with bold format\n*",
        ),
        Arguments.of(
            "*Text with bold format\n*",
            emptyList<String>(),
            "*Text with bold format\n*",
        ),
        Arguments.of(
            "*Text with bold format* new bold*",
            emptyList<String>(),
            "Text with bold format new bold*"
        ),
        Arguments.of(
            "*Text with bold format* no format *new bold*",
            emptyList<String>(),
            "Text with bold format no format new bold",
        ),
        Arguments.of(
            "*Text with bold format* no format _new italic_",
            emptyList<String>(),
            "Text with bold format no format new italic",
        ),
        Arguments.of(
            "_Text with italic format_",
            emptyList<String>(),
            "Text with italic format"
        ),
        Arguments.of(
            "_ Text with italic format_",
            emptyList<String>(),
            " Text with italic format"
        ),
        Arguments.of(
            "_ Text with italic format _",
            emptyList<String>(),
            " Text with italic format "
        ),
        Arguments.of(
            "_Text with italic format _",
            emptyList<String>(),
            "Text with italic format "
        ),
        Arguments.of(
            "_\nText with italic format_",
            emptyList<String>(),
            "_\nText with italic format_"
        ),
        Arguments.of(
            "_\nText with italic format\n_",
            emptyList<String>(),
            "_\nText with italic format\n_",
        ),
        Arguments.of(
            "_Text with italic format\n_",
            emptyList<String>(),
            "_Text with italic format\n_"
        ),
        Arguments.of(
            "_Text with italic format_ new italic_",
            emptyList<String>(),
            "Text with italic format new italic_"
        ),
        Arguments.of(
            "_Text with italic format_ no format _new italic_",
            emptyList<String>(),
            "Text with italic format no format new italic"
        ),
        Arguments.of(
            "_Text with italic format_ no format ~new strikethrough~",
            emptyList<String>(),
            "Text with italic format no format new strikethrough"
        ),
        Arguments.of(
            "~Text with strikethrough format~",
            emptyList<String>(),
            "Text with strikethrough format"
        ),
        Arguments.of(
            "~ Text with strikethrough format~",
            emptyList<String>(),
            " Text with strikethrough format"
        ),
        Arguments.of(
            "~ Text with strikethrough format ~",
            emptyList<String>(),
            " Text with strikethrough format "
        ),
        Arguments.of(
            "~Text with strikethrough format ~",
            emptyList<String>(),
            "Text with strikethrough format "
        ),
        Arguments.of(
            "~\nText with italic format~",
            emptyList<String>(),
            "~\nText with italic format~"
        ),
        Arguments.of(
            "~\nText with italic format\n~",
            emptyList<String>(),
            "~\nText with italic format\n~",
        ),
        Arguments.of(
            "~Text with italic format\n~",
            emptyList<String>(),
            "~Text with italic format\n~"
        ),
        Arguments.of(
            "~Text with strikethrough format~ new strikethrough~",
            emptyList<String>(),
            "Text with strikethrough format new strikethrough~"
        ),
        Arguments.of(
            "~Text with strikethrough format~ no format ~new strikethrough~",
            emptyList<String>(),
            "Text with strikethrough format no format new strikethrough"
        ),
        Arguments.of(
            "~Text with strikethrough format~ no format `new quote`",
            emptyList<String>(),
            "Text with strikethrough format no format new quote"
        ),
        Arguments.of(
            "~Text with strikethrough format~",
            emptyList<String>(),
            "Text with strikethrough format"
        ),
        Arguments.of(
            "`Text with quote format`",
            emptyList<String>(),
            "Text with quote format"
        ),
        Arguments.of(
            "` Text with quote format`",
            emptyList<String>(),
            " Text with quote format"
        ),
        Arguments.of(
            "` Text with quote format `",
            emptyList<String>(),
            " Text with quote format "
        ),
        Arguments.of(
            "` Text with quote format`",
            emptyList<String>(),
            " Text with quote format"
        ),
        Arguments.of(
            "`\nText with italic format`",
            emptyList<String>(),
            "`\nText with italic format`"
        ),
        Arguments.of(
            "`\nText with italic format\n`",
            emptyList<String>(),
            "`\nText with italic format\n`",
        ),
        Arguments.of(
            "`Text with italic format\n`",
            emptyList<String>(),
            "`Text with italic format\n`"
        ),
        Arguments.of(
            "`Text with quote format` new quote`",
            emptyList<String>(),
            "Text with quote format new quote`"
        ),
        Arguments.of(
            "`Text with quote format` no format `new quote`",
            emptyList<String>(),
            "Text with quote format no format new quote"
        ),
        Arguments.of(
            "`Text with quote format` no format ```new multi-quote```",
            emptyList<String>(),
            "Text with quote format no format new multi-quote"
        ),
        Arguments.of(
            "```Text with multi-quote\nformat```",
            emptyList<String>(),
            "Text with multi-quote\nformat"
        ),
        Arguments.of(
            "``` Text with multi-quote\nformat```",
            emptyList<String>(),
            " Text with multi-quote\nformat"
        ),
        Arguments.of(
            "```Text with multi-quote\nformat ```",
            emptyList<String>(),
            "Text with multi-quote\nformat "
        ),
        Arguments.of(
            "```Text with multi-quote\nformat``` new multi-quote```",
            emptyList<String>(),
            "Text with multi-quote\nformat new multi-quote```"
        ),
        Arguments.of(
            "```Text with multi-quote\nformat``` no format ```new multi-quote```",
            emptyList<String>(),
            "Text with multi-quote\nformat no format new multi-quote"
        ),
        Arguments.of(
            "```Text with multi-quote\nformat``` no format *new bold*",
            emptyList<String>(),
            "Text with multi-quote\nformat no format new bold"
        ),
        Arguments.of(
            "```Text with *bold format* multi-quote\nformat``` no format",
            emptyList<String>(),
            "Text with *bold format* multi-quote\nformat no format",
        ),
        Arguments.of(
            "```Text with *bold* _italic_ multi-quote\nformat``` no format",
            emptyList<String>(),
            "Text with *bold* _italic_ multi-quote\nformat no format",
        ),
        Arguments.of(
            "```Text with *_bolditalic_* multi-quote\nformat``` no format",
            emptyList<String>(),
            "Text with *_bolditalic_* multi-quote\nformat no format",
        ),
        Arguments.of(
            "```Text `with` ~*_bolditalic_*~ multi-quote\nformat``` no format",
            emptyList<String>(),
            "Text `with` ~*_bolditalic_*~ multi-quote\nformat no format",
        ),
        Arguments.of(
            "*Text with bold _italic_ format*",
            emptyList<String>(),
            "Text with bold italic format"
        ),
        Arguments.of(
            "*Text with bold `_italicquote_` format*",
            emptyList<String>(),
            "Text with bold italicquote format"
        ),
        Arguments.of(
            "*Text with bold _`italicquote`_ format*",
            emptyList<String>(),
            "Text with bold italicquote format"
        ),
        Arguments.of(
            "*Text with bold ~`_italicquotestrikethrough_`~ format*",
            emptyList<String>(),
            "Text with bold italicquotestrikethrough format"
        ),
        Arguments.of(
            "*Text with bold `~_italicquotestrikethrough_~` format*",
            emptyList<String>(),
            "Text with bold italicquotestrikethrough format"
        ),
        Arguments.of(
            "*Text with bold `_~italicquotestrikethrough~_` format*",
            emptyList<String>(),
            "Text with bold italicquotestrikethrough format"
        ),
        Arguments.of(
            "*Text with bold _italic_ `quote` format*",
            emptyList<String>(),
            "Text with bold italic quote format"
        ),
        Arguments.of(
            "*Text with bold _italic_ `quote`format*",
            emptyList<String>(),
            "Text with bold italic quoteformat"
        ),
        Arguments.of(
            "*Text with bold _~italicstrikethrough~_ `quote` format*",
            emptyList<String>(),
            "Text with bold italicstrikethrough quote format"
        ),
        Arguments.of(
            "*Text with bold _~italicstrikethrough_~ `quote` format*",
            emptyList<String>(),
            "Text with bold _~italicstrikethrough_~ quote format"
        ),
        Arguments.of(
            "*Text with bold _`~italicstrikethroughquote`_~ `quote` format*",
            emptyList<String>(),
            "Text with bold _`~italicstrikethroughquote`_~ quote format"
        ),
        Arguments.of(
            "*Text with *bold* `quote` format*",
            emptyList<String>(),
            "Text with bold quote format"
        ),
        Arguments.of(
            "*Text* www.mega.io text",
            listOf("www.mega.io"),
            "Text www.mega.io text"
        ),
        Arguments.of(
            "*www.mega.io*",
            listOf("www.mega.io"),
            "www.mega.io"
        ),
        Arguments.of(
            "`*www.mega.io*`",
            listOf("www.mega.io"),
            "www.mega.io"
        ),
        Arguments.of(
            "_`*www.mega.io*`_",
            listOf("www.mega.io"),
            "www.mega.io"
        ),
        Arguments.of(
            "```www.mega.io```",
            listOf("www.mega.io"),
            "www.mega.io"
        ),
        Arguments.of(
            "www.mega.io *bold*",
            listOf("www.mega.io"),
            "www.mega.io bold"
        ),
        Arguments.of(
            "*bold* www.mega.io",
            listOf("www.mega.io"),
            "bold www.mega.io"
        ),
        Arguments.of(
            "*www.mega.io* _italic_ ~strike~",
            listOf("www.mega.io"),
            "www.mega.io italic strike"
        ),
        Arguments.of(
            "*www.mega.io* www.mega.nz",
            listOf("www.mega.io", "www.mega.nz"),
            "www.mega.io www.mega.nz"
        ),
        Arguments.of(
            "*bold* _`*www.mega.io*`_",
            listOf("www.mega.io"),
            "bold www.mega.io"
        ),
        Arguments.of(
            "www.mega.io _*bold italic*_",
            listOf("www.mega.io"),
            "www.mega.io bold italic"
        ),
        Arguments.of(
            "www.mega.io *bold* www.mega.nz _italic_",
            listOf("www.mega.io", "www.mega.nz"),
            "www.mega.io bold www.mega.nz italic"
        ),
        Arguments.of(
            "Hello *world*",
            listOf("www.notpresent.io"),
            "Hello world"
        ),
        Arguments.of(
            "*_*",
            emptyList<String>(),
            "_"
        ),
        Arguments.of(
            "_*_",
            emptyList<String>(),
            "*"
        ),
        Arguments.of(
            "*~*",
            emptyList<String>(),
            "~"
        ),
        Arguments.of(
            "~_~",
            emptyList<String>(),
            "_"
        ),
    )

    companion object {
        private const val LINK = "www.mega.io"
        private const val MANY_FORMATS_REPEAT_COUNT = 2_000
        private val MANY_FORMATS_TIMEOUT: Duration = Duration.ofSeconds(5)
    }
}

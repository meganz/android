package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture
import mega.privacy.android.feature.officeviewer.ooxml.PackageLimits
import org.junit.jupiter.api.Test

internal class SharedStringsReaderTest {

    @Test
    fun `test that read keeps the direct text of a string and ignores its runs`() {
        val reader = read("""<si><t>direct</t><r><t>run</t></r></si>""")

        assertThat(reader.strings).containsExactly("direct")
    }

    @Test
    fun `test that read joins the runs of a string and leaves the phonetic text out`() {
        val reader = read("""<si><r><rPr><b/></rPr><t xml:space="preserve">Bold </t></r><r><t>plain</t></r><rPh sb="0" eb="1"><t>phonetic</t></rPh></si>""")

        assertThat(reader.strings).containsExactly("Bold plain")
    }

    @Test
    fun `test that read decodes the escapes of characters that XML cannot hold`() {
        val reader = read("<si><t>line1_x000D__x000A_line2 _xZZZZ_</t></si>")

        assertThat(reader.strings).containsExactly("line1\r\nline2 _xZZZZ_")
    }

    @Test
    fun `test that read cuts a string that is longer than the most characters`() {
        val reader = read("""<si><t>abcdefgh</t></si><si><r><t>abcd</t></r><r><t>efgh</t></r></si>""", maxChars = 5)

        assertThat(reader.strings).containsExactly("abcde", "abcde").inOrder()
    }

    @Test
    fun `test that read stops at the memory budget and marks the strings as truncated`() {
        val oneString = ObjectSizes.REFERENCE_BYTES + ObjectSizes.textBytes("text0")
        val reader = read((0 until 10).joinToString("") { "<si><t>text$it</t></si>" }, maxBytes = 3L * oneString)

        assertThat(reader.strings).containsExactly("text0", "text1", "text2").inOrder()
        assertThat(reader.truncated).isTrue()
    }

    @Test
    fun `test that read does not mark the strings as truncated when all fit`() {
        val reader = read("<si><t>a</t></si><si><t>b</t></si>")

        assertThat(reader.strings).containsExactly("a", "b").inOrder()
        assertThat(reader.truncated).isFalse()
    }

    @Test
    fun `test that read keeps the strings before damaged XML and marks the strings as truncated`() {
        val reader = read("<si><t>one</t></si><si><t>two</t></si><si><t>bro")

        assertThat(reader.strings).containsExactly("one", "two").inOrder()
        assertThat(reader.truncated).isTrue()
    }

    private fun read(items: String, maxBytes: Long = Long.MAX_VALUE, maxChars: Int = 1_000): SharedStringsReader =
        SharedStringsReader(maxBytes, maxChars).apply { read("""<sst ${OoxmlFixture.SHEET_NS}>$items</sst>""".byteInputStream(), PackageLimits()) }
}

package mega.privacy.android.feature.officeviewer.ooxml

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class XmlTreeTest {

    @Test
    fun `test that parse names elements and attributes by their local names`() {
        val root = parse("""<w:p xmlns:w="urn:w"><w:r w:rsid="7"><w:t>Hi</w:t></w:r></w:p>""")

        assertThat(root.name).isEqualTo("p")
        assertThat(root.child("r")?.attr("rsid")).isEqualTo("7")
        assertThat(root.path("r", "t")?.text).isEqualTo("Hi")
    }

    @Test
    fun `test that parse keeps the r prefix on attributes of the relationships namespace`() {
        val root = parse("""<p:sldId xmlns:p="urn:p" xmlns:rel="http://schemas.openxmlformats.org/officeDocument/2006/relationships" id="256" rel:id="rId2"/>""")

        assertThat(root.attr("id")).isEqualTo("256")
        assertThat(root.attr("r:id")).isEqualTo("rId2")
    }

    @Test
    fun `test that parse keeps the r prefix on attributes of the strict relationships namespace`() {
        val root = parse("""<sheet xmlns:r="http://purl.oclc.org/ooxml/officeDocument/relationships" r:id="rId1"/>""")

        assertThat(root.attr("r:id")).isEqualTo("rId1")
    }

    @Test
    fun `test that parse keeps the spaces of a text element`() {
        val root = parse("""<r><t xml:space="preserve">  two  words </t></r>""")

        assertThat(root.child("t")?.text).isEqualTo("  two  words ")
    }

    @Test
    fun `test that parse joins the pieces of a text element that has character references`() {
        val root = parse("""<r><t>a &amp; b &#x4E2D;</t></r>""")

        assertThat(root.child("t")?.text).isEqualTo("a & b 中")
    }

    @Test
    fun `test that parse drops the whitespace between elements`() {
        val root = parse("<body>\n  <p>\n  </p>\n</body>")

        assertThat(root.text).isEqualTo("")
        assertThat(root.child("p")?.text).isEqualTo("")
    }

    @Test
    fun `test that parse replaces AlternateContent with the content of its Fallback`() {
        val root = parse(
            """<r xmlns:mc="urn:mc"><mc:AlternateContent><mc:Choice Requires="x"><new/></mc:Choice><mc:Fallback><old/></mc:Fallback></mc:AlternateContent></r>""",
        )

        assertThat(root.children.map { it.name }).isEqualTo(listOf("old"))
    }

    @Test
    fun `test that parse replaces AlternateContent with the content of its Choice when there is no Fallback`() {
        val root = parse("""<r xmlns:mc="urn:mc"><mc:AlternateContent><mc:Choice Requires="x"><new/></mc:Choice></mc:AlternateContent></r>""")

        assertThat(root.children.map { it.name }).isEqualTo(listOf("new"))
    }

    @Test
    fun `test that parse resolves AlternateContent inside a Fallback`() {
        val root = parse(
            """<r xmlns:mc="urn:mc"><mc:AlternateContent><mc:Fallback><g><mc:AlternateContent><mc:Fallback><old/></mc:Fallback></mc:AlternateContent></g></mc:Fallback></mc:AlternateContent></r>""",
        )

        assertThat(root.child("g")?.children?.map { it.name }).isEqualTo(listOf("old"))
    }

    @Test
    fun `test that boolVal reads the OOXML on and off values`() {
        val root = parse("""<rPr><a/><b val="0"/><c val="false"/><d val="off"/><e val="1"/><f val="true"/><g val="on"/></rPr>""")

        assertThat(listOf("a", "b", "c", "d", "e", "f", "g").map { root.child(it)!!.boolVal() }).isEqualTo(listOf(true, false, false, false, true, true, true))
    }

    @Test
    fun `test that toFiniteFloatOrNull is null for a value that is not a finite number`() {
        assertThat("1.5".toFiniteFloatOrNull()).isEqualTo(1.5f)
        assertThat("NaN".toFiniteFloatOrNull()).isNull()
        assertThat("Infinity".toFiniteFloatOrNull()).isNull()
        assertThat("1e99".toFiniteFloatOrNull()).isNull()
        assertThat("twelve".toFiniteFloatOrNull()).isNull()
    }

    @Test
    fun `test that parse refuses an element with more attributes than the limit before the parser reads them`() {
        val many = "<r " + (1..257).joinToString(" ") { "a$it=\"1\"" } + "/>"

        assertRefusedBeforeParsing(many)
    }

    @Test
    fun `test that parse counts the attributes of a tag after a comment that starts with a closing bracket`() {
        // "<!-->" is a comment that has not ended. The dashes of its opening do not close it.
        assertRefusedBeforeParsing("<r><!--><![-->" + manyAttributes() + "</r>")
        assertRefusedBeforeParsing("<r><!---->" + manyAttributes() + "</r>")
    }

    @Test
    fun `test that parse counts the attributes of a tag after a CDATA section or an instruction that ends at once`() {
        assertRefusedBeforeParsing("<r><t><![CDATA[]]></t>" + manyAttributes() + "</r>")
        assertRefusedBeforeParsing("<r><?pi?>" + manyAttributes() + "</r>")
    }

    @Test
    fun `test that parse takes an element with as many attributes as the limit`() {
        val root = parse("<r " + (1..256).joinToString(" ") { "a$it='1'" } + "/>")

        assertThat(root.attrs.size).isEqualTo(256)
    }

    @Test
    fun `test that parse does not count quotes outside a start tag as attributes`() {
        val quotes = "\"'".repeat(400)
        val root = parse("""<r a="a>b"><!-- $quotes --><?pi $quotes ?><t>$quotes<![CDATA[$quotes]]></t><x b='1'/></r>""")

        assertThat(root.attr("a")).isEqualTo("a>b")
        assertThat(root.child("t")?.text).isEqualTo(quotes + quotes)
        assertThat(root.child("x")?.attr("b")).isEqualTo("1")
    }

    @Test
    fun `test that parse counts attributes when the part is in UTF-16`() {
        // In UTF-16, U+223C is the bytes 0x22 and 0x3C, which are a quote and "<" as single bytes, so the guard must not count them.
        val text = "\u223C".repeat(600)
        val ok = """<?xml version="1.0" encoding="UTF-16"?><r a="$text"><t>$text</t></r>"""
        val many = """<?xml version="1.0" encoding="UTF-16"?><r """ + (1..300).joinToString(" ") { "a$it=\"1\"" } + "/>"

        assertThat(XmlTree.parse(ok.toByteArray(Charsets.UTF_16)).child("t")?.text).isEqualTo(text)
        val error = assertThrows<OoxmlException.TooLarge> { XmlTree.parse(many.toByteArray(Charsets.UTF_16LE).inputStream()) }
        assertThat(error.what).startsWith(GUARD_MESSAGE)
    }

    @Test
    fun `test that parse refuses a DOCTYPE, with or without entities`() {
        assertThrows<OoxmlException.Malformed> { parse("""<!DOCTYPE r><r/>""") }
        assertThrows<OoxmlException.Malformed> { parse("""<!DOCTYPE r [<!ENTITY e "x">]><r><t>&e;</t></r>""") }
        assertThrows<OoxmlException.Malformed> { parse("""<!DOCTYPE r [<!ENTITY e SYSTEM "file:///etc/hosts">]><r><t>&e;</t></r>""") }
    }

    @Test
    fun `test that parse reads the five entities of XML and character references, and refuses any other entity`() {
        assertThat(parse("""<r><t>&lt;&amp;&gt;&quot;&apos;&#65;&#xE9;</t></r>""").child("t")?.text).isEqualTo("<&>\"'A\u00e9")
        assertThrows<OoxmlException.Malformed> { parse("""<r><t>&nbsp;</t></r>""") }
    }

    private fun parse(xml: String) = XmlTree.parse(xml.byteInputStream())

    /** The guard in front of the parser refuses the tag, so the parser never reads its attributes. */
    private fun assertRefusedBeforeParsing(xml: String) {
        val error = assertThrows<OoxmlException.TooLarge> { parse(xml) }
        assertThat(error.what).startsWith(GUARD_MESSAGE)
    }

    private fun manyAttributes() = "<x " + (1..300).joinToString(" ") { "a$it=\"1\"" } + "/>"

    private fun XmlTree.parse(bytes: ByteArray) = parse(bytes.inputStream())

    private companion object {
        const val GUARD_MESSAGE = "XML start tag with more than"
    }
}

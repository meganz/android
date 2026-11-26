package mega.privacy.android.feature.officeviewer.ooxml.drawingml

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture
import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.XmlTree
import org.junit.jupiter.api.Test

internal class ColorResolverTest {

    private val theme = Theme(XmlTree.parse(OoxmlFixture.THEME.byteInputStream()))
    private val colors = ColorResolver(theme, emptyMap())

    @Test
    fun `test that Theme reads its colours and fonts`() {
        assertThat(theme.colors["dk1"]).isEqualTo(OoxmlFixture.DK1)
        assertThat(theme.colors["lt1"]).isEqualTo(OoxmlFixture.LT1)
        assertThat(theme.colors["accent1"]).isEqualTo(OoxmlFixture.ACCENT1)
        assertThat(theme.majorFont).isEqualTo("Major Face")
        assertThat(theme.minorFont).isEqualTo("Minor Face")
    }

    @Test
    fun `test that font resolves the font references of DrawingML`() {
        assertThat(theme.font("+mj-lt")).isEqualTo("Major Face")
        assertThat(theme.font("+mn-lt")).isEqualTo("Minor Face")
        assertThat(theme.font("Arial")).isEqualTo("Arial")
        assertThat(theme.font(null)).isNull()
    }

    @Test
    fun `test that Theme gives the Office defaults when the file has no theme`() {
        val none = Theme(null)

        assertThat(none.minorFont).isEqualTo("Calibri")
        assertThat(none.majorFont).isEqualTo("Calibri Light")
        assertThat(none.colors).isEmpty()
    }

    @Test
    fun `test that resolve reads an RGB colour`() {
        assertThat(resolve("""<a:srgbClr val="336699"/>""")).isEqualTo(0xFF336699.toInt())
    }

    @Test
    fun `test that resolve finds the colour inside the element that holds it`() {
        assertThat(resolve("""<a:solidFill><a:srgbClr val="336699"/></a:solidFill>""")).isEqualTo(0xFF336699.toInt())
    }

    @Test
    fun `test that resolve is null when there is no colour`() {
        assertThat(resolve("<a:solidFill/>")).isNull()
        assertThat(resolve("""<a:srgbClr val="33"/>""")).isNull()
        assertThat(colors.resolve(null)).isNull()
    }

    @Test
    fun `test that resolve maps the text and background names to the theme with the default map`() {
        assertThat(resolve("""<a:schemeClr val="tx1"/>""")).isEqualTo(OoxmlFixture.DK1)
        assertThat(resolve("""<a:schemeClr val="bg1"/>""")).isEqualTo(OoxmlFixture.LT1)
        assertThat(resolve("""<a:schemeClr val="tx2"/>""")).isEqualTo(0xFF222222.toInt())
        assertThat(resolve("""<a:schemeClr val="accent2"/>""")).isEqualTo(OoxmlFixture.ACCENT2)
    }

    @Test
    fun `test that resolve uses the colour map of the master`() {
        val dark = ColorResolver(theme, mapOf("bg1" to "dk1", "tx1" to "lt1"))

        assertThat(dark.resolve(node("""<a:schemeClr val="bg1"/>"""))).isEqualTo(OoxmlFixture.DK1)
        assertThat(dark.resolve(node("""<a:schemeClr val="tx1"/>"""))).isEqualTo(OoxmlFixture.LT1)
    }

    @Test
    fun `test that withMap overrides only the names it gives`() {
        val overridden = ColorResolver(theme, mapOf("bg1" to "lt1", "tx1" to "dk1")).withMap(mapOf("bg1" to "dk2"))

        assertThat(overridden.scheme("bg1")).isEqualTo(0xFF222222.toInt())
        assertThat(overridden.scheme("tx1")).isEqualTo(OoxmlFixture.DK1)
    }

    @Test
    fun `test that resolve gives the placeholder colour for phClr`() {
        assertThat(colors.resolve(node("""<a:schemeClr val="phClr"/>"""), phClr = 0xFF123456.toInt())).isEqualTo(0xFF123456.toInt())
        assertThat(colors.resolve(node("""<a:schemeClr val="phClr"/>"""))).isNull()
    }

    @Test
    fun `test that resolve reads system and preset colours`() {
        assertThat(resolve("""<a:sysClr val="window" lastClr="ABCDEF"/>""")).isEqualTo(0xFFABCDEF.toInt())
        assertThat(resolve("""<a:sysClr val="window"/>""")).isEqualTo(0xFFFFFFFF.toInt())
        assertThat(resolve("""<a:sysClr val="windowText"/>""")).isEqualTo(0xFF000000.toInt())
        assertThat(resolve("""<a:prstClr val="green"/>""")).isEqualTo(0xFF008000.toInt())
    }

    @Test
    fun `test that resolve reads an HSL colour`() {
        assertThat(resolve("""<a:hslClr hue="14400000" sat="100000" lum="50000"/>""")).isEqualTo(0xFF0000FF.toInt())
    }

    @Test
    fun `test that resolve reads a linear RGB colour`() {
        assertThat(resolve("""<a:scrgbClr r="100000" g="0" b="0"/>""")).isEqualTo(0xFFFF0000.toInt())
        // Half of linear light is sRGB 188.
        assertThat(resolve("""<a:scrgbClr r="50000" g="50000" b="50000"/>""")).isEqualTo(0xFFBCBCBC.toInt())
    }

    @Test
    fun `test that resolve applies alpha as the opacity`() {
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:alpha val="50000"/></a:srgbClr>""")).isEqualTo(0x80FF0000.toInt())
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:alpha val="0"/></a:srgbClr>""")).isEqualTo(0x00FF0000)
    }

    @Test
    fun `test that resolve applies lumMod to the luminance`() {
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:lumMod val="50000"/></a:srgbClr>""")).isEqualTo(0xFF800000.toInt())
    }

    @Test
    fun `test that resolve gives the lighter variant of a theme colour for lumMod and lumOff together`() {
        // "Lighter 40%" of 4472C4 in Office is 8FAADC.
        assertThat(resolve("""<a:srgbClr val="4472C4"><a:lumMod val="60000"/><a:lumOff val="40000"/></a:srgbClr>""")).isEqualTo(0xFF8FAADC.toInt())
    }

    @Test
    fun `test that resolve keeps the opacity when it applies lumMod`() {
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:alpha val="50000"/><a:lumMod val="50000"/></a:srgbClr>""")).isEqualTo(0x80800000.toInt())
    }

    @Test
    fun `test that resolve applies satMod to the saturation`() {
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:satMod val="0"/></a:srgbClr>""")).isEqualTo(0xFF808080.toInt())
    }

    @Test
    fun `test that resolve darkens for shade and lightens for tint in linear RGB`() {
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:shade val="0"/></a:srgbClr>""")).isEqualTo(0xFF000000.toInt())
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:shade val="100000"/></a:srgbClr>""")).isEqualTo(0xFFFF0000.toInt())
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:tint val="0"/></a:srgbClr>""")).isEqualTo(0xFFFFFFFF.toInt())
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:tint val="100000"/></a:srgbClr>""")).isEqualTo(0xFFFF0000.toInt())
        // In sRGB the middle values would be 0xFF404040 and 0xFF800000.
        assertThat(resolve("""<a:srgbClr val="000000"><a:tint val="75000"/></a:srgbClr>""")).isEqualTo(0xFF898989.toInt())
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:shade val="50000"/></a:srgbClr>""")).isEqualTo(0xFFBC0000.toInt())
    }

    @Test
    fun `test that resolve keeps an HSL colour with values out of range inside the colour range`() {
        assertThat(resolve("""<a:hslClr hue="-7200000" sat="200000" lum="50000"/>""")).isEqualTo(resolve("""<a:hslClr hue="14400000" sat="100000" lum="50000"/>"""))
        assertThat(resolve("""<a:hslClr hue="0" sat="100000" lum="-50000"/>""")).isEqualTo(0xFF000000.toInt())
    }

    @Test
    fun `test that parseHex is null for a value that is not six hex digits`() {
        assertThat(Theme.parseHex("-12345")).isNull()
        assertThat(Theme.parseHex("12345G")).isNull()
        assertThat(Theme.parseHex("12345")).isNull()
        assertThat(Theme.parseHex("00ff80")).isEqualTo(0xFF00FF80.toInt())
    }

    @Test
    fun `test that resolve leaves the colour as it is for a modifier it does not know`() {
        assertThat(resolve("""<a:srgbClr val="FF0000"><a:hueOff val="100"/></a:srgbClr>""")).isEqualTo(0xFFFF0000.toInt())
    }

    @Test
    fun `test that hslToArgb gives back the colour that argbToHsl started from`() {
        for (argb in listOf(0xFF000000, 0xFFFFFFFF, 0xFF4472C4, 0xFFED7D31, 0xFF00B050, 0xFF7F7F7F).map { it.toInt() }) {
            val hsl = ColorResolver.argbToHsl(argb)

            assertWithMessage("colour %08X".format(argb)).that(ColorResolver.hslToArgb(hsl[0], hsl[1], hsl[2])).isEqualTo(argb)
        }
    }

    private fun resolve(xml: String): Int? = colors.resolve(node(xml))

    private fun node(xml: String): XmlNode =
        XmlTree.parse("""<x ${OoxmlFixture.NS}>$xml</x>""".byteInputStream()).children.first()
}

package mega.privacy.android.feature.officeviewer.ooxml.drawingml

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlPackage
import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.XmlTree
import mega.privacy.android.feature.officeviewer.ooxml.model.Align
import mega.privacy.android.feature.officeviewer.ooxml.model.LineSpacing
import mega.privacy.android.feature.officeviewer.ooxml.model.LinkTarget
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class DrawingParserTest {

    private val theme = Theme(XmlTree.parse(OoxmlFixture.THEME.byteInputStream()))
    private val fixture = OoxmlFixture(PRESENTATION).part(PRESENTATION, "<p:presentation ${OoxmlFixture.NS}/>")
    private val picture = fixture.bytes("/ppt/media/image1.png", byteArrayOf(1)).rel(SLIDE, "image", "/ppt/media/image1.png")
    private val webLink = fixture.rel(SLIDE, "hyperlink", "https://mega.io", external = true)
    private val slideLink = fixture.rel(SLIDE, "slide", "/ppt/slides/slide2.xml")
    private val sameIdOnSlide = fixture.bytes("/ppt/media/slide.png", byteArrayOf(2)).rel(SLIDE, "image", "/ppt/media/slide.png", id = "rId1")
    private val sameIdInTheme = fixture.bytes("/ppt/media/texture.png", byteArrayOf(3)).rel(THEME_PART, "image", "/ppt/media/texture.png", id = "rId1")
    private val pkg = OoxmlPackage.open(fixture.file())
    private val underTest = DrawingParser(pkg, SLIDE, theme, ColorResolver(theme, emptyMap()))

    @AfterAll
    fun tearDown() {
        pkg.close()
    }

    @Test
    fun `test that xfrm gives the box in points with the rotation and flips`() {
        val xfrm = underTest.xfrm(node("""<a:xfrm rot="5400000" flipH="1"><a:off x="12700" y="25400"/><a:ext cx="127000" cy="254000"/></a:xfrm>"""))

        assertThat(xfrm).isEqualTo(Xfrm(Box(1f, 2f, 10f, 20f), rotDeg = 90f, flipH = true, flipV = false))
    }

    @Test
    fun `test that xfrm is null without a size`() {
        assertThat(underTest.xfrm(node("""<a:xfrm><a:off x="0" y="0"/></a:xfrm>"""))).isNull()
        assertThat(underTest.xfrm(null)).isNull()
    }

    @Test
    fun `test that directFill reads solid and no fills`() {
        assertThat(underTest.directFill(spPr("""<a:solidFill><a:srgbClr val="336699"/></a:solidFill>"""))).isEqualTo(Fill.Solid(0xFF336699.toInt()))
        assertThat(underTest.directFill(spPr("<a:noFill/>"))).isEqualTo(Fill.None)
        assertThat(underTest.directFill(spPr("""<a:prstGeom prst="rect"/>"""))).isNull()
    }

    @Test
    fun `test that directFill sorts the gradient stops and keeps them between 0 and 1`() {
        val fill = underTest.directFill(
            spPr(
                """<a:gradFill><a:gsLst><a:gs pos="250000"><a:srgbClr val="0000FF"/></a:gs><a:gs pos="-5000"><a:srgbClr val="FF0000"/></a:gs></a:gsLst>""" +
                    """<a:lin ang="2700000"/></a:gradFill>""",
            ),
        )

        assertThat(fill).isEqualTo(Fill.Gradient(listOf(GradientStop(0f, 0xFFFF0000.toInt()), GradientStop(1f, 0xFF0000FF.toInt())), 45f, isRadial = false))
    }

    @Test
    fun `test that directFill gives a solid fill for a gradient with one colour and no fill for a gradient without colours`() {
        assertThat(underTest.directFill(spPr("""<a:gradFill><a:gsLst><a:gs pos="0"><a:srgbClr val="00FF00"/></a:gs></a:gsLst></a:gradFill>""")))
            .isEqualTo(Fill.Solid(0xFF00FF00.toInt()))
        assertThat(underTest.directFill(spPr("<a:gradFill><a:gsLst/></a:gradFill>"))).isNull()
    }

    @Test
    fun `test that pictureFill resolves the picture part and reads the crop and opacity`() {
        val fill = underTest.pictureFill(
            node("""<p:blipFill><a:blip r:embed="$picture"><a:alphaModFix amt="250000"/></a:blip><a:srcRect l="10000" b="50000"/></p:blipFill>"""),
        )

        assertThat(fill?.part).isEqualTo("/ppt/media/image1.png")
        assertThat(fill?.crop?.toList()).containsExactly(0.1f, 0f, 0f, 0.5f).inOrder()
        assertThat(fill?.alpha).isEqualTo(1f)
        assertThat(fill?.tile).isFalse()
    }

    @Test
    fun `test that pictureFill keeps the crop inside the picture`() {
        val extended = underTest.pictureFill(node("""<p:blipFill><a:blip r:embed="$picture"/><a:srcRect l="-2000000000" t="-20000"/></p:blipFill>"""))
        val removed = underTest.pictureFill(node("""<p:blipFill><a:blip r:embed="$picture"/><a:srcRect l="60000" r="40000"/></p:blipFill>"""))

        assertThat(extended?.crop?.toList()).containsExactly(-1f, -0.2f, 0f, 0f).inOrder()
        assertThat(removed?.part).isEqualTo("/ppt/media/image1.png")
        assertThat(removed?.crop).isNull()
    }

    @Test
    fun `test that pictureFill is null when the relationship does not exist`() {
        assertThat(underTest.pictureFill(node("""<p:blipFill><a:blip r:embed="rMissing"/></p:blipFill>"""))).isNull()
    }

    @Test
    fun `test that styleFill colours the theme fill style with the colour of the reference`() {
        assertThat(underTest.styleFill(style("""<a:fillRef idx="2"><a:srgbClr val="FF0000"/></a:fillRef>""")))
            .isEqualTo(Fill.Solid(0xFF800000.toInt()))
        assertThat(underTest.styleFill(style("""<a:fillRef idx="1001"><a:srgbClr val="00FF00"/></a:fillRef>""")))
            .isEqualTo(Fill.Solid(0xFF00FF00.toInt()))
        assertThat(underTest.styleFill(style("""<a:fillRef idx="0"><a:srgbClr val="00FF00"/></a:fillRef>"""))).isEqualTo(Fill.None)
    }

    @Test
    fun `test that styleFill and backgroundFill give no fill for the indexes 0 and 1000`() {
        for (idx in listOf("0", "1000")) {
            assertThat(underTest.styleFill(style("""<a:fillRef idx="$idx"><a:srgbClr val="00FF00"/></a:fillRef>"""))).isEqualTo(Fill.None)
            assertThat(underTest.backgroundFill(node("""<p:bg><p:bgRef idx="$idx"><a:srgbClr val="00FF00"/></p:bgRef></p:bg>"""))).isEqualTo(Fill.None)
        }
    }

    @Test
    fun `test that backgroundFill reads the background properties and the background styles of the theme`() {
        assertThat(underTest.backgroundFill(node("""<p:bg><p:bgPr><a:solidFill><a:srgbClr val="336699"/></a:solidFill></p:bgPr></p:bg>""")))
            .isEqualTo(Fill.Solid(0xFF336699.toInt()))
        assertThat(underTest.backgroundFill(node("""<p:bg><p:bgRef idx="1001"><a:schemeClr val="accent1"/></p:bgRef></p:bg>""")))
            .isEqualTo(Fill.Solid(OoxmlFixture.ACCENT1))
    }

    @Test
    fun `test that backgroundFill finds the picture of a theme style in the relationships of the theme`() {
        val theme = Theme(
            XmlTree.parse(
                ("""<a:theme ${OoxmlFixture.NS}><a:themeElements><a:fmtScheme name="t"><a:fillStyleLst/><a:lnStyleLst/><a:bgFillStyleLst>""" +
                    """<a:solidFill><a:srgbClr val="000000"/></a:solidFill><a:solidFill><a:srgbClr val="000000"/></a:solidFill>""" +
                    """<a:blipFill><a:blip r:embed="$sameIdInTheme"/></a:blipFill></a:bgFillStyleLst></a:fmtScheme></a:themeElements></a:theme>""").byteInputStream(),
            ),
            part = THEME_PART,
        )
        val parser = DrawingParser(pkg, SLIDE, theme, ColorResolver(theme, emptyMap()))

        val fill = parser.backgroundFill(node("""<p:bg><p:bgRef idx="1003"><a:srgbClr val="FF0000"/></p:bgRef></p:bg>"""))

        assertThat(sameIdOnSlide).isEqualTo(sameIdInTheme)
        assertThat((fill as? Fill.Picture)?.part).isEqualTo("/ppt/media/texture.png")
    }

    @Test
    fun `test that childBox gives the child coordinates of a group in points`() {
        val box = underTest.childBox(node("""<a:xfrm><a:chOff x="12700" y="0"/><a:chExt cx="254000" cy="127000"/></a:xfrm>"""))

        assertThat(box).isEqualTo(Box(1f, 0f, 20f, 10f))
    }

    @Test
    fun `test that stroke takes the width and dash of the theme line style and the colour of the reference`() {
        val stroke = underTest.stroke(spPr = null, style = style("""<a:lnRef idx="2"><a:schemeClr val="accent2"/></a:lnRef>"""))

        assertThat(stroke).isEqualTo(Stroke(widthPt = 2f, color = OoxmlFixture.ACCENT2, dash = "dash"))
    }

    @Test
    fun `test that stroke lets the shape line override the style`() {
        val stroke = underTest.stroke(
            spPr = spPr("""<a:ln w="12700" cmpd="dbl"><a:solidFill><a:srgbClr val="0000FF"/></a:solidFill><a:tailEnd type="triangle"/></a:ln>"""),
            style = style("""<a:lnRef idx="2"><a:schemeClr val="accent2"/></a:lnRef>"""),
        )

        assertThat(stroke).isEqualTo(Stroke(widthPt = 1f, color = 0xFF0000FF.toInt(), dash = "dash", tailEnd = "triangle", isDouble = true))
        assertThat(underTest.stroke(spPr("<a:ln><a:noFill/></a:ln>"), style = null)).isNull()
    }

    @Test
    fun `test that stroke does not take the colour of a line reference with the index 0`() {
        val stroke = underTest.stroke(spPr("""<a:ln w="12700"/>"""), style("""<a:lnRef idx="0"><a:schemeClr val="accent1"/></a:lnRef>"""))

        assertThat(stroke).isNull()
    }

    @Test
    fun `test that stroke gives the inherited line when neither the shape nor the style sets one`() {
        val inherited = Stroke(widthPt = 3f, color = OoxmlFixture.ACCENT1)

        assertThat(underTest.stroke(spPr("<a:noFill/>"), style = null, inherited = inherited)).isEqualTo(inherited)
    }

    @Test
    fun `test that stroke keeps the line width inside the range of the standard`() {
        fun width(w: String) = underTest.stroke(spPr("""<a:ln w="$w"><a:solidFill><a:srgbClr val="000000"/></a:solidFill></a:ln>"""), style = null)?.widthPt

        assertThat(width("-12700")).isEqualTo(0f)
        assertThat(width("9000000000000")).isEqualTo(1584f)
    }

    @Test
    fun `test that geometry reads a preset with its adjust values and a custom geometry`() {
        assertThat(underTest.geometry(spPr("""<a:prstGeom prst="roundRect"><a:avLst><a:gd name="adj" fmla="val 25000"/></a:avLst></a:prstGeom>""")))
            .isEqualTo(Geometry("roundRect", mapOf("adj" to 25000f)))
        val custom = underTest.geometry(
            spPr("""<a:custGeom><a:pathLst><a:path w="10" h="10"><a:moveTo><a:pt x="0" y="0"/></a:moveTo><a:lnTo><a:pt x="10" y="10"/></a:lnTo></a:path></a:pathLst></a:custGeom>"""),
        )

        assertThat(custom?.preset).isEqualTo("custom")
        assertThat(custom?.def).isNotNull()
        assertThat(underTest.geometry(spPr("<a:noFill/>"))).isNull()
    }

    @Test
    fun `test that textFrame reads the body properties with the defaults of the standard`() {
        val frame = underTest.textFrameOf(txBody("""<a:bodyPr anchor="ctr" wrap="none" vert="vert270" lIns="0"/>""", "<a:p/>"), lstStyles = emptyList())

        assertThat(frame.insetL).isEqualTo(0f)
        assertThat(frame.insetT).isEqualTo(3.6f)
        assertThat(frame.insetR).isEqualTo(7.2f)
        assertThat(frame.anchor).isEqualTo(Anchor.Middle)
        assertThat(frame.wrap).isFalse()
        assertThat(frame.vertRot).isEqualTo(270)
    }

    @Test
    fun `test that textFrame takes a body property from the inherited bodies when the shape does not set it`() {
        val frame = underTest.textFrameOf(txBody("<a:bodyPr/>", "<a:p/>"), lstStyles = emptyList(), bodyPrs = listOf(node("""<a:bodyPr anchor="b"/>""")))

        assertThat(frame.anchor).isEqualTo(Anchor.Bottom)
    }

    @Test
    fun `test that textFrame scales the text and the line spacing for a normal autofit`() {
        val frame = underTest.textFrameOf(
            txBody("""<a:bodyPr><a:normAutofit fontScale="50000" lnSpcReduction="20000"/></a:bodyPr>""", """<a:p><a:r><a:rPr sz="2000"/><a:t>A</a:t></a:r></a:p>"""),
            lstStyles = emptyList(),
        )
        val paragraph = frame.paragraphs.single()

        assertThat(paragraph.runs.single().style.sizePt).isEqualTo(10f)
        assertThat(paragraph.style.lineSpacing).isEqualTo(LineSpacing.Multiple(0.8f))
        assertThat(frame.shrinkOnOverflow).isFalse()
    }

    @Test
    fun `test that textFrame numbers the paragraphs of a list and restarts after a paragraph without a number or a new numbering type`() {
        val numbered = """<a:pPr><a:buAutoNum type="arabicPeriod"/></a:pPr>"""
        val frame = underTest.textFrameOf(
            txBody(
                "<a:bodyPr/>",
                "<a:p>$numbered<a:r><a:t>a</a:t></a:r></a:p>",
                "<a:p>$numbered<a:r><a:t>b</a:t></a:r></a:p>",
                """<a:p><a:pPr lvl="1"><a:buAutoNum type="alphaLcParenR" startAt="3"/></a:pPr><a:r><a:t>c</a:t></a:r></a:p>""",
                "<a:p>$numbered<a:r><a:t>d</a:t></a:r></a:p>",
                "<a:p><a:pPr><a:buNone/></a:pPr><a:r><a:t>e</a:t></a:r></a:p>",
                "<a:p>$numbered<a:r><a:t>f</a:t></a:r></a:p>",
                """<a:p><a:pPr><a:buAutoNum type="romanUcPeriod"/></a:pPr><a:r><a:t>g</a:t></a:r></a:p>""",
            ),
            lstStyles = emptyList(),
        )

        assertThat(frame.paragraphs.map { it.style.bullet?.text }).containsExactly("1.", "2.", "c)", "3.", null, "1.", "I.").inOrder()
    }

    @Test
    fun `test that textFrame does not give a number to an empty paragraph of a list`() {
        val numbered = """<a:pPr><a:buAutoNum type="arabicPeriod"/></a:pPr>"""
        val frame = underTest.textFrameOf(
            txBody("<a:bodyPr/>", "<a:p>$numbered<a:r><a:t>a</a:t></a:r></a:p>", "<a:p>$numbered</a:p>", "<a:p>$numbered<a:r><a:t>b</a:t></a:r></a:p>"),
            lstStyles = emptyList(),
        )

        assertThat(frame.paragraphs.map { it.style.bullet?.text }).containsExactly("1.", null, "2.").inOrder()
    }

    @Test
    fun `test that textFrame reads the character size and colour of a bullet`() {
        val frame = underTest.textFrameOf(
            txBody(
                "<a:bodyPr/>",
                """<a:p><a:pPr><a:buClr><a:srgbClr val="00FF00"/></a:buClr><a:buSzPct val="50000"/><a:buChar char="-"/></a:pPr><a:r><a:rPr sz="2000"/><a:t>x</a:t></a:r></a:p>""",
            ),
            lstStyles = emptyList(),
        )
        val bullet = frame.paragraphs.single().style.bullet

        assertThat(bullet?.text).isEqualTo("-")
        assertThat(bullet?.style?.sizePt).isEqualTo(10f)
        assertThat(bullet?.style?.color).isEqualTo(0xFF00FF00.toInt())
    }

    @Test
    fun `test that textFrame gives a bullet the text colour when a nearer level sets buClrTx`() {
        val master = node("""<a:lstStyle><a:lvl1pPr><a:buClr><a:srgbClr val="00FF00"/></a:buClr><a:buChar char="-"/></a:lvl1pPr></a:lstStyle>""")
        val frame = underTest.textFrameOf(
            txBody("<a:bodyPr/>", """<a:p><a:pPr><a:buClrTx/></a:pPr><a:r><a:rPr><a:solidFill><a:srgbClr val="0000FF"/></a:solidFill></a:rPr><a:t>x</a:t></a:r></a:p>"""),
            lstStyles = listOf(master),
        )

        assertThat(frame.paragraphs.single().style.bullet?.style?.color).isEqualTo(0xFF0000FF.toInt())
    }

    @Test
    fun `test that textFrame keeps the paragraph lengths inside the range of the standard`() {
        val frame = underTest.textFrameOf(
            txBody(
                """<a:bodyPr lIns="-91440" rIns="9000000000000"/>""",
                """<a:p><a:pPr marL="9000000000000" indent="-9000000000000" defTabSz="0"><a:lnSpc><a:spcPts val="-5000000"/></a:lnSpc>""" +
                    """<a:spcBef><a:spcPts val="2147483647"/></a:spcBef></a:pPr><a:r><a:t>x</a:t></a:r></a:p>""",
                """<a:p><a:pPr><a:lnSpc><a:spcPct val="2147483647"/></a:lnSpc></a:pPr><a:r><a:t>y</a:t></a:r></a:p>""",
            ),
            lstStyles = emptyList(),
        )
        val (first, second) = frame.paragraphs.map { it.style }

        assertThat(frame.insetL).isEqualTo(0f)
        assertThat(frame.insetR).isEqualTo(4032f)
        assertThat(first.marginLeftPt).isEqualTo(4032f)
        assertThat(first.indentPt).isEqualTo(-4032f)
        assertThat(first.defaultTabPt).isEqualTo(72f)
        assertThat(first.lineSpacing).isEqualTo(LineSpacing.Exact(0f))
        assertThat(first.spaceBeforePt).isEqualTo(1584f)
        assertThat(second.lineSpacing).isEqualTo(LineSpacing.Multiple(132f))
    }

    @Test
    fun `test that textFrame ignores a line spacing reduction that is out of range`() {
        val frame = underTest.textFrameOf(
            txBody("""<a:bodyPr><a:normAutofit lnSpcReduction="-2147483648"/></a:bodyPr>""", "<a:p><a:r><a:t>x</a:t></a:r></a:p>"),
            lstStyles = emptyList(),
        )

        assertThat(frame.paragraphs.single().style.lineSpacing).isEqualTo(LineSpacing.Multiple(1f))
    }

    @Test
    fun `test that textFrame swaps the margins of a paragraph that goes from right to left`() {
        val frame = underTest.textFrameOf(
            txBody("<a:bodyPr/>", """<a:p><a:pPr rtl="true" marL="12700" marR="25400"/><a:r><a:t>x</a:t></a:r></a:p>"""),
            lstStyles = emptyList(),
        )
        val style = frame.paragraphs.single().style

        assertThat(style.rtl).isTrue()
        assertThat(style.marginLeftPt).isEqualTo(2f)
        assertThat(style.marginRightPt).isEqualTo(1f)
    }

    @Test
    fun `test that textFrame gives no bullet to a paragraph without text`() {
        val frame = underTest.textFrameOf(txBody("<a:bodyPr/>", """<a:p><a:pPr><a:buChar char="-"/></a:pPr></a:p>"""), lstStyles = emptyList())

        assertThat(frame.paragraphs.single().style.bullet).isNull()
    }

    @Test
    fun `test that textFrame takes the paragraph properties from the list style of the level`() {
        val lstStyle = node("""<a:lstStyle><a:lvl2pPr algn="ctr" marL="25400"><a:defRPr sz="1200" b="1"/></a:lvl2pPr></a:lstStyle>""")
        val frame = underTest.textFrameOf(txBody("<a:bodyPr/>", """<a:p><a:pPr lvl="1"/><a:r><a:t>x</a:t></a:r></a:p>"""), lstStyles = listOf(lstStyle))
        val paragraph = frame.paragraphs.single()

        assertThat(paragraph.style.align).isEqualTo(Align.Center)
        assertThat(paragraph.style.marginLeftPt).isEqualTo(2f)
        assertThat(paragraph.runs.single().style.sizePt).isEqualTo(12f)
        assertThat(paragraph.runs.single().style.bold).isTrue()
    }

    @Test
    fun `test that textFrame ranks the font reference of the shape style below the run and above the inherited styles`() {
        val inherited = node("""<a:lstStyle><a:lvl1pPr><a:defRPr><a:solidFill><a:srgbClr val="00FF00"/></a:solidFill></a:defRPr></a:lvl1pPr></a:lstStyle>""")
        val frame = underTest.textFrameOf(
            txBody(
                "<a:bodyPr/>",
                """<a:p><a:r><a:t>styled</a:t></a:r><a:r><a:rPr><a:solidFill><a:srgbClr val="0000FF"/></a:solidFill></a:rPr><a:t>own</a:t></a:r></a:p>""",
            ),
            lstStyles = listOf(inherited),
            fontRefColor = OoxmlFixture.ACCENT1,
            fontRefFont = "Ref Face",
        )
        val runs = frame.paragraphs.single().runs

        assertThat(runs[0].style.color).isEqualTo(OoxmlFixture.ACCENT1)
        assertThat(runs[0].style.font).isEqualTo("Ref Face")
        assertThat(runs[1].style.color).isEqualTo(0xFF0000FF.toInt())
    }

    @Test
    fun `test that textFrame keeps the opacity of the font reference colour`() {
        val frame = underTest.textFrameOf(txBody("<a:bodyPr/>", "<a:p><a:r><a:t>x</a:t></a:r></a:p>"), lstStyles = emptyList(), fontRefColor = 0x00FF0000)

        assertThat(frame.paragraphs.single().runs.single().style.color).isEqualTo(0x00FF0000)
    }

    @Test
    fun `test that runStyle reads the run properties and resolves the theme font`() {
        val style = underTest.runStyle(listOf(node("""<a:rPr sz="1400" i="1" u="sng" strike="sngStrike" baseline="30000"><a:latin typeface="+mj-lt"/></a:rPr>""")))

        assertThat(style.sizePt).isEqualTo(14f)
        assertThat(style.italic).isTrue()
        assertThat(style.underline).isTrue()
        assertThat(style.strike).isTrue()
        assertThat(style.baseline).isEqualTo(1)
        assertThat(style.font).isEqualTo("Major Face")
        assertThat(style.color).isEqualTo(OoxmlFixture.DK1)
    }

    @Test
    fun `test that runStyle keeps the text size inside the range of the standard`() {
        assertThat(underTest.runStyle(listOf(node("""<a:rPr sz="2147483647"/>"""))).sizePt).isEqualTo(4000f)
        assertThat(underTest.runStyle(listOf(node("""<a:rPr sz="-100"/>"""))).sizePt).isEqualTo(1f)
    }

    @Test
    fun `test that textFrame writes the text of a run in capitals for all caps`() {
        val frame = underTest.textFrameOf(txBody("<a:bodyPr/>", """<a:p><a:r><a:rPr cap="all"/><a:t>Title</a:t></a:r></a:p>"""), lstStyles = emptyList())

        assertThat(frame.paragraphs.single().runs.single().text).isEqualTo("TITLE")
    }

    @Test
    fun `test that textFrame reads a link to an address and a link to another slide`() {
        val parser = DrawingParser(pkg, SLIDE, theme, ColorResolver(theme, emptyMap()), slideIndexOf = { part -> if (part == "/ppt/slides/slide2.xml") 1 else null })
        val frame = parser.textFrameOf(
            txBody(
                "<a:bodyPr/>",
                """<a:p><a:r><a:rPr><a:hlinkClick r:id="$webLink"/></a:rPr><a:t>web</a:t></a:r>""" +
                    """<a:r><a:rPr><a:hlinkClick r:id="$slideLink"/></a:rPr><a:t>slide</a:t></a:r>""" +
                    """<a:r><a:rPr><a:hlinkClick r:id="rMissing"/></a:rPr><a:t>broken</a:t></a:r></a:p>""",
            ),
            lstStyles = emptyList(),
        )

        assertThat(frame.paragraphs.single().runs.map { it.link })
            .containsExactly(LinkTarget.Url("https://mega.io"), LinkTarget.Slide(1), null).inOrder()
    }

    @Test
    fun `test that isHidden is true only for a shape that its file marks as hidden`() {
        assertThat(DrawingParser.isHidden(node("""<p:sp><p:nvSpPr><p:cNvPr id="1" name="a" hidden="1"/></p:nvSpPr></p:sp>"""))).isTrue()
        assertThat(DrawingParser.isHidden(node("""<p:sp><p:nvSpPr><p:cNvPr id="1" name="a"/></p:nvSpPr></p:sp>"""))).isFalse()
    }

    private fun spPr(content: String) = node("<p:spPr>$content</p:spPr>")

    private fun style(content: String) = node("<p:style>$content</p:style>")

    private fun txBody(bodyPr: String, vararg paragraphs: String) = node("<p:txBody>$bodyPr${paragraphs.joinToString("")}</p:txBody>")

    private fun node(xml: String): XmlNode =
        XmlTree.parse("""<x ${OoxmlFixture.NS}>$xml</x>""".byteInputStream()).children.first()

    private companion object {
        const val PRESENTATION = "/ppt/presentation.xml"
        const val SLIDE = "/ppt/slides/slide1.xml"
        const val THEME_PART = "/ppt/theme/theme1.xml"
    }
}

package mega.privacy.android.feature.officeviewer.ooxml.drawingml

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import mega.privacy.android.feature.officeviewer.ooxml.OoxmlFixture
import mega.privacy.android.feature.officeviewer.ooxml.XmlTree
import org.junit.jupiter.api.Test

internal class ShapeDefTest {

    @Test
    fun `test that resolve evaluates the built in names for a shape size`() {
        val path = resolve(
            """<a:pathLst><a:path><a:moveTo><a:pt x="l" y="t"/></a:moveTo><a:lnTo><a:pt x="r" y="b"/></a:lnTo>""" +
                """<a:lnTo><a:pt x="hc" y="vc"/></a:lnTo><a:lnTo><a:pt x="ss" y="ls"/></a:lnTo><a:lnTo><a:pt x="wd4" y="hd2"/></a:lnTo>""" +
                """<a:lnTo><a:pt x="ssd8" y="100"/></a:lnTo><a:close/></a:path></a:pathLst>""",
            w = 400.0, h = 200.0,
        ).single()

        assertThat(path.cmds).isEqualTo(listOf(
                PathCmd.MoveTo(0f, 0f), PathCmd.LineTo(400f, 200f), PathCmd.LineTo(200f, 100f), PathCmd.LineTo(200f, 400f),
                PathCmd.LineTo(100f, 100f), PathCmd.LineTo(25f, 100f), PathCmd.Close,
            ))
        assertThat(path.w).isEqualTo(400f)
        assertThat(path.h).isEqualTo(200f)
    }

    @Test
    fun `test that resolve evaluates the guide formulas`() {
        val formulas = linkedMapOf(
            "*/ 6 4 3" to 8f, "+- 6 4 3" to 7f, "+/ 6 4 5" to 2f, "?: 1 4 3" to 4f, "?: 0 4 3" to 3f, "?: -1 4 3" to 3f,
            "abs -6" to 6f, "max 6 4" to 6f, "min 6 4" to 4f, "mod 3 4 0" to 5f, "pin 2 9 5" to 5f, "pin 2 1 5" to 2f,
            "sqrt 49" to 7f, "val 12" to 12f, "sin 10 5400000" to 10f, "cos 10 0" to 10f, "tan 10 2700000" to 10f,
            "at2 1 1" to 2700000f, "cat2 10 1 0" to 10f, "sat2 10 0 1" to 10f,
        )
        val guides = formulas.keys.withIndex().joinToString("") { (i, f) -> """<a:gd name="g$i" fmla="$f"/>""" }
        val points = formulas.keys.indices.joinToString("") { """<a:lnTo><a:pt x="g$it" y="0"/></a:lnTo>""" }

        val path = resolve("<a:gdLst>$guides</a:gdLst><a:pathLst><a:path>$points</a:path></a:pathLst>").single()

        val got = path.cmds.map { (it as PathCmd.LineTo).x }
        for ((i, entry) in formulas.entries.withIndex()) {
            assertThat(got[i]).isEqualTo(entry.value)
        }
    }

    @Test
    fun `test that resolve gives zero for a division by zero in a formula`() {
        val path = resolve("""<a:gdLst><a:gd name="g" fmla="*/ 5 5 0"/></a:gdLst><a:pathLst><a:path><a:moveTo><a:pt x="g" y="g"/></a:moveTo></a:path></a:pathLst>""").single()

        assertThat(path.cmds).isEqualTo(listOf<PathCmd>(PathCmd.MoveTo(0f, 0f)))
    }

    @Test
    fun `test that resolve gives zero for a value that is not finite`() {
        val guides = listOf("*/ 1e308 1e308 1", "+/ 1 1 0", "val wd0", "tan 1 5400000", "foo 1 2", "")
        for (fmla in guides) {
            val path = resolve("""<a:gdLst><a:gd name="g" fmla="$fmla"/></a:gdLst><a:pathLst><a:path><a:moveTo><a:pt x="g" y="wd0"/></a:moveTo></a:path></a:pathLst>""").single()
            val move = path.cmds.single() as PathCmd.MoveTo

            assertWithMessage(fmla).that(move.x.isFinite() && move.y.isFinite()).isTrue()
        }
    }

    @Test
    fun `test that resolve uses the shape size for a path with a size of zero`() {
        val path = resolve("""<a:pathLst><a:path w="0" h="0"><a:moveTo><a:pt x="0" y="0"/></a:moveTo></a:path></a:pathLst>""", w = 400.0, h = 200.0).single()

        assertThat(path.w).isEqualTo(400f)
        assertThat(path.h).isEqualTo(200f)
    }

    @Test
    fun `test that resolve pins a value as the standard defines it`() {
        val path = resolve(
            """<a:gdLst><a:gd name="low" fmla="pin 10 5 20"/><a:gd name="high" fmla="pin 10 30 20"/><a:gd name="reversed" fmla="pin 30 25 20"/></a:gdLst>""" +
                """<a:pathLst><a:path><a:moveTo><a:pt x="low" y="high"/></a:moveTo><a:lnTo><a:pt x="reversed" y="0"/></a:lnTo></a:path></a:pathLst>""",
        ).single()

        assertThat(path.cmds).isEqualTo(listOf<PathCmd>(PathCmd.MoveTo(10f, 20f), PathCmd.LineTo(30f, 0f)))
    }

    @Test
    fun `test that resolve lets a later guide use an earlier guide`() {
        val path = resolve(
            """<a:gdLst><a:gd name="a" fmla="*/ w 1 4"/><a:gd name="b" fmla="+- a 10 0"/></a:gdLst>""" +
                """<a:pathLst><a:path><a:moveTo><a:pt x="a" y="b"/></a:moveTo></a:path></a:pathLst>""",
        ).single()

        assertThat(path.cmds).isEqualTo(listOf<PathCmd>(PathCmd.MoveTo(100f, 110f)))
    }

    @Test
    fun `test that resolve uses the adjust value of the shape in place of the default`() {
        val xml = """<a:avLst><a:gd name="adj" fmla="val 25000"/></a:avLst><a:gdLst><a:gd name="x" fmla="*/ w adj 100000"/></a:gdLst>""" +
            """<a:pathLst><a:path><a:moveTo><a:pt x="x" y="0"/></a:moveTo></a:path></a:pathLst>"""

        assertThat(resolve(xml).single().cmds).isEqualTo(listOf<PathCmd>(PathCmd.MoveTo(100f, 0f)))
        assertThat(resolve(xml, adj = mapOf("adj" to 50000f)).single().cmds).isEqualTo(listOf<PathCmd>(PathCmd.MoveTo(200f, 0f)))
    }

    @Test
    fun `test that resolve reads curves and arcs with angles in degrees`() {
        val path = resolve(
            """<a:pathLst><a:path w="100" h="50"><a:cubicBezTo><a:pt x="1" y="2"/><a:pt x="3" y="4"/><a:pt x="5" y="6"/></a:cubicBezTo>""" +
                """<a:quadBezTo><a:pt x="7" y="8"/><a:pt x="9" y="10"/></a:quadBezTo><a:arcTo wR="20" hR="10" stAng="cd4" swAng="-5400000"/></a:path></a:pathLst>""",
        ).single()

        assertThat(path.cmds).isEqualTo(listOf(PathCmd.CubicTo(1f, 2f, 3f, 4f, 5f, 6f), PathCmd.QuadTo(7f, 8f, 9f, 10f), PathCmd.ArcTo(20f, 10f, 90f, -90f)))
        assertThat(path.w).isEqualTo(100f)
        assertThat(path.h).isEqualTo(50f)
    }

    @Test
    fun `test that resolve reads the fill and stroke switches of a path`() {
        val paths = resolve(
            """<a:pathLst><a:path fill="none"><a:close/></a:path><a:path stroke="0" fill="darken"><a:close/></a:path><a:path><a:close/></a:path></a:pathLst>""",
        )

        assertThat(paths.map { it.fill }).isEqualTo(listOf(false, true, true))
        assertThat(paths.map { it.stroke }).isEqualTo(listOf(true, false, true))
        assertThat(paths.map { it.shade }).isEqualTo(listOf("none", "darken", "norm"))
    }

    @Test
    fun `test that resolve skips a command that has too few points`() {
        val path = resolve("""<a:pathLst><a:path><a:cubicBezTo><a:pt x="1" y="2"/></a:cubicBezTo><a:lnTo/><a:close/></a:path></a:pathLst>""").single()

        assertThat(path.cmds).isEqualTo(listOf<PathCmd>(PathCmd.Close))
    }

    @Test
    fun `test that PresetShapes get gives the shapes of the standard`() {
        for (name in listOf("rect", "roundRect", "ellipse", "triangle", "rightArrow", "star5", "cloud", "flowChartProcess", "wedgeRoundRectCallout")) {
            assertWithMessage(name).that(PresetShapes.get(name)).isNotNull()
        }
        assertThat(PresetShapes.get("notAShape")).isNull()
    }

    @Test
    fun `test that resolve gives the box of the shape for the preset rectangle`() {
        val path = checkNotNull(PresetShapes.get("rect")).resolve(emptyMap(), 300.0, 100.0).single()

        assertThat(path.cmds).isEqualTo(listOf(PathCmd.MoveTo(0f, 0f), PathCmd.LineTo(300f, 0f), PathCmd.LineTo(300f, 100f), PathCmd.LineTo(0f, 100f), PathCmd.Close))
        assertThat(path.fill).isTrue()
        assertThat(path.stroke).isTrue()
    }

    @Test
    fun `test that resolve takes the corner of the preset rounded rectangle from the adjust value and the short side`() {
        val shape = checkNotNull(PresetShapes.get("roundRect"))

        val default = shape.resolve(emptyMap(), 300.0, 100.0).single().cmds
        val adjusted = shape.resolve(mapOf("adj" to 50000f), 300.0, 100.0).single().cmds

        // The default corner is 16.667% of the short side.
        val start = default.first() as PathCmd.MoveTo
        assertThat(start.x).isEqualTo(0f)
        assertThat(start.y).isWithin(0.001f).of(16.667f)
        assertThat(adjusted.first()).isEqualTo(PathCmd.MoveTo(0f, 50f))
        assertThat(default.any { it is PathCmd.ArcTo }).isTrue()
    }

    private fun resolve(xml: String, adj: Map<String, Float> = emptyMap(), w: Double = 400.0, h: Double = 200.0): List<CustomPath> =
        ShapeDef.parse(XmlTree.parse("""<a:custGeom ${OoxmlFixture.NS}>$xml</a:custGeom>""".byteInputStream())).resolve(adj, w, h)
}

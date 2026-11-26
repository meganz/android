package mega.privacy.android.feature.officeviewer.ooxml.drawingml

import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import mega.privacy.android.feature.officeviewer.ooxml.XmlTree
import mega.privacy.android.feature.officeviewer.ooxml.toFiniteDoubleOrNull
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import timber.log.Timber

/**
 * A DrawingML shape definition: adjust values, guide formulas and paths, as in `a:custGeom` and
 * in the preset shape definitions of the standard. [resolve] evaluates the formulas for a shape
 * size and returns paths with plain numbers.
 */
internal class ShapeDef(
    private val adjusts: List<Pair<String, String>>,
    private val guides: List<Pair<String, String>>,
    private val paths: List<PathDef>,
) {
    class PathDef(val w: String?, val h: String?, val fill: String, val stroke: Boolean, val cmds: List<Pair<String, List<String>>>)

    /**
     * @param adj adjust values set on the shape, which replace the defaults of the definition
     * @param w shape width in EMU
     * @param h shape height in EMU
     */
    fun resolve(adj: Map<String, Float>, w: Double, h: Double): List<CustomPath> {
        val values = HashMap<String, Double>(64)
        values["w"] = w; values["h"] = h
        values["l"] = 0.0; values["t"] = 0.0; values["r"] = w; values["b"] = h
        values["hc"] = w / 2; values["vc"] = h / 2
        values["ss"] = min(w, h); values["ls"] = max(w, h)
        values["cd2"] = 10800000.0; values["cd4"] = 5400000.0; values["cd8"] = 2700000.0
        values["3cd4"] = 16200000.0; values["3cd8"] = 8100000.0; values["5cd8"] = 13500000.0; values["7cd8"] = 18900000.0

        fun rawOperand(s: String): Double {
            values[s]?.let { return it }
            s.toFiniteDoubleOrNull()?.let { return it }
            // wd2, hd4, ssd8, ...: width, height or short side divided by a number.
            val m = DIVIDED.matchEntire(s) ?: return 0.0
            val base = when (m.groupValues[1]) { "wd" -> w; "hd" -> h; else -> min(w, h) }
            return base / (m.groupValues[2].toFiniteDoubleOrNull() ?: 1.0)
        }

        // A guide formula of the file can divide by zero or overflow. Every value is made finite, so
        // that the renderers never get NaN or an infinite coordinate.
        fun operand(s: String): Double = rawOperand(s).finiteOrZero()
        fun eval(fmla: String): Double {
            val t = fmla.trim().split(WHITESPACE)
            fun a(i: Int) = operand(t.getOrElse(i) { "0" })
            return when (t[0]) {
                "val" -> a(1)
                "*/" -> a(3).let { if (it == 0.0) 0.0 else a(1) * a(2) / it }
                "+-" -> a(1) + a(2) - a(3)
                "+/" -> a(3).let { if (it == 0.0) 0.0 else (a(1) + a(2)) / it }
                "?:" -> if (a(1) > 0) a(2) else a(3)
                "abs" -> abs(a(1))
                "at2" -> Math.toDegrees(atan2(a(2), a(1))) * 60000
                "cat2" -> a(1) * cos(atan2(a(3), a(2)))
                "sat2" -> a(1) * sin(atan2(a(3), a(2)))
                "cos" -> a(1) * cos(Math.toRadians(a(2) / 60000))
                "sin" -> a(1) * sin(Math.toRadians(a(2) / 60000))
                "tan" -> a(1) * tan(Math.toRadians(a(2) / 60000))
                "max" -> max(a(1), a(2))
                "min" -> min(a(1), a(2))
                "mod" -> sqrt(a(1) * a(1) + a(2) * a(2) + a(3) * a(3))
                "pin" -> a(2).let { y -> if (y < a(1)) a(1) else if (y > a(3)) a(3) else y }
                "sqrt" -> sqrt(max(0.0, a(1)))
                else -> 0.0
            }
        }
        for ((name, fmla) in adjusts) values[name] = (adj[name]?.toDouble() ?: eval(fmla)).finiteOrZero()
        for ((name, fmla) in guides) values[name] = eval(fmla).finiteOrZero()

        return paths.map { p ->
            fun v(s: String) = operand(s).toFloat()
            val cmds = ArrayList<PathCmd>(p.cmds.size)
            for ((kind, args) in p.cmds) {
                when (kind) {
                    "moveTo" -> if (args.size >= 2) cmds.add(PathCmd.MoveTo(v(args[0]), v(args[1])))
                    "lnTo" -> if (args.size >= 2) cmds.add(PathCmd.LineTo(v(args[0]), v(args[1])))
                    "cubicBezTo" -> if (args.size >= 6) cmds.add(PathCmd.CubicTo(v(args[0]), v(args[1]), v(args[2]), v(args[3]), v(args[4]), v(args[5])))
                    "quadBezTo" -> if (args.size >= 4) cmds.add(PathCmd.QuadTo(v(args[0]), v(args[1]), v(args[2]), v(args[3])))
                    "arcTo" -> if (args.size >= 4) cmds.add(PathCmd.ArcTo(v(args[0]), v(args[1]), v(args[2]) / 60000f, v(args[3]) / 60000f))
                    "close" -> cmds.add(PathCmd.Close)
                }
            }
            // A path without its own size, or with a size of zero, uses the shape's coordinates.
            CustomPath(
                w = p.w?.let { operand(it).toFloat() }?.takeIf { it > 0f } ?: w.toFloat(),
                h = p.h?.let { operand(it).toFloat() }?.takeIf { it > 0f } ?: h.toFloat(),
                cmds = cmds,
                fill = p.fill != "none",
                stroke = p.stroke,
                shade = p.fill,
            )
        }
    }

    companion object {
        private val DIVIDED = Regex("(wd|hd|ssd)(\\d+)")
        private val WHITESPACE = Regex("\\s+")

        /** Reads the `avLst`, `gdLst` and `pathLst` children of [node] (an `a:custGeom` or a preset definition). */
        fun parse(node: XmlNode): ShapeDef {
            fun guides(list: String) = node.child(list)?.children("gd").orEmpty().mapNotNull { gd ->
                val name = gd.attr("name") ?: return@mapNotNull null
                name to (gd.attr("fmla") ?: return@mapNotNull null)
            }
            val paths = node.child("pathLst")?.children("path").orEmpty().map { p ->
                val cmds = p.children.map { c ->
                    c.name to when (c.name) {
                        "arcTo" -> listOf(c.attr("wR") ?: "0", c.attr("hR") ?: "0", c.attr("stAng") ?: "0", c.attr("swAng") ?: "0")
                        else -> c.children("pt").flatMap { listOf(it.attr("x") ?: "0", it.attr("y") ?: "0") }
                    }
                }
                PathDef(p.attr("w"), p.attr("h"), p.attr("fill") ?: "norm", p.attr("stroke").let { it != "0" && it != "false" }, cmds)
            }
            return ShapeDef(guides("avLst"), guides("gdLst"), paths)
        }
    }
}

/**
 * The preset shapes of the standard (`prstGeom`), read once from the definitions bundled as a
 * resource. The first [get] reads and parses 262 KB, so it must run off the main thread, as all
 * reading and drawing of a file does.
 */
internal object PresetShapes {
    private val all: Map<String, ShapeDef> by lazy {
        val stream = PresetShapes::class.java.getResourceAsStream(RESOURCE)
        if (stream == null) {
            Timber.e("Preset shape definitions are missing from the APK")
            return@lazy emptyMap()
        }
        try {
            stream.use { XmlTree.parse(it) }.children.associate { it.name to ShapeDef.parse(it) }
        } catch (e: Exception) {
            Timber.e(e, "Preset shape definitions cannot be read")
            emptyMap()
        }
    }

    fun get(name: String): ShapeDef? = all[name]
}

private fun Double.finiteOrZero(): Double = if (isFinite()) this else 0.0

private const val RESOURCE = "/mega/privacy/android/feature/officeviewer/ooxml/presetShapeDefinitions.xml"

package mega.privacy.android.feature.officeviewer.ooxml.drawingml

import mega.privacy.android.feature.officeviewer.ooxml.XmlNode
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Theme colours, fonts and the style matrix of a DrawingML theme part.
 *
 * @param part The name of the theme part. The relationship ids of the pictures in the style matrix
 * resolve against it. Null when the file has no theme.
 */
internal class Theme(root: XmlNode?, val part: String? = null) {
    val colors: Map<String, Int>
    val majorFont: String
    val minorFont: String
    val fillStyles: List<XmlNode>
    val lineStyles: List<XmlNode>
    val bgFillStyles: List<XmlNode>

    init {
        val elements = root?.child("themeElements")
        val scheme = elements?.child("clrScheme")
        val map = HashMap<String, Int>()
        scheme?.children?.forEach { slot ->
            val c = slot.children.firstOrNull() ?: return@forEach
            val argb = when (c.name) {
                "srgbClr" -> parseHex(c.attr("val"))
                "sysClr" -> parseHex(c.attr("lastClr") ?: if (c.attr("val") == "window") "FFFFFF" else "000000")
                else -> null
            }
            if (argb != null) map[slot.name] = argb
        }
        colors = map
        val fonts = elements?.child("fontScheme")
        majorFont = fonts?.path("majorFont", "latin")?.attr("typeface") ?: "Calibri Light"
        minorFont = fonts?.path("minorFont", "latin")?.attr("typeface") ?: "Calibri"
        val fmt = elements?.child("fmtScheme")
        fillStyles = fmt?.child("fillStyleLst")?.children.orEmpty()
        lineStyles = fmt?.child("lnStyleLst")?.children.orEmpty()
        bgFillStyles = fmt?.child("bgFillStyleLst")?.children.orEmpty()
    }

    /** Returns [majorFont] or [minorFont] for a theme font reference (`+mj-lt`, `+mn-lt`), [typeface] for any other name, and null for null. */
    fun font(typeface: String?): String? = when {
        typeface == null -> null
        typeface.startsWith("+mj") -> majorFont
        typeface.startsWith("+mn") -> minorFont
        else -> typeface
    }

    companion object {
        fun parseHex(hex: String?): Int? {
            if (hex == null || hex.length != 6 || !hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
            return 0xFF000000.toInt() or hex.toInt(16)
        }
    }
}

/**
 * Resolves DrawingML colour elements, with the slide master's colour map (bg1 to lt1 and so on)
 * and the placeholder colour `phClr` of a style reference.
 */
internal class ColorResolver(
    private val theme: Theme,
    private val colorMap: Map<String, String>,
) {
    fun withMap(map: Map<String, String>?) = if (map == null) this else ColorResolver(theme, colorMap + map)

    /** [node] is a colour element (srgbClr, schemeClr, ...) or an element that holds one. */
    fun resolve(node: XmlNode?, phClr: Int? = null): Int? {
        if (node == null) return null
        val c = if (node.name in COLOR_ELEMENTS) node else node.children.firstOrNull { it.name in COLOR_ELEMENTS } ?: return null
        var argb: Int = when (c.name) {
            "srgbClr" -> Theme.parseHex(c.attr("val"))
            "schemeClr" -> scheme(c.attr("val"), phClr)
            "sysClr" -> Theme.parseHex(c.attr("lastClr") ?: if (c.attr("val") == "window") "FFFFFF" else "000000")
            "prstClr" -> PRESET[c.attr("val")]
            "scrgbClr" -> {
                fun p(n: String) = ((c.intAttr(n) ?: 0) / 100000f).coerceIn(0f, 1f)
                rgb(linToSrgb(p("r")), linToSrgb(p("g")), linToSrgb(p("b")))
            }
            "hslClr" -> hslToArgb(
                (c.intAttr("hue") ?: 0) / 60000f,
                ((c.intAttr("sat") ?: 0) / 100000f).coerceIn(0f, 1f),
                ((c.intAttr("lum") ?: 0) / 100000f).coerceIn(0f, 1f),
            )
            else -> null
        } ?: return null
        // Luminance and saturation modifiers that follow each other work on one HSL value. Going
        // through 8-bit RGB between them would shift the result by one level.
        var hsl: FloatArray? = null
        fun flush() {
            hsl?.let { argb = (argb and 0xFF000000.toInt()) or (hslToArgb(it[0], it[1], it[2]) and 0xFFFFFF) }
            hsl = null
        }
        for (m in c.children) {
            val v = m.intAttr("val")?.div(100000f)
            if (v != null && m.name in HSL_MODIFIERS) {
                val value = hsl ?: argbToHsl(argb).also { hsl = it }
                when (m.name) {
                    "lumMod" -> value[2] = (value[2] * v).coerceIn(0f, 1f)
                    "lumOff" -> value[2] = (value[2] + v).coerceIn(0f, 1f)
                    "satMod" -> value[1] = (value[1] * v).coerceIn(0f, 1f)
                }
            } else {
                flush()
                argb = applyModifier(argb, m)
            }
        }
        flush()
        return argb
    }

    fun scheme(name: String?, phClr: Int? = null): Int? {
        if (name == null) return null
        if (name == "phClr") return phClr
        val mapped = colorMap[name] ?: DEFAULT_MAP[name] ?: name
        return theme.colors[mapped] ?: theme.colors[name]
    }

    private fun applyModifier(argb: Int, m: XmlNode): Int {
        val v = (m.intAttr("val") ?: return argb) / 100000f
        val a = (argb ushr 24) and 0xFF
        return when (m.name) {
            "alpha" -> ((v * 255).roundToInt().coerceIn(0, 255) shl 24) or (argb and 0xFFFFFF)
            // Tint and shade work on linear RGB, which is why a 75% tint of black is mid grey.
            "tint", "shade" -> {
                fun ch(shift: Int): Int {
                    val lin = srgbToLin(((argb shr shift) and 0xFF) / 255f)
                    val out = if (m.name == "tint") lin * v + (1 - v) else lin * v
                    return (linToSrgb(out.coerceIn(0f, 1f)) * 255).roundToInt().coerceIn(0, 255)
                }
                (a shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
            }
            else -> argb
        }
    }

    companion object {
        private val HSL_MODIFIERS = setOf("lumMod", "lumOff", "satMod")
        val COLOR_ELEMENTS = setOf("srgbClr", "schemeClr", "sysClr", "prstClr", "scrgbClr", "hslClr")
        private val DEFAULT_MAP = mapOf("bg1" to "lt1", "tx1" to "dk1", "bg2" to "lt2", "tx2" to "dk2")
        private val PRESET = mapOf(
            "black" to 0xFF000000.toInt(), "white" to 0xFFFFFFFF.toInt(), "red" to 0xFFFF0000.toInt(),
            "green" to 0xFF008000.toInt(), "blue" to 0xFF0000FF.toInt(), "yellow" to 0xFFFFFF00.toInt(),
            "gray" to 0xFF808080.toInt(), "orange" to 0xFFFFA500.toInt(),
        )

        fun mapFrom(node: XmlNode?): Map<String, String> = node?.attrs ?: emptyMap()

        private fun rgb(r: Float, g: Float, b: Float): Int {
            fun channel(c: Float) = (c * 255).roundToInt().coerceIn(0, 255)
            return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
        }

        private fun srgbToLin(c: Float) = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

        private fun linToSrgb(c: Float) = if (c <= 0.0031308f) 12.92f * c else (1.055f * c.pow(1 / 2.4f) - 0.055f)

        fun argbToHsl(argb: Int): FloatArray {
            val r = ((argb shr 16) and 0xFF) / 255f
            val g = ((argb shr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val l = (max + min) / 2
            if (max == min) return floatArrayOf(0f, 0f, l)
            val d = max - min
            val s = if (l > 0.5f) d / (2 - max - min) else d / (max + min)
            val h = when (max) {
                r -> ((g - b) / d + (if (g < b) 6 else 0))
                g -> ((b - r) / d + 2)
                else -> ((r - g) / d + 4)
            } * 60f
            return floatArrayOf(h, s, l)
        }

        fun hslToArgb(h: Float, s: Float, l: Float): Int {
            if (s == 0f) return rgb(l, l, l)
            val q = if (l < 0.5f) l * (1 + s) else l + s - l * s
            val p = 2 * l - q
            fun hue(tIn: Float): Float {
                var t = tIn
                if (t < 0) t += 1
                if (t > 1) t -= 1
                return when {
                    t < 1f / 6 -> p + (q - p) * 6 * t
                    t < 1f / 2 -> q
                    t < 2f / 3 -> p + (q - p) * (2f / 3 - t) * 6
                    else -> p
                }
            }
            // A hue of the file can be any number of degrees, also negative.
            val hn = ((h % 360f) + 360f) % 360f / 360f
            return rgb(hue(hn + 1f / 3), hue(hn), hue(hn - 1f / 3))
        }
    }
}

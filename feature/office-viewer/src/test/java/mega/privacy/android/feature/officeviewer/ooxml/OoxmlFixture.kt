package mega.privacy.android.feature.officeviewer.ooxml

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Builds a small OOXML package in a temporary file, so that a reader test states the XML it
 * reads next to what it expects. Part names and relationship targets are absolute ("/word/x.xml").
 */
internal class OoxmlFixture(mainPart: String) {
    private val parts = LinkedHashMap<String, ByteArray>()
    private val relationships = LinkedHashMap<String, MutableList<String>>()
    private var nextId = 1

    init {
        rel("/", "officeDocument", mainPart)
    }

    fun part(name: String, xml: String) = apply { parts[name.removePrefix("/")] = xml.toByteArray() }

    fun bytes(name: String, data: ByteArray) = apply { parts[name.removePrefix("/")] = data }

    /** Adds a relationship of [source] ("/" for the package) and returns its id. */
    fun rel(source: String, type: String, target: String, external: Boolean = false, id: String = "rAuto${nextId++}"): String {
        val mode = if (external) """ TargetMode="External"""" else ""
        relationships.getOrPut(source) { ArrayList() }
            .add("""<Relationship Id="$id" Type="$RELATIONSHIP_TYPE/$type" Target="$target"$mode/>""")
        return id
    }

    /** Adds the part [target] and a relationship of [type] from [source] to it. Returns the relationship id. */
    fun linked(source: String, type: String, target: String, xml: String, id: String = "rAuto${nextId++}"): String {
        part(target, xml)
        return rel(source, type, target, id = id)
    }

    fun file(): File {
        val file = File.createTempFile("fixture", ".zip").apply { deleteOnExit() }
        ZipOutputStream(file.outputStream()).use { zip ->
            fun entry(name: String, data: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
            for ((source, list) in relationships) {
                val dir = source.substringBeforeLast('/', "").removePrefix("/")
                val name = source.substringAfterLast('/')
                val path = (if (dir.isEmpty()) "" else "$dir/") + "_rels/$name.rels"
                entry(path, """<Relationships xmlns="$PACKAGE_RELATIONSHIPS">${list.joinToString("")}</Relationships>""".toByteArray())
            }
            for ((name, data) in parts) entry(name, data)
        }
        return file
    }

    companion object {
        private const val PACKAGE_RELATIONSHIPS = "http://schemas.openxmlformats.org/package/2006/relationships"
        private const val RELATIONSHIP_TYPE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

        /** The namespace declarations of the prefixes the fixtures use, for a root element. */
        const val NS =
            """xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """ +
                """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
                """xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" """ +
                """xmlns:c="http://schemas.openxmlformats.org/drawingml/2006/chart" """ +
                """xmlns:m="http://schemas.openxmlformats.org/officeDocument/2006/math" """ +
                """xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture" """ +
                """xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """ +
                """xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" """ +
                """xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006""""

        /** SpreadsheetML parts use a default namespace. */
        const val SHEET_NS =
            """xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships""""

        /** A theme whose colours and fonts differ from every default of the readers. */
        const val THEME =
            """<a:theme $NS><a:themeElements><a:clrScheme name="t">""" +
                """<a:dk1><a:sysClr val="windowText" lastClr="111111"/></a:dk1><a:lt1><a:sysClr val="window" lastClr="EEEEEE"/></a:lt1>""" +
                """<a:dk2><a:srgbClr val="222222"/></a:dk2><a:lt2><a:srgbClr val="DDDDDD"/></a:lt2>""" +
                """<a:accent1><a:srgbClr val="FF0000"/></a:accent1><a:accent2><a:srgbClr val="00FF00"/></a:accent2>""" +
                """<a:accent3><a:srgbClr val="0000FF"/></a:accent3><a:accent4><a:srgbClr val="FFFF00"/></a:accent4>""" +
                """<a:accent5><a:srgbClr val="FF00FF"/></a:accent5><a:accent6><a:srgbClr val="00FFFF"/></a:accent6>""" +
                """<a:hlink><a:srgbClr val="0563C1"/></a:hlink><a:folHlink><a:srgbClr val="954F72"/></a:folHlink></a:clrScheme>""" +
                """<a:fontScheme name="t"><a:majorFont><a:latin typeface="Major Face"/></a:majorFont><a:minorFont><a:latin typeface="Minor Face"/></a:minorFont></a:fontScheme>""" +
                """<a:fmtScheme name="t"><a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill>""" +
                """<a:solidFill><a:schemeClr val="phClr"><a:lumMod val="50000"/></a:schemeClr></a:solidFill></a:fillStyleLst>""" +
                """<a:lnStyleLst><a:ln w="6350"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:prstDash val="solid"/></a:ln>""" +
                """<a:ln w="25400"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:prstDash val="dash"/></a:ln></a:lnStyleLst>""" +
                """<a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme>""" +
                """</a:themeElements></a:theme>"""

        const val DK1 = 0xFF111111.toInt()
        const val LT1 = 0xFFEEEEEE.toInt()
        const val ACCENT1 = 0xFFFF0000.toInt()
        const val ACCENT2 = 0xFF00FF00.toInt()
    }
}

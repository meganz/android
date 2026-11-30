package mega.privacy.android.feature.officeviewer.ooxml

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.FilterInputStream
import java.io.InputStream
import java.util.concurrent.CancellationException

/**
 * A small element tree. Names are local names, so that transitional and strict OOXML read the
 * same. Attributes in the relationships namespace keep an "r:" prefix (`r:id`, `r:embed`),
 * because elements such as `p:sldId` have both `id` and `r:id`.
 */
internal class XmlNode(
    val name: String,
    val attrs: Map<String, String>,
) {
    val children = ArrayList<XmlNode>(2)
    private var textBuilder: StringBuilder? = null

    val text: String get() = textBuilder?.toString() ?: ""

    /** The length of [text], without building the string. */
    val textLength: Int get() = textBuilder?.length ?: 0

    internal fun appendText(text: String) {
        (textBuilder ?: StringBuilder().also { textBuilder = it }).append(text)
    }

    fun attr(name: String): String? = attrs[name]

    fun child(name: String): XmlNode? = children.firstOrNull { it.name == name }

    fun children(name: String): List<XmlNode> = children.filter { it.name == name }

    /** The first descendant reached by following [names] as child names. */
    fun path(vararg names: String): XmlNode? {
        var node: XmlNode? = this
        for (n in names) node = node?.child(n) ?: return null
        return node
    }

    fun firstDescendant(name: String): XmlNode? {
        for (c in children) {
            if (c.name == name) return c
            c.firstDescendant(name)?.let { return it }
        }
        return null
    }

    fun descendants(name: String, out: MutableList<XmlNode> = ArrayList()): List<XmlNode> {
        for (c in children) {
            if (c.name == name) out.add(c)
            c.descendants(name, out)
        }
        return out
    }

    fun intAttr(name: String): Int? = attrs[name]?.toIntOrNull()
    fun longAttr(name: String): Long? = attrs[name]?.toLongOrNull()

    /** OOXML booleans: absent element = false, `<b/>` = true, `val="0|false|off|none"` = false. */
    fun boolVal(default: Boolean = true): Boolean = when (attrs["val"]) {
        null -> default
        "0", "false", "off", "none" -> false
        else -> true
    }

    override fun toString(): String = "<$name ${attrs}>"
}

/**
 * A number from file content. "NaN" and values that overflow to infinity are not numbers here,
 * because one such value in a size or position would make every calculation after it NaN or infinite.
 */
internal fun String.toFiniteFloatOrNull(): Float? = toFloatOrNull()?.takeIf { it.isFinite() }

/** As [toFiniteFloatOrNull], for a double. */
internal fun String.toFiniteDoubleOrNull(): Double? = toDoubleOrNull()?.takeIf { it.isFinite() }

/** Receives the events of [XmlEvents.parse] for one part. Element names are local names. */
internal interface XmlEventHandler {
    fun startElement(name: String, attributes: XmlAttributes)
    fun characters(text: String)
    fun endElement(name: String)
}

/**
 * The attributes of the element that is starting. They are valid only during the call. The key
 * of an attribute is its local name, with an "r:" prefix when it is in the relationships namespace.
 */
internal interface XmlAttributes {
    val length: Int
    fun key(index: Int): String
    fun value(index: Int): String

    /** The value of the attribute with [key], or null. */
    fun value(key: String): String? {
        for (i in 0 until length) if (key(i) == key) return value(i)
        return null
    }

    fun toMap(): Map<String, String> {
        if (length == 0) return emptyMap()
        val map = HashMap<String, String>(length * 2)
        for (i in 0 until length) map[key(i)] = value(i)
        return map
    }
}

/**
 * Parses the XML of a part and sends each element and each text to the handler.
 *
 * The parser is the pull parser of the platform, which is written in Java. The SAX parser of
 * Android is not used: it is native code, and it keeps a JNI reference for every distinct name in
 * a document until the parser is garbage collected. A part with many names, or many parts read in
 * sequence, can fill the JNI reference table, and then the app process crashes.
 */
internal object XmlEvents {

    private val factory: XmlPullParserFactory by lazy {
        XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
    }

    /**
     * @throws OoxmlException.Malformed for XML that is not well formed, and for a DOCTYPE: OOXML
     *   parts never have one, and without a DOCTYPE there are no entities to expand or to fetch
     * @throws OoxmlException.TooLarge for more elements, levels or attributes than [limits] allow
     */
    fun parse(input: InputStream, limits: PackageLimits, handler: XmlEventHandler) {
        val parser = factory.newPullParser()
        val attributes = object : XmlAttributes {
            override val length: Int get() = parser.attributeCount
            override fun key(index: Int): String {
                val name = parser.getAttributeName(index)
                return if (parser.getAttributeNamespace(index) in relationshipNamespaces) "r:$name" else name
            }

            override fun value(index: Int): String = parser.getAttributeValue(index)
        }
        var elements = 0
        try {
            parser.setInput(XmlTagGuard(input, limits.maxXmlAttributes), null)
            while (true) {
                val token = try {
                    parser.nextToken()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: RuntimeException) {
                    // For some input that is not XML, the parser throws an IndexOutOfBoundsException or a NullPointerException instead of an XmlPullParserException.
                    throw XmlPullParserException(e.javaClass.simpleName)
                }
                when (token) {
                    XmlPullParser.START_TAG -> {
                        if (++elements > limits.maxXmlNodes) throw OoxmlException.TooLarge("XML with more than ${limits.maxXmlNodes} elements")
                        if (parser.depth > limits.maxXmlDepth) throw OoxmlException.TooLarge("XML nested deeper than ${limits.maxXmlDepth}")
                        if (parser.attributeCount > limits.maxXmlAttributes) throw OoxmlException.TooLarge(
                            "XML element with more than ${limits.maxXmlAttributes} attributes"
                        )
                        if (elements and 0x3FF == 0) checkCancelled()
                        handler.startElement(parser.name, attributes)
                    }

                    XmlPullParser.END_TAG -> handler.endElement(parser.name)
                    XmlPullParser.TEXT, XmlPullParser.CDSECT -> handler.characters(parser.text)
                    // A reference to one of the five entities of XML or to a character. Any other entity would need a DOCTYPE.
                    XmlPullParser.ENTITY_REF -> handler.characters(
                        parser.text ?: throw XmlPullParserException("entity ${parser.name}")
                    )

                    XmlPullParser.DOCDECL -> throw XmlPullParserException("DOCTYPE")
                    XmlPullParser.END_DOCUMENT -> return
                }
            }
        } catch (e: XmlPullParserException) {
            // The parser wraps the exceptions of the input stream, so a CancellationException or an OoxmlException from a package limit is found in the causes and rethrown.
            generateSequence<Throwable>(e) { it.cause ?: (it as? XmlPullParserException)?.detail }
                .take(MAX_CAUSES)
                .firstOrNull { it is CancellationException || it is OoxmlException }
                ?.let { throw it }
            throw OoxmlException.Malformed(null, e)
        }
    }

    private const val MAX_CAUSES = 8

    private val relationshipNamespaces = setOf(
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
        "http://purl.oclc.org/ooxml/officeDocument/relationships",
    )
}

/**
 * Counts the attributes of each start tag in the bytes on their way to the parser, and throws
 * [OoxmlException.TooLarge] when a tag has more than [maxAttributes]. The parser itself can count
 * the attributes of a tag only after it has read the tag, and its read time grows with the square
 * of that count.
 *
 * The count is the number of quoted values in the tag. The guard tracks only the syntax that the
 * count needs: tags, quotes, comments, CDATA sections and processing instructions, in UTF-8 and UTF-16.
 */
private class XmlTagGuard(input: InputStream, private val maxAttributes: Int) :
    FilterInputStream(input) {
    private var head: ByteArray? = null
    private var headPosition = 0
    private var twoBytes = false
    private var lowByteFirst = true
    private var firstOfPair = -1
    private var state = TEXT
    private var quote = 0
    private var attributes = 0
    private var last = 0
    private var beforeLast = 0

    override fun markSupported() = false

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) <= 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val first = head ?: sniff().also { head = it }
        val count = if (headPosition < first.size) {
            minOf(len, first.size - headPosition).also {
                System.arraycopy(
                    first,
                    headPosition,
                    b,
                    off,
                    it
                ); headPosition += it
            }
        } else {
            super.read(b, off, len)
        }
        for (i in off until off + count) unit(b[i].toInt() and 0xFF)
        return count
    }

    /** Reads the first bytes, which say whether a character is one byte (UTF-8) or two (UTF-16). */
    private fun sniff(): ByteArray {
        val bytes = ByteArray(4)
        var size = 0
        while (size < 4) {
            val n = `in`.read(bytes, size, 4 - size)
            if (n <= 0) break
            size += n
        }
        fun at(i: Int) = if (i < size) bytes[i].toInt() and 0xFF else -1
        when {
            // UTF-32 uses four bytes for a character. OOXML does not allow UTF-32, and the attribute count does not support it.
            (at(0) == 0 && at(1) == 0) || (at(2) == 0 && at(3) == 0 && (at(0) == 0xFF || at(0) == 0x3C)) -> throw OoxmlException.Malformed(
                null,
                IllegalStateException("UTF-32")
            )

            (at(0) == 0xFF && at(1) == 0xFE) || (at(0) == 0x3C && at(1) == 0) -> {
                twoBytes = true; lowByteFirst = true
            }

            (at(0) == 0xFE && at(1) == 0xFF) || (at(0) == 0 && at(1) == 0x3C) -> {
                twoBytes = true; lowByteFirst = false
            }
        }
        return bytes.copyOf(size)
    }

    private fun unit(byte: Int) {
        if (!twoBytes) return character(byte)
        if (firstOfPair < 0) {
            firstOfPair = byte; return
        }
        val low = if (lowByteFirst) firstOfPair else byte
        val high = if (lowByteFirst) byte else firstOfPair
        firstOfPair = -1
        // A character past the first 256 is never one that the count looks for.
        character(if (high == 0) low else OTHER)
    }

    private fun character(c: Int) {
        when (state) {
            TEXT -> if (c == '<'.code) state = OPEN
            OPEN -> when (c) {
                '!'.code -> state = BANG
                '?'.code -> return enterSection(INSTRUCTION)
                '>'.code -> state = TEXT
                else -> {
                    attributes = 0
                    state = TAG
                }
            }

            BANG -> when (c) {
                '-'.code -> state = BANG_DASH
                '['.code -> return enterSection(CDATA)
                else -> {
                    attributes = 0
                    state = TAG
                }
            }

            BANG_DASH -> if (c == '-'.code) {
                return enterSection(COMMENT)
            } else {
                attributes = 0
                state = TAG
            }

            TAG -> when (c) {
                '"'.code, '\''.code -> {
                    if (++attributes > maxAttributes) throw OoxmlException.TooLarge("XML start tag with more than $maxAttributes attributes")
                    quote = c
                    state = QUOTE
                }

                '>'.code -> state = TEXT
            }

            QUOTE -> if (c == quote) state = TAG
            COMMENT -> if (c == '>'.code && last == '-'.code && beforeLast == '-'.code) state = TEXT
            CDATA -> if (c == '>'.code && last == ']'.code && beforeLast == ']'.code) state = TEXT
            INSTRUCTION -> if (c == '>'.code && last == '?'.code) state = TEXT
        }
        beforeLast = last
        last = c
    }

    /**
     * Starts a comment, a CDATA section or a processing instruction. Clears last and beforeLast so
     * that the characters that open the section cannot also close it, because the parser reads
     * "<!-->" as a comment that has not ended.
     */
    private fun enterSection(section: Int) {
        state = section
        last = 0
        beforeLast = 0
    }

    private companion object {
        const val TEXT = 0
        const val OPEN = 1
        const val BANG = 2
        const val TAG = 3
        const val QUOTE = 4
        const val COMMENT = 5
        const val CDATA = 6
        const val INSTRUCTION = 7
        const val BANG_DASH = 8
        const val OTHER = 0x100
    }
}

/** Reads an XML part into a tree of [XmlNode]. */
internal object XmlTree {

    fun parse(input: InputStream, limits: PackageLimits = PackageLimits()): XmlNode {
        val handler = TreeHandler()
        XmlEvents.parse(input, limits, handler)
        return resolveAlternateContent(handler.root ?: XmlNode("empty", emptyMap()))
    }

    /**
     * `mc:AlternateContent` is replaced by the children of its `mc:Fallback`, or of its first
     * `mc:Choice` when there is no fallback. The fallback uses only elements every reader knows.
     */
    private fun resolveAlternateContent(node: XmlNode): XmlNode {
        if (node.children.none { it.name == "AlternateContent" }) {
            node.children.forEach { resolveAlternateContent(it) }
            return node
        }
        val replaced = ArrayList<XmlNode>(node.children.size)
        for (c in node.children) {
            if (c.name == "AlternateContent") {
                val choice = c.child("Choice")
                val fallback = c.child("Fallback")
                val uri = choice?.firstDescendant("graphicData")?.attr("uri").orEmpty()
                val choiceFirst = CHOICE_FIRST.any { uri.contains(it) }
                val pick = if (choiceFirst) choice else fallback ?: choice
                pick?.children?.forEach { replaced.add(resolveAlternateContent(it)) }
                if (choiceFirst && fallback != null) {
                    replaced.add(
                        XmlNode(
                            "mcFallback",
                            emptyMap()
                        ).also { holder ->
                            fallback.children.forEach {
                                holder.children.add(
                                    resolveAlternateContent(it)
                                )
                            }
                        })
                }
            } else {
                replaced.add(resolveAlternateContent(c))
            }
        }
        node.children.clear()
        node.children.addAll(replaced)
        return node
    }

    private class TreeHandler : XmlEventHandler {
        var root: XmlNode? = null
        private val stack = ArrayDeque<XmlNode>()

        override fun startElement(name: String, attributes: XmlAttributes) {
            val node = XmlNode(name, attributes.toMap())
            stack.lastOrNull()?.children?.add(node) ?: run { if (root == null) root = node }
            stack.addLast(node)
        }

        override fun endElement(name: String) {
            stack.removeLastOrNull()
        }

        override fun characters(text: String) {
            val node = stack.lastOrNull() ?: return
            // Only TEXT_ELEMENTS keep their text, so that the whitespace between elements does not use memory.
            if (node.name in TEXT_ELEMENTS) node.appendText(text)
        }
    }

    /**
     * Kinds of drawing, identified by a substring of their `graphicData` uri, that are read from the Choice of an
     * `mc:AlternateContent`. A chart of the Office 2016 kind ("chartex") exists only in the Choice,
     * and the Fallback of a shape or a group of shapes of a Word document is the older VML form.
     * The Fallback (often a picture of the chart) is kept after the Choice in an `mcFallback`
     * element, for readers that cannot build the drawing.
     */
    private val CHOICE_FIRST = listOf("chartex", "wordprocessingShape", "wordprocessingGroup")

    /** Elements whose text is kept. The text of all other elements is dropped. */
    private val TEXT_ELEMENTS = setOf(
        "t",
        "instrText",
        "delText",
        "v",
        "col",
        "row",
        "colOff",
        "rowOff",
        "f",
        "formatCode",
        "separator",
        "posOffset",
        "align",
        "tableStyleId",
        "pt",
        "pctWidth",
        "pctHeight",
        "text"
    )
}

package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import mega.privacy.android.feature.officeviewer.ooxml.OoxmlException
import mega.privacy.android.feature.officeviewer.ooxml.PackageLimits
import mega.privacy.android.feature.officeviewer.ooxml.XmlAttributes
import mega.privacy.android.feature.officeviewer.ooxml.XmlEventHandler
import mega.privacy.android.feature.officeviewer.ooxml.XmlEvents
import mega.privacy.android.feature.officeviewer.ooxml.readingOoxml
import java.io.InputStream

/**
 * Streams the shared strings part of a workbook into a list, without a tree of its elements.
 * Excel keeps every text of every sheet in this part, so it has one string for each different
 * text of the workbook: a tree of half a million strings does not fit in the heap of a phone.
 *
 * The text of a string is its `t` element, or the `t` elements of its runs (`r`) one after the
 * other. The phonetic reading (`rPh`) is not shown by Excel and is left out.
 *
 * @param maxBytes the memory, as estimated, that the strings may take; the strings after it are
 *   not read and [truncated] is true
 * @param maxChars the most characters of one string that are kept
 */
internal class SharedStringsReader(private val maxBytes: Long, private val maxChars: Int) : XmlEventHandler {

    private val items = ArrayList<String>()

    val strings: List<String> get() = items

    /** What [strings] take in memory, as estimated from the objects that hold them. */
    var estimatedBytes = 0L
        private set

    /** True when the strings took more than [maxBytes] and the strings after that point were not read, or when the part is damaged after the strings that were read. */
    var truncated = false
        private set

    private val path = ArrayList<String>()
    private var text: StringBuilder? = null
    private var direct: String? = null
    private val runs = StringBuilder()

    /**
     * Reads the strings of [input]. A damaged part keeps the strings before the damage, as Excel
     * does when it repairs a file, so that most cells still show their text.
     *
     * @throws OoxmlException.TooLarge when the device has not enough memory
     */
    fun read(input: InputStream, limits: PackageLimits) {
        try {
            readingOoxml {
                try {
                    XmlEvents.parse(input, limits.copy(maxXmlNodes = Int.MAX_VALUE), this)
                } catch (e: StopReading) {
                    truncated = true
                }
            }
        } catch (e: OoxmlException.Malformed) {
            truncated = true
        }
    }

    override fun startElement(name: String, attributes: XmlAttributes) {
        path.add(name)
        when {
            name == "si" && path.size == 2 -> {
                direct = null
                runs.setLength(0)
            }
            name == "t" && isStringText() -> text = StringBuilder()
        }
    }

    override fun characters(text: String) {
        val builder = this.text ?: return
        // Keep at most `maxChars` characters of a string, so that one hostile string does not fill the heap.
        if (builder.length < maxChars) builder.append(text, 0, minOf(text.length, maxChars - builder.length))
    }

    override fun endElement(name: String) {
        if (name == "t" && text != null) {
            val value = text.toString()
            text = null
            if (path.size == 3) {
                if (direct == null) direct = value
            } else if (runs.length < maxChars) {
                runs.append(value, 0, minOf(value.length, maxChars - runs.length))
            }
        } else if (name == "si" && path.size == 2) {
            if (estimatedBytes >= maxBytes) throw StopReading()
            val value = decode(direct ?: runs.toString())
            items.add(value)
            estimatedBytes += ObjectSizes.REFERENCE_BYTES + ObjectSizes.textBytes(value)
        }
        path.removeAt(path.size - 1)
    }

    /** True for a `t` directly in a string, or in a run of a string. */
    private fun isStringText(): Boolean =
        (path.size == 3 && path[1] == "si") || (path.size == 4 && path[1] == "si" && path[2] == "r")

    private class StopReading : RuntimeException()

    companion object {
        /** Turns the escapes that Excel writes for characters XML cannot hold, such as `_x000D_`, into those characters. */
        fun decode(s: String): String {
            if (!s.contains("_x")) return s
            return ESCAPE.replace(s) { it.groupValues[1].toInt(16).toChar().toString() }
        }

        private val ESCAPE = Regex("_x([0-9A-Fa-f]{4})_")
    }
}

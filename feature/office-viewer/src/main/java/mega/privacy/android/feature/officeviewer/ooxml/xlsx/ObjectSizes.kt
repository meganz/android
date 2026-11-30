package mega.privacy.android.feature.officeviewer.ooxml.xlsx

/**
 * The memory of the objects that hold the content of a workbook, on ART with compressed references.
 * The readers add these values to stop before the content of a large workbook fills the heap.
 */
internal object ObjectSizes {

    /**
     * The memory of [text] as a [String]. ART stores a string with one byte for each character only
     * when all characters are ASCII from 1 to 127, and with two bytes for each character otherwise.
     */
    fun textBytes(text: String): Int {
        for (char in text) if (char.code !in 1..0x7F) return STRING_BYTES + 2 * text.length
        return STRING_BYTES + text.length
    }

    /** An [XCell], in bytes: header, column, style, text reference and number. */
    const val CELL_BYTES = 32

    /** An [XRow] and the header of its array of cells, in bytes. */
    const val ROW_BYTES = 32

    /** A reference to an object, in bytes. */
    const val REFERENCE_BYTES = 4

    /** A [String] and the header of its characters, in bytes. */
    const val STRING_BYTES = 40
}

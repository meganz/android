package mega.privacy.android.domain.entity.texteditor

/**
 * How the bytes of a text file should be turned into text.
 *
 * @property charsetName the charset to decode with
 * @property bomLength bytes of byte order mark to skip, which would otherwise show as a stray
 * character at the start of the text
 */
data class TextEncoding(
    val charsetName: String,
    val bomLength: Int = 0,
) {
    companion object {
        val Utf8 = TextEncoding("UTF-8")
    }
}

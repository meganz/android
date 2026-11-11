package mega.privacy.android.domain.entity.texteditor

/**
 * The text of a file and the encoding it was decoded with.
 *
 * @property text the decoded text, without the byte order mark
 * @property encoding the encoding the bytes were decoded with
 */
data class DecodedText(
    val text: String,
    val encoding: TextEncoding,
)

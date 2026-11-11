package mega.privacy.android.domain.entity.texteditor

/**
 * Lines of a text file, read in chunks for the text editor.
 *
 * @property lines the lines of this chunk, without line breaks
 * @property encoding the encoding the file was read with, which a save must write again so that
 *   other apps read the file the same way
 */
data class TextContentChunk(
    val lines: List<String>,
    val encoding: TextEncoding,
)

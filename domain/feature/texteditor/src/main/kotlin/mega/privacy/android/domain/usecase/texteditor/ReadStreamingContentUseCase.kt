package mega.privacy.android.domain.usecase.texteditor

import mega.privacy.android.domain.entity.texteditor.DecodedText
import mega.privacy.android.domain.usecase.file.GetDataBytesFromUrlUseCase
import java.io.IOException
import java.net.URL
import javax.inject.Inject

/**
 * Reads text content from a streaming URL returned by the local HTTP server.
 * Strips a single trailing newline to match the original file content.
 *
 * The bytes are decoded with the encoding that [DetectTextEncodingUseCase] finds in the first
 * bytes, the same as a file read from disk, so that a streamed file shows the same text.
 */
class ReadStreamingContentUseCase @Inject constructor(
    private val getDataBytesFromUrlUseCase: GetDataBytesFromUrlUseCase,
    private val detectTextEncodingUseCase: DetectTextEncodingUseCase,
) {

    /**
     * @param urlString Local streaming URL (e.g. from httpServerGetLocalLink).
     * @return The text content read from the URL, and the encoding it was decoded with.
     * @throws IOException when the server did not serve the content. Returning an empty string
     * instead would render the file as a blank document, and would stop the caller from falling
     * back to downloading it.
     */
    suspend operator fun invoke(urlString: String): DecodedText {
        val bytes = getDataBytesFromUrlUseCase(URL(urlString))
            ?: throw IOException("Streaming server did not serve content for $urlString")
        val sample = bytes.copyOf(minOf(bytes.size, DetectTextEncodingUseCase.SAMPLE_BYTES))
        val encoding = detectTextEncodingUseCase(sample)
        var result = String(
            bytes,
            encoding.bomLength,
            bytes.size - encoding.bomLength,
            charset(encoding.charsetName),
        )
        val lastBreak = result.lastIndexOf("\n")
        if (result.isNotEmpty() && lastBreak != -1 && result.length - lastBreak == 1) {
            result = result.removeRange(lastBreak, result.length)
        }
        return DecodedText(result, encoding)
    }
}

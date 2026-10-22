package mega.privacy.android.data.mapper.zipbrowser

import mega.privacy.android.data.gateway.ZipArchiveGateway
import net.lingala.zip4j.model.FileHeader
import java.nio.charset.Charset
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decodes the entry names of an archive, so that looking an entry up by the path the listing
 * showed finds the same header.
 *
 * Names are decoded by this rule:
 * - An entry with the UTF-8 flag (general purpose bit 11) is always UTF-8.
 * - The names without the flag share one charset, picked from those names alone: the first of
 *   UTF-8, GBK and Cp437 that decodes every one of them without a replacement or control
 *   character. Most archives declare nothing, and these are the encodings Chinese and Windows
 *   tooling actually write.
 * - Cp437 maps every byte to a character, so it only loses when a name holds control bytes.
 *   When no candidate is clean the unflagged names are read as UTF-8, and the replacement
 *   characters that leaves mark those entries undecodable while the archive still opens.
 * - GBK is tried before Cp437, so a Cp437 name whose bytes are also valid GBK, such as "Größe",
 *   shows as Chinese characters and is not marked undecodable. The order must stay, because
 *   Cp437 decodes every byte cleanly and would otherwise win over GBK for every Chinese name.
 *
 * The charset is remembered per archive so that opening entry after entry does not detect it
 * again.
 */
@Singleton
internal class ZipEntryNameDecoder @Inject constructor(
    private val zipArchiveGateway: ZipArchiveGateway,
) {
    private val charsets = ConcurrentHashMap<String, Charset>()

    /**
     * Rewrites the name of every header without the UTF-8 flag in [headers], which must all come
     * from [archivePath] and must not have been decoded yet.
     *
     * @param redetect picks the charset again rather than reusing the one remembered for the
     * archive. Listing the archive must pass true, because the charset is remembered by path, and a
     * different archive can later be downloaded to the same path.
     */
    fun decode(archivePath: String, headers: List<FileHeader>, redetect: Boolean = false) {
        val unflagged = headers.filterNot { it.isFileNameUTF8Encoded }
        if (unflagged.isEmpty()) return

        val rawNames = unflagged.map { zipArchiveGateway.getRawFileName(it) }
        val charset = if (redetect) {
            detectCharset(rawNames).also { charsets[archivePath] = it }
        } else {
            charsets.getOrPut(archivePath) { detectCharset(rawNames) }
        }
        unflagged.forEachIndexed { index, header ->
            header.fileName = String(rawNames[index], charset)
        }
    }

    private fun detectCharset(rawNames: List<ByteArray>): Charset =
        CHARSET_FALLBACKS.firstOrNull { charset ->
            rawNames.all { String(it, charset).isCleanName() }
        } ?: Charsets.UTF_8

    private fun String.isCleanName() = none { it == REPLACEMENT_CHAR || it.isISOControl() }

    private companion object {
        const val REPLACEMENT_CHAR = '\uFFFD'

        val CHARSET_FALLBACKS: List<Charset> = listOf(
            Charsets.UTF_8,
            Charset.forName("GBK"),
            Charset.forName("Cp437"),
        )
    }
}

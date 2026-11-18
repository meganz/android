package mega.privacy.android.data.mapper.zipbrowser

import mega.privacy.android.data.gateway.ZipArchiveGateway
import net.lingala.zip4j.model.FileHeader
import java.nio.charset.Charset
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decodes the entry names of an archive, so that looking an entry up by the path the listing
 * showed finds the same header.
 *
 * Names are decoded by this rule:
 * - An entry with the UTF-8 flag (general purpose bit 11) is always UTF-8.
 * - The names without the flag share one charset, picked from those names alone: the first
 *   candidate that decodes every one of them without a replacement or control character. Most
 *   archives declare nothing, and the candidates are the encodings that Windows tooling writes in
 *   each language.
 * - The candidates are tried in this order:
 *   1. UTF-8.
 *   2. The charset of the device language when it is Japanese (Shift_JIS), Korean (EUC-KR) or
 *      Traditional Chinese (Big5). The bytes of these charsets are also valid GBK in most names,
 *      so only the device language can tell them apart.
 *   3. Shift_JIS when a name has a full-width kana character in it. GBK and EUC-KR names give
 *      almost no kana in Shift_JIS, so a kana character identifies a Japanese name.
 *   4. GBK, then Big5, Shift_JIS and EUC-KR.
 *   5. Cp437.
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

    private fun detectCharset(rawNames: List<ByteArray>): Charset {
        fun Charset.decodesCleanly() = rawNames.all { String(it, this).isCleanName() }
        if (Charsets.UTF_8.decodesCleanly()) return Charsets.UTF_8
        deviceLanguageCharset()?.takeIf { it.decodesCleanly() }?.let { return it }
        if (SHIFT_JIS.decodesCleanly() && rawNames.any { String(it, SHIFT_JIS).hasKana() }) {
            return SHIFT_JIS
        }
        return CHARSET_FALLBACKS.firstOrNull { it.decodesCleanly() } ?: Charsets.UTF_8
    }

    private fun deviceLanguageCharset(): Charset? {
        val locale = Locale.getDefault()
        return when (locale.language) {
            "ja" -> SHIFT_JIS
            "ko" -> EUC_KR
            "zh" -> BIG5.takeIf { locale.isTraditionalChinese() }
            else -> null
        }
    }

    private fun Locale.isTraditionalChinese() =
        script == "Hant" || (script.isEmpty() && country in TRADITIONAL_CHINESE_REGIONS)

    private fun String.isCleanName() = none { it == REPLACEMENT_CHAR || it.isISOControl() }

    private fun String.hasKana() = any { it in KANA }

    private companion object {
        const val REPLACEMENT_CHAR = '\uFFFD'
        val KANA = '\u3040'..'\u30FF'
        val TRADITIONAL_CHINESE_REGIONS = setOf("TW", "HK", "MO")

        val SHIFT_JIS: Charset = Charset.forName("Shift_JIS")
        val EUC_KR: Charset = Charset.forName("EUC-KR")
        val BIG5: Charset = Charset.forName("Big5")

        val CHARSET_FALLBACKS: List<Charset> = listOf(
            Charset.forName("GBK"),
            BIG5,
            SHIFT_JIS,
            EUC_KR,
            Charset.forName("Cp437"),
        )
    }
}

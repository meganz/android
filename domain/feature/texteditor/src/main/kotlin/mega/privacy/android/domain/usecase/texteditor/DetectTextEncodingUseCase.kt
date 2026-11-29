package mega.privacy.android.domain.usecase.texteditor

import mega.privacy.android.domain.entity.texteditor.TextEncoding
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import javax.inject.Inject

/**
 * Works out how to read a text file, which says nothing about its own encoding.
 *
 * Reading everything as UTF-8 turns a file written in a regional encoding into a row of replacement
 * characters, and shows a byte order mark as a stray character at the start of the text.
 */
class DetectTextEncodingUseCase @Inject constructor() {

    /**
     * @param sample the first bytes of the file; a sample that ends inside a character is fine
     * @return the encoding to decode the whole file with
     */
    operator fun invoke(sample: ByteArray): TextEncoding {
        byteOrderMarkOf(sample)?.let { return it }
        unmarkedUtf16Of(sample)?.let { return it }
        return when {
            sample.isValidUtf8() -> TextEncoding.Utf8
            sample.decodesWithoutErrors(REGIONAL_FALLBACK) && sample.isMostlyCommonChinese() ->
                REGIONAL_FALLBACK

            sample.decodesWithoutErrors(WESTERN_FALLBACK) -> WESTERN_FALLBACK
            sample.decodesWithoutErrors(REGIONAL_FALLBACK) -> REGIONAL_FALLBACK
            else -> LOSSLESS_FALLBACK
        }
    }

    private fun byteOrderMarkOf(sample: ByteArray): TextEncoding? = when {
        sample.startsWith(0xEF, 0xBB, 0xBF) -> TextEncoding("UTF-8", 3)
        sample.startsWith(0xFF, 0xFE, 0x00, 0x00) -> TextEncoding("UTF-32LE", 4)
        sample.startsWith(0x00, 0x00, 0xFE, 0xFF) -> TextEncoding("UTF-32BE", 4)
        sample.startsWith(0xFF, 0xFE) -> TextEncoding("UTF-16LE", 2)
        sample.startsWith(0xFE, 0xFF) -> TextEncoding("UTF-16BE", 2)
        else -> null
    }

    /**
     * Text written in UTF-16 without a mark is mostly latin characters padded with zero bytes,
     * which is the one shape no other encoding produces. Text in UTF-8 or GB18030 never contains a
     * zero byte, so one character is enough sample.
     */
    private fun unmarkedUtf16Of(sample: ByteArray): TextEncoding? {
        val pairs = sample.size / 2
        if (pairs == 0) return null

        var zeroAtOdd = 0
        var zeroAtEven = 0
        for (pair in 0 until pairs) {
            if (sample[pair * 2].toInt() == 0) zeroAtEven++
            if (sample[pair * 2 + 1].toInt() == 0) zeroAtOdd++
        }
        return when {
            zeroAtOdd >= pairs * UTF16_ZERO_SHARE -> TextEncoding("UTF-16LE", 0)
            zeroAtEven >= pairs * UTF16_ZERO_SHARE -> TextEncoding("UTF-16BE", 0)
            else -> null
        }
    }

    /**
     * A sample can stop in the middle of a character, so a sequence that is merely unfinished at
     * the very end still counts as UTF-8.
     */
    private fun ByteArray.isValidUtf8(): Boolean {
        var index = 0
        while (index < size) {
            val byte = this[index].toInt() and 0xFF
            val continuations = when {
                byte <= 0x7F -> 0
                byte in 0xC2..0xDF -> 1
                byte in 0xE0..0xEF -> 2
                byte in 0xF0..0xF4 -> 3
                else -> return false
            }
            if (index + continuations >= size) return true
            for (offset in 1..continuations) {
                if ((this[index + offset].toInt() and 0xC0) != 0x80) return false
            }
            index += continuations + 1
        }
        return true
    }

    /**
     * A decoder replaces a byte sequence it cannot read, and a save then writes the replacement
     * character in place of the original bytes. Only an encoding that reads the whole sample is
     * accepted. A sequence that is unfinished at the end of the sample is not an error.
     */
    private fun ByteArray.decodesWithoutErrors(encoding: TextEncoding): Boolean {
        val decoder = Charset.forName(encoding.charsetName).newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val output = CharBuffer.allocate(size + 1)
        return !decoder.decode(ByteBuffer.wrap(this), output, false).isError
    }

    /**
     * Most western text with accents is also valid GB18030, because an accented letter followed by
     * a latin letter is a valid two-byte GB18030 character. Common Chinese text uses the GB2312
     * set, in which both bytes are 0xA1 or more, but a latin letter is always less than 0x80. Thus
     * western text decodes to mostly rare characters outside GB2312, and Chinese text does not.
     * Call this only on a sample that decodes as GB18030 without errors.
     */
    private fun ByteArray.isMostlyCommonChinese(): Boolean {
        var common = 0
        var rare = 0
        var index = 0
        while (index < size) {
            val lead = this[index].toInt() and 0xFF
            if (lead < 0x80) {
                index++
                continue
            }
            if (index + 1 >= size) break
            val trail = this[index + 1].toInt() and 0xFF
            when {
                trail in 0x30..0x39 -> {
                    rare++
                    index += 4
                }

                lead >= GB2312_MIN_BYTE && trail >= GB2312_MIN_BYTE -> {
                    common++
                    index += 2
                }

                else -> {
                    rare++
                    index += 2
                }
            }
        }
        return common >= rare
    }

    private fun ByteArray.startsWith(vararg prefix: Int): Boolean {
        if (size < prefix.size) return false
        return prefix.withIndex().all { (index, value) -> (this[index].toInt() and 0xFF) == value }
    }

    companion object {
        /**
         * The number of bytes from the start of a file to pass as the sample, so that every
         * reader finds the same encoding for the same file.
         */
        const val SAMPLE_BYTES = 8192

        /**
         * Text that is not UTF-8 is most often Chinese text from Windows. GB18030 also decodes GBK
         * and GB2312. Text that is valid GB18030 but decodes to mostly rare characters is read as
         * [WESTERN_FALLBACK] when that encoding also reads it, because it is most likely western
         * text with accents.
         */
        private val REGIONAL_FALLBACK = TextEncoding("GB18030", 0)

        /**
         * Text that is not UTF-8 or GB18030 is most often western European text from Windows, for
         * example a CSV file that Excel exports.
         */
        private val WESTERN_FALLBACK = TextEncoding("windows-1252", 0)

        /**
         * ISO-8859-1 reads every byte as one character and writes it back as the same byte, so
         * a save keeps the bytes of a file that no other encoding reads.
         */
        private val LOSSLESS_FALLBACK = TextEncoding("ISO-8859-1", 0)

        private const val UTF16_ZERO_SHARE = 0.5

        private const val GB2312_MIN_BYTE = 0xA1
    }
}

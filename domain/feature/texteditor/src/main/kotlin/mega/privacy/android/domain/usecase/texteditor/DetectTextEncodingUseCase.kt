package mega.privacy.android.domain.usecase.texteditor

import mega.privacy.android.domain.entity.texteditor.TextEncoding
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
        return if (sample.isValidUtf8()) TextEncoding.Utf8 else REGIONAL_FALLBACK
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
         * and GB2312, and it maps every byte sequence to a character rather than failing.
         */
        private val REGIONAL_FALLBACK = TextEncoding("GB18030", 0)

        private const val UTF16_ZERO_SHARE = 0.5
    }
}

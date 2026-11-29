package mega.privacy.android.domain.usecase.texteditor

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * A text file carries no statement of its encoding, so reading every one as UTF-8 turns anything
 * written in a regional encoding into a row of replacement characters.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DetectTextEncodingUseCaseTest {

    private val underTest = DetectTextEncodingUseCase()

    @Test
    fun `test that plain ascii is read as UTF-8`() {
        val detected = underTest("hello world\n".toByteArray(Charsets.UTF_8))

        assertThat(detected.charsetName).isEqualTo("UTF-8")
        assertThat(detected.bomLength).isEqualTo(0)
    }

    @Test
    fun `test that UTF-8 multibyte text is read as UTF-8`() {
        val detected = underTest("中文编码测试\n".toByteArray(Charsets.UTF_8))

        assertThat(detected.charsetName).isEqualTo("UTF-8")
    }

    @Test
    fun `test that a UTF-8 byte order mark is not shown as content`() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
                "with bom\n".toByteArray(Charsets.UTF_8)

        val detected = underTest(bytes)

        assertThat(detected.charsetName).isEqualTo("UTF-8")
        assertThat(detected.bomLength).isEqualTo(3)
    }

    @Test
    fun `test that UTF-16 little endian without a mark is recognised`() {
        val detected = underTest("UTF-16 little endian\n".toByteArray(Charsets.UTF_16LE))

        assertThat(detected.charsetName).isEqualTo("UTF-16LE")
        assertThat(detected.bomLength).isEqualTo(0)
    }

    @Test
    fun `test that UTF-16 big endian without a mark is recognised`() {
        val detected = underTest("UTF-16 big endian\n".toByteArray(Charsets.UTF_16BE))

        assertThat(detected.charsetName).isEqualTo("UTF-16BE")
    }

    @Test
    fun `test that a short UTF-16 little endian file without a mark is recognised`() {
        val detected = underTest("hi\n".toByteArray(Charsets.UTF_16LE))

        assertThat(detected.charsetName).isEqualTo("UTF-16LE")
    }

    @Test
    fun `test that a short UTF-16 big endian file without a mark is recognised`() {
        val detected = underTest("hi".toByteArray(Charsets.UTF_16BE))

        assertThat(detected.charsetName).isEqualTo("UTF-16BE")
    }

    @Test
    fun `test that a UTF-16 little endian mark is not shown as content`() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
                "marked\n".toByteArray(Charsets.UTF_16LE)

        val detected = underTest(bytes)

        assertThat(detected.charsetName).isEqualTo("UTF-16LE")
        assertThat(detected.bomLength).isEqualTo(2)
    }

    @Test
    fun `test that chinese text in a regional encoding is not read as UTF-8`() {
        val detected = underTest("中文编码测试\n".toByteArray(charset("GB18030")))

        assertThat(detected.charsetName).isEqualTo("GB18030")
    }

    @Test
    fun `test that a sample cut in the middle of a chinese character is still read as GB18030`() {
        val whole = "中文编码测试".toByteArray(charset("GB18030"))

        val detected = underTest(whole.copyOf(whole.size - 1))

        assertThat(detected.charsetName).isEqualTo("GB18030")
    }

    @Test
    fun `test that latin-1 text that is not valid GB18030 is read as windows-1252`() {
        val bytes = byteArrayOf(0x63, 0x61, 0x66, 0xE9.toByte(), 0x20, 0xF1.toByte(), 0x0A)

        val detected = underTest(bytes)

        assertThat(detected.charsetName).isEqualTo("windows-1252")
        assertThat(String(bytes, charset(detected.charsetName))).isEqualTo("café ñ\n")
    }

    @Test
    fun `test that latin-1 text with accents followed by letters is read as windows-1252`() {
        val bytes = "Crème brûlée".toByteArray(charset("windows-1252"))

        val detected = underTest(bytes)

        assertThat(detected.charsetName).isEqualTo("windows-1252")
        assertThat(String(bytes, charset(detected.charsetName))).isEqualTo("Crème brûlée")
    }

    @Test
    fun `test that german text with umlauts inside words is read as windows-1252`() {
        val bytes = "Müller aus Zürich\n".toByteArray(charset("windows-1252"))

        val detected = underTest(bytes)

        assertThat(detected.charsetName).isEqualTo("windows-1252")
    }

    @Test
    fun `test that chinese text with a rare character is still read as GB18030`() {
        val detected = underTest("丂中文编码测试\n".toByteArray(charset("GB18030")))

        assertThat(detected.charsetName).isEqualTo("GB18030")
    }

    @Test
    fun `test that windows-1252 punctuation is read as windows-1252`() {
        val bytes = "“Prix” 5 €\n".toByteArray(charset("windows-1252"))

        val detected = underTest(bytes)

        assertThat(detected.charsetName).isEqualTo("windows-1252")
    }

    @Test
    fun `test that a byte that windows-1252 does not define is read as ISO-8859-1`() {
        val bytes = byteArrayOf(0x61, 0x81.toByte(), 0x20, 0xE9.toByte(), 0x20)

        val detected = underTest(bytes)

        assertThat(detected.charsetName).isEqualTo("ISO-8859-1")
    }

    @Test
    fun `test that an empty file is read as UTF-8`() {
        val detected = underTest(ByteArray(0))

        assertThat(detected.charsetName).isEqualTo("UTF-8")
    }

    @Test
    fun `test that a sample cut in the middle of a character is still read as UTF-8`() {
        val whole = "中文编码测试".toByteArray(Charsets.UTF_8)

        val detected = underTest(whole.copyOf(whole.size - 1))

        assertThat(detected.charsetName).isEqualTo("UTF-8")
    }
}

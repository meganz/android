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

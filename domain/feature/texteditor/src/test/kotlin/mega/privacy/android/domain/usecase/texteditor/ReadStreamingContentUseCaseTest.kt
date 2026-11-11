package mega.privacy.android.domain.usecase.texteditor

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import java.io.IOException
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.usecase.file.GetDataBytesFromUrlUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ReadStreamingContentUseCaseTest {

    private val getDataBytesFromUrlUseCase: GetDataBytesFromUrlUseCase = mock()

    private val underTest = ReadStreamingContentUseCase(
        getDataBytesFromUrlUseCase = getDataBytesFromUrlUseCase,
        detectTextEncodingUseCase = DetectTextEncodingUseCase(),
    )

    @BeforeEach
    fun resetMocks() {
        Mockito.reset(getDataBytesFromUrlUseCase)
    }

    @Test
    fun `test that invoke throws when bytes are null`() = runTest {
        whenever(getDataBytesFromUrlUseCase(any())).thenReturn(null)

        val result = runCatching { underTest("http://127.0.0.1:4443/file") }

        assertThat(result.exceptionOrNull()).isInstanceOf(IOException::class.java)
    }

    @Test
    fun `test that invoke returns content without trailing newline stripped`() = runTest {
        val content = "hello world"
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn(content.toByteArray(Charsets.UTF_8))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.text).isEqualTo("hello world")
    }

    @Test
    fun `test that invoke strips single trailing newline`() = runTest {
        val content = "line1\nline2\n"
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn(content.toByteArray(Charsets.UTF_8))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.text).isEqualTo("line1\nline2")
    }

    @Test
    fun `test that invoke preserves content with multiple trailing newlines`() = runTest {
        val content = "line1\n\n"
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn(content.toByteArray(Charsets.UTF_8))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.text).isEqualTo("line1\n")
    }

    @Test
    fun `test that invoke returns empty string when bytes are empty`() = runTest {
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn(ByteArray(0))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.text).isEmpty()
    }

    @Test
    fun `test that invoke preserves multiline content without trailing newline`() = runTest {
        val content = "line1\nline2\nline3"
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn(content.toByteArray(Charsets.UTF_8))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.text).isEqualTo("line1\nline2\nline3")
    }

    @Test
    fun `test that invoke decodes UTF-8 content without its byte order mark`() = runTest {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn(bom + "Café".toByteArray(Charsets.UTF_8))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.text).isEqualTo("Café")
        assertThat(result.encoding).isEqualTo(TextEncoding("UTF-8", 3))
    }

    @Test
    fun `test that invoke decodes UTF-16 content with a byte order mark`() = runTest {
        val bom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn(bom + "a,b\n1,2".toByteArray(Charsets.UTF_16LE))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.text).isEqualTo("a,b\n1,2")
        assertThat(result.encoding).isEqualTo(TextEncoding("UTF-16LE", 2))
    }

    @Test
    fun `test that invoke decodes content that is not UTF-8 as GB18030`() = runTest {
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn("你好".toByteArray(charset("GB18030")))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.text).isEqualTo("你好")
        assertThat(result.encoding).isEqualTo(TextEncoding("GB18030"))
    }

    @Test
    fun `test that invoke returns UTF-8 for plain UTF-8 content`() = runTest {
        whenever(getDataBytesFromUrlUseCase(any()))
            .thenReturn("Café".toByteArray(Charsets.UTF_8))

        val result = underTest("http://127.0.0.1:4443/file")

        assertThat(result.encoding).isEqualTo(TextEncoding.Utf8)
    }
}

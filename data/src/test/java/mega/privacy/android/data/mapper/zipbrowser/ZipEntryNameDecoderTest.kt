package mega.privacy.android.data.mapper.zipbrowser

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.gateway.ZipArchiveGateway
import net.lingala.zip4j.model.FileHeader
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import java.nio.charset.Charset
import java.util.IdentityHashMap
import java.util.Locale

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipEntryNameDecoderTest {

    private val zipArchiveGateway = mock<ZipArchiveGateway>()

    private lateinit var underTest: ZipEntryNameDecoder

    /**
     * The raw bytes of each header. Keyed by identity, because decoding changes the header name.
     */
    private val rawNames = IdentityHashMap<FileHeader, ByteArray>()

    @BeforeEach
    fun setUp() {
        // A new decoder per test, because it remembers the charset of each archive.
        underTest = ZipEntryNameDecoder(zipArchiveGateway)
        zipArchiveGateway.stub {
            on { getRawFileName(any()) } doAnswer { rawNames.getValue(it.getArgument(0)) }
        }
    }

    @AfterEach
    fun tearDown() {
        reset(zipArchiveGateway)
        rawNames.clear()
        Locale.setDefault(defaultLocale)
    }

    private val defaultLocale = Locale.getDefault()

    @Test
    fun `test that decode leaves a name with the UTF-8 flag as it is`() {
        val header = FileHeader().apply {
            fileName = "文档/说明.txt"
            isFileNameUTF8Encoded = true
        }

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo("文档/说明.txt")
        verify(zipArchiveGateway, never()).getRawFileName(any())
    }

    @Test
    fun `test that decode reads unflagged names as UTF-8 when they are valid UTF-8`() {
        val header = unflagged("报告.txt".toByteArray(Charsets.UTF_8))

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo("报告.txt")
    }

    @Test
    fun `test that decode reads unflagged names as GBK when they are not valid UTF-8`() {
        val header = unflagged("报告.txt".toByteArray(GBK))

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo("报告.txt")
    }

    @Test
    fun `test that decode reads unflagged names as Cp437 when neither UTF-8 nor GBK is clean`() {
        val bytes = "caf".toByteArray() + 0x82.toByte() + 0xFF.toByte()
        val header = unflagged(bytes)

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo(String(bytes, CP437))
    }

    @Test
    fun `test that decode reads a Cp437 name as GBK when its bytes are also valid GBK`() {
        val bytes = "Größe.txt".toByteArray(CP437)
        val header = unflagged(bytes)

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo(String(bytes, GBK))
    }

    @Test
    fun `test that decode reads unflagged names with kana as Shift_JIS`() {
        Locale.setDefault(Locale.ENGLISH)
        val header = unflagged("ファイル.txt".toByteArray(SHIFT_JIS))

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo("ファイル.txt")
    }

    @Test
    fun `test that decode reads unflagged names as Shift_JIS when the device language is Japanese`() {
        Locale.setDefault(Locale.JAPANESE)
        val header = unflagged("説明書.txt".toByteArray(SHIFT_JIS))

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo("説明書.txt")
    }

    @Test
    fun `test that decode reads unflagged names as EUC-KR when the device language is Korean`() {
        Locale.setDefault(Locale.KOREAN)
        val header = unflagged("한국어.txt".toByteArray(EUC_KR))

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo("한국어.txt")
    }

    @Test
    fun `test that decode reads unflagged names as Big5 when the device language is Traditional Chinese`() {
        Locale.setDefault(Locale.TRADITIONAL_CHINESE)
        val header = unflagged("電腦.txt".toByteArray(BIG5))

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo("電腦.txt")
    }

    @Test
    fun `test that decode reads unflagged names as GBK when the device language is not Korean`() {
        Locale.setDefault(Locale.ENGLISH)
        val header = unflagged("高清.txt".toByteArray(GBK))

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo("高清.txt")
    }

    @Test
    fun `test that decode picks one charset for all unflagged names of an archive`() {
        val utf8 = unflagged("a.txt".toByteArray())
        val gbk = unflagged("报告.txt".toByteArray(GBK))

        underTest.decode(ARCHIVE, listOf(utf8, gbk))

        assertThat(utf8.fileName).isEqualTo("a.txt")
        assertThat(gbk.fileName).isEqualTo("报告.txt")
    }

    @Test
    fun `test that decode reads unflagged names as UTF-8 when no charset reads them cleanly`() {
        val bytes = "bad".toByteArray() + 0x01.toByte()
        val header = unflagged(bytes)

        underTest.decode(ARCHIVE, listOf(header))

        assertThat(header.fileName).isEqualTo(String(bytes, Charsets.UTF_8))
    }

    @Test
    fun `test that decode reuses the charset it picked before for the same archive`() {
        underTest.decode(ARCHIVE, listOf(unflagged("报告.txt".toByteArray(GBK))))
        val later = unflagged("报告.txt".toByteArray(Charsets.UTF_8))

        underTest.decode(ARCHIVE, listOf(later))

        assertThat(later.fileName).isEqualTo(String("报告.txt".toByteArray(Charsets.UTF_8), GBK))
    }

    @Test
    fun `test that decode picks the charset again when redetect is true`() {
        underTest.decode(ARCHIVE, listOf(unflagged("报告.txt".toByteArray(GBK))))
        val later = unflagged("报告.txt".toByteArray(Charsets.UTF_8))

        underTest.decode(ARCHIVE, listOf(later), redetect = true)

        assertThat(later.fileName).isEqualTo("报告.txt")
    }

    @Test
    fun `test that decode keeps the charsets of different archives apart`() {
        underTest.decode(ARCHIVE, listOf(unflagged("报告.txt".toByteArray(GBK))))
        val other = unflagged("报告.txt".toByteArray(Charsets.UTF_8))

        underTest.decode(OTHER_ARCHIVE, listOf(other))

        assertThat(other.fileName).isEqualTo("报告.txt")
    }

    private fun unflagged(bytes: ByteArray) = FileHeader().apply {
        fileName = String(bytes, CP437)
        isFileNameUTF8Encoded = false
    }.also { rawNames[it] = bytes }

    private companion object {
        const val ARCHIVE = "/storage/archive.zip"
        const val OTHER_ARCHIVE = "/storage/other.zip"
        val GBK: Charset = Charset.forName("GBK")
        val CP437: Charset = Charset.forName("Cp437")
        val BIG5: Charset = Charset.forName("Big5")
        val SHIFT_JIS: Charset = Charset.forName("Shift_JIS")
        val EUC_KR: Charset = Charset.forName("EUC-KR")
    }
}

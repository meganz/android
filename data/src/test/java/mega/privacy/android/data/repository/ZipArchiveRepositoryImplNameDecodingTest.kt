package mega.privacy.android.data.repository

import mega.privacy.android.data.gateway.FileGateway
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipExtractionState
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.zip.CRC32

/**
 * Archives here are written byte by byte, because the UTF-8 flag has to differ from one entry to
 * the next and no zip library writes a mix like that on purpose.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipArchiveRepositoryImplNameDecodingTest {

    private val underTest = zipArchiveRepository(
        fileGateway = usableSpaceFileGateway(),
        remoteZipArchiveStore = localOnlyStore(),
        ioDispatcher = UnconfinedTestDispatcher(),
    )

    @Test
    fun `test that getArchiveIndex decodes flagged names as UTF-8 when an unflagged name is GBK`(
        @TempDir dir: File,
    ) = runTest {
        val archive = mixedArchive(dir)

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.entries.keys).containsExactly(
            "06 Names",
            CHINESE,
            JAPANESE,
            EMOJI,
            RTL,
            GBK_NAME,
        )
        assertThat(actual.entries.values.all { it.isNameDecodable }).isTrue()
    }

    @Test
    fun `test that getArchiveIndex decodes flagged names as UTF-8 when the unflagged name is Cp437`(
        @TempDir dir: File,
    ) = runTest {
        val archive = rawArchive(
            dir,
            RawEntry(CHINESE.toByteArray(Charsets.UTF_8), utf8Flag = true),
            RawEntry("café.txt".toByteArray(CP437), utf8Flag = false),
        )

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.entries.keys).containsExactly("06 Names", CHINESE, "café.txt")
    }

    @Test
    fun `test that getArchiveIndex marks an unflagged name undecodable when no charset reads it cleanly`(
        @TempDir dir: File,
    ) = runTest {
        val archive = rawArchive(
            dir,
            RawEntry(CHINESE.toByteArray(Charsets.UTF_8), utf8Flag = true),
            RawEntry(byteArrayOf('a'.code.toByte(), 0x01, 0xFF.toByte()), utf8Flag = false),
        )

        val actual = underTest.getArchiveIndex(archive.absolutePath)

        assertThat(actual.entries.getValue(CHINESE).isNameDecodable).isTrue()
        assertThat(actual.entries.values.count { !it.isNameDecodable }).isEqualTo(1)
    }

    @Test
    fun `test that extractEntryToFolder finds the unflagged GBK entry by its decoded path`(
        @TempDir dir: File,
    ) = runTest {
        val archive = mixedArchive(dir)
        val destination = File(dir, "cache")

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, GBK_NAME, destination.path, null)
            .toList()

        val completed = states.last() as ZipExtractionState.Completed
        assertThat(File(completed.absolutePath).readText()).isEqualTo(GBK_NAME)
    }

    @Test
    fun `test that extractEntryToFolder finds a flagged entry by its decoded path`(
        @TempDir dir: File,
    ) = runTest {
        val archive = mixedArchive(dir)
        val destination = File(dir, "cache")

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, EMOJI, destination.path, null)
            .toList()

        val completed = states.last() as ZipExtractionState.Completed
        assertThat(File(completed.absolutePath).readText()).isEqualTo(EMOJI)
    }

    @Test
    fun `test that extractEntryToFolder fails with EntryExtractionFailed when the entry CRC does not match`(
        @TempDir dir: File,
    ) = runTest {
        val archive = rawArchive(
            dir,
            RawEntry("bad_crc.png".toByteArray(), utf8Flag = false, corruptCrc = true),
        )
        val destination = File(dir, "cache")

        val states = underTest
            .extractEntryToFolder(archive.absolutePath, "bad_crc.png", destination.path, null)
            .toList()

        val failed = states.last() as ZipExtractionState.Failed
        assertThat(failed.cause).isInstanceOf(ZipArchiveException.EntryExtractionFailed::class.java)
        assertThat(destination.walkTopDown().filter { it.isFile }.toList()).isEmpty()
    }

    private fun mixedArchive(dir: File) = rawArchive(
        dir,
        RawEntry(CHINESE.toByteArray(Charsets.UTF_8), utf8Flag = true),
        RawEntry(JAPANESE.toByteArray(Charsets.UTF_8), utf8Flag = true),
        RawEntry(EMOJI.toByteArray(Charsets.UTF_8), utf8Flag = true),
        RawEntry(RTL.toByteArray(Charsets.UTF_8), utf8Flag = true),
        RawEntry(GBK_NAME.toByteArray(GBK), utf8Flag = false, content = GBK_NAME),
    )

    private class RawEntry(
        val name: ByteArray,
        val utf8Flag: Boolean,
        val content: String? = null,
        val corruptCrc: Boolean = false,
    )

    /**
     * Writes stored (uncompressed) entries. Each entry's content defaults to its own name read as
     * UTF-8, which lets a test tell from the extracted bytes which entry it got.
     */
    private fun rawArchive(dir: File, vararg entries: RawEntry): File {
        val out = ByteArrayOutputStream()
        val central = ByteArrayOutputStream()
        entries.forEach { entry ->
            val data = (entry.content ?: String(entry.name, Charsets.UTF_8)).toByteArray()
            val crc = CRC32().apply { update(data) }.value.let { if (entry.corruptCrc) it xor 1 else it }
            val flags = if (entry.utf8Flag) UTF8_FLAG else 0
            val offset = out.size()
            out.write(
                le(30) {
                    putInt(0x04034b50); putShort(20); putShort(flags.toShort()); putShort(0)
                    putShort(0); putShort(DOS_DATE); putInt(crc.toInt())
                    putInt(data.size); putInt(data.size)
                    putShort(entry.name.size.toShort()); putShort(0)
                }
            )
            out.write(entry.name)
            out.write(data)
            central.write(
                le(46) {
                    putInt(0x02014b50); putShort(20); putShort(20); putShort(flags.toShort())
                    putShort(0); putShort(0); putShort(DOS_DATE); putInt(crc.toInt())
                    putInt(data.size); putInt(data.size); putShort(entry.name.size.toShort())
                    putShort(0); putShort(0); putShort(0); putShort(0); putInt(0); putInt(offset)
                }
            )
            central.write(entry.name)
        }
        val centralOffset = out.size()
        out.write(central.toByteArray())
        out.write(
            le(22) {
                putInt(0x06054b50); putShort(0); putShort(0)
                putShort(entries.size.toShort()); putShort(entries.size.toShort())
                putInt(central.size()); putInt(centralOffset); putShort(0)
            }
        )
        return File(dir, "names.zip").apply { writeBytes(out.toByteArray()) }
    }

    private fun le(size: Int, block: ByteBuffer.() -> Unit): ByteArray =
        ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(block).array()

    private fun localOnlyStore() = mock<RemoteZipArchiveStore>().stub {
        onBlocking { isUnderRemoteRoot(any()) } doReturn false
    }

    private companion object {
        const val UTF8_FLAG = 0x800
        const val DOS_DATE: Short = 0x21
        const val CHINESE = "06 Names/中文文件名.txt"
        const val JAPANESE = "06 Names/日本語のファイル.txt"
        const val EMOJI = "06 Names/emoji 😀🎉.txt"
        const val RTL = "06 Names/RTL עברית العربية.txt"
        const val GBK_NAME = "06 Names/旧版GBK名称.txt"
        val GBK: Charset = Charset.forName("GBK")
        val CP437: Charset = Charset.forName("Cp437")
    }

    private fun usableSpaceFileGateway() = mock<FileGateway> {
        on { allocateBytes(any(), any()) } doAnswer { it.getArgument<File>(0).usableSpace }
    }
}

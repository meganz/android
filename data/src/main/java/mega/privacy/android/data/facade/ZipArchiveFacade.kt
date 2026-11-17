package mega.privacy.android.data.facade

import mega.privacy.android.data.gateway.ZipArchiveGateway
import mega.privacy.android.data.gateway.ZipArchiveReader
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.FileHeader
import java.io.InputStream
import java.nio.charset.Charset
import javax.inject.Inject

internal class ZipArchiveFacade @Inject constructor() : ZipArchiveGateway {

    override fun openArchive(archivePath: String): ZipArchiveReader =
        Zip4jArchiveReader(archivePath)

    // zip4j reads an unflagged name as Cp437, which gives every byte a character of its own, so
    // encoding it back recovers the bytes the archive stored.
    override fun getRawFileName(header: FileHeader): ByteArray = header.fileName.toByteArray(
        if (header.isFileNameUTF8Encoded) Charsets.UTF_8 else ZIP4J_UNFLAGGED_CHARSET
    )

    private class Zip4jArchiveReader(private val archivePath: String) : ZipArchiveReader {

        // Left without a charset, zip4j honours the UTF-8 flag itself; setting one would apply it
        // to every name, flagged or not.
        private var archive = ZipFile(archivePath)
        private var streamsOpened = 0

        override val fileHeaders: List<FileHeader> = archive.let { archive ->
            // The headers are read first, so that zip4j throws the reason why it cannot read them,
            // such as an unknown compression method. `isValidZipFile` would hide that reason.
            val headers = archive.fileHeaders
            // After the headers are read, `isValidZipFile` fails only for a missing file, which
            // zip4j answers with an empty header list, or for a split archive with a missing part.
            if (!archive.isValidZipFile) throw ZipException("Not a readable archive")
            headers
        }

        /**
         * A [ZipFile] keeps a reference to every stream it opened until it is closed, and closing
         * it would also close the streams still in use. A new [ZipFile] after
         * [STREAMS_PER_ZIP_FILE] streams lets the garbage collector free the old streams, at the
         * cost of one more read of the central directory.
         */
        @Synchronized
        override fun getInputStream(header: FileHeader, password: CharArray?): InputStream {
            if (streamsOpened == STREAMS_PER_ZIP_FILE) {
                archive = ZipFile(archivePath)
                streamsOpened = 0
            }
            streamsOpened++
            archive.setPassword(password)
            return archive.getInputStream(header)
        }
    }

    private companion object {
        val ZIP4J_UNFLAGGED_CHARSET: Charset = Charset.forName("Cp437")
        const val STREAMS_PER_ZIP_FILE = 256
    }
}

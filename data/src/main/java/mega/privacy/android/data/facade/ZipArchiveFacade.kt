package mega.privacy.android.data.facade

import mega.privacy.android.data.gateway.ZipArchiveGateway
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.FileHeader
import java.io.InputStream
import java.nio.charset.Charset
import javax.inject.Inject

internal class ZipArchiveFacade @Inject constructor() : ZipArchiveGateway {

    override fun getFileHeaders(archivePath: String): List<FileHeader> {
        // Left without a charset, zip4j honours the UTF-8 flag itself; setting one would apply it
        // to every name, flagged or not.
        val archive = ZipFile(archivePath)
        // zip4j answers an unreadable archive with an empty header list rather than an error, so a
        // missing or malformed file would otherwise look like an empty one.
        if (!archive.isValidZipFile) throw ZipException("Not a readable archive")
        return archive.fileHeaders
    }

    // zip4j reads an unflagged name as Cp437, which gives every byte a character of its own, so
    // encoding it back recovers the bytes the archive stored.
    override fun getRawFileName(header: FileHeader): ByteArray = header.fileName.toByteArray(
        if (header.isFileNameUTF8Encoded) Charsets.UTF_8 else ZIP4J_UNFLAGGED_CHARSET
    )

    override fun getInputStream(
        archivePath: String,
        header: FileHeader,
        password: CharArray?,
    ): InputStream = ZipFile(archivePath, password).getInputStream(header)

    private companion object {
        val ZIP4J_UNFLAGGED_CHARSET: Charset = Charset.forName("Cp437")
    }
}

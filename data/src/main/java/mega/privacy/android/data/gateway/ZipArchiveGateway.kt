package mega.privacy.android.data.gateway

import net.lingala.zip4j.model.FileHeader
import java.io.InputStream

/**
 * Reads zip archives through zip4j, one entry at a time, without unpacking the whole archive.
 *
 * Every call blocks on file I/O, so callers must run it on the IO dispatcher.
 */
internal interface ZipArchiveGateway {

    /**
     * Reads the central directory of an archive once, so that entries can then be opened without
     * reading it again.
     *
     * Nothing is decompressed, so this is cheap on archives of any size.
     *
     * @throws net.lingala.zip4j.exception.ZipException when the file is missing or is not a
     * readable archive
     */
    fun openArchive(archivePath: String): ZipArchiveReader

    /**
     * The name of [header] as the bytes that the archive stores, so that the caller can decode a
     * name without the UTF-8 flag with the correct charset.
     *
     * It must be called before the caller changes [FileHeader.fileName].
     */
    fun getRawFileName(header: FileHeader): ByteArray
}

/**
 * One archive whose central directory has been read.
 *
 * It holds no open file, so it can be kept for as long as the archive does not change.
 */
internal interface ZipArchiveReader {

    /**
     * The central directory records of the archive, in the order that the archive stores them.
     */
    val fileHeaders: List<FileHeader>

    /**
     * Opens a decompressing stream over the entry of [header], which must come from [fileHeaders].
     * It can be called from several threads at the same time.
     *
     * @param password needed only for an encrypted entry
     */
    fun getInputStream(header: FileHeader, password: CharArray?): InputStream
}
